package com.flyvisual.gui;

import com.flyvisual.config.FlyConfig;
import com.flyvisual.config.Theme;
import net.minecraft.client.gui.DrawContext;

import java.awt.Color;
import java.util.Random;

/**
 * Стили оформления главного меню (Right Shift).
 * <p>
 * «Классика» это прежнее оформление: цвета берутся из Theme, как и раньше, ничего не заменено.
 * Остальные стили меняют палитру, фон, декор и анимации. Переключение плавное: у каждого стиля есть «вес»,
 * цвета смешиваются по весам, а декор проявляется и исчезает через прозрачность.
 * Все анимации считаются от времени и рисуются обычными прямоугольниками, текстуры не нужны.
 */
public final class MenuStyles {
	public static final int COUNT = 7;
	public static final String[] NAMES = {"Классика", "Blood", "Sakura", "Abyss", "Aurora", "Royal", "Galaxy"};
	public static final String[] DESCRIPTIONS = {
			"Классика: прежнее оформление меню, цвета берутся из «Тема меню» и выбранного цвета",
			"Blood: тёмный багрянец, мягкий пульс, капли и глаз в углу, который следит за курсором",
			"Sakura: розовая Япония, падающие лепестки и цветущая ветка",
			"Abyss: глубокое море, пузыри, лучи света и медуза",
			"Aurora: северное сияние, колышущиеся полотнища света, звёзды и снежинки",
			"Royal: чёрное с золотом, лучи света, узор ромбов, золотая пыль и блики на рамке",
			"Galaxy: звёзды трёх слоёв глубины, Млечный путь, планеты с луной и кометы"
	};

	private static final int CLASSIC = 0;
	private static final int BLOOD = 1;
	private static final int SAKURA = 2;
	private static final int ABYSS = 3;
	private static final int AURORA = 4;
	private static final int ROYAL = 5;
	private static final int GALAXY = 6;

	// Поля палитры
	private static final int P_PANEL = 0;
	private static final int P_TILE = 1;
	private static final int P_HOVER = 2;
	private static final int P_PANE = 3;
	private static final int P_OFF = 4;
	private static final int P_ACCENT = 5;
	private static final int P_TEXT = 6;
	private static final int P_DIM = 7;
	private static final int P_BG = 8;
	private static final int P_LINE = 9;
	private static final int P_BTN = 10;
	private static final int P_BTNH = 11;
	private static final int P_TEXTOFF = 12;
	private static final int P_DISABLED = 13;
	private static final int P_ACCENT2 = 14;
	private static final int FIELDS = 15;

	/** Палитры стилей. Строка 0 (Классика) каждый кадр заполняется из Theme. */
	private static final int[][] STYLE = new int[COUNT][FIELDS];
	/** Текущая смешанная палитра. */
	private static final int[] pal = new int[FIELDS];
	/** Веса стилей (сумма всегда 1). */
	private static final float[] w = new float[COUNT];

	static {
		//                 панель      плитка      наведение   правая      выключ.     акцент      текст       тусклый     фон экрана  линия       кнопка      кнопка+     выкл.текст  затемнение  акцент 2
		set(BLOOD, 0xF0150A0C, 0xFF221213, 0xFF361B1D, 0xFF190E0F, 0xFF4A2D30, 0xFFD2515A, 0xFFF3E6E4, 0xFFB59C9A, 0xB01A0A0C, 0x44D2515A, 0xFF2A1618, 0xFF41222A, 0xFFA78F8E, 0x99080405, 0xFFE08A5C);
		set(SAKURA, 0xF03A1F2D, 0xFF542A3E, 0xFF6F3752, 0xFF47232F, 0xFF7A4A5E, 0xFFFF8FB8, 0xFFFFF1F6, 0xFFE6B8CA, 0xAA2A0A1A, 0x44FFC0D8, 0xFF5E2F45, 0xFF7C405C, 0xFFDDAABD, 0x99260E1A, 0xFFFFD0E0);
		set(ABYSS, 0xF006151F, 0xFF0B2634, 0xFF133C52, 0xFF08202C, 0xFF1E4A60, 0xFF2EE6D6, 0xFFE6FBFF, 0xFF8EBCC9, 0xB0001018, 0x442EE6D6, 0xFF0E3042, 0xFF164A62, 0xFF80ACBA, 0x99021019, 0xFF7FD8FF);
		set(AURORA, 0xF006101A, 0xFF0C1A28, 0xFF14293D, 0xFF081420, 0xFF244155, 0xFF4DFFC3, 0xFFE9FFF8, 0xFF8FB6B0, 0xB0020A14, 0x444DFFC3, 0xFF0F2433, 0xFF173449, 0xFF7FA49E, 0x99030B14, 0xFFA77BFF);
		set(ROYAL, 0xF00C0A08, 0xFF17130D, 0xFF2A2214, 0xFF110E0A, 0xFF4A4030, 0xFFE8B84A, 0xFFFFF4DC, 0xFFB8A682, 0xB0100C04, 0x44E8B84A, 0xFF241C0E, 0xFF3A2D14, 0xFFA8977A, 0x99080604, 0xFFFFE08A);
		set(GALAXY, 0xF0070A1C, 0xFF0E1331, 0xFF192153, 0xFF0A0E29, 0xFF2C3567, 0xFF8E9BFF, 0xFFEBEFFF, 0xFF9CA5D8, 0xB0020410, 0x448E9BFF, 0xFF141A40, 0xFF1F2858, 0xFF8E97CA, 0x99050818, 0xFFC58CFF);
		// Классика и стартовое состояние
		fillClassic();
		w[CLASSIC] = 1.0f;
		System.arraycopy(STYLE[CLASSIC], 0, pal, 0, FIELDS);
	}

	private static void set(int style, int... v) {
		System.arraycopy(v, 0, STYLE[style], 0, FIELDS);
	}

	private MenuStyles() {
	}

	// ---------- Выбор стиля ----------

	public static int current() {
		return Math.max(0, Math.min(COUNT - 1, FlyConfig.get().menuStyle));
	}

	public static void select(int i) {
		int n = Math.max(0, Math.min(COUNT - 1, i));
		if (FlyConfig.get().menuStyle != n) {
			FlyConfig.get().menuStyle = n;
			// Новый стиль всегда начинается со своей палитры: свой цвет, выбранный раньше, сбрасывается.
			// Дальше цвет можно снова подобрать прямо в меню.
			FlyConfig.get().menuTint = false;
			FlyConfig.save();
		}
	}

	// ---------- Цвета для меню ----------

	public static int panel() {
		return pal[P_PANEL];
	}

	public static int tile() {
		return pal[P_TILE];
	}

	public static int tileHover() {
		return pal[P_HOVER];
	}

	public static int pane() {
		return pal[P_PANE];
	}

	public static int off() {
		return pal[P_OFF];
	}

	public static int accent() {
		return pal[P_ACCENT];
	}

	public static int accent2() {
		return pal[P_ACCENT2];
	}

	public static int text() {
		return pal[P_TEXT];
	}

	public static int textDim() {
		return pal[P_DIM];
	}

	public static int textOff() {
		return pal[P_TEXTOFF];
	}

	public static int line() {
		return pal[P_LINE];
	}

	public static int btn() {
		return pal[P_BTN];
	}

	public static int btnHover() {
		return pal[P_BTNH];
	}

	public static int disabled() {
		return pal[P_DISABLED];
	}

	private static void fillClassic() {
		int[] c = STYLE[CLASSIC];
		c[P_PANEL] = Theme.panelCol();
		c[P_TILE] = Theme.tileCol();
		c[P_HOVER] = Theme.tileHoverCol();
		c[P_PANE] = Theme.paneCol();
		c[P_OFF] = Theme.offCol();
		c[P_ACCENT] = Theme.accent();
		c[P_TEXT] = Theme.TEXT;
		c[P_DIM] = Theme.TEXT_DIM;
		c[P_BG] = 0x99000000;
		c[P_LINE] = 0x22FFFFFF;
		c[P_BTN] = 0xFF2A2A2E;
		c[P_BTNH] = 0xFF3A3A3E;
		c[P_TEXTOFF] = 0xFFB8B8B8;
		c[P_DISABLED] = 0x99141418;
		c[P_ACCENT2] = Theme.accent();
	}

	// ---------- Состояние и анимации ----------

	private static final long T0 = System.nanoTime();
	private static float t;
	private static float beatV;
	private static float blinkT = -1.0f;
	private static float nextBlink = 2.0f;
	private static float screenH = 270.0f;
	private static float shineT;

	private static final Random R = new Random(20261126L);
	private static final int PET = 46;
	private static final int EMB = 44;
	private static final int BUB = 36;
	private static final int STAR = 120;
	private static final int SNOW = 70;
	private static final int GOLD = 80;

	private static final float[] petX = new float[PET];
	private static final float[] petY = new float[PET];
	private static final float[] petS = new float[PET];
	private static final float[] petR = new float[PET];
	private static final float[] petRv = new float[PET];
	private static final float[] petPh = new float[PET];
	private static final float[] petV = new float[PET];

