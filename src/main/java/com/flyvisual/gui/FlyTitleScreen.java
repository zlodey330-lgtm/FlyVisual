package com.flyvisual.gui;

import com.flyvisual.module.impl.ThemeSwitch;
import net.fabricmc.loader.api.FabricLoader;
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
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.Locale;

import static com.flyvisual.gui.QuadBatch.TWO_PI;
import static com.flyvisual.gui.QuadBatch.col;
import static com.flyvisual.gui.QuadBatch.fade;
import static com.flyvisual.gui.QuadBatch.lerp;

/**
 * Главное меню: приветствие и три стеклянные круглые кнопки (настройки, одиночная игра, сетевая игра),
 * маленькая кнопка выхода, имя игрока, время и дата, кнопка повтора анимации. Фон берётся из настройки «Main Menu».
 * <p>
 * Вся графика рисуется пакетным рендером (QuadBatch): несколько вызовов на кадр вместо тысяч, поэтому FPS не падает.
 * Анимации считаются по реальному времени. Выбранная кнопка не «прыгает» назад, когда курсор между кнопками.
 */
public class FlyTitleScreen extends Screen {
	private static final Logger LOGGER = LoggerFactory.getLogger("flyvisual");

	/** Если новое меню упало с ошибкой, оно отключается до перезапуска игры, и показывается обычное. */
	public static volatile boolean failed;

	/** Название клиента в приветствии. */
	private static final String NAME = "FlyVisual";
	private static final Locale RU = Locale.forLanguageTag("ru");

	private static final float PI = 3.1415927f;
	private static final float HALF_PI = 1.5707964f;
	private static final int VIOLET = 0x9B6BFF;
	private static final int LAV = 0xEFE8FF;

	// Кнопки: 0 настройки, 1 одиночная, 2 сетевая, 3 выход (в «виртуальных» единицах, центр в середине экрана),
	// 4 повтор анимации (у нижнего угла экрана)
	private static final int COUNT = 6;
	private static final float[] BX = {-72.0f, 0.0f, 72.0f, 0.0f};
	private static final float[] BY = {32.0f, 32.0f, 32.0f, 108.0f};
	private static final float[] BASE_R = {21.0f, 21.0f, 21.0f, 11.0f, 11.0f, 11.0f};
	private static final float[] GROW = {7.0f, 7.0f, 7.0f, 3.0f, 3.0f, 3.0f};
	private static final String[] LABELS = {"Настройки", "Одиночная игра", "Сетевая игра", "Выход", "Повторить анимацию", "Цвет оформления"};

	// Повтор анимации по кнопке: та же анимация, что показывается вместо заставки Mojang
	private static final float REPLAY_TRIGGER = 2.5f;
	private static final float INTRO_FLASH = REPLAY_TRIGGER + IntroFx.BOOM;
	private static final float INTRO_END = INTRO_FLASH + IntroFx.FADE + 0.3f;
	private static final float INTRO_SKIP_TO = REPLAY_TRIGGER + 0.3f;

	private final QuadBatch fx = new QuadBatch();
	private final IntroFx introFx = new IntroFx();
	private final float[] hover = new float[COUNT];
	private final float[] focusAnim = {0.0f, 1.0f, 0.0f};
	private final float[] ripple = {-1.0f, -1.0f, -1.0f, -1.0f, -1.0f, -1.0f};
	private int focusMain = 1;
	private int hoveredIdx = -1;

	private final long start = System.nanoTime();
	private long lastNanos = start;
	private float time;
	private float menuT;
	private boolean intro;
	private final TitleSettingsButton settingsBtn = new TitleSettingsButton();
	private long introStart = -1L;

	// Тексты создаём один раз, а не каждый кадр
	private Text welcome;
	private int welcomeKey = -1;
	private float chipW;
	private float chipHover;
	private boolean pickerOpen;
	private int dragKind;
	private float pickH = 0.74f;
	private float pickS = 0.58f;
	private final Text subtitle = Text.literal("Во что сегодня играем?").setStyle(com.flyvisual.util.UiFont.style());
	private final Text[] labels = new Text[COUNT];
	private String userName;
	private Text nameText;
	private Text initialText;
	private Text clockTime = Text.empty();
	private Text clockDate = Text.empty();
	private int clockMinute = -1;
	private Text footer;
	private final Text skipHint = Text.literal("Нажми любую клавишу, чтобы пропустить").setStyle(com.flyvisual.util.UiFont.style());

