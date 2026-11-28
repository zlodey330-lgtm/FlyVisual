package com.flyvisual.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Крылья: у каждого вида своя форма, своя раскраска и свой характер анимации.
 * Крыло собрано из частей (кости, перья, перепонки, кристаллы), каждая поворачивается вокруг своего корня,
 * поэтому крыло можно складывать, раскрывать и пускать по нему волну.
 * Описано для правого крыла (+X наружу, +Y вверх), левое получается зеркалом. Корень крыла у плеча.
 */
public final class WingModels {
	public static final String[] NAMES = {"Ангельские", "Драконьи", "Демонические", "Кристальные", "Огненные",
			"Механические", "Теневые", "Энергетические", "Мистические", "Магические"};

	/** Характер анимации: по нему WingsModule выбирает особенности движения. */
	public static final int ANGEL = 0, DRAGON = 1, DEMON = 2, CRYSTAL = 3, FIRE = 4, MECH = 5, SHADOW = 6, ENERGY = 7,
			MYSTIC = 8, MAGIC = 9;

	private static final Wing[] CACHE = new Wing[NAMES.length];

	private WingModels() {
	}

	/** Одна часть крыла. Поля настраиваются цепочкой вызовов. */
	public static final class Part {
		public final VoxelPart mesh;
		public final float ox;
		public final float oy;
		public final float oz;
		/** Угол в раскрытом состоянии (градусы, вокруг оси Z). */
		public final float spread;
		/** Насколько часть участвует в общем взмахе (0 = жёсткая кость). */
		public final float weight;
		/** Сдвиг фазы волны вдоль крыла (радианы): перья машут не все разом. */
		public float lag;
		/** Участвует ли в складывании/раскрытии. */
		public boolean folds = true;
		/** Порядковый номер для поочерёдного раскрытия. */
		public int idx;
		/** Прозрачность части (множитель). */
		public float alpha = 1.0f;
		/** Амплитуда мерцания пламени/энергии. */
		public float flicker;
		/** Парение: амплитуда покачивания вверх-вниз (блоки). */
		public float bob;
		/** Покачивание вокруг вертикали (градусы). */
		public float swing;
		/** Точка на конце части для частиц (в системе части). */
		public float tipX;
		public float tipY;

		Part(VoxelPart mesh, float ox, float oy, float oz, float spread, float weight) {
			this.mesh = mesh;
			this.ox = ox;
			this.oy = oy;
			this.oz = oz;
			this.spread = spread;
			this.weight = weight;
		}

		Part lag(float v) {
			this.lag = v;
			return this;
		}

		Part rigid() {
			this.folds = false;
			return this;
		}

		Part alpha(float v) {
			this.alpha = v;
			return this;
		}

		Part flicker(float v) {
			this.flicker = v;
			return this;
		}

		Part bob(float v, float sw) {
			this.bob = v;
			this.swing = sw;
			return this;
		}

		Part tip(float x, float y) {
			this.tipX = x;
			this.tipY = y;
			return this;
		}
	}

	public static final class Wing {
		public final List<Part> parts = new ArrayList<>();
		public int anim;
		/** Полупрозрачное (стеклянное) рисование. */
		public boolean translucent;
		/** Светящееся: полная яркость независимо от освещения. */
		public boolean glow;
		/** Аддитивное смешивание (свет складывается со сценой). */
		public boolean additive;
		public float alpha = 1.0f;
		public float restSweep = 25.0f;
		public float restUp = 12.0f;
		/** Крепление корня (в блоках от середины груди): вбок, вверх, назад. */
		public float rootX = 0.1f;
		public float rootY = 0.2f;
		public float rootZ = -0.02f;
		/** Дополнительный отступ от спины назад. */
		public float back = 0.0f;
		/** Насколько складывается на земле: 1 = всегда раскрыто. */
		public float openIdle = 0.9f;
		public float openRun = 0.7f;
		public float foldK = 0.55f;
		/** Раскрытие по очереди: задержка между частями. */
		public float stagger = 0.0f;
		/** Взмах в воздухе: амплитуда (градусы), скорость множитель, асимметрия. */
		public float flapAmp = 26.0f;
		public float flapRate = 0.7f;
		public float flapSkew = 0.0f;
		/** Покой: амплитуда и частота покачивания. */
		public float idleAmp = 3.0f;
		public float idleFreq = 1.4f;
		/** Бег: отвод назад и опускание. */
		public float sweepRun = 16.0f;
		public float upRun = -6.0f;
		/** Прыжок вверх и планирование при падении. */
		public float liftJump = 18.0f;
		public float glide = 22.0f;
		/** Покачивание в такт шагам. */
		public float stepSway = 3.0f;
		/** Пружинистое раскрытие (с «перелётом»). */
		public boolean springy;
		/** Цвет частиц (тип выбирает WingsModule по anim). */
		public float flexAmp = 0.45f;
	}

	public static Wing get(int index) {
		int i = Math.max(0, Math.min(NAMES.length - 1, index));
		if (CACHE[i] == null) {
			Wing w = switch (i) {
				case DRAGON -> dragon();
				case DEMON -> demon();
				case CRYSTAL -> crystal();
				case FIRE -> fire();
				case MECH -> mech();
				case SHADOW -> shadow();
				case ENERGY -> energy();
				case MYSTIC -> mystic();
				case MAGIC -> magic();
				default -> angel();
			};
			w.anim = i;
			for (int k = 0; k < w.parts.size(); k++) {
				w.parts.get(k).idx = k;
			}
			CACHE[i] = w;
		}
		return CACHE[i];
	}

