package com.flyvisual.util;

/**
 * Вторая партия предметов магазина: четыре головных и четыре спинных. Чистая геометрия без зависимости от игры.
 * Система координат та же, что у ExclusiveModels: головные от центра верха головы (перёд +Z), спинные от спины (спина в -Z).
 */
final class ExclusiveModels2 {
	private ExclusiveModels2() {
	}

	private static int mix(int a, int b, float t) {
		return Voxels.mix(a, b, Math.max(0.0f, Math.min(1.0f, t)));
	}

	private static float n3(float x, float y, float z, float f) {
		return Voxels.noise(x * f, y * f, z * f);
	}

	private static Sdf shell(float cx, float cy, float cz, float hx, float hy, float hz, float inX, float inZ) {
		return Sdf.subtract(Sdf.box(cx, cy, cz, hx, hy, hz), Sdf.box(cx, cy, cz, inX, hy + 0.5f, inZ));
	}

	/** Тор вокруг оси Y: большой радиус R, малый r. */
	private static Sdf torusY(float cx, float cy, float cz, float big, float small) {
		return (x, y, z) -> {
			float q = (float) Math.hypot(x - cx, z - cz) - big;
			return (float) Math.hypot(q, y - cy) - small;
		};
	}

	/** Цепочка капсул по точкам с плавно меняющимся радиусом. */
	private static Sdf chain(float[][] pts, float[] rad) {
		Sdf[] seg = new Sdf[pts.length - 1];
		for (int i = 0; i < seg.length; i++) {
			seg[i] = Sdf.capsule(pts[i][0], pts[i][1], pts[i][2], pts[i + 1][0], pts[i + 1][1], pts[i + 1][2], rad[i], rad[i + 1]);
		}
		return Sdf.smooth(0.012f, seg);
	}

	static VoxelPart crown() {
		Sdf band = shell(0, 0.0f, 0, 0.285f, 0.07f, 0.285f, 0.255f, 0.255f);
		Sdf[] pr = new Sdf[8];
		for (int k = 0; k < 8; k++) {
			float a = k * (float) (Math.PI / 4.0);
			float x = (float) Math.cos(a) * 0.272f, z = (float) Math.sin(a) * 0.272f;
			float h = k % 2 == 0 ? 0.22f : 0.15f;
			pr[k] = Sdf.union(Sdf.capsule(x, 0.04f, z, x, h, z, 0.036f, 0.012f), Sdf.sphere(x, h + 0.012f, z, 0.026f));
		}
		Sdf[] arch = new Sdf[12];
		for (int i = 0; i < 6; i++) {
			float a0 = i * (float) Math.PI / 6.0f, a1 = (i + 1) * (float) Math.PI / 6.0f;
			arch[i] = Sdf.capsule((float) Math.cos(a0) * 0.27f, 0.07f + (float) Math.sin(a0) * 0.2f, 0, (float) Math.cos(a1) * 0.27f, 0.07f + (float) Math.sin(a1) * 0.2f, 0, 0.02f, 0.02f);
			arch[6 + i] = Sdf.capsule(0, 0.07f + (float) Math.sin(a0) * 0.2f, (float) Math.cos(a0) * 0.27f, 0, 0.07f + (float) Math.sin(a1) * 0.2f, (float) Math.cos(a1) * 0.27f, 0.02f, 0.02f);
		}
		Sdf orb = Sdf.sphere(0, 0.3f, 0, 0.04f);
		Sdf cross = Sdf.union(Sdf.box(0, 0.37f, 0, 0.008f, 0.03f, 0.008f), Sdf.box(0, 0.38f, 0, 0.025f, 0.008f, 0.008f));
		Sdf dome = Sdf.intersect(Sdf.ellipsoid(0, 0.02f, 0, 0.25f, 0.2f, 0.25f), Sdf.box(0, 0.1f, 0, 0.3f, 0.1f, 0.3f));
		Sdf gold = Sdf.smooth(0.012f, band, Sdf.union(pr), Sdf.union(arch), orb, cross);
		Sdf gemF = Sdf.ellipsoid(0, 0.0f, 0.287f, 0.055f, 0.06f, 0.022f);
		Sdf gemL = Sdf.ellipsoid(-0.287f, 0.0f, 0.0f, 0.022f, 0.05f, 0.05f);
		Sdf gemR = Sdf.ellipsoid(0.287f, 0.0f, 0.0f, 0.022f, 0.05f, 0.05f);
		Sdf all = Sdf.union(gold, dome, gemF, gemL, gemR);
		Sdf.Paint paint = (x, y, z) -> {
			if (gemF.d(x, y, z) < 0.012f) return mix(0xC4102A, 0xFF5A6E, n3(x, y, z, 40));
			if (gemL.d(x, y, z) < 0.012f) return mix(0x1E5BD6, 0x7FD0FF, n3(x, y, z, 40));
			if (gemR.d(x, y, z) < 0.012f) return mix(0x12A04A, 0x7CF0A0, n3(x, y, z, 40));
			if (dome.d(x, y, z) < 0.0f && gold.d(x, y, z) > 0.0f) return mix(0x7A0F26, 0xB01C3C, n3(x, y, z, 30));
			if (y < 0.0f && Math.abs(y + 0.01f) > 0.052f) return mix(0xD6A92E, 0xFFE27A, 0.3f);
			float g = n3(x, y, z, 34);
			return mix(0xC9A227, 0xFFE58A, g * 0.8f + Math.max(0.0f, y) * 0.5f);
		};
		return VoxelPart.buildCell(0.017f, -0.33f, -0.1f, -0.33f, 0.33f, 0.42f, 0.33f, all, paint, 0, 0, 0, 1.0f);
	}

