package com.flyvisual.module.impl;

import static com.flyvisual.module.impl.KillFx2.al;
import static com.flyvisual.module.impl.KillModels.cl;
import static com.flyvisual.module.impl.KillModels.cos;
import static com.flyvisual.module.impl.KillModels.eo;
import static com.flyvisual.module.impl.KillModels.hs;
import static com.flyvisual.module.impl.KillModels.lerp;
import static com.flyvisual.module.impl.KillModels.rnd;
import static com.flyvisual.module.impl.KillModels.sin;
import static com.flyvisual.module.impl.KillModels.sm;

/**
 * Падение с высоты (для летающих и прыгающих жертв) и два новых эффекта: «Сингулярность» и «Бездна».
 * Обе сцены двигают тело жертвы целиком (положение, наклон, масштаб), поэтому одинаково работают
 * с любыми моделями: игроки, четвероногие, летающие, пауки. Система координат как у KillModels. Класс не зависит от Minecraft.
 */
final class KillFx3 {
	private KillFx3() {
	}

	// ---------- Падение с высоты ----------

	/**
	 * Жертва была в воздухе: до начала эффекта она падает на землю. air — высота над землёй в единицах сцены,
	 * fallT — время падения. Летающие кувыркаются, наземные взмахивают руками; к приземлению тело выпрямляется.
	 */
	static void sceneFall(KillGfx g, float t, float fallT, float air, boolean flier, float hgt, float wid, int seed) {
		float sc = g.realVictim ? g.victimScale : 1.0f;
		float hH = Math.max(0.3f, hgt) * sc;
		float u = cl(t / Math.max(0.05f, fallT));
		float y = air * (1.0f - u * u);
		float damp = (1.0f - u) * (1.0f - u * 0.4f);
		float spin = (flier ? 5.0f : 1.5f) * u * damp * (seed % 2 == 0 ? 1.0f : -1.0f);
		float roll = (flier ? 0.9f : 0.25f) * sin(u * 7.0f + seed) * damp;
		float lean = (flier ? 0.6f : 0.35f) * sin(u * 5.0f + 1.0f) * damp;
		float[] ps = null;
		if (g.vKind == 0) {
			ps = new float[10];
			ps[0] = -0.3f * damp;
			ps[2] = -2.4f * damp + sin(t * 17.0f) * 0.4f * damp;
			ps[3] = 0.45f * damp;
			ps[4] = -2.4f * damp + sin(t * 17.0f + 2.0f) * 0.4f * damp;
			ps[5] = 0.45f * damp;
			ps[6] = sin(t * 12.0f) * 0.4f * damp;
			ps[7] = 0.15f * damp;
			ps[8] = -sin(t * 12.0f) * 0.4f * damp;
			ps[9] = 0.15f * damp;
		}
		float hip = hH * g.vPivot + y;
		KillFx2.contactShadow(g, 0.55f * hs(hgt) * (0.35f + 0.65f * u), 0.30f * u);
		KillFx2.actorG(g, hgt, wid, 0.0f, hip, 0.0f, spin, roll, lean, 1.0f, 1.0f, 1.0f, ps, 1.0f);
		// удар о землю: короткая пыль
		float age = t - fallT;
		if (age > -0.02f && air > 0.4f) KillFx2.dustRing(g, t, fallT, 8, seed + 3, 0.8f * hs(hgt), 0.7f, 1.0f);
	}

	/** Пыль в момент приземления, пока идёт уже основной эффект. */
	static void landing(KillGfx g, float st, float hgt, int seed) {
		KillFx2.dustRing(g, st, 0.0f, 8, seed + 3, 0.8f * hs(hgt), 0.7f, 1.0f);
	}

	// ---------- Сингулярность ----------

