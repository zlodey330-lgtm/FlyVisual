package com.flyvisual.module.impl;

import com.flyvisual.hud.Notifications;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.PostEffectPass;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.gl.JsonEffectShaderProgram;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Сезоны и погода (только на твоём клиенте).
 * <p>
 * Работает в двух слоях, которые не зависят друг от друга:
 * 1) собственные эффекты: частицы (снег, листья, лепестки, дождь, лучи, светлячки), вихри ветра, снежный покров,
 * лужи, всплески, звуки, туман, цвет травы и листвы. Рисуются спрайтами, шейдеры не нужны;
 * 2) шейдер: цветокоррекция сезона поверх картинки (можно выключить галочкой «Шейдер»).
 * Сезоны переключаются плавно: у каждого сезона есть «вес», который меняется по плавной кривой, старые эффекты
 * растворяются, новые проявляются. Цвет блоков обновляется постепенно (без перезагрузки мира).
 * У каждого сезона свои настройки: выбери сезон и нажми кнопку «Настроить …» внизу списка.
 */
public final class WeatherModule extends Module {
	private static final Logger LOGGER = LoggerFactory.getLogger("FlyVisual/Weather");

	private static final String[] MODES = {"Весна", "Лето", "Осень", "Зима", "Дождь"};
	private static final String[] QUALITY = {"Низкое", "Среднее", "Высокое", "Ультра"};
	private static final String[] AUTUMN_PAL = {"Смешанная", "Жёлтая", "Оранжевая", "Красная"};
	private static final String[] SPRING_PAL = {"Сакура", "Белые", "Смешанные"};
	private static final String[] RAIN_TYPE = {"Лёгкий дождь", "Обычный дождь", "Ливень"};
	private static final String[] OPEN_NAMES = {"Настроить весну", "Настроить лето", "Настроить осень",
			"Настроить зиму", "Настроить дождь"};
	private static final String[] CLOSE_NAMES = {"Скрыть настройки весны", "Скрыть настройки лета",
			"Скрыть настройки осени", "Скрыть настройки зимы", "Скрыть настройки дождя"};

	private static final float[] QRANGE = {0.6f, 0.8f, 1.0f, 1.1f};
	private static final float[] QGROUND = {0.6f, 0.8f, 1.0f, 1.2f};
	private static final float[] QDENS = {0.35f, 0.65f, 1.0f, 1.5f};
	private static final int[] QCAP = {800, 1800, 3500, 6500};
	private static final float[] RAIN_DENS = {0.35f, 0.7f, 1.2f};
	private static final float[] RAIN_GRAD = {0.5f, 0.8f, 1.0f};
	private static final float[] PUDDLE_MUL = {0.55f, 0.85f, 1.0f};

	// Шейдер по сезонам: оттенок, сила, насыщенность, виньетка (весна, лето, осень, зима, дождь)
	private static final float[][] TINT = {
			{0.98f, 1.06f, 0.98f}, {1.08f, 1.04f, 0.92f}, {1.10f, 0.96f, 0.82f},
			{0.82f, 0.93f, 1.10f}, {0.80f, 0.86f, 0.94f}
	};
	private static final float[] STR = {0.60f, 0.60f, 0.70f, 0.75f, 0.80f};
	private static final float[] SAT = {1.12f, 1.18f, 1.08f, 0.82f, 0.80f};
	private static final float[] VIG = {0.05f, 0.05f, 0.18f, 0.12f, 0.22f};

	// Сколько колонок чанков помечается на обновление за тик при смене цвета блоков
	private static final int SWEEP_PER_TICK = 3;

	private int openSeason = -1;
	private int lastMode = -1;
	private final Map<DoubleSetting, Integer> groupOf = new HashMap<>();

	// ---- общие настройки (имена оставлены как были, чтобы сохранённый конфиг не потерялся) ----
	private final DoubleSetting mode = addChoice("Season / Weather", 1, MODES);
	@SuppressWarnings("unused")
	private final DoubleSetting setupButton = addButton("Configure weather", this::openSetup);
	private final DoubleSetting shader = addToggle("Shader", true);
	private final DoubleSetting shaderStrength = addSetting("Shader strength", 1.0, 0.0, 1.5, 0.05);
	private final DoubleSetting quality = addChoice("Weather quality", 2, QUALITY);
	private final DoubleSetting ownEffects = addToggle("Own effects", true);
	private final DoubleSetting effectDensity = addSetting("Effect density", 1.0, 0.2, 2.0, 0.1);
	private final DoubleSetting changeTime = addSetting("Season change time", 20.0, 2.0, 300.0, 1.0);
	private final DoubleSetting autoSeasons = addToggle("Auto seasons", false);
	private final DoubleSetting autoMinutes = addSetting("Auto season minutes", 5.0, 1.0, 60.0, 1.0);
	private final DoubleSetting windPower = addSetting("Wind power", 1.0, 0.0, 3.0, 0.1);
	private final DoubleSetting windAngle = addSetting("Wind angle", 45.0, 0.0, 355.0, 5.0);
	private final DoubleSetting windGusts = addToggle("Wind gusts", true);
	private final DoubleSetting soundVolume = addSetting("Weather sound volume", 1.0, 0.0, 1.5, 0.05);
	private final DoubleSetting blockColors = addToggle("Block colors", true);
	private final DoubleSetting colorInterval = addSetting("Block color interval", 6.0, 3.0, 30.0, 1.0);
	private final DoubleSetting weatherFog = addToggle("Weather fog", true);
	private final DoubleSetting fogDensity = addSetting("Weather fog density", 1.0, 0.3, 2.0, 0.1);
	private final DoubleSetting groundFx = addToggle("Ground effects", true);
	private final DoubleSetting groundRange = addSetting("Ground range", 20.0, 8.0, 32.0, 2.0);

