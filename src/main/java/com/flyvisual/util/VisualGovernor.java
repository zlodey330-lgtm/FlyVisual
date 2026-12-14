package com.flyvisual.util;

/**
 * Бюджет визуалов. Следит за FPS и при просадке (например, в PvP) сам упрощает только тяжёлые собственные эффекты
 * клиента по уровням, а когда FPS снова растёт, возвращает всё как было.
 * <ul>
 * <li>Уровень 0: всё на полном качестве.</li>
 * <li>Уровень 1: небо считается в меньшем разрешении, размытие в движении берёт меньше выборок, частиц урона вдвое меньше.</li>
 * <li>Уровень 2: HD-косметика заменяется воксельной, размытие в движении выключается.</li>
 * <li>Уровень 3: небо переходит на лёгкое (без шейдера).</li>
 * </ul>
 * Уровень меняется медленно (с задержкой и гистерезисом), поэтому картинка не «дышит».
 */
public final class VisualGovernor {
	private static volatile int level;
	private static int worse;
	private static int better;
	private static int warmup;

	private VisualGovernor() {
	}

	public static int level() {
		return level;
	}

	public static void reset() {
		level = 0;
		worse = 0;
		better = 0;
		warmup = 0;
	}

	/**
	 * Вызывается раз в 10 тиков (полсекунды). fps это среднее игры за последнюю секунду, target желаемый FPS.
	 *
	 * @return новый уровень, если он изменился, иначе -1
	 */
	public static int update(int fps, int target, boolean inWorld) {
		if (!inWorld) {
			// в меню и при загрузке FPS ничего не говорит о мире
			worse = 0;
			better = 0;
			warmup = 6;
			return -1;
		}
		if (warmup > 0) {
			warmup--;
			return -1;
		}
		if (fps <= 0) return -1;
		int old = level;
		if (fps < target * 0.85) {
			better = 0;
			// около 3 секунд подряд ниже цели: понижаем
			if (++worse >= 6 && level < 3) {
				level++;
				worse = 0;
				warmup = 6;
			}
		} else if (fps > target * 1.35) {
			worse = 0;
			// около 10 секунд запаса: возвращаем качество
			if (++better >= 20 && level > 0) {
				level--;
				better = 0;
				warmup = 6;
			}
		} else {
			worse = 0;
			better = 0;
		}
		return level != old ? level : -1;
	}
}
