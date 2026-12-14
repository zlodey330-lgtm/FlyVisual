package com.flyvisual.gui;

import java.util.HashMap;
import java.util.Map;

/** Вкладки главного меню и то, в какую вкладку попадает каждая функция. */
public final class ModuleCategory {
	/** Индекс 0 = «Все». Последняя вкладка («Конфиги») открывает окно конфигов. */
	public static final String[] TABS = {"Все", "HUD", "Визуалы", "Бой", "Мир", "Косметика", "Утилиты", "Меню", "Мини-игры", "Магазин", "Конфиги"};
	public static final int ALL = 0;
	public static final int CONFIGS = TABS.length - 1;
	public static final int SHOP = TABS.length - 2;
	public static final int MINIGAMES = TABS.length - 3;
	private static final int HUD = 1, VIS = 2, COMBAT = 3, WORLD = 4, COSM = 5, UTIL = 6, MENU = 7;
	private static final Map<String, Integer> MAP = new HashMap<>();

	private static void put(int tab, String... names) {
		for (String n : names) MAP.put(n, tab);
	}

	static {
		// HUD: всё, что показывается на экране во время игры
		put(HUD, "Watermark", "FPS", "Ping", "Coordinates", "Keybinds", "Armor HUD", "Potion Status", "TargetHUD", "Kill Feed",
				"Totem Counter", "Health Indicator", "Durability Warning", "Server IP", "Notifications", "Custom Chat", "Smooth Chat", "Mention");
		// Визуалы: картинка, руки, камера и эффекты
		put(VIS, "Hand Shader", "Hand Offset", "Crosshair", "Motion Blur", "Aspect Ratio", "Saturation", "Lower Fire", "NoHurtCam",
				"Block Outline", "Enchant Glint", "Totem Animation", "Death Screen", "Item Highlight");
		// Бой (PvP): всё, что связано с ударами и противником
		put(COMBAT, "Hit Sounds", "Hitboxes", "Damage Particles", "Kill Effect", "TargetESP", "Hitcolor", "Swing Animation", "FakePlayer");
		// Мир: небо, погода, время, туман
		put(WORLD, "Weather", "Sky", "Time Changer", "Fog", "Fullbright");
		// Косметика: то, что надето и видно на персонаже
		put(COSM, "Cosmetic Style", "Wings", "Backpack", "Hat", "Mask", "Pet", "Capes", "Custom Skin", "Emotes", "Trail", "Aura", "Jump Effect", "Own Nametag");
		// Утилиты: инструменты и оптимизация
		put(UTIL, "Zoom", "FreeLook", "Macro Keybinds", "Recording", "Mouse Fix", "Optimization");
		// Меню: оформление интерфейса клиента
		put(MENU, "Menu Theme", "Menu Cursor", "Main Menu", "Pause Screen", "Smooth Animations");
	}

	private ModuleCategory() {
	}

	/** Вкладка функции (неизвестные идут в «Утилиты»). */
	public static int of(String moduleName) {
		return MAP.getOrDefault(moduleName, UTIL);
	}
}
