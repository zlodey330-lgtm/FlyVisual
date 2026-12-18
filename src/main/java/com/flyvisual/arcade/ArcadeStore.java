package com.flyvisual.arcade;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Хранилище развлекательного центра: опыт, покупки, статистика игр, прогресс квестов.
 * Сохраняется в отдельный файл flyvisual_arcade.json (не трогает основной конфиг).
 * Здесь же все защиты от накрутки опыта: минимум ходов и времени, затухание награды при частых партиях,
 * дневной лимит. Награда выдаётся только за завершённую партию и только один раз.
 */
public final class ArcadeStore {
	private ArcadeStore() {
	}

	public static final String[] DIFF_NAMES = {"Лёгкий", "Средний", "Сложный", "Максимум"};
	/** Базовая награда за победу по сложностям. */
	private static final int[] WIN_XP = {4, 9, 16, 28};
	/** Максимум опыта из игр за сутки. */
	public static final int DAILY_CAP = 150;

	public static final class Data {
		public int xp;
		public long earnedTotal;
		public List<String> owned = new ArrayList<>();
		/** игра -> {сыграно, побед, поражений, ничьих}. */
		public Map<String, int[]> stats = new HashMap<>();
		/** Журнал выданных наград: {время мс, игра-хэш, сложность, опыт}. */
		public List<long[]> log = new ArrayList<>();
		public String dayKey = "";
		public int dayXp;
		/** Квесты: прогресс, выполненные/полученные, время последнего убийства по нику. */
		public Map<String, Integer> quest = new HashMap<>();
		public List<String> questClaimed = new ArrayList<>();
		public Map<String, Long> killSeen = new HashMap<>();
		public Map<String, String> chosen = new HashMap<>();
		/** Слепок счётчиков на начало суток и недели: прогресс ежедневных и еженедельных квестов считается от него. */
		public Map<String, Integer> baseDay = new HashMap<>();
		public Map<String, Integer> baseWeek = new HashMap<>();
		public String weekKey = "";
		public String questDayKey = "";
		/** Посещённые биомы и измерения (для квестов на исследование). */
		public List<String> biomes = new ArrayList<>();
		public List<String> dims = new ArrayList<>();
		/** Сыгранные эмоции (для квеста на коллекцию). */
		public List<String> emotesUsed = new ArrayList<>();
		/** Использованные промокоды: «ник:хэш». */
		public List<String> promoUsed = new ArrayList<>();
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Data data;

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("flyvisual_arcade.json");
	}

	public static synchronized Data get() {
		if (data == null) load();
		return data;
	}

	private static void load() {
		data = new Data();
		Path f = path();
		if (!Files.exists(f)) return;
		try (Reader r = Files.newBufferedReader(f)) {
			Data d = GSON.fromJson(r, Data.class);
			if (d != null) {
				if (d.owned == null) d.owned = new ArrayList<>();
				if (d.stats == null) d.stats = new HashMap<>();
				if (d.log == null) d.log = new ArrayList<>();
				if (d.quest == null) d.quest = new HashMap<>();
				if (d.questClaimed == null) d.questClaimed = new ArrayList<>();
				if (d.killSeen == null) d.killSeen = new HashMap<>();
				if (d.chosen == null) d.chosen = new HashMap<>();
				if (d.dayKey == null) d.dayKey = "";
				if (d.baseDay == null) d.baseDay = new HashMap<>();
				if (d.baseWeek == null) d.baseWeek = new HashMap<>();
				if (d.weekKey == null) d.weekKey = "";
				if (d.questDayKey == null) d.questDayKey = "";
				if (d.biomes == null) d.biomes = new ArrayList<>();
				if (d.dims == null) d.dims = new ArrayList<>();
				if (d.emotesUsed == null) d.emotesUsed = new ArrayList<>();
				if (d.promoUsed == null) d.promoUsed = new ArrayList<>();
				if (d.xp < 0) d.xp = 0;
				data = d;
			}
		} catch (Exception e) {
			System.err.println("[FlyVisual] Не удалось прочитать данные мини-игр: " + e);
		}
	}

