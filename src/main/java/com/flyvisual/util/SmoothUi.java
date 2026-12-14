package com.flyvisual.util;

import com.flyvisual.gui.ConfigsScreen;
import com.flyvisual.gui.FlyMenuScreen;
import com.flyvisual.gui.FlyTitleScreen;
import com.flyvisual.gui.SilverTitleScreen;
import com.flyvisual.module.ModuleManager;
import com.flyvisual.module.impl.SmoothAnimationsModule;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.DownloadingTerrainScreen;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Движок плавных анимаций интерфейса. Все эффекты управляются модулем «Smooth Animations»;
 * любая ошибка внутри отключает только свой эффект, игра не падает.
 */
public final class SmoothUi {
	private SmoothUi() {
	}

	// ------------------------------------------------------------------ настройки и плавность

	private static SmoothAnimationsModule mod() {
		return ModuleManager.smoothAnims();
	}

	public static boolean on(int kind) {
		SmoothAnimationsModule m = mod();
		return m != null && m.kindOn(kind);
	}

	private static float cl(float v) {
		return v < 0f ? 0f : (v > 1f ? 1f : v);
	}

	/** Кривая выхода: быстро в начале, мягко в конце. Тип берётся из настроек. */
	public static float ease(float t) {
		SmoothAnimationsModule m = mod();
		return easeOut(m == null ? 0 : m.easing(), t);
	}

	public static float easeOut(int type, float t) {
		t = cl(t);
		switch (type) {
			case 1: {
				float u = 1f - t;
				return 1f - u * u * u;
			}
			case 2:
				return t >= 1f ? 1f : 1f - (float) Math.pow(2.0, -10.0 * t);
			case 3: {
				float c1 = 1.70158f;
				float c3 = c1 + 1f;
				float u = t - 1f;
				return 1f + c3 * u * u * u + c1 * u * u;
			}
			case 4:
				return t;
			default:
				return (float) Math.sin(t * Math.PI / 2.0);
		}
	}

	private static long frameNs;
	private static float frameDt = 0.016f;

	/** Время кадра, секунды (общее для всех эффектов; обновляется раз за кадр). */
	private static float dt() {
		long now = System.nanoTime();
		if (now - frameNs > 1_000_000L) {
			frameDt = frameNs == 0 ? 0.016f : Math.min(0.1f, (now - frameNs) / 1.0e9f);
			frameNs = now;
		}
		return frameDt;
	}

	// ------------------------------------------------------------------ экраны: открытие и закрытие

	private static final class Anim {
		long start = System.nanoTime();
		boolean closing;
		long closeStart;
		Screen next;
		boolean transformed;
		float overlay;
	}

	private static final Map<Screen, Anim> ANIMS = new WeakHashMap<>();
	private static Screen pendingScreen;
	private static Anim pendingAnim;
	private static boolean bypass;

