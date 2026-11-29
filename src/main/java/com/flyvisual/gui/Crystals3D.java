package com.flyvisual.gui;

import static com.flyvisual.gui.QuadBatch.TWO_PI;
import static com.flyvisual.gui.QuadBatch.col;
import static com.flyvisual.gui.QuadBatch.lerp;

/**
 * Настоящая 3D-сцена для фона: парящие гранёные кристаллы в перспективе. Каждый вращается, покачивается,
 * освещается (грани светлее и темнее по направлению света, подсветка по краю), дальние тусклее и меньше.
 * Камера чуть качается и сдвигается за мышкой, поэтому ближние кристаллы смещаются сильнее дальних (параллакс).
 * Рисуется тремя пакетами: свечение, грани, рёбра. Всё считается на процессоре, около 150 треугольников за кадр.
 */
final class Crystals3D {
	private static final int MAX = 12;
	private static final float[] BX = new float[MAX];
	private static final float[] BY = new float[MAX];
	private static final float[] BZ = new float[MAX];
	private static final float[] SIZE = new float[MAX];
	private static final float[] SPIN = new float[MAX];
	private static final float[] PH = new float[MAX];
	private static final float[] TILT = new float[MAX];
	private static final float[] HUE = new float[MAX];

	// рабочие массивы (чтобы не создавать объекты каждый кадр)
	private static final float[] VX = new float[8];
	private static final float[] VY = new float[8];
	private static final float[] VZ = new float[8];
	private static final float[] SX = new float[8];
	private static final float[] SY = new float[8];
	private static final int[] ORDER = new int[MAX];
	private static final float[] DEPTH = new float[MAX];
	private static final float[] CX = new float[MAX];
	private static final float[] CY = new float[MAX];
	private static final float[] CR = new float[MAX];

	static {
		for (int i = 0; i < MAX; i++) {
			float x = (Rnd.get(i, 50) - 0.5f) * 12.0f;
			float y = (Rnd.get(i, 51) - 0.5f) * 6.4f;
			if (Math.abs(x) < 1.8f && Math.abs(y) < 2.0f) x += (x < 0 ? -1 : 1) * 2.6f;
			BX[i] = x;
			BY[i] = y;
			BZ[i] = 4.5f + Rnd.get(i, 52) * 8.5f;
			SIZE[i] = 0.42f + Rnd.get(i, 53) * 0.62f;
			SPIN[i] = (0.25f + Rnd.get(i, 54) * 0.5f) * (Rnd.get(i, 55) > 0.5f ? 1 : -1);
			PH[i] = Rnd.get(i, 56) * TWO_PI;
			TILT[i] = (Rnd.get(i, 57) - 0.5f) * 0.9f;
			HUE[i] = Rnd.get(i, 58);
		}
	}

	private Crystals3D() {
	}

	/** count: сколько кристаллов рисовать (меньше на слабых устройствах). */
	static void draw(QuadBatch fx, int w, int h, float t, float px, float py, int count) {
		int n = Math.max(0, Math.min(MAX, count));
		if (n == 0) return;
		float f = h * 0.85f;
		float cx = w * 0.5f;
		float cy = h * 0.5f;
		float camX = px * 1.4f + (float) Math.sin(t * 0.11f) * 0.5f;
		float camY = py * 0.9f + (float) Math.cos(t * 0.09f) * 0.25f;

		for (int i = 0; i < n; i++) {
			ORDER[i] = i;
			DEPTH[i] = BZ[i];
		}
		// дальние первыми (вставками: n маленькое)
		for (int i = 1; i < n; i++) {
			int o = ORDER[i];
			int j = i - 1;
			while (j >= 0 && DEPTH[ORDER[j]] < DEPTH[o]) {
				ORDER[j + 1] = ORDER[j];
				j--;
			}
			ORDER[j + 1] = o;
		}

		// 1. свечение за кристаллами
		fx.additive(true);
		for (int k = 0; k < n; k++) {
			int i = ORDER[k];
			float z = BZ[i];
			float x = BX[i] + (float) Math.sin(t * 0.23f + PH[i] * 2.0f) * 0.2f - camX;
			float y = BY[i] + (float) Math.sin(t * 0.4f + PH[i]) * 0.25f - camY;
			CX[i] = cx + x * f / z;
			CY[i] = cy - y * f / z;
			CR[i] = SIZE[i] * f / z;
			float fog = fog(z);
			fx.glow(CX[i], CY[i], CR[i] * 1.9f, col(0.16f * fog, 0x8E63FF), col(0.0f, 0x8E63FF));
		}

		// 2. грани
		fx.additive(false);
		for (int k = 0; k < n; k++) {
			int i = ORDER[k];
			faces(fx, i, t, f, cx, cy, camX, camY);
		}

		// 3. рёбра и блики
		fx.additive(true);
		for (int k = 0; k < n; k++) {
			int i = ORDER[k];
			edges(fx, i, t, f, cx, cy, camX, camY);
		}
	}

	private static float fog(float z) {
		float v = 1.0f - (z - 4.0f) / 11.0f;
		return v < 0.18f ? 0.18f : (v > 1.0f ? 1.0f : v);
	}

