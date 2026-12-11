package com.flyvisual.module.impl;

import static com.flyvisual.module.impl.EspModels.TAU;
import static com.flyvisual.module.impl.EspModels.cos;
import static com.flyvisual.module.impl.EspModels.frac;
import static com.flyvisual.module.impl.EspModels.mix;
import static com.flyvisual.module.impl.EspModels.sin;

/**
 * Новые и переделанные сцены TargetESP: гироскоп (настоящий карданный подвес), сфера (светящийся шар из точек),
 * магический круг, ДНК, звездопад, голо-куб, нимб, плазма. Все координаты относительно камеры.
 */
final class EspModels2 {
	private EspModels2() {
	}

	private static final float[] HU = {1f, 0f, 0f};
	private static final float[] HV = {0f, 0f, 1f};
	private static final float[] HVN = {0f, 0f, -1f};

	private static float cl01(float v) {
		return v < 0f ? 0f : (v > 1f ? 1f : v);
	}

	private static float sm(float a, float b, float v) {
		float t = cl01((v - a) / (b - a));
		return t * t * (3f - 2f * t);
	}

	private static float hash(int i, int s) {
		int h = i * 374761393 + s * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFF) / 65535.0f;
	}

	private static void line(EspGfx g, float x0, float y0, float z0, float x1, float y1, float z1, float w, float a0, float a1, float[] rgb) {
		g.ribbon(new float[]{x0, x1}, new float[]{y0, y1}, new float[]{z0, z1}, new float[]{w, w}, new float[]{a0, a1}, 2, rgb);
	}

	// ---------- матрицы для гироскопа ----------
	private static float[][] rotY(float a) {
		float c = cos(a), s = sin(a);
		return new float[][]{{c, 0, s}, {0, 1, 0}, {-s, 0, c}};
	}

	private static float[][] rotX(float a) {
		float c = cos(a), s = sin(a);
		return new float[][]{{1, 0, 0}, {0, c, -s}, {0, s, c}};
	}

	private static float[][] rotZ(float a) {
		float c = cos(a), s = sin(a);
		return new float[][]{{c, -s, 0}, {s, c, 0}, {0, 0, 1}};
	}

	private static float[][] mul(float[][] a, float[][] b) {
		float[][] o = new float[3][3];
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				o[i][j] = a[i][0] * b[0][j] + a[i][1] * b[1][j] + a[i][2] * b[2][j];
			}
		}
		return o;
	}

	private static float[] axis(float[][] f, int k) {
		return new float[]{f[0][k], f[1][k], f[2][k]};
	}

	/** Гироскоп: три вложенных кольца-подвеса, каждое вращается вокруг оси предыдущего, оси с шарнирами, ядро в центре. */
	static void gyro(EspGfx g, EspModels.P p) {
		float cy = p.y + p.h * 0.55f;
		float R0 = p.h * 0.4f + p.w * 0.3f;
		float[][] f0 = rotY(p.t * 0.8f);
		float[][] f1 = mul(f0, rotX(p.t * 1.15f));
		float[][] f2 = mul(f1, rotZ(p.t * 1.6f));
		float[][][] fr = {f0, f1, f2};
		int[][] planes = {{0, 1}, {1, 2}, {2, 0}};
		int[] rods = {1, 2, 0};
		float[] rad = {R0, R0 * 0.88f, R0 * 0.76f};
		float[] tube = {0.024f, 0.018f, 0.014f};
		float[][] col = {p.c1, p.c2, p.c1};
		for (int i = 0; i < 3; i++) {
			float[] u = axis(fr[i], planes[i][0]);
			float[] v = axis(fr[i], planes[i][1]);
			g.ringTube(p.x, cy, p.z, u, v, rad[i], tube[i] * p.sc, 64, 5, col[i], 0.85f * p.a * p.gl, frac(p.t * (0.4f + 0.12f * i) + i * 0.3f), 0.5f);
			float[] r = axis(fr[i], rods[i]);
			float L = rad[i] * 1.12f;
			line(g, p.x - r[0] * L, cy - r[1] * L, p.z - r[2] * L, p.x + r[0] * L, cy + r[1] * L, p.z + r[2] * L, 0.012f * p.sc, 0.55f * p.a * p.gl, 0.55f * p.a * p.gl, p.cw);
			for (int s = -1; s <= 1; s += 2) {
				float nx = p.x + r[0] * rad[i] * s, ny = cy + r[1] * rad[i] * s, nz = p.z + r[2] * rad[i] * s;
				g.sphere(nx, ny, nz, 0.035f * p.sc, p.cw, 0.95f * p.a, 5, 8, 0.5f);
				g.glow(nx, ny, nz, 0.14f * p.sc, col[i], 0.35f * p.a * p.gl);
			}
		}
		g.bipyramid(p.x, cy, p.z, 0.07f * p.sc, 0.13f * p.sc, 0.13f * p.sc, 4, p.t * 2.5f, p.t * 1.1f, p.cw, 0.95f * p.a);
		g.glow(p.x, cy, p.z, R0 * 0.55f, p.c1, 0.12f * p.a * p.gl);
	}

	/** Сфера: светящийся шар. Тонкая оболочка, точки по спирали Фибоначчи и волна-рябь, бегущая по поверхности, пульсирующее ядро. Без колец. */
	static void sphere(EspGfx g, EspModels.P p) {
		float cy = p.y + p.h * 0.5f;
		float R = p.h * 0.5f + 0.24f;
		float breathe = 1f + 0.03f * sin(p.t * 2.2f);
		R *= breathe;
		g.sphere(p.x, cy, p.z, R, p.c1, 0.06f * p.a, 8, 14, 1.6f);
		float vl = (float) Math.sqrt(p.x * p.x + cy * cy + p.z * p.z);
		float vx = -p.x / vl, vy = -cy / vl, vz = -p.z / vl;
		float cx0 = sin(p.t * 0.37f), cy0 = cos(p.t * 0.23f) * 0.8f, cz0 = cos(p.t * 0.51f);
		float cn = (float) Math.sqrt(cx0 * cx0 + cy0 * cy0 + cz0 * cz0);
		cx0 /= cn; cy0 /= cn; cz0 /= cn;
		float front = frac(p.t * 0.3f) * 3.5f;
		int n = 88;
		for (int i = 0; i < n; i++) {
			float yy = 1f - 2f * (i + 0.5f) / n;
			float rr = (float) Math.sqrt(1f - yy * yy);
			float th = i * 2.3999632f + p.t * 0.22f;
			float dx = rr * cos(th), dz = rr * sin(th);
			float dot = dx * cx0 + yy * cy0 + dz * cz0;
			float ang = (float) Math.acos(Math.max(-1f, Math.min(1f, dot)));
			float d = (ang - front) / 0.3f;
			float k = (float) Math.exp(-d * d);
			float facing = 0.5f + 0.5f * (dx * vx + yy * vy + dz * vz);
			float al = (0.3f + 0.7f * k) * (0.35f + 0.65f * facing) * p.a * p.gl;
			float[] c = mix(i % 2 == 0 ? p.c1 : p.c2, p.cw, k * 0.8f);
			float px = p.x + dx * R, py = cy + yy * R, pz = p.z + dz * R;
			g.glow(px, py, pz, (0.03f + 0.045f * k) * p.sc, c, al);
		}
		float core = 0.2f * R * (1f + 0.12f * sin(p.t * 3.3f));
		g.sphere(p.x, cy, p.z, core, p.c1, 0.5f * p.a, 6, 10, 1.2f);
		g.glow(p.x, cy, p.z, R * 0.85f, p.c1, 0.1f * p.a * p.gl);
		g.glow(p.x, cy, p.z, core * 2.2f, p.cw, 0.28f * p.a * p.gl);
	}

	/** Магический круг на земле: вращающиеся кольца, гептаграмма, руны и поднимающиеся искры. */
	static void runeCircle(EspGfx g, EspModels.P p) {
		float y0 = p.y + 0.04f;
		float Rg = p.w * 0.5f + 0.95f;
		g.ringTube(p.x, y0, p.z, HU, HV, Rg, 0.014f * p.sc, 72, 4, p.c1, 0.9f * p.a * p.gl, frac(p.t * 0.2f), 0.55f);
		g.ringTube(p.x, y0, p.z, HU, HVN, Rg * 0.76f, 0.010f * p.sc, 60, 4, p.c2, 0.8f * p.a * p.gl, frac(p.t * 0.3f), 0.5f);
		g.ringTube(p.x, y0, p.z, HU, HV, Rg * 1.07f, 0.006f * p.sc, 72, 3, p.c1, 0.35f * p.a * p.gl, -1f, 0f);
		float phi0 = p.t * 0.25f;
		float rs = Rg * 0.76f;
		for (int k = 0; k < 7; k++) {
			int j = (k + 3) % 7;
			float a0 = phi0 + k * TAU / 7f, a1 = phi0 + j * TAU / 7f;
			int pts = 7;
			float[] x = new float[pts], y = new float[pts], z = new float[pts], w = new float[pts], a = new float[pts];
			for (int q = 0; q < pts; q++) {
				float f = q / (pts - 1f);
				x[q] = p.x + (1f - f) * cos(a0) * rs + f * cos(a1) * rs;
				z[q] = p.z + (1f - f) * sin(a0) * rs + f * sin(a1) * rs;
				y[q] = y0;
				w[q] = 0.022f * p.sc;
				a[q] = (0.35f + 0.3f * sin(p.t * 2f + k)) * p.a * p.gl * (0.5f + 0.5f * sin(3.1416f * f));
			}
			g.ribbon(x, y, z, w, a, pts, k % 2 == 0 ? p.c1 : p.c2);
		}
		float phi1 = -p.t * 0.15f;
		for (int i = 0; i < 28; i++) {
			float an = phi1 + i * TAU / 28f;
			float r0 = Rg * 0.86f;
			float r1 = Rg * (0.93f + 0.06f * hash(i, 3));
			float al = (0.3f + 0.4f * (0.5f + 0.5f * sin(p.t * 1.7f + i * 0.9f))) * p.a * p.gl;
			line(g, p.x + cos(an) * r0, y0, p.z + sin(an) * r0, p.x + cos(an) * r1, y0, p.z + sin(an) * r1, 0.014f * p.sc, al, al * 0.6f, p.cw);
		}
		for (int i = 0; i < 16; i++) {
			float f = frac(p.t * 0.4f + i * 0.37f);
			float an = i * 2.4f + p.t * 0.6f;
			float rr = Rg * (0.2f + 0.6f * hash(i, 5));
			float yy = y0 + f * p.h * 1.1f;
			float al = (float) Math.sin(3.1416f * f);
			g.glow(p.x + cos(an) * rr, yy, p.z + sin(an) * rr, 0.06f * p.sc, i % 2 == 0 ? p.c1 : p.cw, 0.65f * al * p.a * p.gl);
		}
		line(g, p.x, y0, p.z, p.x, y0 + p.h * 1.35f, p.z, 0.5f * p.sc, 0.07f * p.a * p.gl, 0f, p.c1);
		g.glow(p.x, y0, p.z, Rg * 0.8f, p.c1, 0.1f * p.a * p.gl);
	}

	/** ДНК: две спирали обвивают цель, перекладины между ними, по спирали бежит яркий импульс. */
	static void helix(EspGfx g, EspModels.P p) {
		float R = p.w * 0.5f + 0.38f;
		float y0 = p.y + 0.05f;
		float H = p.h * 1.15f;
		float turns = 2.1f;
		float ph = p.t * 1.5f;
		int pts = 44;
		float[][] sx = new float[2][pts], sy = new float[2][pts], sz = new float[2][pts];
		for (int s = 0; s < 2; s++) {
			float[] w = new float[pts], a = new float[pts];
			for (int j = 0; j < pts; j++) {
				float f = j / (pts - 1f);
				float an = ph + s * 3.1416f + f * turns * TAU;
				sx[s][j] = p.x + cos(an) * R;
				sz[s][j] = p.z + sin(an) * R;
				sy[s][j] = y0 + f * H;
				w[j] = 0.045f * p.sc;
				float pulse = 0.5f + 0.5f * sin(f * 10f - p.t * 3f);
				a[j] = (0.3f + 0.6f * pulse) * (float) Math.pow(Math.max(0.0, Math.sin(3.1416f * f)), 0.4) * p.a * p.gl;
			}
			g.ribbon(sx[s], sy[s], sz[s], w, a, pts, s == 0 ? p.c1 : p.c2);
		}
		for (int j = 2; j < pts - 1; j += 3) {
			float f = j / (pts - 1f);
			float edge = (float) Math.pow(Math.max(0.0, Math.sin(3.1416f * f)), 0.5);
			float al = 0.4f * edge * p.a * p.gl;
			line(g, sx[0][j], sy[0][j], sz[0][j], sx[1][j], sy[1][j], sz[1][j], 0.016f * p.sc, al, al, p.cw);
			g.glow(sx[0][j], sy[0][j], sz[0][j], 0.05f * p.sc, p.c1, 0.6f * edge * p.a * p.gl);
			g.glow(sx[1][j], sy[1][j], sz[1][j], 0.05f * p.sc, p.c2, 0.6f * edge * p.a * p.gl);
		}
		float f = frac(p.t * 0.35f);
		int j = Math.min(pts - 1, (int) (f * (pts - 1)));
		float al = (float) Math.sin(3.1416f * f);
		g.glow(sx[0][j], sy[0][j], sz[0][j], 0.13f * p.sc, p.cw, 0.8f * al * p.a * p.gl);
		g.glow(sx[1][pts - 1 - j], sy[1][pts - 1 - j], sz[1][pts - 1 - j], 0.13f * p.sc, p.cw, 0.8f * al * p.a * p.gl);
		g.glow(p.x, y0, p.z, R * 1.3f, p.c1, 0.08f * p.a * p.gl);
	}

	private static float[] starPos(EspModels.P p, int i, float e, float ang0) {
		float rs = 1.15f, re = p.w * 0.5f + 0.25f;
		float top = p.y + p.h + 1.9f, bot = p.y + p.h * 0.42f;
		float r = rs + (re - rs) * e;
		float ey = e * 0.55f + e * e * 0.45f;
		return new float[]{p.x + cos(ang0) * r, top + (bot - top) * ey, p.z + sin(ang0) * r};
	}

	/** Звездопад: звёзды с длинными хвостами падают на цель и вспыхивают у неё кольцом. */
	static void starfall(EspGfx g, EspModels.P p) {
		int n = 6;
		for (int i = 0; i < n; i++) {
			float cyc = p.t * 0.42f + i / (float) n;
			int idx = (int) Math.floor(cyc);
			float f = cyc - idx;
			float ang0 = i * TAU / n + idx * 1.3f + hash(idx * 7 + i, 1) * 0.8f;
			float vis = sm(0f, 0.12f, f) * (1f - sm(0.84f, 1f, f));
			float[] pos = starPos(p, i, f, ang0);
			int pts = 14;
			float[] x = new float[pts], y = new float[pts], z = new float[pts], w = new float[pts], a = new float[pts];
			for (int j = 0; j < pts; j++) {
				float gq = j / (pts - 1f);
				float ee = Math.max(0f, f - gq * 0.3f);
				float[] q = starPos(p, i, ee, ang0);
				x[j] = q[0]; y[j] = q[1]; z[j] = q[2];
				w[j] = 0.1f * (1f - gq) * p.sc;
				a[j] = 0.75f * (float) Math.pow(1f - gq, 1.6) * vis * p.a * p.gl * (f - gq * 0.3f >= 0f ? 1f : 0f);
			}
			g.ribbon(x, y, z, w, a, pts, i % 2 == 0 ? p.c1 : p.c2);
			g.bipyramid(pos[0], pos[1], pos[2], 0.04f * p.sc, 0.095f * p.sc, 0.095f * p.sc, 4, p.t * 3f + i, 0.35f, p.cw, 0.95f * vis * p.a);
			g.glow(pos[0], pos[1], pos[2], 0.17f * p.sc, p.c1, 0.55f * vis * p.a * p.gl);
			if (f > 0.82f) {
				float k = (f - 0.82f) / 0.18f;
				float[] end = starPos(p, i, 1f, ang0);
				g.ringTube(end[0], end[1], end[2], HU, HV, 0.08f + 0.4f * k, 0.01f * p.sc, 28, 3, p.cw, 0.7f * (1f - k) * p.a * p.gl, -1f, 0f);
				g.glow(end[0], end[1], end[2], 0.3f * (1f - k * 0.5f) * p.sc, p.c1, 0.5f * (1f - k) * p.a * p.gl);
			}
		}
	}

	/** Голо-куб: вращающийся контур-каркас вокруг цели, сканирующая плоскость идёт вверх-вниз и оставляет след. */
	static void holoCube(EspGfx g, EspModels.P p) {
		float hx = p.w * 0.5f + 0.28f, hy = p.h * 0.5f + 0.12f;
		float cy = p.y + p.h * 0.5f;
		float yaw = p.t * 0.5f;
		float cs = cos(yaw), sn = sin(yaw);
		float[][] c = new float[8][];
		for (int i = 0; i < 8; i++) {
			float sx = (i & 1) == 0 ? -hx : hx;
			float sy = (i & 2) == 0 ? -hy : hy;
			float sz = (i & 4) == 0 ? -hx : hx;
			c[i] = new float[]{p.x + sx * cs + sz * sn, cy + sy, p.z - sx * sn + sz * cs};
		}
		int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
		for (int[] e : edges) {
			float top = ((c[e[0]][1] + c[e[1]][1]) * 0.5f > cy) ? 1f : 0.65f;
			float al = 0.75f * top * p.a * p.gl;
			line(g, c[e[0]][0], c[e[0]][1], c[e[0]][2], c[e[1]][0], c[e[1]][1], c[e[1]][2], 0.02f * p.sc, al, al, p.c1);
		}
		for (int i = 0; i < 8; i++) {
			g.glow(c[i][0], c[i][1], c[i][2], 0.09f * p.sc, p.cw, 0.55f * p.a * p.gl);
			g.bipyramid(c[i][0], c[i][1], c[i][2], 0.022f * p.sc, 0.04f * p.sc, 0.04f * p.sc, 4, p.t * 2f + i, 0f, p.cw, 0.9f * p.a);
		}
		float phase = p.t * 1.3f;
		float dir = cos(phase);
		for (int k = 0; k < 6; k++) {
			float yy = cy - hy + (hy * 2f) * (0.5f + 0.5f * sin(phase)) - dir * k * 0.07f;
			yy = Math.max(cy - hy, Math.min(cy + hy, yy));
			float al = (k == 0 ? 0.22f : 0.14f * (1f - k / 6f)) * p.a * p.gl;
			float[] cc = {p.c1[0], p.c1[1], p.c1[2], al};
			float[][] q = new float[4][];
			int[] ci = {0, 1, 5, 4};
			float[] sxs = {-hx, hx, hx, -hx}, szs = {-hx, -hx, hx, hx};
			for (int m = 0; m < 4; m++) {
				q[m] = new float[]{p.x + sxs[m] * cs + szs[m] * sn, yy, p.z - sxs[m] * sn + szs[m] * cs};
			}
			g.quadAdd(q[0], q[1], q[2], q[3], cc, cc, cc, cc);
			if (k == 0) {
				for (int m = 0; m < 4; m++) {
					int m2 = (m + 1) % 4;
					line(g, q[m][0], q[m][1], q[m][2], q[m2][0], q[m2][1], q[m2][2], 0.02f * p.sc, 0.8f * p.a * p.gl, 0.8f * p.a * p.gl, p.cw);
				}
			}
		}
	}

	/** Нимб: двойное кольцо над головой, колышущиеся лучи света, звезда на орбите. */
	static void halo(EspGfx g, EspModels.P p) {
		float cy = p.y + p.h + 0.3f + 0.03f * sin(p.t * 2f);
		float R = 0.34f * Math.max(0.9f, p.w / 0.6f) * p.sc;
		float[][] b = EspModels.basis(0.1f * sin(p.t * 0.9f), p.t * 0.5f);
		g.ringTube(p.x, cy, p.z, b[0], b[1], R, 0.017f * p.sc, 56, 5, p.cw, 0.95f * p.a * p.gl, frac(p.t * 0.35f), 0.7f);
		g.ringTube(p.x, cy, p.z, HU, HVN, R * 1.28f, 0.008f * p.sc, 56, 4, p.c2, 0.55f * p.a * p.gl, frac(p.t * 0.25f), 0.35f);
		for (int i = 0; i < 12; i++) {
			float an = i * TAU / 12f + p.t * 0.2f;
			float wave = 0.5f + 0.5f * sin(an * 2f - p.t * 3f);
			float len = (0.18f + 0.3f * wave) * p.sc;
			float x = p.x + cos(an) * R * 1.05f, z = p.z + sin(an) * R * 1.05f;
			line(g, x, cy, z, x, cy + len, z, 0.035f * p.sc, 0.55f * p.a * p.gl * (0.4f + 0.6f * wave), 0f, i % 2 == 0 ? p.c1 : p.cw);
		}
		float oa = p.t * 1.8f;
		float ox = p.x + cos(oa) * R * 1.28f, oz = p.z + sin(oa) * R * 1.28f, oy = cy + 0.06f * sin(p.t * 3f);
		g.bipyramid(ox, oy, oz, 0.03f * p.sc, 0.07f * p.sc, 0.07f * p.sc, 4, p.t * 3f, 0.3f, p.cw, 0.95f * p.a);
		g.glow(ox, oy, oz, 0.15f * p.sc, p.c1, 0.5f * p.a * p.gl);
		g.glow(p.x, cy + 0.08f, p.z, R * 1.7f, p.c1, 0.12f * p.a * p.gl);
	}

	/** Плазма: яркие дуги-молнии с живым изломом перелетают между точками орбиты вокруг цели. */
	static void plasma(EspGfx g, EspModels.P p) {
		float cy = p.y + p.h * 0.5f;
		float Ro = p.w * 0.5f + 0.55f;
		int arcs = 5;
		for (int k = 0; k < arcs; k++) {
			float a0 = p.t * (0.9f + 0.2f * k) + k * TAU / arcs;
			float a1 = a0 + 1.2f + 0.5f * sin(p.t * 0.6f + k);
			float y0 = cy + p.h * 0.35f * sin(p.t * 0.7f + k * 1.7f);
			float y1 = cy + p.h * 0.35f * sin(p.t * 0.9f + k * 2.3f + 1f);
			int pts = 18;
			float[] x = new float[pts], y = new float[pts], z = new float[pts], w1 = new float[pts], w2 = new float[pts], aw = new float[pts], ac = new float[pts];
			float flick = 0.75f + 0.25f * sin(p.t * 17f + k * 3f);
			for (int j = 0; j < pts; j++) {
				float f = j / (pts - 1f);
				float an = a0 + (a1 - a0) * f;
				float rr = Ro + 0.16f * sin(3.1416f * f);
				float env = sin(3.1416f * f);
				float nx = 0.07f * (sin(f * 13f + p.t * 9f + k * 3f) + 0.6f * sin(f * 29f - p.t * 13f + k));
				float ny = 0.09f * (sin(f * 11f - p.t * 8f + k * 2f) + 0.5f * sin(f * 31f + p.t * 12f));
				x[j] = p.x + cos(an) * (rr + nx * env);
				z[j] = p.z + sin(an) * (rr + nx * env);
				y[j] = y0 + (y1 - y0) * f + ny * env;
				w1[j] = 0.1f * p.sc * (0.5f + 0.5f * env);
				w2[j] = 0.022f * p.sc;
				aw[j] = 0.32f * env * flick * p.a * p.gl;
				ac[j] = 0.95f * env * flick * p.a;
			}
			g.ribbon(x, y, z, w1, aw, pts, p.c1);
			g.ribbon(x, y, z, w2, ac, pts, p.cw);
			g.glow(x[0], y[0], z[0], 0.14f * p.sc, p.c2, 0.45f * flick * p.a * p.gl);
			g.glow(x[pts - 1], y[pts - 1], z[pts - 1], 0.14f * p.sc, p.c2, 0.45f * flick * p.a * p.gl);
		}
		g.glow(p.x, cy, p.z, Ro, p.c1, 0.07f * p.a * p.gl);
	}
}