	// ---------- Помощники ----------

	@FunctionalInterface
	private interface F {
		float f(float t);
	}

	/** Цвет по длине t (0..1) и поперечной координате u (-1..1). */
	@FunctionalInterface
	private interface P {
		int c(float t, float u, float x, float y);
	}

	private static float cl(float v) {
		return Math.max(0.0f, Math.min(1.0f, v));
	}

	/**
	 * Плоская полоса вдоль +X: ширина и изгиб задаются функциями от t. Из таких полос получаются
	 * перья, языки пламени, клинки, лучи.
	 */
	private static VoxelPart strip(float len, F wd, F cv, float th, P paint) {
		float maxW = 0.0f;
		float lo = 0.0f;
		float hi = 0.0f;
		for (int i = 0; i <= 24; i++) {
			float t = i / 24.0f;
			float w = Math.abs(wd.f(t));
			float c = cv.f(t);
			maxW = Math.max(maxW, w);
			lo = Math.min(lo, c - w);
			hi = Math.max(hi, c + w);
		}
		Sdf s = (x, y, z) -> {
			float dd = Math.max(-x, x - len);
			if (dd > 0.0f) return dd;
			float t = x / len;
			float d = Math.abs(y - cv.f(t)) - wd.f(t);
			return Math.max(d, Math.max(Math.abs(z) - th, dd));
		};
		Sdf.Paint pt = (x, y, z) -> {
			float t = cl(x / len);
			float w = Math.max(1.0e-4f, wd.f(t));
			float u = Math.max(-1.0f, Math.min(1.0f, (y - cv.f(t)) / w));
			return paint.c(t, u, x, y);
		};
		return VoxelPart.build(0.02f, -0.03f, lo - 0.04f, -th - 0.04f, len + 0.03f, hi + 0.04f, th + 0.04f, s, pt, 0, 0, 0);
	}

	private static VoxelPart bone(float len, float r0, float r1, int c0, int c1) {
		Sdf s = Sdf.capsule(0, 0, 0, len, 0, 0, r0, r1);
		Sdf.Paint paint = (x, y, z) -> Voxels.mix(c0, c1, cl(x / len));
		return VoxelPart.build(0.018f, -r0 - 0.02f, -r0 - 0.02f, -r0 - 0.02f, len + r0 + 0.02f, r0 + 0.02f, r0 + 0.02f,
				s, paint, 0, 0, 0);
	}

	/**
	 * Перепонка-клин от корня на длину len с половиной раскрыва half. Дальний край дугой внутрь (между «пальцами»),
	 * scallop = глубина выреза, rag = рваность края.
	 */
	private static VoxelPart wedge(float len, float half, float th, float scallop, float rag, int c0, int c1, int vein) {
		float tanH = (float) Math.tan(half);
		Sdf s = (x, y, z) -> {
			float k = Math.min(1.0f, Math.abs(y) / Math.max(0.01f, len * tanH));
			float edge = len * (1.0f - scallop * (1.0f - k));
			if (rag > 0.0f) edge -= rag * len * Voxels.noise(x * 9.0f, y * 9.0f, 3.0f);
			float d = Math.max(Math.abs(y) - x * tanH, x - edge);
			return Math.max(d, Math.max(Math.abs(z) - th, -x));
		};
		Sdf.Paint paint = (x, y, z) -> {
			float t = cl(x / len);
			int c = Voxels.mix(c0, c1, t);
			if (Math.abs(y) < 0.01f + x * 0.02f) c = Voxels.mix(c, vein, 0.55f);
			return Voxels.mix(c, vein, Voxels.noise(x * 18, y * 18, 0.0f) * 0.25f);
		};
		float ext = len * tanH + 0.04f;
		return VoxelPart.build(0.02f, -0.02f, -ext, -th - 0.04f, len + 0.03f, ext, th + 0.04f, s, paint, 0, 0, 0);
	}

	/** Выпуклый многоугольник (плоский): перепонка между костями и телом. */
	private static VoxelPart polygon(float[] pts, float th, int c0, int c1, float scale) {
		int n = pts.length / 2;
		float minX = 9, minY = 9, maxX = -9, maxY = -9;
		for (int i = 0; i < n; i++) {
			minX = Math.min(minX, pts[2 * i]);
			maxX = Math.max(maxX, pts[2 * i]);
			minY = Math.min(minY, pts[2 * i + 1]);
			maxY = Math.max(maxY, pts[2 * i + 1]);
		}
		Sdf s = (x, y, z) -> {
			float d = -1.0e9f;
			for (int i = 0; i < n; i++) {
				float ax = pts[2 * i];
				float ay = pts[2 * i + 1];
				float bx = pts[2 * ((i + 1) % n)];
				float by = pts[2 * ((i + 1) % n) + 1];
				float ex = bx - ax;
				float ey = by - ay;
				float l = (float) Math.sqrt(ex * ex + ey * ey);
				float nx = ey / l;
				float ny = -ex / l;
				d = Math.max(d, (x - ax) * nx + (y - ay) * ny);
			}
			return Math.max(d, Math.abs(z) - th);
		};
		final float fy0 = minY;
		final float fh = Math.max(0.01f, maxY - minY);
		Sdf.Paint paint = (x, y, z) -> Voxels.mix(c0, c1, cl((y - fy0) / fh));
		return VoxelPart.build(0.02f, minX - 0.04f, minY - 0.04f, -th - 0.04f, maxX + 0.04f, maxY + 0.04f, th + 0.04f,
				s, paint, 0, 0, 0);
	}