	// ---- кнопки «Настроить …» (по одной на сезон, видна только у выбранного) ----
	private final DoubleSetting[] openButtons = new DoubleSetting[5];
	private final DoubleSetting[] closeButtons = new DoubleSetting[5];

	// ---- весна ----
	private final DoubleSetting petalAmount;
	private final DoubleSetting petalSpeed;
	private final DoubleSetting petalSize;
	private final DoubleSetting petalSpin;
	private final DoubleSetting petalPalette;
	private final DoubleSetting bloomStrength;
	private final DoubleSetting springIntensity;
	private final DoubleSetting springRange;
	private final DoubleSetting petalSwirls;
	private final DoubleSetting pollen;

	// ---- лето ----
	private final DoubleSetting sunMotes;
	private final DoubleSetting moteSize;
	private final DoubleSetting summerSpeed;
	private final DoubleSetting summerIntensity;
	private final DoubleSetting summerRange;
	private final DoubleSetting sunRays;
	private final DoubleSetting sunRaysStrength;
	private final DoubleSetting dandelions;
	private final DoubleSetting fireflies;
	private final DoubleSetting lushStrength;

	// ---- осень ----
	private final DoubleSetting leafAmount;
	private final DoubleSetting leafSpeed;
	private final DoubleSetting leafSize;
	private final DoubleSetting leafSpin;
	private final DoubleSetting leafPalette;
	private final DoubleSetting autumnStrength;
	private final DoubleSetting leafVortices;
	private final DoubleSetting autumnIntensity;
	private final DoubleSetting autumnRange;
	private final DoubleSetting leafLitter;

	// ---- зима ----
	private final DoubleSetting snowAmount;
	private final DoubleSetting snowSpeed;
	private final DoubleSetting snowSize;
	private final DoubleSetting snowCover;
	private final DoubleSetting freezeTime;
	private final DoubleSetting blizzardOn;
	private final DoubleSetting blizzardDensity;
	private final DoubleSetting winterIntensity;
	private final DoubleSetting winterRange;
	private final DoubleSetting snowSparkle;

	// ---- дождь ----
	private final DoubleSetting rainType;
	private final DoubleSetting rainAmount;
	private final DoubleSetting rainSpeed;
	private final DoubleSetting rainDropSize;
	private final DoubleSetting rainSplashes;
	private final DoubleSetting puddles;
	private final DoubleSetting puddleSize;
	private final DoubleSetting puddleTime;
	private final DoubleSetting stepSplashes;
	private final DoubleSetting rainSlant;
	private final DoubleSetting rainIntensity;
	private final DoubleSetting rainRange;
	private final DoubleSetting puddleReflections;

	// ---- состояние ----
	private final float[] raw = new float[5];
	private final float[] w = new float[5];
	private float frost;
	private float groundSnow;
	private float wetness;
	private float blizzard;
	private float gustBoost = 1.0f;
	private int gustTimer = 300;
	private boolean pendingVortex;
	private float windX;
	private float windZ;
	private long ticks;
	private int autoTicks;
	private int autoSeasonFallback;
	private final Random rnd = new Random();

	private final WeatherFx fx = new WeatherFx();
	private final WeatherFx.Cfg cfg = new WeatherFx.Cfg();
	private boolean fxFailed;
	private boolean fxWasOn;

	// Цвет травы и листвы: «снимок» значений, по которому строятся чанки
	private final float[] snapW = new float[5];
	private volatile float snapFrost;
	private volatile boolean colorsActive;
	private int colorKey;
	private long lastReload = -1000L;
	// Постепенное обновление чанков (вместо полной перезагрузки мира)
	private int sweepPos = -1;
	private int sweepCx;
	private int sweepCz;
	private int sweepRadius2;
	private static int[] sweepOrder;

	// Шейдер
	private PostEffectProcessor processor;
	private int width;
	private int height;
	private boolean failed;
	private Field passesField;
	private boolean passesLookedUp;

	/** Привязывает настройку к сезону: она видна, только когда этот сезон выбран и раскрыт кнопкой «Настроить …». */
	private DoubleSetting sv(int season, DoubleSetting s) {
		groupOf.put(s, season);
		return s.visibleWhen(() -> openSeason == season && mode.getInt() == season);
	}

	private void addSeasonButtons(int season) {
		openButtons[season] = addButton(OPEN_NAMES[season], () -> openSeason = season)
				.visibleWhen(() -> mode.getInt() == season && openSeason != season);
		closeButtons[season] = addButton(CLOSE_NAMES[season], () -> openSeason = -1)
				.visibleWhen(() -> mode.getInt() == season && openSeason == season);
	}

