package com.flyvisual.gui;

import com.flyvisual.module.impl.ThemeSwitch;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.Locale;

import static com.flyvisual.gui.QuadBatch.TWO_PI;
import static com.flyvisual.gui.QuadBatch.col;

/**
 * Главное меню темы «Серебро»: серый фон, три скруглённые кнопки у левого края (одиночная игра, сетевая, настройки),
 * «Выход» в правом нижнем углу, повтор анимации слева внизу, ник слева вверху и время справа вверху.
 * Название FlyVisual появляется по одной букве после заставки загрузки. Все состояния считаются по реальному времени
 * и сглаживаются (экспоненциально), поэтому движения плавные на любом FPS. Мышь фон не двигает.
 */
public class SilverTitleScreen extends Screen {
	private static final Logger LOGGER = LoggerFactory.getLogger("flyvisual");
	public static volatile boolean failed;
	/** Буквы появляются один раз за запуск игры (после заставки или повтора), потом меню просто плавно проявляется. */
	private static boolean lettersPlayed;

	private static final String NAME = "FlyVisual";
	private static final Locale RU = Locale.forLanguageTag("ru");
	private static final float PI = 3.1415927f;
	private static final float HALF_PI = 1.5707964f;

	// 0 одиночная, 1 сетевая, 2 настройки, 3 выход, 4 повтор анимации, 5 ник
	private static final int COUNT = 7;
	private static final String[] LABELS = {"Одиночная игра", "Сетевая игра", "Настройки", "Выход", "Повторить анимацию", "", "Оформление"};

	private static final float REPLAY_TRIGGER = 2.4f;
	private static final float INTRO_FLASH = REPLAY_TRIGGER + IntroFx.BOOM;
	private static final float INTRO_END = INTRO_FLASH + IntroFx.FADE + 0.2f;

	private final QuadBatch fx = new QuadBatch();
	private final SilverIntro intro = new SilverIntro();
	private final float[] hover = new float[COUNT];
	private final float[] rect = new float[COUNT * 4];
	private int hovered = -1;
	private int focus = 0;

	private final long start = System.nanoTime();
	private long lastNanos = start;
	private float time;
	private float menuT;
	private boolean introOn;
	private boolean skipLetters = lettersPlayed;
	private long introStart = -1L;

	private final Text[] labels = new Text[COUNT];
	private final Text[] letters = new Text[NAME.length()];
	private final float[] letterX = new float[NAME.length()];
	private final Text subtitle = Text.literal("Во что сегодня играем?").setStyle(com.flyvisual.util.UiFont.style());
	private Text nameText;
	private String userName = "Player";
	private Text initialText;
	private Text clockTime = Text.empty();
	private Text clockDate = Text.empty();
	private int clockMinute = -1;
	private final Text footer = Text.literal("Minecraft 1.20.1  ·  FlyVisual").setStyle(com.flyvisual.util.UiFont.style());

	public SilverTitleScreen() {
		super(Text.literal(NAME));
		for (int i = 0; i < COUNT; i++) labels[i] = Text.literal(LABELS[i]).setStyle(com.flyvisual.util.UiFont.style());
		for (int i = 0; i < NAME.length(); i++) letters[i] = Text.literal(String.valueOf(NAME.charAt(i))).setStyle(com.flyvisual.util.UiFont.style());
		try {
			AccountStore.restore();
		} catch (Throwable t) {
			LOGGER.warn("FlyVisual: не удалось восстановить аккаунт", t);
		}
		refreshName();
	}

	private void refreshName() {
		MinecraftClient mc = MinecraftClient.getInstance();
		String name = mc.getSession() != null ? mc.getSession().getUsername() : "";
		userName = (name == null || name.isEmpty()) ? "Player" : name;
		nameText = Text.literal(userName).setStyle(com.flyvisual.util.UiFont.style());
		initialText = Text.literal(userName.substring(0, 1).toUpperCase(Locale.ROOT)).setStyle(com.flyvisual.util.UiFont.style());
	}