	public FlyTitleScreen() {
		super(Text.literal(NAME));
		for (int i = 0; i < COUNT; i++) {
			labels[i] = Text.literal(LABELS[i]).setStyle(com.flyvisual.util.UiFont.style());
		}
		try {
			AccountStore.restore();
		} catch (Throwable t) {
			LOGGER.warn("FlyVisual: не удалось восстановить аккаунт", t);
		}
		refreshName();
	}

	/** Ник в плашке берётся из текущей сессии (после смены аккаунта обновляется). */
	private void refreshName() {
		MinecraftClient mc = MinecraftClient.getInstance();
		String name = mc.getSession() != null ? mc.getSession().getUsername() : "";
		this.userName = (name == null || name.isEmpty()) ? "Player" : name;
		this.nameText = Text.literal(userName).setStyle(com.flyvisual.util.UiFont.style());
		this.initialText = Text.literal(userName.substring(0, 1).toUpperCase(Locale.ROOT)).setStyle(com.flyvisual.util.UiFont.style());
	}

	@Override
	protected void init() {
		refreshName();
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	// ------------------------------------------------------------------ геометрия и состояние

	private float uiScale() {
		return MathHelper.clamp(Math.min(width / 400.0f, height / 230.0f), 0.6f, 1.7f);
	}

	private float originY(float s) {
		return height / 2.0f - 46.0f * s;
	}

	private float cornerX() {
		return width - 26.0f;
	}

	private float cornerY() {
		return height - 26.0f;
	}

	private float paletteX() {
		return cornerX() - 30.0f;
	}

	private static float ease(float x) {
		x = clamp01(x);
		float inv = 1.0f - x;
		return 1.0f - inv * inv * inv;
	}

	private static float easeInOut(float p) {
		return p < 0.5f ? 4.0f * p * p * p : 1.0f - (float) Math.pow(-2.0f * p + 2.0f, 3.0) / 2.0f;
	}

	private static float clamp01(float x) {
		return x < 0.0f ? 0.0f : (x > 1.0f ? 1.0f : x);
	}

	private static float smooth(float e0, float e1, float x) {
		float t = clamp01((x - e0) / (e1 - e0));
		return t * t * (3.0f - 2.0f * t);
	}

	private static float rnd(int i, int k) {
		float v = (float) Math.sin(i * 12.9898 + k * 78.233) * 43758.5453f;
		return v - (float) Math.floor(v);
	}

	private float appear(float delay) {
		return ease((menuT - delay) / 0.55f);
	}

	/** Текущий радиус кнопки. */
	private float radius(int i) {
		if (i < 3) return BASE_R[i] + GROW[i] * focusAnim[i] + 1.2f * hover[i];
		return BASE_R[i] + GROW[i] * hover[i];
	}

	/**
	 * Что под курсором. У трёх главных кнопок зоны без пустот: между ними граница посередине,
	 * поэтому курсор всегда над какой-то из них и выбор не дёргается.
	 */
	private int pick(float mouseX, float mouseY, float s, float ox, float oy) {
		if (!intro) {
			float dx = mouseX - cornerX();
			float dy = mouseY - cornerY();
			if (dx * dx + dy * dy <= 15.0f * 15.0f) return 4;
			float ex = mouseX - paletteX();
			if (ex * ex + dy * dy <= 15.0f * 15.0f) return 5;
			if (mouseX >= 14 && mouseX <= 14 + chipW && mouseY >= 12 && mouseY <= 34 && chipW > 0) return 6;
		}
		float vx = (mouseX - ox) / s;
		float vy = (mouseY - oy) / s;
		float qx = vx - BX[3];
		float qy = vy - BY[3];
		if (qx * qx + qy * qy <= 17.0f * 17.0f) return 3;
		if (vy > BY[0] - 40.0f && vy < BY[0] + 58.0f && Math.abs(vx) < 112.0f) {
			return vx < -36.0f ? 0 : (vx < 36.0f ? 1 : 2);
		}
		return -1;
	}

	// ------------------------------------------------------------------ отрисовка

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		try {
			renderInner(ctx, mouseX, mouseY);
		} catch (Throwable t) {
			failed = true;
			LOGGER.error("FlyVisual: новое главное меню отключено из-за ошибки, показываю обычное", t);
			MinecraftClient.getInstance().setScreen(new TitleScreen());
		}
	}

