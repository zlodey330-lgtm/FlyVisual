package com.flyvisual.arcade;

import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Квесты: ежедневные, недельные, основные (цепочки по этапам), редкие и долгие.
 * Все счётчики лежат в flyvisual_arcade.json. Ежедневные и недельные считаются от слепка счётчиков на начало периода,
 * поэтому прогресс в них начинается с нуля в каждые сутки и каждую неделю. Награда выдаётся один раз за период.
 */
public final class QuestStore {
	public static final int DAILY = 0;
	public static final int WEEKLY = 1;
	public static final int MAIN = 2;
	public static final int RARE = 3;
	public static final int LONG = 4;
	public static final String[] CAT_NAMES = {"Ежедневные", "Недельные", "Основные", "Редкие", "Долгие"};

	private static long lastRoll;
	private static final int DAILY_COUNT = 4;
	private static final int WEEKLY_COUNT = 3;

	public static final class Quest {
		public final String id;
		public final String title;
		public final String desc;
		public final String counter;
		public final int target;
		public final int xp;
		/** Награда: предмет или эмоция (id из Catalog) или null. */
		public final String item;
		public final int cat;
		/** Название цепочки или null; в списке виден только ближайший неполученный этап. */
		public final String chain;

		Quest(String id, String title, String desc, String counter, int target, int xp, String item, int cat, String chain) {
			this.id = id;
			this.title = title;
			this.desc = desc;
			this.counter = counter;
			this.target = target;
			this.xp = xp;
			this.item = item;
			this.cat = cat;
			this.chain = chain;
		}

		public boolean periodic() {
			return cat == DAILY || cat == WEEKLY;
		}
	}

	private static Quest q(String id, String title, String desc, String counter, int target, int xp, String item, int cat, String chain) {
		return new Quest(id, title, desc, counter, target, xp, item, cat, chain);
	}

	private static Quest d(String id, String title, String desc, String counter, int target, int xp) {
		return q(id, title, desc, counter, target, xp, null, DAILY, null);
	}

	private static Quest w(String id, String title, String desc, String counter, int target, int xp) {
		return q(id, title, desc, counter, target, xp, null, WEEKLY, null);
	}

	private static Quest m(String id, String title, String desc, String counter, int target, int xp, String item) {
		return q(id, title, desc, counter, target, xp, item, MAIN, null);
	}

	private static Quest c(String chain, String id, String title, String desc, String counter, int target, int xp, String item) {
		return q(id, title, desc, counter, target, xp, item, MAIN, chain);
	}

	private static Quest r(String id, String title, String desc, String counter, int target, int xp, String item) {
		return q(id, title, desc, counter, target, xp, item, RARE, null);
	}

	private static Quest l(String id, String title, String desc, String counter, int target, int xp, String item) {
		return q(id, title, desc, counter, target, xp, item, LONG, null);
	}

