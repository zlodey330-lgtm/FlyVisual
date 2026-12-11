package com.flyvisual.module.impl;

import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.flyvisual.util.BackpackModels;
import com.flyvisual.util.CosmeticAnchor;
import com.flyvisual.util.Draw3d;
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

/** Рюкзак на спине. Виден только тебе и только в третьем лице; другие игроки его не видят. */
public class BackpackModule extends Module {
	private final DoubleSetting kind = addChoice("Backpack", 0, BackpackModels.NAMES);
	private final DoubleSetting size = addSetting("Backpack size", 1.0, 0.6, 1.5, 0.1);

	private final Draw3d solid = new Draw3d(false);
	private long lastNanos = System.nanoTime();
	private float lean;
	private float bounce;

	public static BackpackModule INSTANCE;

	public BackpackModule() {
		super("Backpack", "A backpack on your back");
		INSTANCE = this;
		WorldRenderEvents.AFTER_ENTITIES.register(com.flyvisual.util.Guard.afterEntities("BackpackModule", this::render));
	}

	private void render(WorldRenderContext context) {
		if (!isEnabled()) return;
		try {
			draw(context);
		} catch (Throwable t) {
			try {
				solid.flush();
			} catch (Throwable ignored) {
			}
			setEnabled(false);
		}
	}

	private void draw(WorldRenderContext context) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity player = mc.player;
		MatrixStack matrices = context.matrixStack();
		if (player == null || context.world() == null || matrices == null) return;
		if (mc.options.getPerspective().isFirstPerson() || player.isSpectator()) return;
		// Лёжа, в полёте на элитрах и в плавании тело повёрнуто: рюкзак там выглядел бы неверно
		if (player.isFallFlying() || player.isSwimming() || player.isCrawling() || player.isSleeping()) return;

		float td = context.tickDelta();
		Vec3d pp = player.getLerpedPos(td);
		float bodyYaw = MathHelper.lerpAngleDegrees(td, player.prevBodyYaw, player.bodyYaw);
		boolean sneak = CosmeticAnchor.crouching(player);

		BlockPos bp = BlockPos.ofFloored(pp.x, pp.y + 1.1, pp.z);
		int sky = context.world().getLightLevel(LightType.SKY, bp);
		int blk = context.world().getLightLevel(LightType.BLOCK, bp);
		float level = Math.max(blk, sky * context.world().getSkyBrightness(1.0f)) / 15.0f;
		float light = 0.5f + 0.5f * Math.max(0.0f, Math.min(1.0f, level));

		VoxelPart part = BackpackModels.get(kind.getInt());
		Vec3d cam = context.camera().getPos();

		// Лёгкая физика: рюкзак отклоняется назад при разгоне, подпрыгивает при прыжке и качается в такт шагам
		float dt = Math.min(0.1f, (System.nanoTime() - lastNanos) / 1.0e9f);
		lastNanos = System.nanoTime();
		Vec3d vel = player.getVelocity();
		float horiz = (float) Math.hypot(vel.x, vel.z);
		float limb = player.limbAnimator.getPos(td);
		float targetLean = Math.min(8.0f, horiz * 26.0f) + (player.isOnGround() ? 0.0f : -3.0f);
		float targetBounce = (float) MathHelper.clamp(vel.y * 0.12, -0.04, 0.05);
		lean += (targetLean - lean) * Math.min(1.0f, dt * 9.0f);
		bounce += (targetBounce - bounce) * Math.min(1.0f, dt * 12.0f);
		float step = (float) Math.sin(limb * 0.6662f) * Math.min(1.0f, horiz * 6.0f);

		matrices.push();
		matrices.translate(pp.x - cam.x, pp.y - cam.y, pp.z - cam.z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
		CosmeticAnchor.body(matrices, sneak);
		// Старые модели подогнаны под чуть более высокий центр груди
		matrices.translate(0.0, CosmeticAnchor.LEGACY_UP + bounce, 0.0);
		// Качание вокруг верхней лямки: отклонение назад и лёгкий крен в такт шагам
		matrices.translate(0.0, 0.3, 0.0);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-lean * 0.6f));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(step * 2.5f));
		matrices.translate(0.0, -0.3, 0.0);
		float s = size.getFloat();
		matrices.scale(s, s, s);
		part.draw(matrices, solid, light, 1.0f);
		matrices.pop();
		solid.flush();
	}

	/** Превью для карточки: та же модель и привязка к спине, что в игре. */
	public static void preview(MatrixStack ms, Draw3d d, int index, float time) {
		BackpackModule me = INSTANCE;
		float sz = me != null ? me.size.getFloat() : 1.0f;
		VoxelPart part = BackpackModels.get(index);
		float lean = 3.0f + 2.5f * (float) Math.sin(time * 2.0f);
		ms.push();
		CosmeticAnchor.body(ms, false);
		ms.translate(0.0, CosmeticAnchor.LEGACY_UP, 0.0);
		ms.translate(0.0, 0.3, 0.0);
		ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-lean * 0.6f));
		ms.translate(0.0, -0.3, 0.0);
		ms.scale(sz, sz, sz);
		part.draw(ms, d, 1.0f, 1.0f);
		ms.pop();
		d.flush();
	}
}
