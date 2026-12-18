package com.flyvisual.arcade;

import com.flyvisual.util.EmotePoses;
import com.flyvisual.util.ExclusiveModels;

/**
 * Единый каталог косметики: эмоции и предметы с ценой и редкостью.
 * Цена 0 означает, что вещь нельзя купить, её дают только за квест.
 */
public final class Catalog {
	public static final int EMOTE = 0;
	public static final int ITEM = 1;

	public static final String[] RARITY = {"Обычный", "Редкий", "Эпический", "Легендарный"};
	public static final int[] RARITY_COLOR = {0xFF9AA5B1, 0xFF4FA3FF, 0xFFB06BFF, 0xFFFFB02E};

	/** Цены эмоций в порядке EmotePoses. */
	private static final int[] EMOTE_PRICE = {500, 500, 500, 600, 400, 700, 0, 400, 800, 450, 900, 0};
	private static final int[] EMOTE_RARITY = {1, 1, 1, 1, 0, 2, 3, 0, 2, 0, 2, 3};
	/** Цены предметов в порядке ExclusiveModels. */
	private static final int[] ITEM_PRICE = {300, 300, 300, 300, 300, 300, 1500, 1200, 0, 900, 1400, 1100, 600, 0, 1800, 2000, 1600, 1500, 0};
	private static final int[] ITEM_RARITY = {0, 0, 0, 1, 1, 1, 3, 2, 3, 1, 2, 2, 1, 3, 2, 3, 2, 2, 3};

	public static final class Entry {
		public final String id;
		public final String name;
		public final String desc;
		public final int kind;
		public final int idx;
		public final int price;
		public final int rarity;
		/** Для предметов: head, back, aura. Для эмоций: emote. */
		public final String slot;

		Entry(String id, String name, String desc, int kind, int idx, int price, int rarity, String slot) {
			this.id = id;
			this.name = name;
			this.desc = desc;
			this.kind = kind;
			this.idx = idx;
			this.price = price;
			this.rarity = rarity;
			this.slot = slot;
		}

		public boolean buyable() {
			return price > 0;
		}
	}

	public static final Entry[] EMOTES;
	public static final Entry[] ITEMS;

	static {
		EMOTES = new Entry[EmotePoses.COUNT];
		for (int i = 0; i < EMOTES.length; i++) {
			EMOTES[i] = new Entry(EmotePoses.IDS[i], EmotePoses.NAMES[i], EmotePoses.DESC[i], EMOTE, i, EMOTE_PRICE[i], EMOTE_RARITY[i], "emote");
		}
		ITEMS = new Entry[ExclusiveModels.IDS.length];
		for (int i = 0; i < ITEMS.length; i++) {
			ITEMS[i] = new Entry(ExclusiveModels.IDS[i], ExclusiveModels.NAMES[i], ExclusiveModels.DESC[i], ITEM, i, ITEM_PRICE[i], ITEM_RARITY[i], ExclusiveModels.slotKey(i));
		}
	}

	private Catalog() {
	}

	public static Entry find(String id) {
		if (id == null) return null;
		for (Entry e : EMOTES) if (e.id.equals(id)) return e;
		for (Entry e : ITEMS) if (e.id.equals(id)) return e;
		return null;
	}

	public static String nameOf(String id) {
		Entry e = find(id);
		return e == null ? id : e.name;
	}

	/** Сколько вещей из каталога уже у игрока. */
	public static int ownedCount() {
		int n = 0;
		for (Entry e : EMOTES) if (ArcadeStore.owns(e.id)) n++;
		for (Entry e : ITEMS) if (ArcadeStore.owns(e.id)) n++;
		return n;
	}

	public static int total() {
		return EMOTES.length + ITEMS.length;
	}

	/** Название квеста, который даёт вещь, или null. */
	public static String questFor(String id) {
		for (QuestStore.Quest q : QuestStore.ALL) {
			if (id.equals(q.item)) return q.title;
		}
		return null;
	}
}
