package com.flyvisual.util;

import com.flyvisual.config.FlyConfig;
import net.minecraft.text.Style;
import net.minecraft.util.Identifier;

/** Шрифт главного меню и экранов вне мира: Inter, Fira Sans или обычный шрифт Minecraft (выбор в «Оформлении»). */
public final class UiFont {
	public static final String[] NAMES = {"Inter", "Fira Sans", "Обычный"};
	private static final Style INTER = Style.EMPTY.withFont(new Identifier("flyvisual", "ui"));
	private static final Style FIRA = Style.EMPTY.withFont(new Identifier("flyvisual", "ui2"));

	private UiFont() {
	}

	public static int mode() {
		int m = FlyConfig.get().uiFont;
		return m < 0 || m >= NAMES.length ? 0 : m;
	}

	public static void setMode(int m) {
		FlyConfig.get().uiFont = Math.max(0, Math.min(NAMES.length - 1, m));
		FlyConfig.save();
	}

	/** Стиль текста с выбранным шрифтом. Для «Обычного» пустой стиль, то есть ванильный шрифт. */
	public static Style style() {
		return switch (mode()) {
			case 0 -> INTER;
			case 1 -> FIRA;
			default -> Style.EMPTY;
		};
	}

	public static boolean custom() {
		return mode() != 2;
	}
}
