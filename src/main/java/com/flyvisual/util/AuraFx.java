package com.flyvisual.util;

import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

/**
 * Ауры: световые эффекты вокруг тела (кольца, огонь, звёзды, лепестки, гроза).
 * Начало координат у ног игрока, высота тела около 1,8. Рисуется аддитивным буфером, вызывающий сбрасывает его сам.
 * Число кубов на ауру не больше примерно ста, поэтому на кадры почти не влияет.
 */
public final class AuraFx {
	public static final int COUNT = 5;
	private static final float TAU = (float) (Math.PI * 2.0);

	private AuraFx() {
	}

	private static float h(int i, int salt) {
		int x = i * 374761393 + salt * 668265263;
		x = (x ^ (x >>> 13)) * 1274126177;
		x ^= x >>> 16;
		return (x & 0xFFFF) / 65535.0f;
	}

	private static void dot(Draw3d d, Matrix4f m, float x, float y, float z, float s, float r, float g, float b, float a) {
		if (a <= 0.01f) return;
		d.cube(m, x - s, y - s, z - s, x + s, y + s, z + s, r, g, b, Math.min(1.0f, a));
	}

	/** Кольцо из точек в наклонной плоскости: tiltX наклон вокруг оси X, spin вращение по кольцу. */
	private static void tiltedRing(Draw3d d, Matrix4f m, float cy, float radius, int n, float size, float spin, float tiltX, float tiltZ, float r, float g, float b, float a) {
		float ct = (float) Math.cos(tiltX), st = (float) Math.sin(tiltX);
		float cz = (float) Math.cos(tiltZ), sz = (float) Math.sin(tiltZ);
		for (int i = 0; i < n; i++) {
			float ang = spin + i * TAU / n;
			float x = (float) Math.cos(ang) * radius;
			float z = (float) Math.sin(ang) * radius;
			float y1 = z * st;
			float z1 = z * ct;
			float x2 = x * cz - y1 * sz;
			float y2 = x * sz + y1 * cz;
			float fade = 0.55f + 0.45f * (float) Math.sin(ang * 2.0f - spin);
			dot(d, m, x2, cy + y2, z1, size, r, g, b, a * fade);
		}
	}

	public static void draw(int k, MatrixStack ms, Draw3d add, float t, float strength) {
		if (strength <= 0.01f || k < 0 || k >= COUNT) return;
		Matrix4f m = ms.peek().getPositionMatrix();
		switch (k) {
			case 0 -> rings(add, m, t, strength);
			case 1 -> flame(add, m, t, strength);
			case 2 -> stars(add, m, t, strength);
			case 3 -> sakura(add, m, t, strength);
			default -> storm(add, m, t, strength);
		}
	}

	private static void rings(Draw3d d, Matrix4f m, float t, float f) {
		float[][] cols = {{1.0f, 0.82f, 0.28f}, {1.0f, 0.7f, 0.2f}, {1.0f, 0.92f, 0.5f}};
		float[] tx = {0.0f, 1.0f, -1.0f};
		float[] tz = {0.0f, 0.9f, -0.8f};
		float[] sp = {1.4f, -1.9f, 2.3f};
		float[] rad = {0.82f, 0.95f, 1.08f};
		for (int i = 0; i < 3; i++) {
			float bob = 0.9f + 0.12f * (float) Math.sin(t * 1.2f + i * 2.0f);
			tiltedRing(d, m, bob, rad[i], 22, 0.022f, t * sp[i], tx[i] + 0.25f * (float) Math.sin(t * 0.7f + i), tz[i], cols[i][0], cols[i][1], cols[i][2], 0.85f * f);
		}
		for (int i = 0; i < 6; i++) {
			float p = (t * 0.8f + i / 6.0f) % 1.0f;
			float a = (float) (Math.sin(p * Math.PI));
			float ang = h(i, 1) * TAU + t * 0.4f;
			dot(d, m, (float) Math.cos(ang) * 0.75f, 0.2f + p * 1.6f, (float) Math.sin(ang) * 0.75f, 0.018f, 1.0f, 0.95f, 0.6f, 0.9f * a * f);
		}
	}

	private static void flame(Draw3d d, Matrix4f m, float t, float f) {
		for (int s = 0; s < 2; s++) {
			for (int i = 0; i < 18; i++) {
				float p = i / 18.0f;
				float ang = t * 2.4f + p * 9.0f + s * 3.1416f;
				float rad = 0.62f * (1.0f - p * 0.55f) + 0.05f * (float) Math.sin(t * 6.0f + i);
				float y = 0.05f + p * 1.85f;
				float sz = 0.055f * (1.0f - p * 0.6f);
				float hot = 1.0f - p;
				float a = (0.9f - p * 0.65f) * f;
				dot(d, m, (float) Math.cos(ang) * rad, y, (float) Math.sin(ang) * rad, sz, 1.0f, 0.25f + 0.6f * hot * hot, 0.05f + 0.2f * hot * hot * hot, a);
			}
		}
		for (int i = 0; i < 10; i++) {
			float p = (t * (0.7f + 0.4f * h(i, 2)) + h(i, 3)) % 1.0f;
			float ang = h(i, 4) * TAU;
			float rad = 0.35f + 0.35f * h(i, 5);
			dot(d, m, (float) Math.cos(ang + p) * rad, 0.1f + p * 2.2f, (float) Math.sin(ang + p) * rad, 0.016f, 1.0f, 0.8f, 0.25f, (1.0f - p) * f);
		}
	}