	private void renderInner(DrawContext ctx, int mouseX, int mouseY) {
		long now = System.nanoTime();
		float dt = Math.min((now - lastNanos) / 1.0e9f, 0.05f);
		lastNanos = now;
		time = (now - start) / 1.0e9f;

		float ti = 0.0f;
		if (intro) {
			if (introStart < 0L) introStart = now;
			ti = (now - introStart) / 1.0e9f;
			if (ti >= INTRO_END) {
				intro = false;
				introStart = -1L;
			}
		}
		menuT = computeMenuT(now);
		fx.setTint(TitleTheme.matrix());
		int themeColor = TitleTheme.color();
		if (welcomeKey != themeColor || welcome == null) {
			welcomeKey = themeColor;
			welcome = Text.literal("Добро пожаловать в ").setStyle(com.flyvisual.util.UiFont.style())
					.append(Text.literal(NAME).setStyle(com.flyvisual.util.UiFont.style().withColor(TitleTheme.map(0xC9B6FF) & 0xFFFFFF)));
		}

		// Фон (в начале интро он закрыт чёрным, поэтому не рисуем)
		if (!intro || ti > INTRO_FLASH - 0.5f) {
			BeamScene.drawAuto(ctx, width, height, mouseX, mouseY);
		} else {
			ctx.fill(0, 0, width, height, 0xFF000000);
		}

		float s = uiScale();
		float ox = width / 2.0f;
		float oy = originY(s);

		hoveredIdx = intro ? -1 : pick(mouseX, mouseY, s, ox, oy);
		if (hoveredIdx >= 0 && hoveredIdx < 3) focusMain = hoveredIdx;

		// Плавные состояния (не зависят от FPS)
		float k = 1.0f - (float) Math.exp(-dt * 14.0f);
		for (int i = 0; i < 3; i++) {
			focusAnim[i] += ((i == focusMain ? 1.0f : 0.0f) - focusAnim[i]) * k;
		}
		chipHover += ((hoveredIdx == 6 ? 1.0f : 0.0f) - chipHover) * k;
		for (int i = 0; i < COUNT; i++) {
			hover[i] += ((i == hoveredIdx ? 1.0f : 0.0f) - hover[i]) * k;
			if (ripple[i] >= 0.0f) {
				ripple[i] += dt * 1.8f;
				if (ripple[i] > 1.0f) ripple[i] = -1.0f;
			}
		}

		MatrixStack m = ctx.getMatrices();
		drawShapes(m, s, ox, oy);
		drawTexts(ctx, s, ox, oy);
		if (!intro) settingsBtn.draw(ctx, textRenderer, 14, height - 44, mouseX, mouseY, appear(0.9f), false);
		if (pickerOpen && !intro) drawPicker(ctx);
		if (intro) {
			drawIntroShapes(m, ti);
			drawIntroText(ctx, ti);
		}
	}

	// ------------------------------------------------------------------ фигуры меню

	private void drawShapes(MatrixStack m, float s, float ox, float oy) {
		fx.begin(m);
		try {
			for (int pass = 0; pass < 3; pass++) {
				// pass 0: свечение, pass 1: тела, значки и плашки, pass 2: блики и анимации
				fx.additive(pass != 1);
				m.push();
				m.translate(ox, oy, 0.0f);
				m.scale(s, s, 1.0f);
				if (pass == 0) {
					float a = appear(0.10f);
					if (a > 0.01f) {
						fx.fan(0.0f, -36.0f, 132.0f, 30.0f, 0.0f, TWO_PI, col(a * 0.11f, VIOLET), col(0.0f, VIOLET));
					}
				}
				for (int i = 0; i < 4; i++) {
					drawButton(i, pass);
				}
				m.pop();
				if (!intro) {
					drawButton(4, pass);
					drawButton(5, pass);
				}
				if (pass == 1) drawNameChip();
			}
		} finally {
			fx.flush();
		}
	}