	private static void orb(KillGfx g, float cy, float r, float a, float t, int seed) {
		if (r < 0.02f || a < 0.02f) return;
		g.push();
		g.translate(0.0f, cy, 0.0f);
		// линзирующая оболочка: тёмная сфера и мягкий фиолетовый ореол
		g.emissive = false;
		g.mat(0.0f, 0.0f, 0.0f, 1.0f);
		g.ell(0.0f, 0.0f, 0.0f, r, r, r, 9, 14);
		g.fresnel = true;
		g.mat(0.35f, 0.12f, 0.75f, al(0.20f * a));
		g.ell(0.0f, 0.0f, 0.0f, r * 1.32f, r * 1.32f, r * 1.32f, 7, 12);
		g.mat(0.15f, 0.30f, 0.95f, al(0.12f * a));
		g.ell(0.0f, 0.0f, 0.0f, r * 1.7f, r * 1.7f, r * 1.7f, 6, 10);
		g.fresnel = false;
		// аккреционный диск: три кольца разной температуры
		g.emissive = true;
		float[] rr = {1.55f, 1.9f, 2.35f};
		float[][] col = {{1.0f, 0.93f, 0.75f}, {1.0f, 0.55f, 0.18f}, {0.60f, 0.25f, 1.0f}};
		for (int k = 0; k < 3; k++) {
			g.push();
			g.rotZ(0.38f + 0.10f * k);
			g.rotY(t * (3.4f - k * 0.9f) + k);
			g.mat(col[k][0], col[k][1], col[k][2], al((0.85f - 0.18f * k) * a));
			g.torus(0.0f, 0.0f, 0.0f, r * rr[k], r * (0.075f - 0.015f * k), 26, 5);
			g.pop();
		}
		// перемычка света над и под ядром (искривлённый диск виден «сзади»)
		g.push();
		g.rotZ(1.18f);
		g.rotY(-t * 2.2f);
		g.mat(1.0f, 0.62f, 0.3f, al(0.45f * a));
		g.torus(0.0f, 0.0f, 0.0f, r * 1.7f, r * 0.04f, 22, 4);
		g.pop();
		g.emissive = false;
		g.pop();
	}