	public WeatherModule() {
		super("Weather", "Seasons and weather: snow, leaves, petals, rain, puddles, wind and smooth season changes");

		// весна (0)
		petalAmount = sv(0, addSetting("Petal amount", 1.0, 0.0, 2.0, 0.1));
		petalSpeed = sv(0, addSetting("Petal speed", 1.0, 0.3, 2.0, 0.1));
		petalSize = sv(0, addSetting("Petal size", 1.0, 0.5, 2.0, 0.1));
		petalSpin = sv(0, addSetting("Petal spin", 1.0, 0.0, 2.0, 0.1));
		petalPalette = sv(0, addChoice("Petal palette", 0, SPRING_PAL));
		bloomStrength = sv(0, addSetting("Bloom strength", 0.7, 0.0, 1.0, 0.05));
		springIntensity = sv(0, addSetting("Spring intensity", 1.0, 0.3, 1.5, 0.05));
		springRange = sv(0, addSetting("Spring range", 32.0, 12.0, 64.0, 4.0));
		petalSwirls = sv(0, addToggle("Petal swirls", true));
		pollen = sv(0, addToggle("Pollen", true));

		// лето (1)
		sunMotes = sv(1, addSetting("Sun motes", 1.0, 0.0, 2.0, 0.1));
		moteSize = sv(1, addSetting("Mote size", 1.0, 0.5, 2.0, 0.1));
		summerSpeed = sv(1, addSetting("Summer speed", 1.0, 0.3, 2.0, 0.1));
		summerIntensity = sv(1, addSetting("Summer intensity", 1.0, 0.3, 1.5, 0.05));
		summerRange = sv(1, addSetting("Summer range", 32.0, 12.0, 64.0, 4.0));
		sunRays = sv(1, addToggle("Sun rays", true));
		sunRaysStrength = sv(1, addSetting("Sun rays strength", 1.0, 0.2, 2.0, 0.1));
		dandelions = sv(1, addToggle("Dandelion seeds", true));
		fireflies = sv(1, addToggle("Fireflies", true));
		lushStrength = sv(1, addSetting("Lush green strength", 0.6, 0.0, 1.0, 0.05));

		// осень (2)
		leafAmount = sv(2, addSetting("Leaf amount", 1.0, 0.0, 2.0, 0.1));
		leafSpeed = sv(2, addSetting("Leaf fall speed", 1.0, 0.3, 2.0, 0.1));
		leafSize = sv(2, addSetting("Leaf size", 1.0, 0.5, 2.0, 0.1));
		leafSpin = sv(2, addSetting("Leaf spin", 1.0, 0.0, 2.0, 0.1));
		leafPalette = sv(2, addChoice("Leaf palette", 0, AUTUMN_PAL));
		autumnStrength = sv(2, addSetting("Autumn color strength", 0.85, 0.0, 1.0, 0.05));
		leafVortices = sv(2, addToggle("Leaf vortices", true));
		autumnIntensity = sv(2, addSetting("Autumn intensity", 1.0, 0.3, 1.5, 0.05));
		autumnRange = sv(2, addSetting("Autumn range", 32.0, 12.0, 64.0, 4.0));
		leafLitter = sv(2, addToggle("Leaf litter", true));

		// зима (3)
		snowAmount = sv(3, addSetting("Snow amount", 1.0, 0.0, 2.0, 0.1));
		snowSpeed = sv(3, addSetting("Snow fall speed", 1.0, 0.3, 2.0, 0.1));
		snowSize = sv(3, addSetting("Snow flake size", 1.0, 0.5, 2.0, 0.1));
		snowCover = sv(3, addSetting("Snow cover", 0.85, 0.1, 1.0, 0.05));
		freezeTime = sv(3, addSetting("Freeze time", 60.0, 5.0, 600.0, 5.0));
		blizzardOn = sv(3, addToggle("Blizzard", false));
		blizzardDensity = sv(3, addSetting("Blizzard density", 2.5, 1.0, 4.0, 0.5));
		winterIntensity = sv(3, addSetting("Winter intensity", 1.0, 0.3, 1.5, 0.05));
		winterRange = sv(3, addSetting("Winter range", 32.0, 12.0, 64.0, 4.0));
		snowSparkle = sv(3, addToggle("Snow sparkle", true));

		// дождь (4)
		rainType = sv(4, addChoice("Rain type", 1, RAIN_TYPE));
		rainAmount = sv(4, addSetting("Rain amount", 1.0, 0.3, 2.0, 0.1));
		rainSpeed = sv(4, addSetting("Rain speed", 1.0, 0.5, 1.6, 0.05));
		rainDropSize = sv(4, addSetting("Rain drop size", 1.0, 0.5, 2.0, 0.1));
		rainSplashes = sv(4, addToggle("Rain splashes", true));
		puddles = sv(4, addToggle("Puddles", true));
		puddleSize = sv(4, addSetting("Puddle size", 1.0, 0.5, 2.0, 0.1));
		puddleTime = sv(4, addSetting("Puddle time", 25.0, 5.0, 120.0, 5.0));
		stepSplashes = sv(4, addToggle("Step splashes", true));
		rainSlant = sv(4, addSetting("Rain slant", 1.0, 0.0, 2.0, 0.1));
		rainIntensity = sv(4, addSetting("Rain intensity", 1.0, 0.3, 1.5, 0.05));
		rainRange = sv(4, addSetting("Rain range", 32.0, 12.0, 64.0, 4.0));
		puddleReflections = sv(4, addToggle("Puddle reflections", true));

		// В главном меню остаются только выбор погоды и кнопка «Настроить», остальное живёт в окне настроек
		for (DoubleSetting s : new ArrayList<>(getSettings())) {
			if (s != mode && s != setupButton) s.visibleWhen(() -> false);
		}

		WorldRenderEvents.AFTER_TRANSLUCENT.register(com.flyvisual.util.Guard.afterTranslucent("WeatherModule", context -> {
			if (!isEnabled() || fxFailed || !ownEffects.getBool()) return;
			try {
				fx.render(context, cfg);
			} catch (Throwable error) {
				failFx(error);
			}
		}));
	}

