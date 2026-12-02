package com.flyvisual.util;

/**
 * Рюкзаки. Начало координат — середина спины игрока (на поверхности тела), ось Y вверх,
 * перёд игрока смотрит в +Z, рюкзак выступает назад (в -Z). Собраны из гладких форм, как питомцы.
 */
public final class BackpackModels {
	public static final String[] NAMES = {"Мухомор-домик", "Облачко", "Пончик", "Сундук-мимик", "Тыква-фонарик", "Кактус", "Воздушный шар", "Мешок Санты",
			"Медвежонок"};
	private static final VoxelPart[] CACHE = new VoxelPart[NAMES.length];
	private static final float V = 0.02f;

	private BackpackModels() {
	}

	public static VoxelPart get(int index) {
		int i = Math.max(0, Math.min(NAMES.length - 1, index));
		if (CACHE[i] == null) {
			CACHE[i] = switch (i) {
				case 1 -> cloud();
				case 2 -> donut();
				case 3 -> mimic();
				case 4 -> pumpkin();
				case 5 -> cactus();
				case 6 -> balloon();
				case 7 -> santaSack();
				case 8 -> bear();
				default -> mushroom();
			};
		}
		return CACHE[i];
	}

	/** Скруглённая коробка: половины размеров hx, hy, hz уже с учётом скругления r. */
	private static Sdf roundBox(float cx, float cy, float cz, float hx, float hy, float hz, float r) {
		Sdf b = Sdf.box(cx, cy, cz, hx - r, hy - r, hz - r);
		return (x, y, z) -> b.d(x, y, z) - r;
	}