	private void drawButton(int i, int pass) {
		float a = i >= 4 ? appear(0.9f + (i - 4) * 0.1f) : appear(0.25f + i * 0.08f);
		if (a <= 0.01f) return;
		boolean main = i < 3;
		float f = main ? focusAnim[i] : 0.0f;
		float hv = hover[i];
		float e = main ? f : hv;
		float r = radius(i) * (0.85f + 0.15f * a);
		float cx;
		float cy;
		if (i < 4) {
			cx = BX[i];
			cy = BY[i] + (1.0f - a) * 10.0f;
		} else {
			cx = i == 5 ? paletteX() : cornerX();
			cy = cornerY() + (1.0f - a) * 8.0f;
		}
		float breathe = 0.5f + 0.5f * (float) Math.sin(time * 1.5f + i * 1.3f);

		if (pass == 0) {
			float ga = a * (0.07f + 0.26f * e + 0.06f * hv + 0.03f * breathe * e);
			fx.glow(cx, cy, r * 2.3f, col(ga, VIOLET), col(0.0f, VIOLET));
			if (ripple[i] >= 0.0f) {
				float rp = ripple[i];
				float rr = r * (1.0f + 1.4f * rp);
				float ra = (1.0f - rp) * 0.6f * a;
				fx.ringBand(cx, cy, rr - 2.2f, rr, col(0.0f, 0xC9B3FF), col(ra, 0xC9B3FF));
				fx.ringBand(cx, cy, rr, rr + 2.2f, col(ra, 0xC9B3FF), col(0.0f, 0xC9B3FF));
			}
		} else if (pass == 1) {
			// Тёмное стекло: в центре чуть светлее
			fx.fan(cx, cy, r, r, 0.0f, TWO_PI, col(a * (0.30f + 0.16f * e), 0x4A3A86), col(a * (0.20f + 0.12f * e), 0x2A2055));
			// Обводка и блик на ней сверху слева
			fx.ring(cx, cy, r - 0.7f, r, col(a * (0.22f + 0.30f * e + 0.10f * hv), 0xD9CCFF));
			float hl = a * (0.35f + 0.45f * e);
			fx.arc(cx, cy, r - 1.1f, r + 0.2f, PI, 1.25f * PI, col(0.0f, 0xFFFFFF), col(hl, 0xFFFFFF));
			fx.arc(cx, cy, r - 1.1f, r + 0.2f, 1.25f * PI, 1.5f * PI, col(hl, 0xFFFFFF), col(0.0f, 0xFFFFFF));
			drawIcon(i, cx, cy, r / 24.0f, col(a * (0.65f + 0.35f * e), LAV), e);
		} else {
			// Блик на стекле
			fx.fan(cx - r * 0.30f, cy - r * 0.34f, r * 0.52f, r * 0.36f, 0.0f, TWO_PI,
					col(a * (0.10f + 0.16f * e), 0xFFFFFF), col(0.0f, 0xFFFFFF));
			// Вращающиеся штрихи вокруг выбранной кнопки
			if (main && e > 0.4f) {
				float oa = a * (e - 0.4f) / 0.6f * 0.45f;
				for (int k = 0; k < 14; k++) {
					float ang = time * 0.55f + k * (TWO_PI / 14.0f);
					fx.arc(cx, cy, r * 1.30f, r * 1.30f + 1.2f, ang, ang + 0.12f, col(oa, 0xC9B3FF), col(oa, 0xC9B3FF));
				}
			}
		}
	}

	/** Плашка с именем игрока в левом верхнем углу. */
	private void drawNameChip() {
		float a = appear(0.5f);
		if (a <= 0.01f || textRenderer == null) return;
		float x = 14.0f;
		float y = 12.0f;
		float hgt = 22.0f;
		float r = hgt / 2.0f;
		float w = hgt + 4.0f + textRenderer.getWidth(nameText) + 26.0f;
		chipW = w;
		int c = col(a * (0.34f + 0.22f * chipHover), 0x1A1233);
		fx.rect(x + r, y, x + w - r, y + hgt, c);
		fx.fan(x + r, y + r, r, r, HALF_PI, 3.0f * HALF_PI, c, c);
		fx.fan(x + w - r, y + r, r, r, -HALF_PI, HALF_PI, c, c);
		fx.fan(x + r, y + r, r - 2.5f, r - 2.5f, 0.0f, TWO_PI, col(a, 0xB48CFF), col(a, 0x7A4DFF));
		fx.ring(x + r, y + r, r - 2.5f, r - 1.7f, col(a * 0.5f, 0xFFFFFF));
		// стрелочка: намёк, что ник можно нажать
		float ax = x + w - 12.0f;
		float ay = y + r;
		int ac = col(a * (0.45f + 0.5f * chipHover), 0xEFE8FF);
		fx.tri(ax - 3.2f, ay - 1.6f, ac, ax + 3.2f, ay - 1.6f, ac, ax, ay + 2.2f, ac);
		if (chipHover > 0.02f) {
			fx.ring(x + r, y + r, r + 0.4f, r + 1.2f, col(a * 0.5f * chipHover, 0xC9B3FF));
		}
	}