	public static final Quest[] ALL = {
			// ---- ежедневные (каждые сутки выбираются 4 из списка) ----
			d("d_games3", "Разминка дня", "Сыграй 3 полноценные партии против ботов", "games", 3, 40),
			d("d_wins2", "Две победы", "Выиграй 2 партии в мини-играх", "wins", 2, 50),
			d("d_chess1", "Ход конём", "Выиграй партию в шахматы", "w_chess_any", 1, 45),
			d("d_checkers1", "Дамка", "Выиграй партию в шашки", "w_checkers_any", 1, 45),
			d("d_durak1", "Козырный день", "Выиграй партию в дурака", "w_durak_any", 1, 45),
			d("d_walk2000", "Прогулка", "Пройди 2000 блоков", "walk_m", 2000, 40),
			d("d_sprint1000", "Спринтер", "Пробеги 1000 блоков", "sprint_m", 1000, 45),
			d("d_swim200", "Пловец", "Проплыви 200 блоков", "swim_m", 200, 45),
			d("d_play30", "Не скучай", "Проведи в игре 30 минут", "play_m", 30, 40),
			d("d_mobs25", "Зачистка", "Убей 25 мобов", "mobs", 25, 50),
			d("d_emote3", "Душа компании", "Сыграй 3 эмоции", "emotes", 3, 35),
			d("d_night", "Ночной дозор", "Проведи 5 минут ночью в Верхнем мире", "night_s", 300, 45),
			d("d_rain", "Под дождём", "Проведи 3 минуты под открытым небом во время дождя", "rain_s", 180, 40),
			d("d_biomes", "Смена пейзажа", "Пройди через 6 смен биомов", "biome_visits", 6, 45),
			d("d_fly", "Планёр", "Пролети 500 блоков на элитрах", "fly_m", 500, 50),
			d("d_kill1", "Дуэлянт", "Убей игрока", "kills", 1, 60),
			// ---- недельные (каждую неделю выбираются 3) ----
			w("w_games15", "Недельная серия", "Сыграй 15 полноценных партий", "games", 15, 200),
			w("w_wins8", "Победная неделя", "Выиграй 8 партий", "wins", 8, 240),
			w("w_walk20k", "Дальний поход", "Пройди 20 000 блоков", "walk_m", 20000, 220),
			w("w_play300", "Постоялец", "Проведи в игре 5 часов", "play_m", 300, 250),
			w("w_mobs200", "Истребитель", "Убей 200 мобов", "mobs", 200, 260),
			w("w_kills5", "Гроза недели", "Убей 5 игроков", "kills", 5, 300),
			w("w_hard3", "Только сложное", "Выиграй 3 партии на уровне «Сложный» и выше", "w_hard", 3, 280),
			w("w_emote15", "Артист недели", "Сыграй 15 эмоций", "emotes", 15, 200),
			w("w_fly3000", "Небесный путь", "Пролети 3000 блоков на элитрах", "fly_m", 3000, 240),
			w("w_swim1500", "Морской волк", "Проплыви 1500 блоков", "swim_m", 1500, 220),
			w("w_daily5", "Постоянство", "Выполни 5 ежедневных квестов", "daily_done", 5, 300),
			// ---- основные: одиночные ----
			m("q_play3", "Разминка", "Сыграй 3 полноценные партии против ботов", "games", 3, 30, null),
			m("q_checkers3", "Мастер шашек", "Выиграй 3 партии в шашки (Средний и выше)", "w_checkers", 3, 60, null),
			m("q_chess3", "Шахматист", "Выиграй 3 партии в шахматы (Средний и выше)", "w_chess", 3, 90, null),
			m("q_durak3", "Не дурак", "Выиграй 3 партии в дурака (Сложный и выше)", "w_durak", 3, 100, null),
			m("q_max1", "Победа над Максимумом", "Победи бота на уровне «Максимум» в любой игре", "w_max", 1, 150, null),
			m("q_all", "На все руки", "Победи хотя бы раз в шашки, шахматы и дурака", "w_all", 3, 100, null),
			m("q_wins10", "Чемпион", "Одержи 10 побед в мини-играх", "wins", 10, 0, "item_tiara"),
			m("q_kill10", "Охотник", "Убей 10 игроков", "kills", 10, 120, null),
			m("q_net10", "Охотник на незерит", "Убей 10 игроков в полной незеритовой броне", "kills_net", 10, 400, "item_cape"),
			m("q_kill30", "Гроза серверов", "Убей 30 игроков", "kills", 30, 0, "item_mohawk"),
			m("q_nether", "Врата ада", "Побывай в Нижнем мире", "dim_nether", 1, 100, null),
			m("q_end", "Край света", "Побывай в Крае", "dim_end", 1, 250, null),
			m("q_dims", "Три мира", "Побывай в Верхнем мире, Незере и Крае", "dims_n", 3, 400, null),
			m("q_deep", "Бездна", "Спустись на глубину 60 блоков ниже нуля", "depth_max", 60, 150, null),
			m("q_sky", "Под облаками", "Поднимись на высоту 300 блоков в Верхнем мире", "height_max", 300, 150, null),
			m("q_level30", "Опытный", "Достигни 30 уровня опыта", "xp_level_max", 30, 200, null),
			// ---- основные: цепочки по этапам ----
			c("Победитель", "c_win1", "Победитель I", "Одержи 5 побед в мини-играх", "wins", 5, 60, null),
			c("Победитель", "c_win2", "Победитель II", "Одержи 25 побед в мини-играх", "wins", 25, 200, null),
			c("Победитель", "c_win3", "Победитель III", "Одержи 100 побед в мини-играх", "wins", 100, 600, "emote_wave"),
			c("Победитель", "c_win4", "Победитель IV", "Одержи 300 побед в мини-играх", "wins", 300, 1500, "emote_victory"),
			c("Странник", "c_walk1", "Странник I", "Пройди 5000 блоков", "walk_m", 5000, 80, null),
			c("Странник", "c_walk2", "Странник II", "Пройди 25 000 блоков", "walk_m", 25000, 250, null),
			c("Странник", "c_walk3", "Странник III", "Пройди 100 000 блоков", "walk_m", 100000, 800, null),
			c("Странник", "c_walk4", "Странник IV", "Пройди 300 000 блоков", "walk_m", 300000, 0, "item_quiver"),
			c("Исследователь", "c_bio1", "Исследователь I", "Посети 5 разных биомов", "biomes_n", 5, 80, null),
			c("Исследователь", "c_bio2", "Исследователь II", "Посети 15 разных биомов", "biomes_n", 15, 250, null),
			c("Исследователь", "c_bio3", "Исследователь III", "Посети 30 разных биомов", "biomes_n", 30, 600, null),
			c("Исследователь", "c_bio4", "Исследователь IV", "Посети 45 разных биомов", "biomes_n", 45, 0, "item_a_sakura"),
			c("Охотник на мобов", "c_mob1", "Охотник на мобов I", "Убей 50 мобов", "mobs", 50, 60, null),
			c("Охотник на мобов", "c_mob2", "Охотник на мобов II", "Убей 250 мобов", "mobs", 250, 200, null),
			c("Охотник на мобов", "c_mob3", "Охотник на мобов III", "Убей 1000 мобов", "mobs", 1000, 500, null),
			c("Охотник на мобов", "c_mob4", "Охотник на мобов IV", "Убей 3000 мобов", "mobs", 3000, 0, "item_horns"),
			c("Игрок", "c_game1", "Игрок I", "Сыграй 10 полноценных партий", "games", 10, 50, null),
			c("Игрок", "c_game2", "Игрок II", "Сыграй 50 полноценных партий", "games", 50, 180, null),
			c("Игрок", "c_game3", "Игрок III", "Сыграй 200 полноценных партий", "games", 200, 500, null),
			c("Игрок", "c_game4", "Игрок IV", "Сыграй 500 полноценных партий", "games", 500, 1200, "emote_conductor"),
			c("Время в игре", "c_time1", "Время в игре I", "Проведи в игре 1 час", "play_m", 60, 60, null),
			c("Время в игре", "c_time2", "Время в игре II", "Проведи в игре 5 часов", "play_m", 300, 200, null),
			c("Время в игре", "c_time3", "Время в игре III", "Проведи в игре 20 часов", "play_m", 1200, 600, null),
			c("Время в игре", "c_time4", "Время в игре IV", "Проведи в игре 100 часов", "play_m", 6000, 0, "item_crown"),
			c("Небо", "c_fly1", "Небо I", "Пролети 2000 блоков на элитрах", "fly_m", 2000, 80, null),
			c("Небо", "c_fly2", "Небо II", "Пролети 20 000 блоков на элитрах", "fly_m", 20000, 300, null),
			c("Небо", "c_fly3", "Небо III", "Пролети 100 000 блоков на элитрах", "fly_m", 100000, 0, "item_jetpack"),
			// ---- редкие: сложные условия, ценные награды ----
			r("r_boss1", "Убийца боссов", "Победи любого босса: дракона, иссушителя, древнего стража или хранителя", "bosses", 1, 500, null),
			r("r_dragon", "Покоритель Края", "Убей Дракона Края", "dragon", 1, 800, "emote_ninja"),
			r("r_wither", "Повелитель иссушения", "Убей иссушителя", "wither", 1, 800, "item_halo"),
			r("r_warden", "Тишина", "Убей Хранителя", "warden", 1, 3000, "item_a_storm"),
			r("r_streak5", "Серия", "Выиграй 5 партий подряд", "streak_best", 5, 400, null),
			r("r_streak8", "Неудержимый", "Выиграй 8 партий подряд", "streak_best", 8, 1000, "emote_magician"),
			r("r_max5", "Мастер механизмов", "Победи ботов на уровне «Максимум» 5 раз", "w_max", 5, 800, "item_gear"),
			r("r_gm", "Гроссмейстер трёх игр", "Победи «Максимум» в шашках, шахматах и дураке", "wm_all", 3, 1200, null),
			r("r_fast", "Блицкриг", "Выиграй 5 партий на «Сложном» и выше быстрее чем за 3 минуты", "fast_win", 5, 350, null),
			r("r_marathon", "Марафон", "Сыграй 3 партии длиннее 12 минут", "long_game", 3, 300, null),
			r("r_draws", "Дипломат", "Сыграй 5 партий вничью", "draws", 5, 150, null),
			r("r_collect", "Коллекционер", "Собери 12 предметов и эмоций из магазина", "owned_n", 12, 800, null),
			r("r_artist", "Артист", "Сыграй 12 разных эмоций", "emotes_all", 12, 400, null),
			r("r_night", "Бессонница", "Проведи 1 час ночью в Верхнем мире", "night_s", 3600, 500, null),
			r("r_rain", "Любитель дождя", "Проведи 30 минут под открытым небом во время дождя", "rain_s", 1800, 300, null),
			r("r_hell", "Адский марафон", "Пройди 3000 блоков по Нижнему миру", "nether_m", 3000, 450, null),
			r("r_done", "Охотник за наградами", "Забери награды за 25 квестов", "quests_done", 25, 1000, null),
			// ---- долгие испытания ----
			l("l_kill100", "Легенда арены", "Убей 100 игроков", "kills", 100, 2500, "item_a_flame"),
			l("l_kill300", "Бич серверов", "Убей 300 игроков", "kills", 300, 6000, null),
			l("l_walk1m", "Вокруг света", "Пройди 1 000 000 блоков", "walk_m", 1000000, 5000, "item_a_stars"),
			l("l_play500", "Ветеран", "Проведи в игре 500 часов", "play_m", 30000, 10000, "item_a_rings"),
			l("l_mob10k", "Бессмертный истребитель", "Убей 10 000 мобов", "mobs", 10000, 5000, null),
			l("l_games1000", "Игровой зал", "Сыграй 1000 полноценных партий", "games", 1000, 4000, null),
			l("l_quests60", "Покоритель списка", "Забери награды за 60 квестов", "quests_done", 60, 5000, null),
	};

