package com.flyvisual.module.impl;

import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;

/**
 * Стиль всей косметики: питомцы, крылья, рюкзаки, шляпы, маски и предметы магазина.
 * Voxel это привычные кубики, HD это те же модели в виде гладких детализированных поверхностей с мягким освещением.
 * Выбор можно менять и при выключенной функции: он применяется сразу ко всей косметике.
 */
public class CosmeticStyleModule extends Module {
	private static CosmeticStyleModule inst;
	private final DoubleSetting style = addChoice("Cosmetic style", 0, "Voxel", "HD");

	public CosmeticStyleModule() {
		super("Cosmetic Style", "Voxel or HD look for all cosmetics");
		inst = this;
	}

	public static boolean isHd() {
		CosmeticStyleModule m = inst;
		return m != null && m.style.getInt() == 1;
	}
}