	static VoxelPart horns() {
		float[][] pts = {{0.14f, -0.01f, 0.08f}, {0.2f, 0.12f, 0.06f}, {0.245f, 0.27f, 0.0f}, {0.21f, 0.41f, -0.1f}, {0.13f, 0.5f, -0.2f}};
		float[] rad = {0.064f, 0.052f, 0.04f, 0.026f, 0.007f};
		Sdf horn = chain(pts, rad);
		Sdf one = Sdf.union(horn, Sdf.ellipsoid(0.14f, 0.0f, 0.08f, 0.085f, 0.04f, 0.085f));
		Sdf all = Sdf.union(one, Sdf.mirrorX(one));
		Sdf.Paint paint = (x, y, z) -> {
			float u = Math.max(0.0f, Math.min(1.0f, (y + 0.02f) / 0.5f));
			float ridge = 0.5f + 0.5f * (float) Math.sin((Math.atan2(z, Math.abs(x) - 0.2f) * 6.0) + y * 30.0);
			int c = mix(0x1B0A16, 0x8A1010, Math.min(1.0f, u * 1.6f));
			c = mix(c, 0xE6D9B8, Math.max(0.0f, u - 0.55f) * 2.4f);
			return mix(c, 0x000000, 0.15f * ridge * (1.0f - u));
		};
		return VoxelPart.buildCell(0.016f, -0.34f, -0.06f, -0.3f, 0.34f, 0.58f, 0.2f, all, paint, 0, 0, 0, 1.0f);
	}

	static VoxelPart halo() {
		Sdf ring = torusY(0, 0.38f, 0, 0.245f, 0.022f);
		Sdf inner = torusY(0, 0.38f, 0, 0.245f, 0.034f);
		Sdf[] st = new Sdf[4];
		for (int k = 0; k < 4; k++) {
			float a = k * (float) (Math.PI / 2.0) + 0.4f;
			float x = (float) Math.cos(a) * 0.245f, z = (float) Math.sin(a) * 0.245f;
			st[k] = Sdf.union(Sdf.box(x, 0.38f, z, 0.008f, 0.05f, 0.008f), Sdf.box(x, 0.38f, z, 0.05f, 0.008f, 0.008f), Sdf.box(x, 0.38f, z, 0.008f, 0.008f, 0.05f));
		}
		Sdf all = Sdf.smooth(0.01f, ring, Sdf.union(st));
		Sdf.Paint paint = (x, y, z) -> {
			float core = 1.0f - Math.min(1.0f, inner.d(x, y, z) / -0.034f);
			return mix(0xFFD76A, 0xFFFFF2, 0.35f + 0.5f * n3(x, y, z, 28) + 0.3f * (1.0f - Math.abs(y - 0.38f) / 0.03f));
		};
		return VoxelPart.buildCell(0.012f, -0.32f, 0.3f, -0.32f, 0.32f, 0.46f, 0.32f, all, paint, 0, 0, 0, 0.6f);
	}