	private QuestStore() {
	}

	// ---------- периоды ----------

	private static String weekKeyNow() {
		LocalDate n = LocalDate.now();
		return n.get(IsoFields.WEEK_BASED_YEAR) + "-W" + n.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
	}

	/** Обновляет слепки счётчиков при смене суток или недели. Вызывать перед любым чтением прогресса. */
	public static synchronized void rollover() {
		long nowMs = System.currentTimeMillis();
		if (nowMs - lastRoll < 2000L && nowMs >= lastRoll) return;
		lastRoll = nowMs;
		ArcadeStore.Data dt = ArcadeStore.get();
		String day = LocalDate.now().toString();
		String week = weekKeyNow();
		boolean changed = false;
		if (!day.equals(dt.questDayKey)) {
			dt.questDayKey = day;
			dt.baseDay = new HashMap<>(dt.quest);
			changed = true;
		}
		if (!week.equals(dt.weekKey)) {
			dt.weekKey = week;
			dt.baseWeek = new HashMap<>(dt.quest);
			changed = true;
		}
		if (changed) {
			// Записи о полученных периодических наградах за прошлые периоды больше не нужны
			dt.questClaimed.removeIf(s -> {
				int at = s.indexOf('@');
				if (at < 0) return false;
				String key = s.substring(at + 1);
				return !key.equals(day) && !key.equals(week);
			});
			ArcadeStore.save();
		}
	}