	@Override
	public void revealSetting(DoubleSetting setting) {
	}

	private void openSetup() {
		MinecraftClient c = mc();
		c.setScreen(new com.flyvisual.gui.WeatherSetupScreen(c.currentScreen, this));
	}

	public String modeName() {
		return MODES[Math.max(0, Math.min(MODES.length - 1, mode.getInt()))];
	}

	/** Что показать в окне настроек: строки-заголовки (String) и настройки. Сначала выбранная погода, потом общие. */
	public List<Object> setupItems() {
		List<Object> out = new ArrayList<>();
		int m = mode.getInt();
		out.add("ПОГОДА: " + modeName().toUpperCase());
		for (DoubleSetting s : getSettings()) {
			Integer g = groupOf.get(s);
			if (g != null && g == m) out.add(s);
		}
		out.add("ОБЩЕЕ");
		DoubleSetting[] general = {quality, ownEffects, effectDensity, shader, shaderStrength, changeTime, autoSeasons, autoMinutes,
				windPower, windAngle, windGusts, soundVolume, blockColors, colorInterval, weatherFog, fogDensity, groundFx, groundRange};
		out.addAll(Arrays.asList(general));
		return out;
	}

	/** Уровень ПК по железу: 0 слабый, 1 средний, 2 сильный. */
	public int autoTier() {
		return com.flyvisual.fpsboost.HardwareInfo.get().tier();
	}

	/** Готовые наборы по нагрузке: 0 слабый, 1 средний, 2 сильный. Меняют только частицы, дальность и эффекты погоды. */
	public void applyPerf(int tier) {
		tier = Math.max(0, Math.min(2, tier));
		boolean low = tier == 0;
		boolean mid = tier == 1;
		boolean high = tier == 2;
		float amount = low ? 0.6f : mid ? 0.9f : 1.2f;
		float range = low ? 20.0f : mid ? 28.0f : 40.0f;
		quality.set(low ? 0 : mid ? 1 : 3);
		effectDensity.set(low ? 0.5 : mid ? 0.8 : 1.3);
		ownEffects.set(1.0);
		shader.set(low ? 0.0 : 1.0);
		shaderStrength.set(mid ? 0.8 : 1.0);
		groundFx.set(1.0);
		groundRange.set(low ? 10.0 : mid ? 16.0 : 24.0);
		colorInterval.set(low ? 15.0 : mid ? 8.0 : 5.0);
		weatherFog.set(1.0);
		petalAmount.set(amount);
		leafAmount.set(amount);
		snowAmount.set(amount);
		rainAmount.set(amount);
		sunMotes.set(amount);
		springRange.set(range);
		summerRange.set(range);
		autumnRange.set(range);
		winterRange.set(range);
		rainRange.set(range);
		petalSwirls.set(high ? 1.0 : mid ? 1.0 : 0.0);
		leafVortices.set(high ? 1.0 : mid ? 1.0 : 0.0);
		pollen.set(mid || high ? 1.0 : 0.0);
		leafLitter.set(mid || high ? 1.0 : 0.0);
		sunRays.set(mid || high ? 1.0 : 0.0);
		dandelions.set(mid || high ? 1.0 : 0.0);
		fireflies.set(high ? 1.0 : 0.0);
		snowSparkle.set(mid || high ? 1.0 : 0.0);
		puddleReflections.set(high ? 1.0 : 0.0);
		rainSplashes.set(1.0);
		stepSplashes.set(mid || high ? 1.0 : 0.0);
		puddles.set(1.0);
		com.flyvisual.config.FlyConfig.save();
	}

	// ---------- публичные методы для миксинов ----------

	/** Сила дождя для ванильного неба (затемнение), плавно растёт и падает. */
	public float rainGradient() {
		if (!isEnabled()) return 0.0f;
		return Math.min(1.0f, w[4] * RAIN_GRAD[rainType.getInt()]);
	}

	public boolean isRainMode() {
		return rainGradient() > 0.01f;
	}

	/** Свои капли заменяют ванильный дождь, ванильные капли и их звук не нужны. */
	public boolean replacesVanillaRain() {
		return isEnabled() && ownEffects.getBool() && !fxFailed && w[4] > 0.02f;
	}

	public boolean colorsActive() {
		return colorsActive;
	}

