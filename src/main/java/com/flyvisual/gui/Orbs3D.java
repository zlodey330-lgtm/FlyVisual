package com.flyvisual.gui;

import static com.flyvisual.gui.QuadBatch.TWO_PI;
import static com.flyvisual.gui.QuadBatch.col;

/**
 * Объёмные светящиеся сферы с кольцами, которые медленно дрейфуют на разной глубине. Свет падает слева сверху:
 * тёмный низ, яркая середина, блик, ободок света и мягкая тень с другой стороны. Дальние сферы меньше и тусклее.
 * Положение не зависит от мыши. Рисуется тем же пакетом, что и фон: десятки фигур, один вызов.
 */
final class Orbs3D {
	private static final int COUNT = 7;
	// x, y (0..1 от экрана), радиус (доля высоты), глубина (0 далеко .. 1 близко), цвет, кольцо (0 нет)
	private static final float[][] ORBS = {
			{0.80f, 0.30f, 0.17f, 0.95f, 0.0f, 1.0f},
			{0.16f, 0.72f, 0.12f, 0.80f, 1.0f, 0.0f},
			{0.62f, 0.80f, 0.075f, 0.55f, 2.0f, 0.0f},
			{0.40f, 0.20f, 0.05f, 0.40f, 1.0f, 0.0f},
			{0.92f, 0.78f, 0.045f, 0.30f, 0.0f, 0.0f},
			{0.28f, 0.45f, 0.03f, 0.22f, 2.0f, 0.0f},
			{0.70f, 0.55f, 0.028f, 0.18f, 0.0f, 0.0f}};
	private static final int[][] PALETTE = {
			{0xB894FF, 0x5B34C8, 0x1B0F45},
			{0x8EB8FF, 0x3A5FD0, 0x0E1B45},
			{0xE0A8FF, 0x8A3FC4, 0x2A0F45}};

	private Orbs3D() {
	}

	static void draw(QuadBatch fx, int w, int h, float t, int quality) {
		int n = quality >= 12 ? COUNT : COUNT - 2;
		// Дальние рисуем первыми
		for (int pass = 0; pass < 2; pass++) {
			for (int i = 0; i < n; i++) {
				float[] o = ORBS[i];
				float depth = o[3];
				float k = (float) h;
				float r = o[2] * k;
				float ph = i * 1.9f;
				float x = (o[0] + 0.012f * (float) Math.sin(t * 0.13f + ph)) * w;
				float y = (o[1] + 0.018f * (float) Math.sin(t * 0.17f + ph * 1.3f)) * h;
				int[] pal = PALETTE[(int) o[4]];
				float a = 0.35f + 0.65f * depth;
				if (pass == 0) {
					fx.additive(true);
					// Мягкое сияние вокруг
					fx.glow(x, y, r * 2.1f, col(0.10f * a, pal[0]), col(0.0f, pal[0]));
					if (o[5] > 0.0f) ring(fx, x, y, r, t, pal, a, true);
				} else {
					fx.additive(false);
					sphere(fx, x, y, r, pal, a);
					fx.additive(true);
					if (o[5] > 0.0f) ring(fx, x, y, r, t, pal, a, false);
				}
			}
		}
		fx.additive(true);
	}

	/** Сфера: тень, тёмная база, светлая область со смещением к источнику света, блик, ободок. */
	private static void sphere(QuadBatch fx, float x, float y, float r, int[] pal, float a) {
		// Мягкая тень справа снизу
		fx.fan(x + r * 0.10f, y + r * 0.14f, r * 1.04f, r * 1.04f, 0.0f, TWO_PI, col(0.30f * a, 0x000000), col(0.0f, 0x000000));
		// Тёмная база
		fx.fan(x, y, r, r, 0.0f, TWO_PI, col(0.95f * a, pal[1]), col(0.95f * a, pal[2]));
		// Освещённая часть: градиент от яркой точки к краю, смещена к свету
		fx.fan(x - r * 0.26f, y - r * 0.28f, r * 0.80f, r * 0.80f, 0.0f, TWO_PI, col(0.85f * a, pal[0]), col(0.0f, pal[1]));
		// Подсветка снизу (отражённый свет)
		fx.arc(x, y, r * 0.86f, r * 0.99f, 0.15f, 1.45f, col(0.0f, pal[0]), col(0.32f * a, pal[0]));
		// Блик
		fx.fan(x - r * 0.38f, y - r * 0.42f, r * 0.26f, r * 0.18f, 0.0f, TWO_PI, col(0.65f * a, 0xFFFFFF), col(0.0f, 0xFFFFFF));
		// Ободок света с освещённой стороны
		fx.arc(x, y, r * 0.965f, r * 1.0f, 3.4f, 4.9f, col(0.0f, 0xFFFFFF), col(0.55f * a, 0xFFFFFF));
		fx.arc(x, y, r * 0.965f, r * 1.0f, 4.9f, 5.9f, col(0.55f * a, 0xFFFFFF), col(0.0f, 0xFFFFFF));
	}

	/** Кольцо: задняя половина рисуется до сферы, передняя после неё, поэтому сфера «сидит» внутри кольца. */
	private static void ring(QuadBatch fx, float x, float y, float r, float t, int[] pal, float a, boolean back) {
		float tilt = 0.30f;
		float rr = r * 1.75f;
		float w = r * 0.20f;
		float a0 = back ? 3.1415927f : 0.0f;
		float a1 = a0 + 3.1415927f;
		int segs = 28;
		for (int i = 0; i < segs; i++) {
			float s0 = a0 + (a1 - a0) * i / segs;
			float s1 = a0 + (a1 - a0) * (i + 1) / segs;
			float fall = (float) Math.sin((float) (i + 0.5f) / segs * 3.1415927f);
			float al = (back ? 0.16f : 0.30f) * a * (0.35f + 0.65f * fall);
			float c0 = (float) Math.cos(s0);
			float sn0 = (float) Math.sin(s0);
			float c1 = (float) Math.cos(s1);
			float sn1 = (float) Math.sin(s1);
			int inner = col(al * 0.4f, pal[1]);
			int mid = col(al, pal[0]);
			float ay = tilt;
			// Две полосы: от внутреннего края к середине и к внешнему
			fx.quad(x + c0 * (rr - w), y + sn0 * (rr - w) * ay, inner, x + c0 * rr, y + sn0 * rr * ay, mid,
					x + c1 * rr, y + sn1 * rr * ay, mid, x + c1 * (rr - w), y + sn1 * (rr - w) * ay, inner);
			fx.quad(x + c0 * rr, y + sn0 * rr * ay, mid, x + c0 * (rr + w), y + sn0 * (rr + w) * ay, inner,
					x + c1 * (rr + w), y + sn1 * (rr + w) * ay, inner, x + c1 * rr, y + sn1 * rr * ay, mid);
		}
	}
}
