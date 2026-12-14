package com.flyvisual.config;

import com.flyvisual.module.ModuleManager;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Именованные наборы настроек визуала: config/flyvisual-configs/&lt;имя&gt;.json
 * Запись идёт через временный файл, поэтому сбой посреди сохранения не портит старый конфиг.
 * Перед загрузкой текущие настройки запоминаются, и загрузку можно отменить.
 */
public class VisualConfigs {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	public static final int MAX_NAME = 32;

	private static class Snapshot {
		int version = 2;
		int accentColor;
		String description = "";
		long created;
		long modified;
		Map<String, Boolean> modules = new LinkedHashMap<>();
		Map<String, int[]> positions = new LinkedHashMap<>();
		Map<String, Double> settings = new LinkedHashMap<>();
	}

	/** Краткие сведения о конфиге для предпросмотра. */
	public static final class Info {
		public String name;
		public String description = "";
		public long created;
		public long modified;
		public long size;
		public int modulesOn;
		public int modulesTotal;
		public int settingsCount;
		public int accent = 0xB4B8BF;
		public boolean corrupted;
		public List<String> enabled = new ArrayList<>();
		long checked;
		long fileStamp;
	}

	/** Чем конфиг отличается от текущих настроек. */
	public static final class Diff {
		public final List<String> lines = new ArrayList<>();
		public int modules;
		public int settings;
	}

	private static final Map<String, Info> CACHE = new HashMap<>();
	private static Snapshot undo;
	private static String undoName = "";
	/** Причина последней неудачи (для показа пользователю). */
	public static String lastError = "";

	private static Path dir() {
		Path d = FabricLoader.getInstance().getConfigDir().resolve("flyvisual-configs");
		try {
			Files.createDirectories(d);
		} catch (Exception ignored) {
		}
		return d;
	}

	private static Path file(String name) {
		return dir().resolve(clean(name) + ".json");
	}

	public static String clean(String name) {
		if (name == null) return "";
		String s = name.trim().replaceAll("[^\\p{L}\\p{N} _-]", "").replaceAll(" +", " ").trim();
		return s.length() > MAX_NAME ? s.substring(0, MAX_NAME).trim() : s;
	}

	public static boolean exists(String name) {
		String n = clean(name);
		return !n.isEmpty() && Files.exists(file(n));
	}

