package com.flyvisual.module.impl;

import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.mojang.blaze3d.systems.RenderSystem;

/** Настройка тумана на земле: убрать совсем или сделать ближе/дальше. Логика в BackgroundRendererMixin. */
public class FogModule extends Module {
	private final DoubleSetting removeFog = addToggle("Remove fog", false);
	private final DoubleSetting distance = addSetting("Distance", 1.0, 0.3, 3.0, 0.1);

	private final DoubleSetting customColor = addToggle("Fog custom color", false);
	private final DoubleSetting fogHue = addSetting("Fog color (hue)", 210.0, 0.0, 355.0, 5.0);
	private final DoubleSetting fogSat = addSetting("Fog color saturation", 40.0, 0.0, 100.0, 5.0);
	private final DoubleSetting fogBright = addSetting("Fog color brightness", 85.0, 10.0, 100.0, 5.0);

	public FogModule() {
		super("Fog", "Change or remove the distance fog");
	}

	/** Вызывается из миксина после того, как игра выставила свой туман. */
	public void apply(float viewDistance) {
		if (customColor.getBool()) {
			int rgb = com.flyvisual.util.ColorUtil.hsv(fogHue.getFloat(), fogSat.getFloat() / 100.0f, fogBright.getFloat() / 100.0f);
			RenderSystem.setShaderFogColor(((rgb >> 16) & 0xFF) / 255.0f, ((rgb >> 8) & 0xFF) / 255.0f, (rgb & 0xFF) / 255.0f);
		}
		if (removeFog.getBool()) {
			RenderSystem.setShaderFogStart(viewDistance * 8.0f);
			RenderSystem.setShaderFogEnd(viewDistance * 16.0f);
		} else {
			float k = distance.getFloat();
			RenderSystem.setShaderFogStart(RenderSystem.getShaderFogStart() * k);
			RenderSystem.setShaderFogEnd(RenderSystem.getShaderFogEnd() * k);
		}
	}
}
