package com.flyvisual.util;

import com.flyvisual.module.impl.CosmeticStyleModule;

/** Общий стиль всей косметики: Voxel (кубики) или HD (гладкие модели). Выбор хранится в настройках функции «Стиль косметики». */
public final class CosmeticStyle {
	/** Принудительный стиль для карточек предпросмотра (null = по настройке). */
	public static volatile Boolean force;

	private CosmeticStyle() {
	}

	public static boolean hd() {
		Boolean f = force;
		if (f != null) return f;
		// при сильной просадке FPS HD временно заменяется воксельной версией
		return CosmeticStyleModule.isHd() && VisualGovernor.level() < 2;
	}
}
