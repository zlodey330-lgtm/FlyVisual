package com.flyvisual.util;

/**
 * Маски. Система координат: начало в центре головы, лицо смотрит в +Z, голова это куб со стороной 0.5
 * (x, y, z от -0.25 до 0.25), глаза на высоте y = -0.03. Внешний слой скина (волосы, шапка) доходит до 0.28,
 * поэтому всё, что носится на лице, начинается не ближе z = 0.285 и не лезет в голову ни на одном скине.
 * <p>
 * Каждая маска состоит из частей:
 * front: лицевая часть, масштабируется вокруг точки на уровне глаз на плоскости лица (поэтому при любом размере
 * она остаётся прижатой к лицу и не проваливается в голову, форма и пропорции сохраняются);
 * band: ремешок вокруг головы, всегда настоящего размера (держит маску на голове);
 * glow: светящиеся детали (рисуются без затенения);
 * extra: качающаяся деталь (перо), поворачивается вокруг своей точки.
 */
public final class MaskModels {
	public static final String[] NAMES = {"Робот-визор", "Череп", "Они", "Кибер-респиратор", "Эндер", "Золотая венецианская"};
	public static final int VISOR = 0, SKULL = 1, ONI = 2, CYBER = 3, ENDER = 4, GOLD = 5;

	/** Плоскость лица и точка масштабирования. */
	public static final float FACE = 0.285f;
	public static final float PIVOT_Y = -0.03f;
	private static final float CELL = 0.02f;

	public static final class Mask {
		public VoxelPart front;
		public VoxelPart band;
		public VoxelPart glow;
		public VoxelPart extra;
		public float ex;
		public float ey;
		public float ez;
		/** Меньше этого размера маска не уменьшается (чтобы не уходить в голову). */
		public float minScale = 0.7f;
		/** Центр маски для вращающихся деталей. */
		public float orbitY;
	}

	private static final Mask[] CACHE = new Mask[NAMES.length];

	private MaskModels() {
	}

	public static Mask get(int index) {
		int i = Math.max(0, Math.min(NAMES.length - 1, index));
		if (CACHE[i] == null) {
			CACHE[i] = switch (i) {
				case SKULL -> skull();
				case ONI -> oni();
				case CYBER -> cyber();
				case ENDER -> ender();
				case GOLD -> gold();
				default -> visor();
			};
		}
		return CACHE[i];
	}

	// ---------- Помощники ----------

	private static float len(float a, float b) {
		return (float) Math.sqrt(a * a + b * b);
	}

	private static float len(float a, float b, float c) {
		return (float) Math.sqrt(a * a + b * b + c * c);
	}

