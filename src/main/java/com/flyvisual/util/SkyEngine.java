package com.flyvisual.util;

import com.flyvisual.config.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.CameraSubmersionType;
import net.minecraft.client.render.DimensionEffects;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import org.joml.Matrix4f;

/**
 * Живое небо. Купол из цветных вершин вокруг камеры: градиент, объёмные облака с подсветкой от солнца,
 * ореолы, туманности, сияние, звёзды, планеты, молнии. 16 режимов, у каждого своя атмосфера и свои детали.
 * Цвета считаются небольшими порциями за кадр и плавно подтягиваются (без рывков и мерцаний),
 * смена режима — плавное перетекание. Только цветные многоугольники, никаких шейдерных пакетов.
 */
public final class SkyEngine {
	private SkyEngine() {
	}

	// ---- флаги особенностей ----
	private static final int STARS_DAY = 1, AURORA = 2, NEBULA = 4, PLANET = 8, LIGHTNING = 16, SHIMMER = 32, HAZE = 64,
			MILKY = 128, SHOOT = 256, RING = 512, THEME = 1024, EMBER = 2048, GLITTER = 4096;
	private static final int SUN_NONE = 0, SUN_DISC = 1, SUN_ECLIPSE = 2, SUN_RETRO = 3, SUN_TWIN = 4, SUN_MOON = 5, SUN_SOFT = 6;

	private static final class Mode {
		String name;
		float[] hor, mid, zen, cl, cs, sunCol, starCol;
		boolean follow;
		float night, cover, scale, stretch, speed, soft, sunAz, sunEl, sunR;
		int sun, stars, flags;
	}

	private static float[] c(float r, float g, float b) {
		return new float[]{r, g, b};
	}

	private static Mode m(String name, float[] hor, float[] mid, float[] zen, float[] cl, float[] cs, boolean follow, float night,
						  float cover, float scale, float stretch, float speed, float soft,
						  int sun, float sunAz, float sunEl, float sunR, float[] sunCol, int stars, float[] starCol, int flags) {
		Mode o = new Mode();
		o.name = name; o.hor = hor; o.mid = mid; o.zen = zen; o.cl = cl; o.cs = cs; o.follow = follow; o.night = night;
		o.cover = cover; o.scale = scale; o.stretch = stretch; o.speed = speed; o.soft = soft;
		o.sun = sun; o.sunAz = sunAz; o.sunEl = sunEl; o.sunR = sunR; o.sunCol = sunCol; o.stars = stars; o.starCol = starCol; o.flags = flags;
		return o;
	}

	private static final float[] WHITE = c(1, 1, 1);
	private static final Mode[] MODES = {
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
					false, 0.5f, 0.3f, 1.4f, 3.2f, 0.6f, 0.35f, SUN_RETRO, 0f, 0.22f, 0.19f, c(1f, 0.6f, 0.4f), 140, c(0.7f, 0.9f, 1f), 0),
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

	// ---- сетка купола ----
	private static final int MAX_AZ = 192, MAX_EL = 60;
	private static int az = 0, el = 0;
	private static float[] dx, dy, dz, tr, tg, tb, sr, sg, sb;
	private static int nextRow;
	private static final float RADIUS = 90.0f;
	private static final float BODY_R = 84.0f;

	private static void initGrid(int a, int e) {
		az = a;
		el = e;
		int n = (a + 1) * (e + 1);
		dx = new float[n]; dy = new float[n]; dz = new float[n];
		tr = new float[n]; tg = new float[n]; tb = new float[n];
		sr = new float[n]; sg = new float[n]; sb = new float[n];
		for (int j = 0; j <= e; j++) {
			double t = Math.pow(j / (double) e, 1.35);
			double ang = Math.toRadians(-4.0 + 94.0 * t);
			double ce = Math.cos(ang);
			double se = Math.sin(ang);
			for (int i = 0; i <= a; i++) {
				double phi = i * Math.PI * 2.0 / a;
				int k = j * (a + 1) + i;
				dx[k] = (float) (ce * Math.cos(phi));
				dy[k] = (float) se;
				dz[k] = (float) (ce * Math.sin(phi));
			}
		}
		nextRow = 0;
		primed = false;
	}

	private static boolean primed;
	private static int curMode = -1, prevMode = -1;
	private static float blend = 1.0f;
	private static long lastNs;
	private static final float[] fog = new float[3];
	private static boolean failed;

	// ---- контекст кадра ----
	private static final class Ctx {
		float t, sx, sy, day, warm, night, rain, thunder, cloudAmt = 45f, cloudSpd = 1f, camX, camZ, flash;
		final float[][] L = new float[2][3];
		final float[][] hor = new float[2][3], mid = new float[2][3], zen = new float[2][3], cl = new float[2][3], cs = new float[2][3];
	}

	private static final Ctx CTX = new Ctx();
	private static final float[] OUT = new float[3];
	private static final float[] OUT2 = new float[3];

	private static float cl01(float v) {
		return v < 0 ? 0 : (v > 1 ? 1 : v);
	}

	private static float sm(float a, float b, float v) {
		float t = cl01((v - a) / (b - a));
		return t * t * (3 - 2 * t);
	}

	private static float mx(float a, float b, float t) {
		return a + (b - a) * t;
	}

	private static void hsv(float h, float s, float v, float[] o) {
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

	private static float flashAt(float t) {
		float per = 7.5f;
		int n = (int) Math.floor(t / per);
		float u = t - n * per - rnd(n, 3) * 3.0f;
		if (u < 0 || u > 1.2f) return 0;
		float f = (float) Math.exp(-u * 9.0f);
		if (u > 0.2f) f = Math.max(f, 0.85f * (float) Math.exp(-(u - 0.2f) * 7.0f));
		return f;
	}

	private static float rnd(int i, int salt) {
		int h = i * 374761393 + salt * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFF) / 65535.0f;
	}

	private static void prepare(Ctx c, Mode m, int slot) {
		float[] l = c.L[slot];
		if (m.follow) {
			l[0] = c.sx; l[1] = c.sy; l[2] = 0.0f;
		} else {
			float a = m.sunAz + c.t * 0.004f;
			l[0] = (float) (Math.cos(m.sunEl) * Math.cos(a));
			l[1] = (float) Math.sin(m.sunEl);
			l[2] = (float) (Math.cos(m.sunEl) * Math.sin(a));
		}
		System.arraycopy(m.hor, 0, c.hor[slot], 0, 3);
		System.arraycopy(m.mid, 0, c.mid[slot], 0, 3);
		System.arraycopy(m.zen, 0, c.zen[slot], 0, 3);
		System.arraycopy(m.cl, 0, c.cl[slot], 0, 3);
		System.arraycopy(m.cs, 0, c.cs[slot], 0, 3);
		if ((m.flags & THEME) != 0) {
			int acc = Theme.accent();
			float[] hsb = java.awt.Color.RGBtoHSB((acc >> 16) & 0xFF, (acc >> 8) & 0xFF, acc & 0xFF, null);
			float h = hsb[0] * 360f;
			float br = 0.5f + 0.5f * (float) Math.sin(c.t * 0.12f);
			hsv(h + 14f * br, 0.30f, 1.0f, c.hor[slot]);
			hsv(h, 0.62f, 0.85f, c.mid[slot]);
			hsv(h - 18f * br, 0.85f, 0.40f, c.zen[slot]);
			hsv(h, 0.10f, 1.0f, c.cl[slot]);
			hsv(h, 0.50f, 0.6f, c.cs[slot]);
		} else if ((m.flags & SHIMMER) != 0) {
			float h0 = (c.t * 16f) % 360f;
			hsv(h0, 0.42f, 1.0f, c.hor[slot]);
			hsv(h0 + 70f, 0.5f, 0.97f, c.mid[slot]);
			hsv(h0 + 150f, 0.62f, 0.72f, c.zen[slot]);
			hsv(h0 + 30f, 0.14f, 1.0f, c.cl[slot]);
			hsv(h0 + 120f, 0.42f, 0.82f, c.cs[slot]);
		}
	}