	// ------------------------------------------------------------------ значки

	private void drawIcon(int i, float cx, float cy, float u, int c, float e) {
		switch (i) {
			case 0 -> {
				// Шестерёнка
				fx.ring(cx, cy, 4.1f * u, 8.2f * u, c);
				float rot = time * 0.5f * e;
				for (int k = 0; k < 8; k++) {
					float ang = rot + k * (TWO_PI / 8.0f);
					fx.rotRect(cx + (float) Math.cos(ang) * 9.6f * u, cy + (float) Math.sin(ang) * 9.6f * u,
							2.0f * u, 2.4f * u, ang - HALF_PI, c);
				}
			}
			case 1 -> person(cx, cy, u, 1.0f, c);
			case 2 -> {
				int side = fade(c, 0.6f);
				person(cx - 11.0f * u, cy + 3.0f * u, u, 0.62f, side);
				person(cx + 11.0f * u, cy + 3.0f * u, u, 0.62f, side);
				person(cx, cy + 1.0f * u, u, 0.8f, c);
			}
			case 3 -> {
				// Кнопка питания
				fx.arc(cx, cy, 5.6f * u, 7.6f * u, -HALF_PI + 0.7f, -HALF_PI + TWO_PI - 0.7f, c, c);
				fx.rect(cx - 1.0f * u, cy - 9.5f * u, cx + 1.0f * u, cy - 0.5f * u, c);
			}
			case 5 -> {
				// Палитра: круг с цветными точками
				fx.ring(cx, cy, 6.4f * u, 8.2f * u, c);
				fx.disc(cx - 3.2f * u, cy - 2.6f * u, 1.7f * u, c);
				fx.disc(cx + 3.0f * u, cy - 2.8f * u, 1.7f * u, c);
				fx.disc(cx + 3.6f * u, cy + 2.4f * u, 1.7f * u, c);
				fx.disc(cx - 2.4f * u, cy + 3.4f * u, 1.7f * u, c);
			}
			default -> {
				// Круговая стрелка: повторить
				float a = 0.55f;
				fx.arc(cx, cy, 6.0f * u, 8.0f * u, a, 5.4f, c, c);
				float cs = (float) Math.cos(a);
				float sn = (float) Math.sin(a);
				float px = cx + cs * 7.0f * u;
				float py = cy + sn * 7.0f * u;
				fx.tri(px + cs * 4.2f * u, py + sn * 4.2f * u, c,
						px - cs * 4.2f * u, py - sn * 4.2f * u, c,
						px + sn * 5.2f * u, py - cs * 5.2f * u, c);
			}
		}
	}

	/** Силуэт человека: голова и плечи. */
	private void person(float cx, float cy, float u, float sp, int c) {
		fx.disc(cx, cy - 7.0f * u * sp, 5.4f * u * sp, c);
		fx.fan(cx, cy + 12.5f * u * sp, 11.0f * u * sp, 9.5f * u * sp, PI, TWO_PI, c, c);
	}

	// ------------------------------------------------------------------ тексты меню