	/** Ромб/«воздушный змей» с центром в нуле: парящие пластины и осколки. */
	private static VoxelPart kite(float hw, float hh, float th, int edge, int core, int rune, boolean runes) {
		Sdf s = (x, y, z) -> {
			float k = (Math.abs(x) / hw + Math.abs(y) / (y > 0 ? hh : hh * 0.7f)) - 1.0f;
			return Math.max(k * Math.min(hw, hh), Math.abs(z) - th);
		};
		Sdf.Paint paint = (x, y, z) -> {
			float k = (Math.abs(x) / hw + Math.abs(y) / (y > 0 ? hh : hh * 0.7f));
			if (k > 0.78f) return edge;
			if (runes && (Math.abs(x) < 0.012f || Math.abs(y) < 0.012f) && k < 0.6f) return rune;
			return Voxels.mix(core, rune, (1.0f - k) * 0.45f);
		};
		float m = Math.max(hw, hh) + 0.04f;
		return VoxelPart.build(0.02f, -m, -m, -th - 0.04f, m, m, th + 0.04f, s, paint, 0, 0, 0);
	}

	// ---------- Ангельские ----------

	private static VoxelPart feather(float len, float w, float th, int c0, int c1, int tip) {
		Sdf e = Sdf.ellipsoid(len / 2, 0, 0, len / 2, w, th);
		Sdf.Paint paint = (x, y, z) -> {
			float t = cl(x / len);
			int c = Voxels.mix(c0, c1, t);
			if (t > 0.86f) c = Voxels.mix(c, tip, (t - 0.86f) / 0.14f);
			if (Math.abs(y) < 0.008f) c = Voxels.mix(c, 0xFFFFFF, 0.45f);
			return c;
		};
		return VoxelPart.build(0.02f, -0.03f, -w - 0.03f, -th - 0.03f, len + 0.03f, w + 0.03f, th + 0.03f, e, paint, 0, 0, 0);
	}

	private static Wing angel() {
		Wing w = new Wing();
		w.restSweep = 22.0f;
		w.restUp = 10.0f;
		w.openIdle = 0.92f;
		w.openRun = 0.8f;
		w.foldK = 0.7f;
		w.flapAmp = 22.0f;
		w.flapRate = 0.55f;
		w.flapSkew = 0.25f;
		w.idleAmp = 3.0f;
		w.idleFreq = 1.3f;
		w.sweepRun = 14.0f;
		w.upRun = -4.0f;
		w.liftJump = 16.0f;
		w.glide = 20.0f;
		w.stepSway = 2.5f;
		w.parts.add(new Part(bone(0.38f, 0.045f, 0.03f, 0xE8E8EE, 0xD0D4E0), 0, 0, 0, 40.0f, 0.0f).rigid());
		int n = 8;
		for (int i = 0; i < n; i++) {
			float f = i / (float) (n - 1);
			float spread = 38.0f - f * 118.0f;
			float len = 0.92f - 0.045f * Math.abs(i - 5);
			float zoff = (i % 2 == 0) ? -0.006f : 0.006f;
			w.parts.add(new Part(feather(len, 0.075f, 0.02f, 0xF7F7FA, 0xDDE2EE, 0xF3D88A),
					0.05f, 0.03f, zoff, spread, 1.0f).lag(f * 1.1f));
		}
		int m = 6;
		for (int i = 0; i < m; i++) {
			float f = i / (float) (m - 1);
			float spread = 56.0f - f * 90.0f;
			w.parts.add(new Part(feather(0.52f, 0.06f, 0.018f, 0xFFFFFF, 0xEEF1F8, 0xFFF1C2),
					0.16f, 0.09f, 0.016f, spread, 0.7f).lag(f * 1.1f + 0.3f));
		}
		return w;
	}

	// ---------- Драконьи и демонические: кожистые крылья ----------