	private static final float[] emX = new float[EMB];
	private static final float[] emY = new float[EMB];
	private static final float[] emS = new float[EMB];
	private static final float[] emV = new float[EMB];
	private static final float[] emPh = new float[EMB];

	private static final float[] buX = new float[BUB];
	private static final float[] buY = new float[BUB];
	private static final float[] buS = new float[BUB];
	private static final float[] buV = new float[BUB];
	private static final float[] buPh = new float[BUB];

	private static final float[] stX = new float[STAR];
	private static final float[] stY = new float[STAR];
	private static final float[] stS = new float[STAR];
	private static final float[] stPh = new float[STAR];
	private static final float[] stV = new float[STAR];

	private static final float[] snX = new float[SNOW];
	private static final float[] snY = new float[SNOW];
	private static final float[] snS = new float[SNOW];
	private static final float[] snV = new float[SNOW];
	private static final float[] snPh = new float[SNOW];

	private static final float[] gdX = new float[GOLD];
	private static final float[] gdY = new float[GOLD];
	private static final float[] gdS = new float[GOLD];
	private static final float[] gdV = new float[GOLD];
	private static final float[] gdPh = new float[GOLD];

	private static float cmX;
	private static float cmY;
	private static float cmLife;
	private static float cmTimer = 6.0f;

	private static final float[] ssX = new float[2];
	private static final float[] ssY = new float[2];
	private static final float[] ssVX = new float[2];
	private static final float[] ssVY = new float[2];
	private static final float[] ssLife = new float[2];
	private static float ssTimer = 2.0f;

	static {
		for (int i = 0; i < PET; i++) {
			petX[i] = R.nextFloat();
			petY[i] = R.nextFloat();
			petS[i] = 2.6f + R.nextFloat() * 3.4f;
			petR[i] = R.nextFloat() * 6.28f;
			petRv[i] = (R.nextBoolean() ? 1 : -1) * (0.6f + R.nextFloat() * 1.6f);
			petPh[i] = R.nextFloat() * 6.28f;
			petV[i] = 0.035f + R.nextFloat() * 0.06f;
		}
		for (int i = 0; i < EMB; i++) {
			emX[i] = R.nextFloat();
			emY[i] = R.nextFloat();
			emS[i] = 1.0f + R.nextFloat() * 1.8f;
			emV[i] = 0.02f + R.nextFloat() * 0.05f;
			emPh[i] = R.nextFloat() * 6.28f;
		}
		for (int i = 0; i < BUB; i++) {
			buX[i] = R.nextFloat();
			buY[i] = R.nextFloat();
			buS[i] = 1.5f + R.nextFloat() * 4.5f;
			buV[i] = 0.025f + R.nextFloat() * 0.06f;
			buPh[i] = R.nextFloat() * 6.28f;
		}
		for (int i = 0; i < STAR; i++) {
			stX[i] = R.nextFloat();
			stY[i] = R.nextFloat();
			stS[i] = R.nextFloat() < 0.12f ? 2.0f : 1.0f;
			stPh[i] = R.nextFloat() * 6.28f;
			stV[i] = 0.4f + R.nextFloat() * 1.8f;
		}
		for (int i = 0; i < SNOW; i++) {
			snX[i] = R.nextFloat();
			snY[i] = R.nextFloat();
			snS[i] = R.nextFloat() < 0.2f ? 2.0f : 1.0f;
			snV[i] = 0.018f + R.nextFloat() * 0.04f;
			snPh[i] = R.nextFloat() * 6.28f;
		}
		for (int i = 0; i < GOLD; i++) {
			gdX[i] = R.nextFloat();
			gdY[i] = R.nextFloat();
			gdS[i] = R.nextFloat() < 0.15f ? 2.0f : 1.0f;
			gdV[i] = 0.012f + R.nextFloat() * 0.035f;
			gdPh[i] = R.nextFloat() * 6.28f;
		}
	}

	// ---------- Свой цвет: все стили перекрашиваются под выбранный акцент ----------

	/** Матрицы подкраски стилей (null: цвета стиля без изменений). */
	private static final float[][] TM = new float[COUNT][];
	/** Палитры стилей после подкраски. */
	private static final int[][] STYLE_T = new int[COUNT][FIELDS];
	private static int tintKey = -1;