	@Override
	protected void init() {
		refreshName();
		if (textRenderer != null) {
			for (int i = 0; i < NAME.length(); i++) letterX[i] = textRenderer.getWidth(NAME.substring(0, i));
		}
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	private static float clamp01(float x) {
		return x < 0.0f ? 0.0f : (x > 1.0f ? 1.0f : x);
	}

	private static float smooth(float e0, float e1, float x) {
		float t = clamp01((x - e0) / (e1 - e0));
		return t * t * (3.0f - 2.0f * t);
	}

	/** Ширина основных кнопок (в единицах масштаба). */
	private static final float MAIN_W = 172.0f;

	private float uiScale() {
		// Масштаб считается по обеим сторонам с запасом: стопка кнопок, ник сверху и нижние кнопки
		// всегда помещаются и не налезают друг на друга при любом разрешении
		return Math.max(0.7f, Math.min(1.45f, Math.min(width / 560.0f, height / 330.0f)));
	}

	/** Плавное появление элемента через delay секунд после начала. */
	private float appear(float delay) {
		return smooth(delay, delay + 0.6f, menuT);
	}

	private void restartIntro() {
		introOn = true;
		introStart = System.nanoTime();
		intro.reset();
		lettersPlayed = false;
		skipLetters = false;
	}

	private float computeMenuT(long now) {
		if (introStart >= 0L) return (now - introStart) / 1.0e9f - INTRO_FLASH;
		long reveal = OverlaySync.revealNanos;
		boolean overlay = MinecraftClient.getInstance().getOverlay() != null;
		if (overlay && reveal < start) return -1.0f;
		if (!skipLetters && reveal >= start) return (now - reveal) / 1.0e9f;
		// Возврат в меню из другого экрана: без повтора букв, всё быстро и плавно проявляется
		return 0.5f + time * 4.0f;
	}

	// ------------------------------------------------------------------ управление

	private void activate(int i) {
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
		switch (i) {
			case 0 -> mc.setScreen(new SelectWorldScreen(this));
			case 1 -> {
				Screen next = mc.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this);
				mc.setScreen(next);
			}
			case 2 -> mc.setScreen(new OptionsScreen(this, mc.options));
			case 3 -> mc.scheduleStop();
			case 5 -> mc.setScreen(new AccountsScreen(this));
			case 6 -> mc.setScreen(new TitleSettingsScreen(this));
			default -> restartIntro();
		}
	}

