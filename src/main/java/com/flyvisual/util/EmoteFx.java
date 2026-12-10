package com.flyvisual.util;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

/**
 * Световые эффекты и реквизит эксклюзивных эмоций (лепестки, кольца, лучи, гитара, ноты).
 * Рисуется в системе координат с началом у ног игрока; один и тот же код работает в мире и в карточке магазина.
 * add: свечения (аддитивные), solid: плотные предметы. Вызывающий сам сбрасывает оба буфера.
 */
public final class EmoteFx {
	private EmoteFx() {
	}

	private static final float TAU = (float) (Math.PI * 2.0);

	private static void glow(Draw3d d, Matrix4f m, float x, float y, float z, float s, float r, float g, float b, float a) {
		if (a <= 0.01f) return;
		d.cube(m, x - s, y - s, z - s, x + s, y + s, z + s, r, g, b, Math.min(1.0f, a));
	}

	private static void ring(Draw3d d, Matrix4f m, float y, float radius, int n, float size, float rot, float r, float g, float b, float a) {
		if (a <= 0.01f) return;
		for (int i = 0; i < n; i++) {
			float ang = rot + i * TAU / n;
			glow(d, m, (float) Math.cos(ang) * radius, y, (float) Math.sin(ang) * radius, size, r, g, b, a);
		}
	}

