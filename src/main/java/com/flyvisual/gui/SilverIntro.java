package com.flyvisual.gui;

import net.minecraft.client.util.math.MatrixStack;

import static com.flyvisual.gui.QuadBatch.TWO_PI;
import static com.flyvisual.gui.QuadBatch.col;

/**
 * Заставка темы «Серебро»: большое круглое кольцо загрузки (дуга прогресса с мягким хвостом и закруглённым концом,
 * кольцо делений, два медленно вращающихся внутренних кольца, три светящихся точки с шлейфами) и название FlyVisual сверху.
 * Название нарисовано линиями, а не шрифтом: на старте игры шрифты ещё не загружены.
 * Временные точки те же, что у классической заставки (BOOM, FADE), поэтому работает с тем же кодом подгонки конца загрузки.
 * Вместо вспышки кольцо замыкается, расходится мягкой волной, и экран плавно проявляется. Никаких квадратов.
 */
public final class SilverIntro {
	private final QuadBatch fx = new QuadBatch();
	private float disp;
	private float lastTi = -1.0f;

	// Буквы: набор ломаных линий в единицах высоты заглавной буквы (y вверх), ширина и отступ
	private static final float[][][] GLYPHS = {
			// F
			{{0, 0, 0, 1, 0.5f, 1}, {0, 0.55f, 0.4f, 0.55f}},
			// l
			{{0.05f, 0, 0.05f, 1}},
			// y
			{{0, 0.62f, 0.22f, 0.02f}, {0.44f, 0.62f, 0.14f, -0.36f}},
			// V
			{{0, 1, 0.3f, 0, 0.6f, 1}},
			// i
			{{0.05f, 0, 0.05f, 0.62f}, {0.05f, 0.86f, 0.05f, 0.9f}},
			// s
			{{0.4f, 0.5f, 0.3f, 0.6f, 0.15f, 0.62f, 0.04f, 0.52f, 0.08f, 0.4f, 0.2f, 0.33f, 0.34f, 0.25f, 0.38f, 0.1f, 0.28f, 0.01f, 0.12f, 0, 0, 0.1f}},
			// u
			{{0, 0.62f, 0, 0.15f, 0.08f, 0.03f, 0.2f, 0, 0.32f, 0.03f, 0.4f, 0.15f}, {0.4f, 0.62f, 0.4f, 0}},
			// a
			{circle(0.2f, 0.31f, 0.28f), {0.4f, 0.6f, 0.4f, 0}},
			// l
			{{0.05f, 0, 0.05f, 1}}};
	private static final float[] WIDTH = {0.5f, 0.1f, 0.44f, 0.6f, 0.1f, 0.4f, 0.4f, 0.4f, 0.1f};

	private static float[] circle(float cx, float cy, float r) {
		float[] p = new float[34];
		for (int i = 0; i <= 16; i++) {
			float a = i / 16.0f * TWO_PI;
			p[i * 2] = cx + (float) Math.cos(a) * r;
			p[i * 2 + 1] = cy + (float) Math.sin(a) * r;
		}
		return p;
	}

	public void reset() {
		disp = 0.0f;
		lastTi = -1.0f;
	}

	private static float clamp01(float x) {
		return x < 0.0f ? 0.0f : (x > 1.0f ? 1.0f : x);
	}

	private static float smooth(float e0, float e1, float x) {
		float t = clamp01((x - e0) / (e1 - e0));
		return t * t * (3.0f - 2.0f * t);
	}