	public static synchronized void save() {
		try (Writer w = Files.newBufferedWriter(path())) {
			GSON.toJson(get(), w);
		} catch (Exception e) {
			System.err.println("[FlyVisual] Не удалось сохранить данные мини-игр: " + e);
		}
	}

	public static int xp() {
		return get().xp;
	}

	/** Обнуляет баланс XP. Покупки, квесты и статистика остаются. */
	public static synchronized void resetXp() {
		Data d = get();
		d.xp = 0;
		save();
	}

	public static boolean owns(String id) {
		return get().owned.contains(id);
	}

	/** Покупка: списывает опыт и навсегда добавляет предмет. false — не хватает опыта или уже куплено. */
	public static synchronized boolean buy(String id, int price) {
		Data d = get();
		if (d.owned.contains(id) || d.xp < price) return false;
		d.xp -= price;
		d.owned.add(id);
		save();
		return true;
	}

	/** Бонус от квеста (не из игр, не ограничен дневным лимитом игр). */
	public static synchronized void addQuestXp(int xp) {
		Data d = get();
		d.xp += Math.max(0, xp);
		d.earnedTotal += Math.max(0, xp);
		save();
	}

	/** Выдаёт предмет или эмоцию навсегда (награда квеста, промокод). false — уже есть. */
	public static synchronized boolean grant(String id) {
		Data d = get();
		if (id == null || d.owned.contains(id)) return false;
		d.owned.add(id);
		save();
		return true;
	}

	/** Начисляет опыт как награду (квесты, промокоды): без дневного лимита игр. */
	public static synchronized void addBonusXp(long xp) {
		Data d = get();
		long add = Math.max(0L, xp);
		d.xp = (int) Math.min(2_000_000_000L, d.xp + add);
		d.earnedTotal += add;
		save();
	}

	public static int[] stat(String game) {
		return get().stats.computeIfAbsent(game, k -> new int[4]);
	}

	/** Результат начисления: сколько опыта выдано и почему меньше/ноль. */
	public static final class Reward {
		public final int xp;
		public final String note;

		Reward(int xp, String note) {
			this.xp = xp;
			this.note = note;
		}
	}

	/**
	 * Начисляет награду за завершённую партию против бота.
	 * result: 1 победа, 0 ничья, -1 поражение. moves — ходы игрока, ms — длительность партии.
	 */
	public static synchronized Reward finishGame(String game, int diff, int result, int moves, int minMoves, long ms) {
		Data d = get();
		diff = Math.max(0, Math.min(3, diff));
		int[] st = stat(game);
		st[0]++;
		if (result > 0) st[1]++;
		else if (result < 0) st[2]++;
		else st[3]++;
		Reward rw;
		if (moves < minMoves || ms < 45_000L) {
			rw = new Reward(0, "Партия слишком короткая: награда не начисляется");
		} else {
			float base = result > 0 ? WIN_XP[diff] : (result == 0 ? WIN_XP[diff] * 0.4f : (diff >= 1 ? 1f : 0f));
			long now = System.currentTimeMillis();
			int recent = 0;
			for (long[] e : d.log) {
				if (now - e[0] < 3_600_000L && e[3] > 0) recent++;
			}
			float mult = Math.max(0.2f, 1.0f - 0.12f * recent);
			String day = LocalDate.now().toString();
			if (!day.equals(d.dayKey)) {
				d.dayKey = day;
				d.dayXp = 0;
			}
			int xp = Math.round(base * mult);
			String note = mult < 0.999f ? "Награда снижена: много партий за последний час" : "";
			if (d.dayXp + xp > DAILY_CAP) {
				xp = Math.max(0, DAILY_CAP - d.dayXp);
				note = "Достигнут дневной лимит опыта из игр";
			}
			d.dayXp += xp;
			d.xp += xp;
			d.earnedTotal += xp;
			d.log.add(new long[]{now, game.hashCode(), diff, xp});
			while (d.log.size() > 200) d.log.remove(0);
			rw = new Reward(xp, note);
			QuestStore.onGame(game, diff, result, moves, ms);
		}
		save();
		return rw;
	}
}