	private static float cl(float v) {
		return v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);
	}

	/** Скруглённый брусок. */
	private static Sdf rb(float cx, float cy, float cz, float hx, float hy, float hz, float r) {
		Sdf b = Sdf.box(cx, cy, cz, hx - r, hy - r, hz - r);
		return (x, y, z) -> b.d(x, y, z) - r;
	}

	/** Цилиндр вдоль Z. */
	private static Sdf cylZ(float cx, float cy, float r, float z0, float z1) {
		return (x, y, z) -> Math.max(len(x - cx, y - cy) - r, Math.max(z0 - z, z - z1));
	}

	/** Остаётся только z > z0. */
	private static Sdf above(Sdf s, float z0) {
		return (x, y, z) -> Math.max(s.d(x, y, z), z0 - z);
	}

	private static Sdf headBox(float h) {
		return Sdf.box(0, 0, 0, h, h, h);
	}

	private static VoxelPart fine(float x0, float y0, float z0, float x1, float y1, float z1, Sdf s, Sdf.Paint p) {
		return VoxelPart.buildCell(CELL, x0, y0, z0, x1, y1, z1, s, p, 0, 0, 0, 1.0f);
	}

	private static VoxelPart fine(float x0, float y0, float z0, float x1, float y1, float z1, Sdf s, Sdf.Paint p, float cell) {
		return VoxelPart.buildCell(cell, x0, y0, z0, x1, y1, z1, s, p, 0, 0, 0, 1.0f);
	}

	/** Ремешок вокруг головы: квадратное кольцо на высоте y толщиной th и шириной по вертикали hh. */
	private static Sdf strap(float y, float hh, float th, float rad) {
		return (x, y2, z) -> {
			float d = Math.max(Math.abs(x), Math.abs(z)) - rad;
			return Math.max(Math.abs(d) - th, Math.abs(y2 - y) - hh);
		};
	}

	private static int grain(int c, float x, float y, float z, float amp) {
		return Voxels.lum(c, 1.0f - amp + 2.0f * amp * Voxels.grain(x, y, z, 0.03f));
	}

	// ---------- Робот-визор (3D-очки с мини-игрой) ----------

	/** Размеры экрана мини-игры (общие с MarioScreen). */
	public static final float SCREEN_W = 0.15f;
	public static final float SCREEN_H = 0.1f;
	public static final float SCREEN_Z = 0.3595f;

	private static Mask visor() {
		Mask m = new Mask();
		m.minScale = 0.7f;
		float lensX = 0.185f;

		Sdf frame = rb(0, 0, 0.318f, 0.292f, 0.108f, 0.033f, 0.03f);
		Sdf brow = rb(0, 0.112f, 0.325f, 0.275f, 0.03f, 0.04f, 0.02f);
		Sdf housing = rb(0, 0, 0.338f, 0.108f, 0.105f, 0.04f, 0.025f);
		Sdf ringL = cylZ(-lensX, 0, 0.088f, 0.292f, 0.385f);
		Sdf ringR = cylZ(lensX, 0, 0.088f, 0.292f, 0.385f);
		Sdf podL = rb(-0.3f, 0.0f, 0.2f, 0.035f, 0.085f, 0.115f, 0.02f);
		Sdf podR = rb(0.3f, 0.0f, 0.2f, 0.035f, 0.085f, 0.115f, 0.02f);
		Sdf nose = rb(0, -0.115f, 0.32f, 0.04f, 0.03f, 0.03f, 0.015f);
		Sdf antenna = Sdf.capsule(0.318f, 0.07f, 0.14f, 0.335f, 0.25f, 0.1f, 0.012f, 0.007f);
		Sdf tip = Sdf.sphere(0.335f, 0.262f, 0.1f, 0.022f);
		Sdf body = Sdf.smooth(0.02f, frame, brow, housing, ringL, ringR, nose);
		Sdf all = Sdf.union(body, podL, podR, antenna, tip);
		// Углубления: линзы и экран
		Sdf lensCutL = cylZ(-lensX, 0, 0.064f, 0.352f, 0.6f);
		Sdf lensCutR = cylZ(lensX, 0, 0.064f, 0.352f, 0.6f);
		Sdf sc = (x, y, z) -> Math.max(Math.abs(x) - (SCREEN_W / 2 + 0.008f), Math.max(Math.abs(y) - (SCREEN_H / 2 + 0.008f), 0.3585f - z));
		Sdf s = (x, y, z) -> Math.max(all.d(x, y, z), -Math.min(Math.min(lensCutL.d(x, y, z), lensCutR.d(x, y, z)), sc.d(x, y, z)));
		Sdf.Paint paint = (x, y, z) -> {
			float ax = Math.abs(x);
			// линзы
			float ld = len(ax - lensX, y);
			if (z > 0.335f && ld < 0.07f) {
				float g = cl(0.5f - y * 4.0f);
				int c = Voxels.mix(0x0B5A78, 0x39E0FF, g * 0.8f);
				if ((x - (x < 0 ? -lensX : lensX)) * 0.9f - y * 1.0f > 0.025f && ld < 0.05f && (x - (x < 0 ? -lensX : lensX)) - y * 0.9f < 0.045f) c = 0xE8FDFF;
				return c;
			}
			// экран мини-игры (подложка)
			if (z > 0.35f && ax < SCREEN_W / 2 + 0.008f && Math.abs(y) < SCREEN_H / 2 + 0.008f) return 0x05060A;
			// кольца вокруг линз
			if (ld < 0.082f && z > 0.33f) return ld > 0.074f ? 0xFF8A1E : 0x8C95A3;
			// оранжевая полоса на брови
			if (y > 0.118f && z > 0.3f) return 0xFF8A1E;
			if (y > 0.1f && y < 0.118f && z > 0.34f) return 0x1C1F26;
			// боковые блоки
			if (ax > 0.255f) {
				if (Math.abs(y - 0.02f) < 0.012f && z > 0.12f && z < 0.28f) return 0x39E0FF;
				if (z > 0.285f && y > 0.03f) return 0xE03030;
				return grain(0x252932, x, y, z, 0.07f);
			}
			// корпус моста
			if (ax < 0.112f && z > 0.34f) {
				if (Math.abs(y) > 0.088f) return 0xFF8A1E;
				return grain(0x3C4250, x, y, z, 0.06f);
			}
			// антенна
			if (x > 0.3f && y > 0.1f) return z < 0.12f && y > 0.24f ? 0xFF3030 : 0x8A93A0;
			// болты
			if ((Math.abs(ax - 0.265f) < 0.012f) && Math.abs(Math.abs(y) - 0.07f) < 0.012f && z > 0.33f) return 0xD0A63A;
			return grain(0x2E323C, x, y, z, 0.08f);
		};
		m.front = fine(-0.4f, -0.2f, 0.05f, 0.4f, 0.31f, 0.42f, s, paint);

		// Светящиеся детали: красная полоса под линзами и огоньки на боках
		Sdf strip = (x, y, z) -> Math.max(Math.max(Math.abs(x) - 0.215f, Math.abs(y + 0.098f) - 0.007f), Math.abs(z - 0.348f) - 0.006f);
		Sdf led = Sdf.union(Sdf.sphere(0.337f, 0.037f, 0.29f, 0.01f), Sdf.sphere(-0.337f, 0.037f, 0.29f, 0.01f));
		Sdf gs = Sdf.union(strip, led);
		m.glow = fine(-0.4f, -0.2f, 0.1f, 0.4f, 0.1f, 0.4f, gs, (x, y, z) -> Math.abs(y + 0.098f) < 0.05f ? 0xFF3A2A : 0xFF6A4A, 0.014f);

		// Ремешок
		Sdf band = (x, y, z) -> Math.max(strap(0.0f, 0.05f, 0.013f, 0.298f).d(x, y, z), z - 0.225f);
		m.band = fine(-0.35f, -0.08f, -0.35f, 0.35f, 0.08f, 0.35f, band,
				(x, y, z) -> grain(Math.abs(y) < 0.01f ? 0x3A3F4B : 0x16181D, x, y, z, 0.1f));
		return m;
	}

	// ---------- Череп ----------

	private static Mask skull() {
		Mask m = new Mask();
		m.minScale = 0.9f;
		Sdf cranium = Sdf.ellipsoid(0, 0.045f, -0.015f, 0.328f, 0.34f, 0.375f);
		Sdf crown = (x, y, z) -> Math.max(cranium.d(x, y, z), -0.1f - y);
		Sdf face = above(Sdf.ellipsoid(0, -0.11f, 0.08f, 0.255f, 0.2f, 0.3f), 0.0f);
		Sdf cheekL = Sdf.sphere(-0.185f, -0.065f, 0.27f, 0.085f);
		Sdf cheekR = Sdf.sphere(0.185f, -0.065f, 0.27f, 0.085f);
		Sdf jaw = above(Sdf.ellipsoid(0, -0.215f, 0.075f, 0.215f, 0.08f, 0.285f), 0.0f);
		Sdf browRidge = Sdf.capsule(-0.19f, 0.045f, 0.335f, 0.19f, 0.045f, 0.335f, 0.03f, 0.03f);
		Sdf teethUp = rb(0, -0.15f, 0.318f, 0.165f, 0.036f, 0.04f, 0.012f);
		Sdf teethLo = rb(0, -0.232f, 0.308f, 0.15f, 0.034f, 0.04f, 0.012f);
		Sdf shell = Sdf.smooth(0.05f, crown, face, cheekL, cheekR, jaw, browRidge);
		Sdf outer = Sdf.union(shell, teethUp, teethLo);
		Sdf head = headBox(0.282f);
		Sdf hollow = (x, y, z) -> Math.max(outer.d(x, y, z), -head.d(x, y, z));
		// Глазницы, нос, щели между зубами
		Sdf sockL = Sdf.ellipsoid(-0.115f, -0.02f, 0.39f, 0.072f, 0.066f, 0.085f);
		Sdf sockR = Sdf.ellipsoid(0.115f, -0.02f, 0.39f, 0.072f, 0.066f, 0.085f);
		Sdf noseA = Sdf.ellipsoid(-0.022f, -0.1f, 0.4f, 0.024f, 0.05f, 0.09f);
		Sdf noseB = Sdf.ellipsoid(0.022f, -0.1f, 0.4f, 0.024f, 0.05f, 0.09f);
		Sdf noseC = Sdf.ellipsoid(0, -0.075f, 0.4f, 0.018f, 0.03f, 0.09f);
		Sdf s = (x, y, z) -> {
			float d = hollow.d(x, y, z);
			float cut = Math.min(Math.min(sockL.d(x, y, z), sockR.d(x, y, z)), Math.min(noseA.d(x, y, z), Math.min(noseB.d(x, y, z), noseC.d(x, y, z))));
			d = Math.max(d, -cut);
			// щели между зубами
			if (z > 0.3f && y < -0.115f && y > -0.27f) {
				float tx = Math.abs(((x + 0.2f) % 0.0475f + 0.0475f) % 0.0475f - 0.02375f);
				if (tx > 0.0205f && Math.abs(x) < 0.18f) d = Math.max(d, -(tx - 0.0205f) + 0.0f - 0.005f);
				// линия между рядами
				if (Math.abs(y + 0.19f) < 0.004f && Math.abs(x) < 0.17f && z > 0.3f) d = Math.max(d, -0.004f);
			}
			return d;
		};
		Sdf.Paint paint = (x, y, z) -> {
			float ax = Math.abs(x);
			// глазницы: тёмные с красными зрачками
			float dl = Math.min(sockL.d(x, y, z), sockR.d(x, y, z));
			if (dl < 0.012f) {
				float px = ax - 0.115f;
				if (len(px, y + 0.02f) < 0.02f && z > 0.29f) return 0xFF3A2A;
				return 0x0B0A0E;
			}
			float dn = Math.min(noseA.d(x, y, z), Math.min(noseB.d(x, y, z), noseC.d(x, y, z)));
			if (dn < 0.01f) return 0x0B0A0E;
			// зубы
			if (z > 0.29f && y < -0.115f && y > -0.27f && ax < 0.185f) {
				if (Math.abs(y + 0.19f) < 0.006f) return 0x1C1814;
				float tx = Math.abs(((x + 0.2f) % 0.0475f + 0.0475f) % 0.0475f - 0.02375f);
				if (tx > 0.0198f) return 0x241E18;
				return grain(0xF4EEDB, x, y, z, 0.05f);
			}
			// кость: желтеет книзу и темнеет в углублениях
			float yel = cl((0.1f - y) * 1.6f);
			int c = Voxels.mix(0xEFE9D6, 0xCBB98E, yel);
			float edge = Math.min(dl, dn);
			if (edge < 0.045f) c = Voxels.mix(c, 0x8E7D5C, (0.045f - edge) / 0.045f * 0.7f);
			// трещины на куполе
			if (y > 0.0f) {
				float n = Voxels.noise(x * 8.0f, y * 8.0f, z * 8.0f);
				if (Math.abs(n - 0.5f) < 0.022f) c = 0x6B5A3E;
				float n2 = Voxels.noise(x * 4.0f + 7.0f, y * 4.0f, z * 4.0f);
				if (Math.abs(n2 - 0.55f) < 0.012f && y > 0.12f) c = 0x7C6B4C;
			}
			// швы черепа
			if (y > 0.15f && Math.abs(x) < 0.012f) c = Voxels.mix(c, 0x8E7D5C, 0.7f);
			return grain(c, x, y, z, 0.06f);
		};
		m.front = fine(-0.4f, -0.34f, -0.42f, 0.4f, 0.42f, 0.45f, s, paint);
		return m;
	}

	// ---------- Они ----------

	private static Mask oni() {
		Mask m = new Mask();
		m.minScale = 0.7f;
		Sdf plate = above(Sdf.ellipsoid(0, -0.02f, 0.1f, 0.36f, 0.34f, 0.28f), FACE - 0.005f);
		Sdf browL = Sdf.capsule(-0.235f, 0.1f, 0.33f, -0.03f, 0.04f, 0.37f, 0.034f, 0.03f);
		Sdf browR = Sdf.capsule(0.235f, 0.1f, 0.33f, 0.03f, 0.04f, 0.37f, 0.034f, 0.03f);
		Sdf noseB = Sdf.ellipsoid(0, -0.075f, 0.385f, 0.065f, 0.07f, 0.05f);
		Sdf cheekL = Sdf.sphere(-0.185f, -0.1f, 0.355f, 0.065f);
		Sdf cheekR = Sdf.sphere(0.185f, -0.1f, 0.355f, 0.065f);
		Sdf hornL = Sdf.union(Sdf.capsule(-0.12f, 0.2f, 0.33f, -0.19f, 0.34f, 0.3f, 0.048f, 0.034f),
				Sdf.capsule(-0.19f, 0.34f, 0.3f, -0.215f, 0.5f, 0.33f, 0.034f, 0.016f),
				Sdf.capsule(-0.215f, 0.5f, 0.33f, -0.19f, 0.58f, 0.39f, 0.016f, 0.004f));
		Sdf hornR = Sdf.union(Sdf.capsule(0.12f, 0.2f, 0.33f, 0.19f, 0.34f, 0.3f, 0.048f, 0.034f),
				Sdf.capsule(0.19f, 0.34f, 0.3f, 0.215f, 0.5f, 0.33f, 0.034f, 0.016f),
				Sdf.capsule(0.215f, 0.5f, 0.33f, 0.19f, 0.58f, 0.39f, 0.016f, 0.004f));
		// клыки
		Sdf fangUL = Sdf.capsule(-0.085f, -0.165f, 0.365f, -0.09f, -0.235f, 0.38f, 0.017f, 0.004f);
		Sdf fangUR = Sdf.capsule(0.085f, -0.165f, 0.365f, 0.09f, -0.235f, 0.38f, 0.017f, 0.004f);
		Sdf fangLL = Sdf.capsule(-0.14f, -0.245f, 0.34f, -0.15f, -0.19f, 0.36f, 0.015f, 0.004f);
		Sdf fangLR = Sdf.capsule(0.14f, -0.245f, 0.34f, 0.15f, -0.19f, 0.36f, 0.015f, 0.004f);
		Sdf body = Sdf.smooth(0.03f, plate, browL, browR, noseB, cheekL, cheekR);
		Sdf all = Sdf.union(body, hornL, hornR, fangUL, fangUR, fangLL, fangLR);
		// пасть: углубление
		Sdf mouth = (x, y, z) -> {
			float a = Math.abs(x) / 0.2f;
			float yc = -0.19f + 0.05f * a * a;
			return Math.max(Math.abs(y - yc) - 0.032f * (1.0f - a * a * 0.6f), Math.max(a - 1.0f, 0.37f - z));
		};
		Sdf eyeCutL = Sdf.ellipsoid(-0.12f, -0.02f, 0.42f, 0.07f, 0.045f, 0.06f);
		Sdf eyeCutR = Sdf.ellipsoid(0.12f, -0.02f, 0.42f, 0.07f, 0.045f, 0.06f);
		Sdf s = (x, y, z) -> {
			float d = all.d(x, y, z);
			float cut = Math.min(mouth.d(x, y, z), Math.min(eyeCutL.d(x, y, z), eyeCutR.d(x, y, z)));
			return Math.max(d, -cut);
		};
		Sdf.Paint paint = (x, y, z) -> {
			float ax = Math.abs(x);
			boolean horn = y > 0.18f && z > 0.28f && ax > 0.08f && ax < 0.3f && (y > 0.22f);
			if (horn) {
				float t = cl((y - 0.2f) / 0.38f);
				return grain(Voxels.mix(0xF3E8CB, 0xB8A27A, t), x, y, z, 0.06f);
			}
			// клыки
			if (z > 0.335f && y < -0.15f && y > -0.26f && ax > 0.07f && ax < 0.16f && (Math.abs(ax - 0.087f) < 0.02f || Math.abs(ax - 0.145f) < 0.02f)) return 0xF8F2E0;
			// глаза: золотой белок с чёрным зрачком
			float de = Math.min(eyeCutL.d(x, y, z), eyeCutR.d(x, y, z));
			if (de < 0.016f) {
				float cx = ax - 0.12f;
				if (Math.abs(cx) < 0.012f && Math.abs(y + 0.02f) < 0.04f) return 0x0A0708;
				return 0xFFD84A;
			}
			// рот
			if (mouth.d(x, y, z) < 0.012f) return 0x1A0507;
			// чёрные брови и полосы на щеках
			float bl = Math.min(browL.d(x, y, z), browR.d(x, y, z));
			if (bl < 0.002f && y > 0.03f) return 0x14090A;
			if (z > 0.3f && ax > 0.17f && ax < 0.3f && Math.abs((y + 0.05f) * 6.0f - (ax - 0.17f) * 4.0f) % 1.0f < 0.16f && y < 0.0f) return 0x2A0A0C;
			// золотые клёпки
			if (z > 0.33f && len(ax - 0.27f, y - 0.07f) < 0.014f) return 0xF2C23A;
			float t = cl((0.2f - y) * 1.4f);
			int c = Voxels.mix(0xD8302A, 0x7A0F12, t);
			float edge = cl(ax / 0.34f);
			c = Voxels.mix(c, 0x5A0B0F, edge * edge * 0.6f);
			// кракелюр лака
			float n = Voxels.noise(x * 14.0f, y * 14.0f, z * 14.0f);
			if (Math.abs(n - 0.5f) < 0.012f) c = Voxels.lum(c, 0.7f);
			return grain(c, x, y, z, 0.07f);
		};
		m.front = fine(-0.42f, -0.34f, 0.2f, 0.42f, 0.62f, 0.45f, s, paint);

		Sdf band = (x, y, z) -> Math.max(strap(0.06f, 0.035f, 0.012f, 0.298f).d(x, y, z), z - 0.2f);
		m.band = fine(-0.35f, 0.0f, -0.35f, 0.35f, 0.13f, 0.35f, band,
				(x, y, z) -> grain(0x8C1318, x, y, z, 0.1f));
		return m;
	}

	// ---------- Кибер-респиратор ----------

	private static Mask cyber() {
		Mask m = new Mask();
		m.minScale = 0.7f;
		Sdf lower = rb(0, -0.15f, 0.328f, 0.255f, 0.118f, 0.043f, 0.035f);
		Sdf snout = rb(0, -0.125f, 0.375f, 0.1f, 0.1f, 0.04f, 0.025f);
		Sdf chin = rb(0, -0.245f, 0.34f, 0.15f, 0.03f, 0.05f, 0.02f);
		Sdf cartL = cylZ(-0.2f, -0.14f, 0.078f, 0.3f, 0.435f);
		Sdf cartR = cylZ(0.2f, -0.14f, 0.078f, 0.3f, 0.435f);
		Sdf visor = rb(0, 0.0f, 0.315f, 0.272f, 0.052f, 0.03f, 0.022f);
		Sdf pods = Sdf.union(rb(-0.29f, 0.0f, 0.2f, 0.03f, 0.05f, 0.1f, 0.015f), rb(0.29f, 0.0f, 0.2f, 0.03f, 0.05f, 0.1f, 0.015f));
		Sdf hoseL = Sdf.capsule(-0.265f, -0.15f, 0.3f, -0.3f, -0.1f, 0.1f, 0.016f, 0.016f);
		Sdf hoseR = Sdf.capsule(0.265f, -0.15f, 0.3f, 0.3f, -0.1f, 0.1f, 0.016f, 0.016f);
		Sdf all = Sdf.smooth(0.015f, lower, snout, chin, visor);
		Sdf solid = Sdf.union(all, cartL, cartR, pods, hoseL, hoseR);
		// вентиляционные щели и кольцевые канавки картриджей
		Sdf s = (x, y, z) -> {
			float d = solid.d(x, y, z);
			if (z > 0.395f && Math.abs(x) < 0.08f) {
				float yy = ((y + 0.125f) % 0.034f + 0.034f) % 0.034f;
				if (yy < 0.011f && Math.abs(y + 0.125f) < 0.08f) d = Math.max(d, -0.005f - (0.011f - yy) * 0.0f);
			}
			float rl = Math.min(len(x + 0.2f, y + 0.14f), len(x - 0.2f, y + 0.14f));
			if (z > 0.405f && rl > 0.048f && rl < 0.056f) d = Math.max(d, -0.004f);
			return d;
		};
		Sdf.Paint paint = (x, y, z) -> {
			float ax = Math.abs(x);
			float rl = Math.min(len(x + 0.2f, y + 0.14f), len(x - 0.2f, y + 0.14f));
			if (z > 0.3f && rl < 0.08f) {
				if (rl < 0.03f && z > 0.425f) return 0x1A1D23;
				if (rl > 0.048f && rl < 0.058f) return 0x1A1D23;
				return grain(rl > 0.066f ? 0x8A94A2 : 0x4C5562, x, y, z, 0.07f);
			}
			// визор: тёмное стекло
			if (Math.abs(y) < 0.052f && z > 0.325f && ax < 0.275f) return Math.abs(y) < 0.04f ? 0x07151C : 0x20252E;
			if (z > 0.39f && ax < 0.1f && y < -0.02f && y > -0.23f) {
				float yy = ((y + 0.125f) % 0.034f + 0.034f) % 0.034f;
				if (yy < 0.011f) return 0x05070A;
				return grain(0x3A414D, x, y, z, 0.07f);
			}
			if (ax > 0.26f) return y < -0.07f ? 0x20252E : grain(0x2A2F3A, x, y, z, 0.07f);
			// акцентные кромки
			if (y < -0.03f && y > -0.04f) return 0x39F0FF;
			if (Math.abs(y + 0.262f) < 0.012f && z > 0.33f) return 0x39F0FF;
			float t = cl((-y) * 2.5f);
			return grain(Voxels.mix(0x4A5260, 0x232832, t), x, y, z, 0.08f);
		};
		m.front = fine(-0.4f, -0.32f, 0.08f, 0.4f, 0.1f, 0.46f, s, paint);

		// светящиеся элементы: кромки картриджей, индикатор, световая линия на стекле
		Sdf ring = (x, y, z) -> {
			float rl = Math.min(len(x + 0.2f, y + 0.14f), len(x - 0.2f, y + 0.14f));
			return Math.max(Math.abs(rl - 0.052f) - 0.0035f, Math.abs(z - 0.4366f) - 0.004f);
		};
		Sdf core = Sdf.union(Sdf.sphere(0, -0.06f, 0.398f, 0.012f), Sdf.sphere(0.0f, -0.255f, 0.395f, 0.01f));
		m.glow = fine(-0.4f, -0.3f, 0.3f, 0.4f, 0.0f, 0.46f, Sdf.union(ring, core), (x, y, z) -> 0x39F0FF, 0.014f);

		Sdf band = (x, y, z) -> Math.max(strap(-0.04f, 0.03f, 0.013f, 0.298f).d(x, y, z), z - 0.2f);
		Sdf band2 = (x, y, z) -> Math.max(strap(0.09f, 0.025f, 0.013f, 0.298f).d(x, y, z), z - 0.22f);
		m.band = fine(-0.35f, -0.1f, -0.35f, 0.35f, 0.14f, 0.35f, Sdf.union(band, band2),
				(x, y, z) -> grain(0x1B1E24, x, y, z, 0.1f));
		return m;
	}

	// ---------- Эндер ----------

	private static Mask ender() {
		Mask m = new Mask();
		m.minScale = 0.7f;
		Sdf plate = above(Sdf.ellipsoid(0, -0.03f, 0.1f, 0.36f, 0.34f, 0.27f), FACE - 0.005f);
		Sdf browL = Sdf.capsule(-0.25f, 0.085f, 0.325f, -0.02f, 0.015f, 0.355f, 0.03f, 0.028f);
		Sdf browR = Sdf.capsule(0.25f, 0.085f, 0.325f, 0.02f, 0.015f, 0.355f, 0.03f, 0.028f);
		Sdf jawL = Sdf.capsule(-0.26f, -0.04f, 0.31f, -0.08f, -0.25f, 0.34f, 0.03f, 0.022f);
		Sdf jawR = Sdf.capsule(0.26f, -0.04f, 0.31f, 0.08f, -0.25f, 0.34f, 0.03f, 0.022f);
		Sdf spikeC = Sdf.capsule(0, 0.2f, 0.32f, 0, 0.42f, 0.3f, 0.034f, 0.004f);
		Sdf spikeL = Sdf.capsule(-0.13f, 0.19f, 0.32f, -0.21f, 0.37f, 0.27f, 0.028f, 0.004f);
		Sdf spikeR = Sdf.capsule(0.13f, 0.19f, 0.32f, 0.21f, 0.37f, 0.27f, 0.028f, 0.004f);
		Sdf all = Sdf.smooth(0.025f, plate, browL, browR, jawL, jawR);
		all = Sdf.union(all, spikeC, spikeL, spikeR);
		Sdf allF = all;
		// наклонные глазные щели и рот
		Sdf eye = (x, y, z) -> {
			float ax = Math.abs(x);
			float yc = -0.03f + 0.45f * (ax - 0.13f) * -1.0f;
			return Math.max(Math.max(Math.abs(y - yc) - 0.03f, Math.max(0.045f - ax, ax - 0.2f)), 0.30f - z);
		};
		Sdf mouth = (x, y, z) -> Math.max(Math.abs(y + 0.15f) - 0.008f, Math.max(Math.abs(x) - 0.14f, 0.31f - z));
		Sdf s = (x, y, z) -> Math.max(allF.d(x, y, z), -Math.min(eye.d(x, y, z), mouth.d(x, y, z)));
		Sdf.Paint paint = (x, y, z) -> {
			float ax = Math.abs(x);
			if (eye.d(x, y, z) < 0.016f && z > 0.29f) return 0x1A0A26;
			if (mouth.d(x, y, z) < 0.012f && z > 0.30f) return 0x3B1366;
			// зубчатые линии вокруг рта
			if (Math.abs(y + 0.15f) < 0.05f && Math.abs(x) < 0.15f && z > 0.33f) {
				float tooth = Math.abs(((x * 30.0f) % 1.0f + 1.0f) % 1.0f - 0.5f);
				if (Math.abs(y + 0.15f) * 20.0f < tooth * 1.2f) return 0x4A1D86;
			}
			if (y > 0.19f && ax < 0.24f) return Voxels.mix(0x1A0F2E, 0x6A2DB8, cl((y - 0.19f) * 4.5f));
			float n = Voxels.noise(x * 18.0f, y * 18.0f, z * 18.0f);
			int c = Voxels.mix(0x0C0912, 0x1E1030, n);
			// фиолетовые грани по краям рельефа
			float edge = Math.min(Math.min(browL.d(x, y, z), browR.d(x, y, z)), Math.min(jawL.d(x, y, z), jawR.d(x, y, z)));
			if (edge < 0.012f) c = Voxels.mix(c, 0x6A2DB8, 0.7f);
			if (ax > 0.3f) c = Voxels.mix(c, 0x3A1A66, 0.4f);
			return grain(c, x, y, z, 0.08f);
		};
		m.front = fine(-0.42f, -0.34f, 0.2f, 0.42f, 0.5f, 0.45f, s, paint);

		// Светящиеся глаза (пурпур с белой искрой) и рот
		Sdf eyeGlow = (x, y, z) -> Math.max(eye.d(x, y, z) + 0.004f, Math.abs(z - 0.31f) - 0.007f);
		Sdf mouthGlow = (x, y, z) -> Math.max(Math.max(Math.abs(y + 0.15f) - 0.004f, Math.abs(x) - 0.13f), Math.abs(z - 0.316f) - 0.005f);
		m.glow = fine(-0.4f, -0.3f, 0.3f, 0.4f, 0.1f, 0.4f, Sdf.union(eyeGlow, mouthGlow), (x, y, z) -> {
			float ax = Math.abs(x);
			if (y > -0.1f && ax > 0.07f && ax < 0.13f && Math.abs(y + 0.045f - (ax - 0.1f) * 0.45f) < 0.012f) return 0xFFFFFF;
			return y > -0.1f ? 0xE070FF : 0x9B4DFF;
		}, 0.014f);

		Sdf band = (x, y, z) -> Math.max(strap(0.03f, 0.04f, 0.012f, 0.298f).d(x, y, z), z - 0.2f);
		m.band = fine(-0.35f, -0.02f, -0.35f, 0.35f, 0.1f, 0.35f, band, (x, y, z) -> grain(0x14101C, x, y, z, 0.1f));
		m.orbitY = 0.0f;
		// парящие осколки: один маленький кристалл, рисуется три раза по орбите
		Sdf shard = (x, y, z) -> {
			float k = Math.abs(x) / 0.035f + Math.abs(y) / 0.075f + Math.abs(z) / 0.035f - 1.0f;
			return k * 0.03f;
		};
		m.extra = fine(-0.1f, -0.1f, -0.1f, 0.1f, 0.1f, 0.1f, shard, (x, y, z) -> Voxels.mix(0x6A2DB8, 0xE070FF, cl(0.5f + y * 6.0f)), 0.014f);
		return m;
	}

	// ---------- Золотая венецианская ----------

	private static Mask gold() {
		Mask m = new Mask();
		m.minScale = 0.7f;
		Sdf lobeL = Sdf.ellipsoid(-0.125f, -0.01f, 0.32f, 0.15f, 0.115f, 0.075f);
		Sdf lobeR = Sdf.ellipsoid(0.125f, -0.01f, 0.32f, 0.15f, 0.115f, 0.075f);
		Sdf bridge = rb(0, 0.01f, 0.335f, 0.07f, 0.08f, 0.045f, 0.03f);
		Sdf wingL = Sdf.union(Sdf.capsule(-0.22f, 0.055f, 0.32f, -0.3f, 0.13f, 0.25f, 0.045f, 0.025f),
				Sdf.capsule(-0.3f, 0.13f, 0.25f, -0.325f, 0.2f, 0.12f, 0.025f, 0.012f));
		Sdf wingR = Sdf.union(Sdf.capsule(0.22f, 0.055f, 0.32f, 0.3f, 0.13f, 0.25f, 0.045f, 0.025f),
				Sdf.capsule(0.3f, 0.13f, 0.25f, 0.325f, 0.2f, 0.12f, 0.025f, 0.012f));
		Sdf crest = Sdf.ellipsoid(0, 0.125f, 0.345f, 0.075f, 0.075f, 0.04f);
		Sdf nasal = Sdf.capsule(0, -0.01f, 0.34f, 0, -0.15f, 0.355f, 0.04f, 0.018f);
		Sdf ruby = Sdf.sphere(0, 0.125f, 0.382f, 0.026f);
		Sdf emL = Sdf.sphere(-0.318f, 0.185f, 0.15f, 0.016f);
		Sdf emR = Sdf.sphere(0.318f, 0.185f, 0.15f, 0.016f);
		Sdf all = Sdf.smooth(0.04f, lobeL, lobeR, bridge, wingL, wingR, crest, nasal);
		Sdf holeL = Sdf.ellipsoid(-0.125f, -0.025f, 0.36f, 0.075f, 0.048f, 0.16f);
		Sdf holeR = Sdf.ellipsoid(0.125f, -0.025f, 0.36f, 0.075f, 0.048f, 0.16f);
		Sdf s = (x, y, z) -> {
			float d = Math.max(all.d(x, y, z), -Math.min(holeL.d(x, y, z), holeR.d(x, y, z)));
			d = Math.min(d, Math.min(ruby.d(x, y, z), Math.min(emL.d(x, y, z), emR.d(x, y, z))));
			return Math.max(d, FACE - 0.012f - z);
		};
		Sdf.Paint paint = (x, y, z) -> {
			float ax = Math.abs(x);
			if (ruby.d(x, y, z) < 0.004f) return 0xE0183A;
			if (Math.min(emL.d(x, y, z), emR.d(x, y, z)) < 0.004f) return 0x1FBF6A;
			float dh = Math.min(holeL.d(x, y, z), holeR.d(x, y, z));
			if (dh < 0.02f) return 0x15100C;
			// золото с узором из завитков
			float sw = (float) Math.sin(x * 38.0f + (float) Math.sin(y * 24.0f) * 2.2f) * (float) Math.sin(y * 31.0f + x * 6.0f);
			int c = Voxels.mix(0xF0C35A, 0xFFE9A0, cl(0.5f + 0.5f * (float) Math.sin(x * 9.0f - y * 6.0f)));
			if (sw > 0.55f) c = 0xB8862C;
			if (Math.abs(sw) < 0.06f) c = 0xFFF3C4;
			// чёрный кант по контуру глаз
			if (dh < 0.038f) c = Voxels.mix(c, 0x2A1E10, 0.55f);
			if (ax > 0.28f && y > 0.1f) c = Voxels.mix(c, 0xFFF3C4, 0.3f);
			return grain(c, x, y, z, 0.05f);
		};
		m.front = fine(-0.4f, -0.2f, 0.2f, 0.4f, 0.26f, 0.42f, s, paint, 0.016f);

		// Павлинье перо у виска: стебель и «глаз»
		Sdf stalk = Sdf.capsule(0, 0, 0, 0.1f, 0.32f, -0.02f, 0.012f, 0.007f);
		Sdf feather = Sdf.ellipsoid(0.12f, 0.43f, -0.02f, 0.07f, 0.13f, 0.012f);
		Sdf pl = Sdf.union(stalk, feather);
		m.extra = VoxelPart.buildCell(0.016f, -0.1f, -0.05f, -0.1f, 0.3f, 0.65f, 0.1f, pl, (x, y, z) -> {
			if (y < 0.3f) return 0xD9A93A;
			float dx = (x - 0.12f) / 0.07f;
			float dy = (y - 0.45f) / 0.13f;
			float r = (float) Math.sqrt(dx * dx + dy * dy);
			if (r < 0.28f) return 0x1B3FA8;
			if (r < 0.48f) return 0x1AA9A0;
			if (r < 0.62f) return 0xD9A93A;
			float barb = (float) Math.sin(y * 90.0f + x * 20.0f);
			return barb > 0.0f ? 0x1F8F5A : 0x2FB07A;
		}, 0, 0, 0, 1.0f);
		m.ex = 0.275f;
		m.ey = 0.12f;
		m.ez = 0.24f;

		Sdf band = (x, y, z) -> Math.max(strap(0.0f, 0.04f, 0.012f, 0.298f).d(x, y, z), z - 0.2f);
		m.band = fine(-0.35f, -0.06f, -0.35f, 0.35f, 0.06f, 0.35f, band, (x, y, z) -> grain(0x1A1410, x, y, z, 0.1f));
		return m;
	}
}
