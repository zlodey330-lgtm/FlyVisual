package com.flyvisual.arcade;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.ElderGuardianEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Следит за действиями игрока для квестов: время в игре, пройденные блоки, плавание, полёт на элитрах,
 * измерения и биомы, глубина и высота, ночь и дождь, убийства мобов и боссов.
 * Всё считается на клиенте раз в тик очень дешёвыми проверками; тяжёлые (биом) делаются раз в секунду.
 * Телепортации и резкие скачки позиции не засчитываются как пройденный путь.
 */
public final class QuestTracker {
	private static final long WINDOW_MS = 8_000L;

	private static final class Hit {
		boolean boss;
		int kind;
		long time;
	}

	private static final Map<Integer, Hit> HITS = new HashMap<>();
	private static boolean inited;
	private static double lx, ly, lz;
	private static boolean hasLast;
	private static World lastWorld;
	private static final Map<String, Double> FRAC = new HashMap<>();
	private static int tick;
	private static long playMs;
	private static long lastNs;
	private static String lastBiome = "";
	private static long lastSave;

	private QuestTracker() {
	}

	public static void init() {
		if (inited) return;
		inited = true;
		AttackEntityCallback.EVENT.register(com.flyvisual.util.Guard.attack("QuestTracker", (player, world, hand, entity, hit) -> {
			try {
				if (world.isClient && entity instanceof LivingEntity && !(entity instanceof PlayerEntity) && player == MinecraftClient.getInstance().player) {
					Hit h = HITS.computeIfAbsent(entity.getId(), k -> new Hit());
					h.time = System.currentTimeMillis();
					if (entity instanceof EnderDragonEntity) h.kind = 1;
					else if (entity instanceof WitherEntity) h.kind = 2;
					else if (entity instanceof WardenEntity) h.kind = 3;
					else if (entity instanceof ElderGuardianEntity) h.kind = 4;
					h.boss = h.kind != 0;
				}
			} catch (Throwable ignored) {
			}
			return ActionResult.PASS;
		}));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			try {
				tick(mc);
			} catch (Throwable t) {
				HITS.clear();
				hasLast = false;
				com.flyvisual.util.Guard.report("QuestTracker.tick", t);
			}
		});
	}

	/** Накапливает дробные значения и переносит целую часть в счётчик квестов. */
	private static void acc(String key, double v) {
		if (v <= 0.0) return;
		double t = FRAC.getOrDefault(key, 0.0) + v;
		int whole = (int) t;
		if (whole > 0) {
			QuestStore.add(key, whole);
			t -= whole;
		}
		FRAC.put(key, t);
	}

	private static void tick(MinecraftClient mc) {
		ClientPlayerEntity p = mc.player;
		if (p == null || mc.world == null) {
			hasLast = false;
			lastNs = 0L;
			HITS.clear();
			return;
		}
		long nowNs = System.nanoTime();
		if (lastNs != 0L) {
			long dt = (nowNs - lastNs) / 1_000_000L;
			if (dt > 0 && dt < 2000L) playMs += dt;
		}
		lastNs = nowNs;
		if (playMs >= 60_000L) {
			QuestStore.add("play_m", (int) (playMs / 60_000L));
			playMs %= 60_000L;
		}
		tick++;
		World w = mc.world;
		boolean nether = w.getRegistryKey() == World.NETHER;
		boolean end = w.getRegistryKey() == World.END;
		boolean over = w.getRegistryKey() == World.OVERWORLD;

		// путь: только горизонталь и только без скачков
		double x = p.getX(), y = p.getY(), z = p.getZ();
		if (hasLast && lastWorld == w) {
			double dx = x - lx, dz = z - lz;
			double dist = Math.sqrt(dx * dx + dz * dz);
			if (dist < 6.0 && dist > 0.0005) {
				Entity veh = p.getVehicle();
				if (p.isFallFlying()) {
					acc("fly_m", Math.sqrt(dist * dist + (y - ly) * (y - ly)));
				} else if (veh != null) {
					if (veh instanceof BoatEntity) acc("boat_m", dist);
					else acc("ride_m", dist);
				} else if (p.isSwimming() || (p.isTouchingWater() && !p.isOnGround())) {
					acc("swim_m", dist);
				} else if (p.isOnGround() && !p.isClimbing()) {
					acc("walk_m", dist);
					if (p.isSprinting()) acc("sprint_m", dist);
					if (nether) acc("nether_m", dist);
				}
			}
		}
		lx = x;
		ly = y;
		lz = z;
		lastWorld = w;
		hasLast = true;

		if (tick % 20 == 0) second(mc, p, w, over, nether, end);
		if (!HITS.isEmpty() && tick % 2 == 0) mobs(mc, w);
		if (tick % 600 == 0) {
			long now = System.currentTimeMillis();
			if (now - lastSave > 20_000L) {
				lastSave = now;
				ArcadeStore.save();
			}
		}
	}

	private static void second(MinecraftClient mc, ClientPlayerEntity p, World w, boolean over, boolean nether, boolean end) {
		if (nether) QuestStore.setMax("dim_nether", 1);
		if (end) QuestStore.setMax("dim_end", 1);
		QuestStore.setMax("xp_level_max", p.experienceLevel);
		BlockPos bp = p.getBlockPos();
		if (over) {
			QuestStore.setMax("depth_max", Math.max(0, -bp.getY()));
			QuestStore.setMax("height_max", Math.max(0, bp.getY()));
			long tod = w.getTimeOfDay() % 24000L;
			boolean sky = w.isSkyVisible(bp.up());
			if (tod >= 13000L && tod < 23000L) QuestStore.add("night_s", 1);
			if (w.isRaining() && sky && !p.isTouchingWater()) QuestStore.add("rain_s", 1);
		}
		String name = w.getBiome(bp).getKey().map(k -> k.getValue().toString()).orElse("");
		if (!name.isEmpty() && !name.equals(lastBiome)) {
			if (!lastBiome.isEmpty()) QuestStore.add("biome_visits", 1);
			lastBiome = name;
			ArcadeStore.Data dt = ArcadeStore.get();
			if (dt.biomes.size() < 300 && !dt.biomes.contains(name)) dt.biomes.add(name);
		}
	}

	private static void mobs(MinecraftClient mc, World w) {
		long now = System.currentTimeMillis();
		Iterator<Map.Entry<Integer, Hit>> it = HITS.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Integer, Hit> e = it.next();
			Hit h = e.getValue();
			if (now - h.time > WINDOW_MS) {
				it.remove();
				continue;
			}
			Entity ent = w.getEntityById(e.getKey());
			if (!(ent instanceof LivingEntity le)) {
				continue;
			}
			boolean dead = !le.isAlive() || le.getHealth() <= 0.0f || le.deathTime > 0;
			if (!dead) continue;
			it.remove();
			QuestStore.add("mobs", 1);
			if (h.boss) {
				QuestStore.add("bosses", 1);
				if (h.kind == 1) QuestStore.add("dragon", 1);
				else if (h.kind == 2) QuestStore.add("wither", 1);
				else if (h.kind == 3) QuestStore.add("warden", 1);
			}
		}
	}
}
