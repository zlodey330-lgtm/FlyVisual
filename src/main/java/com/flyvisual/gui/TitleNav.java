package com.flyvisual.gui;

import com.flyvisual.module.impl.ThemeSwitch;
import net.minecraft.client.gui.screen.Screen;

/** Единая точка создания собственного главного меню (классического или «Серебро»). */
public final class TitleNav {
	private TitleNav() {
	}

	/** Новое главное меню клиента или null, если оба своих меню отключились из-за ошибки (тогда будет ванильное). */
	public static Screen create() {
		if (ThemeSwitch.silver() && !SilverTitleScreen.failed) return new SilverTitleScreen();
		if (!FlyTitleScreen.failed) return new FlyTitleScreen();
		if (!SilverTitleScreen.failed) return new SilverTitleScreen();
		return null;
	}
}