	private void drawTexts(DrawContext ctx, float s, float ox, float oy) {
		MatrixStack m = ctx.getMatrices();

		m.push();
		m.translate(ox, oy, 0.0f);
		m.scale(s, s, 1.0f);

		float ta = appear(0.10f);
		int alpha = (int) (255.0f * ta);
		float rise = (1.0f - ta) * 8.0f;
		if (alpha >= 8) {
			int tw = textRenderer.getWidth(welcome);
			m.push();
			m.translate(0.0f, -46.0f + rise, 0.0f);
			m.scale(1.5f, 1.5f, 1.0f);
			ctx.drawText(textRenderer, welcome, -tw / 2, 0, (alpha << 24) | 0xFFFFFF, false);
			m.pop();
		}
		int subAlpha = (int) (alpha * 0.62f);
		if (subAlpha >= 8) {
			int sw = textRenderer.getWidth(subtitle);
			m.push();
			m.translate(0.0f, -21.0f + rise, 0.0f);
			m.scale(0.9f, 0.9f, 1.0f);
			ctx.drawText(textRenderer, subtitle, -sw / 2, 0, (subAlpha << 24) | (TitleTheme.map(0xCFC6EE) & 0xFFFFFF), false);
			m.pop();
		}

		// Подписи под кнопками
		for (int i = 0; i < 4; i++) {
			float vis = (i < 3 ? focusAnim[i] : hover[i]) * (i < 3 ? appear(0.25f + i * 0.08f) : appear(0.4f));
			int la = (int) (255.0f * vis * 0.92f);
			if (la < 8) continue;
			int lw = textRenderer.getWidth(labels[i]);
			float r = radius(i);
			m.push();
			m.translate(BX[i], BY[i] + r + 7.0f + (1.0f - vis) * 3.0f, 0.0f);
			m.scale(0.9f, 0.9f, 1.0f);
			ctx.drawText(textRenderer, labels[i], -lw / 2, 0, (la << 24) | (TitleTheme.map(LAV) & 0xFFFFFF), false);
			m.pop();
		}
		m.pop();

		// Имя игрока (буква в аватаре и ник)
		float ca = appear(0.5f);
		int cAlpha = (int) (255.0f * ca);
		if (cAlpha >= 8) {
			int iw = textRenderer.getWidth(initialText);
			m.push();
			m.translate(25.0f, 23.0f, 0.0f);
			m.scale(0.9f, 0.9f, 1.0f);
			ctx.drawText(textRenderer, initialText, -iw / 2, -4, (cAlpha << 24) | 0xFFFFFF, false);
			m.pop();
			ctx.drawText(textRenderer, nameText, 40, 19, (cAlpha << 24) | (TitleTheme.map(LAV) & 0xFFFFFF), false);
		}

		// Время и дата справа вверху
		updateClock();
		float ka = appear(0.6f);
		int kAlpha = (int) (200.0f * ka);
		if (kAlpha >= 8) {
			int tw = textRenderer.getWidth(clockTime);
			m.push();
			m.translate(width - 14.0f, 10.0f, 0.0f);
			m.scale(1.6f, 1.6f, 1.0f);
			ctx.drawText(textRenderer, clockTime, -tw, 0, (kAlpha << 24) | 0xFFFFFF, false);
			m.pop();
			int dw = textRenderer.getWidth(clockDate);
			m.push();
			m.translate(width - 14.0f, 27.0f, 0.0f);
			m.scale(0.9f, 0.9f, 1.0f);
			ctx.drawText(textRenderer, clockDate, -dw, 0, (((int) (kAlpha * 0.7f)) << 24) | (TitleTheme.map(0xCFC6EE) & 0xFFFFFF), false);
			m.pop();
		}

		// Версия внизу слева
		float fa = appear(0.7f);
		int fAlpha = (int) (110.0f * fa);
		if (fAlpha >= 8) {
			if (footer == null) {
				String version = FabricLoader.getInstance().getModContainer("flyvisual")
						.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");
				footer = Text.literal(NAME + (version.isEmpty() ? "" : " " + version) + "  ·  Minecraft "
						+ MinecraftClient.getInstance().getGameVersion()).setStyle(com.flyvisual.util.UiFont.style());
			}
			ctx.drawText(textRenderer, footer, 14, height - 18, (fAlpha << 24) | 0xFFFFFF, false);
		}

		// Подпись у кнопки выбора цвета
		if (!intro && hover[5] > 0.05f && !pickerOpen) {
			int pa = (int) (255.0f * hover[5] * 0.92f);
			if (pa >= 8) {
				int pw = textRenderer.getWidth(labels[5]);
				ctx.drawText(textRenderer, labels[5], (int) (paletteX() - 20.0f - pw), (int) cornerY() - 4,
						(pa << 24) | (TitleTheme.map(LAV) & 0xFFFFFF), false);
			}
		}

		// Подпись у кнопки повтора
		if (!intro && hover[4] > 0.05f) {
			int ra = (int) (255.0f * hover[4] * 0.92f);
			if (ra >= 8) {
				int rw = textRenderer.getWidth(labels[4]);
				ctx.drawText(textRenderer, labels[4], (int) (cornerX() - 20.0f - rw), (int) cornerY() - 4, (ra << 24) | (TitleTheme.map(LAV) & 0xFFFFFF), false);
			}
		}
	}

	/** Время и дата обновляются раз в минуту, а не каждый кадр. */
	private void updateClock() {
		LocalDateTime now = LocalDateTime.now();
		int minute = now.getHour() * 60 + now.getMinute();
		if (minute == clockMinute) return;
		clockMinute = minute;
		clockTime = Text.literal(String.format(Locale.ROOT, "%02d:%02d", now.getHour(), now.getMinute())).setStyle(com.flyvisual.util.UiFont.style());
		String day = now.getDayOfWeek().getDisplayName(TextStyle.FULL, RU);
		if (!day.isEmpty()) day = Character.toUpperCase(day.charAt(0)) + day.substring(1);
		String month = now.getMonth().getDisplayName(TextStyle.FULL, RU);
		clockDate = Text.literal(day + ", " + now.getDayOfMonth() + " " + month).setStyle(com.flyvisual.util.UiFont.style());
	}