	private static List<Quest> pick(int cat, String seedKey, int n) {
		List<Quest> pool = new ArrayList<>();
		for (Quest q : ALL) if (q.cat == cat) pool.add(q);
		Random rnd = new Random(seedKey.hashCode() * 31L + cat);
		List<Quest> out = new ArrayList<>();
		while (out.size() < n && !pool.isEmpty()) out.add(pool.remove(rnd.nextInt(pool.size())));
		return out;
	}

	/** Квесты, которые показываются во вкладке. */
	public static synchronized List<Quest> visible(int cat) {
		rollover();
		ArcadeStore.Data dt = ArcadeStore.get();
		if (cat == DAILY) return pick(DAILY, dt.questDayKey, DAILY_COUNT);
		if (cat == WEEKLY) return pick(WEEKLY, dt.weekKey, WEEKLY_COUNT);
		List<Quest> out = new ArrayList<>();
		java.util.Set<String> chains = new java.util.HashSet<>();
		for (Quest q : ALL) {
			if (q.cat != cat) continue;
			if (q.chain == null) {
				out.add(q);
				continue;
			}
			if (!chains.add(q.chain)) continue;
			Quest show = null;
			Quest last = null;
			for (Quest s : ALL) {
				if (!q.chain.equals(s.chain)) continue;
				last = s;
				if (show == null && !claimed(s)) show = s;
			}
			out.add(show != null ? show : last);
		}
		return out;
	}

