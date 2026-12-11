package com.flyvisual.module.impl;

import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.flyvisual.util.Draw3d;
import com.flyvisual.util.MarioScreen;
import com.flyvisual.util.MaskModels;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;

/**
 * Маска на лице. Видна только тебе и только в третьем лице.
 * Масштаб: лицевая часть растёт и уменьшается вокруг точки на плоскости лица, поэтому
 * всегда стоит ровно на лице, а ремешок остаётся настоящего размера и держит маску на голове.
 */
public class MaskModule extends Module {
	private final DoubleSetting kind = addChoice("Mask", 0, MaskModels.NAMES);
	private final DoubleSetting size = addSetting("Mask size", 1.0, 0.7, 1.4, 0.05);

	private final Draw3d solid = new Draw3d(false);
	private final MarioScreen mario = new MarioScreen();
	private float sway;
	private float swayVel;
	private double lastYaw;

	public static MaskModule INSTANCE;

	public MaskModule() {
		super("Mask", "A mask on your face");
		INSTANCE = this;
		WorldRenderEvents.AFTER_ENTITIES.register(com.flyvisual.util.Guard.afterEntities("MaskModule", this::render));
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
		EntityPose pose = player.getPose();
		if (pose != EntityPose.STANDING && pose != EntityPose.CROUCHING) return;

		float td = context.tickDelta();
		Vec3d pp = player.getLerpedPos(td);
		double eye = player.getEyeHeight(pose);
		float headYaw = MathHelper.lerpAngleDegrees(td, player.prevHeadYaw, player.headYaw);
		float pitch = MathHelper.lerp(td, player.prevPitch, player.getPitch());
		double vx = player.getX() - player.prevX;
		double vz = player.getZ() - player.prevZ;
		double hs = Math.sqrt(vx * vx + vz * vz);

		BlockPos bp = BlockPos.ofFloored(pp.x, pp.y + eye, pp.z);
		int sky = context.world().getLightLevel(LightType.SKY, bp);
		int blk = context.world().getLightLevel(LightType.BLOCK, bp);
		float level = Math.max(blk, sky * context.world().getSkyBrightness(1.0f)) / 15.0f;
		float light = 0.5f + 0.5f * Math.max(0.0f, Math.min(1.0f, level));

		int index = kind.getInt();
		MaskModels.Mask mask = MaskModels.get(index);
		float s = Math.max(size.getFloat(), mask.minScale);
		// Шлем толще головы: отодвигаем маску вперёд и немного расширяем ремешок
		boolean helmet = !player.getEquippedStack(EquipmentSlot.HEAD).isEmpty();
		float push = helmet ? 0.032f : 0.0f;
		float bandScale = helmet ? 1.1f : 1.0f;

		// Покачивание пера: зависит от скорости и поворота головы
		double yawDelta = MathHelper.wrapDegrees(headYaw - lastYaw);
		lastYaw = headYaw;
		float target = (float) (-yawDelta * 0.6 + hs * 40.0) * 0.5f;
		swayVel += (target - sway) * 0.2f;
		swayVel *= 0.8f;
		sway += swayVel;
		sway = MathHelper.clamp(sway, -25.0f, 25.0f);
		float time = (System.nanoTime() / 1.0e9f);

		Vec3d cam = context.camera().getPos();
		matrices.push();
		matrices.translate(pp.x - cam.x, pp.y + com.flyvisual.util.CosmeticAnchor.headCenter(player, eye) - 0.09 - cam.y, pp.z - cam.z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-headYaw));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));

		// Ремешок
		if (mask.band != null) {
			matrices.push();
			matrices.scale(bandScale, 1.0f, bandScale);
			mask.band.draw(matrices, solid, light, 1.0f);
			matrices.pop();
		}

		// Лицевая часть: масштаб вокруг точки на плоскости лица
		matrices.push();
		matrices.translate(0.0, -0.03, push);
		matrices.translate(0.0, MaskModels.PIVOT_Y, MaskModels.FACE);
		matrices.scale(s, s, s);
		matrices.translate(0.0, -MaskModels.PIVOT_Y, -MaskModels.FACE);
		mask.front.draw(matrices, solid, light, 1.0f);
		if (index == MaskModels.VISOR) {
			mario.update(player.isOnGround(), player.isSneaking(), player.isSprinting(), hs, player.getY());
			float pulse = 0.92f + 0.08f * MathHelper.sin(time * 3.0f);
			mario.draw(matrices.peek().getPositionMatrix(), solid, pulse);
		}
		if (mask.glow != null) {
			float pulse = 0.85f + 0.15f * MathHelper.sin(time * (index == MaskModels.CYBER ? 5.0f : 2.5f));
			mask.glow.draw(matrices, solid, pulse, 1.0f);
		}
		if (index == MaskModels.CYBER) {
			// бегущий огонёк по вентиляции
			float t = (time * 1.6f) % 1.0f;
			float yy = -0.2f + 0.12f * t;
			float[] c = {0.22f, 0.94f, 1.0f};
			var m = matrices.peek().getPositionMatrix();
			solid.vertex(m, -0.07f, yy, 0.3955f, c[0], c[1], c[2], 1.0f);
			solid.vertex(m, 0.07f, yy, 0.3955f, c[0], c[1], c[2], 1.0f);
			solid.vertex(m, 0.07f, yy + 0.008f, 0.3955f, c[0], c[1], c[2], 1.0f);
			solid.vertex(m, -0.07f, yy + 0.008f, 0.3955f, c[0], c[1], c[2], 1.0f);
			// сканирующий свет по стеклу
			float sx = -0.22f + 0.44f * (0.5f + 0.5f * MathHelper.sin(time * 1.8f));
			solid.vertex(m, sx - 0.012f, -0.04f, 0.3465f, c[0], c[1], c[2], 1.0f);
			solid.vertex(m, sx + 0.012f, -0.04f, 0.3465f, c[0], c[1], c[2], 1.0f);
			solid.vertex(m, sx + 0.012f, 0.04f, 0.3465f, c[0], c[1], c[2], 1.0f);
			solid.vertex(m, sx - 0.012f, 0.04f, 0.3465f, c[0], c[1], c[2], 1.0f);
		}
		if (mask.extra != null) {
			if (index == MaskModels.GOLD) {
				// Перо на виске качается; зеркальное на втором виске
				for (int side = -1; side <= 1; side += 2) {
					matrices.push();
					matrices.translate(side * mask.ex, mask.ey, mask.ez);
					matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (8.0f + sway) + MathHelper.sin(time * 1.7f + side) * 3.0f));
					matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-sway * 0.4f));
					if (side < 0) matrices.scale(-1.0f, 1.0f, 1.0f);
					mask.extra.draw(matrices, solid, light, 1.0f);
					matrices.pop();
				}
			} else if (index == MaskModels.ENDER) {
				// Осколки по орбите вокруг головы
				for (int i = 0; i < 3; i++) {
					float a = time * 1.3f + i * (float) (Math.PI * 2.0 / 3.0);
					matrices.push();
					matrices.translate(MathHelper.sin(a) * 0.46f, 0.42f + 0.05f * MathHelper.sin(time * 2.2f + i * 2.0f), MathHelper.cos(a) * 0.46f);
					matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time * 90.0f + i * 40.0f));
					matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(15.0f));
					mask.extra.draw(matrices, solid, 1.0f, 1.0f);
					matrices.pop();
				}
			}
		}
		matrices.pop();
		matrices.pop();
		solid.flush();
	}

	/** Превью для карточки: та же маска, ремешок, свечение и перья, что в игре. */
	public static void preview(MatrixStack matrices, Draw3d solid, int index, float time) {
		MaskModule me = INSTANCE;
		float size0 = me != null ? me.size.getFloat() : 1.0f;
		MaskModels.Mask mask = MaskModels.get(index);
		float s = Math.max(size0, mask.minScale);
		float sway = MathHelper.sin(time * 1.6f) * 8.0f;
		float light = 1.0f;
		matrices.push();
		matrices.translate(0.0, com.flyvisual.util.CosmeticAnchor.HEAD_STAND - 0.09, 0.0);
		if (mask.band != null) {
			mask.band.draw(matrices, solid, light, 1.0f);
		}
		matrices.push();
		matrices.translate(0.0, -0.03, 0.0);
		matrices.translate(0.0, MaskModels.PIVOT_Y, MaskModels.FACE);
		matrices.scale(s, s, s);
		matrices.translate(0.0, -MaskModels.PIVOT_Y, -MaskModels.FACE);
		mask.front.draw(matrices, solid, light, 1.0f);
		if (index == MaskModels.VISOR && me != null) {
			me.mario.update(true, false, false, 0.0, 0.0);
			float pulse = 0.92f + 0.08f * MathHelper.sin(time * 3.0f);
			me.mario.draw(matrices.peek().getPositionMatrix(), solid, pulse);
		}
		if (mask.glow != null) {
			float pulse = 0.85f + 0.15f * MathHelper.sin(time * (index == MaskModels.CYBER ? 5.0f : 2.5f));
			mask.glow.draw(matrices, solid, pulse, 1.0f);
		}
		if (index == MaskModels.CYBER) {
			float t = (time * 1.6f) % 1.0f;
			float yy = -0.2f + 0.12f * t;
			float[] c = {0.22f, 0.94f, 1.0f};
			var m = matrices.peek().getPositionMatrix();
			solid.vertex(m, -0.07f, yy, 0.3955f, c[0], c[1], c[2], 1.0f);
			solid.vertex(m, 0.07f, yy, 0.3955f, c[0], c[1], c[2], 1.0f);
			solid.vertex(m, 0.07f, yy + 0.008f, 0.3955f, c[0], c[1], c[2], 1.0f);
			solid.vertex(m, -0.07f, yy + 0.008f, 0.3955f, c[0], c[1], c[2], 1.0f);
			float sx = -0.22f + 0.44f * (0.5f + 0.5f * MathHelper.sin(time * 1.8f));
			solid.vertex(m, sx - 0.012f, -0.04f, 0.3465f, c[0], c[1], c[2], 1.0f);
			solid.vertex(m, sx + 0.012f, -0.04f, 0.3465f, c[0], c[1], c[2], 1.0f);
			solid.vertex(m, sx + 0.012f, 0.04f, 0.3465f, c[0], c[1], c[2], 1.0f);
			solid.vertex(m, sx - 0.012f, 0.04f, 0.3465f, c[0], c[1], c[2], 1.0f);
		}
		if (mask.extra != null) {
			if (index == MaskModels.GOLD) {
				for (int side = -1; side <= 1; side += 2) {
					matrices.push();
					matrices.translate(side * mask.ex, mask.ey, mask.ez);
					matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (8.0f + sway) + MathHelper.sin(time * 1.7f + side) * 3.0f));
					matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-sway * 0.4f));
					if (side < 0) matrices.scale(-1.0f, 1.0f, 1.0f);
					mask.extra.draw(matrices, solid, light, 1.0f);
					matrices.pop();
				}
			} else if (index == MaskModels.ENDER) {
				for (int i = 0; i < 3; i++) {
					float a = time * 1.3f + i * (float) (Math.PI * 2.0 / 3.0);
					matrices.push();
					matrices.translate(MathHelper.sin(a) * 0.46f, 0.42f + 0.05f * MathHelper.sin(time * 2.2f + i * 2.0f), MathHelper.cos(a) * 0.46f);
					matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time * 90.0f + i * 40.0f));
					matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(15.0f));
					mask.extra.draw(matrices, solid, 1.0f, 1.0f);
					matrices.pop();
				}
			}
		}
		matrices.pop();
		matrices.pop();
		solid.flush();
	}
}
