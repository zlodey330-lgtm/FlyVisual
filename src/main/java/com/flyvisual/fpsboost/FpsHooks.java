package com.flyvisual.fpsboost;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Общие помощники для миксинов FPS Boost. */
public final class FpsHooks {
	/** true, пока рисуется далёкий моб: броня, предметы в руках и ник пропускаются. */
	public static boolean farNow;

	/** true, пока рисуется твой игрок во время эмоции: предметы в руках не показываются. */
	public static boolean hideItemsNow;

	/** true, пока рисуется существо, которое сейчас получает урон (для цвета удара на броне). */
	public static boolean hurtNow;

	private FpsHooks() {
	}

	public static boolean isFar(Entity entity) {
		if (MobConfig.on() && entity instanceof PlayerEntity player && FpsExtra.playerOutsideCap(player)) return true;
		if (!MobConfig.on() || !MobConfig.simplifyFar || !(entity instanceof LivingEntity) || entity instanceof PlayerEntity) return false;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc == null || mc.gameRenderer == null || mc.gameRenderer.getCamera() == null) return false;
		Vec3d cam = mc.gameRenderer.getCamera().getPos();
		double limit = MobConfig.simplifyDistance;
		return entity.squaredDistanceTo(cam) >= limit * limit;
	}
}
