package com.flyvisual.arcade;

import net.minecraft.client.MinecraftClient;

import java.util.Locale;

/**
 * Промокоды. Каждый код активируется один раз на игрока (ник из сессии).
 * Список использованных кодов хранится в flyvisual_arcade.json в виде «ник:хэш кода», сам код нигде в открытом виде не пишется.
 * Защита локальная: если вручную удалить файл данных, код снова станет доступен.
 */
public final class Promo {
	public static final class Result {
		public final boolean ok;
		public final String message;

		Result(boolean ok, String message) {
			this.ok = ok;
			this.message = message;
		}
	}

	private record Code(String code, long xp, String[] grants) {
	}

	private static final Code[] CODES = {
			new Code("PENIKq", 1_000_000L, new String[0]),
	};

	private static long lastTry;

	private Promo() {
	}

	private static String norm(String s) {
		return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
	}

	private static String player() {
		try {
			MinecraftClient mc = MinecraftClient.getInstance();
			if (mc.getSession() != null && mc.getSession().getUsername() != null) return norm(mc.getSession().getUsername());
		} catch (Throwable ignored) {
		}
		return "local";
	}

	private static String key(String nick, String code) {
		return nick + ":" + Integer.toHexString((norm(code) + "|fv-promo").hashCode());
	}

	public static synchronized Result redeem(String raw) {
		long now = System.currentTimeMillis();
		if (now - lastTry < 800L && now >= lastTry) return new Result(false, "Подожди секунду");
		lastTry = now;
		String in = norm(raw);
		if (in.isEmpty()) return new Result(false, "Введи промокод");
		Code found = null;
		for (Code c : CODES) {
			if (norm(c.code()).equals(in)) {
				found = c;
				break;
			}
		}
		if (found == null) return new Result(false, "Такого промокода нет");
		ArcadeStore.Data d = ArcadeStore.get();
		String k = key(player(), found.code());
		if (d.promoUsed.contains(k)) return new Result(false, "Этот промокод уже активирован");
		// Сначала запоминаем использование, потом выдаём награду: так повторная выдача невозможна даже при сбое
		d.promoUsed.add(k);
		StringBuilder sb = new StringBuilder("Промокод активирован:");
		if (found.xp() > 0) {
			ArcadeStore.addBonusXp(found.xp());
			sb.append(" +").append(String.format(Locale.ROOT, "%,d", found.xp()).replace(',', ' ')).append(" XP");
		}
		for (String g : found.grants()) {
			ArcadeStore.grant(g);
			sb.append(", ").append(Catalog.nameOf(g));
		}
		ArcadeStore.save();
		return new Result(true, sb.toString());
	}
}
