package com.flyvisual.arcade;

import java.util.Map;

/** Список квестов, счётчики прогресса и выдача наград. Всё хранится в flyvisual_arcade.json. Награда выдаётся один раз. */
public final class QuestStore {
	public static final class Quest {
		public final String id;
		public final String title;
		public final String desc;
		public final String counter;
		public final int target;
		public final int xp;
		/** Эксклюзивный предмет в награду (id из ExclusiveModels.IDS) или null. */
		public final String item;

		Quest(String id, String title, String desc, String counter, int target, int xp, String item) {
			this.id = id;
			this.title = title;
			this.desc = desc;
			this.counter = counter;
			this.target = target;
			this.xp = xp;
			this.item = item;
		}
	}

	public static final Quest[] ALL = {
			new Quest("q_play3", "Разминка", "Сыграй 3 полноценные партии против ботов", "games", 3, 30, null),
			new Quest("q_checkers3", "Мастер шашек", "Выиграй 3 партии в шашки (Средний и выше)", "w_checkers", 3, 60, null),
			new Quest("q_chess3", "Шахматист", "Выиграй 3 партии в шахматы (Средний и выше)", "w_chess", 3, 90, null),
			new Quest("q_durak3", "Не дурак", "Выиграй 3 партии в дурака (Сложный и выше)", "w_durak", 3, 100, null),
			new Quest("q_max1", "Победа над Максимумом", "Победи бота на уровне «Максимум» в любой игре", "w_max", 1, 150, null),
			new Quest("q_all", "На все руки", "Победи хотя бы раз в шашки, шахматы и дурака", "w_all", 3, 100, null),
			new Quest("q_wins10", "Чемпион", "Одержи 10 побед в мини-играх", "wins", 10, 0, "item_tiara"),
			new Quest("q_kill10", "Охотник", "Убей 10 игроков", "kills", 10, 120, null),
			new Quest("q_net10", "Охотник на незерит", "Убей 10 игроков в полной незеритовой броне", "kills_net", 10, 400, "item_cape"),
			new Quest("q_kill30", "Гроза серверов", "Убей 30 игроков", "kills", 30, 0, "item_mohawk"),
	};

	private QuestStore() {
	}

	public static synchronized int progress(Quest q) {
		Map<String, Integer> m = ArcadeStore.get().quest;
		if (q.counter.equals("w_all")) {
			int n = 0;
			for (String k : new String[]{"w_checkers_any", "w_chess_any", "w_durak_any"}) {
				if (m.getOrDefault(k, 0) > 0) n++;
			}
			return n;
		}
		return Math.min(q.target, m.getOrDefault(q.counter, 0));
	}

	public static boolean claimed(Quest q) {
		return ArcadeStore.get().questClaimed.contains(q.id);
	}

	public static boolean ready(Quest q) {
		return !claimed(q) && progress(q) >= q.target;
	}

	private static void inc(String key) {
		Map<String, Integer> m = ArcadeStore.get().quest;
		m.put(key, Math.min(1_000_000, m.getOrDefault(key, 0) + 1));
	}

	/** Вызывается из ArcadeStore.finishGame только для достаточно долгих партий. */
	static void onGame(String game, int diff, int result) {
		inc("games");
		if (result > 0) {
			inc("wins");
			inc("w_" + game + "_any");
			int need = game.equals("durak") ? 2 : 1;
			if (diff >= need) inc("w_" + game);
			if (diff >= 3) inc("w_max");
		}
	}

	/** Засчитанное убийство игрока (все проверки антифарма уже пройдены). */
	public static synchronized void onKill(boolean fullNetherite) {
		inc("kills");
		if (fullNetherite) inc("kills_net");
		ArcadeStore.save();
	}

	/** Забрать награду. Возвращает текст результата или null, если забрать нельзя. */
	public static synchronized String claim(Quest q) {
		if (!ready(q)) return null;
		ArcadeStore.Data d = ArcadeStore.get();
		d.questClaimed.add(q.id);
		StringBuilder sb = new StringBuilder("Награда получена:");
		if (q.xp > 0) {
			ArcadeStore.addQuestXp(q.xp);
			sb.append(" +").append(q.xp).append(" опыта");
		}
		if (q.item != null && !d.owned.contains(q.item)) {
			d.owned.add(q.item);
			sb.append(" предмет");
		}
		ArcadeStore.save();
		return sb.toString();
	}
}
