package com.flyvisual.fpsboost;

import com.flyvisual.hud.Notifications;
import net.minecraft.client.MinecraftClient;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Очистка памяти. Что тут правда полезно, а что нет:
 * <ul>
 * <li>Java и так сама убирает мусор. Принудительная сборка нужна, только когда куча забита: тогда одна
 * полная сборка сейчас дешевле, чем серия долгих пауз потом. Если памяти свободно много, очистка ничего
 * не делает и честно об этом пишет.</li>
 * <li>Частицы, текстуры и модели не трогаем: их сброс только вызывал бы подвисания и повторную загрузку.</li>
 * <li>Чистим только то, что мод может собрать заново мгновенно: свои кэши (проверка видимости мобов).</li>
 * <li>Цифры берутся из самого сборщика: занято до, занято сразу после полной сборки. Ничего не выдумывается.</li>
 * </ul>
 */
public final class MemoryCleaner {
	/** Результат одной очистки. */
	public static final class Result {
		public boolean performed;
		public long beforeMb;
		public long afterMb;
		public long freedMb;
		public long maxMb;
		public long tookMs;
		public final List<String> actions = new ArrayList<>();
		public String note = "";

		public int percentBefore() {
			return maxMb <= 0 ? 0 : (int) (beforeMb * 100 / maxMb);
		}

		public int percentAfter() {
			return maxMb <= 0 ? 0 : (int) (afterMb * 100 / maxMb);
		}

		/** Короткий текст для уведомления. */
		public String summary() {
			if (!performed) return note;
			return "Память: было " + beforeMb + " МБ, стало " + afterMb + " МБ, освобождено " + freedMb + " МБ";
		}
	}

	/** С какой загрузки кучи (в долях) очистка вообще имеет смысл. */
	private static final double MIN_PRESSURE = 0.5;
	private static final double MIN_PRESSURE_AUTO = 0.7;
	private static final AtomicBoolean RUNNING = new AtomicBoolean(false);
	private static volatile Result last;

	private MemoryCleaner() {
	}

	public static long usedMb() {
		Runtime rt = Runtime.getRuntime();
		return (rt.totalMemory() - rt.freeMemory()) / 1048576L;
	}

	public static long maxMb() {
		return Runtime.getRuntime().maxMemory() / 1048576L;
	}

	public static Result last() {
		return last;
	}

	public static boolean running() {
		return RUNNING.get();
	}

	/** Сумма по пулам кучи: после последней сборки (afterCollection) или сейчас. */
	private static long heapMb(boolean afterCollection) {
		long sum = 0;
		boolean any = false;
		try {
			for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
				if (pool.getType() != MemoryType.HEAP) continue;
				MemoryUsage u = afterCollection ? pool.getCollectionUsage() : pool.getUsage();
				if (u == null) continue;
				sum += u.getUsed();
				any = true;
			}
		} catch (Throwable ignored) {
		}
		return any ? sum / 1048576L : -1L;
	}

	/** Очистка по кнопке или клавише: всегда показывает результат. */
	public static void run() {
		run(true);
	}

	/** manual = false: автоочистка по таймеру, молчит, если делать нечего. */
	public static void run(boolean manual) {
		if (!RUNNING.compareAndSet(false, true)) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		final Result res = new Result();
		res.maxMb = maxMb();
		final long usedNow = usedMb();
		res.beforeMb = usedNow;
		double pressure = res.maxMb <= 0 ? 0.0 : usedNow / (double) res.maxMb;

		// 1. Свои кэши мода: мгновенно пересобираются, на картинку не влияют
		int dropped = 0;
		try {
			dropped += OcclusionCuller.clear();
			com.flyvisual.module.ModuleManager.clearCaches();
		} catch (Throwable ignored) {
		}
		if (dropped > 0) res.actions.add("Кэш проверки видимости мобов: " + dropped + " записей");

		// 2. Сборка мусора только если куча правда занята
		if (pressure < (manual ? MIN_PRESSURE : MIN_PRESSURE_AUTO)) {
			res.performed = false;
			res.note = "Очистка не нужна: занято " + usedNow + " из " + res.maxMb + " МБ (" + (int) Math.round(pressure * 100)
					+ "%). Java сама убирает мусор, принудительная сборка только добавила бы паузу.";
			finish(mc, res, manual, false);
			return;
		}
		Thread thread = new Thread(() -> {
			long t0 = System.nanoTime();
			long after = usedNow;
			try {
				System.gc();
				Thread.sleep(150);
				long afterGc = heapMb(true);
				long current = usedMb();
				after = afterGc >= 0 ? Math.min(afterGc, Math.max(current, 0L) + 64L) : current;
			} catch (Throwable ignored) {
			}
			res.performed = true;
			res.afterMb = Math.min(after, usedNow);
			res.freedMb = Math.max(0L, usedNow - after);
			res.tookMs = (System.nanoTime() - t0) / 1000000L;
			res.actions.add(0, "Полная сборка мусора Java (" + res.tookMs + " мс)");
			if (res.freedMb < 32) {
				res.note = "Освободилось мало: мусора почти не было, память занята живыми данными (мир, текстуры). Это нормально.";
			}
			mc.execute(() -> finish(mc, res, manual, true));
		}, "flyvisual-memory-clean");
		thread.setDaemon(true);
		thread.start();
	}

	private static void finish(MinecraftClient mc, Result res, boolean manual, boolean fromThread) {
		Runnable done = () -> {
			last = res;
			if (manual || res.performed) {
				try {
					Notifications.push(res.summary(), res.performed);
				} catch (Throwable ignored) {
				}
			}
			RUNNING.set(false);
		};
		if (fromThread || mc == null) {
			done.run();
		} else {
			mc.execute(done);
		}
	}
}
