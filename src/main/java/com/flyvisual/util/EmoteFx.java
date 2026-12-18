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
			case 2 -> rock(ms, add, solid, t, strength, root);
			case 3 -> disco(ms, add, solid, t, strength);
			case 4 -> curtsy(ms, add, t, strength);
			case 5 -> victory(ms, add, t, strength);
			case 6 -> ninja(ms, add, solid, t, strength);
			case 7 -> wave(ms, add, t, strength);
			case 8 -> conductor(ms, add, solid, t, strength);
			case 9 -> tree(ms, add, t, strength);
			case 10 -> fencer(ms, add, solid, t, strength);
			default -> magician(ms, add, solid, t, strength);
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

	// ---------- Общие помощники для новых эмоций ----------

	private static float hash(int i, int salt) {
		float v = (float) Math.sin(i * 12.9898f + salt * 78.233f) * 43758.547f;
		return v - (float) Math.floor(v);
	}

	/** Радуга: оттенок 0..1 в цвет. */
	private static float[] hue(float h) {
		h = h - (float) Math.floor(h);
		float r = Math.max(0.0f, Math.min(1.0f, Math.abs(h * 6.0f - 3.0f) - 1.0f));
		float g = Math.max(0.0f, Math.min(1.0f, 2.0f - Math.abs(h * 6.0f - 2.0f)));
		float b = Math.max(0.0f, Math.min(1.0f, 2.0f - Math.abs(h * 6.0f - 4.0f)));
		return new float[]{0.35f + 0.65f * r, 0.35f + 0.65f * g, 0.35f + 0.65f * b};
	}

	/** Положение кисти (в системе тела игрока с учётом движения корпуса) и направление руки. out: x, y, z, dx, dy, dz. */
	private static void hand(int k, float t, boolean right, float[] out) {
		float[] p = new float[18];
		float[] root = new float[4];
		EmotePoses.sample(k, t, p, root);
		int o = right ? 6 : 9;
		float pitch = p[o], roll = p[o + 2];
		float dx = (float) (-Math.sin(roll) * Math.cos(pitch)) * (right ? 1.0f : -1.0f) * (right ? 1.0f : 1.0f);
		float dy = (float) (-Math.cos(roll) * Math.cos(pitch));
		float dz = (float) (-Math.sin(pitch));
		if (!right) dx = (float) (-Math.sin(roll) * Math.cos(pitch));
		float sx = right ? -0.3f : 0.3f;
		float x = sx + dx * 0.72f, y = 1.42f + dy * 0.72f, z = dz * 0.72f;
		// движение корпуса, как в EmoteModule.rootTransform
		float[] a = rootApply(root, x, y, z);
		float[] d = rootApply(new float[]{root[0], 0.0f, root[2], root[3]}, dx, dy + 0.75f, dz);
		out[0] = a[0];
		out[1] = a[1];
		out[2] = a[2];
		out[3] = d[0];
		out[4] = d[1] - 0.75f;
		out[5] = d[2];
	}

	private static float[] rootApply(float[] root, float x, float y, float z) {
		y -= 0.75f;
		float c = (float) Math.cos(root[3]), s = (float) Math.sin(root[3]);
		float x1 = x * c - y * s, y1 = x * s + y * c;
		x = x1;
		y = y1;
		c = (float) Math.cos(root[2]);
		s = (float) Math.sin(root[2]);
		float y2 = y * c - z * s, z2 = y * s + z * c;
		y = y2;
		z = z2;
		y += 0.75f;
		c = (float) Math.cos(root[0]);
		s = (float) Math.sin(root[0]);
		float x3 = x * c + z * s, z3 = -x * s + z * c;
		return new float[]{x3, y + root[1], z3};
	}

	/** Вспышка-кольцо от земли в момент t0 (приземление, удар). */
	private static void shock(Draw3d add, Matrix4f m, float t, float t0, float maxR, float r, float g, float b, float st) {
		float u = (t - t0) / 0.9f;
		if (u <= 0.0f || u >= 1.0f) return;
		ring(add, m, 0.03f, 0.2f + u * maxR, 48, 0.026f * (1.0f - u * 0.5f), t0, r, g, b, (1.0f - u) * (1.0f - u) * 0.8f * st);
	}

	/** Облачко пыли или дыма: растёт и тает. */
	private static void puff(Draw3d add, Matrix4f m, float t, float t0, float x, float z, float r, float g, float b, float st) {
		float u = (t - t0) / 1.1f;
		if (u <= 0.0f || u >= 1.0f) return;
		for (int i = 0; i < 9; i++) {
			float ang = i * 0.698f + hash(i, 3) * 0.6f;
			float rad = 0.15f + u * (0.55f + 0.3f * hash(i, 4));
			float y = 0.08f + u * 0.5f * hash(i, 5);
			glow(add, m, x + (float) Math.cos(ang) * rad, y, z + (float) Math.sin(ang) * rad, 0.07f + 0.08f * u, r, g, b, (1.0f - u) * 0.5f * st);
		}
	}

	// ---------- Диско ----------

	private static void disco(MatrixStack ms, Draw3d add, Draw3d solid, float t, float st) {
		Matrix4f m = ms.peek().getPositionMatrix();
		float beat = (t * 2.0f) % 1.0f;
		// Цветной танцпол 5 на 5 плиток
		for (int i = -2; i <= 2; i++) {
			for (int j = -2; j <= 2; j++) {
				float[] c = hue(0.12f * (i + j) + t * 0.25f);
				float on = 0.5f + 0.5f * (float) Math.sin(t * 6.0f + i * 1.3f + j * 0.9f);
				add.cube(m, i * 0.34f - 0.15f, 0.012f, j * 0.34f - 0.15f, i * 0.34f + 0.15f, 0.02f, j * 0.34f + 0.15f, c[0], c[1], c[2], (0.25f + 0.4f * on * (1.0f - beat * 0.4f)) * st);
			}
		}
		// Зеркальный шар над головой
		float by = 2.8f;
		float spin = t * 1.6f;
		for (int la = 0; la < 7; la++) {
			float lat = (la - 3) * 0.38f;
			int n = Math.max(4, (int) (10 * Math.cos(lat)));
			for (int lo = 0; lo < n; lo++) {
				float lon = spin + lo * TAU / n + la * 0.5f;
				float cx = (float) (Math.cos(lat) * Math.cos(lon)) * 0.22f;
				float cz = (float) (Math.cos(lat) * Math.sin(lon)) * 0.22f;
				float cy = (float) Math.sin(lat) * 0.22f;
				float tw = 0.75f + 0.25f * (float) Math.sin(t * 9.0f + la * 2.0f + lo);
				solid.cube(m, cx - 0.032f, by + cy - 0.032f, cz - 0.032f, cx + 0.032f, by + cy + 0.032f, cz + 0.032f, 0.78f * tw, 0.8f * tw, 0.86f * tw, st);
			}
		}
		solid.cube(m, -0.012f, by + 0.22f, -0.012f, 0.012f, by + 0.5f, 0.012f, 0.4f, 0.4f, 0.45f, st);
		// Лучи от шара к полу, пятна света бегут по кругу
		for (int i = 0; i < 6; i++) {
			float ang = t * 0.9f + i * TAU / 6.0f;
			float tx = (float) Math.cos(ang) * 1.5f, tz = (float) Math.sin(ang) * 1.5f;
			float[] c = hue(i / 6.0f + t * 0.2f);
			for (int s = 0; s < 12; s++) {
				float u = s / 11.0f;
				glow(add, m, tx * u, by + (0.03f - by) * u, tz * u, 0.014f + 0.01f * u, c[0], c[1], c[2], 0.35f * st);
			}
			glow(add, m, tx, 0.05f, tz, 0.07f, c[0], c[1], c[2], 0.55f * st);
		}
		ring(add, m, 0.03f, 0.8f + 0.1f * (1.0f - beat), 40, 0.02f, t, 1.0f, 1.0f, 1.0f, 0.35f * st);
	}

	// ---------- Королевский реверанс ----------

	private static void curtsy(MatrixStack ms, Draw3d add, float t, float st) {
		Matrix4f m = ms.peek().getPositionMatrix();
		float d = EmotePoses.sm((t - 0.4f) / 1.5f) * (1.0f - EmotePoses.sm((t - 3.6f) / 1.4f));
		// Лепестки роз падают сверху
		for (int i = 0; i < 30; i++) {
			float life = (t * 0.3f + hash(i, 1)) % 1.0f;
			float ang = hash(i, 2) * TAU + life * 2.0f;
			float rad = 0.35f + 0.8f * hash(i, 3);
			float y = 2.6f - life * 2.55f;
			float a = (float) Math.sin(Math.PI * life) * 0.85f * st;
			glow(add, m, (float) Math.cos(ang) * rad, y, (float) Math.sin(ang) * rad, 0.028f + 0.012f * hash(i, 4), 1.0f, 0.42f + 0.25f * hash(i, 5), 0.55f, a);
		}
		// Золотые искры вокруг юбки
		for (int i = 0; i < 14; i++) {
			float ang = t * 0.7f + i * TAU / 14.0f;
			float y = 0.35f + 0.5f * (0.5f + 0.5f * (float) Math.sin(t * 2.0f + i));
			glow(add, m, (float) Math.cos(ang) * 0.55f, y, (float) Math.sin(ang) * 0.55f, 0.02f, 1.0f, 0.85f, 0.4f, 0.7f * d * st);
		}
		ring(add, m, 0.02f, 0.7f, 44, 0.02f, t * 0.4f, 1.0f, 0.82f, 0.45f, 0.65f * st);
		ring(add, m, 0.02f, 0.95f * (0.8f + 0.2f * d), 52, 0.014f, -t * 0.3f, 1.0f, 0.6f, 0.75f, 0.45f * d * st);
	}

	// ---------- Победный клич ----------

	private static void victory(MatrixStack ms, Draw3d add, float t, float st) {
		Matrix4f m = ms.peek().getPositionMatrix();
		float[] waves = {0.6f, 1.7f, 2.9f, 4.0f};
		float[] lands = {1.4f, 2.5f, 4.0f};
		for (float l : lands) shock(add, m, t, l, 2.6f, 1.0f, 0.82f, 0.35f, st);
		// Конфетти выстреливает на каждом прыжке
		for (int w = 0; w < waves.length; w++) {
			float tau = t - waves[w] - 0.25f;
			if (tau <= 0.0f || tau > 2.4f) continue;
			int n = w == 3 ? 30 : 18;
			for (int i = 0; i < n; i++) {
				float ang = hash(i, w) * TAU;
				float sp = 0.8f + 1.6f * hash(i, w + 7);
				float vy = 2.2f + 2.4f * hash(i, w + 3);
				float x = (float) Math.cos(ang) * sp * tau * 0.6f;
				float z = (float) Math.sin(ang) * sp * tau * 0.6f;
				float y = 1.1f + vy * tau - 4.2f * tau * tau;
				if (y < 0.02f) y = 0.02f + 0.0f;
				float[] c = hue(hash(i, w + 11));
				float a = (1.0f - tau / 2.4f) * 0.95f * st;
				float flick = 0.5f + 0.5f * (float) Math.sin(tau * 14.0f + i);
				glow(add, m, x, y, z, 0.022f + 0.012f * flick, c[0], c[1], c[2], a);
			}
		}
		// Золотой столб света в финале
		float fin = EmotePoses.sm((t - 4.0f) / 0.4f) * (1.0f - EmotePoses.sm((t - 4.8f) / 0.4f));
		if (fin > 0.01f) add.beam(m, 0.0f, 0.0f, 0.0f, 0.45f, 3.5f, 1.0f, 0.88f, 0.4f, 0.28f * fin * st, 0.0f);
	}

	// ---------- Танец ниндзя ----------

	private static void ninja(MatrixStack ms, Draw3d add, Draw3d solid, float t, float st) {
		Matrix4f m = ms.peek().getPositionMatrix();
		puff(add, m, t, 0.0f, 0.0f, 0.0f, 0.35f, 0.3f, 0.45f, st);
		puff(add, m, t, 4.5f, 0.0f, 0.0f, 0.4f, 0.35f, 0.5f, st);
		puff(add, m, t, 6.0f, 0.0f, 0.0f, 0.4f, 0.35f, 0.5f, st);
		shock(add, m, t, 4.5f, 2.0f, 0.7f, 0.5f, 1.0f, st);
		// Дуги от ударов: светлый след кисти, который тянется за рукой
		float[] h = new float[6];
		if (t > 1.0f && t < 3.4f) {
			float ph = (t - 1.0f) / 0.55f;
			boolean right = ((int) Math.floor(ph)) % 2 == 0;
			for (int k = 0; k < 10; k++) {
				float tt = t - k * 0.025f;
				hand(6, tt, right, h);
				float a = (1.0f - k / 10.0f) * 0.7f * st;
				glow(add, m, h[0], h[1], h[2], 0.03f + 0.012f * (1.0f - k / 10.0f), 0.85f, 0.8f, 1.0f, a);
			}
		}
		// Вихрь вокруг тела во время удара ногой и сальто
		float spin = Math.max(EmotePoses.sm((t - 3.3f) / 0.3f) * (1.0f - EmotePoses.sm((t - 4.4f) / 0.3f)),
				EmotePoses.sm((t - 4.8f) / 0.3f) * (1.0f - EmotePoses.sm((t - 6.0f) / 0.3f)));
		if (spin > 0.01f) {
			float[] root = new float[4];
			float[] pp = new float[18];
			EmotePoses.sample(6, t, pp, root);
			for (int i = 0; i < 18; i++) {
				float ang = t * 9.0f + i * TAU / 18.0f;
				float y = root[1] + 0.35f + i * 0.07f;
				glow(add, m, (float) Math.cos(ang) * 0.75f, y, (float) Math.sin(ang) * 0.75f, 0.03f, 0.75f, 0.6f, 1.0f, 0.55f * spin * st);
			}
		}
		// Два сюрикена кружат вокруг во время серии ударов
		float orb = EmotePoses.sm((t - 1.0f) / 0.4f) * (1.0f - EmotePoses.sm((t - 3.0f) / 0.4f));
		if (orb > 0.02f) {
			for (int i = 0; i < 2; i++) {
				float ang = t * 4.0f + i * (float) Math.PI;
				ms.push();
				ms.translate((float) Math.cos(ang) * 0.95f, 1.2f + 0.15f * (float) Math.sin(t * 3.0f + i), (float) Math.sin(ang) * 0.95f);
				ms.multiply(RotationAxis.POSITIVE_Y.rotation(t * 14.0f));
				ms.scale(orb, orb, orb);
				Matrix4f s2 = ms.peek().getPositionMatrix();
				for (int a = 0; a < 4; a++) {
					ms.push();
					ms.multiply(RotationAxis.POSITIVE_Y.rotation(a * (float) Math.PI / 4.0f));
					Matrix4f s3 = ms.peek().getPositionMatrix();
					solid.cube(s3, -0.13f, -0.008f, -0.025f, 0.13f, 0.008f, 0.025f, 0.55f, 0.56f, 0.62f, st);
					ms.pop();
				}
				solid.cube(s2, -0.03f, -0.012f, -0.03f, 0.03f, 0.012f, 0.03f, 0.15f, 0.15f, 0.18f, st);
				ms.pop();
			}
		}
	}

	// ---------- Волна ----------

	private static void wave(MatrixStack ms, Draw3d add, float t, float st) {
		Matrix4f m = ms.peek().getPositionMatrix();
		for (int j = 0; j < 7; j++) {
			float u = ((t * 0.55f) - j * 0.15f) % 1.0f;
			if (u < 0.0f) u += 1.0f;
			float[] c = hue(0.5f + 0.1f * j + t * 0.05f);
			ring(add, m, 0.025f, 0.3f + u * 2.2f, 50, 0.026f, j, c[0] * 0.6f, c[1], c[2], (1.0f - u) * 0.75f * st * Math.min(1.0f, t));
		}
		for (int i = 0; i < 22; i++) {
			float life = (t * 0.45f + hash(i, 2)) % 1.0f;
			float ang = hash(i, 3) * TAU;
			float rad = 0.4f + 1.2f * hash(i, 4);
			glow(add, m, (float) Math.cos(ang) * rad, 0.05f + life * 1.8f, (float) Math.sin(ang) * rad, 0.022f, 0.55f, 0.9f, 1.0f, (float) Math.sin(Math.PI * life) * 0.75f * st);
		}
		// Две светящиеся волны вдоль рук
		float[] h = new float[6];
		for (int side = 0; side < 2; side++) {
			for (int k = 0; k < 8; k++) {
				hand(7, t - k * 0.04f, side == 0, h);
				glow(add, m, h[0], h[1], h[2], 0.03f * (1.0f - k / 10.0f) + 0.01f, 0.6f, 0.95f, 1.0f, 0.6f * (1.0f - k / 8.0f) * st);
			}
		}
	}

	// ---------- Дирижёр ----------

	private static void conductor(MatrixStack ms, Draw3d add, Draw3d solid, float t, float st) {
		Matrix4f m = ms.peek().getPositionMatrix();
		float bar = t * 1.0f;
		float cresc = EmotePoses.sm((t - 1.0f) / 4.5f);
		// Нотный стан перед дирижёром: пять светящихся линий
		float sy = 1.05f;
		for (int l = 0; l < 5; l++) {
			add.cube(m, -1.3f, sy + l * 0.09f, 1.05f, 1.3f, sy + l * 0.09f + 0.007f, 1.057f, 1.0f, 0.95f, 0.8f, 0.45f * st);
		}
		// Ноты едут по стану справа налево
		for (int i = 0; i < 7; i++) {
			float u = (t * 0.22f + i / 7.0f) % 1.0f;
			float x = 1.2f - u * 2.4f;
			int line = (int) (hash(i, 6) * 5.0f);
			float y = sy + line * 0.09f * 0.5f + 0.0f + (i % 3) * 0.05f;
			float a = (float) Math.sin(Math.PI * u) * 0.95f * st;
			float[] c = hue(0.1f + 0.13f * i);
			glow(add, m, x, y, 1.05f, 0.045f, c[0], c[1], c[2], a);
			add.cube(m, x + 0.035f, y, 1.045f, x + 0.052f, y + 0.2f, 1.065f, c[0], c[1], c[2], a);
		}
		// Золотой след и палочка правой руки
		float[] h = new float[6];
		for (int k = 0; k < 9; k++) {
			hand(8, t - k * 0.03f, true, h);
			glow(add, m, h[0] + h[3] * 0.25f, h[1] + h[4] * 0.25f, h[2] + h[5] * 0.25f, 0.03f - 0.0025f * k, 1.0f, 0.88f, 0.45f, (1.0f - k / 9.0f) * 0.8f * st);
		}
		hand(8, t, true, h);
		float bx = h[0], by2 = h[1], bz = h[2];
		solid.cube(m, bx - 0.012f, by2 - 0.012f, bz - 0.012f, bx + h[3] * 0.4f + 0.012f, by2 + h[4] * 0.4f + 0.012f, bz + h[5] * 0.4f + 0.012f, 0.95f, 0.93f, 0.9f, st);
		// Золотая пульсация в такт, сильнее к крещендо
		float pulse = 1.0f - (bar % 1.0f);
		ring(add, m, 0.025f, 0.5f + (1.0f - pulse) * 1.1f, 46, 0.02f, 0.0f, 1.0f, 0.85f, 0.4f, pulse * (0.3f + 0.5f * cresc) * st);
	}

	// ---------- Поза дерева ----------

	private static void tree(MatrixStack ms, Draw3d add, float t, float st) {
		Matrix4f m = ms.peek().getPositionMatrix();
		float calm = EmotePoses.sm(t / 1.2f);
		float over = EmotePoses.sm((t - 4.0f) / 1.2f) * (1.0f - EmotePoses.sm((t - 6.2f) / 0.8f));
		// Лотос на земле: восемь лепестков
		for (int i = 0; i < 8; i++) {
			float ang = i * TAU / 8.0f + 0.2f;
			for (int s = 1; s <= 4; s++) {
				float r = 0.12f + s * 0.07f;
				glow(add, m, (float) Math.cos(ang) * r, 0.03f + 0.02f * s, (float) Math.sin(ang) * r, 0.026f - 0.003f * s, 1.0f, 0.78f + 0.05f * s, 0.88f, 0.75f * calm * st);
			}
		}
		ring(add, m, 0.02f, 0.85f, 48, 0.016f, t * 0.2f, 0.55f, 1.0f, 0.6f, 0.45f * calm * st);
		// Листья кружат по спирали и поднимаются
		for (int i = 0; i < 24; i++) {
			float life = (t * 0.16f + hash(i, 1)) % 1.0f;
			float ang = hash(i, 2) * TAU + t * 0.8f + life * 3.0f;
			float rad = 0.55f + 0.25f * hash(i, 3) + 0.2f * life;
			float y = 0.1f + life * 2.4f;
			float g = 0.7f + 0.3f * hash(i, 4);
			glow(add, m, (float) Math.cos(ang) * rad, y, (float) Math.sin(ang) * rad, 0.03f, 0.35f * g, g, 0.4f, (float) Math.sin(Math.PI * life) * 0.8f * calm * st);
		}
		// Светлячки мигают
		for (int i = 0; i < 12; i++) {
			float ang = hash(i, 8) * TAU + t * 0.3f * (hash(i, 9) - 0.5f);
			float rad = 0.8f + 0.8f * hash(i, 10);
			float y = 0.5f + 1.5f * hash(i, 11) + 0.1f * (float) Math.sin(t * 1.4f + i);
			float tw = Math.max(0.0f, (float) Math.sin(t * 2.2f + i * 1.7f));
			glow(add, m, (float) Math.cos(ang) * rad, y, (float) Math.sin(ang) * rad, 0.02f + 0.012f * tw, 1.0f, 0.95f, 0.5f, 0.85f * tw * calm * st);
		}
		// Солнце над сомкнутыми ладонями
		if (over > 0.01f) {
			float pulse = 0.5f + 0.5f * (float) Math.sin(t * 2.0f);
			glow(add, m, 0.0f, 2.32f, 0.0f, 0.1f + 0.015f * pulse, 1.0f, 0.95f, 0.65f, 0.9f * over * st);
			glow(add, m, 0.0f, 2.32f, 0.0f, 0.2f + 0.03f * pulse, 1.0f, 0.8f, 0.4f, 0.3f * over * st);
			ring(add, m, 2.32f, 0.3f + 0.04f * pulse, 28, 0.012f, t, 1.0f, 0.9f, 0.5f, 0.6f * over * st);
		}
	}

	// ---------- Фехтовальщик ----------

	private static void fencer(MatrixStack ms, Draw3d add, Draw3d solid, float t, float st) {
		Matrix4f m = ms.peek().getPositionMatrix();
		float[] h = new float[6];
		hand(10, t, true, h);
		float vis = EmotePoses.sm(t / 0.4f) * (1.0f - EmotePoses.sm((t - 6.1f) / 0.4f));
		float len = 0.95f;
		float ex = h[0] + h[3] * len, ey = h[1] + h[4] * len, ez = h[2] + h[5] * len;
		// Клинок: серебристая нить от кисти вперёд по направлению руки, гарда и рукоять
		int n = 14;
		for (int i = 0; i < n; i++) {
			float u = i / (float) (n - 1);
			float x = h[0] + h[3] * len * u, y = h[1] + h[4] * len * u, z = h[2] + h[5] * len * u;
			float w = 0.011f * (1.0f - 0.5f * u);
			solid.cube(m, x - w, y - w, z - w, x + w, y + w, z + w, 0.86f, 0.9f, 0.95f, vis * st);
		}
		solid.cube(m, h[0] - 0.05f, h[1] - 0.012f, h[2] - 0.012f, h[0] + 0.05f, h[1] + 0.012f, h[2] + 0.012f, 0.85f, 0.7f, 0.3f, vis * st);
		glow(add, m, ex, ey, ez, 0.03f, 1.0f, 1.0f, 1.0f, 0.8f * vis * st);
		// Дуга и искры на выпадах
		float[] ts = {2.6f, 3.6f, 4.4f};
		for (float t0 : ts) {
			float u = (t - t0) / 0.6f;
			if (u <= 0.0f || u >= 1.0f) continue;
			for (int k = 0; k < 8; k++) {
				float tt = t - k * 0.03f;
				hand(10, tt, true, h);
				glow(add, m, h[0] + h[3] * len, h[1] + h[4] * len, h[2] + h[5] * len, 0.035f * (1.0f - k / 10.0f), 0.8f, 0.9f, 1.0f, (1.0f - k / 8.0f) * 0.8f * (1.0f - u) * st);
			}
			for (int i = 0; i < 7; i++) {
				float ang = hash(i, 5) * TAU;
				float r = u * 0.45f * hash(i, 6);
				glow(add, m, ex + (float) Math.cos(ang) * r, ey + (float) Math.sin(ang) * r, ez + 0.1f * u, 0.014f, 1.0f, 0.95f, 0.7f, (1.0f - u) * st);
			}
		}
		ring(add, m, 0.02f, 0.65f, 40, 0.012f, t * 0.3f, 0.8f, 0.85f, 1.0f, 0.3f * st);
	}

	// ---------- Фокусник ----------

	private static void magician(MatrixStack ms, Draw3d add, Draw3d solid, float t, float st) {
		Matrix4f m = ms.peek().getPositionMatrix();
		float[] h = new float[6];
		// Карты вылетают из рук во время пассов и разлетаются веером
		if (t > 1.5f && t < 4.2f) {
			for (int i = 0; i < 9; i++) {
				float u = ((t - 1.5f) * 0.55f + i / 9.0f) % 1.0f;
				hand(11, t, (i % 2) == 0, h);
				float ang = hash(i, 4) * TAU + t * 2.0f;
				float x = h[0] + (float) Math.cos(ang) * u * 0.7f;
				float y = h[1] + 0.25f * (float) Math.sin(ang * 1.3f) * u + 0.35f * u;
				float z = h[2] + 0.15f + (float) Math.sin(ang) * u * 0.5f;
				float a = (float) Math.sin(Math.PI * u) * st;
				boolean red = i % 3 == 0;
				solid.cube(m, x - 0.06f, y - 0.085f, z - 0.003f, x + 0.06f, y + 0.085f, z + 0.003f, red ? 0.9f : 0.96f, red ? 0.15f : 0.95f, red ? 0.2f : 0.92f, a);
			}
		}
		// Золотое кольцо раскрывается между ладонями
		float rev = EmotePoses.sm((t - 3.7f) / 0.5f) * (1.0f - EmotePoses.sm((t - 7.0f) / 0.5f));
		if (rev > 0.01f) {
			ring(add, m, 1.7f, 0.35f + 0.5f * EmotePoses.sm((t - 3.7f) / 1.4f), 40, 0.02f, t * 1.4f, 1.0f, 0.82f, 0.35f, 0.8f * rev * st);
			for (int i = 0; i < 14; i++) {
				float ang = hash(i, 2) * TAU + t;
				float u = ((t - 3.7f) * 0.4f + hash(i, 5)) % 1.0f;
				glow(add, m, (float) Math.cos(ang) * 0.6f * u, 1.7f + 0.5f * u, (float) Math.sin(ang) * 0.6f * u, 0.02f, 1.0f, 0.9f, 0.5f, (1.0f - u) * 0.85f * rev * st);
			}
		}
		// Белые голуби вылетают наружу и вверх
		for (int i = 0; i < 5; i++) {
			float t0 = 4.1f + i * 0.35f;
			float u = (t - t0) / 2.6f;
			if (u <= 0.0f || u >= 1.0f) continue;
			float ang = -0.9f + i * 0.45f + 1.4f;
			float x = (float) Math.cos(ang) * (0.3f + u * 2.4f);
			float z = (float) Math.sin(ang) * (0.3f + u * 2.4f) * 0.6f + 0.3f;
			float y = 1.6f + u * 1.5f + 0.1f * (float) Math.sin(u * 14.0f);
			float fl = (float) Math.sin(t * 16.0f + i * 2.0f);
			float a = (1.0f - u * u) * st;
			solid.cube(m, x - 0.045f, y - 0.03f, z - 0.07f, x + 0.045f, y + 0.035f, z + 0.07f, 0.97f, 0.97f, 0.98f, a);
			solid.cube(m, x - 0.035f, y + 0.02f, z + 0.06f, x + 0.035f, y + 0.07f, z + 0.1f, 0.97f, 0.97f, 0.98f, a);
			solid.cube(m, x - 0.015f, y + 0.0f, z + 0.1f, x + 0.015f, y + 0.02f, z + 0.12f, 1.0f, 0.65f, 0.2f, a);
			solid.cube(m, x - 0.2f, y + 0.02f + 0.07f * fl, z - 0.04f, x - 0.04f, y + 0.035f + 0.07f * fl, z + 0.04f, 0.96f, 0.96f, 1.0f, a);
			solid.cube(m, x + 0.04f, y + 0.02f + 0.07f * fl, z - 0.04f, x + 0.2f, y + 0.035f + 0.07f * fl, z + 0.04f, 0.96f, 0.96f, 1.0f, a);
			glow(add, m, x, y, z, 0.1f, 1.0f, 1.0f, 0.9f, 0.15f * (1.0f - u) * st);
		}
	}
}