	/** Сколько квестов в этой вкладке можно забрать прямо сейчас. */
	public static int readyCount(int cat) {
		int n = 0;
		for (Quest q : visible(cat)) if (ready(q)) n++;
		return n;
	}

	public static int readyTotal() {
		int n = 0;
		for (int i = 0; i < CAT_NAMES.length; i++) n += readyCount(i);
		return n;
	}

	/** Сколько этапов цепочки закрыто и сколько всего. Для не цепочки {0, 0}. */
	public static int[] chainState(Quest q) {
		if (q.chain == null) return new int[]{0, 0};
		int done = 0, total = 0, idx = 0;
		for (Quest s : ALL) {
			if (!q.chain.equals(s.chain)) continue;
			total++;
			if (claimed(s)) done++;
		}
		return new int[]{done, total};
	}

	// ---------- прогресс ----------

	private static int derived(String key) {
		ArcadeStore.Data dt = ArcadeStore.get();
		Map<String, Integer> m = dt.quest;
		switch (key) {
			case "w_all": {
				int n = 0;
				for (String k : new String[]{"w_checkers_any", "w_chess_any", "w_durak_any"}) if (m.getOrDefault(k, 0) > 0) n++;
				return n;
			}
			case "wm_all": {
				int n = 0;
				for (String k : new String[]{"wm_checkers", "wm_chess", "wm_durak"}) if (m.getOrDefault(k, 0) > 0) n++;
				return n;
			}
			case "dims_n":
				return 1 + (m.getOrDefault("dim_nether", 0) > 0 ? 1 : 0) + (m.getOrDefault("dim_end", 0) > 0 ? 1 : 0);
			case "biomes_n":
				return dt.biomes.size();
			case "emotes_all":
				return dt.emotesUsed.size();
			case "owned_n":
				return Catalog.ownedCount();
			default:
				return Integer.MIN_VALUE;
		}
	}

