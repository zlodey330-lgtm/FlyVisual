package com.flyvisual.util;

/**
 * Параметры шейдерного неба: чистая математика без Minecraft. Из режима, времени и состояния мира
 * получается набор vec4 для шейдера sky_shader (см. SkyShader). Здесь же лежит таблица режимов.
 */
public final class SkyParams {
	private SkyParams() {
	}

	// ---- флаги особенностей ----
	static final int STARS_DAY = 1, AURORA = 2, NEBULA = 4, PLANET = 8, LIGHTNING = 16, SHIMMER = 32, HAZE = 64,
			MILKY = 128, SHOOT = 256, RING = 512, THEME = 1024, EMBER = 2048, GLITTER = 4096, RETROGRID = 8192;
	static final int SUN_NONE = 0, SUN_DISC = 1, SUN_ECLIPSE = 2, SUN_RETRO = 3, SUN_TWIN = 4, SUN_MOON = 5, SUN_SOFT = 6;

	static final class Mode {
		String name;
		float[] hor, mid, zen, cl, cs, sunCol, starCol;
		boolean follow;
		float night, cover, scale, stretch, speed, soft, sunAz, sunEl, sunR;
		int sun, stars, flags;
	}

	static float[] c(float r, float g, float b) {
		return new float[]{r, g, b};
	}

	static Mode m(String name, float[] hor, float[] mid, float[] zen, float[] cl, float[] cs, boolean follow, float night,
						  float cover, float scale, float stretch, float speed, float soft,
						  int sun, float sunAz, float sunEl, float sunR, float[] sunCol, int stars, float[] starCol, int flags) {
		Mode o = new Mode();
		o.name = name; o.hor = hor; o.mid = mid; o.zen = zen; o.cl = cl; o.cs = cs; o.follow = follow; o.night = night;
		o.cover = cover; o.scale = scale; o.stretch = stretch; o.speed = speed; o.soft = soft;
		o.sun = sun; o.sunAz = sunAz; o.sunEl = sunEl; o.sunR = sunR; o.sunCol = sunCol; o.stars = stars; o.starCol = starCol; o.flags = flags;
		return o;
	}