	static VoxelPart wizard() {
		Sdf brim = Sdf.ellipsoid(0, 0.0f, 0, 0.43f, 0.03f, 0.43f);
		Sdf cone = (x, y, z) -> {
			float u = Math.max(0.0f, Math.min(1.0f, y / 0.72f));
			float cx = 0.06f * u * u, cz = -0.17f * u * u;
			float r = 0.235f * (float) Math.pow(1.0f - u, 0.92f) + 0.012f;
			float d = (float) Math.hypot(x - cx, z - cz) - r;
			return Math.max(d, Math.max(-y - 0.01f, y - 0.74f));
		};
		Sdf all = Sdf.smooth(0.02f, brim, cone);
		Sdf.Paint paint = (x, y, z) -> {
			if (y < 0.1f && y > 0.03f && Math.hypot(x, z) < 0.27f) {
				if (z > 0.15f && Math.abs(x) < 0.05f && y < 0.095f) return 0xE3B93A;
				return 0x5A2E10;
			}
			float u = Math.max(0.0f, Math.min(1.0f, y / 0.72f));
			int c = mix(0x2E1670, 0x7A4BE0, u * 0.9f + n3(x, y, z, 12) * 0.2f);
			if (y > 0.12f && Voxels.grain(x, y, z, 0.07f) > 0.93f) c = 0xFFE27A;
			float mx = x - 0.05f, my = y - 0.3f;
			if (z > 0.0f && mx * mx + my * my < 0.0022f) c = 0xF6E9A8;
			if (y < 0.0f) c = mix(c, 0x120A2C, 0.5f);
			return c;
		};
		return VoxelPart.buildCell(0.02f, -0.46f, -0.05f, -0.5f, 0.46f, 0.77f, 0.46f, all, paint, 0, 0, 0, 1.0f);
	}

	static VoxelPart katana() {
		// Вертикально: ножны от низа до цубы, рукоять над ней. При отрисовке наклоняется
		Sdf saya = Sdf.box(0, -0.06f, 0, 0.024f, 0.66f, 0.034f);
		Sdf tip = Sdf.ellipsoid(0, -0.72f, 0, 0.027f, 0.05f, 0.036f);
		Sdf tsuba = Sdf.ellipsoid(0, 0.6f, 0, 0.068f, 0.014f, 0.068f);
		Sdf tsuka = Sdf.capsule(0, 0.62f, 0, 0, 0.92f, 0, 0.026f, 0.026f);
		Sdf pommel = Sdf.ellipsoid(0, 0.94f, 0, 0.03f, 0.022f, 0.03f);
		Sdf cord = Sdf.union(Sdf.box(0.034f, 0.4f, 0.0f, 0.006f, 0.16f, 0.012f), Sdf.box(0.034f, 0.2f, 0.0f, 0.012f, 0.012f, 0.03f));
		Sdf all = Sdf.union(saya, tip, tsuba, tsuka, pommel, cord);
		Sdf.Paint paint = (x, y, z) -> {
			if (y > 0.9f) return 0xD7B24A;
			if (y > 0.62f) {
				int cell = (int) Math.floor((y + x * 1.0f) / 0.05f) + (int) Math.floor((y - x * 1.0f) / 0.05f);
				return (cell & 1) == 0 ? 0x151518 : 0xE9E7DF;
			}
			if (y > 0.585f) return mix(0xC9A227, 0xFFE27A, n3(x, y, z, 30));
			if (x > 0.026f) return 0xC21E2B;
			if (y < -0.68f || (y > 0.5f && y < 0.575f) || (y > -0.1f && y < -0.07f)) return 0xD0A93A;
			return mix(0x0B0B10, 0x2A2A38, n3(x, y, z, 18) * 0.5f + (z > 0.0f ? 0.25f : 0.0f));
		};
		return VoxelPart.buildCell(0.014f, -0.1f, -0.8f, -0.08f, 0.1f, 1.0f, 0.08f, all, paint, 0, 0, 0, 1.0f);
	}

