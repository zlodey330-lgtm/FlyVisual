package com.flyvisual.util;

import com.flyvisual.util.PetModel.Part;
import com.flyvisual.util.Voxels.Paint;

import static com.flyvisual.util.ChibiFactoryFx.R;
import static com.flyvisual.util.ChibiFactoryFx.flat;
import static com.flyvisual.util.ChibiFactoryFx.paintBox;
import static com.flyvisual.util.ChibiFactoryFx.rbox;
import static com.flyvisual.util.ChibiFactoryFx.tex;
import static com.flyvisual.util.ChibiFactoryFx.vox;

/**
 * Новые питомцы: Зомбик, Желейка, Тучка, Кристаллик, Улиточка, Пингвинчик, Мухоморчик, Искорка.
 * Светлые яркие цвета, у каждого своя походка, бег, прыжок, полёт и ожидание (см. анимации в лямбдах).
 * Система координат модели: +Z вперёд, +Y вверх. Модели собираются один раз. Без зависимостей от Minecraft.
 */
public final class NewPets {
	public static final int COUNT = 8;
	/** Парит ли питомец (Зомбик, Желейка, Тучка, Кристаллик, Улиточка, Пингвинчик, Мухоморчик, Искорка). */
	public static final boolean[] FLYING = {false, true, true, true, false, false, false, true};
	/** Высота парения над землёй для летающих. */
	public static final float[] HOVER = {0.0f, 1.2f, 1.3f, 1.2f, 0.0f, 0.0f, 0.0f, 1.3f};
	public static final float[] SCALE = {1.5f, 1.5f, 1.5f, 1.5f, 1.6f, 1.5f, 1.6f, 1.6f};

	private NewPets() {
	}

	public static ScriptedPet create(int i) {
		return switch (i) {
			case 0 -> zombie();
			case 1 -> jelly();
			case 2 -> cloud();
			case 3 -> crystal();
			case 4 -> snail();
			case 5 -> penguin();
			case 6 -> mushroom();
			default -> fairy();
		};
	}

	// ---------- Помощники ----------

	private static float sin(float v) {
		return (float) Math.sin(v);
	}

	private static float cos(float v) {
		return (float) Math.cos(v);
	}