	public static synchronized int progress(Quest q) {
		rollover();
		int v = derived(q.counter);
		if (v == Integer.MIN_VALUE) {
			ArcadeStore.Data dt = ArcadeStore.get();
			v = dt.quest.getOrDefault(q.counter, 0);
			if (q.cat == DAILY) v -= dt.baseDay.getOrDefault(q.counter, 0);
			else if (q.cat == WEEKLY) v -= dt.baseWeek.getOrDefault(q.counter, 0);
		}
		return Math.max(0, Math.min(q.target, v));
	}

	private static String claimKey(Quest q) {
		ArcadeStore.Data dt = ArcadeStore.get();
		if (q.cat == DAILY) return q.id + "@" + dt.questDayKey;
		if (q.cat == WEEKLY) return q.id + "@" + dt.weekKey;
		return q.id;
	}

	public static boolean claimed(Quest q) {
		rollover();
		return ArcadeStore.get().questClaimed.contains(claimKey(q));
	}

	public static boolean ready(Quest q) {
		return !claimed(q) && progress(q) >= q.target;
	}

	// ---------- счётчики ----------

	public static synchronized void add(String key, int n) {
		if (n <= 0) return;
		Map<String, Integer> m = ArcadeStore.get().quest;
		long v = (long) m.getOrDefault(key, 0) + n;
		m.put(key, (int) Math.min(100_000_000L, v));
	}

	public static synchronized void setMax(String key, int v) {
		Map<String, Integer> m = ArcadeStore.get().quest;
		if (v > m.getOrDefault(key, 0)) m.put(key, Math.min(100_000_000, v));
	}

	private static void inc(String key) {
		add(key, 1);
	}

	/** Вызывается из ArcadeStore.finishGame только для достаточно долгих партий. */
	static void onGame(String game, int diff, int result, int moves, long ms) {
		Map<String, Integer> m = ArcadeStore.get().quest;
		inc("games");
		inc("p_" + game);
		if (ms >= 12L * 60_000L) inc("long_game");
		if (result > 0) {
			inc("wins");
			inc("w_" + game + "_any");
			int need = game.equals("durak") ? 2 : 1;
			if (diff >= need) inc("w_" + game);
			if (diff >= 2) inc("w_hard");
			if (diff >= 3) {
				inc("w_max");
				inc("wm_" + game);
			}
			if (diff >= 2 && ms < 3L * 60_000L) inc("fast_win");
			inc("streak_cur");
			setMax("streak_best", m.getOrDefault("streak_cur", 0));
		} else {
			if (result == 0) inc("draws");
			m.put("streak_cur", 0);
		}
	}

	/** Засчитанное убийство игрока (все проверки антифарма уже пройдены). */
	public static synchronized void onKill(boolean fullNetherite) {
		inc("kills");
		if (fullNetherite) inc("kills_net");
		ArcadeStore.save();
	}

	/** Сыграна эмоция (каждый раз при запуске). name — стабильное имя эмоции. */
	public static synchronized void onEmote(String name) {
		inc("emotes");
		ArcadeStore.Data dt = ArcadeStore.get();
		if (name != null && !dt.emotesUsed.contains(name)) dt.emotesUsed.add(name);
	}

	/** Забрать награду. Возвращает текст результата или null, если забрать нельзя. */
	public static synchronized String claim(Quest q) {
		if (!ready(q)) return null;
		ArcadeStore.Data dt = ArcadeStore.get();
		dt.questClaimed.add(claimKey(q));
		StringBuilder sb = new StringBuilder("Награда получена:");
		if (q.xp > 0) {
			ArcadeStore.addQuestXp(q.xp);
			sb.append(" +").append(q.xp).append(" опыта");
		}
		if (q.item != null) {
			if (ArcadeStore.grant(q.item)) sb.append(q.xp > 0 ? ", " : " ").append(Catalog.nameOf(q.item));
			else sb.append(q.xp > 0 ? ", " : " ").append(Catalog.nameOf(q.item)).append(" (уже есть)");
		}
		if (q.cat == DAILY) inc("daily_done");
		else if (q.cat == WEEKLY) inc("weekly_done");
		inc("quests_done");
		ArcadeStore.save();
		return sb.toString();
	}
}