	static final float[] WHITE = c(1, 1, 1);
	static final Mode[] MODES = {
			m("Кинематографичный день", c(0.74f, 0.86f, 0.98f), c(0.36f, 0.6f, 0.94f), c(0.13f, 0.32f, 0.74f), c(1f, 0.99f, 0.97f), c(0.58f, 0.64f, 0.78f),
					true, 0f, 0.5f, 1.7f, 1f, 1f, 0.2f, SUN_DISC, 0f, 0f, 0.07f, c(1f, 0.93f, 0.75f), 260, WHITE, 0),
			m("Золотой час", c(1f, 0.74f, 0.38f), c(0.93f, 0.5f, 0.46f), c(0.27f, 0.28f, 0.56f), c(1f, 0.84f, 0.6f), c(0.5f, 0.3f, 0.45f),
					false, 0f, 0.55f, 1.5f, 2.2f, 0.7f, 0.3f, SUN_DISC, 0.0f, 0.17f, 0.11f, c(1f, 0.78f, 0.45f), 0, WHITE, 0),
			m("Северное сияние", c(0.05f, 0.14f, 0.2f), c(0.02f, 0.06f, 0.14f), c(0.01f, 0.02f, 0.07f), c(0.35f, 0.6f, 0.65f), c(0.03f, 0.07f, 0.12f),
					false, 1f, 0.22f, 1.4f, 2.5f, 0.5f, 0.35f, SUN_NONE, 0f, 0f, 0f, WHITE, 380, c(0.85f, 0.92f, 1f), AURORA | SHOOT),
			m("Космическая туманность", c(0.1f, 0.04f, 0.16f), c(0.04f, 0.02f, 0.1f), c(0.01f, 0.005f, 0.04f), WHITE, WHITE,
					false, 1f, 0f, 1f, 1f, 1f, 0.2f, SUN_NONE, 0f, 0f, 0f, WHITE, 460, c(0.9f, 0.88f, 1f), NEBULA | MILKY | PLANET | RING | SHOOT),
			m("Затмение", c(0.95f, 0.4f, 0.12f), c(0.2f, 0.07f, 0.1f), c(0.02f, 0.01f, 0.05f), c(0.55f, 0.2f, 0.12f), c(0.05f, 0.02f, 0.05f),
					false, 0.6f, 0.4f, 1.6f, 1.3f, 0.6f, 0.3f, SUN_ECLIPSE, 0.6f, 0.95f, 0.06f, c(1f, 0.85f, 0.6f), 90, c(1f, 0.9f, 0.8f), 0),
			m("Гроза", c(0.32f, 0.36f, 0.38f), c(0.15f, 0.18f, 0.21f), c(0.06f, 0.08f, 0.12f), c(0.5f, 0.54f, 0.6f), c(0.07f, 0.08f, 0.11f),
					false, 0.2f, 0.95f, 1.5f, 1f, 1.6f, 0.45f, SUN_NONE, 0f, 0f, 0f, WHITE, 0, WHITE, LIGHTNING),
			m("Сакура", c(1f, 0.87f, 0.91f), c(0.97f, 0.72f, 0.85f), c(0.64f, 0.6f, 0.93f), c(1f, 0.96f, 0.98f), c(0.92f, 0.62f, 0.8f),
					false, 0f, 0.55f, 1.9f, 1.2f, 0.6f, 0.3f, SUN_SOFT, 0.5f, 0.45f, 0.12f, c(1f, 0.9f, 0.9f), 150, c(1f, 0.75f, 0.9f), STARS_DAY | GLITTER),
			m("Тропическая бирюза", c(0.6f, 0.98f, 0.95f), c(0.12f, 0.78f, 0.88f), c(0.02f, 0.38f, 0.7f), c(1f, 1f, 1f), c(0.42f, 0.7f, 0.82f),
					false, 0f, 0.5f, 2.2f, 1f, 1.2f, 0.18f, SUN_DISC, 0.9f, 0.9f, 0.065f, c(1f, 0.98f, 0.8f), 0, WHITE, 0),
			m("Пустынный мираж", c(1f, 0.85f, 0.55f), c(0.98f, 0.62f, 0.35f), c(0.5f, 0.4f, 0.58f), c(1f, 0.88f, 0.65f), c(0.62f, 0.4f, 0.38f),
					false, 0f, 0.32f, 1.3f, 3.0f, 0.5f, 0.4f, SUN_DISC, 2.0f, 0.3f, 0.12f, c(1f, 0.92f, 0.7f), 0, WHITE, HAZE),
			m("Лунная ночь", c(0.2f, 0.3f, 0.5f), c(0.06f, 0.1f, 0.25f), c(0.02f, 0.03f, 0.1f), c(0.82f, 0.9f, 1f), c(0.1f, 0.14f, 0.28f),
					false, 1f, 0.5f, 1.7f, 1.2f, 0.45f, 0.25f, SUN_MOON, 0.7f, 0.65f, 0.1f, c(0.8f, 0.88f, 1f), 240, c(0.9f, 0.93f, 1f), SHOOT),
			m("Два солнца", c(0.55f, 1f, 0.8f), c(0.2f, 0.6f, 0.62f), c(0.12f, 0.15f, 0.4f), c(0.85f, 1f, 0.85f), c(0.2f, 0.35f, 0.5f),
					false, 0f, 0.45f, 1.6f, 1.4f, 0.8f, 0.3f, SUN_TWIN, 0.3f, 0.45f, 0.075f, c(1f, 0.7f, 0.35f), 0, WHITE, PLANET),
			m("Неон-ретро", c(1f, 0.3f, 0.4f), c(0.5f, 0.05f, 0.5f), c(0.05f, 0f, 0.18f), c(1f, 0.55f, 0.9f), c(0.25f, 0.05f, 0.4f),
					false, 0.5f, 0.3f, 1.4f, 3.2f, 0.6f, 0.35f, SUN_RETRO, 0f, 0.22f, 0.19f, c(1f, 0.6f, 0.4f), 140, c(0.7f, 0.9f, 1f), RETROGRID),
			m("Радужные переливы", c(1f, 0.8f, 0.9f), c(0.8f, 0.8f, 1f), c(0.5f, 0.6f, 0.9f), c(1f, 1f, 1f), c(0.7f, 0.7f, 0.95f),
					false, 0f, 0.5f, 1.4f, 3.0f, 0.8f, 0.5f, SUN_SOFT, 0.2f, 0.6f, 0.1f, c(1f, 1f, 1f), 120, WHITE, SHIMMER | STARS_DAY | GLITTER),
			m("Тема меню", c(0.8f, 0.8f, 0.9f), c(0.5f, 0.5f, 0.8f), c(0.2f, 0.2f, 0.5f), c(1f, 1f, 1f), c(0.5f, 0.5f, 0.7f),
					false, 0.3f, 0.5f, 1.7f, 1.5f, 0.8f, 0.3f, SUN_SOFT, 0.4f, 0.5f, 0.1f, c(1f, 1f, 1f), 100, WHITE, THEME | STARS_DAY | GLITTER),
			m("Туманное утро", c(0.92f, 0.94f, 0.96f), c(0.8f, 0.85f, 0.9f), c(0.62f, 0.72f, 0.84f), c(1f, 1f, 1f), c(0.74f, 0.78f, 0.86f),
					false, 0f, 0.9f, 1.3f, 1f, 0.5f, 0.55f, SUN_SOFT, 1.0f, 0.28f, 0.1f, c(1f, 0.95f, 0.85f), 0, WHITE, 0),
			m("Вулкан", c(1f, 0.3f, 0.05f), c(0.5f, 0.1f, 0.06f), c(0.05f, 0.02f, 0.03f), c(0.95f, 0.4f, 0.14f), c(0.08f, 0.05f, 0.05f),
					false, 0.3f, 0.75f, 1.6f, 1.2f, 0.9f, 0.4f, SUN_NONE, 0f, 0f, 0f, WHITE, 170, c(1f, 0.55f, 0.2f), EMBER | STARS_DAY),
	};


