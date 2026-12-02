package com.flyvisual.module.impl;

import com.flyvisual.module.Module;
import net.minecraft.client.MinecraftClient;

/** Классическая (фиолетовая) тема: живая заставка, стеклянное главное меню и лучи на фоне. Исключает тему «Серебро». */
public class ClassicThemeModule extends Module {
	public ClassicThemeModule() {
		super("Classic Theme", "The original violet theme");
		ThemeSwitch.classic = this;
	}

	@Override
	protected boolean enabledByDefault() {
		return true;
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
			if (ThemeSwitch.silver != null) ThemeSwitch.silver.setEnabled(!value);
		} finally {
			ThemeSwitch.busy = false;
		}
	}

	@Override
	public void onTick(MinecraftClient client) {
		ThemeSwitch.tick(client);
	}
}