	private static float cloudLit;

	/** Цвет неба в направлении (x,y,z) для режима m (slot 0 текущий, 1 предыдущий). Пишет в o[0..2]. */
	private static void eval(Mode m, int slot, float x, float y, float z, Ctx c, float[] o) {
		float[] hor = c.hor[slot], mid = c.mid[slot], zen = c.zen[slot];
		float[] L = c.L[slot];
		float lx = L[0], ly = L[1], lz = L[2];
		float h = Math.max(0f, y);
		float k1 = sm(0f, 0.38f, h);
		float k2 = sm(0.22f, 1f, h);
		float day = m.follow ? c.day : 1f;
		float r0 = mx(0.06f, hor[0], day), g0 = mx(0.09f, hor[1], day), b0 = mx(0.2f, hor[2], day);
		float r1 = mx(0.025f, mid[0], day), g1 = mx(0.04f, mid[1], day), b1 = mx(0.12f, mid[2], day);
		float r2 = mx(0.01f, zen[0], day), g2 = mx(0.015f, zen[1], day), b2 = mx(0.06f, zen[2], day);
		float r = mx(mx(r0, r1, k1), r2, k2);
		float g = mx(mx(g0, g1, k1), g2, k2);
		float b = mx(mx(b0, b1, k1), b2, k2);
		float gs = Math.max(0f, x * lx + y * ly + z * lz);
		float rain = m.follow ? c.rain : 0f;
		if (m.follow) {
			float wk = c.warm * (0.25f + 0.75f * gs) * (1f - h) * (1f - 0.5f * h);
			r = mx(r, 1.0f, wk * 0.85f);
			g = mx(g, 0.5f, wk * 0.7f);
			b = mx(b, 0.25f, wk * 0.55f);
			float vk = c.warm * sm(0.1f, 0.45f, h) * (1f - sm(0.5f, 0.95f, h)) * 0.45f;
			r = mx(r, 0.5f, vk);
			g = mx(g, 0.3f, vk);
			b = mx(b, 0.62f, vk);
			float dk = 1f - 0.42f * rain - 0.15f * c.thunder;
			r *= dk; g *= dk; b *= dk;
		}
		int f = m.flags;
		if ((f & HAZE) != 0) {
			float s = (float) Math.sin(y * 140f + c.t * 1.6f + x * 6f) * 0.5f + 0.5f;
			float amp = 0.05f * (1f - sm(0f, 0.22f, h));
			r += amp * s; g += amp * s * 0.8f; b += amp * 0.3f * s;
		}
		if ((f & EMBER) != 0) {
			float gl = 0.5f + 0.5f * (float) Math.sin(c.t * 0.9f + x * 3f);
			float hz = 1f - sm(0f, 0.42f, h);
			r += hz * 0.28f * gl; g += hz * 0.07f * gl;
		}
		if ((f & NEBULA) != 0) {
			float n = Noise.fbm(x * 1.8f + c.t * 0.004f, y * 1.8f, z * 1.8f, 4);
			float n2 = Noise.fbm(x * 3.4f + 9f, y * 3.4f, z * 3.4f + c.t * 0.003f, 3);
			float neb = sm(0.42f, 0.8f, n) * 0.6f;
			float pk = sm(0.6f, 0.9f, n2) * 0.35f;
			r += neb * mx(0.45f, 0.1f, n2) + pk * 0.9f;
			g += neb * mx(0.1f, 0.45f, n2) + pk * 0.25f;
			b += neb * mx(0.65f, 0.8f, n2) + pk * 0.55f;
		}
		if ((f & MILKY) != 0) {
			float d = x * 0.35f + y * 0.8f + z * 0.5f;
			float band = (float) Math.exp(-d * d * 14f);
			float tex = Noise.fbm(x * 6f, y * 6f, z * 6f, 3);
			float v = band * (0.25f + 0.6f * sm(0.4f, 0.75f, tex)) * 0.55f;
			r += 0.8f * v; g += 0.75f * v; b += 0.95f * v;
		}
		if (m.sun == SUN_RETRO) {
			float gl = (float) Math.exp(-h * 18f) * 0.5f;
			r += gl; g += gl * 0.2f; b += gl * 0.6f;
		}
		float sunK = m.follow ? cl01(c.sy * 3f + 0.7f) * (1f - 0.7f * rain) : 1f;
		float halo = 0f;
		if (m.sun != SUN_NONE) {
			float big = m.sun == SUN_SOFT ? 1.6f : 1f;
			halo = ((float) Math.pow(gs, 6.0 / big) * 0.18f + (float) Math.pow(gs, 40.0 / big) * 0.35f + (float) Math.pow(gs, 300.0) * 0.4f) * sunK;
			if (m.sun == SUN_MOON) halo *= 0.55f;
			if (m.sun == SUN_ECLIPSE) halo = (float) Math.pow(gs, 28.0) * 0.4f + (float) Math.pow(gs, 160.0) * 0.5f;
			float[] sc = m.sunCol;
			r += sc[0] * halo; g += sc[1] * halo; b += sc[2] * halo;
			if (m.sun == SUN_TWIN) {
				float a2 = m.sunAz + c.t * 0.004f + 0.55f;
				float e2 = m.sunEl + 0.1f;
				float x2 = (float) (Math.cos(e2) * Math.cos(a2)), y2 = (float) Math.sin(e2), z2 = (float) (Math.cos(e2) * Math.sin(a2));
				float g2d = Math.max(0f, x * x2 + y * y2 + z * z2);
				float h2 = (float) Math.pow(g2d, 10.0) * 0.2f + (float) Math.pow(g2d, 120.0) * 0.4f;
				r += 0.4f * h2; g += 0.6f * h2; b += 1.0f * h2;
			}
		}
		if (m.follow) {
			float gm = Math.max(0f, -(x * lx + y * ly));
			float moonK = cl01(-c.sy * 3f + 0.3f) * (1f - 0.7f * rain);
			float mh = ((float) Math.pow(gm, 18.0) * 0.07f + (float) Math.pow(gm, 160.0) * 0.3f) * moonK;
			r += 0.72f * mh; g += 0.8f * mh; b += mh;
		}
		float cover = m.cover * c.cloudAmt / 50f + (m.follow ? rain * 0.3f : 0f);
		cover = cl01(cover);
		float fl = c.flash;
		if ((f & LIGHTNING) != 0) {
			r += 0.55f * fl * (0.3f + h); g += 0.6f * fl * (0.3f + h); b += 0.9f * fl * (0.3f + h);
		}
		if (cover > 0.02f) {
			float hh = Math.max(0.05f, y) + 0.22f;
			float wind = c.t * m.speed * c.cloudSpd * 0.012f;
			float px = x / hh * m.scale + c.camX + wind;
			float pz = z / hh * m.scale * m.stretch + c.camZ + wind * 0.33f;
			float th = 0.66f - 0.36f * cover;
			float n = Noise.fbm(px, pz, 4);
			float dens = sm(th, th + m.soft, n);
			float fade = sm(0f, 0.2f, y);
			if (dens > 0.003f && fade > 0.003f) {
				float ll = (float) Math.sqrt(lx * lx + lz * lz);
				float ox = ll > 0.01f ? lx / ll * 0.22f : 0.15f;
				float oz = ll > 0.01f ? lz / ll * 0.22f : 0.15f;
				float dens2 = sm(th, th + m.soft, Noise.fbm(px + ox, pz + oz, 4));
				float lit = cl01(1.12f - 0.8f * dens2 + 0.25f * (1f - dens));
				float[] cl = c.cl[slot], cs = c.cs[slot];
				float lr = cl[0], lg = cl[1], lb = cl[2], hr = cs[0], hg = cs[1], hb = cs[2];
				if (m.follow) {
					lr = mx(0.17f, lr, c.day); lg = mx(0.19f, lg, c.day); lb = mx(0.30f, lb, c.day);
					hr = mx(0.07f, hr, c.day); hg = mx(0.08f, hg, c.day); hb = mx(0.14f, hb, c.day);
					float wk = c.warm * (0.35f + 0.65f * gs);
					lr = mx(lr, 1f, wk); lg = mx(lg, 0.6f, wk); lb = mx(lb, 0.34f, wk);
					hr = mx(hr, 0.55f, wk * 0.6f); hg = mx(hg, 0.36f, wk * 0.6f); hb = mx(hb, 0.4f, wk * 0.6f);
					float dk = 1f - 0.45f * rain - 0.2f * c.thunder;
					lr *= dk; lg *= dk; lb *= dk; hr *= dk; hg *= dk; hb *= dk;
				}
				float cr = mx(hr, lr, lit), cg = mx(hg, lg, lit), cb = mx(hb, lb, lit);
				float edge = dens * (1f - dens2) * (0.4f + 0.6f * gs);
				float[] sc = m.sunCol;
				if (m.sun != SUN_NONE) {
					cr += edge * 0.3f * sc[0] * sunK + halo * 0.3f * sc[0];
					cg += edge * 0.3f * sc[1] * sunK + halo * 0.3f * sc[1];
					cb += edge * 0.3f * sc[2] * sunK + halo * 0.3f * sc[2];
				}
				if ((f & LIGHTNING) != 0) {
					cr += fl * 0.7f; cg += fl * 0.7f; cb += fl * 0.95f;
				}
				float al = dens * fade * 0.94f;
				r = mx(r, cr, al); g = mx(g, cg, al); b = mx(b, cb, al);
			}
		}
		o[0] = cl01(r); o[1] = cl01(g); o[2] = cl01(b);
	}