	public static final String[] NAMES = new String[MODES.length];

	static {
		for (int i = 0; i < MODES.length; i++) NAMES[i] = MODES[i].name;
	}

	/** Порядок и имена vec4 в шейдере. */
	public static final String[] UNIFORMS = {"A", "B", "C", "D", "E", "F", "Fwd", "Moon", "Bolt", "Hor", "Mid", "Zen", "Cl", "Cs", "SunC", "StarC"};
	static final int iA = 0, iB = 1, iC = 2, iD = 3, iE = 4, iF = 5, iFwd = 6, iMoon = 7, iBolt = 8, iHor = 9, iMid = 10, iZen = 11,
			iCl = 12, iCs = 13, iSun = 14, iStar = 15;

	/** Вход кадра. */
	public static final class In {
		public float t;              // время анимации, секунды (уже умноженное на скорость)
		public float sunX, sunY;     // направление солнца мира в плоскости x-y
		public float rain, thunder;
		public float cloudAmt = 50f; // 0..100
		public float intensity = 1f;
		public int detail = 1;       // 0..2
		public int accent = 0xB4B8BF;
		public float windX, windZ;
		public boolean preview;
		public boolean bodies = true, fx = true;
		public float fwdX, fwdY = 0.35f, fwdZ = 1f, tanH = 0.8f;
	}

	private static final class Mp {
		float[] hor = new float[3], mid = new float[3], zen = new float[3], cl = new float[3], cs = new float[3];
		float[] sun = new float[3], star = new float[3], L = new float[3], moon = new float[3];
		float cover, scale, stretch, soft, night, sunR, moonVis, dens;
		int kind, flags;
	}

	private static final Mp M0 = new Mp(), M1 = new Mp();

	static float cl01(float v) {
		return v < 0 ? 0 : (v > 1 ? 1 : v);
	}

	static float sm(float a, float b, float v) {
		float t = cl01((v - a) / (b - a));
		return t * t * (3 - 2 * t);
	}

	static float mx(float a, float b, float t) {
		return a + (b - a) * t;
	}

	static void mix3(float[] o, float[] a, float[] b, float t) {
		o[0] = mx(a[0], b[0], t); o[1] = mx(a[1], b[1], t); o[2] = mx(a[2], b[2], t);
	}

	static void hsv(float h, float s, float v, float[] o) {
		h = ((h % 360f) + 360f) % 360f / 60f;
		int i = (int) h;
		float f = h - i;
		float p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
		switch (i) {
			case 0 -> { o[0] = v; o[1] = t; o[2] = p; }
			case 1 -> { o[0] = q; o[1] = v; o[2] = p; }
			case 2 -> { o[0] = p; o[1] = v; o[2] = t; }
			case 3 -> { o[0] = p; o[1] = q; o[2] = v; }
			case 4 -> { o[0] = t; o[1] = p; o[2] = v; }
			default -> { o[0] = v; o[1] = p; o[2] = q; }
		}
	}

