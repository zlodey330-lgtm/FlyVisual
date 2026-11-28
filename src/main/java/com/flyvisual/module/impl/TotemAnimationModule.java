package com.flyvisual.module.impl;

import com.flyvisual.module.Module;

/** Отключить анимацию тотема: когда функция включена, анимация не показывается. Логика в GameRendererMixin. */
public class TotemAnimationModule extends Module {
	public TotemAnimationModule() {
		super("Totem Animation", "Turns off the totem pop animation");
	}
}
