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
			"Механические", "Теневые", "Энергетические", "Мистические", "Магические", "Орлиные", "Костяные", "Стрекозиные"};

	/** Характер анимации: по нему WingsModule выбирает особенности движения. */
	public static final int ANGEL = 0, DRAGON = 1, DEMON = 2, CRYSTAL = 3, FIRE = 4, MECH = 5, SHADOW = 6, ENERGY = 7,
			MYSTIC = 8, MAGIC = 9, EAGLE = 10, BONE = 11, DRAGONFLY = 12;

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
		/** Индекс родителя в списке частей (-1: корень крыла). Положение ox, oy, oz задано в системе родителя. */
		public int parent = -1;
		/** Угол в сложенном состоянии (градусы). NaN: берётся spread * foldK. */
		public float foldAng = Float.NaN;
		/** Перепонка: ширина сжимается вместе с раскрытием (складывается гармошкой). */
		public boolean squash;
		/** Светится независимо от освещения. */
		public boolean emissive;
		/** Постоянное вращение вокруг своей оси, градусов в секунду (шестерни). */
		public float spin;
		/** Номер для поочерёдного раскрытия (-1: по порядку в списке). */
		public int rank = -1;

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

		Part of(int parentIndex) {
			this.parent = parentIndex;
			return this;
		}

		Part fold(float angle) {
			this.foldAng = angle;
			return this;
		}

		Part squash() {
			this.squash = true;
			return this;
		}

		Part glowing() {
			this.emissive = true;
			return this;
		}

		Part spin(float degPerSec) {
			this.spin = degPerSec;
			return this;
		}

		Part rank(int r) {
			this.rank = r;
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
		/** Дочерние части по индексам. */
		public int[][] children;
		public int[] roots;
		/** Крепление на спине: пластина, из которой растут крылья (чтобы они не висели в воздухе). */
		public VoxelPart mount;
		public float mountY = 0.12f;
		public float mountZ = -0.01f;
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
				case EAGLE -> eagle();
				case BONE -> boneWing();
				case DRAGONFLY -> dragonfly();
				default -> angel();
			};
			w.anim = i;
			int n = w.parts.size();
			java.util.List<Integer> rootList = new ArrayList<>();
			java.util.List<List<Integer>> kids = new ArrayList<>();
			for (int k = 0; k < n; k++) kids.add(new ArrayList<>());
			for (int k = 0; k < n; k++) {
				Part pk = w.parts.get(k);
				pk.idx = k;
				if (pk.parent >= 0 && pk.parent < k) kids.get(pk.parent).add(k);
				else rootList.add(k);
			}
			w.roots = new int[rootList.size()];
			for (int k = 0; k < w.roots.length; k++) w.roots[k] = rootList.get(k);
			w.children = new int[n][];
			for (int k = 0; k < n; k++) {
				w.children[k] = new int[kids.get(k).size()];
				for (int m = 0; m < w.children[k].length; m++) w.children[k][m] = kids.get(k).get(m);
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

	// ---------- Общие детали крыльев ----------

	private static int add(Wing w, Part p) {
		w.parts.add(p);
		return w.parts.size() - 1;
	}

	/** Кость с утолщениями на суставах. */
	private static VoxelPart knobBone(float len, float r0, float r1, int c0, int c1, int knob) {
		Sdf s = Sdf.smooth(0.012f, Sdf.capsule(0, 0, 0, len, 0, 0, r0, r1),
				Sdf.sphere(0, 0, 0, r0 * 1.5f), Sdf.sphere(len, 0, 0, r1 * 1.55f));
		Sdf.Paint paint = (x, y, z) -> {
			float t = cl(x / len);
			int c = Voxels.mix(c0, c1, t);
			if (x < r0 * 1.9f || x > len - r1 * 1.9f) c = Voxels.mix(c, knob, 0.6f);
			return Voxels.lum(c, 0.9f + 0.2f * Voxels.noise(x * 20.0f, y * 20.0f, z * 20.0f));
		};
		float m = Math.max(r0, r1) * 1.6f + 0.03f;
		return VoxelPart.build(0.016f, -m, -m, -m, len + m, m, m, s, paint, 0, 0, 0);
	}

	/** Пластина на спине: из неё растут крылья. */
	private static VoxelPart mountPlate(float hw, float hh, float th, int c0, int c1, int accent, boolean ridge) {
		Sdf plate = Sdf.ellipsoid(0, 0, 0, hw, hh, th);
		Sdf s = ridge ? Sdf.smooth(0.03f, plate, Sdf.capsule(0, -hh * 0.8f, 0, 0, hh * 1.3f, 0, th * 1.0f, th * 0.35f)) : plate;
		Sdf.Paint paint = (x, y, z) -> {
			int c = Voxels.mix(c0, c1, cl((y / hh + 1.0f) * 0.5f));
			if (Math.abs(x) < 0.012f) c = accent;
			return Voxels.lum(c, 0.9f + 0.2f * Voxels.noise(x * 14.0f, y * 14.0f, 2.0f));
		};
		float yy = hh * 1.4f + 0.04f;
		return VoxelPart.build(0.018f, -hw - 0.04f, -yy, -th - 0.04f, hw + 0.04f, yy, th + 0.04f, s, paint, 0, 0, 0);
	}

	private static VoxelPart orb(float r, int c0, int c1) {
		Sdf s = Sdf.sphere(0, 0, 0, r);
		return VoxelPart.build(0.012f, -r - 0.02f, -r - 0.02f, -r - 0.02f, r + 0.02f, r + 0.02f, r + 0.02f, s,
				(x, y, z) -> Voxels.mix(c0, c1, cl(1.0f - (float) Math.sqrt(x * x + y * y + z * z) / r)), 0, 0, 0);
	}

	// ---------- Драконьи и демонические: кожистые крылья ----------

	/**
	 * Настоящий костяк крыла: плечо, предплечье, четыре пальца, между ними перепонки. Каждая кость привязана к родителю,
	 * поэтому крыло складывается гармошкой (локоть, запястье, пальцы) и раскрывается веером.
	 * Сложенное крыло лежит компактно вдоль спины, раскрытое не длиннее метра.
	 */
	private static void batWing(Wing w, boolean demon) {
		int boneA = demon ? 0x2A0E12 : 0x22402F;
		int boneB = demon ? 0x150709 : 0x132A20;
		int knob = demon ? 0x5A2A22 : 0x4A7A58;
		int memA = demon ? 0x3A0610 : 0x17573B;
		int memB = demon ? 0xB51F2D : 0x58BE86;
		int vein = demon ? 0x1B0407 : 0x0E281C;
		float humL = demon ? 0.22f : 0.20f;
		float foreL = demon ? 0.40f : 0.36f;
		float humAng = demon ? 80.0f : 58.0f;
		float foreRel = demon ? -60.0f : -30.0f;
		float[] fRel = demon ? new float[] {28.0f, -4.0f, -34.0f, -64.0f} : new float[] {24.0f, -6.0f, -36.0f, -66.0f};
		float[] fLen = demon ? new float[] {0.55f, 0.76f, 0.70f, 0.50f} : new float[] {0.46f, 0.60f, 0.56f, 0.42f};
		float foldFinger = 172.0f;

		w.mount = mountPlate(0.17f, 0.15f, 0.035f, boneA, boneB, demon ? 0xFF5A1A : 0x7ADFA6, true);
		w.mountY = 0.12f;
		int hum = add(w, new Part(knobBone(humL, 0.045f, 0.036f, boneA, boneB, knob), 0, 0, 0, humAng, 0.0f).fold(demon ? 104.0f : 98.0f));
		int fore = add(w, new Part(knobBone(foreL, 0.036f, 0.028f, boneA, boneB, knob), humL, 0, 0, foreRel, 0.45f)
				.of(hum).fold(-168.0f).lag(0.25f));
		// Шипы вдоль предплечья
		int spikes = demon ? 3 : 2;
		for (int i = 0; i < spikes; i++) {
			float at = foreL * (0.25f + 0.28f * i);
			add(w, new Part(bone((demon ? 0.11f : 0.07f) * (1.0f - 0.12f * i), 0.02f, 0.003f, boneA, 0xD8CDB0), at, 0.026f, 0.0f,
					demon ? 100.0f : 90.0f, 0.0f).of(fore).fold(demon ? 100.0f : 90.0f));
		}
		if (demon) {
			// Рог на локте
			add(w, new Part(bone(0.16f, 0.03f, 0.004f, boneA, 0xE0D2B0), humL, 0.0f, 0.0f, 62.0f, 0.0f).of(hum).fold(62.0f));
		}
		// Коготь на запястье
		add(w, new Part(bone(demon ? 0.16f : 0.13f, 0.028f, 0.003f, 0x3A3A38, 0xE0D8C0), foreL, 0.0f, 0.0f, 96.0f, 0.0f)
				.of(fore).fold(172.0f));

		int[] fing = new int[4];
		for (int i = 0; i < 4; i++) {
			fing[i] = add(w, new Part(knobBone(fLen[i], 0.024f, 0.007f, boneA, boneB, knob), foreL, 0.0f, i % 2 == 0 ? 0.008f : -0.008f,
					fRel[i], 1.0f).of(fore).fold(foldFinger + i * 2.0f).lag(0.55f + i * 0.2f));
			if (demon) {
				// Когти-крюки на концах пальцев
				add(w, new Part(bone(0.11f, 0.016f, 0.002f, boneA, 0xE0D2B0), fLen[i], 0.0f, 0.0f, -28.0f, 0.0f)
						.of(fing[i]).fold(-28.0f));
				// Светящиеся прожилки вдоль костей
				add(w, new Part(bone(fLen[i] * 0.94f, 0.0075f, 0.004f, 0xFF5A1A, 0xFFB43C), foreL, 0.0f, 0.016f,
						fRel[i], 0.0f).of(fore).fold(foldFinger + i * 2.0f).glowing().lag(0.55f + i * 0.2f));
			}
		}
		float scallop = demon ? 0.36f : 0.2f;
		float rag = demon ? 0.07f : 0.0f;
		for (int i = 0; i < 3; i++) {
			float mid = (fRel[i] + fRel[i + 1]) / 2.0f;
			float half = (float) Math.toRadians((fRel[i] - fRel[i + 1]) / 2.0f + 2.0f);
			float l = (fLen[i] + fLen[i + 1]) / 2.0f * 0.97f;
			add(w, new Part(wedge(l, half, 0.012f, scallop, rag, memA, memB, vein), foreL, 0.0f, -0.006f, mid, 1.0f)
					.of(fore).fold(foldFinger + 3.0f).squash().lag(0.55f + (i + 0.5f) * 0.2f));
		}
		// Задняя перепонка до пояса
		float rb = fRel[3] - 36.0f;
		add(w, new Part(wedge(0.58f, (float) Math.toRadians(36.0f), 0.012f, demon ? 0.3f : 0.18f, rag, memA, memB, vein),
				foreL, 0.0f, -0.008f, rb, 0.8f).of(fore).fold(foldFinger + 3.0f).squash().lag(1.2f));

		w.restSweep = 20.0f;
		w.restUp = 0.0f;
		w.rootX = 0.1f;
		w.rootY = 0.10f;
		w.rootZ = -0.01f;
		w.back = 0.03f;
		w.openIdle = demon ? 0.10f : 0.12f;
		w.openRun = demon ? 0.5f : 0.42f;
		w.foldK = 0.5f;
		w.flapAmp = demon ? 38.0f : 32.0f;
		w.flapRate = demon ? 0.85f : 0.55f;
		w.flapSkew = demon ? 0.0f : 0.4f;
		w.idleAmp = demon ? 1.8f : 2.4f;
		w.idleFreq = demon ? 1.1f : 0.8f;
		w.sweepRun = 12.0f;
		w.upRun = -4.0f;
		w.liftJump = demon ? 24.0f : 18.0f;
		w.glide = demon ? 26.0f : 22.0f;
		w.stepSway = 2.0f;
		w.flexAmp = 0.5f;
		w.springy = demon;
	}

	private static Wing dragon() {
		Wing w = new Wing();
		batWing(w, false);
		return w;
	}

	private static Wing demon() {
		Wing w = new Wing();
		batWing(w, true);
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
		w.restUp = 2.0f;
		w.rootY = -0.12f;
		w.mountY = -0.06f;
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
		float[] ang = {80.0f, 64.0f, 50.0f, 37.0f, 24.0f, 11.0f, -3.0f, -19.0f, -37.0f};
		float[] len = {0.62f, 0.9f, 1.08f, 1.2f, 1.14f, 1.0f, 0.82f, 0.62f, 0.42f};
		for (int i = 0; i < ang.length; i++) {
			w.parts.add(new Part(flame(len[i], 0.1f - 0.004f * Math.abs(i - 3), 0.28f - 0.015f * i, i * 1.9f, 1.0f),
					0.03f, 0.02f, (i % 2 == 0) ? -0.012f : 0.012f, ang[i], 1.0f)
					.lag(i * 0.5f).flicker(1.0f).tip(len[i], 0.2f));
		}
		// Внутренний, более яркий слой
		float[] ang2 = {70.0f, 46.0f, 26.0f, 6.0f, -16.0f};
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

	/** Бронепластина-жалюзи: прямоугольная, со срезанным концом, швами, заклёпками и светящимся швом. */
	private static VoxelPart slat(float len, float halfW, float th, int c0, int c1, int glowC, int rim) {
		F wd = t -> t > 0.84f ? halfW * (1.0f - 0.62f * (t - 0.84f) / 0.16f) : halfW;
		return strip(len, wd, t -> 0.0f, th, (t, u, x, y) -> {
			float au = Math.abs(u);
			if (au > 0.88f) return rim;
			if (au < 0.1f && t > 0.12f && t < 0.86f) return glowC;
			float m = x * 9.0f;
			if (au > 0.6f && au < 0.74f && (x % 0.11f) < 0.012f && t > 0.1f && t < 0.8f) return 0xD9A93A;
			int c = Voxels.mix(c0, c1, t);
			if ((x % 0.15f) < 0.008f) c = Voxels.lum(c, 0.6f);
			return Voxels.lum(c, (u > 0 ? 1.08f : 0.92f) * (0.95f + 0.1f * Voxels.noise(m, y * 9.0f, 1.0f)));
		});
	}

	/** Ферма: балка с круглыми облегчающими отверстиями. */
	private static VoxelPart girder(float len, float h, float th, int steel, int accent) {
		Sdf s = (x, y, z) -> {
			float d = Math.max(Math.abs(x - len / 2) - len / 2, Math.max(Math.abs(y) - h, Math.abs(z) - th));
			if (x > 0.07f && x < len - 0.06f) {
				float fx = ((x - 0.07f) % 0.1f) - 0.05f;
				float r = (float) Math.sqrt(fx * fx + y * y);
				d = Math.max(d, -(r - h * 0.5f));
			}
			return d;
		};
		Sdf.Paint paint = (x, y, z) -> {
			if (Math.abs(y) > h * 0.82f) return accent;
			return Voxels.lum(steel, 0.9f + 0.2f * Voxels.noise(x * 12.0f, y * 12.0f, 0.0f));
		};
		return VoxelPart.build(0.016f, -0.03f, -h - 0.03f, -th - 0.03f, len + 0.03f, h + 0.03f, th + 0.03f, s, paint, 0, 0, 0);
	}

	private static VoxelPart piston(float len, float r) {
		Sdf s = Sdf.union(Sdf.capsule(0, 0, 0, len * 0.55f, 0, 0, r, r), Sdf.capsule(len * 0.5f, 0, 0, len, 0, 0, r * 0.5f, r * 0.5f));
		Sdf.Paint paint = (x, y, z) -> x < len * 0.55f ? Voxels.lum(0x4A525E, 0.85f + 0.3f * (y / r * 0.5f + 0.5f))
				: Voxels.lum(0xDDE3EC, 0.85f + 0.3f * (y / r * 0.5f + 0.5f));
		return VoxelPart.build(0.014f, -r - 0.03f, -r - 0.03f, -r - 0.03f, len + r + 0.03f, r + 0.03f, r + 0.03f, s, paint, 0, 0, 0);
	}

	/** Шестерня с зубьями. */
	private static VoxelPart gear(float r, int c0, int c1) {
		Sdf s = (x, y, z) -> {
			float rr = (float) Math.sqrt(x * x + y * y);
			float a = (float) Math.atan2(y, x);
			float tooth = (float) Math.sin(a * 8.0f) > 0.0f ? 1.0f : 0.0f;
			float rad = r * (0.86f + 0.16f * tooth);
			float d = Math.max(rr - rad, Math.abs(z) - 0.016f);
			return Math.max(d, -(rr - r * 0.28f));
		};
		return VoxelPart.build(0.012f, -r * 1.1f, -r * 1.1f, -0.04f, r * 1.1f, r * 1.1f, 0.04f, s,
				(x, y, z) -> (float) Math.sqrt(x * x + y * y) < r * 0.5f ? c1 : c0, 0, 0, 0);
	}

	private static VoxelPart nozzle(float len, float r0, float r1) {
		Sdf s = (x, y, z) -> {
			float t = cl(x / len);
			float rr = r0 + (r1 - r0) * t;
			float d = Math.max((float) Math.sqrt(y * y + z * z) - rr, Math.max(-x, x - len));
			return Math.max(d, -((float) Math.sqrt(y * y + z * z) - rr * 0.62f) + (x > len * 0.5f ? 0.0f : 1.0f));
		};
		return VoxelPart.build(0.014f, -0.03f, -r1 - 0.03f, -r1 - 0.03f, len + 0.03f, r1 + 0.03f, r1 + 0.03f, s,
				(x, y, z) -> (float) Math.sqrt(y * y + z * z) < r1 * 0.66f && x > len * 0.6f ? 0x20262E : Voxels.lum(0x5A6370, 0.9f + 0.2f * cl(x / len)), 0, 0, 0);
	}

	private static Wing mech() {
		Wing w = new Wing();
		w.mount = mountPlate(0.2f, 0.17f, 0.045f, 0x3B424D, 0x252A32, 0x45E0FF, false);
		w.mountY = 0.08f;
		w.restSweep = 16.0f;
		w.restUp = 0.0f;
		w.rootX = 0.14f;
		w.rootY = 0.08f;
		w.rootZ = 0.0f;
		w.back = 0.04f;
		w.openIdle = 0.3f;
		w.openRun = 0.62f;
		w.stagger = 0.085f;
		w.flapAmp = 6.0f;
		w.flapRate = 0.3f;
		w.idleAmp = 0.8f;
		w.idleFreq = 0.8f;
		w.sweepRun = 10.0f;
		w.upRun = -2.0f;
		w.liftJump = 8.0f;
		w.glide = 10.0f;
		w.stepSway = 1.0f;
		w.flexAmp = 0.3f;

		int spar = add(w, new Part(girder(0.56f, 0.04f, 0.022f, 0x59616E, 0xD9A93A), 0, 0, 0, 38.0f, 0.0f).fold(74.0f).rank(0));
		// Жалюзи: параллельные пластины разной длины, раскрываются по очереди
		float[] len = {0.5f, 0.62f, 0.7f, 0.72f, 0.64f, 0.5f};
		for (int i = 0; i < 6; i++) {
			int c0 = i % 2 == 0 ? 0x6E7886 : 0x8E98A6;
			int c1 = i % 2 == 0 ? 0xA7B1BF : 0xC9D1DC;
			add(w, new Part(slat(len[i], 0.047f, 0.02f, c0, c1, 0x45E0FF, 0xB9C3D1), 0.06f + i * 0.088f, 0.0f, (i % 2 == 0) ? -0.014f : 0.014f,
					-86.0f + i * 4.0f, 0.4f).of(spar).fold(-3.0f - i * 0.5f).rank(1 + i).lag(i * 0.15f));
		}
		// Концевой плавник и нижний стабилизатор
		add(w, new Part(slat(0.5f, 0.07f, 0.024f, 0x424A56, 0x6F7988, 0xFFB43C, 0xD9A93A), 0.56f, 0.0f, 0.02f, 34.0f, 0.5f)
				.of(spar).fold(-158.0f).rank(7).lag(1.0f).tip(0.5f, 0.0f));
		add(w, new Part(slat(0.46f, 0.06f, 0.02f, 0x424A56, 0x6F7988, 0x45E0FF, 0xB9C3D1), 0.02f, -0.02f, -0.02f, -48.0f, 0.3f)
				.fold(-92.0f).rank(4).lag(0.6f));
		// Гидравлика, шестерни, сопло
		add(w, new Part(piston(0.34f, 0.018f), 0.03f, -0.13f, 0.03f, 58.0f, 0.0f).fold(104.0f).rank(0));
		add(w, new Part(gear(0.06f, 0x8A94A2, 0xD9A93A), 0.0f, 0.0f, 0.045f, 0.0f, 0.0f).spin(0.9f).rigid());
		add(w, new Part(gear(0.04f, 0x6B7482, 0xD9A93A), 0.1f, -0.05f, 0.045f, 0.0f, 0.0f).spin(-1.35f).rigid());
		add(w, new Part(nozzle(0.13f, 0.035f, 0.055f), 0.05f, -0.16f, -0.05f, -78.0f, 0.0f).rigid());
		add(w, new Part(orb(0.034f, 0x6EEBFF, 0xFFFFFF), 0.05f - 0.0f, -0.29f, -0.05f, 0.0f, 0.0f).rigid().glowing().flicker(1.0f));
		return w;
	}

	// ---------- Орлиные ----------

	/** Маховое перо с поперечными полосами и тёмным кончиком. */
	private static VoxelPart rfeather(float len, float wd, float th, int base, int mid, int tip, boolean bars) {
		Sdf e = Sdf.ellipsoid(len / 2, 0, 0, len / 2, wd, th);
		Sdf.Paint paint = (x, y, z) -> {
			float t = cl(x / len);
			int c = Voxels.mix(base, mid, cl(t * 1.4f));
			if (bars && ((t * 5.0f) % 1.0f) < 0.16f && t > 0.2f && t < 0.9f) c = Voxels.lum(c, 0.7f);
			if (t > 0.82f) c = Voxels.mix(c, tip, (t - 0.82f) / 0.18f);
			if (Math.abs(y) < 0.007f) c = Voxels.mix(c, 0xF4EAD0, 0.5f);
			return Voxels.lum(c, 0.92f + 0.16f * Voxels.noise(x * 16.0f, y * 30.0f, 0.0f));
		};
		return VoxelPart.build(0.018f, -0.03f, -wd - 0.03f, -th - 0.03f, len + 0.03f, wd + 0.03f, th + 0.03f, e, paint, 0, 0, 0);
	}

	private static Wing eagle() {
		Wing w = new Wing();
		int dark = 0x3A2616;
		int brown = 0x6B4527;
		int cream = 0xE9DDBF;
		w.mount = mountPlate(0.17f, 0.14f, 0.035f, 0x4A3220, 0x2E1E12, 0xC9A55A, false);
		w.mountY = 0.12f;
		w.restSweep = 14.0f;
		w.restUp = 0.0f;
		w.rootX = 0.1f;
		w.rootY = 0.12f;
		w.rootZ = -0.01f;
		w.back = 0.03f;
		w.openIdle = 0.1f;
		w.openRun = 0.4f;
		w.flapAmp = 36.0f;
		w.flapRate = 0.5f;
		w.flapSkew = 0.5f;
		w.idleAmp = 2.2f;
		w.idleFreq = 0.9f;
		w.sweepRun = 10.0f;
		w.upRun = -4.0f;
		w.liftJump = 16.0f;
		w.glide = 20.0f;
		w.stepSway = 2.5f;
		w.flexAmp = 0.45f;
		int hum = add(w, new Part(knobBone(0.18f, 0.045f, 0.04f, brown, dark, 0x7A5632), 0, 0, 0, 42.0f, 0.0f).fold(100.0f));
		int fore = add(w, new Part(knobBone(0.28f, 0.04f, 0.034f, brown, dark, 0x7A5632), 0.18f, 0, 0, -26.0f, 0.5f)
				.of(hum).fold(-168.0f).lag(0.25f));
		int hand = add(w, new Part(knobBone(0.2f, 0.034f, 0.026f, brown, dark, 0x7A5632), 0.28f, 0, 0, -10.0f, 0.8f)
				.of(fore).fold(14.0f).lag(0.55f));
		// Вторичные маховые на предплечье: смотрят назад-вниз, раскрываются веером
		for (int i = 0; i < 7; i++) {
			float at = 0.03f + i * 0.04f;
			float len = 0.34f + 0.012f * i;
			add(w, new Part(rfeather(len, 0.06f, 0.018f, cream, brown, dark, true), at, -0.01f, (i % 2 == 0) ? -0.016f : 0.016f,
					-70.0f - i * 1.5f, 0.7f).of(fore).fold(-6.0f - i * 1.2f).lag(0.4f + i * 0.08f).rank(1));
		}
		// Первостепенные маховые на кисти: длинные, «пальцами»
		float[] pl = {0.5f, 0.55f, 0.58f, 0.56f, 0.52f, 0.47f, 0.42f};
		for (int i = 0; i < 7; i++) {
			float at = 0.2f - i * 0.028f;
			add(w, new Part(rfeather(pl[i], 0.048f, 0.016f, cream, brown, 0x20150C, true), at, -0.008f, (i % 2 == 0) ? 0.016f : -0.016f,
					4.0f - i * 5.6f, 1.0f).of(hand).fold(2.0f - i * 1.2f).lag(0.8f + i * 0.1f).rank(2));
		}
		// Кроющие: короткие перья поверх основания маховых
		for (int i = 0; i < 6; i++) {
			add(w, new Part(rfeather(0.17f, 0.05f, 0.016f, 0xB98A4A, brown, dark, false), 0.03f + i * 0.045f, 0.0f, 0.032f,
					-74.0f - i * 1.5f, 0.5f).of(fore).fold(-6.0f - i * 1.2f).lag(0.35f + i * 0.08f).rank(1));
		}
		for (int i = 0; i < 4; i++) {
			add(w, new Part(rfeather(0.14f, 0.045f, 0.015f, 0xB98A4A, brown, dark, false), 0.0f + i * 0.045f, 0.0f, 0.03f,
					-76.0f, 0.3f).of(hum).fold(-8.0f).lag(0.15f));
		}
		return w;
	}

	// ---------- Костяные ----------

	private static VoxelPart clawBone(float len, float wdt, float curve, int c0, int c1) {
		F wd = t -> wdt * (1.0f - 0.78f * t) + 0.004f;
		return strip(len, wd, t -> curve * t * t, 0.018f, (t, u, x, y) -> {
			int c = Voxels.mix(c0, c1, t);
			if (Math.abs(u) > 0.78f) c = Voxels.lum(c, 0.78f);
			return Voxels.lum(c, 0.92f + 0.16f * Voxels.noise(x * 22.0f, y * 22.0f, 3.0f));
		});
	}

	private static Wing boneWing() {
		Wing w = new Wing();
		int b0 = 0xE2DCC6;
		int b1 = 0x9C9580;
		int knob = 0xF2EEDD;
		w.translucent = true;
		w.alpha = 0.95f;
		w.mount = mountPlate(0.16f, 0.14f, 0.032f, b0, b1, 0x7CFFB0, true);
		w.mountY = 0.12f;
		w.restSweep = 22.0f;
		w.restUp = 0.0f;
		w.rootX = 0.1f;
		w.rootY = 0.1f;
		w.rootZ = -0.01f;
		w.back = 0.03f;
		w.openIdle = 0.14f;
		w.openRun = 0.5f;
		w.flapAmp = 30.0f;
		w.flapRate = 0.6f;
		w.flapSkew = 0.2f;
		w.idleAmp = 2.0f;
		w.idleFreq = 1.0f;
		w.sweepRun = 14.0f;
		w.upRun = -4.0f;
		w.liftJump = 18.0f;
		w.glide = 22.0f;
		w.stepSway = 2.5f;
		w.flexAmp = 0.55f;
		float humL = 0.21f;
		float foreL = 0.38f;
		int hum = add(w, new Part(knobBone(humL, 0.04f, 0.032f, b0, b1, knob), 0, 0, 0, 70.0f, 0.0f).fold(102.0f));
		int fore = add(w, new Part(knobBone(foreL, 0.034f, 0.026f, b0, b1, knob), humL, 0, 0, -46.0f, 0.45f)
				.of(hum).fold(-168.0f).lag(0.25f));
		float[] fRel = {30.0f, 2.0f, -30.0f, -58.0f};
		float[] fLen = {0.5f, 0.68f, 0.64f, 0.46f};
		int[] fing = new int[4];
		for (int i = 0; i < 4; i++) {
			fing[i] = add(w, new Part(clawBone(fLen[i], 0.05f, 0.1f - 0.02f * i, b0, b1), foreL, 0.0f, i % 2 == 0 ? 0.008f : -0.008f,
					fRel[i], 1.0f).of(fore).fold(172.0f + i * 2.0f).lag(0.55f + i * 0.2f));
			add(w, new Part(orb(0.018f, 0x5CFFA8, 0xE8FFF2), fLen[i] * 0.04f, 0.0f, 0.02f, 0.0f, 0.0f).of(fing[i]).fold(0.0f).glowing());
		}
		for (int i = 0; i < 3; i++) {
			float mid = (fRel[i] + fRel[i + 1]) / 2.0f;
			float half = (float) Math.toRadians((fRel[i] - fRel[i + 1]) / 2.0f + 2.0f);
			float l = (fLen[i] + fLen[i + 1]) / 2.0f * 0.95f;
			add(w, new Part(wedge(l, half, 0.01f, 0.32f, 0.16f, 0x2A2438, 0x57496F, 0x15101F), foreL, 0.0f, -0.006f, mid, 1.0f)
					.of(fore).fold(175.0f).squash().alpha(0.72f).lag(0.6f + i * 0.2f));
		}
		add(w, new Part(wedge(0.5f, (float) Math.toRadians(34.0f), 0.01f, 0.28f, 0.18f, 0x2A2438, 0x57496F, 0x15101F), foreL, 0.0f, -0.008f,
				fRel[3] - 34.0f, 0.8f).of(fore).fold(175.0f).squash().alpha(0.7f).lag(1.2f));
		// Светящиеся «души» в суставах
		add(w, new Part(orb(0.03f, 0x5CFFA8, 0xE8FFF2), humL, 0.0f, 0.02f, 0.0f, 0.0f).of(hum).fold(0.0f).glowing());
		add(w, new Part(orb(0.03f, 0x5CFFA8, 0xE8FFF2), foreL, 0.0f, 0.02f, 0.0f, 0.0f).of(fore).fold(0.0f).glowing());
		return w;
	}

	// ---------- Стрекозиные ----------

	private static VoxelPart dfWing(float len, float half, float sag, int c0, int c1, int vein) {
		F wd = t -> half * (float) Math.pow(Math.sin(Math.PI * Math.pow(Math.max(0.0f, Math.min(1.0f, t * 0.97f + 0.015f)), 0.78f)), 0.5);
		return strip(len, wd, t -> -sag * t * t, 0.008f, (t, u, x, y) -> {
			float d = x;
			if (u > 0.86f) return vein;
			if (t > 0.8f && t < 0.9f && u > 0.45f && u < 0.86f) return 0x2B1A3A;
			if (Math.abs(u - 0.35f) < 0.05f || Math.abs(u + 0.3f) < 0.05f) return vein;
			if ((d % 0.045f) < 0.006f) return vein;
			int c = Voxels.mix(c0, c1, t);
			return Voxels.mix(c, 0xFFC8F2, cl(0.5f - u * 0.5f) * 0.45f);
		});
	}

	private static Wing dragonfly() {
		Wing w = new Wing();
		w.translucent = true;
		w.alpha = 0.55f;
		w.mount = mountPlate(0.15f, 0.12f, 0.03f, 0x1E6A76, 0x0E3A44, 0x8FF5E8, false);
		w.mountY = 0.12f;
		w.restSweep = 38.0f;
		w.restUp = 6.0f;
		w.rootX = 0.1f;
		w.rootY = 0.12f;
		w.rootZ = -0.01f;
		w.back = 0.03f;
		w.openIdle = 1.0f;
		w.openRun = 1.0f;
		w.foldK = 0.7f;
		w.flapAmp = 16.0f;
		w.flapRate = 3.0f;
		w.idleAmp = 3.0f;
		w.idleFreq = 5.5f;
		w.sweepRun = 22.0f;
		w.upRun = -6.0f;
		w.liftJump = 10.0f;
		w.glide = 12.0f;
		w.stepSway = 3.0f;
		w.flexAmp = 1.9f;
		add(w, new Part(dfWing(0.86f, 0.085f, 0.05f, 0x3AD7C8, 0x5A86FF, 0x0F4F55), 0.04f, 0.04f, 0.026f, 16.0f, 0.0f).lag(0.0f).tip(0.8f, 0.0f));
		add(w, new Part(dfWing(0.76f, 0.105f, 0.07f, 0x3AB6D8, 0x8A6BFF, 0x0F4F55), 0.04f, 0.0f, -0.026f, -12.0f, 1.0f).lag(2.4f).tip(0.7f, 0.0f));
		add(w, new Part(dfWing(0.5f, 0.07f, 0.04f, 0x6FE8D8, 0xA08CFF, 0x0F4F55), 0.1f, 0.06f, 0.05f, 32.0f, 0.0f).lag(0.8f).alpha(0.8f));
		return w;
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