	/**
	 * Скелет: плечо, локоть, запястье и пальцы-веер, между ними перепонки. Крыло лежит низко и спускается к пояснице,
	 * поэтому за спиной оно, а не над головой.
	 */
	private static void leathery(Wing w, boolean demon) {
		int boneA = demon ? 0x2C1014 : 0x20402F;
		int boneB = demon ? 0x14070A : 0x142A20;
		int memA = demon ? 0x6E0D1B : 0x1F6B49;
		int memB = demon ? 0xD1303C : 0x5CC38A;
		int vein = demon ? 0x240609 : 0x0F2A1D;
		float sc = demon ? 1.1f : 1.0f;

		// Плечо и локоть: рука идёт вверх-наружу, невысоко
		float ex = 0.27f;
		float ey = 0.16f;
		float wx = 0.56f;
		float wy = 0.27f;
		w.parts.add(new Part(bone(0.315f, 0.045f, 0.035f, boneA, boneB), 0, 0, 0, 30.7f, 0.0f).rigid());
		w.parts.add(new Part(bone(0.31f, 0.035f, 0.028f, boneA, boneB), ex, ey, 0, 20.0f, 0.0f).rigid());

		float[] ang = demon ? new float[] {58.0f, 24.0f, -10.0f, -44.0f} : new float[] {54.0f, 22.0f, -10.0f, -42.0f};
		float[] len = demon ? new float[] {0.78f, 1.0f, 0.98f, 0.78f} : new float[] {0.72f, 0.92f, 0.9f, 0.7f};
		float[] lags = {0.0f, 0.3f, 0.6f, 0.9f};
		for (int i = 0; i < 4; i++) {
			w.parts.add(new Part(bone(len[i] * sc, 0.024f, 0.008f, boneA, boneB), wx, wy, 0, ang[i], 1.0f).lag(lags[i]));
		}
		float scallop = demon ? 0.26f : 0.16f;
		float rag = demon ? 0.05f : 0.0f;
		for (int i = 0; i < 3; i++) {
			float mid = (ang[i] + ang[i + 1]) / 2.0f;
			float half = (float) Math.toRadians((ang[i] - ang[i + 1]) / 2.0f + 2.0f);
			float l = (len[i] + len[i + 1]) / 2.0f * 0.97f * sc;
			w.parts.add(new Part(wedge(l, half, 0.012f, scallop, rag, memA, memB, vein), wx, wy, -0.006f, mid, 1.0f)
					.lag((lags[i] + lags[i + 1]) / 2.0f));
		}
		// Нижняя перепонка: от последнего пальца к пояснице (рисуется в системе крыла, не вращается пальцем)
		float tx = wx + (float) Math.cos(Math.toRadians(ang[3])) * len[3] * sc * 0.96f;
		float ty = wy + (float) Math.sin(Math.toRadians(ang[3])) * len[3] * sc * 0.96f;
		float[] poly = {wx, wy, tx, ty, tx * 0.55f, ty - 0.35f, 0.02f, -0.5f, 0.02f, 0.02f};
		w.parts.add(new Part(polygon(poly, 0.012f, memB, memA, 1.0f), 0, 0, -0.006f, 0.0f, 0.55f).lag(1.0f));
		// Коготь на запястье и костяные шипы на руке
		w.parts.add(new Part(bone(0.17f, 0.03f, 0.004f, 0x3A3A38, 0xD8D0B8), wx, wy, 0, 88.0f, 0.2f).rigid());
		if (demon) {
			w.parts.add(new Part(bone(0.12f, 0.022f, 0.003f, 0x3A1A18, 0xD8C0A0), ex, ey, 0, 120.0f, 0.1f).rigid());
			for (int i = 0; i < 4; i++) {
				w.parts.add(new Part(bone(0.1f, 0.014f, 0.002f, 0x3A1A18, 0xD8C0A0),
						wx + (float) Math.cos(Math.toRadians(ang[i])) * len[i] * sc * 0.97f,
						wy + (float) Math.sin(Math.toRadians(ang[i])) * len[i] * sc * 0.97f, 0, ang[i], 1.0f).lag(lags[i]));
			}
		}
		w.restSweep = 34.0f;
		w.restUp = -6.0f;
		w.rootX = 0.08f;
		w.rootY = 0.05f;
		w.rootZ = -0.03f;
		w.back = 0.05f;
		w.openIdle = demon ? 0.62f : 0.72f;
		w.openRun = demon ? 0.5f : 0.55f;
		w.foldK = demon ? 0.5f : 0.6f;
		w.flapAmp = demon ? 36.0f : 30.0f;
		w.flapRate = demon ? 0.9f : 0.6f;
		w.flapSkew = demon ? 0.0f : 0.35f;
		w.idleAmp = demon ? 2.0f : 3.0f;
		w.idleFreq = demon ? 1.1f : 0.8f;
		w.sweepRun = 14.0f;
		w.upRun = -12.0f;
		w.liftJump = demon ? 26.0f : 20.0f;
		w.glide = demon ? 30.0f : 26.0f;
		w.stepSway = 2.0f;
		w.springy = demon;
	}

	private static Wing dragon() {
		Wing w = new Wing();
		leathery(w, false);
		return w;
	}

	private static Wing demon() {
		Wing w = new Wing();
		leathery(w, true);
		return w;
	}

	// ---------- Кристальные ----------

	/** Гранёный осколок: острый, с яркой гранью-осью и тёмной/светлой половинками. */
	private static VoxelPart shard(float len, float wmax, int c0, int c1) {
		return strip(len, t -> wmax * (t < 0.28f ? 0.3f + 0.7f * (t / 0.28f) : 1.0f - (t - 0.28f) / 0.72f), t -> 0.0f, 0.022f,
				(t, u, x, y) -> {
					int c = Voxels.mix(c0, c1, t);
					c = Voxels.lum(c, u > 0 ? 1.12f : 0.84f);
					if (Math.abs(u) < 0.1f) c = Voxels.mix(c, 0xFFFFFF, 0.6f);
					return c;
				});
	}

