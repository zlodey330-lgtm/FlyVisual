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
		put(HUD, "Watermark", "FPS", "Ping", "Coordinates", "Keybinds", "Armor HUD", "Potion Status", "TargetHUD", "Kill Feed",
				"Totem Counter", "Health Indicator", "Smooth Animations", "Durability Warning", "Server IP", "Notifications", "Custom Chat",
				"Smooth Chat", "Item Highlight", "Own Nametag");
		put(VIS, "Hand Shader", "Hand Offset", "Crosshair", "Motion Blur", "Aspect Ratio", "Saturation", "Lower Fire", "NoHurtCam",
				"Block Outline", "Enchant Glint", "Totem Animation", "Swing Animation", "Death Screen", "Hitcolor");
		put(COMBAT, "Hit Sounds", "Hitboxes", "Damage Particles", "Kill Effect", "TargetESP");
		put(WORLD, "Weather", "Sky", "Time Changer", "Fog", "Fullbright");
		put(COSM, "Cosmetic Style", "Wings", "Backpack", "Hat", "Mask", "Pet", "Capes", "Custom Skin", "Emotes", "Trail", "Aura", "Jump Effect", "FakePlayer");
		put(UTIL, "Zoom", "FreeLook", "Macro Keybinds", "Recording", "Mouse Fix", "Optimization");
		put(MENU, "Menu Theme", "Menu Cursor", "Main Menu", "Pause Screen", "Live Splash", "Classic Theme", "Silver Theme");
	}

	private ModuleCategory() {
	}

	/** Вкладка функции (неизвестные идут в «Утилиты»). */
	public static int of(String moduleName) {
		return MAP.getOrDefault(moduleName, UTIL);
	}
}