	static void sceneSingularity(KillGfx g, float t, float hgt, float wid, int seed) {
		float hs = hs(hgt);
		float sc = g.realVictim ? g.victimScale : 1.0f;
		float hH = Math.max(0.3f, hgt) * sc;
		float wW = Math.max(0.2f, wid) * sc;
		float cy = hH * 1.15f + 0.30f;
		float rMax = Math.max(0.26f, hH * 0.17f);

		float form = sm(0.0f, 1.0f, t);
		float pull = cl((t - 1.0f) / 2.3f);
		float pullE = pull * pull * (3.0f - 2.0f * pull);
		float collapse = sm(3.45f, 3.95f, t);
		float r = rMax * form * (1.0f + 0.10f * sin(t * 6.0f)) * (1.0f - 0.95f * collapse);
		float orbA = (1.0f - sm(3.9f, 4.05f, t));

		// земля: тёмное пятно и спиральные борозды к центру
		float mark = sm(0.2f, 1.2f, t) * (1.0f - sm(4.2f, 5.2f, t));
		if (mark > 0.02f) {
			g.mat(0.02f, 0.015f, 0.04f, al(0.85f * mark));
			g.disc(0.0f, 0.016f, 0.0f, 0.75f * hs * Math.max(0.6f, wW / 0.6f) * eo(t / 0.9f), 22);
			g.emissive = true;
			g.mat(0.55f, 0.25f, 1.0f, al(0.55f * mark));
			g.ring(0.0f, 0.018f, 0.0f, 0.70f * hs * Math.max(0.6f, wW / 0.6f) * eo(t / 0.9f), 0.76f * hs * Math.max(0.6f, wW / 0.6f) * eo(t / 0.9f), 24);
			g.emissive = false;
		}

		// жертва: подъём по спирали, растяжение к ядру и сжатие по ширине
		float spiralR = (1.0f - pullE) * 0.22f * hH;
		float spiralA = t * 2.0f + pullE * 9.0f;
		float shrink = 1.0f - 0.72f * pullE * pullE * pullE;
		float stretch = (1.0f + 1.6f * pullE * pullE) * shrink;
		float thin = (1.0f - 0.55f * pullE * pullE) * shrink;
		float hip = lerp(hH * g.vPivot * stretch, cy, pullE * pullE) + 0.04f * sin(t * 9.0f) * (1.0f - pullE);
		float spin = pullE * pullE * 12.0f + sin(t * 4.0f) * 0.05f;
		float tilt = 0.5f * pullE * sin(t * 3.0f);
		float vis = (t < 3.55f ? 1.0f : 0.0f);
		float shake = (1.0f - pullE) * sin(t * 37.0f) * 0.01f * sm(0.3f, 0.9f, t);
		float[] ps = null;
		if (g.vKind == 0) {
			ps = new float[10];
			float s1 = sin(t * 8.0f);
			ps[0] = -0.4f * sm(0.8f, 1.4f, t);
			ps[2] = -2.6f * sm(0.7f, 1.3f, t) + s1 * 0.25f;
			ps[3] = 0.55f;
			ps[4] = -2.6f * sm(0.7f, 1.3f, t) - s1 * 0.25f;
			ps[5] = 0.55f;
			ps[6] = sin(t * 6.0f) * 0.25f * pullE;
			ps[7] = 0.10f + 0.2f * pullE;
			ps[8] = -sin(t * 6.0f) * 0.25f * pullE;
			ps[9] = 0.10f + 0.2f * pullE;
		}
		KillFx2.actorG(g, hgt, wid, cos(spiralA) * spiralR + shake, hip, sin(spiralA) * spiralR, spin, tilt, 0.0f, thin, stretch, thin, ps, vis);

		orb(g, cy, r, orbA, t, seed);

		// падающие к ядру частицы: светящиеся «искры» по спиралям
		if (t > 0.3f && t < 3.9f) {
			g.emissive = true;
			int n = 44;
			for (int k = 0; k < n; k++) {
				float w = (t * (0.42f + 0.25f * rnd(k, seed)) + rnd(k, seed + 1)) % 1.0f;
				float rad = (0.12f + (1.0f - w) * (1.0f - w) * 1.6f) * hH * (0.55f + 0.7f * rnd(k, seed + 2));
				float ang = rnd(k, seed + 3) * 6.2832f + w * 7.0f * (k % 2 == 0 ? 1.0f : -1.0f) + t * 1.2f;
				float y = cy + (rnd(k, seed + 4) - 0.5f) * 0.9f * hH * (1.0f - w);
				float size = 0.016f * hs * (0.5f + 1.0f * rnd(k, seed + 5)) * (1.0f - 0.5f * w);
				float vis2 = form * (1.0f - collapse) * sm(0.0f, 0.12f, w) * (1.0f - sm(0.9f, 1.0f, w));
				if (vis2 < 0.05f) continue;
				float tone = rnd(k, seed + 6);
				g.mat(lerp(0.65f, 1.0f, tone), lerp(0.35f, 0.75f, tone * tone), lerp(1.0f, 0.4f, tone), al(vis2));
				g.box(cos(ang) * rad, y, sin(ang) * rad, size, size, size);
			}
			g.emissive = false;
		}

		// схлопывание: вспышка и ударная волна
		float ta = t - 3.92f;
		if (ta > 0.0f && ta < 1.3f) {
			float u = ta / 1.3f;
			g.emissive = true;
			float fl = (1.0f - sm(0.0f, 0.35f, ta)) * 0.9f;
			if (fl > 0.02f) {
				g.mat(1.0f, 0.95f, 0.9f, al(fl));
				float fr = rMax * (0.5f + 2.2f * eo(ta / 0.3f));
				g.ell(0.0f, cy, 0.0f, fr, fr, fr, 6, 10);
			}
			g.mat(0.7f, 0.45f, 1.0f, al(0.8f * (1.0f - u)));
			float rr2 = eo(u) * 2.6f * hs;
			g.push();
			g.translate(0.0f, cy, 0.0f);
			g.torus(0.0f, 0.0f, 0.0f, rr2, 0.035f * hs * (1.0f - u * 0.6f), 30, 4);
			g.rotX(1.5708f);
			g.torus(0.0f, 0.0f, 0.0f, rr2 * 0.85f, 0.025f * hs * (1.0f - u * 0.6f), 30, 4);
			g.pop();
			// кольцо по земле
			g.mat(0.65f, 0.4f, 1.0f, al(0.7f * (1.0f - u)));
			g.ring(0.0f, 0.02f, 0.0f, eo(u) * 2.2f * hs, eo(u) * 2.2f * hs + 0.07f * hs, 30);
			g.emissive = false;
			KillFx2.dustRing(g, t, 3.95f, 12, seed + 7, 1.7f * hs, 1.2f, 0.7f);
		}
		// осколки частиц падают вниз после схлопывания
		KillModels.debris(g, t, 3.95f, 20, seed + 11, 1.4f * hs, 2.0f, 0.03f * hs, 1.0f);
	}

