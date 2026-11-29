package com.flyvisual.gui;

import com.flyvisual.config.FlyConfig;

import java.awt.Color;

/**
 * Цвет оформления главного меню и экранов вне мира. Вся графика меню нарисована в фиолетовой палитре,
 * а здесь считается матрица перекраски: QuadBatch применяет её к каждой вершине, поэтому разом меняются
 * лучи, частицы, звёзды, кнопки, заставка и всё остальное. Тексты проходят через map().
 */
public final class TitleTheme {
	public static final int DEFAULT = 0x9B6BFF;
	private static final float[] BASE;

	static {
		BASE = Color.RGBtoHSB((DEFAULT >> 16) & 0xFF, (DEFAULT >> 8) & 0xFF, DEFAULT & 0xFF, null);
	}

	private static int key = -2;
	private static float[] matrix;

	private TitleTheme() {
	}

	public static int color() {
		int c = FlyConfig.get().titleColor;
		return (c & 0xFFFFFF) == 0 ? DEFAULT : (c & 0xFFFFFF);
	}

	public static void setColor(int rgb) {
		FlyConfig.get().titleColor = rgb & 0xFFFFFF;
	}

	/** Матрица перекраски 3x3 или null, если выбран исходный фиолетовый. */
	public static float[] matrix() {
		int c = color();
		if (c == key) return matrix;
		key = c;
		if (c == DEFAULT) {
			matrix = null;
			return null;
		}
		float[] t = Color.RGBtoHSB((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, null);
		float theta = wrap((t[0] - BASE[0]) * 360.0f);
		float satK = Math.max(0.0f, Math.min(1.3f, t[1] / BASE[1]));
		float bright = Math.max(0.55f, Math.min(1.1f, 0.55f + 0.5f * t[2]));
		float[] m = hueSat(theta, satK);
		for (int i = 0; i < 9; i++) m[i] *= bright;
		matrix = m;
		return m;
	}

	/** Перекрашивает один цвет теми же правилами (для текстов). Прозрачность сохраняется. */
	public static int map(int argb) {
		float[] m = matrix();
		if (m == null) return argb;
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;
		int nr = clamp((int) (m[0] * r + m[1] * g + m[2] * b + 0.5f));
		int ng = clamp((int) (m[3] * r + m[4] * g + m[5] * b + 0.5f));
		int nb = clamp((int) (m[6] * r + m[7] * g + m[8] * b + 0.5f));
		return (argb & 0xFF000000) | (nr << 16) | (ng << 8) | nb;
	}

	private static int clamp(int v) {
		return v < 0 ? 0 : Math.min(255, v);
	}

	private static float wrap(float d) {
		while (d > 180.0f) d -= 360.0f;
		while (d < -180.0f) d += 360.0f;
		return d;
	}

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
}
