package com.flyvisual.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Модель 3D-персонажа для функции «Свой скин»: части с собственными формами и пропорциями плюс общая система поз
 * (ходьба, бег, прыжок, присед, плавание, использование предметов, взмах) и личные «ригги» персонажа для хвостов, крыльев, плащей.
 * Единицы модели: блоки, как у остальных воксельных моделей (пиксель = 1/16). +Z вперёд, +Y вверх, +X влево от персонажа.
 * Без зависимостей от Minecraft.
 */
public final class CharacterModel extends PetModel {
	public interface Rig {
		void apply(CharacterModel m);
	}

	/** Мягкое свечение вокруг светящейся точки (рисуется только в стиле Shader). Координаты в системе части. */
	public static final class Halo {
		public final Part part;
		public final float x;
		public final float y;
		public final float z;
		public final float r;
		public final float cr;
		public final float cg;
		public final float cb;
		public final float speed;
		public final float phase;

		Halo(Part part, float x, float y, float z, float r, int rgb, float speed, float phase) {
			this.part = part;
			this.x = x;
			this.y = y;
			this.z = z;
			this.r = r;
			this.cr = ((rgb >> 16) & 0xFF) / 255.0f;
			this.cg = ((rgb >> 8) & 0xFF) / 255.0f;
			this.cb = (rgb & 0xFF) / 255.0f;
			this.speed = speed;
			this.phase = phase;
		}
	}

	/** Эффект вокруг персонажа (искры, снег, дым): источник точек в системе части. */
	public static final class Emitter {
		public final Part part;
		public final float x;
		public final float y;
		public final float z;
		public final float spread;
		public final float rise;
		public final int rgb;
		public final float size;
		public final int count;

		Emitter(Part part, float x, float y, float z, float spread, float rise, int rgb, float size, int count) {
			this.part = part;
			this.x = x;
			this.y = y;
			this.z = z;
			this.spread = spread;
			this.rise = rise;
			this.rgb = rgb;
			this.size = size;
			this.count = count;
		}
	}

	public static final float R = 1.0f / 16.0f;

	public String name = "";
	public Part root;
	public Part head;
	public Part body;
	public Part rArm;
	public Part lArm;
	public Part rLeg;
	public Part lLeg;
	public Rig rig;
	public final List<Halo> halos = new ArrayList<>();
	public final List<Emitter> emitters = new ArrayList<>();

	// ---- Состояние, которое задаёт рисующий код перед кадром ----
	public float headYaw;
	public float headPitch;
	public float limbPos;
	public float limbSpeed;
	public float swing;
	public float sneak;
	/** Время в секундах (покачивания, дыхание, хвосты). */
	public float time;
	/** Плавание 0..1. */
	public float swim;
	/** Использование предмета 0..1 и вид: 1 еда/питьё, 2 лук, 3 щит/блок, 4 подзорная труба, 5 прочее. */
	public float use;
	public int useKind;
	/** В воздухе 0..1 и вертикальная скорость (блоков за тик). */
	public float air;
	public float vy;
	/** Бег 0..1. */
	public float run;
	/** Ведущая рука правая. */
	public boolean mainRight = true;
	/** Готовая поза 18 чисел (эмоции): голова, тело, пр. рука, лев. рука, пр. нога, лев. нога по три угла в радианах. */
	public float[] custom;

	// ---- Характер походки конкретного персонажа ----
	public float armAmp = 1.0f;
	public float legAmp = 1.0f;
	public float idleAmp = 1.0f;
	/** Насколько персонаж наклоняется при беге. */
	public float leanAmp = 1.0f;
	/** Парящие персонажи: подъём над землёй в блоках и размах покачивания. */
	public float hover;
	public float hoverBob;

	/** Смещение привязок косметики (рюкзак, крылья, шляпа) относительно ванильной фигуры, в блоках. */
	public float backExtra;
	public float headExtra;
	/** Смещение линии плеч по вертикали (для низких персонажей), в блоках. */
	public float shoulderExtra;
	/** Высота модели в пикселях (считается после сборки по самой высокой точке). */
	public float heightPx = 32.0f;
	/** Множитель размера, чтобы высокие персонажи не торчали намного выше игрока (1 = как есть). */
	public float fit = 1.0f;

	/** Нормали четырёхугольников для режима Shader (считаются один раз на сетку). */
	private final java.util.IdentityHashMap<Voxels.Mesh, float[]> normals = new java.util.IdentityHashMap<>();
	/** Видеопамять и данные для отрисовки, привязанные к части. */
	public final java.util.IdentityHashMap<Part, Object> gpu = new java.util.IdentityHashMap<>();