	private static void evalBlend(int x, Ctx c, float vx, float vy, float vz, float[] o) {
		eval(MODES[curMode], 0, vx, vy, vz, c, o);
		if (blend < 0.999f && prevMode >= 0) {
			eval(MODES[prevMode], 1, vx, vy, vz, c, OUT2);
			float k = blend * blend * (3f - 2f * blend);
			o[0] = mx(OUT2[0], o[0], k); o[1] = mx(OUT2[1], o[1], k); o[2] = mx(OUT2[2], o[2], k);
		}
	}

	// ---- 3D рисование ----
	private static final Draw3d NORM = new Draw3d(true);
	private static final Draw3d ADD = new Draw3d(true, true);
	private static final int MAX_STARS = 480;
	private static final float[] SAZ = new float[MAX_STARS], SEL = new float[MAX_STARS], SSZ = new float[MAX_STARS],
			SPH = new float[MAX_STARS], STN = new float[MAX_STARS];

	static {
		for (int i = 0; i < MAX_STARS; i++) {
			SAZ[i] = rnd(i, 1) * 6.2831855f;
			SEL[i] = 0.1f + (float) Math.asin(rnd(i, 2)) * 0.85f;
			SSZ[i] = 0.010f + 0.013f * rnd(i, 4) * rnd(i, 4);
			SPH[i] = rnd(i, 3) * 20f;
			STN[i] = rnd(i, 5);
		}
	}

	private static float ux, uy, uz, vx, vy, vz;

	private static void basis(float x, float y, float z) {
		float ax = 0, ay = 1, az2 = 0;
		if (Math.abs(y) > 0.97f) { ax = 1; ay = 0; }
		// u = normalize(cross(a, d))
		float cx = ay * z - az2 * y, cy = az2 * x - ax * z, cz = ax * y - ay * x;
		float l = (float) Math.sqrt(cx * cx + cy * cy + cz * cz);
		ux = cx / l; uy = cy / l; uz = cz / l;
		vx = y * uz - z * uy; vy = z * ux - x * uz; vz = x * uy - y * ux;
	}

	private static void pv(Draw3d d, Matrix4f M, float x, float y, float z, float ox, float oy, float r, float g, float b, float a) {
		float px = x + (ux * ox + vx * oy);
		float py = y + (uy * ox + vy * oy);
		float pz = z + (uz * ox + vz * oy);
		float l = BODY_R / (float) Math.sqrt(px * px + py * py + pz * pz);
		d.vertex(M, px * l, py * l, pz * l, r, g, b, a);
	}

	private static void disc(Draw3d d, Matrix4f M, float x, float y, float z, float rad, float[] c0, float a0, float[] c1, float a1) {
		basis(x, y, z);
		int seg = 24;
		for (int i = 0; i < seg; i++) {
			double p0 = i * Math.PI * 2 / seg, p1 = (i + 1) * Math.PI * 2 / seg;
			float o0x = (float) Math.cos(p0) * rad, o0y = (float) Math.sin(p0) * rad, o1x = (float) Math.cos(p1) * rad, o1y = (float) Math.sin(p1) * rad;
			pv(d, M, x, y, z, 0, 0, c0[0], c0[1], c0[2], a0);
			pv(d, M, x, y, z, o0x, o0y, c1[0], c1[1], c1[2], a1);
			pv(d, M, x, y, z, o1x, o1y, c1[0], c1[1], c1[2], a1);
			pv(d, M, x, y, z, o1x, o1y, c1[0], c1[1], c1[2], a1);
		}
	}

	private static void glow(Draw3d d, Matrix4f M, float x, float y, float z, float rad, float[] col, float a) {
		basis(x, y, z);
		int seg = 24;
		for (int i = 0; i < seg; i++) {
			double p0 = i * Math.PI * 2 / seg, p1 = (i + 1) * Math.PI * 2 / seg;
			float c0 = (float) Math.cos(p0), s0 = (float) Math.sin(p0), c1 = (float) Math.cos(p1), s1 = (float) Math.sin(p1);
			float m1 = rad * 0.4f;
			pv(d, M, x, y, z, 0, 0, col[0], col[1], col[2], a);
			pv(d, M, x, y, z, c0 * m1, s0 * m1, col[0], col[1], col[2], a * 0.3f);
			pv(d, M, x, y, z, c1 * m1, s1 * m1, col[0], col[1], col[2], a * 0.3f);
			pv(d, M, x, y, z, c1 * m1, s1 * m1, col[0], col[1], col[2], a * 0.3f);
			pv(d, M, x, y, z, c0 * m1, s0 * m1, col[0], col[1], col[2], a * 0.3f);
			pv(d, M, x, y, z, c1 * m1, s1 * m1, col[0], col[1], col[2], a * 0.3f);
			pv(d, M, x, y, z, c1 * rad, s1 * rad, col[0], col[1], col[2], 0f);
			pv(d, M, x, y, z, c0 * rad, s0 * rad, col[0], col[1], col[2], 0f);
		}
	}