	// ---------- Бездна ----------

	/** Один клык пасти: конус с жилкой света, наклон внутрь tilt, направление к центру задаёт угол вокруг оси Y. */
	private static void fang(KillGfx g, float ang, float rim, float len, float wBase, float tilt, float glow, int k) {
		g.push();
		g.rotY(ang);
		g.translate(rim, 0.0f, 0.0f);
		g.rotZ(tilt);
		float tone = 0.8f + 0.4f * rnd(k, 5);
		g.emissive = false;
		g.mat(0.10f * tone, 0.075f * tone, 0.12f * tone, 1.0f);
		g.tube(0.0f, -0.05f, 0.0f, 0.0f, len, 0.0f, wBase, 0.0f, 5);
		g.mat(0.16f * tone, 0.12f * tone, 0.18f * tone, 1.0f);
		g.tube(0.0f, -0.05f, 0.0f, 0.0f, len * 0.35f, 0.0f, wBase * 1.18f, wBase * 0.92f, 5);
		if (glow > 0.02f) {
			g.emissive = true;
			g.mat(0.85f, 0.25f, 0.55f, al(0.9f * glow));
			g.tube(0.0f, len * 0.15f, wBase * 0.55f, 0.0f, len * 0.82f, wBase * 0.1f, 0.012f, 0.004f, 3);
			g.emissive = false;
		}
		g.pop();
	}