	public Halo halo(Part part, double px, double py, double pz, double r, int rgb, double speed) {
		Halo h = new Halo(part, (float) (px * R) - part.px, (float) (py * R) - part.py, (float) (pz * R) - part.pz, (float) (r * R), rgb, (float) speed, halos.size() * 1.7f);
		halos.add(h);
		return h;
	}

	public Emitter emit(Part part, double px, double py, double pz, double spreadPx, double risePx, int rgb, double sizePx, int count) {
		Emitter e = new Emitter(part, (float) (px * R) - part.px, (float) (py * R) - part.py, (float) (pz * R) - part.pz, (float) (spreadPx * R), (float) (risePx * R), rgb, (float) (sizePx * R), count);
		emitters.add(e);
		return e;
	}

	/** Нормали граней сетки (по одной на четырёхугольник, три числа), в системе части. */
	public float[] normalsOf(Voxels.Mesh mesh) {
		float[] n = normals.get(mesh);
		if (n != null) return n;
		int quads = mesh.vertices / 4;
		n = new float[quads * 3];
		float[] p = mesh.pos;
		for (int q = 0; q < quads; q++) {
			int o = q * 12;
			float ax = p[o + 6] - p[o];
			float ay = p[o + 7] - p[o + 1];
			float az = p[o + 8] - p[o + 2];
			float bx = p[o + 9] - p[o + 3];
			float by = p[o + 10] - p[o + 4];
			float bz = p[o + 11] - p[o + 5];
			float nx = ay * bz - az * by;
			float ny = az * bx - ax * bz;
			float nz = ax * by - ay * bx;
			float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
			if (len < 1.0e-12f) {
				nx = 0.0f;
				ny = 1.0f;
				nz = 0.0f;
			} else {
				nx /= len;
				ny /= len;
				nz /= len;
			}
			n[q * 3] = nx;
			n[q * 3 + 1] = ny;
			n[q * 3 + 2] = nz;
		}
		normals.put(mesh, n);
		return n;
	}