	private static Wing crystal() {
		Wing w = new Wing();
		w.translucent = true;
		w.alpha = 0.8f;
		w.restSweep = 22.0f;
		w.restUp = 10.0f;
		w.openIdle = 0.8f;
		w.openRun = 0.6f;
		w.foldK = 0.55f;
		w.flapAmp = 10.0f;
		w.flapRate = 0.4f;
		w.idleAmp = 2.0f;
		w.idleFreq = 1.0f;
		w.sweepRun = 20.0f;
		w.upRun = -8.0f;
		w.liftJump = 14.0f;
		w.glide = 18.0f;
		w.stepSway = 1.5f;
		w.parts.add(new Part(bone(0.3f, 0.04f, 0.03f, 0xBFEFFF, 0x7ACFF5), 0, 0, 0, 44.0f, 0.0f).rigid().alpha(0.9f));
		// Большой центральный шпиль и осколки разной длины: неровно, как кристаллическая друза
		float[] ang = {84.0f, 62.0f, 44.0f, 26.0f, 9.0f, -10.0f, -30.0f, -52.0f};
		float[] len = {0.5f, 0.78f, 1.12f, 0.8f, 1.0f, 0.62f, 0.7f, 0.4f};
		float[] wid = {0.07f, 0.09f, 0.12f, 0.085f, 0.105f, 0.075f, 0.08f, 0.06f};
		for (int i = 0; i < ang.length; i++) {
			int c0 = i % 2 == 0 ? 0x4FB8F0 : 0x7A6BF0;
			int c1 = i % 2 == 0 ? 0xE6FBFF : 0xE0D6FF;
			w.parts.add(new Part(shard(len[i], wid[i], c0, c1), 0.06f, 0.04f, (i % 2 == 0) ? -0.014f : 0.014f, ang[i], 1.0f)
					.lag(i * 0.35f).bob(0.0f, 0.0f).alpha(0.85f));
		}
		// Мелкие парящие осколки у кромки: качаются отдельно
		float[][] fr = {{0.95f, 0.75f}, {1.2f, 0.25f}, {1.05f, -0.25f}, {0.7f, 0.95f}, {1.3f, 0.6f}};
		for (int i = 0; i < fr.length; i++) {
			w.parts.add(new Part(kite(0.045f + 0.01f * (i % 3), 0.09f + 0.015f * (i % 2), 0.016f, 0xE9FBFF, 0x7ACFF5, 0xFFFFFF, false),
					fr[i][0] * 0.8f, fr[i][1] * 0.8f, 0.0f, 20.0f * i - 30.0f, 0.0f).rigid().bob(0.03f, 25.0f).lag(i * 1.3f).alpha(0.9f));
		}
		return w;
	}

	// ---------- Огненные ----------

	private static int ramp(float heat) {
		if (heat > 0.82f) return Voxels.mix(0xFFD84A, 0xFFF6C8, (heat - 0.82f) / 0.18f);
		if (heat > 0.55f) return Voxels.mix(0xFF8A1A, 0xFFD84A, (heat - 0.55f) / 0.27f);
		if (heat > 0.28f) return Voxels.mix(0xD8260E, 0xFF8A1A, (heat - 0.28f) / 0.27f);
		return Voxels.mix(0x6A0A06, 0xD8260E, heat / 0.28f);
	}

	/** Язык пламени: пузатый у основания, извилистый, с загнутым вверх кончиком. */
	private static VoxelPart flame(float len, float wmax, float curl, float seed, float hot) {
		F wd = t -> wmax * (float) Math.pow(Math.sin(Math.PI * cl(t * 0.94f + 0.03f)), 0.62) * (1.0f - 0.3f * t);
		F cv = t -> curl * t * t + 0.03f * (float) Math.sin(t * 8.0f + seed) * t;
		return strip(len, wd, cv, 0.02f, (t, u, x, y) -> {
			float n = Voxels.noise(x * 11.0f + seed, y * 11.0f, 1.0f);
			float heat = hot - (float) Math.pow(Math.abs(u), 1.4) * 0.7f - t * 0.32f + (n - 0.5f) * 0.3f;
			if (t < 0.1f) heat = Math.min(heat, 0.24f + t * 2.0f);
			return ramp(heat);
		});
	}