	/** Матрица поворота оттенка на theta градусов вместе с изменением насыщенности. */
	private static float[] hueSat(float theta, float satK) {
		float rad = theta * 0.017453292f;
		float c = (float) Math.cos(rad);
		float sn = (float) Math.sin(rad);
		float k = (1.0f - c) / 3.0f;
		float q = sn * 0.57735027f;
		float[] rot = {c + k, k - q, k + q, k + q, c + k, k - q, k - q, k + q, c + k};
		float[] lum = {0.299f, 0.587f, 0.114f};
		float[] sat = new float[9];
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				sat[i * 3 + j] = (1.0f - satK) * lum[j] + (i == j ? satK : 0.0f);
			}
		}
		float[] out = new float[9];
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				float sum = 0.0f;
				for (int m = 0; m < 3; m++) sum += sat[i * 3 + m] * rot[m * 3 + j];
				out[i * 3 + j] = sum;
			}
		}
		return out;
	}

	private static int applyM(float[] m, int argb) {
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;
		int nr = clampByte(m[0] * r + m[1] * g + m[2] * b);
		int ng = clampByte(m[3] * r + m[4] * g + m[5] * b);
		int nb = clampByte(m[6] * r + m[7] * g + m[8] * b);
		return (argb & 0xFF000000) | (nr << 16) | (ng << 8) | nb;
	}

	private static float hueOf(int rgb) {
		return Color.RGBtoHSB((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, null)[0];
	}

	private static float wrapDeg(float d) {
		while (d > 180.0f) d -= 360.0f;
		while (d < -180.0f) d += 360.0f;
		return d;
	}

	/** Пересчитывает палитры, только если цвет или переключатель изменились. */
	private static void refreshTint() {
		FlyConfig cfg = FlyConfig.get();
		int rgb = cfg.accentColor & 0xFFFFFF;
		int key = cfg.menuTint ? (0x1000000 | rgb) : 0;
		if (key == tintKey) return;
		tintKey = key;
		float[] ht = Color.RGBtoHSB((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, null);
		for (int i = 1; i < COUNT; i++) {
			if (key == 0) {
				TM[i] = null;
				System.arraycopy(STYLE[i], 0, STYLE_T[i], 0, FIELDS);
				continue;
			}
			int acc = STYLE[i][P_ACCENT];
			float[] ha = Color.RGBtoHSB((acc >> 16) & 0xFF, (acc >> 8) & 0xFF, acc & 0xFF, null);
			float satK = ha[1] < 0.05f ? 1.0f : Math.min(1.25f, ht[1] / ha[1]);
			float theta = 0.0f;
			if (ht[1] > 0.08f && ha[1] > 0.05f) {
				theta = wrapDeg((ht[0] - ha[0]) * 360.0f);
				for (int it = 0; it < 3; it++) {
					float h = hueOf(applyM(hueSat(theta, satK), acc));
					theta += wrapDeg((ht[0] - h) * 360.0f);
				}
			}
			float[] m = hueSat(theta, satK);
			TM[i] = m;
			for (int f = 0; f < FIELDS; f++) {
				int c = STYLE[i][f];
				float[] hc = Color.RGBtoHSB((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, null);
				if (hc[2] < 0.5f && ht[1] > 0.08f) {
					// тёмные поверхности (панель, плитки, фон) получают оттенок выбранного цвета напрямую
					STYLE_T[i][f] = (c & 0xFF000000) | (Color.HSBtoRGB(ht[0], Math.min(1.0f, hc[1] * satK), hc[2]) & 0xFFFFFF);
				} else {
					STYLE_T[i][f] = applyM(m, c);
				}
			}
			STYLE_T[i][P_ACCENT] = 0xFF000000 | (Color.HSBtoRGB(ht[0], ht[1], Math.max(ht[2], 0.55f)) & 0xFFFFFF);
			// второй акцент: соседний оттенок, чтобы пара смотрелась согласованно
			STYLE_T[i][P_ACCENT2] = 0xFF000000 | (Color.HSBtoRGB((ht[0] + 0.08f) % 1.0f, Math.max(0.2f, ht[1] * 0.7f), 1.0f) & 0xFFFFFF);
		}
	}

	/** Включает облегчённый режим: меньше частиц и сегментов (для слабых устройств). */
	static void setLite(boolean on) {
		lite = on;
		G.setLite(on);
	}

	private static boolean lite;

	private static int liteN(int n) {
		return lite ? Math.max(1, n * 55 / 100) : n;
	}

	static MenuGfx gfx() {
		return G;
	}

	/** Вызывается каждый кадр меню: сдвигает веса стилей, смешивает палитру, двигает частицы только видимых стилей. */
	static void update(float dt) {
		t = (System.nanoTime() - T0) / 1.0e9f;
		refreshTint();
		fillClassic();
		int target = current();
		float k = 1.0f - (float) Math.exp(-dt * 5.0f);
		for (int i = 0; i < COUNT; i++) {
			float tv = i == target ? 1.0f : 0.0f;
			if (w[i] != tv) {
				w[i] += (tv - w[i]) * k;
				if (Math.abs(tv - w[i]) < 0.003f) w[i] = tv;
			}
		}
		if (w[target] == 1.0f) {
			// обычный случай: один стиль, смешивать нечего
			System.arraycopy(target == CLASSIC ? STYLE[CLASSIC] : STYLE_T[target], 0, pal, 0, FIELDS);
		} else {
			for (int f = 0; f < FIELDS; f++) {
				float a = 0.0f;
				float r = 0.0f;
				float g = 0.0f;
				float b = 0.0f;
				for (int i = 0; i < COUNT; i++) {
					float wi = w[i];
					if (wi <= 0.0f) continue;
					int c = (i == CLASSIC ? STYLE[CLASSIC] : STYLE_T[i])[f];
					a += ((c >>> 24) & 0xFF) * wi;
					r += ((c >> 16) & 0xFF) * wi;
					g += ((c >> 8) & 0xFF) * wi;
					b += (c & 0xFF) * wi;
				}
				pal[f] = (clampByte(a) << 24) | (clampByte(r) << 16) | (clampByte(g) << 8) | clampByte(b);
			}
		}

		if (w[BLOOD] > 0.0f) {
			// Пульс (два удара подряд, как сердце)
			float ph = (t % 1.15f) / 1.15f;
			beatV = clamp01((float) Math.exp(-sq((ph - 0.05f) / 0.05f)) + 0.55f * (float) Math.exp(-sq((ph - 0.27f) / 0.06f)));
			// Моргание
			if (blinkT >= 0.0f) {
				blinkT += dt / 0.24f;
				if (blinkT >= 1.0f) {
					blinkT = -1.0f;
					nextBlink = t + (R.nextFloat() < 0.2f ? 0.12f : 2.2f + R.nextFloat() * 4.0f);
				}
			} else if (t >= nextBlink) {
				blinkT = 0.0f;
			}
			for (int i = 0; i < EMB; i++) {
				emY[i] -= emV[i] * dt;
				emX[i] += (float) Math.sin(t * 1.1f + emPh[i]) * 0.008f * dt;
				if (emY[i] < -0.05f) {
					emY[i] = 1.05f;
					emX[i] = R.nextFloat();
				}
			}
		} else {
			beatV = 0.0f;
		}

		if (w[SAKURA] > 0.0f) {
			for (int i = 0; i < PET; i++) {
				petY[i] += petV[i] * dt;
				petX[i] += ((float) Math.sin(t * 0.7f + petPh[i]) * 0.035f + 0.03f) * dt;
				petR[i] += petRv[i] * dt;
				if (petY[i] > 1.06f) {
					petY[i] = -0.06f;
					petX[i] = R.nextFloat() * 1.1f - 0.1f;
				}
				if (petX[i] > 1.08f) petX[i] -= 1.16f;
			}
		}
		if (w[ABYSS] > 0.0f) {
			for (int i = 0; i < BUB; i++) {
				buY[i] -= buV[i] * dt;
				if (buY[i] < -0.05f) {
					buY[i] = 1.05f;
					buX[i] = R.nextFloat();
				}
			}
		}
		if (w[GALAXY] > 0.0f || w[AURORA] > 0.0f) {
			for (int i = 0; i < STAR; i++) {
				// три слоя глубины: дальние звёзды плывут медленнее, ближние быстрее
				float depth = 0.45f + (i % 3) * 0.4f;
				stX[i] += 0.0035f * (0.3f + stS[i] * 0.35f) * depth * dt;
				if (stX[i] > 1.02f) stX[i] -= 1.04f;
			}
		}
		if (w[GALAXY] > 0.0f) {
			ssTimer -= dt;
			for (int i = 0; i < 2; i++) {
				if (ssLife[i] > 0.0f) {
					ssLife[i] -= dt;
					ssX[i] += ssVX[i] * dt;
					ssY[i] += ssVY[i] * dt;
				} else if (ssTimer <= 0.0f && w[GALAXY] > 0.1f) {
					ssX[i] = R.nextFloat() * 0.7f;
					ssY[i] = R.nextFloat() * 0.35f;
					ssVX[i] = 0.55f + R.nextFloat() * 0.35f;
					ssVY[i] = 0.25f + R.nextFloat() * 0.2f;
					ssLife[i] = 0.9f;
					ssTimer = 2.5f + R.nextFloat() * 4.0f;
				}
			}
			// большая медленная комета с ионным хвостом
			cmTimer -= dt;
			if (cmLife > 0.0f) {
				cmLife -= dt;
				cmX += 0.085f * dt;
				cmY += 0.034f * dt;
			} else if (cmTimer <= 0.0f && w[GALAXY] > 0.1f) {
				cmX = -0.05f + R.nextFloat() * 0.3f;
				cmY = 0.02f + R.nextFloat() * 0.3f;
				cmLife = 8.0f;
				cmTimer = 14.0f + R.nextFloat() * 10.0f;
			}
		}
		if (w[AURORA] > 0.0f) {
			for (int i = 0; i < SNOW; i++) {
				snY[i] += snV[i] * dt;
				snX[i] += (float) Math.sin(t * 0.6f + snPh[i]) * 0.012f * dt;
				if (snY[i] > 1.04f) {
					snY[i] = -0.04f;
					snX[i] = R.nextFloat();
				}
			}
		}
		if (w[ROYAL] > 0.0f) {
			shineT = (shineT + dt / 7.0f) % 1.0f;
			for (int i = 0; i < GOLD; i++) {
				gdY[i] -= gdV[i] * dt;
				gdX[i] += (float) Math.sin(t * 0.5f + gdPh[i]) * 0.006f * dt;
				if (gdY[i] < -0.04f) {
					gdY[i] = 1.04f;
					gdX[i] = R.nextFloat();
				}
			}
		}
	}

	// ---------- Помощники рисования ----------

	private static int clampByte(float v) {
		return Math.max(0, Math.min(255, Math.round(v)));
	}

	private static float clamp01(float v) {
		return v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);
	}

	private static float sq(float v) {
		return v * v;
	}

	private static int ca(int argb, float m) {
		int a = Math.round(((argb >>> 24) & 0xFF) * clamp01(m));
		return (a << 24) | (argb & 0xFFFFFF);
	}

	private static int mix(int c1, int c2, float k) {
		return UiShapes.lerp(c1, c2, k);
	}

	private static float h01(int x) {
		x ^= x >>> 16;
		x *= 0x7feb352d;
		x ^= x >>> 15;
		x *= 0x846ca68b;
		x ^= x >>> 16;
		return (x & 0xFFFFFF) / 16777216.0f;
	}

	private static final MenuGfx G = new MenuGfx();

	/** Прямоугольник любого размера и поворота (центр в cx, cy). */
	private static void quad(float cx, float cy, float ww, float hh, float rot, int argb) {
		G.box(cx, cy, ww, hh, rot, argb);
	}

	private static void disc(float cx, float cy, float r, int argb) {
		G.disc(cx, cy, r, argb);
	}

	private static void halfDisc(float cx, float cy, float r, int argb) {
		G.halfDisc(cx, cy, r, argb);
	}

	/** Мягкое свечение с плавным краем. */
	private static void glow(float cx, float cy, float r, int rgb, float a) {
		G.glow(cx, cy, r * 1.15f, rgb, a * 0.55f);
	}

	private static void outline(int l, int t0, int r, int b, int argb) {
		G.outline(l, t0, r, b, argb);
	}

	// ---------- Фон экрана (за панелью) ----------

	static void drawBackground(DrawContext ctx, int sw, int sh, float a) {
		screenH = sh;
		screenWidthV = sw;
		G.begin(ctx);
		G.rect(0, 0, sw, sh, ca(pal[P_BG], a));
		for (int i = 1; i < COUNT; i++) {
			float aw = a * w[i];
			if (aw < 0.01f) continue;
			G.setTint(TM[i]);
			switch (i) {
				case BLOOD -> bgBlood(sw, sh, aw);
				case SAKURA -> bgSakura(sw, sh, aw);
				case ABYSS -> bgAbyss(sw, sh, aw);
				case AURORA -> bgAurora(sw, sh, aw);
				case ROYAL -> bgRoyal(sw, sh, aw);
				case GALAXY -> bgGalaxy(sw, sh, aw);
				default -> {
				}
			}
		}
		G.setTint(null);
		G.flush();
	}

	private static void bgBlood(int sw, int sh, float a) {
		// Багровый, но спокойный: тёмная вуаль сверху и снизу, пульс только слегка подсвечивает фон
		G.gradV(0, 0, sw, sh / 3, ca(0x50401018, a), 0x00000000);
		G.gradV(0, sh * 2 / 3, sw, sh, 0x00000000, ca(0x60200A10, a));
		G.rect(0, 0, sw, sh, ca(0x18B83040, a * beatV * 0.35f));
		// кровавый туман: два больших пятна медленно плывут и дышат в такт пульсу
		glow(sw * (0.18f + 0.05f * (float) Math.sin(t * 0.21f)), sh * 0.85f, sh * 0.62f, 0xFF7A1A28, a * (0.11f + 0.07f * beatV));
		glow(sw * (0.82f + 0.05f * (float) Math.cos(t * 0.17f)), sh * 0.2f, sh * 0.5f, 0xFF5A1420, a * (0.10f + 0.06f * beatV));
		for (int i = 0, n = liteN(EMB); i < n; i++) {
			float x = (emX[i] + (float) Math.sin(t * 0.9f + emPh[i]) * 0.012f) * sw;
			float y = emY[i] * sh;
			float fl = 0.45f + 0.55f * (float) Math.sin(t * 3.0f + emPh[i] * 2.0f);
			int c = mix(0xFFE8744A, 0xFF9A2A30, emPh[i] / 6.28f);
			quad(x, y, emS[i], emS[i], 0.0f, ca(c, a * (0.16f + 0.34f * fl * fl)));
		}
	}

	private static final int[] PETAL_COL = {0xFFFFC4D8, 0xFFFFA8C6, 0xFFFFD9E6, 0xFFF48FB1};

	private static void petals(int sw, int sh, float a, int from, int to) {
		for (int i = from; i < to; i++) {
			float flut = Math.abs((float) Math.cos(petR[i] * 0.8f + petPh[i]));
			float wd = petS[i] * (0.55f + 0.45f * flut);
			float hd = petS[i] * 0.62f;
			float x = petX[i] * sw;
			float y = petY[i] * sh;
			float edge = clamp01(Math.min(petY[i] + 0.05f, 1.05f - petY[i]) * 8.0f);
			quad(x, y, wd, hd, petR[i], ca(PETAL_COL[i & 3], a * 0.9f * edge));
		}
	}

	private static void bgSakura(int sw, int sh, float a) {
		G.gradV(0, 0, sw, sh, ca(0x38FFA6C8, a), ca(0x50300A24, a));
		float sweep = 0.5f + 0.5f * (float) Math.sin(t * 0.35f);
		G.gradV(0, 0, sw, sh / 2, ca(0x20FFD0E4, a * sweep), 0x00000000);
		// мягкое солнце и лучи, которые покачиваются
		float sx = sw * 0.1f;
		float sy = sh * 0.06f;
		glow(sx, sy, sh * 0.75f, 0xFFFFC8DC, a * (0.34f + 0.06f * (float) Math.sin(t * 0.6f)));
		for (int k = 0; k < 4; k++) {
			float ang = 0.35f + k * 0.28f + 0.07f * (float) Math.sin(t * 0.25f + k * 1.7f);
			float len = sh * 1.5f;
			float al = 0.05f + 0.035f * (float) Math.sin(t * 0.5f + k * 2.0f);
			G.line(sx, sy, sx + (float) Math.cos(ang) * len, sy + (float) Math.sin(ang) * len, 22.0f + k * 8.0f,
					ca(0xFFFFE4EE, a * Math.max(0.0f, al)), 0x00FFE4EE);
		}
		petals(sw, sh, a, 0, lite ? (PET - 8) * 55 / 100 : PET - 8);
	}

	private static void bgAbyss(int sw, int sh, float a) {
		G.gradV(0, 0, sw, sh, ca(0x5000C8D8, a), ca(0x90001018, a));
		// лучи света сверху
		for (int k = 0; k < 6; k++) {
			float x = sw * (0.08f + 0.17f * k) + (float) Math.sin(t * 0.3f + k * 1.7f) * 22.0f;
			float wd = 26.0f + 18.0f * (float) Math.sin(t * 0.5f + k);
			float al = 0.035f + 0.03f * (float) Math.sin(t * 0.7f + k * 2.1f);
			quad(x, sh * 0.42f, Math.abs(wd), sh * 1.5f, 0.3f, ca(0xFFAEEFFF, a * Math.max(0.0f, al)));
		}
		// блики света на воде: волнистые линии у поверхности
		int pts = lite ? 7 : 12;
		for (int k = 0; k < 4; k++) {
			float yb = sh * (0.05f + 0.055f * k);
			float al = 0.10f - k * 0.02f;
			float px0 = 0.0f;
			float py0 = yb + (float) Math.sin(t * 0.9f + k * 1.3f) * 3.0f;
			for (int i = 1; i <= pts; i++) {
				float px1 = sw * i / (float) pts;
				float py1 = yb + (float) Math.sin(t * 0.9f + k * 1.3f + i * 0.8f) * 3.0f + (float) Math.sin(t * 1.7f + i * 1.9f) * 1.2f;
				float fl = 0.55f + 0.45f * (float) Math.sin(t * 1.3f + i * 1.1f + k);
				G.line(px0, py0, px1, py1, 1.6f, ca(0xFFD8FBFF, a * al * fl), ca(0xFFD8FBFF, a * al * fl));
				px0 = px1;
				py0 = py1;
			}
		}
		bubbles(0, 0, sw, sh, a, liteN(BUB));
		jelly(sw * 0.2f, sh * (0.55f + 0.06f * (float) Math.sin(t * 0.5f)), 1.0f, a, 0.0f);
		jelly(sw * 0.82f, sh * (0.35f + 0.05f * (float) Math.sin(t * 0.43f + 2.0f)), 0.75f, a, 1.7f);
	}

	private static void bubbles(int x0, int y0, int bw, int bh, float a, int n) {
		for (int i = 0; i < n; i++) {
			float x = x0 + (buX[i] + (float) Math.sin(t * 0.9f + buPh[i]) * 0.012f) * bw;
			float y = y0 + buY[i] * bh;
			float s = buS[i];
			disc(x, y, s, ca(0xFF8FE8FF, a * 0.10f));
			quad(x - s * 0.35f, y - s * 0.4f, Math.max(1.0f, s * 0.35f), Math.max(1.0f, s * 0.35f), 0.0f, ca(0xFFFFFFFF, a * 0.55f));
		}
	}

	private static void jelly(float x, float y, float s, float a, float ph) {
		float pulse = 1.0f + 0.12f * (float) Math.sin(t * 1.6f + ph);
		halfDisc(x, y, 11.0f * s * pulse, ca(0xFF7FE8FF, a * 0.30f));
		halfDisc(x, y, 7.0f * s * pulse, ca(0xFFC8F8FF, a * 0.22f));
		for (int k = -2; k <= 2; k++) {
			float sw = (float) Math.sin(t * 1.4f + ph + k * 0.9f) * 3.0f * s;
			quad(x + k * 3.6f * s + sw * 0.5f, y + 11.0f * s, 1.2f, 22.0f * s, sw * 0.04f, ca(0xFF7FE8FF, a * 0.22f));
		}
	}

	// ---------- Aurora ----------

	/** Полотнища северного сияния: колонки с градиентом, высота и яркость плывут волнами. */
	private static void auroraRibbons(float x0, float y0, float aw, float ah, float a, int bands, float step) {
		int cols = (int) (aw / step) + 1;
		for (int r = 0; r < bands; r++) {
			float baseY = y0 + ah * (0.20f + 0.13f * r);
			float k1 = 0.011f * (1.0f + r * 0.31f);
			float k2 = 0.027f;
			float sp = 0.34f * (1.0f + 0.22f * r);
			float pyc = 0.0f;
			float phg = 0.0f;
			float pal = 0.0f;
			int pBot = 0;
			int pTop = 0;
			for (int c = 0; c <= cols; c++) {
				float x = x0 + c * step;
				float wave = 0.6f * (float) Math.sin(x * k1 + t * sp + r * 1.9f) + 0.4f * (float) Math.sin(x * k2 - t * 0.47f + r * 2.3f);
				float yc = baseY + wave * ah * 0.12f;
				float hgt = ah * (0.30f + 0.10f * (float) Math.sin(x * 0.019f + t * 0.4f + r));
				float br = 0.5f + 0.5f * (float) Math.sin(x * 0.043f + t * 0.9f + r * 1.7f);
				float hue = clamp01((x - x0) / aw * 0.8f + r * 0.18f + 0.12f * (float) Math.sin(t * 0.17f));
				int bottom = mix(0xFF3DFFB0, 0xFF47B8FF, hue);
				int top = mix(0xFF9A63FF, 0xFFFF7AD0, hue);
				float al = a * (0.16f + 0.28f * br * br) * (r == 0 ? 1.0f : 0.8f);
				int cb = ca(bottom, al);
				int ct = ca(top, al * 0.05f);
				if (c > 0) {
					// наклонные четырёхугольники между соседними колонками: край сияния получается плавным, без ступенек
					G.quadC(x - step, pyc - phg, pTop, x, yc - hgt, ct, x, yc + hgt * 0.10f, cb, x - step, pyc + phg * 0.10f, pBot);
					int lc0 = ca(0xFFD8FFF0, al * 0.55f);
					G.line(x - step, pyc + phg * 0.10f, x, yc + hgt * 0.10f, 1.5f, ca(0xFFD8FFF0, pal * 0.55f), lc0);
				}
				pyc = yc;
				phg = hgt;
				pal = al;
				pBot = cb;
				pTop = ct;
			}
		}
	}

	private static void bgAurora(int sw, int sh, float a) {
		G.gradV(0, 0, sw, sh, ca(0x44102058, a), ca(0x60001018, a));
		stars(0, 0, sw, sh, a * 0.8f, liteN(80));
		auroraRibbons(0, 0, sw, sh, a, lite ? 2 : 3, lite ? 10.0f : 6.0f);
		// ледяное свечение у горизонта
		G.gradV(0, sh * 0.72f, sw, sh, 0x00000000, ca(0xFF1FA89A, a * 0.20f));
		glow(sw * 0.5f, sh * 1.02f, sh * 0.8f, 0xFF39F0C8, a * (0.10f + 0.04f * (float) Math.sin(t * 0.5f)));
		// снежинки и искры льда
		for (int i = 0, n = liteN(SNOW); i < n; i++) {
			float x = (snX[i] + (float) Math.sin(t * 0.7f + snPh[i]) * 0.006f) * sw;
			float y = snY[i] * sh;
			float tw = 0.5f + 0.5f * (float) Math.sin(t * 2.2f + snPh[i] * 3.0f);
			int c = (i & 1) == 0 ? 0xFFE0FFF6 : 0xFFC8E0FF;
			quad(x, y, snS[i], snS[i], 0.0f, ca(c, a * (0.25f + 0.55f * tw)));
			if (snS[i] > 1.5f && tw > 0.85f) {
				quad(x, y, 5.0f, 1.0f, 0.0f, ca(c, a * 0.4f));
				quad(x, y, 1.0f, 5.0f, 0.0f, ca(c, a * 0.4f));
			}
		}
	}

	// ---------- Royal ----------

	private static void bgRoyal(int sw, int sh, float a) {
		G.gradV(0, 0, sw, sh, ca(0x50281A04, a), ca(0x70080502, a));
		float cx = sw * 0.5f;
		glow(cx, -sh * 0.12f, sh * 0.95f, 0xFFE8B84A, a * (0.17f + 0.03f * (float) Math.sin(t * 0.5f)));
		// лучи сверху, медленно веером покачиваются
		for (int k = 0; k < 7; k++) {
			float ang = 1.5708f + (k - 3) * 0.2f + 0.04f * (float) Math.sin(t * 0.22f + k * 1.3f);
			float len = sh * 1.7f;
			float al = 0.045f + 0.03f * (float) Math.sin(t * 0.45f + k * 1.9f);
			G.line(cx, -6.0f, cx + (float) Math.cos(ang) * len, -6.0f + (float) Math.sin(ang) * len, 26.0f + (k % 3) * 8.0f,
					ca(0xFFFFE6A8, a * Math.max(0.0f, al)), 0x00FFE6A8);
		}
		// узор ромбов в стиле арт-деко: еле заметный, по нему пробегает волна блеска
		float cell = lite ? 84.0f : 60.0f;
		int nx = (int) (sw / cell) + 2;
		int ny = (int) (sh / (cell * 0.5f)) + 2;
		for (int iy = 0; iy < ny; iy++) {
			for (int ix = 0; ix < nx; ix++) {
				float dx = (ix + (iy & 1) * 0.5f) * cell;
				float dy = iy * cell * 0.5f;
				float wave = 0.5f + 0.5f * (float) Math.sin(t * 0.9f - (dx + dy) * 0.012f);
				float sz = cell * 0.30f;
				int c = ca(0xFFE8B84A, a * (0.035f + 0.075f * wave * wave));
				G.line(dx, dy - sz, dx + sz, dy, 1.0f, c, c);
				G.line(dx + sz, dy, dx, dy + sz, 1.0f, c, c);
				G.line(dx, dy + sz, dx - sz, dy, 1.0f, c, c);
				G.line(dx - sz, dy, dx, dy - sz, 1.0f, c, c);
			}
		}
		// проход блика по экрану
		float sx = (-0.3f + 1.6f * shineT) * sw;
		G.line(sx - sh * 0.4f, sh * 1.1f, sx + sh * 0.4f, -sh * 0.1f, 40.0f, ca(0xFFFFE8B0, a * 0.02f), ca(0xFFFFE8B0, a * 0.02f));
		G.line(sx - sh * 0.4f, sh * 1.1f, sx + sh * 0.4f, -sh * 0.1f, 14.0f, ca(0xFFFFE8B0, a * 0.05f), ca(0xFFFFE8B0, a * 0.05f));
		// золотая пыль
		for (int i = 0, n = liteN(GOLD); i < n; i++) {
			float x = (gdX[i] + (float) Math.sin(t * 0.8f + gdPh[i]) * 0.008f) * sw;
			float y = gdY[i] * sh;
			float tw = 0.5f + 0.5f * (float) Math.sin(t * 2.6f + gdPh[i] * 2.0f);
			int c = (i % 3 == 0) ? 0xFFFFE9A8 : 0xFFE8B84A;
			quad(x, y, gdS[i], gdS[i], 0.0f, ca(c, a * (0.2f + 0.6f * tw * tw)));
			if (gdS[i] > 1.5f && tw > 0.8f) {
				quad(x, y, 6.0f, 1.0f, 0.0f, ca(c, a * 0.4f * tw));
				quad(x, y, 1.0f, 6.0f, 0.0f, ca(c, a * 0.4f * tw));
			}
		}
		G.gradV(0, sh * 0.8f, sw, sh, 0x00000000, ca(0xFFB88A2A, a * 0.12f));
	}

	private static void bgGalaxy(int sw, int sh, float a) {
		G.gradV(0, 0, sw, sh, ca(0x30202080, a), ca(0x40100030, a));
		// туманности: большие мягкие пятна, чуть дышат
		glow(sw * (0.25f + 0.03f * (float) Math.sin(t * 0.07f)), sh * 0.35f, sh * 0.42f, 0xFF7A3CFF, a * 0.26f);
		glow(sw * (0.78f + 0.03f * (float) Math.cos(t * 0.06f)), sh * 0.62f, sh * 0.48f, 0xFF2F6BFF, a * 0.26f);
		glow(sw * 0.55f, sh * 0.2f, sh * 0.34f, 0xFFC03CFF, a * 0.18f);
		milkyWay(sw, sh, a);
		stars(0, 0, sw, sh, a, liteN(STAR));
		// далёкая планета с кольцом, атмосферой и луной
		float pr = Math.max(8.0f, sh * 0.055f);
		float pcx = sw * 0.88f;
		float pcy = sh * (0.2f + 0.012f * (float) Math.sin(t * 0.3f));
		float rot = -0.42f;
		float rcs = (float) Math.cos(rot);
		float rsn = (float) Math.sin(rot);
		int segs = lite ? 16 : 26;
		// задняя половина кольца и луна за планетой
		float moonAng = t * 0.35f;
		float mx = pcx + (float) Math.cos(moonAng) * pr * 2.7f;
		float my = pcy + (float) Math.sin(moonAng) * pr * 0.9f - pr * 0.2f;
		boolean moonBehind = Math.sin(moonAng) < 0.0f;
		glow(pcx, pcy, pr * 2.4f, 0xFF8E9BFF, a * 0.16f);
		if (moonBehind) moon(mx, my, pr * 0.26f, a * 0.8f);
		ringArc(pcx, pcy, pr, rcs, rsn, segs, a, true);
		G.fan(pcx, pcy, pr, 0.0f, 6.2831855f, ca(0xFFB7A6FF, a * 0.62f), ca(0xFF3A2C8C, a * 0.58f));
		// полосы облаков на планете и тень с ночной стороны
		for (int k = -2; k <= 2; k++) {
			float yy = pcy + k * pr * 0.3f;
			float half = (float) Math.sqrt(Math.max(0.0f, pr * pr - sq(k * pr * 0.3f)));
			G.rect(pcx - half * 0.92f, yy - 0.5f, pcx + half * 0.92f, yy + 0.5f, ca(0xFFFFFFFF, a * 0.07f));
		}
		G.fan(pcx, pcy, pr, -0.35f, 2.6f, ca(0xFF05061A, a * 0.50f), ca(0xFF05061A, a * 0.18f));
		G.ring(pcx, pcy, pr, pr + 1.6f, ca(0xFFC8D0FF, a * 0.28f));
		ringArc(pcx, pcy, pr, rcs, rsn, segs, a, false);
		if (!moonBehind) moon(mx, my, pr * 0.26f, a);
		// вторая, маленькая планета слева
		float p2x = sw * 0.09f;
		float p2y = sh * (0.72f + 0.01f * (float) Math.sin(t * 0.25f + 1.0f));
		float p2r = Math.max(4.0f, sh * 0.022f);
		glow(p2x, p2y, p2r * 2.6f, 0xFFFF9A6A, a * 0.10f);
		G.fan(p2x, p2y, p2r, 0.0f, 6.2831855f, ca(0xFFFFB38A, a * 0.60f), ca(0xFF8A3A2A, a * 0.55f));
		G.fan(p2x, p2y, p2r, 0.3f, 3.4f, ca(0xFF05061A, a * 0.45f), ca(0xFF05061A, a * 0.15f));
		for (int i = 0; i < 2; i++) {
			if (ssLife[i] <= 0.0f) continue;
			float al = clamp01(ssLife[i] / 0.9f);
			float hx = ssX[i] * sw;
			float hy = ssY[i] * sh;
			float ang = (float) Math.atan2(ssVY[i] * sh, ssVX[i] * sw);
			float tail = 54.0f;
			quad(hx - (float) Math.cos(ang) * tail * 0.5f, hy - (float) Math.sin(ang) * tail * 0.5f, tail, 1.4f, ang, ca(0xFFBFD4FF, a * al * 0.55f));
			quad(hx, hy, 2.6f, 2.6f, 0.0f, ca(0xFFFFFFFF, a * al));
		}
		// комета: яркая голова и длинный хвост из двух слоёв
		if (cmLife > 0.0f) {
			float fadeIO = clamp01(Math.min(cmLife, 8.0f - cmLife) / 1.2f);
			float hx = cmX * sw;
			float hy = cmY * sh;
			float ang = (float) Math.atan2(0.034f * sh, 0.085f * sw);
			float tl = sh * 0.55f;
			float tx = hx - (float) Math.cos(ang) * tl;
			float ty = hy - (float) Math.sin(ang) * tl;
			G.line(hx, hy, tx, ty, 7.0f, ca(0xFF8FB4FF, a * fadeIO * 0.16f), ca(0xFF8FB4FF, 0.0f));
			G.line(hx, hy, tx, ty - 3.0f, 2.2f, ca(0xFFD8E4FF, a * fadeIO * 0.5f), ca(0xFFD8E4FF, 0.0f));
			glow(hx, hy, 9.0f, 0xFFBFD4FF, a * fadeIO * 0.9f);
			disc(hx, hy, 1.9f, ca(0xFFFFFFFF, a * fadeIO));
		}
	}

	private static void moon(float x, float y, float r, float a) {
		G.fan(x, y, r, 0.0f, 6.2831855f, ca(0xFFE8E8F4, a * 0.85f), ca(0xFF7A7A9A, a * 0.8f));
		G.fan(x, y, r, 0.4f, 3.5f, ca(0xFF05061A, a * 0.4f), ca(0xFF05061A, a * 0.12f));
	}

	/** Половина кольца: back=true задняя дуга (за планетой), false передняя. */
	private static void ringArc(float pcx, float pcy, float pr, float rcs, float rsn, int segs, float a, boolean back) {
		float lx = 0.0f;
		float ly = 0.0f;
		boolean has = false;
		int from = back ? segs / 2 : 0;
		int to = back ? segs : segs / 2;
		for (int i = from; i <= to; i++) {
			float ang = i * 6.2831855f / segs;
			float ex = (float) Math.cos(ang) * pr * 1.9f;
			float ey = (float) Math.sin(ang) * pr * 0.55f;
			float qx = pcx + ex * rcs - ey * rsn;
			float qy = pcy + ex * rsn + ey * rcs;
			if (has) {
				int c = ca(0xFFD9CCFF, a * (back ? 0.28f : 0.5f));
				G.line(lx, ly, qx, qy, 1.5f, c, c);
				int c2 = ca(0xFF9C8CFF, a * (back ? 0.14f : 0.26f));
				G.line(lx, ly - 2.2f, qx, qy - 2.2f, 1.0f, c2, c2);
			}
			lx = qx;
			ly = qy;
			has = true;
		}
	}

	/** Млечный путь: диагональная полоса мягкого света и звёздной пыли. */
	private static void milkyWay(int sw, int sh, float a) {
		int n = lite ? 9 : 16;
		float x0 = sw * -0.05f;
		float y0 = sh * 0.95f;
		float x1 = sw * 1.05f;
		float y1 = sh * 0.10f;
		for (int k = 0; k < n; k++) {
			float u = (k + 0.5f) / n;
			float cx = x0 + (x1 - x0) * u + (float) Math.sin(u * 5.0f + t * 0.05f) * sh * 0.04f;
			float cy = y0 + (y1 - y0) * u + (float) Math.cos(u * 4.0f) * sh * 0.03f;
			float rad = sh * (0.16f + 0.05f * (float) Math.sin(u * 7.0f + t * 0.08f));
			int c = mix(0xFF7A5CFF, 0xFFFF8AD8, 0.5f + 0.5f * (float) Math.sin(u * 6.0f + 1.0f));
			glow(cx, cy, rad, c, a * (0.20f + 0.08f * (float) Math.sin(t * 0.3f + k)));
			// пыль вдоль полосы
			if (!lite || (k & 1) == 0) {
				for (int j = 0; j < 4; j++) {
					float ox = (h01(k * 13 + j * 5) - 0.5f) * rad * 1.5f;
					float oy = (h01(k * 7 + j * 11 + 3) - 0.5f) * rad * 1.1f;
					float tw = 0.5f + 0.5f * (float) Math.sin(t * (0.8f + j * 0.3f) + k * 2.0f + j);
					quad(cx + ox, cy + oy, 1.0f, 1.0f, 0.0f, ca(0xFFE8E0FF, a * (0.15f + 0.4f * tw)));
				}
			}
		}
	}

	private static void stars(int x0, int y0, int bw, int bh, float a, int n) {
		for (int i = 0; i < n; i++) {
			int layer = i % 3;
			float dim = 0.55f + 0.225f * layer;
			float tw = 0.5f + 0.5f * (float) Math.sin(t * stV[i] + stPh[i]);
			float al = (0.25f + 0.75f * tw * tw) * dim;
			float x = x0 + stX[i] * bw;
			float y = y0 + stY[i] * bh;
			int c = (i % 5 == 0) ? 0xFFBFD0FF : ((i % 7 == 0) ? 0xFFFFD9F0 : 0xFFFFFFFF);
			quad(x, y, stS[i], stS[i], 0.0f, ca(c, a * al));
			if (stS[i] > 1.5f && layer == 2 && tw > 0.8f) {
				quad(x, y, 7.0f, 1.0f, 0.0f, ca(c, a * 0.35f * tw));
				quad(x, y, 1.0f, 7.0f, 0.0f, ca(c, a * 0.35f * tw));
			}
		}
	}

	// ---------- Декор внутри панели (вызывать с обрезкой по панели) ----------

	static void drawPanelDecor(DrawContext ctx, int l, int top, int r, int b, float a) {
		G.begin(ctx);
		for (int i = 1; i < COUNT; i++) {
			float aw = a * w[i];
			if (aw < 0.01f) continue;
			G.setTint(TM[i]);
			int pw = r - l;
			int ph = b - top;
			switch (i) {
				case BLOOD -> {
					G.gradV(l, top, r, top + 40, ca(0x38902030, aw), 0x00000000);
					G.gradV(l, b - 34, r, b, 0x00000000, ca(0x40401018, aw));
					veins(l, top, r, b, aw);
					drips(l, top, pw, aw);
				}
				case SAKURA -> {
					G.gradV(l, top, r, top + 46, ca(0x34FFB4D2, aw), 0x00000000);
					G.gradV(l, b - 34, r, b, 0x00000000, ca(0x30FF8FB8, aw));
				}
				case ABYSS -> {
					for (int k = 0; k < 4; k++) {
						float x = l + pw * (0.12f + 0.27f * k) + (float) Math.sin(t * 0.35f + k * 1.9f) * 18.0f;
						float al = 0.03f + 0.025f * (float) Math.sin(t * 0.8f + k * 2.3f);
						quad(x, top + ph * 0.5f, 22.0f, ph * 1.6f, 0.28f, ca(0xFFAEEFFF, aw * Math.max(0.0f, al)));
					}
					bubbles(l, top, pw, ph, aw * 0.8f, liteN(18));
					G.gradV(l, b - 40, r, b, 0x00000000, ca(0x4000A0B0, aw));
				}
				case AURORA -> {
					G.gradV(l, top, r, top + 44, ca(0x3039F0C8, aw), 0x00000000);
					auroraRibbons(l, top, pw, ph * 0.7f, aw * 0.45f, 2, lite ? 12.0f : 8.0f);
					G.gradV(l, b - 36, r, b, 0x00000000, ca(0x401FA89A, aw));
				}
				case ROYAL -> {
					G.gradV(l, top, r, top + 44, ca(0x38E8B84A, aw), 0x00000000);
					G.gradV(l, b - 34, r, b, 0x00000000, ca(0x30B88A2A, aw));
					// блик пробегает по панели по диагонали
					float sx = l - 40 + (pw + 80) * shineT;
					G.line(sx - ph * 0.5f, b, sx + ph * 0.5f, top, 18.0f, ca(0xFFFFE8B0, aw * 0.035f), ca(0xFFFFE8B0, aw * 0.035f));
					G.line(sx - ph * 0.5f, b, sx + ph * 0.5f, top, 5.0f, ca(0xFFFFE8B0, aw * 0.05f), ca(0xFFFFE8B0, aw * 0.05f));
					for (int j = 0, n = liteN(24); j < n; j++) {
						float gx = l + ((gdX[j] + (float) Math.sin(t * 0.8f + gdPh[j]) * 0.008f) % 1.0f) * pw;
						float gy = top + gdY[j] * ph;
						float tw = 0.5f + 0.5f * (float) Math.sin(t * 2.6f + gdPh[j] * 2.0f);
						quad(gx, gy, gdS[j], gdS[j], 0.0f, ca(0xFFE8B84A, aw * (0.15f + 0.45f * tw * tw)));
					}
				}
				case GALAXY -> {
					glow(l + pw * 0.8f, top + ph * 0.3f, ph * 0.55f, 0xFF6A5CFF, aw * 0.22f);
					glow(l + pw * 0.2f, top + ph * 0.85f, ph * 0.5f, 0xFFC03CFF, aw * 0.18f);
					stars(l, top, pw, ph, aw * 0.8f, liteN(55));
				}
				default -> {
				}
			}
		}
		G.setTint(null);
		G.flush();
	}

	/** Жилки в углах панели: короткие ломаные линии, которые пульсируют вместе с сердцем. */
	private static void veins(int l, int top, int r, int b, float a) {
		float al = a * (0.20f + 0.34f * beatV);
		int c = ca(0xFF7A1A22, al);
		int c2 = ca(0xFFA82A34, al * 0.8f);
		for (int corner = 0; corner < 4; corner++) {
			int sx = (corner & 1) == 0 ? 1 : -1;
			int sy = (corner & 2) == 0 ? 1 : -1;
			int ox = (corner & 1) == 0 ? l : r;
			int oy = (corner & 2) == 0 ? top : b;
			for (int br = 0; br < 3; br++) {
				int x = 0;
				int y = 0;
				int seed = corner * 31 + br * 7;
				for (int s = 0; s < 8; s++) {
					boolean horiz = h01(seed + s * 5) < 0.5f;
					int len = 4 + (int) (h01(seed + s * 11 + 3) * 9.0f);
					int nx = horiz ? x + len : x;
					int ny = horiz ? y : y + len;
					if (br == 1) {
						nx = horiz ? x + len : x + 2;
						ny = horiz ? y + 2 : y + len;
					}
					int x1 = ox + sx * Math.min(x, nx);
					int x2 = ox + sx * Math.max(x, nx);
					int y1 = oy + sy * Math.min(y, ny);
					int y2 = oy + sy * Math.max(y, ny);
					int fx1 = Math.min(x1, x2);
					int fx2 = Math.max(x1, x2) + 1;
					int fy1 = Math.min(y1, y2);
					int fy2 = Math.max(y1, y2) + 1;
					G.rect(fx1, fy1, fx2, fy2, s < 4 ? c : c2);
					x = nx;
					y = ny;
				}
			}
		}
	}

	/** Капли крови, медленно стекающие с верхнего края панели. */
	private static void drips(int l, int top, int pw, float a) {
		for (int k = 0; k < 7; k++) {
			float period = 6.0f + (k % 3) * 1.7f;
			float ph = (t / period + k * 0.37f) % 1.0f;
			float maxLen = 8.0f + (k * 5 % 12);
			float x = l + pw * (0.24f + k * 0.085f) + (k % 2) * 3;
			float len;
			float dropY = -1.0f;
			float dropA = 0.0f;
			if (ph < 0.55f) {
				float e = ph / 0.55f;
				len = maxLen * (e * e * (3.0f - 2.0f * e));
			} else if (ph < 0.75f) {
				len = maxLen;
			} else {
				float e = (ph - 0.75f) / 0.25f;
				len = maxLen * (1.0f - e);
				dropY = top + maxLen + e * 26.0f;
				dropA = 1.0f - e;
			}
			if (len > 0.5f) {
				quad(x, top + len * 0.5f, 2.0f, len, 0.0f, ca(0xFFA0101A, a * 0.9f));
				disc(x, top + len, 2.2f, ca(0xFFC0141E, a));
				quad(x - 0.6f, top + len - 0.8f, 1.0f, 1.0f, 0.0f, ca(0xFFFFB0B0, a * 0.7f));
			}
			if (dropY > 0.0f) disc(x, dropY, 2.0f, ca(0xFFB0121C, a * dropA));
		}
	}

	// ---------- Рамка вокруг панели ----------

	static void drawBorder(DrawContext ctx, int l, int top, int r, int b, float a) {
		G.begin(ctx);
		for (int i = 1; i < COUNT; i++) {
			float aw = a * w[i];
			if (aw < 0.01f) continue;
			G.setTint(TM[i]);
			switch (i) {
				case BLOOD -> {
					float p = 0.30f + 0.40f * beatV;
					outline(l - 1, top - 1, r + 1, b + 1, ca(0xFFD2515A, aw * p * 0.25f));
					outline(l, top, r, b, ca(0xFFB83A44, aw * p));
				}
				case SAKURA -> {
					outline(l, top, r, b, ca(0xFFFFA8C8, aw * 0.55f));
					float hx = l + ((t * 0.12f) % 1.0f) * (r - l);
					G.gradV(Math.round(hx) - 30, top, Math.round(hx), top + 2, 0x00FFFFFF, ca(0xFFFFE4EE, aw * 0.9f));
					G.gradV(Math.round(hx), top, Math.round(hx) + 8, top + 2, ca(0xFFFFE4EE, aw * 0.9f), 0x00FFFFFF);
				}
				case ABYSS -> {
					float p = 0.5f + 0.5f * (float) Math.sin(t * 1.1f);
					outline(l, top, r, b, ca(0xFF2EE6D6, aw * (0.30f + 0.3f * p)));
				}
				case AURORA -> {
					float p = 0.5f + 0.5f * (float) Math.sin(t * 0.9f);
					outline(l, top, r, b, ca(0xFF4DFFC3, aw * (0.30f + 0.25f * p)));
					// по краю переливается цвет: мятный уходит в фиолетовый и обратно
					float span = r - l;
					int seg = 10;
					for (int k = 0; k < seg; k++) {
						float u0 = k / (float) seg;
						float u1 = (k + 1) / (float) seg;
						float ph0 = 0.5f + 0.5f * (float) Math.sin(t * 0.8f + u0 * 5.0f);
						float ph1 = 0.5f + 0.5f * (float) Math.sin(t * 0.8f + u1 * 5.0f);
						int c0 = ca(mix(0xFF4DFFC3, 0xFFA77BFF, ph0), aw * 0.75f);
						int c1 = ca(mix(0xFF4DFFC3, 0xFFA77BFF, ph1), aw * 0.75f);
						G.gradH(l + span * u0, top, l + span * u1, top + 2, c0, c1);
						G.gradH(l + span * u0, b - 2, l + span * u1, b, c1, c0);
					}
				}
				case ROYAL -> {
					outline(l, top, r, b, ca(0xFFE8B84A, aw * 0.60f));
					outline(l + 2, top + 2, r - 2, b - 2, ca(0xFFE8B84A, aw * 0.22f));
					// уголки арт-деко с маленьким ромбом
					int gc = ca(0xFFFFE08A, aw * 0.95f);
					int s = 10;
					G.rect(l - 3, top - 3, l + s, top - 2, gc);
					G.rect(l - 3, top - 3, l - 2, top + s, gc);
					G.rect(r - s, top - 3, r + 3, top - 2, gc);
					G.rect(r + 2, top - 3, r + 3, top + s, gc);
					G.rect(l - 3, b + 2, l + s, b + 3, gc);
					G.rect(l - 3, b - s, l - 2, b + 3, gc);
					G.rect(r - s, b + 2, r + 3, b + 3, gc);
					G.rect(r + 2, b - s, r + 3, b + 3, gc);
					quad(l - 3, top - 3, 4.0f, 4.0f, 0.7854f, gc);
					quad(r + 3, top - 3, 4.0f, 4.0f, 0.7854f, gc);
					quad(l - 3, b + 3, 4.0f, 4.0f, 0.7854f, gc);
					quad(r + 3, b + 3, 4.0f, 4.0f, 0.7854f, gc);
					// золотой блик скользит по верхней и нижней кромке
					float hx = l + shineT * (r - l);
					G.gradH(Math.round(hx) - 36, top, Math.round(hx), top + 2, 0x00FFF0C8, ca(0xFFFFF0C8, aw));
					G.gradH(Math.round(hx), top, Math.round(hx) + 10, top + 2, ca(0xFFFFF0C8, aw), 0x00FFF0C8);
					float hx2 = r - shineT * (r - l);
					G.gradH(Math.round(hx2) - 10, b - 2, Math.round(hx2), b, 0x00FFF0C8, ca(0xFFFFF0C8, aw * 0.8f));
					G.gradH(Math.round(hx2), b - 2, Math.round(hx2) + 36, b, ca(0xFFFFF0C8, aw * 0.8f), 0x00FFF0C8);
				}
				case GALAXY -> {
					outline(l, top, r, b, ca(0xFF8E9BFF, aw * 0.35f));
					float per = 2.0f * ((r - l) + (b - top));
					float pos = ((t * 0.05f) % 1.0f) * per;
					float px;
					float py;
					float d = pos;
					if (d < r - l) {
						px = l + d;
						py = top;
					} else if ((d -= r - l) < b - top) {
						px = r;
						py = top + d;
					} else if ((d -= b - top) < r - l) {
						px = r - d;
						py = b;
					} else {
						d -= r - l;
						px = l;
						py = b - d;
					}
					glow(px, py, 5.0f, 0xFFBFD0FF, aw);
					disc(px, py, 1.6f, ca(0xFFFFFFFF, aw));
				}
				default -> {
				}
			}
		}
		G.setTint(null);
		G.flush();
	}

	// ---------- Передний план: глаз, ветка, лепестки ----------

	static void drawFront(DrawContext ctx, int l, int top, int r, int b, float a, float mouseX, float mouseY) {
		G.begin(ctx);
		float aw = a * w[BLOOD];
		if (aw >= 0.01f) {
			float s = clamp01((top + 5.0f) / 19.5f);
			G.setTint(TM[BLOOD]);
			if (s >= 0.45f) drawEye(r - 34.0f, top - 5.0f, s, mouseX, mouseY, aw);
		}
		aw = a * w[SAKURA];
		if (aw >= 0.01f) {
			G.setTint(TM[SAKURA]);
			drawBranch(r, top, aw);
			petals((int) (screenWidth()), (int) screenH, aw, PET - 8, PET);
		}
		G.setTint(null);
		G.flush();
	}

	private static float screenWidthV = 480.0f;

	private static float screenWidth() {
		return screenWidthV;
	}

	/** Ветка сакуры вдоль верхнего правого края панели. */
	private static void drawBranch(int r, int top, float a) {
		float[] bx = {r + 16, r - 22, r - 64, r - 104, r - 148};
		float[] by = {top - 3, top - 8, top - 4, top - 10, top - 5};
		for (int i = 0; i < 4; i++) {
			float x1 = bx[i];
			float y1 = by[i];
			float x2 = bx[i + 1];
			float y2 = by[i + 1];
			float dx = x2 - x1;
			float dy = y2 - y1;
			float len = (float) Math.sqrt(dx * dx + dy * dy);
			quad((x1 + x2) * 0.5f, (y1 + y2) * 0.5f, len + 1.0f, 2.4f - i * 0.3f, (float) Math.atan2(dy, dx), ca(0xFF4A2A22, a));
		}
		for (int i = 0; i < 5; i++) {
			float sway = (float) Math.sin(t * 0.8f + i * 1.3f) * 1.6f;
			blossom(bx[i] + sway * 0.4f, by[i] + 2.0f + sway * 0.3f, 4.6f - (i % 2) * 0.8f, t * 0.15f + i, a);
			if (i % 2 == 0) {
				blossom(bx[i] + 9.0f, by[i] - 3.0f + sway * 0.2f, 3.2f, i * 0.9f + t * 0.12f, a * 0.9f);
			}
		}
	}

	private static void blossom(float x, float y, float rad, float rot, float a) {
		for (int p = 0; p < 5; p++) {
			float ang = rot + p * 1.2566f;
			quad(x + (float) Math.cos(ang) * rad * 0.62f, y + (float) Math.sin(ang) * rad * 0.62f,
					rad * 1.05f, rad * 0.78f, ang, ca(p % 2 == 0 ? 0xFFFFB9D2 : 0xFFFFA2C2, a));
		}
		disc(x, y, rad * 0.32f, ca(0xFFE0568A, a));
	}

	/** Глаз в правом верхнем углу: моргает, следит за курсором, зрачок дышит в такт пульсу. */
	private static void drawEye(float cx, float cy, float s, float mx, float my, float a) {
		G.setXform(cx, cy, s);

		float open = blinkT < 0.0f ? 1.0f : 1.0f - (float) Math.sin(Math.PI * blinkT);
		open = clamp01(open) * (0.96f + 0.04f * beatV);
		final int rx = 18;
		final int ry = 9;

		disc(0.0f, 0.0f, 21.0f, ca(0xFFFF1010, a * (0.05f + 0.07f * beatV)));

		float ndx = Math.max(-1.0f, Math.min(1.0f, (mx - cx) / 220.0f));
		float ndy = Math.max(-1.0f, Math.min(1.0f, (my - cy) / 150.0f));
		float ix = ndx * 6.5f;
		float iy = ndy * 3.0f;
		float ri = 7.4f;
		float rp = ri * (0.40f + 0.10f * beatV);

		for (int x = -rx; x <= rx; x++) {
			float u = x / (float) rx;
			float curve = (float) Math.pow(Math.max(0.0f, 1.0f - u * u), 0.8f);
			float hh = ry * curve * open;
			int topY = Math.round(-hh);
			int botY = Math.round(hh);
			// веко
			G.rect(x, topY - 3, x + 1, topY, ca(0xFF4C0B11, a));
			G.rect(x, botY, x + 1, botY + 2, ca(0xFF3A080D, a));
			if (botY > topY) {
				float edge = (float) Math.pow(Math.abs(u), 2.2f);
				G.rect(x, topY, x + 1, botY, ca(mix(0xFFF3E8E0, 0xFFD27C7C, edge), a));
				G.rect(x, topY, x + 1, topY + Math.max(1, (botY - topY) / 3), ca(0x55000000, a));
				float dx = x - ix;
				if (Math.abs(dx) < ri) {
					float half = (float) Math.sqrt(ri * ri - dx * dx);
					int it = Math.max(topY, Math.round(iy - half));
					int ib = Math.min(botY, Math.round(iy + half));
					if (ib > it) {
						float rr = Math.abs(dx) / ri;
						float fib = h01(x * 13 + 7);
						int ic = mix(0xFFE63C2C, 0xFF6E0808, clamp01(rr * rr * 0.9f + (1.0f - fib) * 0.28f));
						if (rr > 0.86f) ic = 0xFF3A0505;
						G.rect(x, it, x + 1, ib, ca(ic, a));
						if (Math.abs(dx) < rp) {
							float pr = (float) Math.sqrt(rp * rp - dx * dx);
							int pt = Math.max(it, Math.round(iy - pr));
							int pb = Math.min(ib, Math.round(iy + pr));
							if (pb > pt) G.rect(x, pt, x + 1, pb, ca(0xFF050000, a));
						}
					}
				}
			}
			// линия века и ресницы
			G.rect(x, topY - 1, x + 1, topY, ca(0xFF0A0102, a));
			G.rect(x, botY, x + 1, botY + 1, ca(0xFF0A0102, a));
			if ((x & 3) == 0 && open > 0.12f) {
				int lash = 2 + (h01(x * 5 + 1) < 0.5f ? 1 : 0);
				G.rect(x, topY - 3 - lash, x + 1, topY - 3, ca(0xFF120204, a));
			}
		}
		// красные прожилки у уголков
		if (open > 0.5f) {
			for (int side = -1; side <= 1; side += 2) {
				for (int k = 0; k < 3; k++) {
					int vx = side * (rx - 3 - k * 2);
					int vy = (k - 1) * 3;
					float uu = vx / (float) rx;
					float hv = ry * (float) Math.pow(Math.max(0.0f, 1.0f - uu * uu), 0.8f) * open;
					if (Math.abs(vy) < hv - 1.0f) {
						int len = 5 + k * 2;
						int x1 = side < 0 ? vx : vx - len;
						int x2 = side < 0 ? vx + len : vx;
						G.rect(x1, vy, x2, vy + 1, ca(0xFFB02020, a * 0.55f));
					}
				}
			}
			float hx = ix - 2.4f;
			float hy = iy - 2.6f;
			float uh = hx / rx;
			float hhh = ry * (float) Math.pow(Math.max(0.0f, 1.0f - uh * uh), 0.8f) * open;
			if (Math.abs(hy) < hhh - 1.0f) {
				G.rect(Math.round(hx), Math.round(hy), Math.round(hx) + 2, Math.round(hy) + 2, ca(0xFFFFFFFF, a * 0.85f));
			}
		}
		G.clearXform();
	}
}