	private static void quadAt(Draw3d d, Matrix4f M, float az, float elv, float s, float r, float g, float b, float a) {
		float ce = (float) Math.cos(elv);
		float x = ce * (float) Math.cos(az), y = (float) Math.sin(elv), z = ce * (float) Math.sin(az);
		basis(x, y, z);
		pv(d, M, x, y, z, -s, -s, r, g, b, a);
		pv(d, M, x, y, z, s, -s, r, g, b, a);
		pv(d, M, x, y, z, s, s, r, g, b, a);
		pv(d, M, x, y, z, -s, s, r, g, b, a);
	}

	private static void dirOf(float az, float elv, float[] o) {
		float ce = (float) Math.cos(elv);
		o[0] = ce * (float) Math.cos(az); o[1] = (float) Math.sin(elv); o[2] = ce * (float) Math.sin(az);
	}

	private static final float[] TMP = new float[3];
	private static float fwx, fwy, fwz;

	private static boolean inView(float x, float y, float z) {
		return x * fwx + y * fwy + z * fwz > 0.05f;
	}

	/** Одна «точка света» небесного тела по режиму. */
	private static void bodies(Matrix4f M, Mode m, Ctx c, float vis, float alphaMul, boolean sunMoon, boolean fx) {
		float[] L = c.L[0];
		float lx = L[0], ly = L[1], lz = L[2];
		float sunK = m.follow ? cl01(c.sy * 3f + 0.5f) * (1f - 0.6f * c.rain) : 1f;
		float a = alphaMul;
		if (sunMoon && m.sun != SUN_NONE && sunK > 0.01f && inView(lx, ly, lz) && (ly > -0.12f)) {
			float[] sc = m.sunCol;
			float rad = m.sunR;
			switch (m.sun) {
				case SUN_DISC, SUN_SOFT, SUN_TWIN -> {
					glow(ADD, M, lx, ly, lz, rad * (m.sun == SUN_SOFT ? 7f : 5f), sc, 0.38f * sunK * a);
					if (m.sun != SUN_SOFT) {
						disc(NORM, M, lx, ly, lz, rad, WHITE, sunK * a, sc, sunK * a);
					} else {
						glow(ADD, M, lx, ly, lz, rad * 2.2f, WHITE, 0.55f * sunK * a);
					}
					if (m.sun == SUN_TWIN) {
						float a2 = m.sunAz + c.t * 0.004f + 0.55f, e2 = m.sunEl + 0.1f;
						dirOf(a2, e2, TMP);
						glow(ADD, M, TMP[0], TMP[1], TMP[2], rad * 4.4f, c(0.5f, 0.7f, 1f), 0.35f * a);
						disc(NORM, M, TMP[0], TMP[1], TMP[2], rad * 0.55f, WHITE, a, c(0.65f, 0.8f, 1f), a);
					}
				}
				case SUN_MOON -> {
					glow(ADD, M, lx, ly, lz, rad * 4.2f, sc, 0.28f * a);
					disc(NORM, M, lx, ly, lz, rad, c(0.97f, 0.98f, 1f), a, c(0.8f, 0.86f, 0.96f), a);
					basis(lx, ly, lz);
					float[][] cr = {{-0.35f, 0.25f, 0.28f}, {0.3f, 0.1f, 0.22f}, {0.05f, -0.4f, 0.3f}, {-0.1f, 0.5f, 0.15f}, {0.45f, -0.3f, 0.14f}};
					for (float[] q : cr) {
						TMP[0] = lx + (ux * q[0] + vx * q[1]) * rad; TMP[1] = ly + (uy * q[0] + vy * q[1]) * rad; TMP[2] = lz + (uz * q[0] + vz * q[1]) * rad;
						float l = (float) Math.sqrt(TMP[0] * TMP[0] + TMP[1] * TMP[1] + TMP[2] * TMP[2]);
						disc(NORM, M, TMP[0] / l, TMP[1] / l, TMP[2] / l, rad * q[2], c(0.62f, 0.7f, 0.84f), 0.55f * a, c(0.66f, 0.74f, 0.86f), 0.55f * a);
					}
				}
				case SUN_ECLIPSE -> {
					glow(ADD, M, lx, ly, lz, rad * 7f, sc, 0.55f * a);
					disc(NORM, M, lx, ly, lz, rad, c(0f, 0f, 0f), 1f, c(0.02f, 0.01f, 0.03f), 1f);
				}
				case SUN_RETRO -> {
					glow(ADD, M, lx, ly, lz, rad * 3.2f, c(1f, 0.25f, 0.6f), 0.5f * a);
					basis(lx, ly, lz);
					int n = 10;
					for (int i = 0; i < n; i++) {
						float top = 1f - i * 2f / n;
						float f = i < 4 ? 1f : 1f - (i - 3) * 0.13f;
						float bot = top - (2f / n) * f;
						float k = i / (float) (n - 1);
						float[] cc = {1f, mx(0.9f, 0.15f, k), mx(0.3f, 0.55f, k)};
						float w0 = (float) Math.sqrt(Math.max(0f, 1f - top * top)) * rad, w1 = (float) Math.sqrt(Math.max(0f, 1f - bot * bot)) * rad;
						pv(NORM, M, lx, ly, lz, -w0, top * rad, cc[0], cc[1], cc[2], 0.96f * a);
						pv(NORM, M, lx, ly, lz, w0, top * rad, cc[0], cc[1], cc[2], 0.96f * a);
						pv(NORM, M, lx, ly, lz, w1, bot * rad, cc[0], cc[1], cc[2], 0.96f * a);
						pv(NORM, M, lx, ly, lz, -w1, bot * rad, cc[0], cc[1], cc[2], 0.96f * a);
					}
				}
				default -> {
				}
			}
		}
		// луна для режима, который идёт по времени суток
		if (sunMoon && m.follow && ly < 0.2f && inView(-lx, -ly, -lz)) {
			float mk = cl01(-c.sy * 3f + 0.3f) * (1f - 0.6f * c.rain) * a;
			if (mk > 0.01f) {
				glow(ADD, M, -lx, -ly, -lz, 0.3f, c(0.7f, 0.8f, 1f), 0.3f * mk);
				disc(NORM, M, -lx, -ly, -lz, 0.055f, c(0.97f, 0.98f, 1f), mk, c(0.84f, 0.89f, 0.97f), mk);
			}
		}
		if (!fx) return;
		// планета
		if ((m.flags & PLANET) != 0) {
			dirOf(2.2f + c.t * 0.0015f, (m.flags & RING) != 0 ? 0.55f : 0.35f, TMP);
			float px = TMP[0], py = TMP[1], pz = TMP[2];
			if (inView(px, py, pz)) {
				boolean ring = (m.flags & RING) != 0;
				float rad = ring ? 0.12f : 0.2f;
				float[] lt = ring ? c(0.95f, 0.78f, 0.52f) : c(0.5f, 0.82f, 0.95f);
				float[] dk = ring ? c(0.3f, 0.17f, 0.12f) : c(0.06f, 0.1f, 0.28f);
				basis(px, py, pz);
				float tilt = 0.35f;
				if (ring) ringQuads(M, px, py, pz, rad, tilt, true, a);
				int seg = 28;
				for (int i = 0; i < seg; i++) {
					double p0 = i * Math.PI * 2 / seg, p1 = (i + 1) * Math.PI * 2 / seg;
					float s0 = 0.5f + 0.5f * (float) Math.cos(p0 - 0.8), s1 = 0.5f + 0.5f * (float) Math.cos(p1 - 0.8);
					pv(NORM, M, px, py, pz, 0, 0, mx(dk[0], lt[0], 0.55f), mx(dk[1], lt[1], 0.55f), mx(dk[2], lt[2], 0.55f), a);
					pv(NORM, M, px, py, pz, (float) Math.cos(p0) * rad, (float) Math.sin(p0) * rad, mx(dk[0], lt[0], s0), mx(dk[1], lt[1], s0), mx(dk[2], lt[2], s0), a);
					pv(NORM, M, px, py, pz, (float) Math.cos(p1) * rad, (float) Math.sin(p1) * rad, mx(dk[0], lt[0], s1), mx(dk[1], lt[1], s1), mx(dk[2], lt[2], s1), a);
					pv(NORM, M, px, py, pz, (float) Math.cos(p1) * rad, (float) Math.sin(p1) * rad, mx(dk[0], lt[0], s1), mx(dk[1], lt[1], s1), mx(dk[2], lt[2], s1), a);
				}
				for (int bnd = -1; bnd <= 1; bnd++) {
					float yy = bnd * 0.42f * rad;
					float w = (float) Math.sqrt(Math.max(0f, rad * rad - yy * yy)) * 0.97f;
					float hh = rad * 0.07f;
					pv(NORM, M, px, py, pz, -w, yy - hh, dk[0], dk[1], dk[2], 0.22f * a);
					pv(NORM, M, px, py, pz, w, yy - hh, dk[0], dk[1], dk[2], 0.22f * a);
					pv(NORM, M, px, py, pz, w, yy + hh, dk[0], dk[1], dk[2], 0.22f * a);
					pv(NORM, M, px, py, pz, -w, yy + hh, dk[0], dk[1], dk[2], 0.22f * a);
				}
				if (ring) ringQuads(M, px, py, pz, rad, tilt, false, a);
			}
		}
	}

