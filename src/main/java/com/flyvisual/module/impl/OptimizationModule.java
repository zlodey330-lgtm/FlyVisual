package com.flyvisual.module.impl;

import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.flyvisual.util.GreenGrassPack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;

/**
 * Оптимизация (этап 1): убираем с экрана то, на что тратится FPS. Каждая вещь включается отдельно
 * в панели настроек. Всё работает только на твоём клиенте: сервер и другие игроки ничего не замечают.
 * Сами вставки в игру лежат в миксинах (небо, частицы, блеск, анимации, предметы, таблички, моб за стеной).
 */
public class OptimizationModule extends Module {
	/** Наши частицы удара (Damage Particles) рисуются, даже если выключены «остальные частицы». */
	public static boolean ownSpawn;

	/** Кнопка «Настроить»: открывает меню FPS Boost (дальность мобов, эффекты, частицы, конфиги). */
	private final DoubleSetting configure = addButton("Настроить", () -> {
		MinecraftClient c = MinecraftClient.getInstance();
		c.setScreen(new com.flyvisual.fpsboost.FpsBoostScreen(c.currentScreen));
	});
	@SuppressWarnings("unused")
	private final DoubleSetting autoTune = addButton("Auto tune", () -> openScreen(new com.flyvisual.fpsboost.AutoTuneScreen(MinecraftClient.getInstance().currentScreen)));
	@SuppressWarnings("unused")
	private final DoubleSetting profileLight = addButton("Profile: Light", () -> openScreen(new com.flyvisual.fpsboost.ProfileScreen(MinecraftClient.getInstance().currentScreen, 0)));
	@SuppressWarnings("unused")
	private final DoubleSetting profileBalance = addButton("Profile: Balance", () -> openScreen(new com.flyvisual.fpsboost.ProfileScreen(MinecraftClient.getInstance().currentScreen, 1)));
	@SuppressWarnings("unused")
	private final DoubleSetting profileMax = addButton("Profile: Max", () -> openScreen(new com.flyvisual.fpsboost.ProfileScreen(MinecraftClient.getInstance().currentScreen, 2)));
	private final DoubleSetting adaptive = addToggle("Adaptive visuals", true);
	private final DoubleSetting adaptTarget = addSetting("Adaptive target FPS", 90.0, 30.0, 240.0, 10.0);
	private final DoubleSetting allOn = addToggle("All on", false);
	private final DoubleSetting allOff = addToggle("All off", false);

	private final DoubleSetting hideSky = addToggle("Hide sky", true);
	private final DoubleSetting hideSkyEnd = addToggle("Hide sky in End", true);
	private final DoubleSetting hideClouds = addToggle("Hide clouds", true);
	private final DoubleSetting noCrit = addToggle("No crit particles", true);
	private final DoubleSetting noHit = addToggle("No hit particles", true);
	private final DoubleSetting noOther = addToggle("No other particles", true);
	private final DoubleSetting noGlint = addToggle("No enchant glint", true);
	private final DoubleSetting freezeAnim = addToggle("Freeze animations", true);
	private final DoubleSetting stillItems = addToggle("Still items", true);
	private final DoubleSetting signLimit = addToggle("Limit sign text", true);
	private final DoubleSetting signDistance = addSetting("Sign distance", 3.0, 1.0, 16.0, 1.0);
	private final DoubleSetting wallCull = addToggle("Hide mobs behind walls", true);
	private final DoubleSetting frameLimit = addToggle("Limit far frames", true);
	private final DoubleSetting frameDistance = addSetting("Frames distance", 24.0, 8.0, 64.0, 4.0);
	private final DoubleSetting noShadows = addToggle("No entity shadows", true);
	private final DoubleSetting noFire = addToggle("No entity fire", true);
	private final DoubleSetting noWeather = addToggle("No weather", true);
	private final DoubleSetting noBob = addToggle("No view bob", true);
	private final DoubleSetting noCracks = addToggle("No block cracks", true);