	private static void stars(Draw3d d, Matrix4f m, float t, float f) {
		for (int i = 0; i < 16; i++) {
			float ang = h(i, 6) * TAU + t * (0.5f + 0.5f * h(i, 7)) * (i % 2 == 0 ? 1.0f : -1.0f);
			float rad = 0.6f + 0.45f * h(i, 8);
			float y = 0.15f + 1.7f * h(i, 9) + 0.1f * (float) Math.sin(t * 1.5f + i);
			float tw = 0.5f + 0.5f * (float) Math.sin(t * 4.0f + i * 1.7f);
			float s = 0.014f + 0.02f * h(i, 10);
			boolean blue = i % 2 == 0;
			float cx = (float) Math.cos(ang) * rad, cz = (float) Math.sin(ang) * rad;
			dot(d, m, cx, y, cz, s, blue ? 0.55f : 0.8f, blue ? 0.85f : 0.55f, 1.0f, (0.35f + 0.65f * tw) * f);
			if (tw > 0.8f) {
				d.cube(m, cx - s * 2.6f, y - s * 0.4f, cz - s * 0.4f, cx + s * 2.6f, y + s * 0.4f, cz + s * 0.4f, 1.0f, 1.0f, 1.0f, 0.6f * f);
				d.cube(m, cx - s * 0.4f, y - s * 2.6f, cz - s * 0.4f, cx + s * 0.4f, y + s * 2.6f, cz + s * 0.4f, 1.0f, 1.0f, 1.0f, 0.6f * f);
			}
		}
	}

	private static void sakura(Draw3d d, Matrix4f m, float t, float f) {
		for (int i = 0; i < 18; i++) {
			float speed = 0.16f + 0.1f * h(i, 11);
			float p = (t * speed + h(i, 12)) % 1.0f;
			float y = 2.1f - p * 2.15f;
			float ang = h(i, 13) * TAU + t * 0.7f + p * 3.0f;
			float rad = 0.45f + 0.5f * h(i, 14) + 0.08f * (float) Math.sin(t * 2.0f + i);
			float a = (float) Math.sin(p * Math.PI) * f;
			float flip = 0.5f + 0.5f * (float) Math.sin(t * 3.0f + i);
			float sx = 0.03f + 0.012f * flip, sy = 0.006f + 0.01f * (1.0f - flip);
			float x = (float) Math.cos(ang) * rad, z = (float) Math.sin(ang) * rad;
			boolean light = i % 3 == 0;
			d.cube(m, x - sx, y - sy, z - sx, x + sx, y + sy, z + sx, 1.0f, light ? 0.85f : 0.62f, light ? 0.9f : 0.75f, 0.85f * a);
		}
	}

	private static void bolt(Draw3d d, Matrix4f m, int seed, float x0, float y0, float z0, float x1, float y1, float z1, float a) {
		int n = 5;
		float px = x0, py = y0, pz = z0;
		for (int i = 1; i <= n; i++) {
			float u = i / (float) n;
			float jx = i == n ? 0 : (h(seed * 7 + i, 20) - 0.5f) * 0.25f;
			float jz = i == n ? 0 : (h(seed * 7 + i, 21) - 0.5f) * 0.25f;
			float nx = x0 + (x1 - x0) * u + jx, ny = y0 + (y1 - y0) * u, nz = z0 + (z1 - z0) * u + jz;
			float w = 0.012f;
			d.cube(m, Math.min(px, nx) - w, Math.min(py, ny) - w, Math.min(pz, nz) - w, Math.max(px, nx) + w, Math.max(py, ny) + w, Math.max(pz, nz) + w, 0.7f, 0.85f, 1.0f, a);
			px = nx;
			py = ny;
			pz = nz;
		}
	}

	private static void storm(Draw3d d, Matrix4f m, float t, float f) {
		// туча над головой
		for (int i = 0; i < 9; i++) {
			float ang = i * TAU / 9.0f + t * 0.5f;
			float rad = i == 0 ? 0.0f : 0.32f;
			float x = (float) Math.cos(ang) * rad, z = (float) Math.sin(ang) * rad;
			float s = 0.17f - (i == 0 ? 0.0f : 0.03f);
			d.cube(m, x - s, 2.45f - s * 0.55f, z - s, x + s, 2.45f + s * 0.55f, z + s, 0.28f, 0.3f, 0.42f, 0.85f * f);
		}
		// молнии: каждые ~0,9 с новая вспышка
		int cycle = (int) Math.floor(t * 1.1f);
		float ph = t * 1.1f - cycle;
		if (ph < 0.45f) {
			float a = (1.0f - ph / 0.45f) * f;
			for (int b = 0; b < 2; b++) {
				float ang = h(cycle * 3 + b, 22) * TAU;
				float rad = 0.55f + 0.35f * h(cycle * 3 + b, 23);
				float x = (float) Math.cos(ang) * rad, z = (float) Math.sin(ang) * rad;
				bolt(d, m, cycle * 3 + b, x * 0.4f, 2.35f, z * 0.4f, x, 0.05f, z, a);
				dot(d, m, x, 0.06f, z, 0.07f, 0.8f, 0.9f, 1.0f, 0.8f * a);
			}
		}
		// разряды по земле
		for (int i = 0; i < 8; i++) {
			float ang = i * TAU / 8.0f - t * 1.8f;
			float fl = 0.4f + 0.6f * (float) Math.abs(Math.sin(t * 9.0f + i * 2.3f));
			dot(d, m, (float) Math.cos(ang) * 0.7f, 0.04f, (float) Math.sin(ang) * 0.7f, 0.02f, 0.6f, 0.8f, 1.0f, fl * f);
		}
	}
}
