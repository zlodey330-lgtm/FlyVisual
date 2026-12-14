package com.flyvisual.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Настройки мода. Файл: config/flyvisual.json
 */
public class FlyConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static FlyConfig instance = new FlyConfig();

	/** Акцентный цвет темы (RGB). По умолчанию серебристый (серо-чёрная тема). */
	public int accentColor = 0xB4B8BF;

	/** Версия темы: при переходе на серо-чёрную тему цвет один раз сбрасывается на серебристый. */
	public int themeVersion = 2;

	/** Заменять ли ванильное главное меню меню FlyVisual. */
	public boolean customTitleScreen = false;

	/** Штраф автонастройки записи: растёт, если записи выходили с повторами кадров (0..5). */
	public int recordingPenalty = 0;

	/** Папка для записей видео (пусто = Видео/FlyVisual или папка игры). */
	public String recordingFolder = "";

	/** Колыхание листвы и земли на фоне главного меню. */
	public boolean titleWave = true;

	/** Лучи, туман, листья и искры на фоне главного меню. */
	public boolean titleParticles = true;

	/** Стиль оформления главного меню (0 = Классика, прежний вид). */
	public int menuStyle = 0;

	/** Красить все стили меню в выбранный акцентный цвет (false = у каждого стиля свои цвета). */
	public boolean menuTint = false;

	/** Тема главного меню: 0 классическая, 1 «Серебро», -1 = ещё не выбрана (берём из старых настроек модулей). */
	public int titleTheme = -1;

	/** Живая заставка вместо экрана Mojang: 1 да, 0 нет, -1 = взять из старых настроек. */
	public int liveSplash = -1;

	/** Минимум секунд показа живой заставки. */
	public float splashSeconds = 2.2f;

	/** Звук вспышки в конце заставки. */
	public boolean splashChime = true;
	/** Шрифт меню: 0 Inter, 1 Fira Sans, 2 обычный. */
	public int uiFont = 0;
	/** Слова и ники, на которые реагирует «Упоминание ника». */
	public java.util.List<String> mentionWords = new java.util.ArrayList<>(java.util.List.of("PENIKq", "пеник"));

	/** Цвет оформления главного меню и экранов вне мира (0 = исходный фиолетовый). */
	public int titleColor = 0;

	/** Сохранённые аккаунты (ники) для переключения в главном меню. */
	public java.util.List<String> accounts = new java.util.ArrayList<>();
	public String activeAccount = "";

	/** Последний выбранный в меню модуль и прокрутка списка: меню открывается там, где ты закончил. */
	public String lastModule = "";
	public int lastScroll = 0;

	/** Тексты макросов (8 штук): сообщение или команда, если начинается с "/". */
	public String[] macros = {"", "", "", "", "", "", "", ""};

	/** Предметы для шейдера Hands (id), пусто = любые. */
	public java.util.List<String> handItems = new java.util.ArrayList<>();

	/** Клавиши макросов (GLFW-код, 0 = не назначена). */
	public int[] macroKeys = new int[8];

	/** Предметы для подсветки выпавших предметов (id), пусто = все. */
	public java.util.List<String> highlightItems = new java.util.ArrayList<>();

	/** Внешний вид окна «Конфиги»: прозрачность панели, затемнение фона, скорость анимаций, размер, скругление. */
	public float cfgOpacity = 0.96f;
	public float cfgDim = 0.72f;
	public float cfgAnimSpeed = 1.0f;
	public float cfgScale = 1.0f;
	public int cfgRadius = 8;
	public boolean cfgAnim = true;
	public boolean cfgCompact = false;
	public boolean cfgDiff = true;
	/** Акцент окна: -1 = цвет темы меню, иначе RGB. */
	public int cfgAccent = -1;
	/** Сортировка: 0 по имени, 1 по дате. */
	public int cfgSort = 0;

	/** Включён ли модуль: имя модуля -> состояние. */
	public Map<String, Boolean> modules = new LinkedHashMap<>();

	/** Позиции HUD-модулей: имя модуля -> [x, y]. */
	public Map<String, int[]> positions = new LinkedHashMap<>();
	/** Резервная копия назначенных клавиш (translationKey -> клавиша), на случай если options.txt их потеряет. */
	public Map<String, String> keyBinds = new LinkedHashMap<>();

	/** Числовые настройки: "Модуль.Настройка" -> значение. */
	public Map<String, Double> settings = new LinkedHashMap<>();

	public static FlyConfig get() {
		return instance;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("flyvisual.json");
	}

	public static void load() {
		Path file = path();
		if (!Files.exists(file)) {
			save();
			return;
		}
		try (Reader reader = Files.newBufferedReader(file)) {
			FlyConfig loaded = GSON.fromJson(reader, FlyConfig.class);
			if (loaded != null) {
				if (loaded.modules == null) loaded.modules = new LinkedHashMap<>();
				if (loaded.recordingFolder == null) loaded.recordingFolder = "";
				if (loaded.highlightItems == null) loaded.highlightItems = new java.util.ArrayList<>();
				if (loaded.handItems == null) loaded.handItems = new java.util.ArrayList<>();
				if (loaded.positions == null) loaded.positions = new LinkedHashMap<>();
				if (loaded.keyBinds == null) loaded.keyBinds = new LinkedHashMap<>();
				if (loaded.settings == null) loaded.settings = new LinkedHashMap<>();
				if (loaded.themeVersion < 2) {
					loaded.accentColor = 0xB4B8BF;
					loaded.themeVersion = 2;
				}
				instance = loaded;
			}
		} catch (Exception e) {
			System.err.println("[FlyVisual] Не удалось прочитать конфиг, использую значения по умолчанию: " + e);
		}
	}

	public static synchronized void save() {
		// Через временный файл: сбой в середине записи не портит рабочий конфиг
		Path file = path();
		Path tmp = file.resolveSibling(file.getFileName().toString() + ".tmp");
		try {
			try (Writer writer = Files.newBufferedWriter(tmp)) {
				GSON.toJson(instance, writer);
			}
			try {
				Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
			} catch (java.nio.file.AtomicMoveNotSupportedException e) {
				Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception e) {
			System.err.println("[FlyVisual] Не удалось сохранить конфиг: " + e);
		}
	}
}