	private static void ringQuads(Matrix4f M, float px, float py, float pz, float rad, float tilt, boolean back, float a) {
		int seg = 40;
		float ct = (float) Math.cos(tilt), st = (float) Math.sin(tilt);
		for (int i = 0; i < seg; i++) {
			double p0 = i * Math.PI * 2 / seg, p1 = (i + 1) * Math.PI * 2 / seg;
			float sv = (float) Math.sin((p0 + p1) * 0.5);
			if ((sv > 0) != back) continue;
			for (int layer = 0; layer < 2; layer++) {
				float r0 = rad * (layer == 0 ? 1.45f : 1.78f), r1 = rad * (layer == 0 ? 1.7f : 2.0f);
				float al = (layer == 0 ? 0.85f : 0.55f) * a;
				float[] q = new float[8];
				double[] ps = {p0, p1};
				for (int e = 0; e < 2; e++) {
					float cx = (float) Math.cos(ps[e]), sy2 = (float) Math.sin(ps[e]) * 0.28f;
					q[e * 4] = (cx * ct - sy2 * st);
					q[e * 4 + 1] = (cx * st + sy2 * ct);
				}
				pv(NORM, M, px, py, pz, q[0] * r0, q[1] * r0, 0.85f, 0.7f, 0.5f, al);
				pv(NORM, M, px, py, pz, q[4] * r0, q[5] * r0, 0.85f, 0.7f, 0.5f, al);
				pv(NORM, M, px, py, pz, q[4] * r1, q[5] * r1, 0.7f, 0.55f, 0.4f, al);
				pv(NORM, M, px, py, pz, q[0] * r1, q[1] * r1, 0.7f, 0.55f, 0.4f, al);
			}
		}
	}

	private static void starsAndFx(Matrix4f M, Mode m, Ctx c, float vis, float alphaMul) {
		float t = c.t;
		int n = Math.min(MAX_STARS, m.stars);
		float[] sc = m.starCol;
		boolean glitter = (m.flags & GLITTER) != 0;
		boolean ember = (m.flags & EMBER) != 0;
		float visS = (m.flags & STARS_DAY) != 0 ? Math.max(vis, 0.85f) : vis;
		if (n > 0 && visS > 0.02f) {
			for (int i = 0; i < n; i++) {
				float azv = SAZ[i] + t * 0.003f;
				float elv = SEL[i];
				float life = 1f;
				if (ember) {
					float k = (t * 0.03f * (0.4f + STN[i]) + SPH[i]) % 1f;
					elv = 0.02f + k * 0.9f;
					life = (float) Math.sin(k * Math.PI);
					azv += (float) Math.sin(t * 0.6f + SPH[i]) * 0.02f;
				}
				float ce = (float) Math.cos(elv);
				float x = ce * (float) Math.cos(azv), y = (float) Math.sin(elv), z = ce * (float) Math.sin(azv);
				if (!inView(x, y, z)) continue;
				float tw = 0.5f + 0.5f * (float) Math.sin(t * (1f + STN[i] * 3f) + SPH[i]);
				float al = visS * life * (glitter ? tw * tw : 0.3f + 0.7f * tw) * alphaMul;
				float tint = STN[i];
				float r = sc[0] * (0.85f + 0.15f * tint), g = sc[1] * 0.92f, b = sc[2] * (1f - 0.2f * tint);
				float s = SSZ[i] * (glitter ? 1.4f : 1f);
				quadAt(ADD, M, azv, elv, s, r, g, b, al);
				if (SSZ[i] > 0.017f) quadAt(ADD, M, azv, elv, s * 3.2f, r, g, b, al * 0.16f);
			}
		}
		if ((m.flags & AURORA) != 0) aurora(M, t, alphaMul);
		if ((m.flags & SHOOT) != 0 && vis > 0.1f) {
			float cyc = t / 8f;
			int k = (int) cyc;
			float p = (cyc - k) * 8f / 1.1f;
			if (p < 1f) {
				float a0 = rnd(k, 9) * 6.2831855f, e0 = 0.55f + rnd(k, 10) * 0.6f;
				float az1 = a0 + p * 0.5f, el1 = e0 - p * 0.33f;
				float al = vis * (1f - p) * alphaMul;
				for (int q = 0; q < 12; q++) {
					float f = q / 12f;
					quadAt(ADD, M, az1 - f * 0.2f, el1 + f * 0.13f, 0.008f * (1f - f * 0.6f), 1f, 1f, 1f, al * (1f - f));
				}
			}
		}
		if ((m.flags & LIGHTNING) != 0 && c.flash > 0.25f) {
			int n2 = (int) Math.floor(t / 7.5f);
			float a0 = rnd(n2, 21) * 6.2831855f;
			float az1 = a0, el1 = 1.0f;
			float ox = 0;
			for (int sgm = 0; sgm < 9; sgm++) {
				float na = az1 + (rnd(n2 * 13 + sgm, 22) - 0.5f) * 0.12f;
				float ne = el1 - 0.11f;
				for (int th = 0; th < 3; th++) {
					float f = th / 3f;
					quadAt(ADD, M, mx(az1, na, f), mx(el1, ne, f), 0.007f, 0.8f, 0.85f, 1f, cl01(c.flash) * alphaMul);
				}
				az1 = na;
				el1 = ne;
			}
		}
		if (m.sun == SUN_ECLIPSE) {
			float[] L = c.L[0];
			if (inView(L[0], L[1], L[2])) {
				basis(L[0], L[1], L[2]);
				for (int i = 0; i < 16; i++) {
					float ang = i * 0.3927f + t * 0.02f;
					float len = (0.12f + 0.2f * rnd(i, 31)) * (0.85f + 0.15f * (float) Math.sin(t * 0.8f + i));
					float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
					float rr = m.sunR;
					float wd = 0.03f;
					pv(ADD, M, L[0], L[1], L[2], ca * rr - sa * wd, sa * rr + ca * wd, 1f, 0.85f, 0.6f, 0.55f * alphaMul);
					pv(ADD, M, L[0], L[1], L[2], ca * rr + sa * wd, sa * rr - ca * wd, 1f, 0.85f, 0.6f, 0.55f * alphaMul);
					pv(ADD, M, L[0], L[1], L[2], ca * (rr + len), sa * (rr + len), 1f, 0.7f, 0.5f, 0f);
					pv(ADD, M, L[0], L[1], L[2], ca * (rr + len), sa * (rr + len), 1f, 0.7f, 0.5f, 0f);
				}
				// «бриллиантовое кольцо»
				float pulse = 0.65f + 0.35f * (float) Math.sin(t * 0.5f);
				glow(ADD, M, L[0] + 0.0f, L[1], L[2], m.sunR * 1.5f, c(1f, 0.9f, 0.7f), 0.35f * pulse * alphaMul);
			}
		}
	}