	private static Wing fire() {
		Wing w = new Wing();
		w.glow = true;
		w.alpha = 0.92f;
		w.restSweep = 20.0f;
		w.restUp = 14.0f;
		w.openIdle = 1.0f;
		w.openRun = 0.85f;
		w.foldK = 0.8f;
		w.flapAmp = 18.0f;
		w.flapRate = 0.5f;
		w.idleAmp = 2.5f;
		w.idleFreq = 1.8f;
		w.sweepRun = 26.0f;
		w.upRun = -10.0f;
		w.liftJump = 20.0f;
		w.glide = 16.0f;
		w.stepSway = 2.5f;
		w.parts.add(new Part(Art.part(emberCore()), 0.0f, 0.0f, 0.0f, 0.0f, 0.0f).rigid().flicker(0.5f));
		float[] ang = {92.0f, 74.0f, 58.0f, 42.0f, 27.0f, 12.0f, -3.0f, -19.0f, -37.0f};
		float[] len = {0.62f, 0.9f, 1.08f, 1.2f, 1.14f, 1.0f, 0.82f, 0.62f, 0.42f};
		for (int i = 0; i < ang.length; i++) {
			w.parts.add(new Part(flame(len[i], 0.1f - 0.004f * Math.abs(i - 3), 0.28f - 0.015f * i, i * 1.9f, 1.0f),
					0.03f, 0.02f, (i % 2 == 0) ? -0.012f : 0.012f, ang[i], 1.0f)
					.lag(i * 0.5f).flicker(1.0f).tip(len[i], 0.2f));
		}
		// Внутренний, более яркий слой
		float[] ang2 = {80.0f, 52.0f, 30.0f, 8.0f, -16.0f};
		float[] len2 = {0.55f, 0.8f, 0.85f, 0.7f, 0.46f};
		for (int i = 0; i < ang2.length; i++) {
			w.parts.add(new Part(flame(len2[i], 0.075f, 0.22f - 0.02f * i, 5.0f + i * 2.3f, 1.18f),
					0.06f, 0.04f, 0.024f, ang2[i], 1.0f).lag(i * 0.6f + 0.4f).flicker(1.3f));
		}
		return w;
	}

	private static Voxels emberCore() {
		Voxels v = Art.grid(-0.12f, -0.12f, -0.12f, 0.12f, 0.12f, 0.12f);
		v.fill(-0.1f, -0.1f, -0.1f, 0.1f, 0.1f, 0.1f, (x, y, z) -> x * x + y * y + z * z < 0.075f * 0.075f,
				(x, y, z) -> Voxels.mix(0xFFF0B0, 0xFF8A1A, (float) Math.sqrt(x * x + y * y + z * z) / 0.075f));
		return v;
	}

	// ---------- Механические ----------

	/** Бронепластина: трапеция со скошенным концом, швы, золотая кромка и светящаяся жила. */
	private static VoxelPart plate(float len, float w0, float w1, int steel0, int steel1, int glowC) {
		F wd = t -> {
			float base = w0 + (w1 - w0) * t;
			return t > 0.86f ? base * (1.0f - t) / 0.14f : base;
		};
		return strip(len, wd, t -> 0.0f, 0.026f, (t, u, x, y) -> {
			int c = Voxels.mix(steel0, steel1, t);
			if (Math.abs(u) < 0.14f) return glowC;
			if (Math.abs(u) > 0.84f) return 0xD9A93A;
			float seam = (t * len / 0.16f) % 1.0f;
			if (seam < 0.08f) c = Voxels.lum(c, 0.62f);
			return Voxels.lum(c, u > 0 ? 1.08f : 0.94f);
		});
	}

	private static Wing mech() {
		Wing w = new Wing();
		w.restSweep = 30.0f;
		w.restUp = 6.0f;
		w.openIdle = 0.42f;
		w.openRun = 0.6f;
		w.foldK = 0.22f;
		w.stagger = 0.16f;
		w.flapAmp = 5.0f;
		w.flapRate = 0.3f;
		w.idleAmp = 1.0f;
		w.idleFreq = 0.8f;
		w.sweepRun = 12.0f;
		w.upRun = -2.0f;
		w.liftJump = 6.0f;
		w.glide = 8.0f;
		w.stepSway = 1.2f;
		// Силовая балка
		w.parts.add(new Part(plate(0.46f, 0.05f, 0.04f, 0x5E6672, 0x7C8694, 0x45E0FF), 0, 0, 0, 36.0f, 0.0f).rigid());
		float[] ang = {66.0f, 44.0f, 22.0f, 0.0f, -22.0f, -44.0f};
		float[] len = {0.72f, 0.98f, 1.1f, 1.0f, 0.8f, 0.58f};
		for (int i = 0; i < ang.length; i++) {
			w.parts.add(new Part(plate(len[i], 0.085f, 0.055f, 0x8E98A6, 0xC9D1DC, 0x45E0FF),
					0.05f, 0.03f, (i % 2 == 0) ? -0.012f : 0.012f, ang[i], 1.0f).lag(i * 0.2f));
		}
		// Сопло/реактор у плеча
		w.parts.add(new Part(Art.part(reactor()), 0.02f, -0.02f, -0.03f, 0.0f, 0.0f).rigid().flicker(0.3f));
		return w;
	}

	private static Voxels reactor() {
		Voxels v = Art.grid(-0.1f, -0.1f, -0.1f, 0.1f, 0.1f, 0.1f);
		v.fill(-0.075f, -0.075f, -0.05f, 0.075f, 0.075f, 0.05f, (x, y, z) -> x * x + y * y < 0.07f * 0.07f,
				(x, y, z) -> x * x + y * y < 0.035f * 0.035f ? 0x6EEBFF : 0x3C4450);
		return v;
	}

	// ---------- Теневые ----------