	static float rnd(int i, int salt) {
		int h = i * 374761393 + salt * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFF) / 65535.0f;
	}

	static float flashAt(float t) {
		float per = 7.5f;
		int n = (int) Math.floor(t / per);
		float u = t - n * per - rnd(n, 3) * 3.0f;
		if (u < 0 || u > 1.2f) return 0;
		float f = (float) Math.exp(-u * 9.0f);
		if (u > 0.2f) f = Math.max(f, 0.85f * (float) Math.exp(-(u - 0.2f) * 7.0f));
		return f;
	}

	private static void eval(Mode m, In in, Mp o) {
		float day = 1f, warm = 0f, night = m.night;
		float sy = in.sunY;
		if (m.follow) {
			day = cl01(sy * 4f + 0.35f);
			warm = cl01(1f - Math.abs(sy) * 3.5f);
			night = cl01(-sy * 3f + 0.3f) * (1f - in.rain);
		}
		float[] tmp = new float[3];
		System.arraycopy(m.hor, 0, o.hor, 0, 3);
		System.arraycopy(m.mid, 0, o.mid, 0, 3);
		System.arraycopy(m.zen, 0, o.zen, 0, 3);
		System.arraycopy(m.cl, 0, o.cl, 0, 3);
		System.arraycopy(m.cs, 0, o.cs, 0, 3);
		if ((m.flags & THEME) != 0) {
			float[] hsb = java.awt.Color.RGBtoHSB((in.accent >> 16) & 0xFF, (in.accent >> 8) & 0xFF, in.accent & 0xFF, null);
			float h = hsb[0] * 360f;
			float br = 0.5f + 0.5f * (float) Math.sin(in.t * 0.12f);
			hsv(h + 14f * br, 0.30f, 1.0f, o.hor);
			hsv(h, 0.62f, 0.85f, o.mid);
			hsv(h - 18f * br, 0.85f, 0.40f, o.zen);
			hsv(h, 0.10f, 1.0f, o.cl);
			hsv(h, 0.50f, 0.6f, o.cs);
		} else if ((m.flags & SHIMMER) != 0) {
			float h0 = (in.t * 16f) % 360f;
			hsv(h0, 0.42f, 1.0f, o.hor);
			hsv(h0 + 70f, 0.5f, 0.97f, o.mid);
			hsv(h0 + 150f, 0.62f, 0.72f, o.zen);
			hsv(h0 + 30f, 0.14f, 1.0f, o.cl);
			hsv(h0 + 120f, 0.42f, 0.82f, o.cs);
		}
		if (m.follow) {
			mix3(o.hor, new float[]{0.02f, 0.03f, 0.09f}, o.hor, day);
			mix3(o.mid, new float[]{0.012f, 0.02f, 0.06f}, o.mid, day);
			mix3(o.zen, new float[]{0.005f, 0.008f, 0.03f}, o.zen, day);
			mix3(o.cl, new float[]{0.2f, 0.23f, 0.34f}, o.cl, day);
			mix3(o.cs, new float[]{0.04f, 0.05f, 0.1f}, o.cs, day);
			mix3(o.hor, o.hor, new float[]{1.0f, 0.52f, 0.26f}, warm * 0.8f);
			mix3(o.mid, o.mid, new float[]{0.78f, 0.38f, 0.45f}, warm * 0.55f);
			mix3(o.zen, o.zen, new float[]{0.22f, 0.2f, 0.5f}, warm * 0.35f);
			mix3(o.cl, o.cl, new float[]{1.0f, 0.68f, 0.5f}, warm * 0.6f);
			mix3(o.cs, o.cs, new float[]{0.48f, 0.3f, 0.42f}, warm * 0.5f);
		}
		// дождь и гроза темнят и сереют небо
		float gray = in.rain * 0.55f;
		if (gray > 0f) {
			float lum = (o.hor[0] + o.hor[1] + o.hor[2]) / 3f;
			float[] g1 = {lum * 0.8f, lum * 0.82f, lum * 0.86f};
			mix3(o.hor, o.hor, g1, gray);
			mix3(o.mid, o.mid, g1, gray);
			float[] g2 = {lum * 0.5f, lum * 0.52f, lum * 0.58f};
			mix3(o.zen, o.zen, g2, gray);
			mix3(o.cl, o.cl, new float[]{0.55f, 0.58f, 0.64f}, gray);
			mix3(o.cs, o.cs, new float[]{0.2f, 0.22f, 0.27f}, gray);
		}
		System.arraycopy(m.sunCol, 0, o.sun, 0, 3);
		System.arraycopy(m.starCol, 0, o.star, 0, 3);
		if (m.follow) {
			o.L[0] = in.sunX; o.L[1] = in.sunY; o.L[2] = 0f;
			if (m.sun != SUN_MOON && warm > 0f) {
				o.sun[0] = 1f; o.sun[1] = mx(0.93f, 0.62f, warm); o.sun[2] = mx(0.75f, 0.35f, warm);
			}
			o.moon[0] = -in.sunX; o.moon[1] = -in.sunY; o.moon[2] = 0f;
			o.moonVis = cl01(night * 1.2f) * (o.moon[1] > -0.05f ? 1f : 0f);
		} else if (m.sun == SUN_NONE) {
			o.L[0] = 0.3f; o.L[1] = 0.8f; o.L[2] = 0.3f;
			o.moonVis = 0f;
		} else {
			float a = m.sunAz + in.t * 0.004f;
			o.L[0] = (float) (Math.cos(m.sunEl) * Math.cos(a));
			o.L[1] = (float) Math.sin(m.sunEl);
			o.L[2] = (float) (Math.cos(m.sunEl) * Math.sin(a));
			o.moonVis = 0f;
		}
		o.cover = cl01(m.cover * (0.35f + in.cloudAmt / 100f * 1.3f));
		o.scale = m.scale;
		o.stretch = m.stretch;
		o.soft = m.soft;
		o.night = night;
		o.sunR = m.sunR;
		o.kind = m.sun;
		o.flags = m.flags;
		o.dens = m.stars / 460f;
		if (!in.bodies) {
			o.kind = 0;
			o.moonVis = 0f;
			o.flags &= ~(PLANET | RING);
		}
		if (!in.fx) {
			o.flags &= (SHIMMER | HAZE | THEME);
		}
	}

	private static void put(float[] u, int idx, float a, float b, float c, float d) {
		u[idx * 4] = a; u[idx * 4 + 1] = b; u[idx * 4 + 2] = c; u[idx * 4 + 3] = d;
	}

	/** Свой оттенок неба: доля 0..1 и цвет (0..1). Применяется к градиенту неба и теням облаков. */
	public static volatile float tintMix;
	public static volatile float tintR = 1f, tintG = 1f, tintB = 1f;
	private static final float[] TINT_W = {1.0f, 1.0f, 1.0f, 0.45f, 0.9f, 0.0f, 0.0f};

	/** Перекрашивает цвет, сохраняя его яркость: тёмное остаётся тёмным, светлое светлым. */
	private static void tintColor(float[] c, float w) {
		float k = tintMix * w;
		if (k <= 0.001f) return;
		float lum = 0.2126f * c[0] + 0.7152f * c[1] + 0.0722f * c[2];
		float tl = Math.max(0.05f, 0.2126f * tintR + 0.7152f * tintG + 0.0722f * tintB);
		float g = lum / tl;
		float r = Math.min(1f, tintR * g), gg = Math.min(1f, tintG * g), b = Math.min(1f, tintB * g);
		c[0] += (r - c[0]) * k;
		c[1] += (gg - c[1]) * k;
		c[2] += (b - c[2]) * k;
	}

	/** Заполняет массив из 16 vec4 (см. UNIFORMS). blend 0..1: переход от prev к cur. */
	public static void fill(float[] u, int cur, int prev, float blend, In in, float speedScale) {
		cur = Math.max(0, Math.min(MODES.length - 1, cur));
		prev = prev < 0 ? cur : Math.max(0, Math.min(MODES.length - 1, prev));
		float k = blend * blend * (3f - 2f * blend);
		Mp a = M0, b = M1;
		eval(MODES[cur], in, a);
		eval(MODES[prev], in, b);
		boolean same = prev == cur || k >= 1f;
		float[] t3 = new float[3];
		float[] c3 = new float[3];
		put(u, iA, in.t, same ? a.cover : mx(b.cover, a.cover, k), same ? a.scale : mx(b.scale, a.scale, k), same ? a.stretch : mx(b.stretch, a.stretch, k));
		mix3(t3, b.L, a.L, same ? 1f : k);
		float ln = (float) Math.sqrt(t3[0] * t3[0] + t3[1] * t3[1] + t3[2] * t3[2]);
		if (ln < 1e-4f) { t3[1] = 1f; ln = 1f; }
		put(u, iB, t3[0] / ln, t3[1] / ln, t3[2] / ln, same ? a.sunR : mx(b.sunR, a.sunR, k));
		float flash = 0f;
		if (((a.flags | b.flags) & LIGHTNING) != 0) {
			flash = flashAt(in.t) * (((a.flags & LIGHTNING) != 0 ? 1f : 0f) * (same ? 1f : k) + ((b.flags & LIGHTNING) != 0 ? 1f : 0f) * (same ? 0f : 1f - k));
		}
		flash = Math.min(1f, flash + in.thunder * 0f);
		put(u, iC, same ? a.night : mx(b.night, a.night, k), in.rain, same ? a.soft : mx(b.soft, a.soft, k), flash);
		put(u, iD, in.intensity, in.detail, in.windX, in.windZ);
		put(u, iE, a.flags, b.flags, same ? 1f : k, same ? a.dens : mx(b.dens, a.dens, k));
		put(u, iF, a.kind, b.kind, in.preview ? 1f : 0f, same ? a.moonVis : mx(b.moonVis, a.moonVis, k));
		put(u, iFwd, in.fwdX, in.fwdY, in.fwdZ, in.tanH);
		mix3(t3, b.moon, a.moon, same ? 1f : k);
		put(u, iMoon, t3[0], t3[1], t3[2], 0f);
		int n = (int) Math.floor(in.t / 7.5f);
		put(u, iBolt, rnd(n, 11) * 6.2831f - 3.1415f, rnd(n, 12) * 50f, 0f, 0f);
		float[][] ca = {a.hor, a.mid, a.zen, a.cl, a.cs, a.sun, a.star};
		float[][] cb = {b.hor, b.mid, b.zen, b.cl, b.cs, b.sun, b.star};
		int[] ix = {iHor, iMid, iZen, iCl, iCs, iSun, iStar};
		for (int i = 0; i < 7; i++) {
			mix3(c3, cb[i], ca[i], same ? 1f : k);
			tintColor(c3, TINT_W[i]);
			put(u, ix[i], c3[0], c3[1], c3[2], 1f);
		}
	}

	/** Предпросмотр для карточки: камера смотрит на светило, чуть покачиваясь. u получает итоговые параметры. */
	public static void fillPreview(float[] u, int mode, In in, float sway) {
		in.preview = true;
		fill(u, mode, -1, 1f, in, 1f);
		float lx = u[iB * 4], ly = u[iB * 4 + 1], lz = u[iB * 4 + 2];
		float yaw;
		float pitch;
		if (follows(mode)) {
			yaw = in.sunY < 0f ? 3.14159f : 0f;
			pitch = 0.28f;
			if (in.sunY < 0f) {
				float my = -in.sunY;
				pitch = Math.max(0.2f, Math.min(0.55f, (float) Math.asin(Math.min(1f, my)) * 0.55f + 0.1f));
			} else {
				pitch = Math.max(0.2f, Math.min(0.55f, (float) Math.asin(Math.min(1f, in.sunY)) * 0.5f + 0.15f));
			}
		} else {
			float len = (float) Math.sqrt(lx * lx + lz * lz);
			yaw = len < 0.05f ? 0.6f : (float) Math.atan2(lz, lx);
			pitch = Math.max(0.2f, Math.min(0.55f, (float) Math.asin(Math.max(0f, Math.min(1f, ly))) * 0.5f + 0.15f));
		}
		yaw += sway;
		in.fwdX = (float) (Math.cos(yaw) * Math.cos(pitch));
		in.fwdY = (float) Math.sin(pitch);
		in.fwdZ = (float) (Math.sin(yaw) * Math.cos(pitch));
		in.tanH = 0.78f;
		fill(u, mode, -1, 1f, in, 1f);
	}

	/** Цвет у горизонта (для тумана) из заполненных параметров. */
	public static void horizon(float[] u, float[] out) {
		out[0] = u[iHor * 4]; out[1] = u[iHor * 4 + 1]; out[2] = u[iHor * 4 + 2];
	}

	public static int count() {
		return MODES.length;
	}

	public static boolean follows(int mode) {
		return MODES[Math.max(0, Math.min(MODES.length - 1, mode))].follow;
	}
}
