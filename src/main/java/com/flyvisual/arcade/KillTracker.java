package com.flyvisual.arcade;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterials;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Считает убийства игроков для квестов. Игрок бьёт цель: запоминаем её и броню в момент удара.
 * Если в течение нескольких секунд цель умерла, а мы были последними, кто её бил, это убийство.
 * Защита: тот же ник повторно не засчитывается 30 минут, учитываются только настоящие игроки из списка игроков.
 */
public final class KillTracker {
	private static final long WINDOW_MS = 6_000L;
	public static final long COOLDOWN_MS = 30L * 60L * 1000L;

	private static final class Hit {
		String name;
		boolean netherite;
		long time;
	}

	private static final Map<UUID, Hit> HITS = new HashMap<>();
	private static boolean inited;

	private KillTracker() {
	}

	public static void init() {
		if (inited) return;
		inited = true;
		AttackEntityCallback.EVENT.register(com.flyvisual.util.Guard.attack("KillTracker", (player, world, hand, entity, hit) -> {
			try {
				if (world.isClient && entity instanceof PlayerEntity target && target != player && player == MinecraftClient.getInstance().player) {
					Hit h = HITS.computeIfAbsent(target.getUuid(), k -> new Hit());
					h.name = target.getGameProfile().getName();
					h.netherite = fullNetherite(target);
					h.time = System.currentTimeMillis();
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
				com.flyvisual.util.Guard.report("KillTracker.tick", t);
			}
		});
	}

	/** Все четыре предмета брони из незерита (частичный набор или другая броня не считаются). */
	public static boolean fullNetherite(PlayerEntity p) {
		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		for (EquipmentSlot s : slots) {
			ItemStack st = p.getEquippedStack(s);
			if (st.isEmpty() || !(st.getItem() instanceof ArmorItem ai) || ai.getMaterial() != ArmorMaterials.NETHERITE) return false;
		}
		return true;
	}

	private static boolean realPlayer(MinecraftClient mc, UUID id) {
		if (mc.getNetworkHandler() == null || mc.getNetworkHandler().getPlayerListEntry(id) == null) return false;
		int v = id.version();
		return v == 4 || v == 3;
	}

	private static void tick(MinecraftClient mc) {
		if (HITS.isEmpty()) return;
		ClientPlayerEntity me = mc.player;
		if (me == null || mc.world == null) {
			HITS.clear();
			return;
		}
		long now = System.currentTimeMillis();
		Iterator<Map.Entry<UUID, Hit>> it = HITS.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, Hit> e = it.next();
			Hit h = e.getValue();
			if (now - h.time > WINDOW_MS) {
				it.remove();
				continue;
			}
			PlayerEntity t = mc.world.getPlayerByUuid(e.getKey());
			if (t == null) continue;
			boolean dead = !t.isAlive() || t.getHealth() <= 0.0f || t.deathTime > 0;
			if (!dead) {
				// Броню обновляем, пока цель жива: перед смертью она может сломаться
				if (fullNetherite(t)) h.netherite = true;
				continue;
			}
			it.remove();
			if (!realPlayer(mc, e.getKey())) continue;
			register(h.name, h.netherite, now);
		}
	}

	private static synchronized void register(String name, boolean netherite, long now) {
		if (name == null) return;
		String key = name.toLowerCase(Locale.ROOT);
		ArcadeStore.Data d = ArcadeStore.get();
		Long last = d.killSeen.get(key);
		if (last != null && now - last < COOLDOWN_MS && now >= last) return;
		d.killSeen.put(key, now);
		// Старые записи не копим: храним только те, что ещё действуют
		d.killSeen.values().removeIf(v -> now - v > COOLDOWN_MS || v > now);
		QuestStore.onKill(netherite);
	}
}
