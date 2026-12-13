package com.flyvisual.module.impl;

import com.flyvisual.config.Theme;
import com.flyvisual.gui.UiShapes;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

/**
 * Единая система плавности интерфейса: открытие меню и окон, список игроков (TAB), перемещение предметов,
 * предмет за курсором, прокрутка списков, подсветка слота и хотбар. Сами эффекты живут в SmoothUi.
 */
public class SmoothAnimationsModule extends Module {
	public static final int MENU = 0, WINDOW = 1, CLOSE = 2, TAB = 3, ITEMS = 4, CURSOR = 5, SCROLL = 6, HIGHLIGHT = 7, HOTBAR = 8;

	private static final String[] STYLES = {"Затухание", "Подъём", "Масштаб", "Скольжение", "Всплеск"};

	private final DoubleSetting master = addToggle("Animations enabled", true);
	private final DoubleSetting menuAnim = addToggle("Main menu animation", true);
	private final DoubleSetting windowAnim = addToggle("Window open animation", true);
	private final DoubleSetting closeAnim = addToggle("Window close animation", true);
	private final DoubleSetting tabAnim = addToggle("Tab animation", true);
	private final DoubleSetting itemAnim = addToggle("Item move animation", true);
	private final DoubleSetting cursorAnim = addToggle("Cursor item smoothing", true);
	private final DoubleSetting scrollAnim = addToggle("List scrolling", true);
	private final DoubleSetting highlightAnim = addToggle("Slot highlight", true);
	private final DoubleSetting hotbarAnim = addToggle("Smooth hotbar", true);

	private final DoubleSetting speed = addSetting("Anim speed", 1.0, 0.5, 2.0, 0.1);
	private final DoubleSetting duration = addSetting("Anim duration", 240.0, 100.0, 600.0, 10.0);
	private final DoubleSetting easing = addChoice("Easing", 0, "Плавное", "Кубическое", "Экспоненциальное", "С отскоком", "Линейное");
	private final DoubleSetting intensity = addSetting("Anim intensity", 1.0, 0.2, 2.0, 0.1);
	private final DoubleSetting menuStyle = addChoice("Menu style", 1, STYLES);
	private final DoubleSetting windowStyle = addChoice("Window style", 2, STYLES);
	private final DoubleSetting tabStyle = addChoice("Tab style", 3, STYLES);

	private final DoubleSetting backOpacity = addSetting("Background opacity", 55.0, 0.0, 100.0, 5.0);
	private final DoubleSetting radius = addSetting("Corner radius", 4.0, 0.0, 8.0, 1.0);
	private final DoubleSetting scale = addSetting("Hotbar scale", 100.0, 70.0, 130.0, 5.0);
	private final DoubleSetting offhand = addToggle("Show offhand", true);
	private final DoubleSetting smooth = addToggle("Smooth selector", true);

	private float selPos = -1.0f;
	private final float[] lift = new float[9];
	private int lastSel = -1;
	private long lastNanos;

	public SmoothAnimationsModule() {
		super("Smooth Animations", "One place for all interface animations: menus, windows, TAB, items, scrolling and hotbar");
	}

	@Override
	protected boolean enabledByDefault() {
		return true;
	}

	/** Анимации не выключены общим переключателем. */
	public boolean animOn() {
		return isEnabled() && master.getBool();
	}

	public boolean kindOn(int kind) {
		if (!animOn()) return false;
		return switch (kind) {
			case MENU -> menuAnim.getBool();
			case WINDOW -> windowAnim.getBool();
			case CLOSE -> closeAnim.getBool();
			case TAB -> tabAnim.getBool();
			case ITEMS -> itemAnim.getBool();
			case CURSOR -> cursorAnim.getBool();
			case SCROLL -> scrollAnim.getBool();
			case HIGHLIGHT -> highlightAnim.getBool();
			case HOTBAR -> hotbarAnim.getBool();
			default -> false;
		};
	}

	public float speed() {
		return speed.getFloat();
	}

	/** Длительность одного перехода, секунды (с учётом скорости). */
	public float durSec() {
		return duration.getFloat() / 1000.0f / Math.max(0.1f, speed.getFloat());
	}