	// ------------------------------------------------------------------ интро

	private void restartIntro() {
		intro = true;
		introStart = System.nanoTime();
		introFx.reset();
		introFx.setChime(ThemeSwitch.chime());
	}

	private void skipIntro() {
		if (!intro || introStart < 0L) return;
		float ti = (System.nanoTime() - introStart) / 1.0e9f;
		if (ti < INTRO_SKIP_TO) {
			introStart -= (long) ((INTRO_SKIP_TO - ti) * 1.0e9f);
		}
	}

	/**
	 * Время для плавного появления меню. Пока заставка загрузки ещё идёт, меню скрыто; в момент её вспышки оно
	 * начинает проявляться. При повторе анимации по кнопке отсчёт идёт от вспышки повтора.
	 */
	private float computeMenuT(long now) {
		if (introStart >= 0L) return (now - introStart) / 1.0e9f - INTRO_FLASH;
		long reveal = OverlaySync.revealNanos;
		boolean overlay = MinecraftClient.getInstance().getOverlay() != null;
		if (overlay && reveal < start) return -1.0f;
		if (reveal >= start) return (now - reveal) / 1.0e9f;
		return time;
	}

	private void drawIntroShapes(MatrixStack m, float ti) {
		introFx.draw(m, width, height, ti, REPLAY_TRIGGER, uiScale(), 0.0f);
	}

	private void drawIntroText(DrawContext ctx, float ti) {
		if (ti > 0.8f && ti < INTRO_SKIP_TO) {
			int ha = (int) (110.0f * smooth(0.8f, 1.4f, ti));
			if (ha >= 8) {
				ctx.drawText(textRenderer, skipHint, (width - textRenderer.getWidth(skipHint)) / 2, height - 22,
						(ha << 24) | 0xFFFFFF, false);
			}
		}
	}

	// ------------------------------------------------------------------ управление