	/**
	 * @param k        номер эмоции 0..2
	 * @param t        время с начала эмоции (с учётом скорости)
	 * @param strength плавный вход и выход 0..1
	 * @param yawDeg   поворот корпуса игрока в мире (в карточке 0)
	 */
	public static void draw(int k, MatrixStack ms, Draw3d add, Draw3d solid, float t, float strength, float yawDeg) {
		if (strength <= 0.01f) return;
		ms.push();
		ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yawDeg));
		float[] p = new float[18];
		float[] root = new float[4];
		EmotePoses.sample(k, t, p, root);
		switch (k) {
			case 0 -> pirouette(ms, add, t, strength, root);
			case 1 -> hero(ms, add, t, strength, root);
			default -> rock(ms, add, solid, t, strength, root);
		}
		ms.pop();
	}

	private static void pirouette(MatrixStack ms, Draw3d add, float t, float st, float[] root) {
		Matrix4f m = ms.peek().getPositionMatrix();
		float spin = EmotePoses.pirouetteSpin(t);
		float rise = 0.15f + 0.85f * EmotePoses.sm((t - 0.6f) / 1.0f);
		// Лепестки поднимаются спиралью и тают
		for (int i = 0; i < 26; i++) {
			float life = (t * 0.42f + i / 26.0f) % 1.0f;
			float ang = spin * 0.55f + i * 2.39996f + life * 3.2f;
			float rad = 0.62f + 0.14f * (float) Math.sin(i * 1.3f + t * 2.0f) + life * 0.15f;
			float y = 0.08f + life * 2.2f;
			float a = (float) Math.sin(Math.PI * life) * 0.9f * st * rise;
			float s = 0.03f + 0.03f * (1.0f - life);
			float mixW = life;
			glow(add, m, (float) Math.cos(ang) * rad, y, (float) Math.sin(ang) * rad, s, 1.0f, 0.62f + 0.38f * mixW, 0.82f + 0.18f * mixW, a);
		}
		// Кольца на сцене под ногами
		float pulse = 0.5f + 0.5f * (float) Math.sin(t * 3.0f);
		ring(add, m, 0.02f, 0.95f + 0.05f * pulse, 44, 0.022f, spin * 0.4f, 1.0f, 0.86f, 0.46f, 0.75f * st);
		ring(add, m, 0.02f, 1.3f, 56, 0.016f, -spin * 0.3f, 0.78f, 0.66f, 1.0f, 0.5f * st);
		// Блёстки у пола
		for (int i = 0; i < 10; i++) {
			float tw = (float) Math.sin(t * 6.0f + i * 1.9f);
			float ang = i * 0.628f + t * 0.8f;
			glow(add, m, (float) Math.cos(ang) * 1.1f, 0.05f, (float) Math.sin(ang) * 1.1f, 0.018f + 0.01f * tw, 1.0f, 1.0f, 1.0f, 0.6f * Math.max(0.0f, tw) * st);
		}
	}

	private static void hero(MatrixStack ms, Draw3d add, float t, float st, float[] root) {
		Matrix4f m = ms.peek().getPositionMatrix();
		float fl = root[2] / 1.25f;
		// Ударные волны при взлёте
		for (int j = 0; j < 3; j++) {
			float u = t * 0.8f - j * 0.3f;
			if (u > 0.0f && u < 1.0f) {
				float a = (1.0f - u) * (1.0f - u) * 0.85f * st;
				ring(add, m, 0.03f, 0.3f + u * 3.4f, 60, 0.03f, j, 0.55f, 0.85f, 1.0f, a);
			}
		}
		if (fl > 0.03f) {
			float cy = root[1] + 0.85f;
			// Полосы ветра позади
			for (int i = 0; i < 12; i++) {
				float ang = i * TAU / 12.0f + 0.4f;
				float r = 0.38f + 0.22f * (float) Math.sin(i * 2.1f);
				float u = (t * 2.6f + i * 0.37f) % 1.0f;
				float z = -0.4f - u * 2.4f;
				float x = (float) Math.cos(ang) * r;
				float y = cy + (float) Math.sin(ang) * r * 0.7f;
				float a = (float) Math.sin(Math.PI * u) * 0.7f * fl * st;
				add.cube(m, x - 0.012f, y - 0.012f, z, x + 0.012f, y + 0.012f, z + 0.55f, 0.7f, 0.92f, 1.0f, a);
			}
			// Золотая аура вокруг тела
			for (int i = 0; i < 12; i++) {
				float ang = t * 2.4f + i * TAU / 12.0f;
				float y = cy + 0.1f * (float) Math.sin(t * 3.0f + i);
				glow(add, m, (float) Math.cos(ang) * 0.75f, y + (float) Math.sin(ang) * 0.3f, (float) Math.sin(ang) * 0.35f + 0.2f, 0.028f, 1.0f, 0.82f, 0.35f, 0.65f * fl * st);
			}
			// Свечение перед вытянутой рукой
			float pulse = 0.5f + 0.5f * (float) Math.sin(t * 7.0f);
			glow(add, m, -0.17f, cy + 0.16f, 0.95f, 0.07f + 0.02f * pulse, 1.0f, 0.95f, 0.7f, 0.85f * fl * st);
			glow(add, m, -0.17f, cy + 0.16f, 0.95f, 0.13f, 1.0f, 0.75f, 0.3f, 0.25f * fl * st);
		}
	}

	private static void rock(MatrixStack ms, Draw3d add, Draw3d solid, float t, float st, float[] root) {
		Matrix4f m = ms.peek().getPositionMatrix();
		float beat = (t * 2.0f) % 1.0f;
		int phase = (int) Math.floor(t * 2.0f);
		float[] c1 = {1.0f, 0.25f, 0.75f};
		float[] c2 = {0.25f, 0.85f, 1.0f};
		float[] cc = phase % 2 == 0 ? c1 : c2;
		// Луч прожектора и пульсирующие кольца в такт
		float pulse = 1.0f - beat;
		add.beam(m, 0.0f, 0.0f, 0.0f, 0.5f + 0.1f * pulse, 4.2f, cc[0], cc[1], cc[2], (0.28f + 0.14f * pulse) * st, 0.0f);
		add.beam(m, 0.0f, 0.0f, 0.0f, 0.28f, 4.2f, 1.0f, 1.0f, 1.0f, 0.18f * st, 0.0f);
		ring(add, m, 0.02f, 0.45f + beat * 1.5f, 54, 0.026f, 0.0f, cc[0], cc[1], cc[2], (1.0f - beat) * 0.8f * st);
		ring(add, m, 0.02f, 0.9f, 40, 0.014f, t * 0.6f, 1.0f, 1.0f, 1.0f, 0.3f * st);
		// Ноты поднимаются от гитары
		for (int i = 0; i < 6; i++) {
			float life = (t * 0.55f + i / 6.0f) % 1.0f;
			float x = -0.3f + 0.65f * (float) Math.sin(i * 1.7f + life * 3.0f);
			float y = 1.0f + life * 1.7f;
			float z = 0.45f + 0.25f * (float) Math.cos(i * 2.3f);
			float a = (float) Math.sin(Math.PI * life) * 0.95f * st;
			float[] nc = (i % 3 == 0) ? c1 : ((i % 3 == 1) ? c2 : new float[]{1.0f, 0.9f, 0.4f});
			glow(add, m, x, y, z, 0.05f, nc[0], nc[1], nc[2], a);
			add.cube(m, x + 0.04f, y, z - 0.014f, x + 0.065f, y + 0.22f, z + 0.014f, nc[0], nc[1], nc[2], a);
			add.cube(m, x + 0.04f, y + 0.17f, z - 0.014f, x + 0.14f, y + 0.22f, z + 0.014f, nc[0], nc[1], nc[2], a);
		}
		// Гитара перед корпусом (появляется и пропадает вместе с эмоцией)
		float sc = EmotePoses.sm(st * 1.4f);
		if (sc <= 0.02f) return;
		ms.push();
		ms.translate(0.0f, root[1] + 0.82f, 0.0f);
		ms.multiply(RotationAxis.POSITIVE_X.rotation(root[2]));
		ms.translate(-0.12f, 0.0f, 0.3f);
		ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(34.0f));
		ms.scale(sc, sc, sc);
		Matrix4f g = ms.peek().getPositionMatrix();
		solid.cube(g, -0.2f, -0.2f, -0.04f, 0.12f, 0.2f, 0.04f, 0.82f, 0.1f, 0.17f, 1.0f);
		solid.cube(g, 0.02f, -0.14f, -0.04f, 0.22f, 0.14f, 0.04f, 0.9f, 0.14f, 0.2f, 1.0f);
		solid.cube(g, -0.14f, -0.14f, 0.04f, 0.06f, 0.0f, 0.052f, 0.08f, 0.08f, 0.1f, 1.0f);
		solid.cube(g, -0.12f, 0.06f, 0.04f, -0.02f, 0.1f, 0.05f, 0.85f, 0.85f, 0.88f, 1.0f);
		solid.cube(g, 0.2f, -0.032f, -0.032f, 0.82f, 0.032f, 0.032f, 0.42f, 0.26f, 0.13f, 1.0f);
		solid.cube(g, 0.82f, -0.055f, -0.045f, 0.98f, 0.055f, 0.045f, 0.12f, 0.1f, 0.1f, 1.0f);
		for (int i = 0; i < 3; i++) {
			solid.cube(g, 0.3f + i * 0.17f, -0.034f, 0.03f, 0.31f + i * 0.17f, 0.034f, 0.036f, 0.9f, 0.85f, 0.6f, 1.0f);
		}
		ms.pop();
		ms.push();
		ms.translate(0.0f, root[1] + 0.82f, 0.0f);
		ms.multiply(RotationAxis.POSITIVE_X.rotation(root[2]));
		ms.translate(-0.12f, 0.0f, 0.3f);
		ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(34.0f));
		ms.scale(sc, sc, sc);
		Matrix4f g2 = ms.peek().getPositionMatrix();
		float vib = 0.006f * (float) Math.sin(t * 60.0f);
		for (int i = 0; i < 3; i++) {
			float zz = 0.038f + i * 0.0f;
			add.cube(g2, -0.08f, -0.02f + i * 0.02f + vib, zz, 0.9f, -0.016f + i * 0.02f + vib, zz + 0.004f, 1.0f, 0.95f, 0.8f, 0.5f * st);
		}
		ms.pop();
	}
}
