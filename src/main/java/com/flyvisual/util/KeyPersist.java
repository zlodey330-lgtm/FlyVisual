package com.flyvisual.util;

import com.flyvisual.config.FlyConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

import java.util.Map;

/**
 * Держит копию клавиш FlyVisual в нашем конфиге. Ваниль хранит их в options.txt, но файл пишется только
 * при выходе из меню управления и при закрытии игры, а старые имена привязок ломали разбор строки.
 * Здесь: при запуске восстанавливаем потерянные клавиши, а при каждом изменении сохраняем копию.
 */
public final class KeyPersist {
	private KeyPersist() {
	}

	private static boolean restored;
	private static int tick;

	private static boolean ours(KeyBinding kb) {
		return kb.getTranslationKey().startsWith("key.flyvisual.");
	}

	public static void tick(MinecraftClient mc) {
		if (mc == null || mc.options == null) return;
		try {
			if (!restored) {
				restored = true;
				restore(mc);
				return;
			}
			if (++tick % 10 == 0) sync(mc, false);
		} catch (Throwable t) {
			com.flyvisual.fpsboost.FpsBoostInit.LOGGER.warn("Сохранение клавиш: ошибка", t);
		}
	}

	/** При закрытии игры: сохраняем последнее состояние. */
	public static void flush(MinecraftClient mc) {
		if (mc == null || mc.options == null || !restored) return;
		try {
			sync(mc, false);
		} catch (Throwable ignored) {
		}
	}

	private static void restore(MinecraftClient mc) {
		Map<String, String> saved = FlyConfig.get().keyBinds;
		boolean changed = false;
		for (KeyBinding kb : mc.options.allKeys) {
			if (!ours(kb)) continue;
			String want = saved.get(kb.getTranslationKey());
			if (want == null) continue;
			if (want.equals(kb.getBoundKeyTranslationKey())) continue;
			try {
				kb.setBoundKey(InputUtil.fromTranslationKey(want));
				changed = true;
			} catch (Throwable ignored) {
			}
		}
		if (changed) {
			KeyBinding.updateKeysByCode();
			mc.options.write();
		}
		sync(mc, false);
	}

	private static void sync(MinecraftClient mc, boolean force) {
		Map<String, String> saved = FlyConfig.get().keyBinds;
		boolean dirty = force;
		for (KeyBinding kb : mc.options.allKeys) {
			if (!ours(kb)) continue;
			String cur = kb.getBoundKeyTranslationKey();
			if (!cur.equals(saved.get(kb.getTranslationKey()))) {
				saved.put(kb.getTranslationKey(), cur);
				dirty = true;
			}
		}
		if (dirty) {
			FlyConfig.save();
			mc.options.write();
		}
	}
}
