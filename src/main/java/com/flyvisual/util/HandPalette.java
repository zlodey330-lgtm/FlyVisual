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

	private HandPalette() {
	}

	/** Цвет палитры в точке p (любое число, период 1). Результат: r,g,b в out[0..2]. */
	public static void at(int palette, int[] custom, int customCount, float p, float[] out) {
		p = p - (float) Math.floor(p);
		if (palette == RAINBOW) {
			int c = ColorUtil.hsv(p * 360.0f, 0.85f, 1.0f);
			out[0] = ColorUtil.red(c);
			out[1] = ColorUtil.green(c);
			out[2] = ColorUtil.blue(c);
			return;
		}
		int[] stops = palette == CUSTOM ? custom : STOPS[Math.min(palette, STOPS.length - 1)];
		int n = palette == CUSTOM ? customCount : stops.length;
		float pos = p * n;
		int i = (int) pos;
		float f = pos - i;
		f = f * f * (3.0f - 2.0f * f);
		int a = stops[i % n];
		int b = stops[(i + 1) % n];
		out[0] = ColorUtil.red(a) + (ColorUtil.red(b) - ColorUtil.red(a)) * f;
		out[1] = ColorUtil.green(a) + (ColorUtil.green(b) - ColorUtil.green(a)) * f;
		out[2] = ColorUtil.blue(a) + (ColorUtil.blue(b) - ColorUtil.blue(a)) * f;
	}
}
