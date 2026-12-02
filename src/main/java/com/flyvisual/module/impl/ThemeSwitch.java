package com.flyvisual.module.impl;

import com.flyvisual.gui.FlyTitleScreen;
import com.flyvisual.gui.SilverTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

/**
 * Переключатель двух тем оформления: классической (фиолетовой) и «Серебро». Темы взаимоисключающие: включение одной
 * выключает другую. Здесь же проверка согласованности (например, после загрузки старого конфига) и
 * мгновенная замена открытого главного меню при переключении без перезапуска игры.
 */
public final class ThemeSwitch {
	static SilverThemeModule silver;
	static ClassicThemeModule classic;
	/** Защита от рекурсии, когда одна тема выключает другую. */
	static boolean busy;

	private ThemeSwitch() {
	}

	/** Включена ли тема «Серебро» (она главнее, если по ошибке включены обе). */
	public static boolean silver() {
		SilverThemeModule m = silver;
		return m != null && m.isEnabled();
	}

	/** Показывать ли свою заставку вместо экрана Mojang. */
	public static boolean splashActive() {
		return silver() || LiveSplashModule.active();
	}

	/** Приводит состояние в порядок и меняет открытое главное меню на меню нужной темы. Вызывается каждый тик. */
	static void tick(MinecraftClient client) {
		if (silver != null && classic != null && !busy) {
			busy = true;
			try {
				if (silver.isEnabled() && classic.isEnabled()) classic.setEnabled(false);
				else if (!silver.isEnabled() && !classic.isEnabled()) classic.setEnabled(true);
			} finally {
				busy = false;
			}
		}
		Screen cur = client.currentScreen;
		if (cur == null) return;
		if (silver() && !SilverTitleScreen.failed && cur instanceof FlyTitleScreen) {
			client.setScreen(new SilverTitleScreen());
		} else if (!silver() && cur instanceof SilverTitleScreen) {
			client.setScreen(new FlyTitleScreen());
		}
	}
}