	static VoxelPart jetpack() {
		Sdf tankL = Sdf.union(Sdf.capsule(-0.105f, -0.22f, -0.175f, -0.105f, 0.22f, -0.175f, 0.082f, 0.082f), Sdf.sphere(-0.105f, 0.23f, -0.175f, 0.082f));
		Sdf tankR = Sdf.mirrorX(tankL);
		Sdf nozL = Sdf.capsule(-0.105f, -0.3f, -0.175f, -0.105f, -0.43f, -0.175f, 0.052f, 0.07f);
		Sdf nozR = Sdf.mirrorX(nozL);
		Sdf brace = Sdf.box(0, 0.12f, -0.175f, 0.12f, 0.035f, 0.04f);
		Sdf brace2 = Sdf.box(0, -0.12f, -0.175f, 0.12f, 0.03f, 0.036f);
		Sdf panel = Sdf.box(0, 0.0f, -0.12f, 0.06f, 0.07f, 0.03f);
		Sdf strapL = Sdf.box(-0.17f, 0.1f, -0.075f, 0.016f, 0.3f, 0.016f);
		Sdf all = Sdf.union(tankL, tankR, nozL, nozR, brace, brace2, panel, Sdf.union(strapL, Sdf.mirrorX(strapL)));
		Sdf.Paint paint = (x, y, z) -> {
			if (y < -0.36f) return Math.hypot(Math.abs(x) - 0.105f, z + 0.175f) < 0.055f ? 0xFF8A1C : 0x2A2C33;
			if (y < -0.3f) return 0x2A2C33;
			if (Math.abs(x) < 0.062f && Math.abs(y) < 0.072f && z > -0.15f) {
				if (Math.abs(x - 0.03f) < 0.015f && Math.abs(y - 0.03f) < 0.015f) return 0x4CFF7A;
				if (Math.abs(x + 0.03f) < 0.015f && Math.abs(y + 0.03f) < 0.015f) return 0xFF4C4C;
				return 0x1D1F25;
			}
			if (Math.abs(x) > 0.15f) return 0x2B2018;
			if (Math.abs(y - 0.12f) < 0.036f || Math.abs(y + 0.12f) < 0.03f) return 0x3A3D46;
			if (Math.abs(y - 0.02f) < 0.03f && Math.abs(x) > 0.04f) return 0xC4202B;
			return mix(0xAEB6C4, 0xE8EDF5, n3(x, y, z, 16) * 0.5f + (z < -0.2f ? 0.0f : 0.25f));
		};
		return VoxelPart.buildCell(0.016f, -0.26f, -0.46f, -0.28f, 0.26f, 0.4f, -0.03f, all, paint, 0, 0, 0, 1.0f);
	}

	static VoxelPart quiver() {
		Sdf tube = (x, y, z) -> {
			float d = (float) Math.hypot(x, z + 0.12f) - 0.085f;
			float inner = (float) Math.hypot(x, z + 0.12f) - 0.07f;
			float cap = Math.max(d, Math.max(-y - 0.34f, y - 0.3f));
			float hollow = Math.max(inner, y - 0.4f);
			float openTop = Math.max(cap, -(Math.max(inner, y - 0.22f)));
			return y > 0.22f ? openTop : cap;
		};
		Sdf[] ar = new Sdf[5];
		for (int k = 0; k < 5; k++) {
			float a = k * 1.2566f + 0.3f;
			float x = (float) Math.cos(a) * 0.035f, z = -0.12f + (float) Math.sin(a) * 0.035f;
			float top = 0.46f + 0.07f * (k % 3);
			ar[k] = Sdf.union(Sdf.capsule(x, 0.12f, z, x, top, z, 0.008f, 0.008f), Sdf.box(x, top - 0.04f, z, 0.004f, 0.04f, 0.026f), Sdf.box(x, top - 0.04f, z, 0.026f, 0.04f, 0.004f));
		}
		Sdf bandA = Sdf.subtract(Sdf.capsule(0, -0.2f, -0.12f, 0, -0.18f, -0.12f, 0.092f, 0.092f), Sdf.capsule(0, -0.2f, -0.12f, 0, -0.18f, -0.12f, 0.08f, 0.08f));
		Sdf all = Sdf.union(tube, Sdf.union(ar), bandA);
		Sdf.Paint paint = (x, y, z) -> {
			if (y > 0.3f) {
				int k = (int) Math.floor(Math.atan2(z + 0.12f, x) * 5.0 / 6.2832);
				return (Math.abs(y - 0.5f) < 0.05f) ? ((k & 1) == 0 ? 0xC0272D : 0xF2F2F0) : 0x8A6A42;
			}
			if (y > 0.22f && Math.hypot(x, z + 0.12f) < 0.072f) return 0x2A1A10;
			if (Math.abs(y + 0.19f) < 0.02f || Math.abs(y - 0.16f) < 0.016f) return 0x3C2412;
			return mix(0x6B4423, 0x9A6B3C, n3(x, y, z, 22));
		};
		return VoxelPart.buildCell(0.014f, -0.14f, -0.36f, -0.26f, 0.14f, 0.62f, 0.02f, all, paint, 0, 0, 0, 1.0f);
	}

