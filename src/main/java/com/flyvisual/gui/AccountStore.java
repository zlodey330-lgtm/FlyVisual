package com.flyvisual.gui;

import com.flyvisual.config.FlyConfig;
import com.flyvisual.mixin.SessionAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Session;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Аккаунты главного меню. Основной аккаунт (тот, с которым запущена игра) хранится как есть и не удаляется.
 * Остальные офлайн-аккаунты (ник, и UUID считается как у офлайн-игрока). Подходят для одиночной игры и серверов
 * без проверки лицензии; на лицензионных серверах работает только основной аккаунт.
 */
public final class AccountStore {
	private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_]{3,16}");
	private static Session mainSession;
	private static boolean restored;

	private AccountStore() {
	}

	/** Сессия, с которой запущена игра (запоминаем при первом обращении). */
	public static Session mainSession() {
		if (mainSession == null) mainSession = MinecraftClient.getInstance().getSession();
		return mainSession;
	}

	public static String mainName() {
		Session s = mainSession();
		String n = s == null ? "" : s.getUsername();
		return n == null || n.isEmpty() ? "Player" : n;
	}

	public static List<String> offline() {
		FlyConfig c = FlyConfig.get();
		if (c.accounts == null) c.accounts = new ArrayList<>();
		return c.accounts;
	}

	/** Ник активного аккаунта. */
	public static String activeName() {
		Session s = MinecraftClient.getInstance().getSession();
		String n = s == null ? null : s.getUsername();
		return n == null || n.isEmpty() ? "Player" : n;
	}

	public static boolean isMain(String name) {
		return name.equals(mainName());
	}

	/** Проверка ника: null, если всё хорошо, иначе текст ошибки. */
	public static String validate(String name, String except) {
		if (!VALID.matcher(name).matches()) return "Ник: 3-16 символов, латиница, цифры и _";
		if (name.equalsIgnoreCase(mainName()) && !name.equalsIgnoreCase(except)) return "Такой аккаунт уже есть";
		for (String a : offline()) {
			if (a.equalsIgnoreCase(name) && !a.equalsIgnoreCase(except)) return "Такой аккаунт уже есть";
		}
		return null;
	}

	public static void add(String name) {
		offline().add(name);
		FlyConfig.save();
	}

	public static void rename(String old, String neu) {
		List<String> l = offline();
		int i = l.indexOf(old);
		if (i >= 0) l.set(i, neu);
		if (old.equals(FlyConfig.get().activeAccount)) {
			FlyConfig.get().activeAccount = neu;
			switchTo(neu);
		}
		FlyConfig.save();
	}

	public static void remove(String name) {
		boolean active = name.equals(activeName());
		offline().remove(name);
		if (name.equals(FlyConfig.get().activeAccount)) FlyConfig.get().activeAccount = "";
		FlyConfig.save();
		if (active) switchToMain();
	}

	public static void switchToMain() {
		apply(mainSession());
		FlyConfig.get().activeAccount = "";
		FlyConfig.save();
	}

	public static void switchTo(String name) {
		if (name.equals(mainName()) && !offline().contains(name)) {
			switchToMain();
			return;
		}
		String uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8))
				.toString().replace("-", "");
		apply(new Session(name, uuid, "0", Optional.empty(), Optional.empty(), Session.AccountType.MOJANG));
		FlyConfig.get().activeAccount = name;
		FlyConfig.save();
	}

	private static void apply(Session s) {
		MinecraftClient mc = MinecraftClient.getInstance();
		((SessionAccessor) mc).flyvisual$setSession(s);
	}

	/** При запуске возвращает последний выбранный офлайн-аккаунт. */
	public static void restore() {
		if (restored) return;
		restored = true;
		mainSession();
		String a = FlyConfig.get().activeAccount;
		if (a != null && !a.isEmpty() && offline().contains(a)) {
			try {
				switchTo(a);
			} catch (Throwable ignored) {
			}
		}
	}
}