	private static Wing shadow() {
		Wing w = new Wing();
		w.translucent = true;
		w.alpha = 0.82f;
		w.restSweep = 26.0f;
		w.restUp = 6.0f;
		w.rootY = 0.1f;
		w.openIdle = 0.9f;
		w.openRun = 0.75f;
		w.foldK = 0.65f;
		w.flapAmp = 16.0f;
		w.flapRate = 0.35f;
		w.flapSkew = 0.3f;
		w.idleAmp = 5.0f;
		w.idleFreq = 0.7f;
		w.sweepRun = 30.0f;
		w.upRun = -10.0f;
		w.liftJump = 14.0f;
		w.glide = 20.0f;
		w.stepSway = 3.5f;
		w.flexAmp = 0.9f;
		w.parts.add(new Part(bone(0.4f, 0.035f, 0.02f, 0x1A1030, 0x0A0614), 0, 0, 0, 38.0f, 0.0f).rigid());
		float[] ang = {72.0f, 52.0f, 34.0f, 17.0f, 1.0f, -16.0f, -34.0f, -54.0f};
		float[] len = {0.7f, 0.98f, 1.2f, 1.3f, 1.22f, 1.04f, 0.84f, 0.6f};
		for (int i = 0; i < ang.length; i++) {
			final float sd = i * 2.1f;
			final float L = len[i];
			final float droop = i > 3 ? 1.0f : 0.3f;
			w.parts.add(new Part(strip(L, t -> 0.15f * (float) Math.pow(1.0f - t, 0.55) * (0.5f + 0.5f * Math.abs((float) Math.sin(t * 13.0f + sd))),
					t -> -0.26f * t * t * droop + 0.02f * (float) Math.sin(t * 6.0f + sd), 0.02f,
					(t, u, x, y) -> {
						int c = Voxels.mix(0x1B0F33, 0x07040F, t);
						if (Math.abs(u) > 0.7f) c = Voxels.mix(c, 0x9A4DFF, (Math.abs(u) - 0.7f) / 0.3f * (0.5f + 0.5f * t));
						return Voxels.mix(c, 0x3A1B66, Voxels.noise(x * 8.0f, y * 8.0f, sd) * 0.35f);
					}), 0.05f, 0.03f, (i % 2 == 0) ? -0.01f : 0.01f, ang[i], 1.0f).lag(i * 0.45f).alpha(0.9f).tip(L, 0.0f));
		}
		return w;
	}

	// ---------- Энергетические ----------

	private static Wing energy() {
		Wing w = new Wing();
		w.glow = true;
		w.additive = true;
		w.translucent = true;
		w.alpha = 0.9f;
		w.restSweep = 28.0f;
		w.restUp = 8.0f;
		w.openIdle = 0.9f;
		w.openRun = 0.7f;
		w.foldK = 0.5f;
		w.stagger = 0.05f;
		w.flapAmp = 8.0f;
		w.flapRate = 0.4f;
		w.idleAmp = 1.5f;
		w.idleFreq = 0.9f;
		w.sweepRun = 22.0f;
		w.upRun = -6.0f;
		w.liftJump = 10.0f;
		w.glide = 14.0f;
		w.stepSway = 1.5f;
		float[] ang = {66.0f, 44.0f, 22.0f, 1.0f, -20.0f};
		float[] len = {0.82f, 1.08f, 1.26f, 1.12f, 0.86f};
		// Лучи и светлая плёнка между ними
		for (int i = 0; i < 4; i++) {
			float mid = (ang[i] + ang[i + 1]) / 2.0f;
			float half = (float) Math.toRadians((ang[i] - ang[i + 1]) / 2.0f);
			w.parts.add(new Part(wedge((len[i] + len[i + 1]) / 2.0f * 0.94f, half, 0.012f, 0.12f, 0.0f, 0x1D7FD8, 0x66E6FF, 0x9FF6FF),
					0.05f, 0.03f, -0.004f, mid, 1.0f).lag(i * 0.3f + 0.15f).alpha(0.26f).flicker(0.6f));
		}
		for (int i = 0; i < ang.length; i++) {
			w.parts.add(new Part(strip(len[i], t -> 0.034f * (1.0f - 0.55f * t) * (t > 0.92f ? (1.0f - t) / 0.08f : 1.0f), t -> 0.0f, 0.016f,
					(t, u, x, y) -> Math.abs(u) < 0.4f ? Voxels.mix(0xFFFFFF, 0xB8F6FF, t) : Voxels.mix(0x26C0FF, 0x7DEBFF, t)),
					0.05f, 0.03f, 0.004f, ang[i], 1.0f).lag(i * 0.3f).flicker(1.0f).tip(len[i], 0.0f));
		}
		w.parts.add(new Part(bone(0.4f, 0.03f, 0.02f, 0xBFF6FF, 0x57D8FF), 0, 0, 0, 38.0f, 0.0f).rigid());
		return w;
	}

	// ---------- Мистические ----------