	static void sceneAbyss(KillGfx g, float t, float hgt, float wid, int seed) {
		float hs = hs(hgt);
		float sc = g.realVictim ? g.victimScale : 1.0f;
		float hH = Math.max(0.3f, hgt) * sc;
		float wW = Math.max(0.2f, wid) * sc;
		float rim = Math.max(0.36f * hH, wW * 0.5f + 0.42f);
		float fangLen = Math.max(0.5f, 0.42f * hH + 0.15f);

		float open = eo((t - 0.25f) / 0.9f);
		float closeU = sm(2.30f, 3.20f, t);
		float shut = sm(3.20f, 3.45f, t);
		float retreat = sm(3.7f, 4.75f, t);
		float tiltOpen = lerp(0.14f, 0.50f, sm(0.9f, 2.0f, t));
		float tilt = lerp(tiltOpen, 1.16f, closeU * closeU * (3.0f - 2.0f * closeU));
		float rise = open * (1.0f - retreat);
		float fade = 1.0f - sm(4.7f, 5.2f, t);

		// пасть на земле: чёрный провал и светящаяся кромка
		float hole = open * (1.0f - sm(3.3f, 3.8f, t));
		if (hole > 0.02f) {
			g.emissive = false;
			g.mat(0.0f, 0.0f, 0.0f, 1.0f);
			g.disc(0.0f, 0.028f, 0.0f, rim * 0.98f * hole, 24);
			g.emissive = true;
			float pulse = 0.65f + 0.35f * sin(t * 7.0f);
			g.mat(0.95f, 0.22f, 0.50f, al(0.85f * hole * pulse));
			g.ring(0.0f, 0.03f, 0.0f, rim * 0.90f * hole, rim * 1.0f * hole, 24);
			g.mat(0.45f, 0.10f, 0.75f, al(0.55f * hole));
			g.ring(0.0f, 0.03f, 0.0f, rim * 0.45f * hole, rim * 0.50f * hole, 24);
			g.emissive = false;
		}
		float rock = open * fade;
		if (rock > 0.02f) {
			g.mat(0.08f, 0.06f, 0.09f, 1.0f);
			g.ring(0.0f, 0.022f, 0.0f, rim * 1.0f, rim * (1.25f + 0.18f * open), 24);
			KillModels.cracks(g, open, 0.9f * fade, seed, rim * 2.4f);
		}

		// жертва проваливается в бездну ногами вперёд
		float sinkU = sm(0.9f, 2.30f, t);
		float sink = sinkU * sinkU * (hH * 1.1f + 0.3f);
		float flail = sm(0.9f, 1.25f, t) * (1.0f - 0.5f * sinkU);
		float[] ps = null;
		if (g.vKind == 0) {
			ps = new float[10];
			ps[0] = -0.5f * flail;
			ps[2] = -2.7f * flail + sin(t * 14.0f) * 0.5f * flail;
			ps[3] = 0.5f * flail;
			ps[4] = -2.7f * flail + sin(t * 14.0f + 2.0f) * 0.5f * flail;
			ps[5] = 0.5f * flail;
			ps[6] = sin(t * 11.0f) * 0.4f * flail;
			ps[7] = 0.15f;
			ps[8] = -sin(t * 11.0f) * 0.4f * flail;
			ps[9] = 0.15f;
		}
		float tremble = sin(t * 33.0f) * 0.012f * sm(0.25f, 0.8f, t) * (1.0f - sinkU);
		float visV = t < 2.6f ? 1.0f : 0.0f;
		KillFx2.actorG(g, hgt, wid, tremble, hH * g.vPivot - sink, 0.0f, 0.2f * sinkU, 0.12f * sin(t * 9.0f) * flail, 0.10f * sinkU, 1.0f, 1.0f, 1.0f, ps, visV);

		// клыки по кругу: сначала растут из земли, потом сходятся над ямой
		int n = 14;
		if (rise > 0.02f) {
			for (int k = 0; k < n; k++) {
				float ang = k * 6.2832f / n + rnd(k, seed) * 0.12f;
				float len = fangLen * (0.75f + 0.5f * rnd(k, seed + 1)) * rise;
				float base = 0.045f * hH + 0.02f * rnd(k, seed + 2);
				float sway = sin(t * 3.0f + k) * 0.03f * (1.0f - closeU);
				fang(g, ang, rim * 1.02f, len, Math.max(0.04f, base), tilt + sway, 0.9f * rise * (1.0f - retreat), k + seed);
			}
		}
		// вспышка, когда пасть захлопнулась
		float flash = shut * (1.0f - sm(3.45f, 3.9f, t));
		if (flash > 0.03f) {
			g.emissive = true;
			g.mat(1.0f, 0.55f, 0.75f, al(0.55f * flash));
			g.ell(0.0f, fangLen * 0.5f, 0.0f, rim * 0.6f, fangLen * 0.55f, rim * 0.6f, 5, 8);
			g.mat(1.0f, 0.9f, 0.95f, al(0.8f * flash));
			g.ring(0.0f, 0.04f, 0.0f, rim * 0.2f, rim * (0.5f + 1.1f * (1.0f - flash)), 24);
			g.emissive = false;
		}
		KillFx2.dustRing(g, t, 3.2f, 12, seed + 5, rim * 1.5f, 1.2f, 0.8f);
		KillModels.debris(g, t, 0.35f, 14, seed, 1.4f * hs, 2.8f, 0.035f * hs, fade);
		KillModels.debris(g, t, 3.2f, 14, seed + 6, 1.3f * hs, 2.5f, 0.035f * hs, fade);
	}
}
