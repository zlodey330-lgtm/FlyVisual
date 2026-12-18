package com.flyvisual.arcade;

import com.flyvisual.module.ModuleManager;
import com.flyvisual.module.impl.EmoteModule;
import com.flyvisual.util.AuraFx;
import com.flyvisual.util.CosmeticAnchor;
import com.flyvisual.util.Draw3d;
import com.flyvisual.util.EmoteFx;
import com.flyvisual.util.EmotePoses;
import com.flyvisual.util.ExclusiveModels;
import com.flyvisual.util.VoxelPart;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;

/**
 * Отрисовка купленной косметики и эффектов эксклюзивных эмоций в мире: только на тебе и только в третьем лице.
 * Предметы повторяют движение тела во время эмоции (подъём, вращение, наклон, поворот головы).
 */
public final class ShopRender {
	private static final Draw3d SOLID = new Draw3d(false);
	private static final Draw3d ADD = new Draw3d(true, true);
	/** Номер первой ауры в списке предметов. */
	public static final int AURA_FIRST = 14;
	private static boolean failed;
	private static boolean inited;

	private ShopRender() {
	}

	public static void init() {
		if (inited) return;
		inited = true;
		WorldRenderEvents.AFTER_ENTITIES.register(com.flyvisual.util.Guard.afterEntities("ShopRender", ShopRender::render));
	}

	/** Номер выбранного предмета в слоте («head» или «back») или -1. */
	public static int chosen(String slot) {
		String id = ArcadeStore.get().chosen.get(slot);
		if (id == null || !ArcadeStore.owns(id)) return -1;
		for (int i = 0; i < ExclusiveModels.IDS.length; i++) {
			if (ExclusiveModels.IDS[i].equals(id)) return ExclusiveModels.slotKey(i).equals(slot) ? i : -1;
		}
		return -1;
	}

	private static void render(WorldRenderContext context) {
		if (failed) return;
		try {
			draw(context);
		} catch (Throwable t) {
			try {
				SOLID.flush();
				ADD.flush();
			} catch (Throwable ignored) {
			}
			failed = true;
		}
	}

	private static void draw(WorldRenderContext context) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity player = mc.player;
		MatrixStack ms = context.matrixStack();
		if (player == null || context.world() == null || ms == null) return;
		if (mc.options.getPerspective().isFirstPerson() || player.isSpectator()) return;
		if (player.isFallFlying() || player.isSwimming() || player.isCrawling() || player.isSleeping()) return;

		int head = chosen("head");
		int back = chosen("back");
		int aura = chosen("aura");
		EmoteModule em = ModuleManager.emotes();
		boolean prem = em != null && em.premiumActive();
		if (head < 0 && back < 0 && aura < 0 && !prem) return;

		float td = context.tickDelta();
		Vec3d pp = player.getLerpedPos(td);
		float bodyYaw = MathHelper.lerpAngleDegrees(td, player.prevBodyYaw, player.bodyYaw);
		boolean sneak = CosmeticAnchor.crouching(player);
		BlockPos bp = BlockPos.ofFloored(pp.x, pp.y + 1.1, pp.z);
		int sky = context.world().getLightLevel(LightType.SKY, bp);
		int blk = context.world().getLightLevel(LightType.BLOCK, bp);
		float level = Math.max(blk, sky * context.world().getSkyBrightness(1.0f)) / 15.0f;
		float light = 0.5f + 0.5f * Math.max(0.0f, Math.min(1.0f, level));
		Vec3d cam = context.camera().getPos();

		int ek = prem ? em.current() - EmoteModule.PREMIUM : -1;
		float et = prem ? em.premiumTime() : 0.0f;
		float ef = prem ? em.premiumStrength() : 0.0f;

		ms.push();
		ms.translate(pp.x - cam.x, pp.y - cam.y, pp.z - cam.z);
		ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
		if (head >= 0) item(ms, SOLID, head, sneak, light, ek, et, ef);
		if (back >= 0) item(ms, SOLID, back, sneak, light, ek, et, ef);
		SOLID.flush();
		ms.pop();

		if (aura >= 0) {
			ms.push();
			ms.translate(pp.x - cam.x, pp.y - cam.y, pp.z - cam.z);
			float at = (float) ((System.nanoTime() / 1_000_000L) % 600_000L) / 1000.0f;
			AuraFx.draw(aura - AURA_FIRST, ms, ADD, at, sneak ? 0.7f : 1.0f);
			ms.pop();
			ADD.flush();
		}

		if (prem && ef > 0.01f) {
			ms.push();
			ms.translate(pp.x - cam.x, pp.y - cam.y, pp.z - cam.z);
			EmoteFx.draw(ek, ms, ADD, SOLID, et, ef, bodyYaw);
			ms.pop();
			ADD.flush();
			SOLID.flush();
		}
	}

	/**
	 * Рисует предмет в системе «ноги игрока, перёд в +Z». ek — номер эмоции (-1 нет), t — её время, f — сила.
	 * Тот же код вызывают карточки магазина.
	 */
	public static void item(MatrixStack ms, Draw3d d, int item, boolean sneak, float light, int ek, float t, float f) {
		VoxelPart part = ExclusiveModels.get(item);
		if (part == null) return;
		ms.push();
		float[] p = null;
		if (ek >= 0 && f > 0.001f) {
			EmoteModule.rootTransform(ms, ek, t, f);
			p = new float[18];
			EmotePoses.sample(ek, t, p, new float[4]);
		}
		if (ExclusiveModels.isHead(item)) {
			float hc = sneak ? CosmeticAnchor.HEAD_SNEAK : CosmeticAnchor.HEAD_STAND;
			float neck = hc - 0.2344f;
			ms.translate(0.0f, neck, 0.0f);
			if (p != null) {
				ms.multiply(RotationAxis.POSITIVE_Y.rotation(-p[1] * f));
				ms.multiply(RotationAxis.POSITIVE_X.rotation(p[0] * f));
			}
			ms.translate(0.0f, hc - neck + 0.26f, 0.0f);
		} else {
			CosmeticAnchor.body(ms, sneak);
			if (item == 5) {
				ms.translate(0.02f, -0.06f, -0.1f);
				ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-24.0f));
			} else if (item == 10) {
				ms.translate(0.0f, 0.02f, -0.07f);
				ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(38.0f));
			}
		}
		part.draw(ms, d, light, 1.0f);
		ms.pop();
	}
}