	/** Туман погоды: вызывается из BackgroundRendererMixin после ванильной настройки тумана. */
	public void applyFog(float viewDistance) {
		if (!isEnabled() || !weatherFog.getBool()) return;
		float m = 1.0f - (0.04f * w[0] + 0.10f * w[2] + 0.15f * w[3] + 0.30f * w[4]);
		m -= 0.35f * blizzard;
		float d = fogDensity.getFloat();
		m = 1.0f - (1.0f - m) * d;
		m = Math.max(0.3f, Math.min(1.2f, m));
		if (Math.abs(m - 1.0f) < 0.01f) return;
		RenderSystem.setShaderFogStart(RenderSystem.getShaderFogStart() * m);
		RenderSystem.setShaderFogEnd(RenderSystem.getShaderFogEnd() * m);
	}

	/** Цвет травы с учётом сезона. Вызывается при построении чанков. */
	public int tintGrass(int base, BlockPos pos) {
		float h = WeatherFx.hash(pos.getX() >> 1, pos.getZ() >> 1);
		float lush = lushStrength.getFloat();
		float aut = autumnStrength.getFloat();
		int c = base;
		c = mixRgb(c, 0x86D443, snapW[0] * 0.30f);
		c = mixRgb(c, 0x4FB02A, snapW[1] * 0.45f * lush);
		c = mixRgb(c, h < 0.5f ? 0xB8A038 : 0xA88C2E, snapW[2] * 0.70f * aut);
		c = mixRgb(c, 0x3E7D3A, snapW[4] * 0.25f);
		c = mixRgb(c, 0xE0EBF0, snapFrost * 0.85f);
		return c;
	}

	/** Цвет листвы с учётом сезона: осенью у каждого кусочка кроны свой оттенок. */
	public int tintFoliage(int base, BlockPos pos) {
		float h = WeatherFx.hash3(pos.getX() >> 1, pos.getY() >> 1, pos.getZ() >> 1);
		int[] ap = WeatherFx.AUTUMN_PALETTES[Math.max(0, Math.min(WeatherFx.AUTUMN_PALETTES.length - 1, leafPalette.getInt()))];
		int[] sp = WeatherFx.SPRING_PALETTES[Math.max(0, Math.min(WeatherFx.SPRING_PALETTES.length - 1, petalPalette.getInt()))];
		float lush = lushStrength.getFloat();
		int c = base;
		c = mixRgb(c, sp[(int) (h * sp.length) % sp.length], snapW[0] * bloomStrength.getFloat() * 0.55f);
		c = mixRgb(c, 0x2F8F1F, snapW[1] * 0.45f * lush);
		c = mixRgb(c, ap[(int) (h * ap.length) % ap.length], snapW[2] * autumnStrength.getFloat() * 0.90f);
		c = mixRgb(c, 0x35662F, snapW[4] * 0.25f);
		c = mixRgb(c, 0xD0E2E8, snapFrost * 0.70f);
		return c;
	}

	private static int mixRgb(int a, int b, float t) {
		if (t <= 0.001f) return a;
		if (t > 1.0f) t = 1.0f;
		int ar = (a >> 16) & 255;
		int ag = (a >> 8) & 255;
		int ab = a & 255;
		int br = (b >> 16) & 255;
		int bg = (b >> 8) & 255;
		int bb = b & 255;
		int r = (int) (ar + (br - ar) * t);
		int g = (int) (ag + (bg - ag) * t);
		int bl = (int) (ab + (bb - ab) * t);
		return (r << 16) | (g << 8) | bl;
	}

	// ---------- включение / выключение ----------

	@Override
	public void onEnable() {
		failed = false;
		fxFailed = false;
		WeatherSprites.start();
	}

	@Override
	public void onDisable() {
		Arrays.fill(raw, 0.0f);
		Arrays.fill(w, 0.0f);
		frost = 0.0f;
		groundSnow = 0.0f;
		wetness = 0.0f;
		blizzard = 0.0f;
		fx.release();
		fxWasOn = false;
		release();
		if (colorsActive || colorKey != 0) {
			colorsActive = false;
			colorKey = 0;
			Arrays.fill(snapW, 0.0f);
			snapFrost = 0.0f;
			startSweep(mc());
		}
	}

	private void failFx(Throwable error) {
		fxFailed = true;
		fx.clear();
		LOGGER.error("Weather effects failed", error);
		Notifications.push("Weather: эффекты выключены из-за ошибки (" + error.getClass().getSimpleName() + ")", false);
	}

	// ---------- постепенное обновление цвета блоков ----------