	private static void aurora(Matrix4f M, float t, float alphaMul) {
		for (int band = 0; band < 3; band++) {
			float centre = (float) Math.PI * (1.2f + 0.3f * band) + 0.25f * (float) Math.sin(t * 0.06f + band);
			int seg = 44;
			for (int i = 0; i < seg; i++) {
				float f0 = i / (float) seg, f1 = (i + 1) / (float) seg;
				float a0 = centre + (f0 - 0.5f) * 1.9f, a1 = centre + (f1 - 0.5f) * 1.9f;
				float w0 = (float) Math.sin(t * 0.7f + f0 * 7f + band * 2f), w1 = (float) Math.sin(t * 0.7f + f1 * 7f + band * 2f);
				float ray0 = 0.7f + 0.3f * (float) Math.sin(f0 * 53f + t * 0.9f), ray1 = 0.7f + 0.3f * (float) Math.sin(f1 * 53f + t * 0.9f);
				float low = 0.14f + 0.05f * band;
				float top0 = low + 0.34f + 0.16f * w0, top1 = low + 0.34f + 0.16f * w1;
				float h0 = 0.5f + 0.5f * (float) Math.sin(t * 0.18f + f0 * 3f + band), h1 = 0.5f + 0.5f * (float) Math.sin(t * 0.18f + f1 * 3f + band);
				float e0 = (float) Math.sin(f0 * Math.PI), e1 = (float) Math.sin(f1 * Math.PI);
				float al0 = 0.6f * e0 * ray0 * alphaMul, al1 = 0.6f * e1 * ray1 * alphaMul;
				float midA0 = low + (top0 - low) * 0.45f, midA1 = low + (top1 - low) * 0.45f;
				quadStrip(M, a0, a1, low + 0.02f * w0, low + 0.02f * w1, midA0, midA1, 0.2f + 0.5f * h0, 1f - 0.3f * h0, 0.45f + 0.45f * h0, 0.2f + 0.5f * h1, 1f - 0.3f * h1, 0.45f + 0.45f * h1, al0, al1, 0.8f);
				quadStrip(M, a0, a1, midA0, midA1, top0, top1, 0.2f + 0.5f * h0, 1f - 0.3f * h0, 0.45f + 0.45f * h0, 0.2f + 0.5f * h1, 1f - 0.3f * h1, 0.45f + 0.45f * h1, al0 * 0.8f, al1 * 0.8f, 0f);
			}
		}
	}

	private static void quadStrip(Matrix4f M, float a0, float a1, float e0a, float e1a, float e0b, float e1b,
								  float r0, float g0, float b0, float r1, float g1, float b1, float aLow0, float aLow1, float topK) {
		pt(M, a0, e0a, r0, g0, b0, aLow0);
		pt(M, a1, e1a, r1, g1, b1, aLow1);
		pt(M, a1, e1b, r1, g1, b1, aLow1 * topK);
		pt(M, a0, e0b, r0, g0, b0, aLow0 * topK);
	}

	private static void pt(Matrix4f M, float azv, float elv, float r, float g, float b, float a) {
		float ce = (float) Math.cos(elv);
		ADD.vertex(M, ce * (float) Math.cos(azv) * BODY_R, (float) Math.sin(elv) * BODY_R, ce * (float) Math.sin(azv) * BODY_R, r, g, b, a);
	}

	// ---- публичное API ----

	/** Цвет у горизонта для тумана (0..1). */
	public static float[] fogColor() {
		return fog;
	}

	/** Плавно подтягивает цвет тумана к цвету горизонта (используется шейдерным небом). */
	public static void setFog(float r, float g, float b, float dt) {
		float k = Math.min(1f, dt * 4f);
		fog[0] += (r - fog[0]) * k;
		fog[1] += (g - fog[1]) * k;
		fog[2] += (b - fog[2]) * k;
	}

	public static boolean isFailed() {
		return failed;
	}