	private int pick(double mx, double my) {
		if (introOn) return -1;
		for (int i = 0; i < COUNT; i++) {
			if (rect[i * 4 + 2] <= 0.0f) continue;
			float x = rect[i * 4];
			float y = rect[i * 4 + 1];
			if (mx >= x && mx <= x + rect[i * 4 + 2] && my >= y && my <= y + rect[i * 4 + 3]) return i;
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (introOn) {
			skipIntro();
			return true;
		}
		if (button == 0) {
			int i = pick(mouseX, mouseY);
			if (i >= 0) {
				activate(i);
				return true;
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	private void skipIntro() {
		float ti = (System.nanoTime() - introStart) / 1.0e9f;
		float to = REPLAY_TRIGGER + 0.3f;
		if (ti < to) introStart -= (long) ((to - ti) * 1.0e9f);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (introOn) {
			skipIntro();
			return true;
		}
		switch (keyCode) {
			case GLFW.GLFW_KEY_UP -> {
				focus = (focus + 2) % 3;
				return true;
			}
			case GLFW.GLFW_KEY_DOWN -> {
				focus = (focus + 1) % 3;
				return true;
			}
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
				activate(hovered >= 0 ? hovered : focus);
				return true;
			}
			default -> {
				return super.keyPressed(keyCode, scanCode, modifiers);
			}
		}
	}

	// ------------------------------------------------------------------ рисование

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		try {
			renderInner(ctx, mouseX, mouseY);
		} catch (Throwable t) {
			failed = true;
			LOGGER.error("FlyVisual: тема «Серебро» отключена из-за ошибки в меню, показываю классическое меню", t);
			MinecraftClient.getInstance().setScreen(new TitleScreen());
		}
	}

	private void updateClock() {
		LocalDateTime now = LocalDateTime.now();
		if (now.getMinute() == clockMinute) return;
		clockMinute = now.getMinute();
		clockTime = Text.literal(String.format(Locale.ROOT, "%02d:%02d", now.getHour(), now.getMinute())).setStyle(com.flyvisual.util.UiFont.style());
		String day = now.getDayOfWeek().getDisplayName(TextStyle.FULL, RU);
		if (!day.isEmpty()) day = Character.toUpperCase(day.charAt(0)) + day.substring(1);
		String month = now.getMonth().getDisplayName(TextStyle.FULL, RU);
		clockDate = Text.literal(day + ", " + now.getDayOfMonth() + " " + month).setStyle(com.flyvisual.util.UiFont.style());
	}

	private void renderInner(DrawContext ctx, int mouseX, int mouseY) {
		long now = System.nanoTime();
		float dt = Math.min((now - lastNanos) / 1.0e9f, 0.05f);
		lastNanos = now;
		time = (now - start) / 1.0e9f;
		updateClock();

		float ti = 0.0f;
		if (introOn) {
			ti = (now - introStart) / 1.0e9f;
			if (ti >= INTRO_END) {
				introOn = false;
				introStart = -1L;
			}
		}
		menuT = computeMenuT(now);
		if (menuT > 2.4f) lettersPlayed = true;

		if (!introOn || ti > INTRO_FLASH - 0.5f) {
			SilverBackground.draw(ctx, width, height, time);
		} else {
			ctx.fill(0, 0, width, height, 0xFF0E0F11);
		}

		float s = uiScale();
		layout(s);
		hovered = pick(mouseX, mouseY);
		if (hovered >= 0 && hovered < 3) focus = hovered;
		float k = 1.0f - (float) Math.exp(-dt * 12.0f);
		for (int i = 0; i < COUNT; i++) {
			float target = i == hovered ? 1.0f : 0.0f;
			hover[i] += (target - hover[i]) * k;
		}

		MatrixStack m = ctx.getMatrices();
		drawShapes(m, s);
		drawTexts(ctx, s);
		if (introOn) {
			float prog = clamp01(ti / REPLAY_TRIGGER);
			intro.draw(m, width, height, ti, REPLAY_TRIGGER, Math.max(0.6f, Math.min(1.7f, Math.min(width / 400.0f, height / 230.0f))),
					prog * (2.0f - prog), 0.0f);
		}
	}

	private void layout(float s) {
		float bw = MAIN_W * s;
		float bh = 34.0f * s;
		float gap = 10.0f * s;
		float x = 28.0f * s;
		float y0 = height / 2.0f - (3 * bh + 2 * gap) / 2.0f + 14.0f * s;
		for (int i = 0; i < 3; i++) set(i, x, y0 + i * (bh + gap), bw, bh);
		float sw = 108.0f * s;
		float sh = 30.0f * s;
		set(3, width - 28.0f * s - sw, height - 28.0f * s - sh, sw, sh);
		set(6, width - 28.0f * s - sw, height - 28.0f * s - 2.0f * sh - 8.0f * s, sw, sh);
		set(4, x, height - 28.0f * s - sh, 158.0f * s, sh);
		float chipW = 36.0f * s + (textRenderer != null ? textRenderer.getWidth(nameText) * 1.0f : 40.0f) + 18.0f * s;
		set(5, 28.0f * s, 24.0f * s, chipW, 30.0f * s);
	}

	private void set(int i, float x, float y, float w, float h) {
		rect[i * 4] = x;
		rect[i * 4 + 1] = y;
		rect[i * 4 + 2] = w;
		rect[i * 4 + 3] = h;
	}

	/** Скруглённый прямоугольник: центральная часть, боковые и четыре четверти круга. */
	private void round(float x, float y, float w, float h, float r, int c) {
		r = Math.min(r, Math.min(w, h) / 2.0f);
		fx.rect(x + r, y, x + w - r, y + h, c);
		fx.rect(x, y + r, x + r, y + h - r, c);
		fx.rect(x + w - r, y + r, x + w, y + h - r, c);
		fx.fan(x + r, y + r, r, r, PI, 1.5f * PI, c, c);
		fx.fan(x + w - r, y + r, r, r, 1.5f * PI, TWO_PI, c, c);
		fx.fan(x + w - r, y + h - r, r, r, 0.0f, HALF_PI, c, c);
		fx.fan(x + r, y + h - r, r, r, HALF_PI, PI, c, c);
	}

	private float slide(int i) {
		float d = i < 3 ? 0.55f + i * 0.12f : (i == 3 ? 0.9f : 1.0f);
		return appear(d);
	}

	private void drawShapes(MatrixStack m, float s) {
		fx.setTint(null);
		fx.begin(m);
		try {
			fx.additive(false);
			for (int i = 0; i < COUNT; i++) {
				float a = slide(i);
				if (a <= 0.01f || rect[i * 4 + 2] <= 0.0f) continue;
				float hv = hover[i];
				boolean main = i < 3;
				float x = rect[i * 4] - (1.0f - a) * 26.0f * s + hv * 4.0f * s;
				float y = rect[i * 4 + 1];
				float w = rect[i * 4 + 2];
				float h = rect[i * 4 + 3];
				float r = (i == 5 ? h / 2.0f : 12.0f * s);
				float focusK = main && i == focus && hovered < 0 ? 0.5f : 0.0f;
				float e = Math.max(hv, focusK);
				// Лёгкая тень, обводка, тело
				round(x - 1.0f * s, y + 2.0f * s, w + 2.0f * s, h + 2.0f * s, r + 1.0f * s, col(a * 0.22f, 0x000000));
				round(x - 1.0f, y - 1.0f, w + 2.0f, h + 2.0f, r + 1.0f, col(a * (0.10f + 0.28f * e), 0xE4E7EB));
				round(x, y, w, h, r, col(a * (0.80f + 0.12f * e), e > 0.0f ? lerp3(0x2B2E33, 0x3A3E44, e) : 0x2B2E33));
				// Светлая полоска слева у выбранной кнопки
				if (main && e > 0.02f) {
					float bh = h * 0.42f * e;
					round(x + 7.0f * s, y + h / 2.0f - bh / 2.0f, 2.2f * s, bh, 1.1f * s, col(a * e, 0xF1F3F5));
				}
				drawIcon(i, x, y, w, h, s, col(a * (0.62f + 0.38f * e), 0xF1F3F5), e);
			}
			// Тонкая линия под названием
			float la = appear(1.9f);
			if (la > 0.01f) {
				float cxm = titleCenterX();
				float half = 120.0f * s * la;
				fx.gradH(cxm - half, titleY() + 62.0f * s, cxm, titleY() + 62.0f * s + 1.0f, col(0.0f, 0xE4E7EB), col(0.4f * la, 0xE4E7EB));
				fx.gradH(cxm, titleY() + 62.0f * s, cxm + half, titleY() + 62.0f * s + 1.0f, col(0.4f * la, 0xE4E7EB), col(0.0f, 0xE4E7EB));
			}
		} finally {
			fx.flush();
		}
	}

	private static int lerp3(int c0, int c1, float t) {
		int r = (int) (((c0 >> 16) & 0xFF) + (((c1 >> 16) & 0xFF) - ((c0 >> 16) & 0xFF)) * t);
		int g = (int) (((c0 >> 8) & 0xFF) + (((c1 >> 8) & 0xFF) - ((c0 >> 8) & 0xFF)) * t);
		int b = (int) ((c0 & 0xFF) + ((c1 & 0xFF) - (c0 & 0xFF)) * t);
		return (r << 16) | (g << 8) | b;
	}

	/** Простые значки без текстур: фигура, две фигуры, шестерёнка, питание, стрелка по кругу. */
	private void drawIcon(int i, float x, float y, float w, float h, float s, int c, float e) {
		float u = h / 40.0f;
		float cx = x + (i < 3 ? 26.0f * s : (i == 3 ? 20.0f * s : 18.0f * s));
		float cy = y + h / 2.0f;
		if (i == 5) {
			fx.disc(x + h / 2.0f, cy, h / 2.0f - 3.0f * s, col(0.9f, 0xB8BDC5));
			return;
		}
		switch (i) {
			case 0 -> person(cx, cy, u, 1.0f, c);
			case 1 -> {
				int side = QuadBatch.fade(c, 0.55f);
				person(cx - 8.0f * u, cy + 2.0f * u, u, 0.62f, side);
				person(cx + 8.0f * u, cy + 2.0f * u, u, 0.62f, side);
				person(cx, cy + 1.0f * u, u, 0.8f, c);
			}
			case 2 -> {
				fx.ring(cx, cy, 4.0f * u, 7.2f * u, c);
				float rot = time * 0.45f * e;
				for (int k = 0; k < 8; k++) {
					float ang = rot + k * (TWO_PI / 8.0f);
					fx.rotRect(cx + (float) Math.cos(ang) * 8.8f * u, cy + (float) Math.sin(ang) * 8.8f * u, 1.8f * u, 2.2f * u, ang - HALF_PI, c);
				}
			}
			case 6 -> {
				// ползунки: три линии с кружками
				for (int k = 0; k < 3; k++) {
					float ly = cy + (k - 1) * 5.6f * u;
					fx.rect(cx - 7.0f * u, ly - 0.7f * u, cx + 7.0f * u, ly + 0.7f * u, QuadBatch.fade(c, 0.6f));
					float kx = cx + (k == 0 ? -2.5f : k == 1 ? 3.5f : -0.5f) * u;
					fx.disc(kx, ly, 2.2f * u, c);
				}
			}
			case 3 -> {
				fx.arc(cx, cy, 4.6f * u, 6.4f * u, -HALF_PI + 0.7f, -HALF_PI + TWO_PI - 0.7f, c, c);
				fx.rect(cx - 0.9f * u, cy - 8.0f * u, cx + 0.9f * u, cy - 0.5f * u, c);
			}
			default -> {
				float a = 0.55f;
				fx.arc(cx, cy, 5.0f * u, 6.8f * u, a, 5.4f, c, c);
				float cs = (float) Math.cos(a);
				float sn = (float) Math.sin(a);
				float px = cx + cs * 5.9f * u;
				float py = cy + sn * 5.9f * u;
				fx.tri(px + cs * 3.6f * u, py + sn * 3.6f * u, c, px - cs * 3.6f * u, py - sn * 3.6f * u, c, px + sn * 4.4f * u, py - cs * 4.4f * u, c);
			}
		}
	}

	private void person(float cx, float cy, float u, float sp, int c) {
		fx.disc(cx, cy - 6.0f * u * sp, 4.6f * u * sp, c);
		fx.fan(cx, cy + 10.5f * u * sp, 9.5f * u * sp, 8.2f * u * sp, PI, TWO_PI, c, c);
	}

	private float titleCenterX() {
		float s = uiScale();
		float left = 28.0f * s + MAIN_W * s + 24.0f * s;
		return (left + width) / 2.0f;
	}

	private float titleY() {
		return height * 0.36f;
	}

	private void drawTexts(DrawContext ctx, float s) {
		if (textRenderer == null) return;
		MatrixStack m = ctx.getMatrices();

		// Название по буквам: F, Fl, Fly ... FlyVisual
		float ts = 4.6f * s;
		float total = textRenderer.getWidth(NAME) * ts;
		float x0 = titleCenterX() - total / 2.0f;
		for (int i = 0; i < NAME.length(); i++) {
			float a = skipLetters ? appear(0.2f) : smooth(0.25f + i * 0.15f, 0.25f + i * 0.15f + 0.45f, menuT);
			int al = (int) (255.0f * a);
			if (al < 6) continue;
			m.push();
			m.translate(x0 + letterX[i] * ts, titleY() + (1.0f - a) * 10.0f * s, 0.0f);
			m.scale(ts, ts, 1.0f);
			ctx.drawText(textRenderer, letters[i], 0, 0, (al << 24) | 0xF1F3F5, false);
			m.pop();
		}
		float sa = appear(1.9f);
		if (sa > 0.04f) {
			int al = (int) (200.0f * sa);
			float ss = 1.5f * s;
			float sw = textRenderer.getWidth(subtitle) * ss;
			m.push();
			m.translate(titleCenterX() - sw / 2.0f, titleY() + 48.0f * s + (1.0f - sa) * 6.0f * s, 0.0f);
			m.scale(ss, ss, 1.0f);
			ctx.drawText(textRenderer, subtitle, 0, 0, (al << 24) | 0xA9AEB6, false);
			m.pop();
		}

		float ls = 1.1f * s;
		for (int i = 0; i < COUNT; i++) {
			float a = slide(i);
			if (a <= 0.04f || rect[i * 4 + 2] <= 0.0f) continue;
			float e = hover[i];
			float x = rect[i * 4] - (1.0f - a) * 26.0f * s + e * 4.0f * s;
			float y = rect[i * 4 + 1];
			float h = rect[i * 4 + 3];
			int al = Math.max(6, (int) (255.0f * a));
			int color = (al << 24) | (e > 0.5f ? 0xFFFFFF : 0xE4E7EB);
			if (i == 5) {
				m.push();
				m.translate(x + h + 4.0f * s, y + h / 2.0f - 4.5f * ls, 0.0f);
				m.scale(ls, ls, 1.0f);
				ctx.drawText(textRenderer, nameText, 0, 0, color, false);
				m.pop();
				m.push();
				float iw = textRenderer.getWidth(initialText) * ls;
				m.translate(x + h / 2.0f - iw / 2.0f, y + h / 2.0f - 4.5f * ls, 0.0f);
				m.scale(ls, ls, 1.0f);
				ctx.drawText(textRenderer, initialText, 0, 0, (al << 24) | 0x1B1D20, false);
				m.pop();
				continue;
			}
			float scale = i < 3 ? 1.25f * s : 1.0f * s;
			float tx = x + (i < 3 ? 50.0f * s : (i == 3 ? 40.0f * s : 36.0f * s));
			m.push();
			m.translate(tx, y + h / 2.0f - 4.5f * scale, 0.0f);
			m.scale(scale, scale, 1.0f);
			ctx.drawText(textRenderer, labels[i], 0, 0, color, false);
			m.pop();
		}

		// Время и дата справа вверху
		float ca = appear(1.2f);
		if (ca > 0.04f) {
			int al = (int) (255.0f * ca);
			float cs1 = 2.0f * s;
			float tw = textRenderer.getWidth(clockTime) * cs1;
			m.push();
			m.translate(width - 28.0f * s - tw, 22.0f * s, 0.0f);
			m.scale(cs1, cs1, 1.0f);
			ctx.drawText(textRenderer, clockTime, 0, 0, (al << 24) | 0xF1F3F5, false);
			m.pop();
			float ds = 1.0f * s;
			float dw = textRenderer.getWidth(clockDate) * ds;
			m.push();
			m.translate(width - 28.0f * s - dw, 22.0f * s + 20.0f * s, 0.0f);
			m.scale(ds, ds, 1.0f);
			ctx.drawText(textRenderer, clockDate, 0, 0, ((int) (160.0f * ca) << 24) | 0xA9AEB6, false);
			m.pop();
		}
		float fa = appear(1.6f);
		if (fa > 0.04f) {
			float fs = 0.9f * s;
			float fw = textRenderer.getWidth(footer) * fs;
			m.push();
			m.translate((width - fw) / 2.0f, height - 14.0f * s, 0.0f);
			m.scale(fs, fs, 1.0f);
			ctx.drawText(textRenderer, footer, 0, 0, ((int) (110.0f * fa) << 24) | 0xA9AEB6, false);
			m.pop();
		}
	}
}
