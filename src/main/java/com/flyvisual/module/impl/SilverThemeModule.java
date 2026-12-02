package com.flyvisual.module.impl;

import com.flyvisual.module.Module;
import net.minecraft.client.MinecraftClient;

/**
 * Тема «Серебро»: серое минималистичное оформление. Своя круглая анимация загрузки, главное меню с закруглёнными
 * кнопками по краям и названием, которое появляется по буквам, серый фон и шрифт на экранах вне мира.
 * Выключается автоматически, когда включается классическая тема, и наоборот.
 */
public class SilverThemeModule extends Module {
	public SilverThemeModule() {
		super("Silver Theme", "Gray minimal theme: round loader, rounded menu");
		ThemeSwitch.silver = this;
	}

	@Override
	public void setEnabled(boolean value) {
		if (ThemeSwitch.busy) {
			super.setEnabled(value);
			return;
		}
		ThemeSwitch.busy = true;
		try {
			super.setEnabled(value);
			if (ThemeSwitch.classic != null) ThemeSwitch.classic.setEnabled(!value);
		} finally {
			ThemeSwitch.busy = false;
		}
	}

	@Override
	public void onTick(MinecraftClient client) {
		ThemeSwitch.tick(client);
	}
}
