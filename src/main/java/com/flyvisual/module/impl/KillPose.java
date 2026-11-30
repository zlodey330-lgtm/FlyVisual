package com.flyvisual.module.impl;

import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;

/**
 * Поза настоящей модели убитого в эффекте. Пока модуль рисует жертву, здесь лежат углы конечностей;
 * миксин BipedEntityModel накладывает их после обычной анимации. Порядок углов (радианы):
 * 0 голова вниз, 1 голова вбок, 2 правая рука вперёд (минус), 3 правая рука в сторону,
 * 4 левая рука вперёд, 5 левая рука в сторону, 6 правая нога назад, 7 правая нога в сторону, 8 левая нога назад, 9 левая нога в сторону.
 */
public final class KillPose {
	private static LivingEntity target;
	private static float[] pose;

	private KillPose() {
	}

	static void set(LivingEntity e, float[] p) {
		target = e;
		pose = p;
	}

	static void clear() {
		target = null;
		pose = null;
	}

	public static void apply(BipedEntityModel<?> m, LivingEntity e) {
		float[] p = pose;
		if (p == null || e == null || e != target) return;
		m.head.pitch = p[0];
		m.head.yaw = p[1];
		m.hat.copyTransform(m.head);
		m.rightArm.pitch = p[2];
		m.rightArm.roll = p[3];
		m.rightArm.yaw = 0.0f;
		m.leftArm.pitch = p[4];
		m.leftArm.roll = -p[5];
		m.leftArm.yaw = 0.0f;
		m.rightLeg.pitch = p[6];
		m.rightLeg.roll = p[7];
		m.rightLeg.yaw = 0.0f;
		m.leftLeg.pitch = p[8];
		m.leftLeg.roll = -p[9];
		m.leftLeg.yaw = 0.0f;
	}
}