	private void activate(int i) {
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
		if (i < COUNT) ripple[i] = 0.0f;
		switch (i) {
			case 0 -> mc.setScreen(new OptionsScreen(this, mc.options));
			case 1 -> mc.setScreen(new SelectWorldScreen(this));
			case 2 -> {
				Screen next = mc.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this);
				mc.setScreen(next);
			}
			case 3 -> mc.scheduleStop();
			case 5 -> {
				pickerOpen = !pickerOpen;
				if (pickerOpen) syncPicker();
			}
			case 6 -> mc.setScreen(new AccountsScreen(this));
			default -> restartIntro();
		}
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (intro) {
			skipIntro();
			return true;
		}
		if (button == 0 && settingsBtn.hit(mouseX, mouseY)) {
			pickerOpen = false;
			MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
			MinecraftClient.getInstance().setScreen(new TitleSettingsScreen(this));
			return true;
		}
		if (button == 0 && pickerOpen) {
			int kind = pickerHit(mouseX, mouseY);
			if (kind > 0) {
				dragKind = kind;
				pickerDrag(mouseX, mouseY);
				return true;
			}
			if (kind < 0) return true;
			if (hoveredIdx != 5) pickerOpen = false;
		}
		if (button == 0 && hoveredIdx >= 0) {
			activate(hoveredIdx);
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
		if (dragKind > 0) {
			pickerDrag(mouseX, mouseY);
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (dragKind > 0) {
			dragKind = 0;
			com.flyvisual.config.FlyConfig.save();
			return true;
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	// ------------------------------------------------------------------ выбор цвета оформления

	private static final int PK_W = 168;
	private static final int PK_H = 78;
	private static final int[] PRESETS = {0x9B6BFF, 0x4FA8FF, 0x35D6C4, 0x5BDB6B, 0xFFC247, 0xFF7A3D, 0xFF4F6D, 0xFF6BD0};

	private int pkX() {
		return (int) (width - 14 - PK_W);
	}

	private int pkY() {
		return (int) (cornerY() - 20 - PK_H);
	}

	private void syncPicker() {
		int c = TitleTheme.color();
		float[] hsb = java.awt.Color.RGBtoHSB((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, null);
		pickH = hsb[0];
		pickS = hsb[1];
	}

	/** 1 полоса оттенка, 2 полоса насыщенности, 3 пресет (применён), -1 просто внутри панели, 0 снаружи. */
	private int pickerHit(double mx, double my) {
		int x = pkX();
		int y = pkY();
		if (mx < x || mx > x + PK_W || my < y || my > y + PK_H) return 0;
		if (my >= y + 20 && my <= y + 32) return 1;
		if (my >= y + 40 && my <= y + 50) return 2;
		if (my >= y + 58 && my <= y + 72) {
			int idx = (int) ((mx - (x + 10)) / 18.0);
			if (idx >= 0 && idx < PRESETS.length) {
				TitleTheme.setColor(PRESETS[idx] == TitleTheme.DEFAULT ? 0 : PRESETS[idx]);
				syncPicker();
				com.flyvisual.config.FlyConfig.save();
				return 3;
			}
		}
		return -1;
	}

	private void pickerDrag(double mx, double my) {
		float f = (float) Math.max(0.0, Math.min(1.0, (mx - (pkX() + 10)) / (PK_W - 20.0)));
		if (dragKind == 1) pickH = Math.min(0.999f, f);
		else if (dragKind == 2) pickS = 0.15f + 0.85f * f;
		else return;
		TitleTheme.setColor(java.awt.Color.HSBtoRGB(pickH, pickS, 1.0f) & 0xFFFFFF);
	}

	/** Панель выбора цвета рисуется без перекраски: полосы показывают настоящие цвета. */
	private void drawPicker(DrawContext ctx) {
		int x = pkX();
		int y = pkY();
		float a = Math.min(1.0f, appear(0.9f));
		fx.setTint(null);
		fx.begin(ctx.getMatrices());
		try {
			fx.additive(false);
			fx.rect(x, y, x + PK_W, y + PK_H, col(0.82f * a, 0x0C0818));
			fx.rect(x, y, x + PK_W, y + 1, col(0.35f * a, 0xFFFFFF));
			int segs = 24;
			float sw = (PK_W - 20.0f) / segs;
			for (int i = 0; i < segs; i++) {
				int c0 = 0xFF000000 | (java.awt.Color.HSBtoRGB(i / (float) segs, 0.85f, 1.0f) & 0xFFFFFF);
				int c1 = 0xFF000000 | (java.awt.Color.HSBtoRGB((i + 1) / (float) segs, 0.85f, 1.0f) & 0xFFFFFF);
				fx.gradH(x + 10 + i * sw, y + 22, x + 10 + (i + 1) * sw, y + 30, c0, c1);
			}
			int g0 = 0xFF000000 | (java.awt.Color.HSBtoRGB(pickH, 0.15f, 1.0f) & 0xFFFFFF);
			int g1 = 0xFF000000 | (java.awt.Color.HSBtoRGB(pickH, 1.0f, 1.0f) & 0xFFFFFF);
			fx.gradH(x + 10, y + 42, x + PK_W - 10, y + 49, g0, g1);
			// ползунки
			float hx = x + 10 + pickH * (PK_W - 20);
			float sx2 = x + 10 + (pickS - 0.15f) / 0.85f * (PK_W - 20);
			fx.rect(hx - 1.5f, y + 19, hx + 1.5f, y + 33, 0xFFFFFFFF);
			fx.rect(sx2 - 1.5f, y + 39, sx2 + 1.5f, y + 52, 0xFFFFFFFF);
			// пресеты
			for (int i = 0; i < PRESETS.length; i++) {
				float px = x + 18 + i * 18;
				fx.disc(px, y + 65, 6.0f, 0xFF000000 | PRESETS[i]);
			}
		} finally {
			fx.flush();
			fx.setTint(TitleTheme.matrix());
		}
		ctx.drawText(textRenderer, Text.literal("Цвет оформления").setStyle(com.flyvisual.util.UiFont.style()), x + 10, y + 8, 0xFFE8E2FF, false);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (intro) {
			skipIntro();
			return true;
		}
		switch (keyCode) {
			case GLFW.GLFW_KEY_LEFT -> {
				focusMain = Math.max(0, focusMain - 1);
				return true;
			}
			case GLFW.GLFW_KEY_RIGHT -> {
				focusMain = Math.min(2, focusMain + 1);
				return true;
			}
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
				activate(hoveredIdx >= 0 ? hoveredIdx : focusMain);
				return true;
			}
			default -> {
				return super.keyPressed(keyCode, scanCode, modifiers);
			}
		}
	}
}
