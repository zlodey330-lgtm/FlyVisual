package com.flyvisual.util;

/** Готовые цветовые комбинации для Hand Shader. Цвета идут по кругу и плавно перетекают друг в друга. */
public final class HandPalette {
	public static final String[] NAMES = {
			"Радуга", "Неон", "Закат", "Океан", "Лава", "Лёд", "Космос", "Сакура", "Токсик", "Кровь",
			"Золото", "Аврора", "Электро", "Мята", "Ультрафиолет", "Киберпанк", "Конфета", "Изумруд", "Рубин", "Тропики",
			"Призрак", "Огонь и лёд", "Ночь", "Перламутр", "Вулкан", "Галактика", "Весна", "Монохром", "Свои цвета"};
	public static final int RAINBOW = 0;
	public static final int CUSTOM = NAMES.length - 1;

	private static final int[][] STOPS = {
			{},
			{0x00F0FF, 0xFF2BD6},
			{0xFF7A1A, 0xFF3D81, 0x7B2CFF},
			{0x0A3FD6, 0x00C2FF, 0x2BFFD0},
			{0xFF1A00, 0xFF7A00, 0xFFD21A},
			{0xFFFFFF, 0x9FE3FF, 0x2F7BFF},
			{0x3A1CD6, 0x9B3DFF, 0x22D6FF},
			{0xFF8FBF, 0xFFFFFF, 0xFF5C9D},
			{0xB6FF1A, 0x1AFF5C, 0xFFF21A},
			{0x8A0010, 0xFF1A2B, 0x4A0008},
			{0xFFC21A, 0xFFF1A8, 0xFF8A1A},
			{0x1AFF8A, 0x1AD6C8, 0x8A3DFF},
			{0xFFF21A, 0xFFFFFF, 0x2F9BFF},
			{0x6BFFC8, 0x1AE6FF, 0xFFFFFF},
			{0x7A1AFF, 0x2F4BFF, 0xE02BFF},
			{0xFFF21A, 0x00F0FF, 0xFF2BD6},
			{0xFF8FD6, 0x8FD6FF, 0xFFF28F},
			{0x0AB86B, 0x1AFF8A, 0x1AE6D6},
			{0xD6002B, 0xFF5C8A, 0xFFE0E8},
			{0xFF8A1A, 0xFF2BA0, 0x1AD6C0},
			{0xFFFFFF, 0xB8D8FF, 0x9AA6B8},
			{0xFF2B1A, 0x2F8BFF},
			{0x1A2B8A, 0x6A2DB8, 0x0A0F2B},
			{0xFFFFFF, 0xFFB8E6, 0x9AFFF0, 0xD6B8FF},
			{0x3A0A00, 0xFF4A00, 0xFFC21A},
			{0x5A1AD6, 0xFF4BB8, 0x1A7BFF},
			{0xFF9FC8, 0xA8FF8F, 0xFFF08F},
			{0xFFFFFF, 0x6A6A6A},
	};

	private static final int N = 512;
	private static final float[][] LUT = new float[STOPS.length][];
	private static float[] customLut;
	private static int customKey = Integer.MIN_VALUE;

	private HandPalette() {
	}

	/** Цвет палитры в точке p (любое число, период 1). Результат: r,g,b в out[0..2]. */
	public static void at(int palette, int[] custom, int customCount, float p, float[] out) {
		p = p - (float) Math.floor(p);
		float[] t = table(palette, custom, customCount);
		float f = p * N;
		int i = (int) f;
		if (i >= N) i = N - 1;
		float k = f - i;
		int j = i + 1 == N ? 0 : i + 1;
		for (int c = 0; c < 3; c++) {
			float a = t[i * 3 + c];
			out[c] = a + (t[j * 3 + c] - a) * k;
		}
	}

	private static float[] table(int palette, int[] custom, int customCount) {
		if (palette == CUSTOM) {
			int key = customCount * 31 + custom[0] * 7 + custom[1] * 13 + custom[2] * 17;
			if (customLut == null || key != customKey) {
				customLut = fill(new float[N * 3], false, java.util.Arrays.copyOf(custom, Math.max(2, Math.min(3, customCount))));
				customKey = key;
			}
			return customLut;
		}
		int idx = Math.min(palette, STOPS.length - 1);
		float[] t = LUT[idx];
		if (t == null) {
			t = fill(new float[N * 3], idx == RAINBOW, idx == RAINBOW ? null : STOPS[idx]);
			LUT[idx] = t;
		}
		return t;
	}

	/** Таблица цветов по кругу. Цвета смешиваются в линейном свете, поэтому середины переходов яркие и чистые, не грязные. */
	private static float[] fill(float[] out, boolean rainbow, int[] stops) {
		if (rainbow) {
			for (int i = 0; i < N; i++) {
				int c = ColorUtil.hsv(i * 360.0f / N, 0.82f, 1.0f);
				out[i * 3] = ColorUtil.red(c);
				out[i * 3 + 1] = ColorUtil.green(c);
				out[i * 3 + 2] = ColorUtil.blue(c);
			}
			return out;
		}
		int n = stops.length;
		float[][] lin = new float[n][3];
		for (int i = 0; i < n; i++) {
			lin[i][0] = toLinear(ColorUtil.red(stops[i]));
			lin[i][1] = toLinear(ColorUtil.green(stops[i]));
			lin[i][2] = toLinear(ColorUtil.blue(stops[i]));
		}
		for (int i = 0; i < N; i++) {
			float pos = (float) i / N * n;
			int seg = (int) pos;
			float t = pos - seg;
			float[] p0 = lin[(seg - 1 + n * 2) % n];
			float[] p1 = lin[seg % n];
			float[] p2 = lin[(seg + 1) % n];
			float[] p3 = lin[(seg + 2) % n];
			for (int c = 0; c < 3; c++) {
				// Кубический сплайн Катмулла-Рома: плавный и без остановок на опорных цветах
				float v = 0.5f * ((2.0f * p1[c]) + (-p0[c] + p2[c]) * t
						+ (2.0f * p0[c] - 5.0f * p1[c] + 4.0f * p2[c] - p3[c]) * t * t
						+ (-p0[c] + 3.0f * p1[c] - 3.0f * p2[c] + p3[c]) * t * t * t);
				out[i * 3 + c] = toSrgb(Math.max(0.0f, Math.min(1.0f, v)));
			}
		}
		return out;
	}

	private static float toLinear(float c) {
		return (float) Math.pow(c, 2.2);
	}

	private static float toSrgb(float c) {
		return (float) Math.pow(c, 1.0 / 2.2);
	}
}
