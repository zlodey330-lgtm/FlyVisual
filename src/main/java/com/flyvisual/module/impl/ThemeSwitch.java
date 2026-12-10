package com.flyvisual.module.impl;

import com.flyvisual.config.FlyConfig;
import com.flyvisual.gui.IntroFx;

/**
 * Настройки оформления главного меню и экрана загрузки. Раньше это были отдельные модули в меню клиента,
 * теперь всё хранится в конфиге и меняется прямо в главном меню (кнопка «Оформление»).
 */
public final class ThemeSwitch {
	private ThemeSwitch() {
	}

	/** Один раз переносит старые настройки модулей («Silver Theme», «Live Splash») в новые поля. */
	private static void migrate() {
		FlyConfig c = FlyConfig.get();
		if (c.titleTheme < 0) c.titleTheme = c.modules.getOrDefault("Silver Theme", false) ? 1 : 0;
		if (c.liveSplash < 0) c.liveSplash = c.modules.getOrDefault("Live Splash", true) ? 1 : 0;
	}

	/** Включена ли тема «Серебро». */
	public static boolean silver() {
		migrate();
		return FlyConfig.get().titleTheme == 1;
	}

	public static void setSilver(boolean on) {
		migrate();
		FlyConfig.get().titleTheme = on ? 1 : 0;
		FlyConfig.save();
	}

	/** Включена ли живая заставка (в теме «Серебро» она всегда включена). */
	public static boolean liveSplash() {
		migrate();
		return FlyConfig.get().liveSplash == 1;
	}

	public static void setLiveSplash(boolean on) {
		migrate();
		FlyConfig.get().liveSplash = on ? 1 : 0;
		FlyConfig.save();
	}

	/** Показывать ли свою заставку вместо экрана Mojang. */
	public static boolean splashActive() {
		return silver() || liveSplash();
	}

	/** Минимум секунд, сколько показывается анимация (даже если загрузка быстрая). */
	public static float minSeconds() {
		float v = FlyConfig.get().splashSeconds;
		return v < 1.0f || v > 6.0f ? IntroFx.CHARGE_MIN : v;
	}

	public static void setMinSeconds(float v) {
		FlyConfig.get().splashSeconds = Math.max(1.0f, Math.min(6.0f, Math.round(v * 10.0f) / 10.0f));
		FlyConfig.save();
	}

	/** Играть ли звук в момент вспышки. */
	public static boolean chime() {
		return FlyConfig.get().splashChime;
	}

	public static void setChime(boolean on) {
		FlyConfig.get().splashChime = on;
		FlyConfig.save();
	}
}