	public static void render(WorldRenderContext ctx, int mode, float intensity, float speed, float cloudAmount, float cloudSpeed,
							  boolean bodies, boolean fx, int detail) {
		if (SkyShader.render(ctx, mode, intensity, speed, cloudAmount, cloudSpeed, bodies, fx, detail)) return;
		if (failed) return;
		ClientWorld world = ctx.world();
		MatrixStack ms = ctx.matrixStack();
		if (world == null || ms == null) return;
		if (world.getDimensionEffects().getSkyType() != DimensionEffects.SkyType.NORMAL) return;
		if (ctx.camera().getSubmersionType() != CameraSubmersionType.NONE) return;
		mode = Math.max(0, Math.min(MODES.length - 1, mode));
		int wantAz = detail <= 0 ? 96 : detail == 1 ? 144 : MAX_AZ;
		int wantEl = detail <= 0 ? 30 : detail == 1 ? 44 : MAX_EL;
		if (az != wantAz) initGrid(wantAz, wantEl);

		long now = System.nanoTime();
		float dt = lastNs == 0 ? 0.016f : Math.min(0.1f, (now - lastNs) / 1.0e9f);
		lastNs = now;
		if (curMode < 0) curMode = mode;
		if (mode != curMode) {
			prevMode = curMode;
			curMode = mode;
			blend = 0f;
		}
		if (blend < 1f) blend = Math.min(1f, blend + dt / 1.8f);

		float td = ctx.tickDelta();
		Ctx c = CTX;
		c.t = now / 1.0e9f * speed;
		double theta = world.getSkyAngle(td) * Math.PI * 2.0;
		c.sx = (float) -Math.sin(theta);
		c.sy = (float) Math.cos(theta);
		c.day = cl01(c.sy * 4f + 0.35f);
		c.warm = cl01(1f - Math.abs(c.sy) * 3.5f);
		c.night = cl01(-c.sy * 3f + 0.3f) * (1f - world.getRainGradient(td));
		c.rain = world.getRainGradient(td);
		c.thunder = world.getThunderGradient(td);
		c.cloudAmt = cloudAmount;
		c.cloudSpd = cloudSpeed;
		c.camX = (float) ctx.camera().getPos().x * 0.0035f;
		c.camZ = (float) ctx.camera().getPos().z * 0.0035f;
		Mode cm = MODES[curMode];
		c.flash = ((cm.flags & LIGHTNING) != 0 ? flashAt(c.t) : 0f);
		prepare(c, cm, 0);
		if (blend < 1f && prevMode >= 0) {
			prepare(c, MODES[prevMode], 1);
			if ((MODES[prevMode].flags & LIGHTNING) != 0) c.flash = Math.max(c.flash, flashAt(c.t) * (1f - blend));
		}

		// порция пересчёта цветов за кадр
		int stride = az + 1;
		long budget = Math.max(500_000L, Math.min(1_600_000L, (long) (dt * 0.05e9f)));
		long t0 = System.nanoTime();
		int rows = el + 1;
		int done = 0;
		while (done < rows) {
			int j = nextRow;
			for (int i = 0; i <= az; i++) {
				int k = j * stride + i;
				evalBlend(0, c, dx[k], dy[k], dz[k], OUT);
				tr[k] = OUT[0]; tg[k] = OUT[1]; tb[k] = OUT[2];
			}
			nextRow = (nextRow + 1) % rows;
			done++;
			if (!primed && done < rows) continue;
			if (System.nanoTime() - t0 > budget) break;
		}
		if (!primed && done >= rows) {
			System.arraycopy(tr, 0, sr, 0, tr.length);
			System.arraycopy(tg, 0, sg, 0, tg.length);
			System.arraycopy(tb, 0, sb, 0, tb.length);
			primed = true;
		}
		float ease = Math.min(1f, dt * 9f);
		int n = sr.length;
		for (int k = 0; k < n; k++) {
			sr[k] += (tr[k] - sr[k]) * ease;
			sg[k] += (tg[k] - sg[k]) * ease;
			sb[k] += (tb[k] - sb[k]) * ease;
		}

		// цвет тумана у горизонта
		float fr = 0, fg = 0, fb = 0;
		for (int q = 0; q < 4; q++) {
			float aa = q * 1.5708f;
			evalBlend(0, c, (float) Math.cos(aa) * 0.999f, 0.04f, (float) Math.sin(aa) * 0.999f, OUT);
			fr += OUT[0] * 0.25f; fg += OUT[1] * 0.25f; fb += OUT[2] * 0.25f;
		}
		fog[0] += (fr - fog[0]) * Math.min(1f, dt * 4f);
		fog[1] += (fg - fog[1]) * Math.min(1f, dt * 4f);
		fog[2] += (fb - fog[2]) * Math.min(1f, dt * 4f);

		float yaw = (float) Math.toRadians(ctx.camera().getYaw());
		float pitch = (float) Math.toRadians(ctx.camera().getPitch());
		fwx = -(float) Math.sin(yaw) * (float) Math.cos(pitch);
		fwy = -(float) Math.sin(pitch);
		fwz = (float) Math.cos(yaw) * (float) Math.cos(pitch);

		Matrix4f M = ms.peek().getPositionMatrix();
		float al = cl01(intensity);
		try {
			for (int j = 0; j < el; j++) {
				for (int i = 0; i < az; i++) {
					int a = j * stride + i;
					int b = a + 1;
					int cc = b + stride;
					int d = a + stride;
					if (!inView(dx[a], dy[a], dz[a]) && !inView(dx[cc], dy[cc], dz[cc])) continue;
					NORM.vertex(M, dx[a] * RADIUS, dy[a] * RADIUS, dz[a] * RADIUS, sr[a], sg[a], sb[a], al);
					NORM.vertex(M, dx[b] * RADIUS, dy[b] * RADIUS, dz[b] * RADIUS, sr[b], sg[b], sb[b], al);
					NORM.vertex(M, dx[cc] * RADIUS, dy[cc] * RADIUS, dz[cc] * RADIUS, sr[cc], sg[cc], sb[cc], al);
					NORM.vertex(M, dx[d] * RADIUS, dy[d] * RADIUS, dz[d] * RADIUS, sr[d], sg[d], sb[d], al);
				}
			}
			NORM.flush();

			// небесные тела и эффекты текущего режима (и уходящего, пока идёт смена)
			float k = blend * blend * (3f - 2f * blend);
			drawMode(M, cm, c, k * al, bodies, fx);
			if (blend < 1f && prevMode >= 0) {
				Mode pm = MODES[prevMode];
				prepare(c, pm, 0);
				drawMode(M, pm, c, (1f - k) * al, bodies, fx);
				prepare(c, cm, 0);
			}
		} finally {
			NORM.flush();
			ADD.flush();
		}
	}

	private static void drawMode(Matrix4f M, Mode m, Ctx c, float a, boolean bodies, boolean fx) {
		if (a < 0.01f) return;
		float vis = m.follow ? c.night : m.night;
		// 1) свечения и звёзды (аддитивно)
		if (fx) starsAndFxBefore(M, m, c, vis, a);
		ADD.flush();
		// 2) диски тел
		bodies(M, m, c, vis, a, bodies, fx);
		NORM.flush();
		ADD.flush();
		// 3) лучи, молнии, сияние поверх
		if (fx) starsAndFx(M, m, c, vis, a);
		ADD.flush();
	}

	private static void starsAndFxBefore(Matrix4f M, Mode m, Ctx c, float vis, float a) {
		// пока ничего отдельного: свечения тел рисует bodies() вместе с дисками
	}

	// ============ ПРЕВЬЮ ДЛЯ КАРТОЧЕК ============
	private static final class Prev {
		int[] cols;
		float lastT = -1f;
	}

	private static final Prev[] PREV = new Prev[MODES.length];
	private static final Ctx PC = new Ctx();
	private static final float[] PO = new float[3];

	private static void circle(DrawContext d, int cx, int cy, int r, int argb) {
		for (int dy2 = -r; dy2 <= r; dy2++) {
			int w = (int) Math.sqrt(Math.max(0, r * r - dy2 * dy2));
			d.fill(cx - w, cy + dy2, cx + w + 1, cy + dy2 + 1, argb);
		}
	}

	private static int argb(float r, float g, float b, float a) {
		return (Math.max(0, Math.min(255, (int) (a * 255))) << 24) | (Math.max(0, Math.min(255, (int) (r * 255))) << 16)
				| (Math.max(0, Math.min(255, (int) (g * 255))) << 8) | Math.max(0, Math.min(255, (int) (b * 255)));
	}

