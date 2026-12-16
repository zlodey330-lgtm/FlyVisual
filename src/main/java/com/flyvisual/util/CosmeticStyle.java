package com.flyvisual.util;

import com.flyvisual.module.impl.CosmeticStyleModule;

/** Общий стиль всей косметики: Voxel (кубики) или HD (гладкие модели). Выбор хранится в настройках функции «Стиль косметики». */
public final class CosmeticStyle {
	/** Принудительный стиль для карточек предпросмотра (null = по настройке). */
	public static volatile Boolean force;
	/** Принудительный Shader для карточек (null = по настройке). */
	public static volatile Boolean forceShader;

	private CosmeticStyle() {
	}

	public static boolean hd() {
		Boolean f = force;
		if (f != null) return f;
		// при сильной просадке FPS HD временно заменяется воксельной версией
		return CosmeticStyleModule.isHd() && VisualGovernor.level() < 2;
	}

	/** Стиль Shader: HD-геометрия плюс живое освещение, блики, свечение и эффекты (пока он реализован у 3D-персонажей). */
	public static boolean shader() {
		Boolean f = forceShader;
		if (f != null) return f;
		return CosmeticStyleModule.isShader() && VisualGovernor.level() < 2;
	}
}
