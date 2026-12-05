package com.flyvisual.fpsboost;

import com.flyvisual.module.ModuleManager;
import com.flyvisual.module.impl.OptimizationModule;

import java.util.ArrayList;
import java.util.List;

/**
 * Готовые профили производительности. Меняют только функцию «Оптимизация»: её переключатели и меню «Настроить»
 * (FPS Boost). Другие функции мода и обычные настройки игры не затрагиваются.
 */
public final class PerfProfile {
	public static final String[] NAMES = {"Лёгкий", "Баланс", "Максимум"};
	public static final String[] SUBTITLES = {"Для слабых ПК: упор на FPS", "Для средних ПК: FPS и картинка", "Для мощных ПК: красота, минимум урезаний"};
	public static final int[] COLORS = {0xFF7FD88C, 0xFF6FB6FF, 0xFFC79BFF};

	private PerfProfile() {
	}

	/** Что профиль включает: короткие пункты для окна. */
	public static List<String> highlights(int tier, HardwareInfo hw) {
		List<String> out = new ArrayList<>();
		switch (tier) {
			case 0 -> {
				out.add("Небо, облака, погода и частицы убраны");
				out.add("Мобы и предметы видны только вблизи");
				out.add("Быстрая графика и динамическая дальность");
				out.add("Упрощение далёких мобов и игроков");
			}
			case 1 -> {
				out.add("Облака и лишние частицы убраны");
				out.add("Далёкие мобы упрощаются, тени отключены");
				out.add("Динамическая дальность от 6 чанков");
				out.add("Таблички и рамки рисуются вблизи");
			}
			default -> {
				out.add("Картинка почти без урезаний");
				out.add("Далёкие таблички и рамки не рисуются");
				out.add("Мобы за стенами не рисуются");
				out.add("Без ограничения дальности блоков");
			}
		}
		if (hw != null) {
			if (hw.heapMaxMb < 2048) out.add("Мало памяти игре: частая автоочистка");
			if (hw.integratedGpu) out.add("Встроенная видеокарта: упрощённая графика");
			if (hw.threads <= 4) out.add("Слабый процессор: без проверки «за стеной»");
		}
		return out;
	}

	/** Применяет профиль. hw = null для готового профиля без подстройки под железо. */
	public static void apply(int tier, HardwareInfo hw) {
		tier = Math.max(0, Math.min(2, tier));
		boolean low = tier == 0;
		boolean mid = tier <= 1;
		boolean cheapCpu = hw != null && hw.threads <= 4;
		boolean smallHeap = hw != null && hw.heapMaxMb < 2048;
		boolean igpu = hw != null && hw.integratedGpu;

		OptimizationModule module = ModuleManager.optimization();
		if (module != null) module.applyPreset(tier, cheapCpu);

		// ---- Визуал и FPS ----
		MobConfig.hideGlow = low;
		MobConfig.setFreezeAnimations(low);
		MobConfig.hideBreakAnim = low;
		MobConfig.hideItemSpin = low;
		MobConfig.hideEnchantGlint = low;
		MobConfig.hideShadows = mid;
		MobConfig.signDistance = low ? 8 : mid ? 24 : 48;
		FpsExtra.fastGfx = low || igpu;
		FpsExtra.dynDist = mid;
		FpsExtra.dynTarget = low ? 50 : 60;
		FpsExtra.dynMin = low ? 4 : 6;
		FpsExtra.warmup = true;
		FpsExtra.autoCleanMin = smallHeap ? 5 : low ? 10 : mid ? 15 : 0;
		FpsExtra.blockDist = FpsExtra.BLOCK_MAX;

		// ---- Умная отрисовка ----
		MobConfig.simplifyFar = mid;
		MobConfig.simplifyDistance = low ? 16 : 32;
		MobConfig.occlusionCull = !cheapCpu && mid;
		FpsExtra.beHide = low;
		FpsExtra.beDist = low ? 24 : 0;
		FpsExtra.mobMaxDist = low ? 64 : mid ? 96 : 0;
		FpsExtra.itemMaxDist = low ? 32 : mid ? 48 : 0;
		FpsExtra.vehicleMaxDist = low ? 64 : 0;
		FpsExtra.playerCap = mid;
		FpsExtra.playerFull = low ? 6 : 10;
		FpsExtra.playerHideDist = 0;
		FpsExtra.farNoAnim = mid;

		// ---- Частицы и мир ----
		MobConfig.hideClouds = mid;
		MobConfig.hideWeather = low;
		MobConfig.hideSky = false;
		MobConfig.hideSunMoonStars = false;
		MobConfig.hideBlockParticles = low;
		MobConfig.save();
	}
}