	/** Считает экранные и пространственные координаты вершин кристалла i (6-гранная бипирамида). */
	private static void build(int i, float t, float f, float cx, float cy, float camX, float camY) {
		float s = SIZE[i];
		float a = s * 1.0f;
		float r = s * 0.40f;
		float yaw = t * SPIN[i] + PH[i];
		float cyw = (float) Math.cos(yaw);
		float syw = (float) Math.sin(yaw);
		float tilt = TILT[i] + (float) Math.sin(t * 0.3f + PH[i]) * 0.12f;
		float ct = (float) Math.cos(tilt);
		float st = (float) Math.sin(tilt);
		float ox = BX[i] + (float) Math.sin(t * 0.23f + PH[i] * 2.0f) * 0.2f - camX;
		float oy = BY[i] + (float) Math.sin(t * 0.4f + PH[i]) * 0.25f - camY;
		float oz = BZ[i];
		for (int v = 0; v < 8; v++) {
			float lx;
			float ly;
			float lz;
			if (v == 0) {
				lx = 0.0f;
				ly = a;
				lz = 0.0f;
			} else if (v == 1) {
				lx = 0.0f;
				ly = -a * 0.8f;
				lz = 0.0f;
			} else {
				float ang = (v - 2) * (TWO_PI / 6.0f);
				lx = (float) Math.cos(ang) * r;
				ly = 0.0f;
				lz = (float) Math.sin(ang) * r;
			}
			// поворот вокруг Y, затем наклон вокруг X
			float x1 = lx * cyw + lz * syw;
			float z1 = -lx * syw + lz * cyw;
			float y2 = ly * ct - z1 * st;
			float z2 = ly * st + z1 * ct;
			VX[v] = ox + x1;
			VY[v] = oy + y2;
			VZ[v] = oz + z2;
			float zz = Math.max(0.5f, VZ[v]);
			SX[v] = cx + VX[v] * f / zz;
			SY[v] = cy - VY[v] * f / zz;
		}
	}

	private static void faces(QuadBatch fx, int i, float t, float f, float cx, float cy, float camX, float camY) {
		build(i, t, f, cx, cy, camX, camY);
		float fog = fog(BZ[i]);
		int base = lerp(0x7A4DFF, 0xB89AFF, HUE[i]);
		float ocx = (VX[0] + VX[1]) * 0.5f;
		float ocy = (VY[0] + VY[1]) * 0.5f;
		float ocz = (VZ[0] + VZ[1]) * 0.5f;
		for (int fc = 0; fc < 12; fc++) {
			int top = fc < 6 ? 0 : 1;
			int r0 = 2 + (fc % 6);
			int r1 = 2 + ((fc + 1) % 6);
			int apex = top;
			float ax = VX[apex];
			float ay = VY[apex];
			float az = VZ[apex];
			float bx = VX[r0] - ax;
			float by = VY[r0] - ay;
			float bz = VZ[r0] - az;
			float qx = VX[r1] - ax;
			float qy = VY[r1] - ay;
			float qz = VZ[r1] - az;
			float nx = by * qz - bz * qy;
			float ny = bz * qx - bx * qz;
			float nz = bx * qy - by * qx;
			float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
			if (len < 1.0e-6f) continue;
			nx /= len;
			ny /= len;
			nz /= len;
			float fcx = (ax + VX[r0] + VX[r1]) / 3.0f;
			float fcy = (ay + VY[r0] + VY[r1]) / 3.0f;
			float fcz = (az + VZ[r0] + VZ[r1]) / 3.0f;
			// нормаль наружу
			if (nx * (fcx - ocx) + ny * (fcy - ocy) + nz * (fcz - ocz) < 0.0f) {
				nx = -nx;
				ny = -ny;
				nz = -nz;
			}
			// грань смотрит от камеры: не рисуем
			if (nx * -fcx + ny * -fcy + nz * -fcz <= 0.0f) continue;
			float vl = (float) Math.sqrt(fcx * fcx + fcy * fcy + fcz * fcz);
			float facing = (nx * -fcx + ny * -fcy + nz * -fcz) / vl;
			float lam = Math.max(0.0f, nx * -0.42f + ny * 0.62f + nz * -0.66f);
			float rim = 1.0f - Math.min(1.0f, facing);
			int dark = 0x1E1250;
			int lit = lerp(0xFF000000 | base, 0xFFE0D2FF, lam * 0.55f);
			int body = lerp(0xFF000000 | dark, lit, 0.25f + 0.75f * lam);
			body = lerp(body, 0xFFD8C8FF, rim * 0.35f);
			float al = (0.50f + 0.3f * lam) * fog;
			int cBase = (body & 0xFFFFFF) | (Math.round(al * 255.0f) << 24);
			int cApex = (lerp(body, 0xFFFFFFFF, 0.30f) & 0xFFFFFF) | (Math.round(Math.min(1.0f, al * 1.25f) * 255.0f) << 24);
			fx.tri(SX[apex], SY[apex], cApex, SX[r0], SY[r0], cBase, SX[r1], SY[r1], cBase);
		}
	}

	private static void edges(QuadBatch fx, int i, float t, float f, float cx, float cy, float camX, float camY) {
		build(i, t, f, cx, cy, camX, camY);
		float fog = fog(BZ[i]);
		float th = Math.max(0.8f, CR[i] * 0.035f);
		int e = col(0.40f * fog, 0xDCCBFF);
		for (int v = 0; v < 6; v++) {
			int a = 2 + v;
			int b = 2 + (v + 1) % 6;
			fx.line(SX[a], SY[a], SX[b], SY[b], th, e, e);
		}
		int e2 = col(0.22f * fog, 0xDCCBFF);
		for (int v = 0; v < 6; v += 2) {
			fx.line(SX[0], SY[0], SX[2 + v], SY[2 + v], th * 0.8f, e2, e2);
			fx.line(SX[1], SY[1], SX[2 + v], SY[2 + v], th * 0.8f, e2, e2);
		}
		// блик на вершине: мерцает
		float tw = 0.5f + 0.5f * (float) Math.sin(t * 1.7f + PH[i] * 3.0f);
		fx.star(SX[0], SY[0], CR[i] * 0.55f, col(0.55f * tw * fog, 0xFFFFFF));
	}
}