	private static Wing mystic() {
		Wing w = new Wing();
		w.alpha = 0.95f;
		w.glow = true;
		w.restSweep = 24.0f;
		w.restUp = 12.0f;
		w.openIdle = 0.9f;
		w.openRun = 0.75f;
		w.foldK = 0.6f;
		w.flapAmp = 16.0f;
		w.flapRate = 0.45f;
		w.flapSkew = 0.2f;
		w.idleAmp = 4.0f;
		w.idleFreq = 0.9f;
		w.sweepRun = 18.0f;
		w.upRun = -6.0f;
		w.liftJump = 20.0f;
		w.glide = 22.0f;
		w.stepSway = 3.0f;
		w.parts.add(new Part(bone(0.36f, 0.04f, 0.026f, 0xE7C86E, 0xB48A2E), 0, 0, 0, 42.0f, 0.0f).rigid());
		// Серповидные перья, загнутые вверх, как лунные дуги
		float[] ang = {78.0f, 55.0f, 33.0f, 12.0f, -10.0f, -32.0f};
		float[] len = {0.85f, 1.1f, 1.25f, 1.2f, 1.0f, 0.74f};
		for (int i = 0; i < ang.length; i++) {
			final float sd = i * 3.1f;
			w.parts.add(new Part(strip(len[i], t -> 0.085f * (float) Math.sin(Math.PI * Math.pow(t, 0.7)) * (1.0f - 0.2f * t),
					t -> 0.34f * t * t, 0.018f, (t, u, x, y) -> {
						int c = Voxels.mix(0x2B2A8A, 0x7A4BE0, t);
						c = Voxels.mix(c, 0x8FF5E8, t * t * 0.9f);
						if (Math.abs(u) > 0.8f) c = 0xF2D27A;
						if (Voxels.grain(x, y, sd, 0.03f) > 0.93f) c = 0xFFFFFF;
						return c;
					}), 0.05f, 0.03f, (i % 2 == 0) ? -0.012f : 0.012f, ang[i], 1.0f).lag(i * 0.5f).tip(len[i], 0.3f));
		}
		// Второй, более короткий ряд внутри
		float[] a2 = {70.0f, 40.0f, 10.0f, -20.0f};
		for (int i = 0; i < a2.length; i++) {
			w.parts.add(new Part(strip(0.55f, t -> 0.065f * (float) Math.sin(Math.PI * Math.pow(t, 0.7)), t -> 0.16f * t * t, 0.016f,
					(t, u, x, y) -> Voxels.mix(0x6A4BE0, 0xC8FFF5, t)), 0.14f, 0.08f, 0.022f, a2[i], 0.7f).lag(i * 0.5f + 0.3f));
		}
		return w;
	}

	// ---------- Магические ----------

	private static Wing magic() {
		Wing w = new Wing();
		w.glow = true;
		w.alpha = 0.95f;
		w.restSweep = 20.0f;
		w.restUp = 0.0f;
		w.openIdle = 0.9f;
		w.openRun = 0.75f;
		w.foldK = 0.7f;
		w.flapAmp = 8.0f;
		w.flapRate = 0.35f;
		w.idleAmp = 2.0f;
		w.idleFreq = 0.8f;
		w.sweepRun = 14.0f;
		w.upRun = -4.0f;
		w.liftJump = 8.0f;
		w.glide = 10.0f;
		w.stepSway = 2.0f;
		// Золотая дуга-обод
		w.parts.add(new Part(arc(0.62f, 0.024f, -50.0f, 85.0f), 0.12f, 0.1f, 0.0f, 0.0f, 0.5f).alpha(0.95f));
		// Парящие руны по дуге
		int n = 7;
		for (int i = 0; i < n; i++) {
			float a = (float) Math.toRadians(-40.0f + i * (115.0f / (n - 1)));
			float r = 0.62f;
			float size = (i == 3) ? 1.35f : (i % 2 == 0 ? 1.0f : 0.75f);
			w.parts.add(new Part(kite(0.09f * size, 0.16f * size, 0.018f, 0xF2C94C, 0x5B2FC8, 0xFFE9A0, true),
					0.12f + r * (float) Math.cos(a), 0.1f + r * (float) Math.sin(a), 0.0f, (float) Math.toDegrees(a) - 90.0f, 0.0f)
					.rigid().bob(0.025f, 30.0f).lag(i * 0.9f).tip(0.0f, 0.0f));
		}
		// Внутренние малые огоньки
		for (int i = 0; i < 4; i++) {
			float a = (float) Math.toRadians(5.0f + i * 38.0f);
			float r = 0.34f;
			w.parts.add(new Part(kite(0.04f, 0.07f, 0.014f, 0xFFE9A0, 0xB38BFF, 0xFFFFFF, false),
					0.12f + r * (float) Math.cos(a), 0.1f + r * (float) Math.sin(a), 0.02f, (float) Math.toDegrees(a) - 90.0f, 0.0f)
					.rigid().bob(0.03f, 40.0f).lag(i * 1.6f + 0.5f));
		}
		return w;
	}

	/** Дуга-кольцо радиуса r толщиной w между углами a0..a1 (градусы), центр в нуле. */
	private static VoxelPart arc(float r, float w, float a0, float a1) {
		Sdf s = (x, y, z) -> {
			float d = (float) Math.sqrt(x * x + y * y);
			float a = (float) Math.toDegrees(Math.atan2(y, x));
			float da = Math.max(a0 - a, a - a1);
			return Math.max(Math.abs(d - r) - w, Math.max(Math.abs(z) - 0.014f, da * 0.02f));
		};
		Sdf.Paint paint = (x, y, z) -> {
			float a = (float) Math.toDegrees(Math.atan2(y, x));
			return Voxels.mix(0xF2C94C, 0xFFF3B0, 0.5f + 0.5f * (float) Math.sin(a * 0.2f));
		};
		return VoxelPart.build(0.02f, -r - 0.05f, -r - 0.05f, -0.06f, r + 0.05f, r + 0.05f, 0.06f, s, paint, 0, 0, 0);
	}
}
