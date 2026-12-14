package com.flyvisual.module.impl;

import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.flyvisual.util.SkyEngine;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.util.math.Vec3d;

/**
 * Небо: живой купол с облаками, светилами, сиянием и атмосферой. 16 режимов (см. SkyEngine).
 * Рисуется только у тебя, на сервер ничего не уходит. Цвет тумана у горизонта подстраивается под небо.
 */
public class SkyModule extends Module {
	private final DoubleSetting mode = addChoice("Sky mode", 0, SkyEngine.NAMES);
	private final DoubleSetting intensity = addSetting("Intensity", 100.0, 10.0, 100.0, 5.0);
	private final DoubleSetting speed = addSetting("Sky speed", 1.0, 0.1, 4.0, 0.1);
	private final DoubleSetting cloudAmount = addSetting("Cloud amount", 50.0, 0.0, 100.0, 5.0);
	private final DoubleSetting cloudSpeed = addSetting("Cloud speed", 1.0, 0.0, 5.0, 0.25);
	private final DoubleSetting bodies = addToggle("Celestial bodies", true);
	private final DoubleSetting effects = addToggle("Sky effects", true);
	private final DoubleSetting detail = addChoice("Sky detail", 1, "Низкая", "Средняя", "Высокая");
	private final DoubleSetting tintOn = addToggle("Sky custom color", false);
	private final DoubleSetting tintHue = addSetting("Sky color (hue)", 210.0, 0.0, 355.0, 5.0);
	private final DoubleSetting tintSat = addSetting("Sky color saturation", 70.0, 10.0, 100.0, 5.0);
	private final DoubleSetting tintAmount = addSetting("Sky color amount", 80.0, 10.0, 100.0, 5.0);
	private final DoubleSetting shaderOn = addToggle("Sky shader", true);
	private final DoubleSetting resolution = addChoice("Sky resolution", 2, "Полное", "Высокое (75%)", "Среднее (50%)", "Низкое (35%)", "Минимум (25%)");

	public SkyModule() {
		super("Sky", "Living sky with clouds, light and atmosphere");
		com.flyvisual.util.SkyShader.useShader = shaderOn::getBool;
		WorldRenderEvents.AFTER_SETUP.register(com.flyvisual.util.Guard.afterSetup("SkyModule", context -> {
			if (!isEnabled()) return;
			try {
				if (tintOn.getBool()) {
					int rgb = com.flyvisual.util.ColorUtil.hsv(tintHue.getFloat(), tintSat.getFloat() / 100.0f, 1.0f);
					com.flyvisual.util.SkyParams.tintR = ((rgb >> 16) & 0xFF) / 255.0f;
					com.flyvisual.util.SkyParams.tintG = ((rgb >> 8) & 0xFF) / 255.0f;
					com.flyvisual.util.SkyParams.tintB = (rgb & 0xFF) / 255.0f;
					com.flyvisual.util.SkyParams.tintMix = tintAmount.getFloat() / 100.0f;
				} else {
					com.flyvisual.util.SkyParams.tintMix = 0.0f;
				}
				com.flyvisual.util.SkyShader.setResolution(resolution.getInt());
				SkyEngine.render(context, mode.getInt(), intensity.getFloat() / 100.0f, speed.getFloat(),
						cloudAmount.getFloat(), cloudSpeed.getFloat(), bodies.getBool(), effects.getBool(), detail.getInt());
			} catch (Throwable t) {
				// Ошибка в небе не должна ронять игру: просто перестаём рисовать
				setEnabled(false);
			}
		}));
	}

	@Override
	public void onDisable() {
		com.flyvisual.util.SkyParams.tintMix = 0.0f;
	}

	/** Своё небо рисует облака, ванильные не нужны. */
	public boolean isRealistic() {
		return isEnabled();
	}

	/** Цвет тумана у горизонта подтягивается к цвету нашего неба. */
	public Vec3d applySky(Vec3d vanilla) {
		float[] f = SkyEngine.fogColor();
		double k = intensity.get() / 100.0;
		return new Vec3d(vanilla.x + (f[0] - vanilla.x) * k, vanilla.y + (f[1] - vanilla.y) * k, vanilla.z + (f[2] - vanilla.z) * k);
	}

	public Vec3d applyClouds(Vec3d vanilla) {
		return vanilla;
	}
}