	private final DoubleSetting[] features = {hideSky, hideClouds, noCrit, noHit, noOther, noGlint,
			freezeAnim, stillItems, signLimit, wallCull, frameLimit, noShadows, hideSkyEnd, noFire, noWeather, noBob, noCracks};

	private int govTick;
	private boolean bobSaved;
	private boolean prevBob = true;
	private boolean shadowsSaved;
	private boolean prevShadows = true;
	private boolean grassInit;
	private boolean grassApplied;
	private int pixelApplied;
	private long lastReloadMs;

	/** Результаты проверки «за стеной»: id сущности -> {время проверки мс, 1 = скрыта}. */
	private final Map<Integer, long[]> wallCache = new HashMap<>();
	private long lastCleanMs;

	public OptimizationModule() {
		super("Optimization", "Turns off effects that cost FPS");
		com.flyvisual.fpsboost.FpsBoostInit.init();
	}

	// ---------- Запросы из миксинов ----------

	/** Небо прячется отдельно в обычном мире и в Энде (в Незере неба нет). */
	public boolean skySky() {
		if (!isEnabled()) return false;
		ClientWorld w = mc().world;
		boolean end = w != null && w.getRegistryKey() == World.END;
		return end ? hideSkyEnd.getBool() : hideSky.getBool();
	}

	public boolean hidesEntityFire() {
		return isEnabled() && noFire.getBool();
	}

	public boolean hidesWeather() {
		return isEnabled() && noWeather.getBool();
	}

	public boolean hidesBlockCracks() {
		return isEnabled() && noCracks.getBool();
	}

	public boolean skyClouds() {
		return isEnabled() && hideClouds.getBool();
	}

	public boolean blocksGlint() {
		return isEnabled() && noGlint.getBool();
	}

	public boolean freezesAnimations() {
		return isEnabled() && freezeAnim.getBool();
	}

	public boolean keepsItemsStill() {
		return isEnabled() && stillItems.getBool();
	}

	public boolean blocksCrit() {
		return isEnabled() && noCrit.getBool();
	}

	/** Сколько пикселей на сторону блока оставить: 0 = не трогать, 8 = уровень 2, 4 = уровень 3. */
	public int pixelTarget() {
		return 0; // уровни качества убраны
	}

	/** Индекс уровня: 0 — обычный, 1 — уровень 2, 2 — уровень 3 (0, если модуль выключен). */
	public int levelIndex() {
		return 0;
	}

	/** Сила размытия мобов и предметов: уровень 2 чуть-чуть, уровень 3 заметно, но узнаваемо. */
	public double softenMix() {
		return 0.0;
	}

	/** Не показывать частицы удара: ванильный индикатор урона и наши Damage Particles. */
	public boolean blocksHitParticles() {
		return isEnabled() && noHit.getBool();
	}

	public boolean blocksOtherParticles() {
		return isEnabled() && noOther.getBool();
	}

	public boolean blocksBlockParticles() {
		return blocksOtherParticles();
	}

	/** true, если эту частицу показывать не надо. */
	public boolean blocksParticle(ParticleEffect effect) {
		if (!isEnabled()) return false;
		Object type = effect.getType();
		if (type == ParticleTypes.CRIT || type == ParticleTypes.ENCHANTED_HIT) {
			return noCrit.getBool();
		}
		if (type == ParticleTypes.DAMAGE_INDICATOR) {
			return noHit.getBool();
		}
		return noOther.getBool() && !ownSpawn;
	}

	/** Текст таблички рисуется только вблизи. */
	public boolean signTooFar(Vec3d signCenter, Vec3d camera) {
		if (!isEnabled() || !signLimit.getBool()) return false;
		double d = signDistance.get();
		return signCenter.squaredDistanceTo(camera) > d * d;
	}