	private static float gearR(float ang, int teeth, float r, float depth) {
		float c = (float) Math.cos(teeth * ang);
		float t = Math.max(0.0f, Math.min(1.0f, (c + 0.1f) * 2.0f));
		return r + depth * t;
	}

	static VoxelPart gear() {
		Sdf big = (x, y, z) -> {
			float r = (float) Math.hypot(x, y);
			float ang = (float) Math.atan2(y, x);
			float d = Math.max(r - gearR(ang, 12, 0.27f, 0.045f), Math.abs(z + 0.12f) - 0.024f);
			d = Math.max(d, 0.07f - r);
			if (r > 0.12f && r < 0.22f && Math.cos(6.0f * ang) > 0.25f) d = Math.max(d, 0.05f);
			return d;
		};
		Sdf small = (x, y, z) -> {
			float cx = x - 0.24f, cy = y + 0.22f;
			float r = (float) Math.hypot(cx, cy);
			float ang = (float) Math.atan2(cy, cx);
			float d = Math.max(r - gearR(ang + 0.2f, 8, 0.12f, 0.035f), Math.abs(z + 0.095f) - 0.02f);
			return Math.max(d, 0.035f - r);
		};
		Sdf tiny = (x, y, z) -> {
			float cx = x + 0.21f, cy = y - 0.23f;
			float r = (float) Math.hypot(cx, cy);
			float ang = (float) Math.atan2(cy, cx);
			float d = Math.max(r - gearR(ang, 7, 0.085f, 0.03f), Math.abs(z + 0.15f) - 0.02f);
			return Math.max(d, 0.025f - r);
		};
		Sdf axle = Sdf.capsule(0, 0, -0.18f, 0, 0, -0.06f, 0.045f, 0.045f);
		Sdf axle2 = Sdf.capsule(0.24f, -0.22f, -0.13f, 0.24f, -0.22f, -0.07f, 0.03f, 0.03f);
		Sdf gem = Sdf.sphere(0, 0, -0.06f, 0.034f);
		Sdf all = Sdf.union(big, small, tiny, axle, axle2, gem);
		Sdf.Paint paint = (x, y, z) -> {
			if (gem.d(x, y, z) < 0.0f && z > -0.1f) return mix(0x2FD6FF, 0xB8F4FF, n3(x, y, z, 40));
			float r = (float) Math.hypot(x, y);
			float g = n3(x, y, z, 26);
			int brass = mix(0x9A6B22, 0xE9BA5A, g * 0.8f + (z > -0.1f ? 0.2f : 0.0f));
			if (r < 0.09f) brass = mix(brass, 0x5A3A12, 0.4f);
			if (Math.abs(r - 0.255f) < 0.012f) brass = mix(brass, 0xFFE9A0, 0.5f);
			return brass;
		};
		return VoxelPart.buildCell(0.014f, -0.37f, -0.37f, -0.2f, 0.37f, 0.37f, -0.02f, all, paint, 0, 0, 0, 1.0f);
	}
}