	private static float clamp(float v, float lo, float hi) {
		return v < lo ? lo : Math.min(v, hi);
	}

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	/** Расставляет части по состоянию. Вызывать каждый кадр перед updateWorld(). */
	public void pose() {
		for (Part p : parts) p.reset();
		if (custom != null) {
			Part[] o = {head, body, rArm, lArm, rLeg, lLeg};
			for (int i = 0; i < 6; i++) {
				o[i].rx = (float) Math.toDegrees(custom[i * 3]);
				o[i].ry = -(float) Math.toDegrees(custom[i * 3 + 1]);
				o[i].rz = -(float) Math.toDegrees(custom[i * 3 + 2]);
			}
			if (rig != null) rig.apply(this);
			return;
		}
		float k = clamp(limbSpeed, 0.0f, 1.0f);
		float ph = limbPos * 0.6662f;
		float boost = 1.0f + 0.35f * run;
		float a = (float) Math.cos(ph) * 57.0f * k * armAmp * boost;
		float l = (float) Math.cos(ph) * 80.0f * k * legAmp * boost;
		float t = time;
		float idle = (1.0f - k) * idleAmp;

		// Ходьба и бег
		rArm.rx = a;
		lArm.rx = -a;
		rLeg.rx = -l;
		lLeg.rx = l;
		body.ry = -(float) Math.cos(ph) * 5.0f * k;
		body.rx = 9.0f * run * leanAmp * k;
		head.rx = -body.rx * 0.7f;
		body.ty = (float) Math.abs(Math.sin(ph)) * R * 0.7f * k * (0.4f + run);

		// Дыхание и покачивание на месте
		body.ty += (float) Math.sin(t * 1.9f) * R * 0.18f * idle;
		float sway = (float) Math.sin(t * 1.4f) * 2.2f * idle;
		rArm.rz += -(2.5f * idle + sway);
		lArm.rz += 2.5f * idle - sway;
		head.ry += (float) Math.sin(t * 0.8f) * 3.0f * idle;
		head.rx += (float) Math.sin(t * 1.1f + 1.0f) * 1.6f * idle;

		// Голова смотрит по камере
		head.ry += -clamp(headYaw, -75.0f, 75.0f);
		head.rx += clamp(headPitch, -89.0f, 89.0f);

		// Прыжок и падение: руки в стороны, ноги разведены
		if (air > 0.0f) {
			float fall = clamp(-vy * 3.0f, 0.0f, 1.0f);
			float up = clamp(vy * 3.0f, 0.0f, 1.0f);
			float o = (34.0f + 26.0f * fall) * air;
			rArm.rz += -o;
			lArm.rz += o;
			rArm.rx = lerp(rArm.rx, -18.0f - 14.0f * up, air);
			lArm.rx = lerp(lArm.rx, -18.0f - 14.0f * up, air);
			rLeg.rx = lerp(rLeg.rx, -26.0f + 18.0f * fall, air);
			lLeg.rx = lerp(lLeg.rx, 22.0f - 12.0f * fall, air);
			rLeg.rz += -5.0f * air;
			lLeg.rz += 5.0f * air;
		}

		// Присед
		if (sneak > 0.0f) {
			body.rx += 26.0f * sneak;
			head.rx -= 14.0f * sneak;
			body.ty -= 2.2f * R * sneak;
			rLeg.rx = lerp(rLeg.rx, -22.0f, sneak * 0.8f);
			lLeg.rx = lerp(lLeg.rx, 16.0f, sneak * 0.8f);
			rArm.rx += 12.0f * sneak;
			lArm.rx += 12.0f * sneak;
		}

		// Использование предмета: ведущая рука
		if (use > 0.0f) {
			Part main = mainRight ? rArm : lArm;
			Part off = mainRight ? lArm : rArm;
			float side = mainRight ? 1.0f : -1.0f;
			float u = use;
			switch (useKind) {
				case 1 -> {
					float chew = (float) Math.sin(t * 13.0f) * 3.0f * u;
					main.rx = lerp(main.rx, -102.0f + chew, u);
					main.rz = lerp(main.rz, 0.0f, u);
					main.ry += -side * 32.0f * u;
					head.rx += (float) Math.sin(t * 13.0f) * 2.0f * u;
				}
				case 2 -> {
					off.rx = lerp(off.rx, -92.0f, u);
					main.rx = lerp(main.rx, -88.0f, u);
					main.ry += -side * 55.0f * u;
					off.ry += side * 8.0f * u;
					body.ry += side * 14.0f * u;
				}
				case 3 -> {
					off.rx = lerp(off.rx, -52.0f, u);
					off.ry += side * 24.0f * u;
					main.rx = lerp(main.rx, -26.0f, u);
				}
				case 4 -> {
					main.rx = lerp(main.rx, -112.0f, u);
					main.ry += -side * 26.0f * u;
				}
				default -> {
					main.rx = lerp(main.rx, -40.0f, u);
					main.ry += -side * 8.0f * u;
				}
			}
		}

		// Взмах рукой (удар, установка блока)
		if (swing > 0.0f) {
			Part main = mainRight ? rArm : lArm;
			float side = mainRight ? 1.0f : -1.0f;
			float s = (float) Math.sin(Math.sqrt(swing) * Math.PI);
			float s2 = (float) Math.sin(swing * swing * Math.PI);
			main.rx = main.rx * (1.0f - s) - s * 88.0f - s2 * 12.0f;
			main.ry += -side * s * 14.0f;
			body.ry += side * (float) Math.sin(Math.sqrt(swing) * Math.PI * 2.0) * 10.0f;
		}

		// Плавание: тело горизонтально, руки гребут, ноги бьют
		if (swim > 0.0f) {
			float w = swim;
			float sp = 6.2f;
			rArm.rx = lerp(rArm.rx, -158.0f + 52.0f * (float) Math.sin(t * sp), w);
			lArm.rx = lerp(lArm.rx, -158.0f + 52.0f * (float) Math.sin(t * sp + Math.PI), w);
			rArm.rz = lerp(rArm.rz, -8.0f, w);
			lArm.rz = lerp(lArm.rz, 8.0f, w);
			rLeg.rx = lerp(rLeg.rx, 22.0f * (float) Math.sin(t * 9.0f), w);
			lLeg.rx = lerp(lLeg.rx, 22.0f * (float) Math.sin(t * 9.0f + Math.PI), w);
			head.rx = lerp(head.rx, -62.0f + clamp(headPitch, -60.0f, 60.0f) * 0.3f, w);
			root.rx = 78.0f * w;
			root.ty = -0.30f * w;
			root.tz = 0.0f;
			body.rx = lerp(body.rx, 0.0f, w);
			body.ry = lerp(body.ry, (float) Math.sin(t * sp) * 7.0f, w);
		}

		if (hover != 0.0f || hoverBob != 0.0f) {
			root.ty += hover * R + (float) Math.sin(t * 1.7f) * hoverBob * R;
		}
		if (rig != null) rig.apply(this);
	}
}