	/**
	 * @param ti       секунды на часах анимации
	 * @param trigger  момент начала завершения (секунды); Float.MAX_VALUE, пока загрузка идёт
	 * @param progress прогресс загрузки 0..1
	 * @param fadeIn   за сколько секунд тёмная завеса появляется (0 = сразу)
	 */
	public void draw(MatrixStack m, int width, int height, float ti, float trigger, float s, float progress, float fadeIn) {
		float cx = width / 2.0f;
		float cy = height / 2.0f + 16.0f * s;
		boolean fired = trigger < 1.0e8f;
		float c = fired ? ti - trigger : -1.0f;
		float after = fired ? ti - (trigger + IntroFx.BOOM) : -1.0f;
		float dt = lastTi < 0.0f ? 0.0f : Math.max(0.0f, Math.min(0.1f, ti - lastTi));
		lastTi = ti;
		float target = fired ? 1.0f : clamp01(progress);
		disp += (target - disp) * (1.0f - (float) Math.exp(-dt * (fired ? 6.0f : 4.0f)));
		if (disp > target) disp = target;

		float intro = smooth(0.0f, 0.9f, ti);
		float done = fired ? smooth(0.0f, IntroFx.BOOM, c) : 0.0f;
		float fadeAll = 1.0f - smooth(0.0f, 0.4f, after);
		float veilIn = fadeIn > 0.0f ? smooth(0.0f, fadeIn, ti) : 1.0f;
		float veil = veilIn * (1.0f - smooth(0.0f, IntroFx.FADE, after));
		float a = intro * fadeAll;
		float R = 58.0f * s;

		fx.setTint(null);
		fx.begin(m);
		try {
			if (veil > 0.003f) {
				fx.gradV(0.0f, 0.0f, width, height, col(veil, 0x0E0F11), col(veil, 0x1B1D20));
			}
			fx.additive(true);
			fx.glow(cx, cy, R * 2.6f, col(0.09f * a, 0xB4B9C2), col(0.0f, 0xB4B9C2));

			// Дорожка и кольцо делений
			fx.ring(cx, cy, R - 0.8f * s, R + 0.8f * s, col(0.16f * a, 0xC8CCD2));
			float head = -1.5707964f + TWO_PI * disp;
			int ticks = 90;
			for (int i = 0; i < ticks; i++) {
				float ang = -1.5707964f + TWO_PI * i / ticks;
				float frac = (float) i / ticks;
				boolean major = i % 6 == 0;
				float lit = frac <= disp ? 1.0f : 0.0f;
				float near = clamp01(1.0f - (head - ang) / 0.9f);
				float al = a * (0.12f + lit * (0.30f + 0.5f * near * near));
				if (al < 0.01f) continue;
				float r0 = R + 11.0f * s;
				float r1 = r0 + (major ? 6.0f : 3.4f) * s;
				float cs = (float) Math.cos(ang);
				float sn = (float) Math.sin(ang);
				fx.line(cx + cs * r0, cy + sn * r0, cx + cs * r1, cy + sn * r1, (major ? 1.5f : 1.0f) * Math.max(1.0f, s * 0.8f),
						col(al, 0xE4E7EB), col(al, 0xE4E7EB));
			}

			// Дуга прогресса: тёмно-серая у начала, белая у конца, закруглённые края и мягкий хвост света
			float arcLen = Math.max(0.07f, TWO_PI * disp);
			float th = 3.0f * s;
			fx.arc(cx, cy, R - th, R + th, -1.5707964f, -1.5707964f + arcLen, col(0.35f * a, 0x8A9099), col(0.95f * a, 0xFFFFFF));
			fx.glow(cx + (float) Math.cos(-1.5707964f) * R, cy + (float) Math.sin(-1.5707964f) * R, th, col(0.55f * a, 0xB4B9C2), col(0.0f, 0xB4B9C2));
			float hx = cx + (float) Math.cos(-1.5707964f + arcLen) * R;
			float hy = cy + (float) Math.sin(-1.5707964f + arcLen) * R;
			fx.disc(hx, hy, th, col(0.98f * a, 0xFFFFFF));
			fx.glow(hx, hy, th * 5.0f, col(0.45f * a, 0xE4E7EB), col(0.0f, 0xE4E7EB));
			fx.arc(cx, cy, R - th * 1.8f, R + th * 1.8f, -1.5707964f + arcLen - 0.55f, -1.5707964f + arcLen,
					col(0.0f, 0xE4E7EB), col(0.22f * a, 0xE4E7EB));

			// Внутренние кольца: штрихи и три дуги вращаются в разные стороны
			float rd = R - 15.0f * s;
			int dashes = 36;
			for (int i = 0; i < dashes; i++) {
				float a0 = ti * 0.32f + i * TWO_PI / dashes;
				fx.arc(cx, cy, rd - 0.8f * s, rd + 0.8f * s, a0, a0 + 0.10f, col(0.30f * a, 0xC8CCD2), col(0.30f * a, 0xC8CCD2));
			}
			float rr = R - 27.0f * s;
			for (int k = 0; k < 3; k++) {
				float a0 = -ti * 0.55f + k * TWO_PI / 3.0f;
				fx.arc(cx, cy, rr - 1.1f * s, rr + 1.1f * s, a0, a0 + 1.15f, col(0.0f, 0xE4E7EB), col(0.55f * a, 0xE4E7EB));
			}
			fx.ring(cx, cy, R - 38.0f * s, R - 37.4f * s, col(0.10f * a, 0xC8CCD2));

			// Три точки с шлейфами на внешней орбите
			float ro = R + 27.0f * s;
			for (int k = 0; k < 3; k++) {
				float base = ti * 1.1f + k * TWO_PI / 3.0f;
				for (int j = 0; j < 8; j++) {
					float ang = base - j * 0.075f;
					float al = a * (1.0f - j / 8.0f) * 0.7f;
					fx.disc(cx + (float) Math.cos(ang) * ro, cy + (float) Math.sin(ang) * ro, (2.0f - j * 0.17f) * s, col(al, 0xE4E7EB));
				}
			}

			// Центр: мягкое дыхание
			float pulse = 0.5f + 0.5f * (float) Math.sin(ti * 2.2f);
			float cr = (6.0f + 1.8f * pulse + 8.0f * done) * s;
			fx.glow(cx, cy, cr * 3.0f, col(0.20f * a, 0xE4E7EB), col(0.0f, 0xE4E7EB));
			fx.disc(cx, cy, cr * 0.45f, col(0.85f * a, 0xFFFFFF));
			fx.ring(cx, cy, cr * 0.9f, cr * 0.9f + 0.9f * s, col(0.5f * a, 0xE4E7EB));

			// Завершение: мягкая волна расходится от кольца
			if (fired) {
				float ph = clamp01(c / 1.1f);
				float wr = R * (1.0f + 1.6f * (1.0f - (1.0f - ph) * (1.0f - ph)));
				float wa = (1.0f - ph) * 0.5f * fadeAll;
				fx.ringBand(cx, cy, wr - 6.0f * s, wr, col(0.0f, 0xE4E7EB), col(wa, 0xE4E7EB));
				fx.ringBand(cx, cy, wr, wr + 6.0f * s, col(wa, 0xE4E7EB), col(0.0f, 0xE4E7EB));
			}

			// Название сверху
			float ta = smooth(0.3f, 1.3f, ti) * (1.0f - smooth(0.0f, 0.5f, c)) * fadeAll;
			if (ta > 0.01f) title(cx, cy - R - 30.0f * s, 24.0f * s, ta);
		} finally {
			fx.flush();
		}
	}