	/** Живое превью режима в квадрате (x,y,s): настоящий расчёт неба по сетке, плюс солнце, звёзды, сияние. t — время демонстрации. */
	public static void preview(DrawContext d, int mode, int x, int y, int s, float t, float alpha) {
		if (SkyShader.preview(d, Math.max(0, Math.min(MODES.length - 1, mode)), x, y, s, t, alpha)) return;
		mode = Math.max(0, Math.min(MODES.length - 1, mode));
		Mode m = MODES[mode];
		Ctx c = PC;
		c.t = t * 1.6f + 5f;
		float sunAng = m.follow ? 0.42f + 0.38f * (float) Math.sin(t * 0.55f) : m.sunEl;
		float azc = m.follow ? 0f : m.sunAz;
		if (m.follow) {
			c.sx = (float) Math.cos(sunAng); c.sy = (float) Math.sin(sunAng);
		} else {
			c.sx = 1; c.sy = 0;
		}
		c.day = cl01(c.sy * 4f + 0.35f);
		c.warm = cl01(1f - Math.abs(c.sy) * 3.5f);
		c.night = cl01(-c.sy * 3f + 0.3f);
		c.rain = 0; c.thunder = 0; c.cloudAmt = 50f; c.cloudSpd = 1f; c.camX = 0; c.camZ = 0;
		c.flash = (m.flags & LIGHTNING) != 0 ? flashAt(c.t) : 0f;
		prepare(c, m, 0);
		int cells = Math.max(12, s / 3);
		Prev p = PREV[mode];
		if (p == null) {
			p = PREV[mode] = new Prev();
		}
		if (p.cols == null || p.cols.length != cells * cells || p.lastT != t) {
			p.cols = new int[cells * cells];
			p.lastT = t;
			for (int j = 0; j < cells; j++) {
				float ev = mx(1.15f, -0.04f, j / (float) (cells - 1));
				float ce = (float) Math.cos(ev), se = (float) Math.sin(ev);
				for (int i = 0; i < cells; i++) {
					float a = azc + (i / (float) (cells - 1) - 0.5f) * 1.6f;
					eval(m, 0, ce * (float) Math.cos(a), se, ce * (float) Math.sin(a), c, PO);
					p.cols[j * cells + i] = argb(PO[0], PO[1], PO[2], alpha);
				}
			}
		}
		for (int j = 0; j < cells; j++) {
			int y0 = y + j * s / cells, y1 = y + (j + 1) * s / cells;
			for (int i = 0; i < cells; i++) {
				d.fill(x + i * s / cells, y0, x + (i + 1) * s / cells, y1, p.cols[j * cells + i]);
			}
		}
		// проекция направления (az, el) в пиксели превью
		float vis = m.follow ? c.night : m.night;
		float visS = (m.flags & STARS_DAY) != 0 ? Math.max(vis, 0.85f) : vis;
		int n = Math.min(40, m.stars / 8);
		if (visS > 0.05f) {
			for (int i = 0; i < n; i++) {
				float px = x + rnd(i, 41) * s;
				float py = y + rnd(i, 42) * s * 0.72f;
				float tw = 0.5f + 0.5f * (float) Math.sin(c.t * (1f + rnd(i, 43) * 2f) + i);
				int sc2 = (m.flags & EMBER) != 0 ? 2 : 1;
				d.fill((int) px, (int) py, (int) px + sc2, (int) py + sc2, argb(m.starCol[0], m.starCol[1], m.starCol[2], visS * tw * alpha));
			}
		}
		if ((m.flags & AURORA) != 0) {
			for (int i = 0; i < s; i += 2) {
				float f = i / (float) s;
				float wv = (float) Math.sin(c.t * 0.9f + f * 7f);
				int top = y + (int) (s * (0.25f + 0.1f * wv));
				int bot = y + (int) (s * 0.62f);
				float h0 = 0.5f + 0.5f * (float) Math.sin(c.t * 0.3f + f * 3f);
				int c1 = argb(0.2f + 0.5f * h0, 1f - 0.3f * h0, 0.5f + 0.4f * h0, 0f);
				int c2 = argb(0.2f + 0.5f * h0, 1f - 0.3f * h0, 0.5f + 0.4f * h0, 0.55f * (float) Math.sin(f * Math.PI) * alpha);
				d.fillGradient(x + i, top, x + i + 2, bot, c1, c2);
			}
		}
		// светило
		float lx = m.follow ? c.sx : (float) (Math.cos(m.sunEl));
		float ly = m.follow ? c.sy : (float) Math.sin(m.sunEl);
		float evS = (float) Math.atan2(ly, lx);
		if (!m.follow) evS = m.sunEl;
		if (m.follow) evS = sunAng;
		float jy = (1.15f - evS) / 1.19f;
		float jx = 0.5f;
		int sx2 = x + (int) (jx * s), sy2 = y + (int) (jy * s);
		int r = Math.max(2, (int) (Math.max(m.sunR, 0.05f) * s * 1.4f));
		if (m.sun != SUN_NONE && sy2 < y + s) {
			float[] sc = m.sunCol;
			switch (m.sun) {
				case SUN_DISC, SUN_SOFT, SUN_TWIN -> {
					circle(d, sx2, sy2, r + 3, argb(sc[0], sc[1], sc[2], 0.25f * alpha));
					if (m.sun != SUN_SOFT) circle(d, sx2, sy2, r, argb(1f, 1f, 0.95f, alpha));
					if (m.sun == SUN_TWIN) circle(d, sx2 + r * 3, sy2 - r, Math.max(2, r / 2), argb(0.65f, 0.8f, 1f, alpha));
				}
				case SUN_MOON -> {
					circle(d, sx2, sy2, r + 3, argb(0.8f, 0.88f, 1f, 0.2f * alpha));
					circle(d, sx2, sy2, r, argb(0.95f, 0.97f, 1f, alpha));
					circle(d, sx2 - r / 3, sy2 - r / 4, Math.max(1, r / 4), argb(0.7f, 0.76f, 0.88f, alpha));
					circle(d, sx2 + r / 3, sy2 + r / 3, Math.max(1, r / 5), argb(0.7f, 0.76f, 0.88f, alpha));
				}
				case SUN_ECLIPSE -> {
					circle(d, sx2, sy2, r + 5, argb(1f, 0.8f, 0.5f, 0.3f * alpha));
					circle(d, sx2, sy2, r + 2, argb(1f, 0.85f, 0.6f, 0.45f * alpha));
					circle(d, sx2, sy2, r, argb(0f, 0f, 0f, alpha));
				}
				case SUN_RETRO -> {
					for (int dy2 = -r; dy2 <= r; dy2++) {
						int row = (dy2 + r);
						if (dy2 > 0 && (row / 2) % 3 == 2 + (dy2 > r / 2 ? 0 : 3)) continue;
						float k = (dy2 + r) / (2f * r);
						int w = (int) Math.sqrt(Math.max(0, r * r - dy2 * dy2));
						d.fill(sx2 - w, sy2 + dy2, sx2 + w + 1, sy2 + dy2 + 1, argb(1f, mx(0.9f, 0.15f, k), mx(0.3f, 0.55f, k), alpha));
					}
				}
				default -> {
				}
			}
		}
		if (m.follow && c.sy < 0.12f) {
			circle(d, x + (int) (0.5f * s), y + (int) (0.2f * s), 4, argb(0.95f, 0.97f, 1f, c.night * alpha));
		}
		if ((m.flags & PLANET) != 0) {
			int pr = Math.max(4, s / 9);
			int pcx = x + (int) (s * 0.78f), pcy = y + (int) (s * 0.28f);
			boolean ring = (m.flags & RING) != 0;
			float[] lt = ring ? c(0.95f, 0.78f, 0.52f) : c(0.5f, 0.82f, 0.95f);
			if (ring) {
				for (int a = 0; a < 40; a++) {
					double an = a / 40.0 * Math.PI * 2;
					d.fill(pcx + (int) (Math.cos(an) * pr * 1.9), pcy + (int) (Math.sin(an) * pr * 0.5), pcx + (int) (Math.cos(an) * pr * 1.9) + 1, pcy + (int) (Math.sin(an) * pr * 0.5) + 1, argb(0.85f, 0.7f, 0.5f, alpha));
				}
			}
			circle(d, pcx, pcy, pr, argb(lt[0], lt[1], lt[2], alpha));
			circle(d, pcx + pr / 3, pcy + pr / 3, pr * 2 / 3, argb(lt[0] * 0.45f, lt[1] * 0.45f, lt[2] * 0.5f, 0.6f * alpha));
		}
		if ((m.flags & LIGHTNING) != 0 && c.flash > 0.3f) {
			int bx = x + (int) (rnd((int) (c.t / 7.5f), 21) * s * 0.6f + s * 0.2f);
			int by = y;
			for (int q = 0; q < 9; q++) {
				int nx = bx + (int) ((rnd(q, 22) - 0.5f) * 10);
				d.fill(Math.min(bx, nx), by, Math.min(bx, nx) + 2, by + s / 9, argb(0.9f, 0.92f, 1f, c.flash * alpha));
				bx = nx;
				by += s / 9;
			}
		}
	}
}