	public int easing() {
		return easing.getInt();
	}

	public float intensity() {
		return intensity.getFloat();
	}

	public int menuStyle() {
		return menuStyle.getInt();
	}

	public int windowStyle() {
		return windowStyle.getInt();
	}

	public int tabStyle() {
		return tabStyle.getInt();
	}

	/** Нужно ли прятать ванильный хотбар. Наш хотбар работает, пока включена функция (не в режиме наблюдателя). */
	public boolean replacesHotbar() {
		MinecraftClient mc = mc();
		return isEnabled() && hotbarAnim.getBool() && mc.player != null && !mc.player.isSpectator();
	}

	@Override
	public void renderOverlay(DrawContext ctx, float tickDelta) {
		if (!hotbarAnim.getBool()) return;
		MinecraftClient mc = mc();
		PlayerEntity player = mc.player;
		if (player == null || player.isSpectator() || mc.options.hudHidden) return;

		long now = System.nanoTime();
		float dt = lastNanos == 0 ? 0.016f : Math.min(0.1f, (now - lastNanos) / 1.0e9f);
		lastNanos = now;
		boolean anim = animOn() && smooth.getBool();
		float rate = 22.0f * speed.getFloat();

		int selected = player.getInventory().selectedSlot;
		if (selPos < 0 || !anim) {
			selPos = selected;
		} else {
			selPos += (selected - selPos) * (1.0f - (float) Math.exp(-rate * dt));
			if (Math.abs(selected - selPos) < 0.002f) selPos = selected;
		}
		// подъём выбранного предмета
		boolean liftOn = anim;
		for (int i = 0; i < 9; i++) {
			float tgt = liftOn && i == selected ? 1f : 0f;
			lift[i] += (tgt - lift[i]) * (1.0f - (float) Math.exp(-rate * 0.8f * dt));
			if (Math.abs(lift[i] - tgt) < 0.003f) lift[i] = tgt;
		}
		lastSel = selected;

		float s = scale.getFloat() / 100.0f;
		int sw = mc.getWindow().getScaledWidth();
		int sh = mc.getWindow().getScaledHeight();
		int pw = 9 * 20 + 4;
		int ph = 24;
		int px = -pw / 2;

		MatrixStack ms = ctx.getMatrices();
		ms.push();
		ms.translate(sw / 2.0f, sh - 2.0f, 0.0f);
		ms.scale(s, s, 1.0f);
		int top = -ph;
		int r = radius.getInt();
		int bg = UiShapes.mulA(0xFF101014, backOpacity.getFloat() / 100.0f);
		UiShapes.roundRect(ctx, px, top, pw, ph, r, bg);

		// выбранная ячейка: растягивается в движении (капля), затем собирается обратно
		float stretch = Math.min(1f, Math.abs(selected - selPos)) * 5f * intensity.getFloat();
		int slotX = px + 2 + Math.round(selPos * 20.0f) - (int) (stretch * 0.5f);
		int slotW = 20 + (int) stretch;
		UiShapes.roundRect(ctx, slotX, top + 2, slotW, 20, Math.max(0, r - 1), UiShapes.mulA(Theme.accent(), 0.85f));

		TextRenderer tr = mc.textRenderer;
		for (int i = 0; i < 9; i++) {
			ItemStack stack = player.getInventory().main.get(i);
			if (stack.isEmpty()) continue;
			int ix = px + 2 + i * 20 + 2;
			int iy = top + 4 - Math.round(lift[i] * 2f * intensity.getFloat());
			ctx.drawItem(stack, ix, iy);
			ctx.drawItemInSlot(tr, stack, ix, iy);
		}

		if (offhand.getBool()) {
			ItemStack off = player.getOffHandStack();
			if (!off.isEmpty()) {
				int ox = px - 26;
				UiShapes.roundRect(ctx, ox, top, 22, ph, r, bg);
				ctx.drawItem(off, ox + 3, top + 4);
				ctx.drawItemInSlot(tr, off, ox + 3, top + 4);
			}
		}
		ms.pop();
	}
}