	public static List<String> list() {
		List<String> out = new ArrayList<>();
		try (var s = Files.list(dir())) {
			s.forEach(p -> {
				String f = p.getFileName().toString();
				if (f.endsWith(".json")) out.add(f.substring(0, f.length() - 5));
			});
		} catch (Exception ignored) {
		}
		java.util.Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	public static void openFolder() {
		try {
			net.minecraft.util.Util.getOperatingSystem().open(dir().toFile());
		} catch (Throwable ignored) {
		}
	}

	// ---------- запись и чтение ----------

	private static boolean write(Path target, Object data) {
		Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp");
		try {
			try (Writer w = Files.newBufferedWriter(tmp)) {
				GSON.toJson(data, w);
			}
			try {
				Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
			}
			return true;
		} catch (Exception e) {
			lastError = "Не удалось записать файл";
			try {
				Files.deleteIfExists(tmp);
			} catch (Exception ignored) {
			}
			return false;
		}
	}

	private static Snapshot read(String name) {
		try (Reader r = Files.newBufferedReader(file(name))) {
			Snapshot s = GSON.fromJson(r, Snapshot.class);
			if (s == null) return null;
			if (s.modules == null) s.modules = new LinkedHashMap<>();
			if (s.positions == null) s.positions = new LinkedHashMap<>();
			if (s.settings == null) s.settings = new LinkedHashMap<>();
			if (s.description == null) s.description = "";
			return s;
		} catch (Exception e) {
			return null;
		}
	}

	private static Snapshot capture() {
		FlyConfig c = FlyConfig.get();
		Snapshot s = new Snapshot();
		s.accentColor = c.accentColor;
		s.modules.putAll(c.modules);
		s.positions.putAll(c.positions);
		s.settings.putAll(c.settings);
		return s;
	}

	private static void apply(Snapshot s) {
		FlyConfig c = FlyConfig.get();
		c.accentColor = s.accentColor;
		c.modules.clear();
		c.modules.putAll(s.modules);
		c.positions.clear();
		c.positions.putAll(s.positions);
		c.settings.clear();
		c.settings.putAll(s.settings);
		FlyConfig.save();
		ModuleManager.reloadAll();
	}

	// ---------- действия ----------

	/** Сохраняет текущие настройки. Описание и дата создания перезаписываемого конфига сохраняются. */
	public static boolean save(String rawName) {
		return save(rawName, null);
	}

	public static boolean save(String rawName, String description) {
		String name = clean(rawName);
		if (name.isEmpty()) {
			lastError = "Введи название";
			return false;
		}
		Snapshot old = Files.exists(file(name)) ? read(name) : null;
		Snapshot s = capture();
		long now = System.currentTimeMillis();
		s.created = old != null && old.created > 0 ? old.created : now;
		s.modified = now;
		s.description = description != null ? description : (old != null ? old.description : "");
		boolean ok = write(file(name), s);
		CACHE.remove(name);
		return ok;
	}

	public static boolean load(String name) {
		Snapshot s = read(name);
		if (s == null) {
			lastError = "Файл повреждён или не найден";
			return false;
		}
		Snapshot before = capture();
		try {
			apply(s);
			undo = before;
			undoName = clean(name);
			return true;
		} catch (Throwable t) {
			// Не получилось применить: возвращаем прежние настройки
			try {
				apply(before);
			} catch (Throwable ignored) {
			}
			lastError = "Не удалось применить конфиг";
			return false;
		}
	}

	public static boolean hasUndo() {
		return undo != null;
	}

	public static String undoName() {
		return undoName;
	}

	/** Возвращает настройки, которые были до последней загрузки конфига. */
	public static boolean undoLoad() {
		if (undo == null) return false;
		try {
			apply(undo);
			undo = null;
			undoName = "";
			return true;
		} catch (Throwable t) {
			lastError = "Не удалось отменить";
			return false;
		}
	}

	/** Возвращает null при успехе или текст ошибки. */
	public static String rename(String oldName, String newRaw) {
		String o = clean(oldName);
		String n = clean(newRaw);
		if (n.isEmpty()) return "Введи название";
		if (o.equals(n)) return null;
		if (!o.equalsIgnoreCase(n) && Files.exists(file(n))) return "Конфиг с таким именем уже есть";
		try {
			Path from = file(o);
			Path to = file(n);
			if (o.equalsIgnoreCase(n)) {
				Path tmp = from.resolveSibling(o + ".rename");
				Files.move(from, tmp, StandardCopyOption.REPLACE_EXISTING);
				Files.move(tmp, to, StandardCopyOption.REPLACE_EXISTING);
			} else {
				Files.move(from, to);
			}
			CACHE.remove(o);
			CACHE.remove(n);
			return null;
		} catch (Exception e) {
			return "Не удалось переименовать";
		}
	}

	/** Копия конфига. Возвращает имя копии или null. */
	public static String duplicate(String name) {
		String o = clean(name);
		Snapshot s = read(o);
		if (s == null) return null;
		String base = o.length() > MAX_NAME - 8 ? o.substring(0, MAX_NAME - 8) : o;
		String n = base + " копия";
		int i = 2;
		while (Files.exists(file(n))) n = base + " копия " + (i++);
		s.created = System.currentTimeMillis();
		s.modified = s.created;
		if (!write(file(n), s)) return null;
		CACHE.remove(n);
		return n;
	}

	public static boolean setDescription(String name, String desc) {
		Snapshot s = read(name);
		if (s == null) return false;
		s.description = desc == null ? "" : desc.trim();
		boolean ok = write(file(name), s);
		CACHE.remove(clean(name));
		return ok;
	}

	public static void delete(String name) {
		try {
			Files.deleteIfExists(file(name));
		} catch (Exception ignored) {
		}
		CACHE.remove(clean(name));
	}

	// ---------- предпросмотр ----------

	public static Info info(String name) {
		String n = clean(name);
		long now = System.nanoTime();
		Info cached = CACHE.get(n);
		if (cached != null && now - cached.checked < 1_000_000_000L) return cached;
		Info info = new Info();
		info.name = n;
		info.checked = now;
		try {
			Path p = file(n);
			info.size = Files.size(p);
			info.fileStamp = Files.getLastModifiedTime(p).toMillis();
			if (cached != null && cached.fileStamp == info.fileStamp && cached.size == info.size) {
				cached.checked = now;
				return cached;
			}
			Snapshot s = read(n);
			if (s == null) {
				info.corrupted = true;
			} else {
				info.description = s.description;
				info.created = s.created > 0 ? s.created : info.fileStamp;
				info.modified = s.modified > 0 ? s.modified : info.fileStamp;
				info.accent = s.accentColor == 0 ? 0xB4B8BF : s.accentColor;
				info.settingsCount = s.settings.size();
				info.modulesTotal = s.modules.size();
				for (Map.Entry<String, Boolean> e : s.modules.entrySet()) {
					if (Boolean.TRUE.equals(e.getValue())) {
						info.modulesOn++;
						info.enabled.add(e.getKey());
					}
				}
			}
		} catch (Exception e) {
			info.corrupted = true;
		}
		CACHE.put(n, info);
		return info;
	}

	/** Сравнение конфига с текущими настройками: какие модули включатся и выключатся, сколько настроек изменится. */
	public static Diff diff(String name) {
		Diff d = new Diff();
		Snapshot s = read(name);
		if (s == null) return d;
		FlyConfig c = FlyConfig.get();
		List<String> on = new ArrayList<>();
		List<String> off = new ArrayList<>();
		for (Map.Entry<String, Boolean> e : s.modules.entrySet()) {
			boolean now = Boolean.TRUE.equals(c.modules.get(e.getKey()));
			boolean then = Boolean.TRUE.equals(e.getValue());
			if (now != then) (then ? on : off).add(e.getKey());
		}
		for (Map.Entry<String, Boolean> e : c.modules.entrySet()) {
			if (!s.modules.containsKey(e.getKey()) && Boolean.TRUE.equals(e.getValue())) off.add(e.getKey());
		}
		d.modules = on.size() + off.size();
		for (String m : on) d.lines.add("+ " + m);
		for (String m : off) d.lines.add("- " + m);
		for (Map.Entry<String, Double> e : s.settings.entrySet()) {
			Double cur = c.settings.get(e.getKey());
			if (cur == null || Math.abs(cur - e.getValue()) > 1.0e-9) d.settings++;
		}
		return d;
	}
}