	/** true, если сущность не надо рисовать: далёкая рамка или стойка, либо моб за стеной. */
	public boolean shouldCull(Entity entity) {
		if (!isEnabled()) return false;
		MinecraftClient mc = mc();
		ClientWorld world = mc.world;
		if (world == null || mc.player == null || entity == mc.player) return false;
		Vec3d cam = mc.gameRenderer.getCamera().getPos();

		if (frameLimit.getBool() && (entity instanceof AbstractDecorationEntity || entity instanceof ArmorStandEntity)) {
			double d = frameDistance.get();
			if (entity.squaredDistanceTo(cam) > d * d) return true;
		}

		if (!wallCull.getBool() || !(entity instanceof LivingEntity) || entity.isGlowing()) return false;
		if (entity.squaredDistanceTo(cam) < 16.0) return false;

		long now = System.currentTimeMillis();
		if (now - lastCleanMs > 5000) {
			lastCleanMs = now;
			wallCache.values().removeIf(v -> now - v[0] > 5000);
		}
		long[] cached = wallCache.get(entity.getId());
		if (cached != null && now - cached[0] < 200) {
			return cached[1] == 1;
		}
		boolean hidden = behindWall(world, cam, entity, mc.player);
		wallCache.put(entity.getId(), new long[]{now, hidden ? 1 : 0});
		return hidden;
	}

	/** Моб скрыт, только если ни одна из пяти его точек не видна из камеры. */
	private boolean behindWall(ClientWorld world, Vec3d cam, Entity e, Entity viewer) {
		double h = e.getHeight();
		double w = Math.max(0.3, e.getWidth() * 0.45);
		Vec3d pos = e.getPos();
		// Боковой вектор перпендикулярно взгляду из камеры на моба
		double dx = pos.x - cam.x;
		double dz = pos.z - cam.z;
		double len = Math.max(1.0e-4, Math.hypot(dx, dz));
		double sx = -dz / len * w;
		double sz = dx / len * w;
		Vec3d[] points = {
				new Vec3d(pos.x, pos.y + h * 0.5, pos.z),
				new Vec3d(pos.x, pos.y + h * 0.92, pos.z),
				new Vec3d(pos.x, pos.y + 0.12, pos.z),
				new Vec3d(pos.x + sx, pos.y + h * 0.5, pos.z + sz),
				new Vec3d(pos.x - sx, pos.y + h * 0.5, pos.z - sz)
		};
		for (Vec3d p : points) {
			RaycastContext ctx = new RaycastContext(cam, p, RaycastContext.ShapeType.VISUAL,
					RaycastContext.FluidHandling.NONE, viewer);
			if (world.raycast(ctx).getType() == HitResult.Type.MISS) {
				return false;
			}
		}
		return true;
	}

	// ---------- Жизненный цикл ----------

	@Override
	public void onTick(MinecraftClient client) {
		// Бюджет визуалов: раз в полсекунды смотрим на FPS и при необходимости упрощаем свои тяжёлые эффекты
		if (adaptive.getBool()) {
			if (++govTick >= 10) {
				govTick = 0;
				int changed = com.flyvisual.util.VisualGovernor.update(client.getCurrentFps(), adaptTarget.getInt(), client.world != null && client.currentScreen == null);
				if (changed >= 0) {
					String[] msg = {"Визуалы: полное качество", "Визуалы: уровень 1 (небо, размытие, частицы чуть проще)",
							"Визуалы: уровень 2 (HD-косметика и размытие отключены)", "Визуалы: уровень 3 (небо облегчено)"};
					if (changed > 0) com.flyvisual.hud.Notifications.pushWarning(msg[Math.min(changed, 3)]);
					else com.flyvisual.hud.Notifications.push(msg[0], true);
				}
			}
		} else if (com.flyvisual.util.VisualGovernor.level() != 0) {
			com.flyvisual.util.VisualGovernor.reset();
		}
		if (allOn.getBool()) {
			for (DoubleSetting s : features) s.set(1.0);
			allOn.set(0.0);
		}
		if (allOff.getBool()) {
			for (DoubleSetting s : features) s.set(0.0);
			allOff.set(0.0);
		}

		// Тени под мобами: временно выключаем обычную настройку игры, потом возвращаем как было
		SimpleOption<Boolean> shadows = client.options.getEntityShadows();
		if (noShadows.getBool()) {
			if (!shadowsSaved) {
				prevShadows = shadows.getValue();
				shadowsSaved = true;
			}
			if (shadows.getValue()) shadows.setValue(false);
		} else {
			restoreShadows();
		}

		// Покачивание камеры и руки при ходьбе (обычная настройка игры, потом возвращаем)
		SimpleOption<Boolean> bob = client.options.getBobView();
		if (noBob.getBool()) {
			if (!bobSaved) {
				prevBob = bob.getValue();
				bobSaved = true;
			}
			if (bob.getValue()) bob.setValue(false);
		} else {
			restoreBob();
		}

		// Уровень качества текстур применяется перезагрузкой ресурсов, но только когда он реально изменился
		// (при запуске текстуры уже загружены с нужным уровнем, поэтому лишней второй загрузки нет)
		if (!grassInit) {
			grassInit = true;
			pixelApplied = pixelTarget();
		}
		int wantPixels = pixelTarget();
		long now = System.currentTimeMillis();
		if (wantPixels != pixelApplied && now - lastReloadMs > 3000) {
			lastReloadMs = now;
			pixelApplied = wantPixels;
			GreenGrassPack.reload();
		}
	}