	private static Sdf cylY(float cx, float cz, float r, float y0, float y1) {
		return (x, y, z) -> {
			float d = (float) Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz)) - r;
			return Math.max(d, Math.max(y0 - y, y - y1));
		};
	}

	// ---------- Общие помощники ----------

	private static float cl(float v) {
		return Math.max(0.0f, Math.min(1.0f, v));
	}

	private static float hash2(int a, int b, int seed) {
		int h = a * 374761393 + b * 668265263 + seed * 1274126177;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFF) / 65535.0f;
	}

	/** Пятна на сетке (a, b): есть ли точка внутри пятна со случайным радиусом и смещением. */
	private static boolean spot(float a, float b, float cell, float rMin, float rMax, int seed) {
		int i = (int) Math.floor(a / cell);
		int j = (int) Math.floor(b / cell);
		for (int di = -1; di <= 1; di++) {
			for (int dj = -1; dj <= 1; dj++) {
				int ci = i + di;
				int cj = j + dj;
				float cx = (ci + 0.3f + 0.4f * hash2(ci, cj, seed)) * cell;
				float cy = (cj + 0.3f + 0.4f * hash2(ci, cj, seed + 7)) * cell;
				float r = rMin + (rMax - rMin) * hash2(ci, cj, seed + 13);
				if (hash2(ci, cj, seed + 29) > 0.45f && Math.hypot(a - cx, b - cy) < r) return true;
			}
		}
		return false;
	}

	/** Треугольник вершиной вверх (up) или вниз: расстояние со знаком. */
	private static float triD(float x, float y, float cx, float cy, float s, boolean up) {
		float dy = up ? y - cy : cy - y;
		float dx = Math.abs(x - cx);
		return Math.max(-0.8f * s - dy, (1.8f * dx + dy - s) / 2.059f);
	}

	private static VoxelPart make(Sdf s, Sdf.Paint p, float x0, float x1, float y0, float y1, float z0, float z1) {
		return VoxelPart.build(0.016f, x0, y0, z0, x1, y1, z1, s, p, 0, 0, 0);
	}

	/** Тонкая лямка по бокам рюкзака: видна сбоку и сзади, чтобы вещь не висела в воздухе. */
	private static Sdf straps(float x, float y0, float y1, int unused) {
		return Sdf.mirrorX(Sdf.capsule(x, y1, -0.012f, x, y0, -0.012f, 0.016f, 0.016f));
	}

	// ---------- Мухомор-домик ----------

	private static VoxelPart mushroom() {
		Sdf stem = Sdf.smooth(0.03f, Sdf.ellipsoid(0, -0.1f, -0.12f, 0.15f, 0.2f, 0.115f),
				Sdf.ellipsoid(0, -0.29f, -0.12f, 0.18f, 0.045f, 0.14f));
		Sdf dome = Sdf.ellipsoid(0, 0.1f, -0.12f, 0.3f, 0.21f, 0.23f);
		Sdf cap = (x, y, z) -> Math.max(dome.d(x, y, z), 0.03f - y);
		Sdf rim = Sdf.ellipsoid(0, 0.045f, -0.12f, 0.3f, 0.03f, 0.23f);
		Sdf all = Sdf.smooth(0.012f, stem, cap, rim);
		Sdf.Paint paint = (x, y, z) -> {
			float n = Voxels.noise(x * 22, y * 22, z * 22);
			if (y > 0.035f && !(y < 0.075f && stemInside(x, y, z))) {
				if (y < 0.065f) {
					float g = 0.85f + 0.15f * (float) Math.sin(Math.atan2(z + 0.12f, x) * 34.0);
					return Voxels.lum(0xEBDDB5, g);
				}
				if (spot(x, z + 0.12f, 0.115f, 0.026f, 0.05f, 3) && y > 0.1f) return Voxels.lum(0xFFFFFF, 0.92f + 0.12f * n);
				return Voxels.lum(Voxels.mix(0xE0382F, 0xB5231F, cl((0.25f - y) * 3.0f)), 0.92f + 0.16f * n);
			}
			// Ножка
			if (z < -0.19f) {
				float dw = Math.max(Math.abs(x) - 0.055f, -y - 0.28f);
				boolean arch = Math.hypot(x, y + 0.14f) < 0.055f || (Math.abs(x) < 0.055f && y < -0.14f && y > -0.275f);
				if (arch) {
					float ring = (float) Math.hypot(x, y + 0.14f);
					if (Math.abs(x) > 0.045f || ring > 0.046f && y > -0.14f) return 0x4A2E18;
					if (Math.abs(x + 0.025f) < 0.003f) return 0x3A2210;
					return Voxels.lum(0x8A5A30, 0.9f + 0.2f * n);
				}
				float wd = (float) Math.hypot(x + 0.0f, y + 0.015f);
				if (wd < 0.04f) {
					if (wd > 0.033f || Math.abs(x) < 0.004f || Math.abs(y + 0.015f) < 0.004f) return 0x6B4423;
					return Voxels.mix(0xFFE27A, 0xFFB43C, cl(0.5f + (y + 0.015f) * 12.0f));
				}
			}
			float shade = 0.93f + 0.14f * n;
			return Voxels.lum(Voxels.mix(0xF1E6C8, 0xD9C79C, cl(-y * 2.0f - 0.1f)), shade);
		};
		return make(Sdf.union(all, Sdf.capsule(0.11f, 0.2f, -0.06f, 0.14f, 0.34f, -0.06f, 0.035f, 0.03f)), (x, y, z) -> {
			if (y > 0.26f && x > 0.07f) return Voxels.lum(0x7A5A48, 0.9f + 0.2f * Voxels.noise(x * 25, y * 25, z * 25));
			return paint.rgb(x, y, z);
		}, -0.36f, 0.36f, -0.36f, 0.4f, -0.4f, 0.02f);
	}

	private static boolean stemInside(float x, float y, float z) {
		return Math.hypot(x / 0.15f, (z + 0.12f) / 0.115f) < 1.0f;
	}

	// ---------- Облачко ----------

	private static VoxelPart cloud() {
		Sdf body = Sdf.smooth(0.05f,
				Sdf.ellipsoid(-0.14f, -0.06f, -0.14f, 0.13f, 0.11f, 0.12f),
				Sdf.ellipsoid(0.14f, -0.06f, -0.14f, 0.13f, 0.11f, 0.12f),
				Sdf.ellipsoid(0.0f, 0.03f, -0.15f, 0.19f, 0.15f, 0.14f),
				Sdf.ellipsoid(-0.1f, 0.12f, -0.14f, 0.1f, 0.09f, 0.09f),
				Sdf.ellipsoid(0.11f, 0.11f, -0.14f, 0.09f, 0.08f, 0.09f));
		Sdf cloud = (x, y, z) -> Math.max(body.d(x, y, z), -0.19f - y);
		// Радуга: арка с четырьмя полосами
		Sdf arc = (x, y, z) -> {
			float r = (float) Math.hypot(x, y - 0.17f);
			float d = Math.max(Math.abs(r - 0.15f) - 0.04f, Math.abs(z + 0.14f) - 0.028f);
			return Math.max(d, 0.1f - y);
		};
		Sdf drops = Sdf.union(
				Sdf.ellipsoid(-0.1f, -0.26f, -0.15f, 0.024f, 0.036f, 0.024f),
				Sdf.ellipsoid(0.02f, -0.3f, -0.15f, 0.026f, 0.04f, 0.026f),
				Sdf.ellipsoid(0.11f, -0.25f, -0.14f, 0.022f, 0.034f, 0.022f),
				Sdf.capsule(-0.1f, -0.22f, -0.15f, -0.1f, -0.235f, -0.15f, 0.004f, 0.012f));
		Sdf all = Sdf.union(cloud, arc, drops);
		int[] band = {0xE8423C, 0xF2A33A, 0xF4E04D, 0x5CBF5A, 0x4B9BE8};
		Sdf.Paint paint = (x, y, z) -> {
			if (y < -0.215f) return Voxels.lum(0x5FB4F2, 0.9f + 0.2f * cl((y + 0.31f) * 8.0f));
			float r = (float) Math.hypot(x, y - 0.17f);
			if (y > 0.1f && Math.abs(r - 0.15f) < 0.046f && Math.abs(z + 0.14f) < 0.034f && z < -0.1f - 0.0f
					&& !(Math.abs(r - 0.15f) < 0.02f && false)) {
				int b = (int) Math.min(4, Math.max(0, (r - 0.11f) / 0.0185f));
				return Voxels.lum(band[b], 0.95f + 0.1f * Voxels.noise(x * 20, y * 20, z * 20));
			}
			// Лицо на передней стороне облака
			if (z < -0.24f && y > -0.12f && y < 0.1f) {
				float ex = Math.abs(x) - 0.07f;
				if ((ex / 0.022f) * (ex / 0.022f) + ((y - 0.02f) / 0.03f) * ((y - 0.02f) / 0.03f) < 1.0f) return 0x2A3550;
				if ((Math.abs(x) - 0.12f) * (Math.abs(x) - 0.12f) + (y + 0.035f) * (y + 0.035f) < 0.028f * 0.028f) return 0xFFA9BC;
				float yc = -0.055f - 0.018f * (1.0f - (x / 0.035f) * (x / 0.035f));
				if (Math.abs(x) < 0.035f && Math.abs(y - yc) < 0.007f) return 0x2A3550;
			}
			float shade = 0.97f + 0.1f * cl((y + 0.2f) * 2.0f) - 0.08f * cl(-(z + 0.16f) * 0.0f);
			return Voxels.lum(Voxels.mix(0xDDEBFA, 0xFFFFFF, cl((y + 0.2f) * 2.2f)), shade * (0.95f + 0.1f * Voxels.noise(x * 12, y * 12, z * 12)));
		};
		return make(all, paint, -0.34f, 0.34f, -0.38f, 0.36f, -0.34f, 0.02f);
	}

	// ---------- Пончик ----------

	private static VoxelPart donut() {
		final float cz = -0.15f;
		final float R = 0.17f;
		final float r = 0.082f;
		Sdf dough = (x, y, z) -> {
			float q = (float) Math.hypot(x, y) - R;
			return (float) Math.hypot(q, z - cz) - r;
		};
		Sdf glaze = (x, y, z) -> {
			float q = (float) Math.hypot(x, y) - R;
			float d = (float) Math.hypot(q, z - cz) - (r + 0.013f);
			// Глазурь неровная: край подтекает
			float edge = cz - 0.012f + 0.03f * (float) Math.sin(Math.atan2(y, x) * 5.0) * (float) Math.cos(Math.atan2(y, x) * 3.0);
			return Math.max(d, z - edge);
		};
		Sdf bite = Sdf.sphere(0.16f, 0.12f, cz - 0.02f, 0.075f);
		Sdf all = Sdf.subtract(Sdf.smooth(0.01f, dough, glaze), bite);
		Sdf.Paint paint = (x, y, z) -> {
			float n = Voxels.noise(x * 18, y * 18, z * 18);
			float q = (float) Math.hypot(x, y) - R;
			float rr = (float) Math.hypot(q, z - cz);
			boolean glazed = z < cz - 0.015f && rr > r - 0.004f;
			float a = (float) Math.atan2(y, x);
			float edge = cz - 0.012f + 0.03f * (float) Math.sin(a * 5.0) * (float) Math.cos(a * 3.0);
			if (rr > r + 0.001f || (z < edge - 0.004f && z < cz - 0.015f)) {
				// Глазурь и посыпка
				int[] spr = {0xFFFFFF, 0xFFE14A, 0x4BC2F2, 0x7DDB5A, 0xF25C54};
				if (spot(a * 0.2f, q * 1.0f + z * 0.6f, 0.048f, 0.006f, 0.012f, 11)) {
					int ci = (int) (hash2((int) Math.floor(a * 0.2f / 0.048f), (int) Math.floor((q + z * 0.6f) / 0.048f), 5) * 5) % 5;
					return spr[ci];
				}
				float shine = 0.95f + 0.12f * cl(0.6f - Math.abs(q + 0.02f) * 6.0f);
				return Voxels.lum(Voxels.mix(0xF58AB8, 0xE86AA0, cl(0.5f + n * 0.5f)), shine);
			}
			boolean bitten = Math.hypot(x - 0.16f, y - 0.12f) < 0.1f;
			return Voxels.lum(bitten ? 0xF3DDA3 : Voxels.mix(0xD99A45, 0xC47A2C, cl(n)), 0.92f + 0.16f * n);
		};
		return make(all, paint, -0.3f, 0.3f, -0.3f, 0.3f, -0.28f, 0.02f);
	}

	// ---------- Сундук-мимик ----------

	private static VoxelPart mimic() {
		Sdf base = roundBox(0, -0.18f, -0.15f, 0.23f, 0.14f, 0.15f, 0.03f);
		Sdf lid = Sdf.smooth(0.03f, roundBox(0, 0.115f, -0.15f, 0.23f, 0.085f, 0.15f, 0.035f),
				Sdf.ellipsoid(0, 0.15f, -0.15f, 0.23f, 0.11f, 0.15f));
		Sdf lidCut = (x, y, z) -> Math.max(lid.d(x, y, z), 0.03f - y);
		Sdf inner = roundBox(0, -0.005f, -0.08f, 0.21f, 0.04f, 0.07f, 0.01f);
		Sdf teeth = Sdf.union(
				Sdf.union(tooth(-0.18f, true), tooth(-0.06f, true), tooth(0.06f, true), tooth(0.18f, true)),
				Sdf.union(tooth(-0.12f, false), tooth(0.0f, false), tooth(0.12f, false)),
				Sdf.union(tooth(-0.24f + 0.03f, false), tooth(0.21f, false)));
		Sdf tongue = Sdf.smooth(0.02f, Sdf.ellipsoid(0.07f, -0.04f, -0.31f, 0.06f, 0.014f, 0.09f), Sdf.ellipsoid(0.07f, -0.03f, -0.22f, 0.05f, 0.02f, 0.06f));
		Sdf eyes = Sdf.mirrorX(Sdf.sphere(0.1f, 0.14f, -0.28f, 0.05f));
		Sdf lock = roundBox(0, -0.1f, -0.315f, 0.035f, 0.045f, 0.02f, 0.008f);
		Sdf bands = Sdf.mirrorX(roundBox(0.16f, 0.0f, -0.15f, 0.025f, 0.29f, 0.17f, 0.008f));
		Sdf bandsCut = (x, y, z) -> Math.max(bands.d(x, y, z), Math.max(y - 0.26f, -0.33f - y));
		Sdf all = Sdf.union(Sdf.smooth(0.01f, base, lidCut), inner, teeth, tongue, eyes, lock, bandsCut);
		Sdf.Paint paint = (x, y, z) -> {
			float n = Voxels.noise(x * 18, y * 18, z * 18);
			// Глаза
			float ex = Math.abs(x) - 0.1f;
			float ed = (float) Math.sqrt(ex * ex + (y - 0.14f) * (y - 0.14f) + (z + 0.28f) * (z + 0.28f));
			if (ed < 0.053f && z < -0.27f && y > 0.09f) {
				float pd = (float) Math.hypot(ex * 1.6f, y - 0.135f);
				if (pd < 0.022f) return 0x14100E;
				if (pd < 0.03f) return 0xE6B422;
				return Voxels.lum(0xFFFDF0, 0.95f + 0.1f * n);
			}
			if (Math.abs(y + 0.01f) < 0.04f && y < 0.03f && y > -0.04f && z > -0.28f) {
				return y > 0.0f ? 0x3A0E14 : 0x4A1018;
			}
			// Язык
			if (z < -0.2f && y < -0.01f && y > -0.07f && Math.abs(x - 0.07f) < 0.062f && Math.abs(y + 0.04f) < 0.022f) {
				return Voxels.lum(0xE8647A, 0.9f + 0.2f * n);
			}
			// Зубы
			if (y > -0.045f && y < 0.035f && z < -0.255f) return Voxels.lum(0xFFF6DC, 0.9f + 0.15f * n);
			// Замок
			if (z < -0.29f && Math.abs(x) < 0.04f && y > -0.15f && y < -0.055f) {
				if (Math.abs(x) < 0.007f && y > -0.12f && y < -0.09f) return 0x2A1C08;
				return Voxels.lum(0xE8B93A, 0.9f + 0.2f * n);
			}
			// Железные полосы
			if (Math.abs(Math.abs(x) - 0.16f) < 0.026f && y > -0.33f && y < 0.26f) {
				if (spot(y, z, 0.08f, 0.012f, 0.014f, 21) || (Math.abs(y % 0.1f) < 0.008f && z < -0.28f)) return 0xB0B6C0;
				return Voxels.lum(0x5B6270, 0.9f + 0.2f * n);
			}
			// Доски
			float plank = (float) Math.abs(((y + 0.5f) * 11.0f) % 1.0f - 0.5f);
			float g = 0.86f + 0.2f * n + (plank > 0.46f ? -0.18f : 0.0f);
			return Voxels.lum(Voxels.mix(0x8C5A2E, 0x6B4220, cl(0.5f - y * 2.0f)), g);
		};
		return make(all, paint, -0.3f, 0.3f, -0.36f, 0.34f, -0.4f, 0.02f);
	}

	/** Клык: из крышки вниз (top) или из основания вверх. */
	private static Sdf tooth(float x, boolean top) {
		float z = -0.285f;
		return top ? Sdf.capsule(x, 0.032f, z, x, -0.012f, z, 0.02f, 0.002f)
				: Sdf.capsule(x, -0.044f, z, x, 0.0f, z, 0.019f, 0.002f);
	}

	// ---------- Тыква-фонарик ----------

	private static VoxelPart pumpkin() {
		final float cz = -0.17f;
		Sdf shell = (x, y, z) -> {
			float u = x;
			float w = z - cz;
			float rho = (float) Math.hypot(u, w);
			float th = (float) Math.atan2(u, w);
			float rad = 0.21f * (1.0f + 0.07f * (float) Math.cos(th * 6.0f));
			float e = (float) Math.hypot(rho / rad, y / 0.18f) - 1.0f;
			return e * 0.16f;
		};
		Sdf stem = Sdf.capsule(0.0f, 0.15f, cz, 0.03f, 0.26f, cz - 0.015f, 0.034f, 0.024f);
		Sdf vine = Sdf.capsule(0.03f, 0.255f, cz - 0.015f, 0.11f, 0.31f, cz - 0.02f, 0.012f, 0.007f);
		Sdf all = Sdf.smooth(0.02f, shell, stem);
		Sdf eyeCut = Sdf.mirrorX((x, y, z) -> Math.max(triD(x, y, 0.085f, 0.04f, 0.055f, true), z + 0.24f));
		Sdf noseCut = (x, y, z) -> Math.max(triD(x, y, 0.0f, -0.025f, 0.024f, false), z + 0.24f);
		Sdf mouthCut = (x, y, z) -> {
			float zig = Math.abs((((x + 0.5f) * 16.0f) % 2.0f) - 1.0f);
			float e = (float) Math.hypot(x / 0.125f, (y + 0.015f) / 0.085f) - 1.0f;
			return Math.max(Math.max(e * 0.06f, y - (-0.035f + 0.026f * zig)), z + 0.24f);
		};
		Sdf carved = Sdf.subtract(Sdf.subtract(Sdf.subtract(all, eyeCut), noseCut), mouthCut);
		Sdf withVine = Sdf.union(carved, vine);
		Sdf.Paint paint = (x, y, z) -> {
			float n = Voxels.noise(x * 16, y * 16, z * 16);
			if (y > 0.19f) {
				if (y > 0.25f && x > 0.04f) return Voxels.lum(0x4F9B3A, 0.9f + 0.2f * n);
				return Voxels.lum(Voxels.mix(0x6B8A2E, 0x4A5F1F, cl((y - 0.19f) * 5.0f)), 0.9f + 0.2f * n);
			}
			// Светящаяся резьба
			if (z > -0.34f && z < -0.2f) {
				boolean eye = Math.abs(x) > 0.02f && triD(Math.abs(x), y, 0.085f, 0.04f, 0.056f, true) < 0.0f;
				boolean nose = triD(x, y, 0.0f, -0.025f, 0.025f, false) < 0.0f;
				float zig = Math.abs((((x + 0.5f) * 16.0f) % 2.0f) - 1.0f);
				boolean mouth = Math.hypot(x / 0.126f, (y + 0.015f) / 0.086f) < 1.0f && y < -0.035f + 0.027f * zig;
				if (eye || nose || mouth) return Voxels.mix(0xFFE266, 0xFF9A1F, cl(0.5f - y * 4.0f + n * 0.2f));
			}
			float th = (float) Math.atan2(x, z - cz);
			float groove = 0.84f + 0.16f * (0.5f + 0.5f * (float) Math.cos(th * 6.0f));
			return Voxels.lum(Voxels.mix(0xF08A1E, 0xD2630E, cl(0.5f + n * 0.7f - y * 1.5f)), groove * (0.94f + 0.12f * n));
		};
		return make(withVine, paint, -0.32f, 0.32f, -0.28f, 0.36f, -0.42f, 0.06f);
	}

	// ---------- Кактус в горшке ----------

	private static VoxelPart cactus() {
		final float cz = -0.11f;
		Sdf pot = (x, y, z) -> {
			float t = cl((y + 0.34f) / 0.17f);
			float rad = 0.115f + 0.045f * t;
			float d = (float) Math.hypot(x, z - cz) - rad;
			return Math.max(d, Math.max(-0.34f - y, y + 0.17f));
		};
		Sdf rim = Sdf.smooth(0.01f, (x, y, z) -> Math.max((float) Math.hypot(x, z - cz) - 0.18f, Math.max(-0.205f - y, y + 0.165f)));
		Sdf body = Sdf.capsule(0, -0.15f, cz, 0, 0.22f, cz, 0.095f, 0.088f);
		Sdf armR = Sdf.smooth(0.03f, Sdf.capsule(0.07f, 0.0f, cz, 0.18f, 0.02f, cz, 0.042f, 0.04f), Sdf.capsule(0.18f, 0.02f, cz, 0.18f, 0.14f, cz, 0.04f, 0.035f));
		Sdf armL = Sdf.smooth(0.03f, Sdf.capsule(-0.07f, 0.08f, cz, -0.16f, 0.1f, cz, 0.036f, 0.034f), Sdf.capsule(-0.16f, 0.1f, cz, -0.16f, 0.2f, cz, 0.034f, 0.03f));
		Sdf plant = Sdf.smooth(0.03f, body, armR, armL);
		Sdf flower = Sdf.union(
				Sdf.ellipsoid(0.0f, 0.3f, cz - 0.0f, 0.03f, 0.03f, 0.03f),
				Sdf.ellipsoid(0.04f, 0.3f, cz, 0.032f, 0.022f, 0.022f), Sdf.ellipsoid(-0.04f, 0.3f, cz, 0.032f, 0.022f, 0.022f),
				Sdf.ellipsoid(0.0f, 0.34f, cz, 0.022f, 0.032f, 0.022f), Sdf.ellipsoid(0.0f, 0.26f, cz, 0.022f, 0.03f, 0.022f),
				Sdf.ellipsoid(0.0f, 0.3f, cz - 0.035f, 0.022f, 0.022f, 0.03f));
		Sdf all = Sdf.union(pot, rim, plant, flower);
		Sdf.Paint paint = (x, y, z) -> {
			float n = Voxels.noise(x * 18, y * 18, z * 18);
			if (y < -0.165f) {
				if (y > -0.205f && Math.hypot(x, z - cz) > 0.15f) return Voxels.lum(0xC9693A, 1.05f + 0.1f * n);
				float t = cl((y + 0.34f) / 0.17f);
				if (Math.abs(y + 0.27f) < 0.012f) return 0x3E8FD6;
				return Voxels.lum(Voxels.mix(0xB4562E, 0xD4784A, t), 0.9f + 0.2f * n);
			}
			if (y > -0.165f && y < -0.14f && Math.hypot(x, z - cz) > 0.1f) return Voxels.lum(0x4A3626, 0.9f + 0.2f * n);
			// Цветок
			float dy = y - 0.3f;
			if (y > 0.235f && Math.hypot(x, z - cz) < 0.09f && Math.abs(x) < 0.09f && (Math.abs(dy) > 0.0f)) {
				if (Math.hypot(x, dy) < 0.024f && z < cz - 0.02f) return 0xF8D847;
				return Voxels.lum(0xF76FA4, 0.92f + 0.16f * n);
			}
			// Лицо
			if (z < cz - 0.065f && Math.abs(x) < 0.08f && y > 0.0f && y < 0.16f) {
				float ex = Math.abs(x) - 0.04f;
				if (Math.hypot(ex, y - 0.1f) < 0.015f && y > 0.09f + 0.0f - 0.0f) return 0x17261A;
				if (Math.abs(ex) < 0.016f && y > 0.088f && y < 0.1f + 0.0f && Math.hypot(ex, y - 0.1f) < 0.02f) return 0x17261A;
				if (Math.hypot(ex - 0.0f, y - 0.065f) < 0.02f && Math.abs(x) > 0.045f) return 0xFF9FB4;
				if (Math.abs(x) < 0.02f && y > 0.055f && y < 0.075f && y > 0.055f + 0.9f * (Math.abs(x) - 0.0f) * 0.0f) return 0x17261A;
			}
			// Иголки и рёбра
			float th = (float) Math.atan2(x, z - cz);
			float rib = 0.86f + 0.14f * (0.5f + 0.5f * (float) Math.cos(th * 8.0f));
			if (spot(y + th * 0.08f, th * 0.1f, 0.05f, 0.004f, 0.007f, 31)) return 0xF7EFC6;
			return Voxels.lum(Voxels.mix(0x4FA05A, 0x2F7A45, cl(0.5f + n * 0.6f - y)), rib * (0.94f + 0.12f * n));
		};
		return make(all, paint, -0.3f, 0.3f, -0.36f, 0.4f, -0.34f, 0.04f);
	}

	// ---------- Воздушный шар ----------

	private static VoxelPart balloon() {
		final float cz = -0.15f;
		Sdf env = Sdf.smooth(0.05f, Sdf.ellipsoid(0, 0.14f, cz, 0.18f, 0.19f, 0.18f),
				Sdf.ellipsoid(0, -0.0f, cz, 0.11f, 0.1f, 0.11f));
		Sdf basket = roundBox(0, -0.25f, cz, 0.09f, 0.065f, 0.085f, 0.015f);
		Sdf ropes = Sdf.union(
				Sdf.capsule(0.08f, -0.19f, cz + 0.07f, 0.075f, -0.07f, cz + 0.06f, 0.006f, 0.006f),
				Sdf.capsule(-0.08f, -0.19f, cz + 0.07f, -0.075f, -0.07f, cz + 0.06f, 0.006f, 0.006f),
				Sdf.capsule(0.08f, -0.19f, cz - 0.07f, 0.075f, -0.07f, cz - 0.06f, 0.006f, 0.006f),
				Sdf.capsule(-0.08f, -0.19f, cz - 0.07f, -0.075f, -0.07f, cz - 0.06f, 0.006f, 0.006f));
		Sdf burner = Sdf.capsule(0, -0.16f, cz, 0, -0.12f, cz, 0.016f, 0.026f);
		Sdf all = Sdf.union(env, basket, ropes, burner);
		int[] col = {0xE0443B, 0xF6EDD6, 0x3C86D6, 0xF6EDD6, 0xF2B632, 0xF6EDD6};
		Sdf.Paint paint = (x, y, z) -> {
			float n = Voxels.noise(x * 18, y * 18, z * 18);
			if (y > -0.17f) {
				if (y < -0.08f && Math.hypot(x, z - cz) < 0.04f) return 0xFF9A2A;
				if (y < -0.12f) return 0x3A3A3E;
				// Полосы-«дольки» оболочки
				float th = (float) Math.atan2(x, z - cz);
				int k = (int) Math.floor((th + Math.PI) / (Math.PI * 2.0) * 6.0f) % 6;
				float edge = Math.abs((th + (float) Math.PI) / (float) (Math.PI * 2.0) * 6.0f % 1.0f - 0.5f);
				float g = (edge > 0.46f ? 0.75f : 1.0f) * (0.94f + 0.12f * n) * (0.88f + 0.2f * cl((y + 0.06f) * 3.0f));
				if (y > 0.3f) return Voxels.lum(0xFFD34A, g);
				return Voxels.lum(col[k], g);
			}
			if (y > -0.185f && Math.abs(x) > 0.065f) return 0x6B4A2A;
			// Плетёная корзина
			float wv = ((int) Math.floor(x * 40.0f) + (int) Math.floor(y * 40.0f)) % 2 == 0 ? 1.0f : 0.82f;
			if (y > -0.205f) return Voxels.lum(0x5A3C20, 0.9f + 0.2f * n);
			return Voxels.lum(Voxels.mix(0xC99252, 0xA87238, cl(n)), wv);
		};
		return make(all, paint, -0.3f, 0.3f, -0.36f, 0.36f, -0.36f, 0.02f);
	}

	private static Voxels gp() {
		return Art.grid(-0.5f, -0.55f, -0.55f, 0.5f, 0.7f, 0.1f);
	}

	private static void strap(Voxels v, int rgb) {
		v.tube(-0.25f, 0.33f, -0.012f, 0.022f, 0.25f, -0.3f, -0.012f, 0.022f, Art.tex(rgb));
	}

	private static VoxelPart santaSack() {
		Voxels v = gp();
		int red = 0xB5322B;
		Art.rbox(v, 0, -0.12f, -0.14f, 0.24f, 0.3f, 0.14f, Art.tex(red));
		Art.rbox(v, 0, 0.18f, -0.12f, 0.15f, 0.13f, 0.11f, Art.tex(0x9E2A24));
		// Завязка и подарки, торчащие сверху
		Art.ring(v, 0, 0.26f, -0.12f, 0.12f, 0.07f, 0.05f, Art.tex(0xD9A93A));
		v.box(-0.09f, 0.28f, -0.19f, 0.01f, 0.4f, -0.09f, Art.tex(0x2F8F4E));
		Art.paint(v, -0.09f, 0.28f, -0.2f, 0.01f, 0.4f, -0.18f, 0xF2C230);
		v.box(0.0f, 0.28f, -0.17f, 0.11f, 0.35f, -0.07f, Art.tex(0x2B6FD6));
		Art.paint(v, 0.04f, 0.28f, -0.18f, 0.07f, 0.35f, -0.06f, 0xF2F2F2);
		// Меховая заплатка
		Art.paint(v, -0.1f, -0.25f, -0.29f, 0.1f, -0.12f, -0.2f, 0xF5F5F5);
		return Art.part(v);
	}

	private static VoxelPart bear() {
		Voxels v = gp();
		int fur = 0x8B5A2B;
		Art.rbox(v, 0, -0.04f, -0.14f, 0.23f, 0.28f, 0.13f, Art.tex(fur));
		for (int s = -1; s <= 1; s += 2) {
			v.ellipsoid(s * 0.19f, 0.27f, -0.12f, 0.075f, 0.075f, 0.05f, Art.tex(fur));
			v.ellipsoid(s * 0.19f, 0.27f, -0.165f, 0.04f, 0.04f, 0.02f, Art.flat(0xE8C9A0));
			// Лапки
			Art.rbox(v, s * 0.2f, -0.28f, -0.1f, 0.07f, 0.07f, 0.06f, Art.tex(0x75491F));
			// Глаза
			v.box(s * 0.09f - 0.025f, 0.05f, -0.275f, s * 0.09f + 0.025f, 0.1f, -0.25f, Art.flat(0x14100E));
			v.dot(s * 0.09f + 0.012f, 0.09f, -0.28f, 0xFFFFFF);
		}
		Art.rbox(v, 0, -0.07f, -0.27f, 0.1f, 0.075f, 0.05f, Art.tex(0xE8C9A0));
		v.box(-0.025f, -0.05f, -0.325f, 0.025f, -0.01f, -0.295f, Art.flat(0x14100E));
		Art.paint(v, -0.04f, -0.12f, -0.33f, 0.04f, -0.105f, -0.28f, 0x14100E);
		strap(v, 0x5A3622);
		return Art.part(v);
	}
}