	/** Название FlyVisual: ломаные линии с круглыми концами, свечение под ними. */
	private void title(float cx, float baseY, float u, float a) {
		float gap = 0.2f;
		float total = -gap;
		for (float wd : WIDTH) total += wd + gap;
		float x = cx - total * u / 2.0f;
		float th = Math.max(2.0f, u * 0.115f);
		for (int pass = 0; pass < 2; pass++) {
			float t = pass == 0 ? th * 2.6f : th;
			int col = pass == 0 ? col(0.10f * a, 0xC8CCD2) : col(0.95f * a, 0xEEF0F3);
			float px = x;
			for (int g = 0; g < GLYPHS.length; g++) {
				float[][] strokes = GLYPHS[g];
				for (float[] st : strokes) {
					for (int i = 0; i + 3 < st.length; i += 2) {
						float x1 = px + st[i] * u;
						float y1 = baseY - st[i + 1] * u;
						float x2 = px + st[i + 2] * u;
						float y2 = baseY - st[i + 3] * u;
						fx.line(x1, y1, x2, y2, t, col, col);
						fx.disc(x1, y1, t * 0.5f, col);
					}
					int last = st.length - 2;
					fx.disc(px + st[last] * u, baseY - st[last + 1] * u, t * 0.5f, col);
				}
				px += (WIDTH[g] + gap) * u;
			}
		}
	}
}