	/**
	 * Готовый набор переключателей функции для уровня 0 (слабый ПК), 1 (средний), 2 (мощный).
	 * cheapCpu: процессор слабый, поэтому проверку «за стеной» (лучи) не включаем.
	 * Зелёную траву не трогаем: её смена перезагружает ресурсы.
	 */
	public void applyPreset(int tier, boolean cheapCpu) {
		boolean low = tier == 0;
		boolean mid = tier <= 1;
		hideSky.set(low ? 1.0 : 0.0);
		hideSkyEnd.set(mid ? 1.0 : 0.0);
		hideClouds.set(mid ? 1.0 : 0.0);
		noCrit.set(mid ? 1.0 : 0.0);
		noHit.set(mid ? 1.0 : 0.0);
		noOther.set(low ? 1.0 : 0.0);
		noGlint.set(low ? 1.0 : 0.0);
		freezeAnim.set(low ? 1.0 : 0.0);
		stillItems.set(mid ? 1.0 : 0.0);
		signLimit.set(1.0);
		signDistance.set(low ? 4.0 : mid ? 6.0 : 12.0);
		wallCull.set(cheapCpu ? 0.0 : 1.0);
		frameLimit.set(1.0);
		frameDistance.set(low ? 16.0 : mid ? 32.0 : 48.0);
		noShadows.set(mid ? 1.0 : 0.0);
		noFire.set(low ? 1.0 : 0.0);
		noWeather.set(low ? 1.0 : 0.0);
		noBob.set(low ? 1.0 : 0.0);
		noCracks.set(low ? 1.0 : 0.0);
		setEnabled(true);
	}

	private static void openScreen(net.minecraft.client.gui.screen.Screen screen) {
		MinecraftClient.getInstance().setScreen(screen);
	}

	public void clearCaches() {
		wallCache.clear();
	}

	@Override
	public void onDisable() {
		com.flyvisual.util.VisualGovernor.reset();
		restoreShadows();
		restoreBob();
		wallCache.clear();
		boolean hadPixels = pixelApplied != 0;
		pixelApplied = 0;
		if (hadPixels) {
			GreenGrassPack.reload();
		}
	}

	private void restoreBob() {
		if (!bobSaved) return;
		bobSaved = false;
		MinecraftClient client = mc();
		if (client != null && client.options != null) {
			client.options.getBobView().setValue(prevBob);
		}
	}

	private void restoreShadows() {
		if (!shadowsSaved) return;
		shadowsSaved = false;
		MinecraftClient client = mc();
		if (client != null && client.options != null) {
			client.options.getEntityShadows().setValue(prevShadows);
		}
	}
}