	public static void register() {
		ScreenEvents.BEFORE_INIT.register((client, screen, w, h) -> {
			if (ANIMS.containsKey(screen)) return;
			ANIMS.put(screen, new Anim());
			ScreenEvents.beforeRender(screen).register(SmoothUi::before);
			ScreenEvents.afterRender(screen).register(SmoothUi::after);
			ScreenMouseEvents.allowMouseClick(screen).register((s, x, y, b) -> !isClosing(s));
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, k, sc, m) -> !isClosing(s));
		});
	}

	private static boolean isClosing(Screen s) {
		Anim a = ANIMS.get(s);
		return a != null && a.closing;
	}

	/** 0 = меню, 1 = окно, -1 = без анимации. */
	private static int kindFor(Screen s) {
		// Эти экраны уже анимируют себя сами: вторая анимация сверху давала дёргание и тёмную вспышку
		if (s instanceof ConfigsScreen || s instanceof FlyMenuScreen || s instanceof com.flyvisual.gui.TitleSettingsScreen) return -1;
		if (s instanceof ChatScreen || s instanceof DeathScreen || s instanceof DownloadingTerrainScreen
				|| s instanceof ProgressScreen || s instanceof MessageScreen || s instanceof ConnectScreen) return -1;
		if (s instanceof TitleScreen || s instanceof FlyTitleScreen || s instanceof SilverTitleScreen) {
			return 0;
		}
		return 1;
	}

	private static boolean hasScrollWidgets(Screen s) {
		for (Element e : s.children()) {
			if (e instanceof EntryListWidget<?>) return true;
		}
		return false;
	}

	private static void before(Screen screen, DrawContext ctx, int mx, int my, float delta) {
		Anim a = ANIMS.get(screen);
		if (a == null) return;
		a.transformed = false;
		a.overlay = 0f;
		try {
			SmoothAnimationsModule m = mod();
			if (m == null) return;
			int kind = kindFor(screen);
			if (kind < 0) return;
			if (a.closing ? !m.kindOn(SmoothAnimationsModule.CLOSE) : !m.kindOn(kind == 0 ? SmoothAnimationsModule.MENU : SmoothAnimationsModule.WINDOW)) return;
			float dur = Math.max(0.05f, m.durSec() * (a.closing ? 0.7f : 1f));
			long now = System.nanoTime();
			float p = a.closing ? 1f - cl((now - a.closeStart) / 1.0e9f / dur) : cl((now - a.start) / 1.0e9f / dur);
			if (!a.closing && p >= 1f) return;
			int style = kind == 0 ? m.menuStyle() : m.windowStyle();
			float k = m.intensity();
			float e = style == 4 ? easeOut(3, p) : easeOut(m.easing(), p);
			float inv = 1f - e;
			float ty = 0f;
			float sc = 1f;
			float ov = 0f;
			switch (style) {
				case 0 -> {
					sc = 1f - 0.02f * k * inv;
					ov = inv * 0.9f;
				}
				case 1 -> {
					ty = inv * 26f * k;
					ov = inv * 0.75f;
				}
				case 2 -> {
					sc = 1f - 0.10f * k * inv;
					ov = inv * 0.55f;
				}
				case 3 -> {
					ty = -inv * 32f * k;
					ov = inv * 0.55f;
				}
				default -> {
					sc = 1f - 0.16f * k * inv;
					ov = inv * 0.4f;
				}
			}
			MinecraftClient mc = MinecraftClient.getInstance();
			if (mc.world != null) ov *= 0.0f;
			a.overlay = Math.min(1f, ov);
			if (hasScrollWidgets(screen)) return;
			MatrixStack ms = ctx.getMatrices();
			float cx = screen.width / 2f;
			float cy = screen.height / 2f;
			ms.push();
			ms.translate(cx, cy + ty, 0f);
			ms.scale(sc, sc, 1f);
			ms.translate(-cx, -cy, 0f);
			a.transformed = true;
		} catch (Throwable t) {
			a.transformed = false;
			Guard.report("smooth-screen", t);
		}
	}

	private static void after(Screen screen, DrawContext ctx, int mx, int my, float delta) {
		Anim a = ANIMS.get(screen);
		if (a == null) return;
		try {
			if (a.transformed) {
				ctx.getMatrices().pop();
				a.transformed = false;
			}
			if (a.overlay > 0.004f) {
				int al = Math.min(255, (int) (a.overlay * 255f));
				ctx.fill(0, 0, screen.width, screen.height, al << 24);
				a.overlay = 0f;
			}
		} catch (Throwable t) {
			Guard.report("smooth-screen-after", t);
		}
	}

	/** Вызывается из MinecraftClient.setScreen: true = закрытие откладывается ради анимации. */
	public static boolean interceptSetScreen(MinecraftClient mc, Screen next) {
		try {
			if (bypass) return false;
			Screen cur = mc.currentScreen;
			if (pendingAnim != null) {
				if (cur == pendingScreen) {
					pendingAnim.next = next;
					return true;
				}
				pendingAnim = null;
				pendingScreen = null;
				return false;
			}
			if (cur == null || next != null) return false;
			if (mc.world == null || mc.player == null) return false;
			if (!(cur instanceof HandledScreen<?> || cur instanceof GameMenuScreen)) return false;
			if (!on(SmoothAnimationsModule.CLOSE)) return false;
			Anim a = ANIMS.get(cur);
			if (a == null) return false;
			a.closing = true;
			a.closeStart = System.nanoTime();
			a.next = null;
			pendingAnim = a;
			pendingScreen = cur;
			return true;
		} catch (Throwable t) {
			Guard.report("smooth-setscreen", t);
			return false;
		}
	}

	public static void tick(MinecraftClient mc) {
		try {
			if (pendingAnim != null) {
				SmoothAnimationsModule m = mod();
				float dur = m == null ? 0.1f : Math.max(0.05f, m.durSec() * 0.7f);
				boolean gone = mc.currentScreen != pendingScreen;
				if (gone || (System.nanoTime() - pendingAnim.closeStart) / 1.0e9f >= dur) {
					Screen next = pendingAnim.next;
					pendingAnim = null;
					pendingScreen = null;
					if (!gone) {
						bypass = true;
						try {
							mc.setScreen(next);
						} finally {
							bypass = false;
						}
					}
				}
			}
		} catch (Throwable t) {
			pendingAnim = null;
			pendingScreen = null;
			bypass = false;
			Guard.report("smooth-tick", t);
		}
	}

	// ------------------------------------------------------------------ список игроков (TAB)

	private static float tabP = 0f;
	private static long tabNs;
	private static boolean tabApplied;

	public static float tabProgress() {
		return tabP;
	}

	/** Раз в кадр из HUD: обновляет прогресс и дорисовывает исчезновение, когда клавишу уже отпустили. */
	public static void hudFrame(MinecraftClient mc, DrawContext ctx) {
		try {
			long now = System.nanoTime();
			float dt = tabNs == 0 ? 0.016f : Math.min(0.1f, (now - tabNs) / 1.0e9f);
			tabNs = now;
			if (!on(SmoothAnimationsModule.TAB)) {
				tabP = mc.options.playerListKey.isPressed() ? 1f : 0f;
				return;
			}
			SmoothAnimationsModule m = mod();
			float dur = Math.max(0.05f, m.durSec());
			boolean pressed = mc.options.playerListKey.isPressed() && mc.player != null;
			tabP = cl(tabP + (pressed ? 1f : -1f) * dt / dur);
			if (!pressed && tabP > 0.01f && mc.player != null && mc.world != null && !mc.options.hudHidden) {
				var sb = mc.world.getScoreboard();
				mc.inGameHud.getPlayerListHud().render(ctx, mc.getWindow().getScaledWidth(), sb, sb.getObjectiveForSlot(0));
			}
		} catch (Throwable t) {
			Guard.report("smooth-tab", t);
		}
	}

	public static void tabBegin(DrawContext ctx) {
		tabApplied = false;
		try {
			if (!on(SmoothAnimationsModule.TAB)) return;
			float p = tabP;
			if (p >= 0.999f) return;
			SmoothAnimationsModule m = mod();
			int style = m.tabStyle();
			float k = m.intensity();
			float e = style == 4 ? easeOut(3, p) : easeOut(m.easing(), p);
			float inv = 1f - e;
			float ty = 0f;
			float sc = 1f;
			switch (style) {
				case 0 -> sc = 1f - 0.03f * k * inv;
				case 1 -> ty = inv * 22f * k;
				case 2 -> sc = 1f - 0.18f * k * inv;
				case 3 -> ty = -inv * 36f * k;
				default -> sc = 1f - 0.30f * k * inv;
			}
			MinecraftClient mc = MinecraftClient.getInstance();
			float cx = mc.getWindow().getScaledWidth() / 2f;
			float cy = 10f;
			MatrixStack ms = ctx.getMatrices();
			ms.push();
			ms.translate(cx, cy + ty, 0f);
			ms.scale(sc, sc, 1f);
			ms.translate(-cx, -cy, 0f);
			RenderSystem.setShaderColor(1f, 1f, 1f, cl(e * 1.15f));
			tabApplied = true;
		} catch (Throwable t) {
			Guard.report("smooth-tab-begin", t);
		}
	}

	public static void tabEnd(DrawContext ctx) {
		if (!tabApplied) return;
		tabApplied = false;
		try {
			ctx.draw();
			RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
			ctx.getMatrices().pop();
		} catch (Throwable t) {
			RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
			Guard.report("smooth-tab-end", t);
		}
	}

	// ------------------------------------------------------------------ предметы: полёт, курсор, подсветка

	private static final class Flight {
		ItemStack stack;
		float x0, y0, x1, y1;
		long start;
		Slot dest;
	}

	private static final List<Flight> FLIGHTS = new ArrayList<>();
	private static final Map<Slot, Long> HIDDEN = new IdentityHashMap<>();
	private static Object lastHandler;
	private static ItemStack[] snap;
	private static ItemStack cursorSnap = ItemStack.EMPTY;

	private static boolean cursorActive;
	private static float curX, curY;
	private static int lastOx, lastOy;

	private static boolean same(ItemStack a, ItemStack b) {
		return a.isOf(b.getItem()) && java.util.Objects.equals(a.getNbt(), b.getNbt());
	}

	private static void resetItems() {
		FLIGHTS.clear();
		HIDDEN.clear();
		lastHandler = null;
		snap = null;
		cursorSnap = ItemStack.EMPTY;
		cursorActive = false;
	}

	/** Начало отрисовки контейнера: ищем перемещения предметов между слотами. */
	public static void handledHead(ScreenHandler handler, int ox, int oy) {
		try {
			boolean items = on(SmoothAnimationsModule.ITEMS);
			boolean cursor = on(SmoothAnimationsModule.CURSOR);
			lastOx = ox;
			lastOy = oy;
			if (!items && !cursor) {
				resetItems();
				return;
			}
			List<Slot> slots = handler.slots;
			int n = slots.size();
			if (handler != lastHandler || snap == null || snap.length != n) {
				resetItems();
				lastHandler = handler;
				snap = new ItemStack[n];
				for (int i = 0; i < n; i++) snap[i] = slots.get(i).getStack().copy();
				cursorSnap = handler.getCursorStack().copy();
				return;
			}
			ItemStack curNow = handler.getCursorStack();
			// потери и приобретения за кадр
			int[] loss = new int[n + 1];
			int[] gain = new int[n + 1];
			ItemStack[] lossItem = new ItemStack[n + 1];
			ItemStack[] gainItem = new ItemStack[n + 1];
			boolean any = false;
			for (int i = 0; i <= n; i++) {
				ItemStack prev = i == n ? cursorSnap : snap[i];
				ItemStack now = i == n ? curNow : slots.get(i).getStack();
				if (prev.isEmpty() && now.isEmpty()) continue;
				if (prev.isEmpty()) {
					gain[i] = now.getCount();
					gainItem[i] = now;
				} else if (now.isEmpty() || !same(prev, now)) {
					loss[i] = prev.getCount();
					lossItem[i] = prev;
					if (!now.isEmpty()) {
						gain[i] = now.getCount();
						gainItem[i] = now;
					}
				} else if (now.getCount() > prev.getCount()) {
					gain[i] = now.getCount() - prev.getCount();
					gainItem[i] = now;
				} else if (now.getCount() < prev.getCount()) {
					loss[i] = prev.getCount() - now.getCount();
					lossItem[i] = prev;
				}
				if (loss[i] > 0 || gain[i] > 0) any = true;
			}
			if (any) {
				long nowNs = System.nanoTime();
				for (int g = 0; g <= n; g++) {
					if (gain[g] <= 0) continue;
					for (int l = 0; l <= n && gain[g] > 0; l++) {
						if (l == g || loss[l] <= 0 || lossItem[l] == null || !same(lossItem[l], gainItem[g])) continue;
						int amount = Math.min(gain[g], loss[l]);
						gain[g] -= amount;
						loss[l] -= amount;
						if (g == n) {
							// предмет взят на курсор: курсор стартует из слота и сам плавно доезжает до мыши
							if (cursor && !cursorActive && l < n) {
								Slot src = slots.get(l);
								curX = src.x;
								curY = src.y;
								cursorActive = true;
							}
							continue;
						}
						if (!items) continue;
						Slot dst = slots.get(g);
						float x1 = ox + dst.x;
						float y1 = oy + dst.y;
						float x0;
						float y0;
						if (l == n) {
							x0 = cursorActive ? ox + curX : x1;
							y0 = cursorActive ? oy + curY : y1;
						} else {
							x0 = ox + slots.get(l).x;
							y0 = oy + slots.get(l).y;
						}
						float dx = x1 - x0;
						float dy = y1 - y0;
						if (dx * dx + dy * dy < 14f * 14f) continue;
						Flight f = new Flight();
						f.stack = gainItem[g].copy();
						f.stack.setCount(amount);
						f.x0 = x0;
						f.y0 = y0;
						f.x1 = x1;
						f.y1 = y1;
						f.start = nowNs;
						f.dest = dst;
						FLIGHTS.add(f);
						long until = nowNs + (long) (Math.max(0.05f, mod().durSec()) * 1.0e9f);
						HIDDEN.put(dst, until);
					}
				}
			}
			for (int i = 0; i < n; i++) {
				ItemStack now = slots.get(i).getStack();
				ItemStack prev = snap[i];
				if (now.getCount() != prev.getCount() || !same(now, prev) || now.isEmpty() != prev.isEmpty()) snap[i] = now.copy();
			}
			if (curNow.getCount() != cursorSnap.getCount() || !same(curNow, cursorSnap) || curNow.isEmpty() != cursorSnap.isEmpty()) {
				cursorSnap = curNow.copy();
			}
			if (curNow.isEmpty()) cursorActive = false;
		} catch (Throwable t) {
			resetItems();
			Guard.report("smooth-items", t);
		}
	}

	/** Конец отрисовки контейнера: рисуем летящие предметы поверх. */
	public static void handledTail(DrawContext ctx, TextRenderer tr) {
		try {
			if (FLIGHTS.isEmpty()) return;
			SmoothAnimationsModule m = mod();
			if (m == null) {
				FLIGHTS.clear();
				HIDDEN.clear();
				return;
			}
			float dur = Math.max(0.05f, m.durSec());
			float k = m.intensity();
			long now = System.nanoTime();
			MatrixStack ms = ctx.getMatrices();
			for (Iterator<Flight> it = FLIGHTS.iterator(); it.hasNext(); ) {
				Flight f = it.next();
				float t = (now - f.start) / 1.0e9f / dur;
				if (t >= 1f) {
					it.remove();
					HIDDEN.remove(f.dest);
					continue;
				}
				float e = ease(t);
				float x = f.x0 + (f.x1 - f.x0) * e;
				float y = f.y0 + (f.y1 - f.y0) * e - (float) Math.sin(Math.PI * e) * 10f * k;
				float sc = 1f + 0.18f * k * (float) Math.sin(Math.PI * e);
				ms.push();
				ms.translate(x + 8f, y + 8f, 300f);
				ms.scale(sc, sc, 1f);
				ms.translate(-8f, -8f, 0f);
				ctx.drawItem(f.stack, 0, 0);
				ctx.drawItemInSlot(tr, f.stack, 0, 0);
				ms.pop();
			}
		} catch (Throwable t) {
			FLIGHTS.clear();
			HIDDEN.clear();
			Guard.report("smooth-flight", t);
		}
	}

	public static boolean slotHidden(Slot s) {
		if (HIDDEN.isEmpty()) return false;
		Long until = HIDDEN.get(s);
		if (until == null) return false;
		if (System.nanoTime() >= until) {
			HIDDEN.remove(s);
			return false;
		}
		return true;
	}

	/** Позиция предмета за курсором (относительно окна контейнера). */
	public static int[] cursorPos(int tx, int ty) {
		try {
			if (!on(SmoothAnimationsModule.CURSOR)) {
				cursorActive = false;
				return new int[]{tx, ty};
			}
			float dt = dt();
			if (!cursorActive) {
				curX = tx;
				curY = ty;
				cursorActive = true;
			} else {
				float rate = 56f * mod().speed();
				float a = 1f - (float) Math.exp(-rate * dt);
				curX += (tx - curX) * a;
				curY += (ty - curY) * a;
				if (Math.abs(tx - curX) < 0.3f) curX = tx;
				if (Math.abs(ty - curY) < 0.3f) curY = ty;
			}
			return new int[]{Math.round(curX), Math.round(curY)};
		} catch (Throwable t) {
			return new int[]{tx, ty};
		}
	}

	private static float hx, hy;
	private static long hlLast;

	/** Плавная подсветка слота под мышью. true = ванильную не рисуем. */
	public static boolean highlight(DrawContext ctx, int x, int y, int z) {
		try {
			if (!on(SmoothAnimationsModule.HIGHLIGHT)) return false;
			long now = System.nanoTime();
			float dt = (now - hlLast) / 1.0e9f;
			if (dt > 0.12f) {
				hx = x;
				hy = y;
			} else {
				float a = 1f - (float) Math.exp(-34f * mod().speed() * Math.min(dt, 0.1f));
				hx += (x - hx) * a;
				hy += (y - hy) * a;
				if (Math.abs(x - hx) < 0.2f) hx = x;
				if (Math.abs(y - hy) < 0.2f) hy = y;
			}
			hlLast = now;
			int ix = Math.round(hx);
			int iy = Math.round(hy);
			ctx.fill(RenderLayer.getGuiOverlay(), ix, iy, ix + 16, iy + 16, z, 0x80FFFFFF);
			return true;
		} catch (Throwable t) {
			return false;
		}
	}

	// ------------------------------------------------------------------ плавная прокрутка списков

	/** Скорость сглаживания прокрутки (1/сек) или 0, если выключено. */
	public static float scrollRate() {
		SmoothAnimationsModule m = mod();
		return m != null && m.kindOn(SmoothAnimationsModule.SCROLL) ? 18f * m.speed() : 0f;
	}
}