	/** Список смещений колонок чанков вокруг игрока, от ближних к дальним (строится один раз). */
	private static int[] sweepOrder() {
		if (sweepOrder == null) {
			int r = 16;
			List<int[]> list = new ArrayList<>();
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (dx * dx + dz * dz <= r * r) list.add(new int[]{dx, dz});
				}
			}
			list.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
			int[] out = new int[list.size() * 2];
			for (int i = 0; i < list.size(); i++) {
				out[i * 2] = list.get(i)[0];
				out[i * 2 + 1] = list.get(i)[1];
			}
			sweepOrder = out;
		}
		return sweepOrder;
	}

	/**
	 * Цвета травы и листвы меняются без перезагрузки мира: секции чанков помечаются на перестройку понемногу,
	 * от ближних к дальним. Пока секция перестраивается, на экране остаётся старая, поэтому мир не мигает.
	 */
	private void startSweep(MinecraftClient mc) {
		if (mc == null || mc.player == null || mc.world == null || mc.worldRenderer == null) {
			sweepPos = -1;
			return;
		}
		int rd = Math.max(2, Math.min(14, mc.options.getClampedViewDistance()));
		sweepRadius2 = rd * rd;
		sweepCx = ((int) Math.floor(mc.player.getX())) >> 4;
		sweepCz = ((int) Math.floor(mc.player.getZ())) >> 4;
		sweepPos = 0;
	}

	private void runSweep(MinecraftClient mc) {
		if (sweepPos < 0) return;
		ClientWorld world = mc.world;
		if (world == null || mc.worldRenderer == null || mc.player == null) {
			sweepPos = -1;
			return;
		}
		int[] order = sweepOrder();
		int py = (int) Math.floor(mc.player.getY());
		int y0 = Math.max(world.getBottomY(), py - 40);
		int y1 = Math.min(world.getTopY() - 1, py + 56);
		try {
			for (int k = 0; k < SWEEP_PER_TICK; k++) {
				if (sweepPos * 2 >= order.length) {
					sweepPos = -1;
					return;
				}
				int dx = order[sweepPos * 2];
				int dz = order[sweepPos * 2 + 1];
				if (dx * dx + dz * dz > sweepRadius2) {
					sweepPos = -1;
					return;
				}
				sweepPos++;
				int bx = (sweepCx + dx) << 4;
				int bz = (sweepCz + dz) << 4;
				mc.worldRenderer.scheduleBlockRenders(bx, y0, bz, bx + 15, y1, bz + 15);
			}
		} catch (Throwable error) {
			sweepPos = -1;
			LOGGER.warn("Could not refresh world colors", error);
		}
	}

	// ---------- тик ----------

	@Override
	public void onTick(MinecraftClient client) {
		ticks++;
		if (client.world == null || client.player == null) {
			sweepPos = -1;
			if (fxWasOn) {
				fx.clear();
				fxWasOn = false;
			}
			return;
		}
		int curMode = mode.getInt();
		if (curMode != lastMode) {
			lastMode = curMode;
			openSeason = -1;
		}
		try {
			updateSeason();
			updateGround();
			updateWind();
			updateColors(client);
			runSweep(client);
		} catch (Throwable error) {
			LOGGER.error("Weather update failed", error);
		}

		if (ownEffects.getBool() && !fxFailed) {
			try {
				fillCfg();
				fx.tick(client, cfg);
				if (pendingVortex) {
					pendingVortex = false;
					fx.startVortex(client, cfg);
				}
				fxWasOn = true;
			} catch (Throwable error) {
				failFx(error);
			}
		} else if (fxWasOn) {
			fx.clear();
			fxWasOn = false;
		}
	}

	private void updateSeason() {
		if (autoSeasons.getBool()) {
			autoTicks++;
			if (autoTicks >= autoMinutes.getInt() * 1200) {
				autoTicks = 0;
				int cur = mode.getInt() < 4 ? mode.getInt() : autoSeasonFallback;
				int next = (cur + 1) & 3;
				autoSeasonFallback = next;
				mode.set(next);
			}
		} else {
			autoTicks = 0;
		}
		int target = Math.max(0, Math.min(4, mode.getInt()));
		// линейный ход + плавная кривая: старый сезон растворяется, новый проявляется без рывков
		float k = 1.0f / Math.max(40.0f, changeTime.getFloat() * 20.0f);
		for (int i = 0; i < 5; i++) {
			float t = i == target ? 1.0f : 0.0f;
			raw[i] = approach(raw[i], t, k, k);
			float r = raw[i];
			w[i] = r * r * (3.0f - 2.0f * r);
		}
	}

	private static float approach(float cur, float target, float up, float down) {
		if (target > cur) return Math.min(target, cur + up);
		return Math.max(target, cur - down);
	}

	private void updateGround() {
		int target = mode.getInt();
		float freezeStep = 1.0f / Math.max(20.0f, freezeTime.getFloat() * 20.0f);
		float snowTarget = target == 3 ? snowCover.getFloat() : 0.0f;
		groundSnow = approach(groundSnow, snowTarget, freezeStep, freezeStep * 1.5f);
		frost = approach(frost, target == 3 ? 1.0f : 0.0f, freezeStep, freezeStep * 1.5f);

		float formStep = 1.0f / Math.max(20.0f, puddleTime.getFloat() * 20.0f);
		float wetTarget = (target == 4 && w[4] > 0.1f) ? PUDDLE_MUL[rainType.getInt()] : 0.0f;
		wetness = approach(wetness, wetTarget, formStep, formStep / 3.0f);

		float blizzTarget = (target == 3 && blizzardOn.getBool()) ? 1.0f : 0.0f;
		blizzard = approach(blizzard, blizzTarget, 0.01f, 0.01f);
	}

	private void updateWind() {
		float dir = (float) Math.toRadians(windAngle.get());
		float base = windPower.getFloat() * 0.035f;
		float g = 1.0f;
		if (windGusts.getBool()) {
			g = 1.0f + 0.35f * (float) Math.sin(ticks * 0.031) + 0.25f * (float) Math.sin(ticks * 0.073 + 1.3)
					+ 0.10f * (float) Math.sin(ticks * 0.19);
			g = Math.max(0.2f, g);
			gustTimer--;
			if (gustTimer <= 0) {
				gustBoost = 1.5f + rnd.nextFloat() * 0.9f;
				gustTimer = 500 + rnd.nextInt(900);
				if ((leafVortices.getBool() && w[2] > 0.3f) || (petalSwirls.getBool() && w[0] > 0.3f)) pendingVortex = true;
			}
			gustBoost += (1.0f - gustBoost) * 0.015f;
		} else {
			gustBoost = 1.0f;
		}
		float sum = w[0] + w[1] + w[2] + w[3] + w[4];
		float seasonMul = w[0] * 0.6f + w[1] * 0.5f + w[2] * 1.2f + w[3] * (1.1f + 1.5f * blizzard)
				+ w[4] * 1.3f + Math.max(0.0f, 1.0f - sum);
		float speed = base * g * gustBoost * seasonMul;
		windX = (float) Math.cos(dir) * speed;
		windZ = (float) Math.sin(dir) * speed;
	}

	private int computeKey() {
		int k = 17;
		int zero = 0;
		for (int i = 0; i < 5; i++) {
			int q = Math.round(w[i] * 6.0f);
			zero |= q;
			k = k * 31 + q;
		}
		int fq = Math.round(frost * 6.0f);
		zero |= fq;
		if (zero == 0) return 0;
		k = k * 31 + fq;
		k = k * 31 + leafPalette.getInt() * 7 + petalPalette.getInt() * 13;
		k = k * 31 + (int) (autumnStrength.get() * 20.0) + (int) (bloomStrength.get() * 20.0) * 3
				+ (int) (lushStrength.get() * 20.0) * 5;
		return k == 0 ? 1 : k;
	}

	private void updateColors(MinecraftClient mc) {
		int key = blockColors.getBool() ? computeKey() : 0;
		if (key == colorKey) return;
		if (key != 0 && ticks - lastReload < colorInterval.getInt() * 20L) return;
		System.arraycopy(w, 0, snapW, 0, 5);
		snapFrost = frost;
		colorsActive = key != 0;
		colorKey = key;
		lastReload = ticks;
		startSweep(mc);
	}

	private void fillCfg() {
		int qi = Math.max(0, Math.min(3, quality.getInt()));
		int rt = Math.max(0, Math.min(2, rainType.getInt()));
		float qr = QRANGE[qi];
		WeatherFx.Cfg c = cfg;
		c.density = QDENS[qi] * effectDensity.getFloat();
		c.cap = QCAP[qi];
		c.windX = windX;
		c.windZ = windZ;
		c.soundVol = soundVolume.getFloat();
		c.groundRange = groundRange.getFloat() * QGROUND[qi];
		c.ground = groundFx.getBool();
		c.wSnow = w[3];
		c.wLeaf = w[2];
		c.wPetal = w[0];
		c.wSummer = w[1];
		c.wRain = w[4];
		c.blizzard = blizzard;
		c.groundSnow = groundSnow;
		c.wetness = wetness;

		// зима
		c.snow = w[3] * snowAmount.getFloat() * (1.0f + blizzard * (blizzardDensity.getFloat() - 1.0f));
		c.snowSpeed = snowSpeed.getFloat();
		c.snowSize = snowSize.getFloat();
		c.snowRange = winterRange.getFloat() * qr;
		c.snowInt = winterIntensity.getFloat();
		c.sparkle = snowSparkle.getBool();
		// осень
		c.leaves = w[2] * leafAmount.getFloat();
		c.leafSpeed = leafSpeed.getFloat();
		c.leafSize = leafSize.getFloat();
		c.leafSpin = leafSpin.getFloat();
		c.leafRange = autumnRange.getFloat() * qr;
		c.leafInt = autumnIntensity.getFloat();
		c.leafLitter = leafLitter.getBool();
		c.leafSwirls = leafVortices.getBool();
		c.leafPalette = leafPalette.getInt();
		// весна
		c.petals = w[0] * petalAmount.getFloat();
		c.petalSpeed = petalSpeed.getFloat();
		c.petalSize = petalSize.getFloat();
		c.petalSpin = petalSpin.getFloat();
		c.petalRange = springRange.getFloat() * qr;
		c.petalInt = springIntensity.getFloat();
		c.pollen = pollen.getBool();
		c.petalPalette = petalPalette.getInt();
		// лето
		c.motes = w[1] * sunMotes.getFloat();
		c.moteSize = moteSize.getFloat();
		c.summerSpeed = summerSpeed.getFloat();
		c.summerRange = summerRange.getFloat() * qr;
		c.summerInt = summerIntensity.getFloat();
		c.rays = sunRays.getBool();
		c.rayStrength = sunRaysStrength.getFloat();
		c.seeds = dandelions.getBool();
		c.fireflies = fireflies.getBool();
		// дождь
		c.rain = w[4] * RAIN_DENS[rt] * rainAmount.getFloat();
		c.rainSpeed = rainSpeed.getFloat();
		c.rainSize = rainDropSize.getFloat();
		c.rainRange = rainRange.getFloat() * qr;
		c.rainInt = rainIntensity.getFloat();
		c.rainSlant = rainSlant.getFloat();
		c.splashes = rainSplashes.getBool();
		c.puddles = puddles.getBool();
		c.puddleSize = puddleSize.getFloat();
		c.stepSplash = stepSplashes.getBool();
		c.reflections = puddleReflections.getBool();
	}

	// ---------- шейдер ----------

	private void release() {
		if (processor != null) {
			try {
				processor.close();
			} catch (Exception error) {
				LOGGER.warn("Could not close Weather post processor", error);
			}
			processor = null;
		}
		passesField = null;
		passesLookedUp = false;
	}

	/** Итоговые параметры шейдера: смесь сезонов по их весам. [0..2] оттенок, [3] сила, [4] насыщенность, [5] виньетка. */
	private float[] shaderMix() {
		float sum = w[0] + w[1] + w[2] + w[3] + w[4];
		float n = Math.max(0.0f, 1.0f - sum);
		float tr = n;
		float tg = n;
		float tb = n;
		float st = 0.0f;
		float sa = n;
		float vg = 0.0f;
		for (int i = 0; i < 5; i++) {
			tr += w[i] * TINT[i][0];
			tg += w[i] * TINT[i][1];
			tb += w[i] * TINT[i][2];
			st += w[i] * STR[i];
			sa += w[i] * SAT[i];
			vg += w[i] * VIG[i];
		}
		float s = shaderStrength.getFloat();
		return new float[]{tr, tg, tb, Math.min(1.0f, st * s), 1.0f + (sa - 1.0f) * s, vg * s};
	}

	@SuppressWarnings("unchecked")
	private List<PostEffectPass> passes() {
		if (processor == null) return null;
		try {
			if (passesField == null && !passesLookedUp) {
				passesLookedUp = true;
				for (Field f : PostEffectProcessor.class.getDeclaredFields()) {
					if (!List.class.isAssignableFrom(f.getType())) continue;
					f.setAccessible(true);
					Object o = f.get(processor);
					if (o instanceof List<?> l && !l.isEmpty() && l.get(0) instanceof PostEffectPass) {
						passesField = f;
						break;
					}
				}
			}
			if (passesField == null) return null;
			return (List<PostEffectPass>) passesField.get(processor);
		} catch (Throwable error) {
			return null;
		}
	}

	private static void setUniform(JsonEffectShaderProgram program, String name, float a) {
		GlUniform u = program.getUniformByName(name);
		if (u != null) u.set(a);
	}

	private void applyUniforms(float[] mix) {
		List<PostEffectPass> list = passes();
		if (list == null) return;
		for (PostEffectPass pass : list) {
			JsonEffectShaderProgram program = pass.getProgram();
			GlUniform tint = program.getUniformByName("Tint");
			if (tint != null) tint.set(mix[0], mix[1], mix[2]);
			setUniform(program, "Strength", mix[3]);
			setUniform(program, "Sat", mix[4]);
			setUniform(program, "Vignette", mix[5]);
		}
	}

	/** Вызывается из GameRendererMixin после отрисовки мира. */
	public void process(float tickDelta) {
		if (!isEnabled()) {
			release();
			return;
		}
		if (!shader.getBool()) {
			// Выключить шейдер можно всегда; при повторном включении даём чистую попытку
			release();
			failed = false;
			return;
		}
		if (failed) return;

		MinecraftClient mc = mc();
		if (mc.world == null || mc.getFramebuffer() == null) return;

		float[] mix = shaderMix();
		if (mix[3] < 0.005f && Math.abs(mix[4] - 1.0f) < 0.003f && mix[5] < 0.003f) {
			release();
			return;
		}

		try {
			int fw = mc.getWindow().getFramebufferWidth();
			int fh = mc.getWindow().getFramebufferHeight();
			if (processor == null) {
				processor = new PostEffectProcessor(mc.getTextureManager(), mc.getResourceManager(),
						mc.getFramebuffer(), new Identifier("flyvisual", "shaders/post/season_0.json"));
				processor.setupDimensions(fw, fh);
				width = fw;
				height = fh;
			} else if (fw != width || fh != height) {
				processor.setupDimensions(fw, fh);
				width = fw;
				height = fh;
			}
			applyUniforms(mix);

			RenderSystem.disableBlend();
			RenderSystem.disableDepthTest();
			RenderSystem.resetTextureMatrix();
			processor.render(tickDelta);
			net.minecraft.client.gl.Framebuffer swap = processor.getSecondaryTarget("swap");
			net.minecraft.client.gl.Framebuffer main = mc.getFramebuffer();
			com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, swap.fbo);
			com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER, main.fbo);
			org.lwjgl.opengl.GL30.glBlitFramebuffer(0, 0, swap.textureWidth, swap.textureHeight,
					0, 0, main.textureWidth, main.textureHeight,
					org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT, org.lwjgl.opengl.GL11.GL_NEAREST);
			main.beginWrite(false);
		} catch (Throwable error) {
			failed = true;
			release();
			LOGGER.error("Weather shader failed (shaderEnabled={}, framebuffer={}x{})",
					shader.getBool(), mc.getWindow().getFramebufferWidth(),
					mc.getWindow().getFramebufferHeight(), error);
			Throwable root = error;
			while (root.getCause() != null && root.getCause() != root) root = root.getCause();
			String detail = String.valueOf(root.getMessage());
			if (detail.length() > 110) detail = detail.substring(0, 110);
			Notifications.push("Weather: " + root.getClass().getSimpleName() + ": " + detail, false);
		}
	}
}