	private static float clamp01(float v) {
		return v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);
	}

	/** Маленькая сетка вокруг точки: быстрее и легче, чем общая. */
	private static Voxels small(float cx, float cy, float cz, float h) {
		return new Voxels(R, cx - h, cy - h, cz - h, cx + h, cy + h, cz + h);
	}

	private static Voxels box(float x0, float y0, float z0, float x1, float y1, float z1) {
		return new Voxels(R, x0, y0, z0, x1, y1, z1);
	}

	/** Овал на передней стороне (xy-эллипс, всё, что дальше плоскости zmin). */
	private static void face(Voxels v, float cx, float cy, float rx, float ry, float zmin, int rgb) {
		v.paintOver(cx - rx, cy - ry, zmin, cx + rx, cy + ry, 0.8f, (x, y, z) -> {
			float a = (x - cx) / rx;
			float b = (y - cy) / ry;
			return a * a + b * b <= 1.0f;
		}, flat(rgb));
	}

	private static float pulse(float t, float period, float off, float sharp) {
		return ScriptedPet.pulse(t, period, off, sharp);
	}

	private static float sstep(float a, float b, float x) {
		return ScriptedPet.sstep(a, b, x);
	}

	private static final int[] RAINBOW = {0xFF8FA3, 0xFFB98A, 0xFFE58A, 0xA6EBA0, 0x8ED8FF, 0xC3A6FF};

	private static int rainbow(float u) {
		u = u - (float) Math.floor(u);
		float f = u * RAINBOW.length;
		int i = (int) f % RAINBOW.length;
		return Voxels.mix(RAINBOW[i], RAINBOW[(i + 1) % RAINBOW.length], f - (float) Math.floor(f));
	}

	private static Paint grainPaint(int rgb) {
		return tex(rgb);
	}

	// ---------- Зомбик ----------

	private static ScriptedPet zombie() {
		ScriptedPet m = new ScriptedPet();
		final int skin = 0xA8E6B4;
		final int skinD = 0x7FC794;
		final int hood = 0xB9A4F0;
		final int hoodL = 0xD9CEFF;
		final int patch = 0xFFD76A;
		final int shorts = 0x6F9BE6;
		final int shoe = 0xFF9AB8;

		Voxels b = vox();
		rbox(b, 0, 0.27f, 0, 0.115f, 0.11f, 0.08f, tex(hood));
		paintBox(b, 0.02f, 0.2f, 0.06f, 0.095f, 0.275f, 0.1f, patch);
		paintBox(b, 0.02f, 0.2f, 0.06f, 0.095f, 0.208f, 0.1f, 0xD9A93A);
		paintBox(b, 0.02f, 0.267f, 0.06f, 0.095f, 0.275f, 0.1f, 0xD9A93A);
		paintBox(b, 0.02f, 0.2f, 0.06f, 0.028f, 0.275f, 0.1f, 0xD9A93A);
		paintBox(b, 0.087f, 0.2f, 0.06f, 0.095f, 0.275f, 0.1f, 0xD9A93A);
		paintBox(b, -0.08f, 0.17f, 0.06f, 0.08f, 0.185f, 0.1f, hoodL);
		paintBox(b, -0.12f, 0.16f, -0.09f, 0.12f, 0.2f, 0.09f, shorts);
		rbox(b, 0, 0.365f, -0.03f, 0.1f, 0.03f, 0.06f, tex(hoodL));
		Part body = m.part("body", null, 0, 0.27f, 0, b);

		Voxels h = vox();
		rbox(h, 0, 0.53f, 0.005f, 0.15f, 0.14f, 0.135f, tex(skin));
		float zf = 0.12f;
		face(h, 0.06f, 0.55f, 0.055f, 0.06f, zf, 0xFFFFFF);
		face(h, 0.064f, 0.55f, 0.03f, 0.033f, zf, 0xB4E85A);
		face(h, 0.068f, 0.55f, 0.014f, 0.016f, zf, 0x101010);
		face(h, -0.07f, 0.53f, 0.032f, 0.032f, zf, 0xFFF3A0);
		face(h, -0.066f, 0.53f, 0.012f, 0.013f, zf, 0x101010);
		face(h, -0.105f, 0.47f, 0.03f, 0.02f, zf, 0xFF9AAE);
		face(h, 0.1f, 0.47f, 0.03f, 0.02f, zf, 0xFF9AAE);
		h.paintOver(-0.13f, 0.58f, 0.0f, 0.0f, 0.68f, 0.2f, (x, y, z) -> x > -0.115f && x < -0.01f
				&& Math.abs((y - 0.625f) - (x + 0.06f) * 0.5f) < 0.009f, flat(skinD));
		for (int i = 0; i < 4; i++) {
			final float sx = -0.1f + i * 0.026f;
			final float sy = 0.625f + (sx + 0.06f) * 0.5f;
			h.paintOver(sx - 0.006f, sy - 0.026f, 0.0f, sx + 0.006f, sy + 0.026f, 0.2f, (x, y, z) -> true, flat(skinD));
		}
		face(h, -0.01f, 0.455f, 0.062f, 0.014f, zf, 0x2A3A33);
		face(h, -0.035f, 0.465f, 0.012f, 0.012f, zf, 0xFFFFFF);
		face(h, 0.03f, 0.465f, 0.012f, 0.012f, zf, 0xFFFFFF);
		Part head = m.part("head", body, 0, 0.38f, 0, h);

		Voxels br = small(0, 0.68f, 0, 0.14f);
		br.ellipsoid(0, 0.68f, -0.005f, 0.085f, 0.045f, 0.075f, (x, y, z) ->
				Voxels.lum(0xFF9FC0, 0.9f + 0.2f * Voxels.grain(x, y, z, R) + ((((int) Math.floor(z / R)) % 3 == 0) ? -0.12f : 0.0f)));
		br.paintOver(-0.01f, 0.6f, -0.1f, 0.01f, 0.75f, 0.1f, (x, y, z) -> true, flat(0xE57FA3));
		Part brain = m.part("brain", head, 0, 0.64f, 0, br);

		Voxels jv = box(-0.14f, 0.3f, -0.1f, 0.14f, 0.46f, 0.16f);
		rbox(jv, 0, 0.4f, 0.03f, 0.085f, 0.028f, 0.085f, tex(skin));
		paintBox(jv, -0.06f, 0.405f, 0.08f, 0.06f, 0.43f, 0.14f, 0x2A3A33);
		paintBox(jv, -0.05f, 0.425f, 0.09f, -0.03f, 0.435f, 0.14f, 0xFFFFFF);
		paintBox(jv, 0.03f, 0.425f, 0.09f, 0.05f, 0.435f, 0.14f, 0xFFFFFF);
		Part jaw = m.part("jaw", head, 0, 0.42f, 0.0f, jv);

		Part[] arm = new Part[2];
		Part[] leg = new Part[2];
		for (int s = -1; s <= 1; s += 2) {
			final float sd = s;
			Voxels a = box(sd * 0.145f - 0.1f, 0.1f, -0.1f, sd * 0.145f + 0.1f, 0.4f, 0.1f);
			a.tube(sd * 0.145f, 0.34f, 0, 0.04f, sd * 0.155f, 0.21f, 0, 0.036f, tex(hood));
			a.ellipsoid(sd * 0.157f, 0.18f, 0, 0.042f, 0.042f, 0.042f, tex(skin));
			paintBox(a, sd * 0.145f - 0.06f, 0.205f, -0.06f, sd * 0.145f + 0.06f, 0.235f, 0.06f, hoodL);
			if (s < 0) paintBox(a, -0.19f, 0.25f, -0.05f, -0.12f, 0.3f, 0.05f, skinD);
			arm[s < 0 ? 0 : 1] = m.part(s < 0 ? "armR" : "armL", body, sd * 0.145f, 0.34f, 0, a);

			Voxels l = box(sd * 0.058f - 0.08f, -0.01f, -0.1f, sd * 0.058f + 0.08f, 0.2f, 0.14f);
			l.tube(sd * 0.058f, 0.17f, 0, 0.043f, sd * 0.058f, 0.07f, 0, 0.037f, tex(skin));
			paintBox(l, sd * 0.058f - 0.06f, 0.06f, -0.06f, sd * 0.058f + 0.06f, 0.1f, 0.06f, 0xFFFFFF);
			rbox(l, sd * 0.058f, 0.032f, 0.03f, 0.05f, 0.03f, 0.07f, tex(shoe));
			paintBox(l, sd * 0.058f - 0.06f, 0.0f, 0.085f, sd * 0.058f + 0.06f, 0.03f, 0.11f, 0xFFFFFF);
			leg[s < 0 ? 0 : 1] = m.part(s < 0 ? "legR" : "legL", body, sd * 0.058f, 0.17f, 0, l);
		}
		final Part armR = arm[0];
		final Part armL = arm[1];
		final Part legR = leg[0];
		final Part legL = leg[1];

		m.anim = (p, t, walk, mv) -> {
			float s = sin(walk);
			float run = p.run;
			float j = p.jump >= 0.0f ? sin((float) Math.PI * p.jump) : 0.0f;
			float groan = pulse(t, 6.5f, 0.0f, 30.0f);
			float glance = pulse(t, 9.0f, 2.0f, 10.0f);
			float idle = 1.0f - mv;
			body.rz = 3.0f * sin(t * 1.3f) * idle + (5.0f + 4.0f * run) * s * mv;
			body.rx = 6.0f * mv + 16.0f * run + 5.0f * groan * -1.0f;
			body.ty = 0.014f * Math.abs(s) * mv * (1.0f + run) + 0.01f * sin(t * 2.0f) * idle;
			body.ry = 4.0f * s * mv;
			head.rz = 7.0f * sin(t * 0.9f + 1.0f) * idle - 7.0f * s * mv + 6.0f * glance;
			head.rx = -10.0f * run - 24.0f * groan + 4.0f * sin(t * 1.7f) * idle;
			head.ry = 28.0f * glance * (sin(t * 0.7f) > 0 ? 1 : -1) + 5.0f * sin(t * 2.0f) * mv;
			jaw.rx = 6.0f + 9.0f * pulse(t, 1.7f, 0.0f, 6.0f) + 34.0f * groan + 10.0f * run * Math.abs(s);
			brain.ty = 0.006f * sin(t * 4.0f);
			brain.rz = 6.0f * sin(t * 2.2f);
			float flail = 38.0f * run;
			armL.rx = -78.0f + 12.0f * sin(t * 1.7f) * idle - (16.0f + flail) * s * mv - 14.0f * groan;
			armR.rx = -72.0f + 10.0f * sin(t * 1.9f + 1.0f) * idle + (16.0f + flail) * s * mv - 14.0f * groan;
			armL.rz = -3.0f - 22.0f * run * Math.abs(s);
			armR.rz = 3.0f + 22.0f * run * Math.abs(s);
			float step = 34.0f * (1.0f + 0.6f * run);
			legL.rx = step * s * mv;
			legR.rx = -step * s * mv + 8.0f * mv;
			if (p.jump >= 0.0f) {
				armL.rx = -78.0f - 95.0f * j;
				armR.rx = -72.0f - 100.0f * j;
				legL.rx = -50.0f * j;
				legR.rx = -30.0f * j;
				jaw.rx = 30.0f * j;
				body.rx = -6.0f * j;
			}
		};
		return m;
	}

	// ---------- Желейка (медуза) ----------

	private static ScriptedPet jelly() {
		ScriptedPet m = new ScriptedPet();
		Part root = m.part("root", null, 0, 0.5f, 0, null);

		Voxels bell = vox();
		bell.fill(-0.26f, 0.44f, -0.26f, 0.26f, 0.74f, 0.26f, (x, y, z) -> {
			float a = x / 0.22f;
			float c = (y - 0.5f) / 0.18f;
			float d = z / 0.22f;
			if (a * a + c * c + d * d > 1.0f || y < 0.46f) return false;
			float ia = x / 0.18f;
			float ic = (y - 0.49f) / 0.14f;
			float id = z / 0.18f;
			if (ia * ia + ic * ic + id * id < 1.0f) return false;
			float r = (float) Math.sqrt(x * x + z * z);
			float ang = (float) Math.atan2(z, x);
			return !(y < 0.52f && r > 0.185f + 0.035f * (float) Math.cos(ang * 8.0f));
		}, (x, y, z) -> {
			int c = Voxels.mix(0xE6C2FF, 0xFFB3DD, Voxels.smooth(0.66f, 0.46f, y));
			float sp = Voxels.grain(x, y, z, R);
			float l = 0.95f + 0.1f * sp;
			if (sp > 0.93f) c = 0xFFFFFF;
			return Voxels.lum(c, l);
		});
		float zf = 0.15f;
		face(bell, 0.07f, 0.57f, 0.026f, 0.032f, zf, 0x3A2457);
		face(bell, -0.07f, 0.57f, 0.026f, 0.032f, zf, 0x3A2457);
		face(bell, 0.074f, 0.58f, 0.009f, 0.011f, zf, 0xFFFFFF);
		face(bell, -0.066f, 0.58f, 0.009f, 0.011f, zf, 0xFFFFFF);
		face(bell, 0.12f, 0.53f, 0.03f, 0.02f, zf, 0xFF7FB6);
		face(bell, -0.12f, 0.53f, 0.03f, 0.02f, zf, 0xFF7FB6);
		face(bell, 0.0f, 0.525f, 0.018f, 0.011f, zf, 0x6B2F5C);
		Part bellP = m.part("bell", root, 0, 0.5f, 0, bell);

		final java.util.List<Part> chains = new java.util.ArrayList<>();
		final int segs = 4;
		for (int i = 0; i < 6; i++) {
			float ang = i * (float) Math.PI / 3.0f + 0.3f;
			float x = cos(ang) * 0.12f;
			float z = sin(ang) * 0.12f;
			Part prev = root;
			for (int j = 0; j < segs; j++) {
				final int jj = j;
				float y0 = 0.47f - j * 0.075f;
				Voxels sv = small(x, y0 - 0.04f, z, 0.07f);
				int c0 = Voxels.mix(0xFFA6D8, 0x9BE3FF, jj / (float) (segs - 1));
				sv.tube(x, y0, z, 0.017f - jj * 0.002f, x, y0 - 0.075f, z, 0.015f - jj * 0.002f, tex(c0));
				if (j == segs - 1) sv.ellipsoid(x, y0 - 0.085f, z, 0.026f, 0.026f, 0.026f, flat(0xFFFFFF));
				prev = m.part("t" + i + "_" + j, prev, x, y0, z, sv);
				chains.add(prev);
			}
		}
		final java.util.List<Part> oral = new java.util.ArrayList<>();
		for (int s = -1; s <= 1; s += 2) {
			Part prev = root;
			for (int j = 0; j < 4; j++) {
				float x = s * 0.04f;
				float y0 = 0.47f - j * 0.07f;
				Voxels sv = small(x, y0 - 0.04f, 0.0f, 0.07f);
				sv.tube(x, y0, 0.0f, 0.03f - j * 0.004f, x, y0 - 0.07f, 0.0f, 0.026f - j * 0.004f, tex(Voxels.mix(0xD9B8FF, 0xFFC8E8, j / 3.0f)));
				prev = m.part("o" + s + j, prev, x, y0, 0.0f, sv);
				oral.add(prev);
			}
		}

		m.anim = (p, t, walk, mv) -> {
			float j = p.jump >= 0.0f ? sin((float) Math.PI * p.jump) : 0.0f;
			float rate = 2.4f + 2.6f * mv + 2.0f * p.run + 4.0f * j;
			float ph = t * rate;
			float contr = 0.5f + 0.5f * sin(ph);
			bellP.sy = 1.0f - (0.12f + 0.05f * mv) * contr;
			bellP.sx = 1.0f + 0.08f * contr;
			bellP.sz = 1.0f + 0.08f * contr;
			root.ty = 0.045f * sin(ph - 1.2f) + 0.03f * sin(t * 0.7f) + 0.09f * j;
			root.tx = 0.02f * sin(t * 0.5f);
			root.rx = 12.0f * mv + 8.0f * p.run + 2.0f * sin(t * 0.9f);
			root.rz = -p.turn * 16.0f + 2.5f * sin(t * 0.8f);
			root.ry = 8.0f * sin(t * 0.35f) * (1.0f - mv);
			int k = 0;
			for (Part c : chains) {
				int jj = k % segs;
				int ci = k / segs;
				float amp = 6.0f + 3.5f * jj;
				float lag = t * 3.0f - jj * 0.9f + ci * 1.1f - ph * 0.25f;
				c.rx = amp * sin(lag) + (5.0f + 6.0f * p.run) * mv + 7.0f * contr;
				c.rz = (amp - 1.0f) * cos(lag * 0.83f + ci);
				k++;
			}
			k = 0;
			for (Part c : oral) {
				int jj = k % 4;
				c.rx = (6.0f + 3.0f * jj) * sin(t * 2.1f - jj * 0.8f + k) + 8.0f * mv;
				c.rz = (4.0f + 2.0f * jj) * cos(t * 1.7f - jj * 0.7f + k);
				k++;
			}
		};
		return m;
	}

	// ---------- Тучка ----------

	private static ScriptedPet cloud() {
		ScriptedPet m = new ScriptedPet();
		Voxels b = vox();
		final Paint white = (x, y, z) -> Voxels.lum(Voxels.mix(0xCDE7FF, 0xFFFFFF, Voxels.smooth(0.3f, 0.5f, y)),
				1.08f + 0.06f * Voxels.grain(x, y, z, R));
		b.ellipsoid(0, 0.4f, 0, 0.19f, 0.12f, 0.15f, white);
		b.ellipsoid(-0.12f, 0.43f, 0, 0.1f, 0.09f, 0.09f, white);
		b.ellipsoid(0.12f, 0.43f, 0, 0.1f, 0.09f, 0.09f, white);
		b.ellipsoid(0, 0.5f, -0.01f, 0.12f, 0.09f, 0.1f, white);
		b.ellipsoid(-0.06f, 0.35f, 0.08f, 0.08f, 0.06f, 0.06f, white);
		b.ellipsoid(0.06f, 0.35f, 0.08f, 0.08f, 0.06f, 0.06f, white);
		b.ellipsoid(0, 0.33f, -0.07f, 0.1f, 0.06f, 0.08f, white);
		float zf = 0.1f;
		face(b, 0.06f, 0.425f, 0.016f, 0.026f, zf, 0x3A3F66);
		face(b, -0.06f, 0.425f, 0.016f, 0.026f, zf, 0x3A3F66);
		face(b, 0.064f, 0.435f, 0.007f, 0.01f, zf, 0xFFFFFF);
		face(b, -0.056f, 0.435f, 0.007f, 0.01f, zf, 0xFFFFFF);
		face(b, 0.105f, 0.385f, 0.03f, 0.02f, zf, 0xFFA8C8);
		face(b, -0.105f, 0.385f, 0.03f, 0.02f, zf, 0xFFA8C8);
		b.paintOver(-0.05f, 0.34f, zf, 0.05f, 0.4f, 0.4f, (x, y, z) -> Math.abs(x) < 0.04f
				&& Math.abs(y - (0.37f + 5.0f * x * x)) < 0.008f, flat(0x3A3F66));
		Part body = m.part("body", null, 0, 0.4f, 0, b);

		Part[] hands = new Part[2];
		for (int s = -1; s <= 1; s += 2) {
			Voxels hv = small(s * 0.235f, 0.38f, 0.02f, 0.1f);
			hv.ellipsoid(s * 0.235f, 0.38f, 0.02f, 0.05f, 0.045f, 0.045f, white);
			hv.ellipsoid(s * 0.27f, 0.395f, 0.02f, 0.03f, 0.03f, 0.03f, white);
			hands[s < 0 ? 0 : 1] = m.part("hand" + s, body, s * 0.18f, 0.4f, 0.0f, hv);
		}
		final Part handR = hands[0];
		final Part handL = hands[1];

		Voxels rv = box(-0.08f, 0.1f, -0.45f, 0.08f, 0.55f, 0.05f);
		rv.fill(-0.04f, 0.1f, -0.45f, 0.04f, 0.55f, 0.05f, (x, y, z) -> {
			float dy = y - 0.3f;
			float dz = z + 0.2f;
			float d = (float) Math.sqrt(dy * dy + dz * dz);
			return dy >= -0.02f && d >= 0.075f && d <= 0.135f && Math.abs(x) <= 0.03f;
		}, (x, y, z) -> {
			float dy = y - 0.3f;
			float dz = z + 0.2f;
			float d = (float) Math.sqrt(dy * dy + dz * dz);
			return Voxels.lum(rainbow((d - 0.075f) / 0.06f * 0.84f), 1.0f);
		});
		Part rainbow = m.part("rainbow", body, 0, 0.3f, -0.12f, rv);

		final Part[] drops = new Part[4];
		for (int i = 0; i < 4; i++) {
			float x = -0.1f + i * 0.067f;
			float z = (i % 2 == 0) ? 0.02f : -0.04f;
			Voxels dv = small(x, 0.27f, z, 0.05f);
			dv.ellipsoid(x, 0.27f, z, 0.016f, 0.022f, 0.016f, flat(0x7CC4FF));
			dv.paintOver(x - 0.01f, 0.27f, z - 0.01f, x + 0.01f, 0.3f, z + 0.02f, (xx, yy, zz) -> yy > 0.275f, flat(0xD6EEFF));
			drops[i] = m.part("drop" + i, body, x, 0.27f, z, dv);
		}
		final Part[] stars = new Part[2];
		for (int i = 0; i < 2; i++) {
			Voxels sv = small(0.0f, 0.42f, 0.0f, 0.36f);
			final float cx = 0.0f;
			sv.fill(0.2f, 0.3f, -0.04f, 0.3f, 0.5f, 0.04f, (x, y, z) -> {
				float dx = Math.abs(x - 0.25f);
				float dy = Math.abs(y - 0.4f);
				return Math.sqrt(dx) + Math.sqrt(dy) <= Math.sqrt(0.05f) && Math.abs(z) <= 0.02f;
			}, (x, y, z) -> Voxels.lum(0xFFE45E, 0.98f + 0.1f * Voxels.grain(x, y, z, R)));
			stars[i] = m.part("star" + i, body, 0, 0.42f, 0, sv);
		}

		m.anim = (p, t, walk, mv) -> {
			float j = p.jump >= 0.0f ? sin((float) Math.PI * p.jump) : 0.0f;
			float breathe = sin(t * 1.8f);
			body.ty = 0.035f * sin(t * 1.5f) + 0.03f * p.run * sin(t * 6.0f) + 0.07f * j;
			body.sy = 1.0f + 0.04f * breathe + 0.12f * j - 0.05f * mv;
			body.sx = 1.0f - 0.02f * breathe + 0.1f * j + 0.05f * mv;
			body.sz = body.sx;
			body.rx = 10.0f * mv + 8.0f * p.run;
			body.rz = -p.turn * 14.0f + 2.0f * sin(t * 0.9f);
			body.ry = 6.0f * sin(t * 0.5f) * (1.0f - mv);
			handL.rz = -(14.0f + 16.0f * sin(t * 2.0f)) - 40.0f * j - 25.0f * pulse(t, 7.0f, 0.0f, 8.0f);
			handR.rz = (14.0f + 16.0f * sin(t * 2.0f + 1.6f)) + 40.0f * j;
			handL.rx = 10.0f * sin(t * 2.3f);
			handR.rx = -10.0f * sin(t * 2.1f);
			rainbow.rx = -6.0f * mv - 10.0f * p.run + 5.0f * sin(t * 3.0f);
			rainbow.ry = -p.turn * 20.0f + 6.0f * sin(t * 2.2f);
			rainbow.sy = 1.0f + 0.06f * sin(t * 2.6f);
			for (int i = 0; i < drops.length; i++) {
				float f = (t * 0.7f + i * 0.25f) % 1.0f;
				drops[i].ty = -f * 0.3f;
				float k = f < 0.1f ? f / 0.1f : (f > 0.8f ? (1.0f - f) / 0.2f : 1.0f);
				drops[i].sx = k;
				drops[i].sy = k;
				drops[i].sz = k;
			}
			for (int i = 0; i < 2; i++) {
				stars[i].ry = (t * (70.0f + 90.0f * mv + 120.0f * j) + i * 180.0f);
				stars[i].rz = 20.0f * (i == 0 ? 1 : -1);
				float tw = 0.85f + 0.2f * sin(t * 5.0f + i * 2.0f);
				stars[i].sx = tw;
				stars[i].sy = tw;
				stars[i].sz = tw;
			}
		};
		return m;
	}

	// ---------- Кристаллик ----------

	private static ScriptedPet crystal() {
		ScriptedPet m = new ScriptedPet();
		Voxels core = vox();
		core.fill(-0.15f, 0.28f, -0.15f, 0.15f, 0.62f, 0.15f, (x, y, z) ->
				Math.abs(x) / 0.12f + Math.abs(y - 0.45f) / 0.17f + Math.abs(z) / 0.12f <= 1.0f,
				(x, y, z) -> Voxels.lum(Voxels.mix(0x7DE8FF, 0xFF9AE8, Voxels.smooth(0.3f, 0.6f, y + 0.08f * x)),
						1.0f + 0.12f * Voxels.grain(x, y, z, R)));
		core.paintOver(-0.04f, 0.4f, -0.04f, 0.04f, 0.5f, 0.04f, (x, y, z) -> true, flat(0xFFFFFF));
		core.paintOver(-0.12f, 0.43f, 0.03f, 0.12f, 0.49f, 0.2f, (x, y, z) -> (Math.abs(x - 0.045f) < 0.02f || Math.abs(x + 0.045f) < 0.02f)
				&& Math.abs(y - 0.46f) < 0.03f, flat(0x2A2A5A));
		core.paintOver(-0.12f, 0.43f, 0.03f, 0.12f, 0.49f, 0.2f, (x, y, z) -> (Math.abs(x - 0.05f) < 0.007f || Math.abs(x + 0.04f) < 0.007f)
				&& y > 0.465f && y < 0.49f, flat(0xFFFFFF));
		Part body = m.part("core", null, 0, 0.45f, 0, core);

		final int[] cols = {0xFF9FC8, 0xA6F0C8, 0xFFE58A, 0x8ED8FF, 0xC3A6FF, 0xFFBE8A};
		Part ringA = m.part("ringA", body, 0, 0.45f, 0, null);
		Part ringB = m.part("ringB", body, 0, 0.45f, 0, null);
		final Part[] shards = new Part[6];
		for (int i = 0; i < 6; i++) {
			final int c = cols[i];
			float rad = i < 3 ? 0.25f : 0.31f;
			Voxels sv = small(0, 0.45f, 0, 0.4f);
			final float rr = rad;
			sv.fill(rr - 0.05f, 0.37f, -0.05f, rr + 0.05f, 0.55f, 0.05f, (x, y, z) ->
					Math.abs(x - rr) / 0.035f + Math.abs(y - 0.46f) / 0.085f + Math.abs(z) / 0.035f <= 1.0f,
					(x, y, z) -> Voxels.lum(Voxels.mix(c, 0xFFFFFF, Voxels.smooth(0.36f, 0.56f, y) * 0.5f), 1.0f + 0.1f * Voxels.grain(x, y, z, R)));
			shards[i] = m.part("shard" + i, i < 3 ? ringA : ringB, 0, 0.45f, 0, sv);
		}
		m.anim = (p, t, walk, mv) -> {
			float j = p.jump >= 0.0f ? sin((float) Math.PI * p.jump) : 0.0f;
			float spin = 40.0f + 100.0f * mv + 120.0f * p.run + 300.0f * j;
			body.ty = 0.04f * sin(t * 1.8f) + 0.08f * j;
			body.ry = t * 18.0f * (1.0f - mv) + 8.0f * sin(t * 0.7f);
			body.rx = 8.0f * mv + 10.0f * p.run;
			body.rz = -p.turn * 14.0f;
			float pulse = 1.45f + 0.06f * sin(t * 3.0f) + 0.08f * j;
			body.sx = pulse;
			body.sy = pulse;
			body.sz = pulse;
			ringA.rz = 22.0f + 6.0f * sin(t * 0.8f);
			ringB.rz = -28.0f + 6.0f * sin(t * 0.7f + 1.0f);
			ringB.rx = 18.0f;
			float open = 1.0f + 0.16f * j + 0.06f * mv;
			ringA.sx = open;
			ringA.sz = open;
			ringB.sx = open;
			ringB.sz = open;
			for (int i = 0; i < 6; i++) {
				float dir = i < 3 ? 1.0f : -1.0f;
				shards[i].ry = dir * (t * spin + i * 120.0f);
				float bob = 0.02f * sin(t * 2.0f + i);
				shards[i].ty = bob;
			}
		};
		return m;
	}

	// ---------- Улиточка ----------

	private static ScriptedPet snail() {
		ScriptedPet m = new ScriptedPet();
		final int cream = 0xFFDDBF;
		Voxels b = vox();
		rbox(b, 0, 0.07f, -0.02f, 0.085f, 0.06f, 0.12f, tex(cream));
		Part body = m.part("body", null, 0, 0.05f, 0, b);

		Voxels sh = vox();
		sh.fill(-0.15f, 0.04f, -0.2f, 0.15f, 0.4f, 0.16f, (x, y, z) -> {
			float a = x / 0.1f;
			float c = (y - 0.21f) / 0.17f;
			float d = (z + 0.02f) / 0.17f;
			return a * a * a * a + c * c + d * d <= 1.0f;
		}, (x, y, z) -> {
			float dy = y - 0.21f;
			float dz = z + 0.02f;
			float r = (float) Math.sqrt(dy * dy + dz * dz);
			float th = (float) Math.atan2(dy, dz);
			float u = (th / 6.2831853f + r * 3.2f) * (x > 0 ? 1.0f : -1.0f);
			return Voxels.lum(rainbow(u), 0.97f + 0.08f * Voxels.grain(x, y, z, R));
		});
		sh.paintOver(-0.2f, 0.18f, -0.08f, 0.2f, 0.24f, 0.04f, (x, y, z) -> Math.abs(x) > 0.07f && Math.hypot(y - 0.21f, z + 0.02f) < 0.03f, flat(0xFFFFFF));
		Part shell = m.part("shell", body, 0, 0.1f, -0.02f, sh);

		Voxels hv = vox();
		rbox(hv, 0, 0.1f, 0.17f, 0.07f, 0.07f, 0.075f, tex(cream));
		float zf = 0.2f;
		face(hv, 0.035f, 0.11f, 0.016f, 0.02f, zf, 0x3A2A3F);
		face(hv, -0.035f, 0.11f, 0.016f, 0.02f, zf, 0x3A2A3F);
		face(hv, 0.039f, 0.118f, 0.006f, 0.008f, zf, 0xFFFFFF);
		face(hv, -0.031f, 0.118f, 0.006f, 0.008f, zf, 0xFFFFFF);
		face(hv, 0.06f, 0.075f, 0.018f, 0.012f, zf - 0.02f, 0xFFA8B8);
		face(hv, -0.06f, 0.075f, 0.018f, 0.012f, zf - 0.02f, 0xFFA8B8);
		hv.paintOver(-0.05f, 0.05f, zf - 0.03f, 0.05f, 0.1f, 0.4f, (x, y, z) -> Math.abs(x) < 0.025f && Math.abs(y - (0.083f + 6.0f * x * x)) < 0.006f, flat(0x7A3F55));
		Part head = m.part("head", body, 0, 0.08f, 0.1f, hv);

		Voxels tv = small(0, 0.05f, -0.2f, 0.16f);
		tv.ellipsoid(0, 0.045f, -0.2f, 0.05f, 0.035f, 0.1f, tex(cream));
		tv.ellipsoid(0, 0.035f, -0.3f, 0.03f, 0.022f, 0.06f, tex(cream));
		Part tail = m.part("tail", body, 0, 0.05f, -0.12f, tv);

		Part[] eyes = new Part[2];
		for (int s = -1; s <= 1; s += 2) {
			float x = s * 0.04f;
			Voxels ev = small(x, 0.19f, 0.2f, 0.13f);
			ev.tube(x, 0.14f, 0.19f, 0.012f, x * 1.3f, 0.23f, 0.2f, 0.011f, tex(cream));
			ev.ellipsoid(x * 1.3f, 0.245f, 0.205f, 0.03f, 0.03f, 0.03f, flat(0xFFFFFF));
			face(ev, x * 1.3f, 0.245f, 0.03f, 0.03f, 0.21f, 0x3A2A3F);
			eyes[s < 0 ? 0 : 1] = m.part("eye" + s, head, x, 0.14f, 0.19f, ev);
		}
		final Part eyeR = eyes[0];
		final Part eyeL = eyes[1];

		m.anim = (p, t, walk, mv) -> {
			float w = walk * 0.9f;
			float j = p.jump >= 0.0f ? sin((float) Math.PI * p.jump) : 0.0f;
			float run = p.run;
			body.sz = 1.0f + (0.06f + 0.06f * run) * sin(w) * mv;
			body.sy = 1.0f - 0.05f * sin(w) * mv + 0.03f * sin(t * 1.6f);
			body.rx = -4.0f * mv - 10.0f * run;
			body.ty = 0.012f * Math.abs(sin(w * 0.5f)) * mv + 0.09f * j;
			head.tz = 0.02f * mv + 0.015f * run - 0.05f * j;
			head.rx = -6.0f * mv + 6.0f * sin(t * 1.2f) * (1.0f - mv) + 12.0f * pulse(t, 8.0f, 1.0f, 12.0f) + 4.0f * sin(w + 1.0f) * mv;
			head.ry = 14.0f * sin(t * 0.5f) * (1.0f - mv);
			tail.rx = -6.0f * mv + 5.0f * sin(w - 1.2f) * mv;
			tail.ry = 12.0f * sin(t * 1.1f) + 8.0f * p.turn;
			shell.rz = 2.5f * sin(w + 0.5f) * mv - p.turn * 6.0f + 1.2f * sin(t * 1.4f);
			shell.rx = 3.0f * sin(w - 0.4f) * mv - 8.0f * run + 5.0f * j;
			shell.ty = 0.02f * j + 0.006f * sin(w * 2.0f) * mv;
			float hide = j;
			eyeL.rx = (-10.0f + 8.0f * sin(t * 1.9f)) + 25.0f * hide + 12.0f * run;
			eyeR.rx = (-10.0f + 8.0f * sin(t * 1.6f + 1.0f)) + 25.0f * hide + 12.0f * run;
			eyeL.rz = -14.0f + 10.0f * sin(t * 1.3f + 2.0f) - 6.0f * p.turn;
			eyeR.rz = 14.0f + 10.0f * sin(t * 1.5f);
			eyeL.sy = 1.0f - 0.55f * hide;
			eyeR.sy = 1.0f - 0.55f * hide;
		};
		return m;
	}

	// ---------- Пингвинчик ----------

	private static ScriptedPet penguin() {
		ScriptedPet m = new ScriptedPet();
		final int navy = 0x4D6FB8;
		final int navyD = 0x3A55A0;
		final int belly = 0xFFFFFF;
		final int orange = 0xFFA43A;
		Voxels b = vox();
		rbox(b, 0, 0.22f, 0, 0.115f, 0.16f, 0.1f, tex(navy));
		b.paintOver(-0.2f, 0.1f, 0.02f, 0.2f, 0.34f, 0.2f, (x, y, z) -> {
			float a = x / 0.085f;
			float c = (y - 0.22f) / 0.135f;
			return a * a + c * c <= 1.0f && z > 0.02f;
		}, (x, y, z) -> Voxels.lum(belly, 0.96f + 0.06f * Voxels.grain(x, y, z, R)));
		Part body = m.part("body", null, 0, 0.22f, 0, b);

		Voxels h = vox();
		rbox(h, 0, 0.46f, 0.005f, 0.115f, 0.1f, 0.1f, tex(navy));
		float zf = 0.085f;
		face(h, 0.05f, 0.47f, 0.045f, 0.05f, zf, 0xFFFFFF);
		face(h, -0.05f, 0.47f, 0.045f, 0.05f, zf, 0xFFFFFF);
		face(h, 0.05f, 0.47f, 0.026f, 0.034f, zf, 0x23294A);
		face(h, -0.05f, 0.47f, 0.026f, 0.034f, zf, 0x23294A);
		face(h, 0.056f, 0.482f, 0.01f, 0.012f, zf, 0xFFFFFF);
		face(h, -0.044f, 0.482f, 0.01f, 0.012f, zf, 0xFFFFFF);
		face(h, 0.092f, 0.42f, 0.024f, 0.016f, zf - 0.02f, 0xFF9AB4);
		face(h, -0.092f, 0.42f, 0.024f, 0.016f, zf - 0.02f, 0xFF9AB4);
		h.box(-0.03f, 0.41f, 0.085f, 0.03f, 0.445f, 0.14f, flat(orange));
		h.box(-0.025f, 0.395f, 0.085f, 0.025f, 0.41f, 0.125f, flat(0xFF8A2A));
		Part head = m.part("head", body, 0, 0.37f, 0, h);

		Voxels sc = vox();
		sc.fill(-0.15f, 0.33f, -0.15f, 0.15f, 0.43f, 0.15f, (x, y, z) -> {
			float r = (float) Math.sqrt(x * x + z * z);
			return Math.abs(r - 0.1f) < 0.03f && Math.abs(y - 0.375f) < 0.032f;
		}, (x, y, z) -> (((int) Math.floor((x + 1.0f) / 0.05f)) % 2 == 0) ? 0xFF6B7F : 0xFFFFFF);
		Part scarf = m.part("scarf", body, 0, 0.37f, 0, sc);
		Voxels st = box(-0.08f, 0.15f, -0.2f, 0.08f, 0.4f, 0.05f);
		st.box(0.03f, 0.22f, -0.13f, 0.08f, 0.37f, -0.09f, (x, y, z) -> (((int) Math.floor(y / 0.05f)) % 2 == 0) ? 0xFF6B7F : 0xFFFFFF);
		Part scarfTail = m.part("scarfTail", scarf, 0.055f, 0.37f, -0.1f, st);

		Part[] fl = new Part[2];
		Part[] ft = new Part[2];
		for (int s = -1; s <= 1; s += 2) {
			final float sd = s;
			Voxels f = box(sd * 0.13f - 0.1f, 0.05f, -0.1f, sd * 0.13f + 0.1f, 0.35f, 0.1f);
			f.tube(sd * 0.125f, 0.31f, 0.0f, 0.03f, sd * 0.16f, 0.17f, -0.01f, 0.026f, tex(navyD));
			fl[s < 0 ? 0 : 1] = m.part("flip" + s, body, sd * 0.125f, 0.31f, 0, f);
			Voxels fv = box(sd * 0.055f - 0.07f, -0.01f, -0.08f, sd * 0.055f + 0.07f, 0.1f, 0.16f);
			fv.box(sd * 0.055f - 0.04f, 0.0f, -0.02f, sd * 0.055f + 0.04f, 0.03f, 0.11f, flat(orange));
			fv.box(sd * 0.055f - 0.035f, 0.03f, 0.0f, sd * 0.055f + 0.035f, 0.075f, 0.04f, flat(orange));
			ft[s < 0 ? 0 : 1] = m.part("foot" + s, body, sd * 0.055f, 0.08f, 0.02f, fv);
		}
		final Part flR = fl[0];
		final Part flL = fl[1];
		final Part ftR = ft[0];
		final Part ftL = ft[1];

		m.anim = (p, t, walk, mv) -> {
			float s = sin(walk);
			float run = p.run;
			float j = p.jump >= 0.0f ? sin((float) Math.PI * p.jump) : 0.0f;
			float sl = sstep(0.35f, 0.75f, run);
			float flap = pulse(t, 8.0f, 0.0f, 16.0f);
			float glance = pulse(t, 6.0f, 1.0f, 10.0f);
			body.rz = 12.0f * s * mv * (1.0f - sl) + 1.5f * sin(t * 1.2f) * (1.0f - mv);
			body.ty = 0.012f * Math.abs(cos(walk)) * mv * (1.0f - sl) - 0.1f * sl + 0.05f * j;
			body.tz = 0.06f * sl;
			body.rx = 78.0f * sl + 6.0f * mv * (1.0f - sl);
			body.ry = 4.0f * s * mv;
			head.rx = -62.0f * sl + 3.0f * sin(t * 1.5f) - 10.0f * flap;
			head.ry = 32.0f * glance * (sin(t * 0.8f) > 0 ? 1 : -1) + 6.0f * sin(t * 0.6f) * (1.0f - mv);
			head.rz = -8.0f * s * mv * (1.0f - sl);
			float sw = 30.0f + 30.0f * run;
			flL.rz = -(12.0f + 18.0f * Math.abs(s) * mv) * (1.0f - sl) - 70.0f * flap - 110.0f * j - 6.0f * sin(t * 1.3f);
			flR.rz = (12.0f + 18.0f * Math.abs(s) * mv) * (1.0f - sl) + 70.0f * flap + 110.0f * j + 6.0f * sin(t * 1.3f + 1.0f);
			flL.rx = 70.0f * sl - 12.0f * s * mv * (1.0f - sl);
			flR.rx = 70.0f * sl + 12.0f * s * mv * (1.0f - sl);
			ftL.ty = 0.03f * Math.max(0.0f, s) * mv * (1.0f - sl);
			ftR.ty = 0.03f * Math.max(0.0f, -s) * mv * (1.0f - sl);
			ftL.rx = -24.0f * Math.max(0.0f, s) * mv * (1.0f - sl) + 85.0f * sl - 40.0f * j;
			ftR.rx = -24.0f * Math.max(0.0f, -s) * mv * (1.0f - sl) + 85.0f * sl - 40.0f * j;
			ftL.ry = 8.0f * sl;
			ftR.ry = -8.0f * sl;
			scarfTail.rx = 18.0f * mv + 30.0f * run + 8.0f * sin(t * 3.0f + walk * 0.5f);
			scarfTail.rz = 10.0f * sin(t * 2.2f) - p.turn * 24.0f;
		};
		return m;
	}

	// ---------- Мухоморчик ----------

	private static ScriptedPet mushroom() {
		ScriptedPet m = new ScriptedPet();
		Voxels b = vox();
		rbox(b, 0, 0.17f, 0, 0.09f, 0.15f, 0.085f, tex(0xFFF0D8));
		float zf = 0.07f;
		face(b, 0.04f, 0.2f, 0.022f, 0.03f, zf, 0x4A2F3A);
		face(b, -0.04f, 0.2f, 0.022f, 0.03f, zf, 0x4A2F3A);
		face(b, 0.045f, 0.21f, 0.008f, 0.011f, zf, 0xFFFFFF);
		face(b, -0.035f, 0.21f, 0.008f, 0.011f, zf, 0xFFFFFF);
		face(b, 0.068f, 0.15f, 0.022f, 0.015f, zf - 0.02f, 0xFF9AAE);
		face(b, -0.068f, 0.15f, 0.022f, 0.015f, zf - 0.02f, 0xFF9AAE);
		b.paintOver(-0.05f, 0.1f, zf - 0.02f, 0.05f, 0.18f, 0.4f, (x, y, z) -> Math.abs(x) < 0.025f && Math.abs(y - (0.14f + 7.0f * x * x)) < 0.006f, flat(0x8A4457));
		Part body = m.part("stem", null, 0, 0.05f, 0, b);

		Voxels cv = vox();
		cv.fill(-0.24f, 0.28f, -0.24f, 0.24f, 0.5f, 0.24f, (x, y, z) -> {
			float a = x / 0.21f;
			float c = (y - 0.31f) / 0.17f;
			float d = z / 0.21f;
			return a * a + c * c + d * d <= 1.0f && y >= 0.285f;
		}, (x, y, z) -> {
			if (y < 0.3f) return Voxels.lum(0xFFE6C4, 0.95f + 0.08f * Voxels.grain(x, y, z, R));
			return Voxels.lum(0xFF6B7D, 0.97f + 0.1f * Voxels.grain(x, y, z, R));
		});
		for (int i = 0; i < 9; i++) {
			float ang = i * 2.399f;
			float rr = 0.04f + 0.14f * (float) Math.sqrt((i + 0.5f) / 9.0f);
			final float sx = cos(ang) * rr;
			final float sz = sin(ang) * rr;
			final float sy = 0.31f + 0.16f * (1.0f - (rr / 0.21f) * (rr / 0.21f)) - 0.01f;
			final float sr = 0.025f + 0.01f * (i % 3);
			cv.paintOver(sx - sr, sy - sr, sz - sr, sx + sr, sy + sr, sz + sr, (x, y, z) -> {
				float dx = x - sx;
				float dy = (y - sy) * 0.7f;
				float dz = z - sz;
				return dx * dx + dy * dy + dz * dz <= sr * sr && y > 0.33f;
			}, flat(0xFFFFFF));
		}
		Part cap = m.part("cap", body, 0, 0.29f, 0, cv);

		Part[] arms = new Part[2];
		Part[] feet = new Part[2];
		for (int s = -1; s <= 1; s += 2) {
			final float sd = s;
			Voxels a = small(sd * 0.1f, 0.18f, 0, 0.1f);
			a.tube(sd * 0.085f, 0.22f, 0, 0.022f, sd * 0.125f, 0.15f, 0.01f, 0.02f, tex(0xFFF0D8));
			a.ellipsoid(sd * 0.128f, 0.14f, 0.01f, 0.026f, 0.026f, 0.026f, tex(0xFFF0D8));
			arms[s < 0 ? 0 : 1] = m.part("arm" + s, body, sd * 0.085f, 0.22f, 0, a);
			Voxels f = small(sd * 0.05f, 0.04f, 0.03f, 0.1f);
			rbox(f, sd * 0.05f, 0.035f, 0.035f, 0.04f, 0.03f, 0.06f, tex(0xFFC8A0));
			feet[s < 0 ? 0 : 1] = m.part("foot" + s, body, sd * 0.05f, 0.06f, 0.0f, f);
		}
		final Part armR = arms[0];
		final Part armL = arms[1];
		final Part footR = feet[0];
		final Part footL = feet[1];
		final Part[] spores = new Part[4];
		for (int i = 0; i < 4; i++) {
			float x = (i - 1.5f) * 0.09f;
			float z = (i % 2 == 0 ? 0.08f : -0.07f);
			Voxels sv = small(x, 0.3f, z, 0.05f);
			sv.ellipsoid(x, 0.3f, z, 0.016f, 0.016f, 0.016f, flat(i % 2 == 0 ? 0xFFF5A0 : 0xCFFFB0));
			spores[i] = m.part("spore" + i, cap, x, 0.3f, z, sv);
		}
		m.anim = (p, t, walk, mv) -> {
			float s = sin(walk);
			float run = p.run;
			float j = p.jump >= 0.0f ? sin((float) Math.PI * p.jump) : 0.0f;
			float bounce = Math.abs(s);
			float idle = 1.0f - mv;
			body.sy = 1.0f + 0.05f * sin(t * 2.0f) * idle - 0.1f * (1.0f - bounce) * mv * (1.0f + run) + 0.12f * j;
			body.sx = 1.0f / (float) Math.sqrt(body.sy);
			body.sz = body.sx;
			body.ty = 0.04f * bounce * mv * (1.0f + run) + 0.1f * j;
			body.rx = 6.0f * mv + 14.0f * run;
			body.rz = 3.0f * sin(t * 1.1f) * idle + 5.0f * s * mv;
			cap.rz = -p.turn * 16.0f + 7.0f * sin(walk + 1.2f) * mv + 4.0f * sin(t * 1.4f) * idle;
			cap.rx = -12.0f * mv - 10.0f * run + 5.0f * sin(walk - 0.8f) * mv - 8.0f * pulse(t, 7.0f, 0.0f, 10.0f);
			cap.ty = 0.012f * sin(walk - 1.0f) * mv + 0.05f * j + 0.008f * sin(t * 2.4f);
			cap.sy = 1.0f - 0.05f * (1.0f - bounce) * mv + 0.05f * j;
			footL.rx = 30.0f * s * mv * (1.0f + 0.6f * run) - 20.0f * j;
			footR.rx = -30.0f * s * mv * (1.0f + 0.6f * run) - 20.0f * j;
			footL.ty = 0.012f * Math.max(0.0f, -s) * mv;
			footR.ty = 0.012f * Math.max(0.0f, s) * mv;
			armL.rz = -(20.0f + 20.0f * Math.abs(s) * mv) - 120.0f * j - 40.0f * pulse(t, 9.0f, 1.0f, 12.0f);
			armR.rz = (20.0f + 20.0f * Math.abs(s) * mv) + 120.0f * j;
			armL.rx = -28.0f * s * mv;
			armR.rx = 28.0f * s * mv;
			for (int i = 0; i < 4; i++) {
				float f = (t * 0.45f + i * 0.25f) % 1.0f;
				spores[i].ty = f * 0.32f;
				spores[i].tx = 0.03f * sin(t * 2.0f + i * 1.7f) * f;
				float k = f < 0.15f ? f / 0.15f : (1.0f - f) / 0.85f;
				spores[i].sx = k;
				spores[i].sy = k;
				spores[i].sz = k;
			}
		};
		return m;
	}

	// ---------- Искорка (фея) ----------

	private static ScriptedPet fairy() {
		ScriptedPet m = new ScriptedPet();
		final int skin = 0xFFE3D2;
		final int hairC = 0xFF9CCB;
		final int dress = 0xC4A8FF;
		Voxels b = vox();
		rbox(b, 0, 0.33f, 0, 0.055f, 0.06f, 0.04f, tex(dress));
		b.fill(-0.15f, 0.2f, -0.15f, 0.15f, 0.34f, 0.15f, (x, y, z) -> {
			float t = (0.34f - y) / 0.14f;
			float r = 0.05f + 0.1f * t;
			return Math.abs(x) <= r && Math.abs(z) <= r * 0.8f && t >= 0.0f && t <= 1.0f;
		}, (x, y, z) -> Voxels.lum(Voxels.mix(0xC4A8FF, 0xFFB3E6, Voxels.smooth(0.34f, 0.2f, y)), 0.98f + 0.1f * Voxels.grain(x, y, z, R)));
		b.paintOver(-0.15f, 0.2f, -0.15f, 0.15f, 0.215f, 0.15f, (x, y, z) -> true, flat(0xFFF3A0));
		Part body = m.part("body", null, 0, 0.33f, 0, b);

		Voxels h = vox();
		rbox(h, 0, 0.47f, 0, 0.075f, 0.07f, 0.07f, tex(skin));
		float zf = 0.06f;
		face(h, 0.034f, 0.47f, 0.016f, 0.024f, zf, 0x3A2A5A);
		face(h, -0.034f, 0.47f, 0.016f, 0.024f, zf, 0x3A2A5A);
		face(h, 0.038f, 0.478f, 0.006f, 0.009f, zf, 0xFFFFFF);
		face(h, -0.03f, 0.478f, 0.006f, 0.009f, zf, 0xFFFFFF);
		face(h, 0.06f, 0.44f, 0.018f, 0.012f, zf - 0.02f, 0xFF9AB4);
		face(h, -0.06f, 0.44f, 0.018f, 0.012f, zf - 0.02f, 0xFF9AB4);
		h.paintOver(-0.03f, 0.4f, zf - 0.02f, 0.03f, 0.46f, 0.4f, (x, y, z) -> Math.abs(x) < 0.02f && Math.abs(y - (0.432f + 7.0f * x * x)) < 0.005f, flat(0xC2506F));
		// волосы: чёлка и пучок
		h.fill(-0.1f, 0.4f, -0.1f, 0.1f, 0.58f, 0.1f, (x, y, z) -> {
			float a = x / 0.082f;
			float c = (y - 0.495f) / 0.075f;
			float d = z / 0.078f;
			boolean cap = a * a + c * c + d * d <= 1.0f && (y > 0.5f || z < -0.03f);
			boolean bang = y > 0.485f && y < 0.54f && z > 0.04f && Math.abs(x) < 0.07f && a * a + d * d / 1.3f <= 1.1f;
			return cap || bang;
		}, (x, y, z) -> Voxels.lum(hairC, 0.95f + 0.12f * Voxels.grain(x, y, z, R)));
		h.ellipsoid(0.0f, 0.585f, -0.04f, 0.04f, 0.04f, 0.04f, tex(hairC));
		h.paintOver(-0.05f, 0.56f, -0.1f, 0.05f, 0.62f, 0.05f, (x, y, z) -> y > 0.545f && y < 0.56f, flat(0xFFE45E));
		Part head = m.part("head", body, 0, 0.4f, 0, h);

		Part[] arm = new Part[2];
		for (int s = -1; s <= 1; s += 2) {
			final float sd = s;
			Voxels a = small(sd * 0.075f, 0.3f, 0.0f, 0.12f);
			a.tube(sd * 0.065f, 0.36f, 0, 0.017f, sd * 0.09f, 0.29f, 0.01f, 0.015f, tex(skin));
			a.ellipsoid(sd * 0.092f, 0.28f, 0.012f, 0.02f, 0.02f, 0.02f, tex(skin));
			if (s > 0) {
				a.tube(sd * 0.092f, 0.28f, 0.012f, 0.007f, sd * 0.1f, 0.35f, 0.06f, 0.007f, flat(0xFFE9A6));
				a.fill(sd * 0.1f - 0.05f, 0.33f, 0.04f, sd * 0.1f + 0.05f, 0.42f, 0.08f, (x, y, z) -> {
					float dx = Math.abs(x - sd * 0.1f);
					float dy = Math.abs(y - 0.375f);
					return Math.sqrt(dx) + Math.sqrt(dy) <= Math.sqrt(0.045f) && Math.abs(z - 0.06f) <= 0.012f;
				}, flat(0xFFE45E));
			}
			arm[s < 0 ? 0 : 1] = m.part("arm" + s, body, sd * 0.065f, 0.36f, 0, a);
		}
		final Part armR = arm[0];
		final Part armL = arm[1];
		Part[] legs = new Part[2];
		for (int s = -1; s <= 1; s += 2) {
			final float sd = s;
			Voxels l = small(sd * 0.03f, 0.15f, 0, 0.1f);
			l.tube(sd * 0.03f, 0.22f, 0, 0.014f, sd * 0.03f, 0.12f, 0, 0.012f, tex(skin));
			rbox(l, sd * 0.03f, 0.1f, 0.012f, 0.02f, 0.014f, 0.035f, tex(0xFF8FC0));
			legs[s < 0 ? 0 : 1] = m.part("leg" + s, body, sd * 0.03f, 0.22f, 0, l);
		}
		final Part legR = legs[0];
		final Part legL = legs[1];

		final Part[] wings = new Part[4];
		for (int s = -1; s <= 1; s += 2) {
			final float sd = s;
			for (int k = 0; k < 2; k++) {
				final int kk = k;
				final float cx = sd * (kk == 0 ? 0.13f : 0.1f);
				final float cy = kk == 0 ? 0.42f : 0.33f;
				final float rx = kk == 0 ? 0.12f : 0.085f;
				final float ry = kk == 0 ? 0.14f : 0.09f;
				Voxels w = vox();
				w.fill(cx - rx, cy - ry, -0.1f, cx + rx, cy + ry, 0.1f, (x, y, z) -> {
					float a = (x - cx) / rx;
					float c = (y - cy) / ry;
					return a * a + c * c <= 1.0f && Math.abs(z + 0.045f) <= 0.012f;
				}, (x, y, z) -> {
					float a = (x - cx) / rx;
					float c = (y - cy) / ry;
					int col = Voxels.mix(0xBFEFFF, 0xFFC4EE, Voxels.smooth(-1.0f, 1.0f, c + a * sd * 0.5f));
					boolean vein = Math.abs(a * 0.9f - c * 0.4f) < 0.07f || Math.abs(a * 0.4f + c * 0.9f) < 0.06f;
					return Voxels.lum(vein ? Voxels.mix(col, 0xFFFFFF, 0.8f) : col, 1.0f);
				});
				wings[(s < 0 ? 0 : 2) + k] = m.part("wing" + s + k, body, sd * 0.03f, 0.38f - 0.07f * k, -0.045f, w);
			}
		}
		final Part[] trail = new Part[3];
		for (int i = 0; i < 3; i++) {
			Voxels sv = small(0.1f, 0.35f, 0.06f, 0.07f);
			sv.fill(0.05f, 0.3f, 0.04f, 0.15f, 0.4f, 0.08f, (x, y, z) -> {
				float dx = Math.abs(x - 0.1f);
				float dy = Math.abs(y - 0.35f);
				return Math.sqrt(dx) + Math.sqrt(dy) <= Math.sqrt(0.028f) && Math.abs(z - 0.06f) <= 0.01f;
			}, flat(i == 0 ? 0xFFE45E : (i == 1 ? 0xFFB3E6 : 0xA6F0FF)));
			trail[i] = m.part("spark" + i, body, 0.1f, 0.35f, 0.06f, sv);
		}

		m.anim = (p, t, walk, mv) -> {
			float run = p.run;
			float j = p.jump >= 0.0f ? sin((float) Math.PI * p.jump) : 0.0f;
			float fr = 40.0f + 14.0f * mv + 8.0f * run;
			float fl = sin(t * fr);
			float amp = 38.0f + 10.0f * mv;
			body.tx = 0.045f * sin(t * 1.3f);
			body.ty = 0.05f * sin(t * 2.6f) + 0.04f * mv * sin(t * 5.0f);
			body.rx = 14.0f * mv + 14.0f * run;
			body.rz = -p.turn * 16.0f + 5.0f * sin(t * 1.3f + 1.0f);
			if (p.jump >= 0.0f) body.rx = -360.0f * sstep(0.0f, 1.0f, p.jump);
			head.rx = -8.0f * mv + 4.0f * sin(t * 1.7f);
			head.rz = 5.0f * sin(t * 1.1f) - p.turn * 6.0f;
			head.ry = 14.0f * pulse(t, 6.0f, 0.0f, 8.0f) * (sin(t * 0.6f) > 0 ? 1 : -1);
			wings[0].ry = 18.0f + amp * fl;
			wings[2].ry = -18.0f - amp * fl;
			wings[1].ry = 24.0f + (amp - 6.0f) * sin(t * fr + 0.7f);
			wings[3].ry = -24.0f - (amp - 6.0f) * sin(t * fr + 0.7f);
			wings[0].rz = -6.0f;
			wings[2].rz = 6.0f;
			wings[1].rz = 10.0f;
			wings[3].rz = -10.0f;
			armL.rx = -50.0f + 20.0f * sin(t * 2.0f) - 20.0f * mv - 60.0f * pulse(t, 8.0f, 2.0f, 10.0f);
			armL.rz = -(12.0f + 8.0f * sin(t * 2.4f)) - 60.0f * j;
			armR.rx = -10.0f + 14.0f * sin(t * 1.9f + 1.0f) + 10.0f * mv;
			armR.rz = 14.0f + 8.0f * sin(t * 2.2f);
			legL.rx = 10.0f * sin(t * 2.2f) + 24.0f * mv;
			legR.rx = -10.0f * sin(t * 2.2f) + 18.0f * mv;
			for (int i = 0; i < 3; i++) {
				float f = (t * 1.1f + i * 0.33f) % 1.0f;
				trail[i].tx = 0.18f * (float) Math.sin(f * 6.0f + i) * f;
				trail[i].ty = 0.1f * (float) Math.cos(f * 5.0f + i) * f - 0.1f * f;
				trail[i].tz = -0.12f * f - 0.1f * mv * f;
				float k = f < 0.2f ? f / 0.2f : (1.0f - f) / 0.8f;
				trail[i].sx = k;
				trail[i].sy = k;
				trail[i].sz = k;
				trail[i].rz = f * 360.0f;
			}
		};
		return m;
	}
}
