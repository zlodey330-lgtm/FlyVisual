package com.flyvisual.module.impl;

import static com.flyvisual.module.impl.KillModels.cl;
import static com.flyvisual.module.impl.KillModels.cos;
import static com.flyvisual.module.impl.KillModels.eo;
import static com.flyvisual.module.impl.KillModels.hs;
import static com.flyvisual.module.impl.KillModels.lerp;
import static com.flyvisual.module.impl.KillModels.rnd;
import static com.flyvisual.module.impl.KillModels.sin;
import static com.flyvisual.module.impl.KillModels.sm;

/**
 * Новые сцены убийства: падение на колени, каменная статуя, печать рун и обугливание.
 * Настоящая модель жертвы получает позу конечностей (KillPose), а корпус двигается по физике:
 * ноги всегда стоят на земле, тело падает с ускорением и отскакивает. Система координат та же, что у KillModels:
 * начало на земле под жертвой, +Z смотрит на игрока. Класс не зависит от Minecraft.
 */
final class KillFx2 {
	private KillFx2() {
	}

	static final float[] LIFE = {4.9f, 6.0f, 5.6f, 5.8f, 5.3f, 5.2f};
	static final int COLLAPSE = 0, STONE = 1, RUNES = 2, ASH = 3, SINGULARITY = 4, ABYSS = 5;

	static float al(float a) {
		return Math.max(0.0f, Math.min(0.97f, a));
	}

	// ---------- Актёр: настоящая модель с позой ----------

	/**
	 * hip: высота таза над землёй (в единицах сцены), lean: наклон корпуса вперёд вокруг таза (радианы),
	 * yaw: поворот, shake: боковое смещение. ps: поза конечностей (10 углов, см. KillPose).
	 */
	static void actor(KillGfx g, float hgt, float wid, float hip, float lean, float yaw, float shake, float[] ps, float alpha) {
		if (alpha <= 0.02f) return;
		if (g.realVictim) {
			g.push();
			g.translate(shake, hip, 0.0f);
			g.rotY(yaw);
			g.rotX(lean);
			float sc = g.victimScale;
			g.scale(sc, sc, sc);
			g.translate(0.0f, -Math.max(0.3f, hgt) * g.vPivot, 0.0f);
			System.arraycopy(ps, 0, g.vPose, 0, 10);
			g.vPoseOn = true;
			g.victim(alpha, false);
			g.pop();
			return;
		}
		KillModels.Pose p = new KillModels.Pose();
		p.yaw = yaw;
		p.pitch = lean;
		p.lift = hip - 0.75f * Math.max(0.3f, hgt) / 1.8f;
		p.head = ps[0];
		p.armRx = ps[2];
		p.armRz = ps[3];
		p.armLx = ps[4];
		p.armLz = ps[5];
		p.legR = ps[6];
		p.legL = ps[8];
		KillModels.ghost(g, hgt, wid, p, alpha);
	}

	/**
	 * Общий вариант актёра для любых моделей: положение, наклоны и неравномерный масштаб вокруг точки вращения.
	 * hip — высота точки вращения над землёй; ps может быть null (без позы конечностей).
	 */
	static void actorG(KillGfx g, float hgt, float wid, float px, float hip, float pz, float yaw, float roll, float lean,
					   float sx, float sy, float sz, float[] ps, float alpha) {
		if (alpha <= 0.02f) return;
		if (g.realVictim) {
			g.push();
			g.translate(px, hip, pz);
			g.rotY(yaw);
			g.rotZ(roll);
			g.rotX(lean);
			float sc = g.victimScale;
			g.scale(sc * sx, sc * sy, sc * sz);
			g.translate(0.0f, -Math.max(0.3f, hgt) * g.vPivot, 0.0f);
			if (ps != null) {
				System.arraycopy(ps, 0, g.vPose, 0, 10);
				g.vPoseOn = true;
			}
			g.victim(alpha, false);
			g.pop();
			return;
		}
		KillModels.Pose p = new KillModels.Pose();
		p.yaw = yaw;
		p.pitch = lean;
		p.roll = roll;
		p.lift = hip - 0.75f * Math.max(0.3f, hgt) / 1.8f;
		if (ps != null) {
			p.head = ps[0];
			p.armRx = ps[2];
			p.armRz = ps[3];
			p.armLx = ps[4];
			p.armLz = ps[5];
			p.legR = ps[6];
			p.legL = ps[8];
		}
		g.push();
		g.translate(px, 0.0f, pz);
		g.scale(sx, sy, sz);
		KillModels.ghost(g, hgt, wid, p, alpha);
		g.pop();
	}

	/** Угол ног, при котором стопы стоят на земле, если таз на высоте hip, а корпус наклонён на lean. */
	private static float plant(float hip, float legLen, float lean) {
		float v = (float) Math.acos(Math.max(-1.0f, Math.min(1.0f, hip / Math.max(0.2f, legLen))));
		float rel = v - lean;
		return Math.max(-0.7f, Math.min(1.6f, rel));
	}

	/** Клуб пыли. */
	static void dust(KillGfx g, float x, float y, float z, float r, float alpha, float tone) {
		if (alpha <= 0.02f) return;
		g.emissive = false;
		g.mat(0.50f * tone, 0.45f * tone, 0.40f * tone, al(alpha));
		g.ell(x, y, z, r, r * 0.72f, r, 4, 6);
	}

	static void dustRing(KillGfx g, float t, float t0, int n, int seed, float radius, float life, float tone) {
		float age = t - t0;
		if (age < 0.0f || age > life) return;
		float u = age / life;
		for (int k = 0; k < n; k++) {
			float a = k * 6.2832f / n + rnd(k, seed) * 0.5f;
			float rr = radius * (0.35f + 0.65f * eo(age / 0.8f)) * (0.8f + 0.4f * rnd(k, seed + 1));
			float size = (0.10f + 0.16f * u) * (0.7f + 0.6f * rnd(k, seed + 2));
			dust(g, cos(a) * rr, 0.06f + size * 0.6f + 0.25f * u * rnd(k, seed + 3), sin(a) * rr, size, 0.5f * (1.0f - u) * (1.0f - u), tone);
		}
	}

	static void contactShadow(KillGfx g, float r, float alpha) {
		if (alpha <= 0.02f) return;
		g.emissive = false;
		g.mat(0.0f, 0.0f, 0.0f, al(alpha));
		g.disc(0.0f, 0.014f, 0.0f, r, 20);
	}

	// ---------- 1. Падение на колени ----------

	private static void bipedCollapse(KillGfx g, float t, float hgt, float wid, int seed) {
		float hs = hs(hgt);
		float sc = g.realVictim ? g.victimScale : 1.0f;
		float leg = Math.max(0.3f, hgt) * g.vPivot * sc;
		float proneHip = 0.255f * (Math.max(0.3f, hgt) / 1.8f) * sc;

		float flinch = sm(0.0f, 0.12f, t) * (1.0f - sm(0.12f, 0.42f, t));
		float kneel = sm(0.30f, 1.05f, t);
		float fall = cl((t - 1.55f) / 0.78f);
		float fallE = (float) Math.pow(fall, 2.2);
		float tImp = 1.55f + 0.78f;
		float after = Math.max(0.0f, t - tImp);
		float bounce = (float) (Math.exp(-after * 8.0f) * Math.abs(Math.sin(after * 13.0f)));

		float hipK = lerp(leg, leg * 0.5f, kneel);
		float hip = lerp(hipK, proneHip, sm(1.55f, 2.30f, t)) + 0.04f * bounce * sc;
		float lean = -0.14f * flinch + 0.08f * kneel + 0.10f * sm(1.05f, 1.5f, t);
		lean = lerp(lean, 1.5708f, fallE) - 0.07f * bounce;
		float sway = sin(t * 3.1f) * 0.02f * sm(1.0f, 1.2f, t) * (1.0f - sm(1.5f, 1.8f, t));
		lean += sway;

		float[] ps = new float[10];
		float armBase = lerp(-0.12f - 0.8f * flinch, -0.28f, kneel);
		float armP = lerp(armBase + sin(t * 2.6f) * 0.05f * kneel, -2.85f, sm(1.60f, 2.25f, t));
		float armRoll = 0.10f + 0.48f * sm(2.2f, 2.65f, t) + 0.10f * flinch;
		float headP = lerp(-0.3f * flinch, 0.5f, kneel);
		headP = lerp(headP, -0.42f, sm(1.8f, 2.3f, t));
		float legP = plant(hip, leg, lean);
		float spread = 0.05f + 0.10f * kneel;
		ps[0] = headP;
		ps[1] = 0.0f;
		ps[2] = armP;
		ps[3] = armRoll;
		ps[4] = armP;
		ps[5] = armRoll;
		ps[6] = legP;
		ps[7] = spread;
		ps[8] = legP;
		ps[9] = spread;

		contactShadow(g, 0.62f * hs * (0.5f + 0.5f * sm(0.8f, 2.4f, t)), 0.32f * sm(0.5f, 2.4f, t) * (1.0f - sm(4.0f, 4.3f, t)));
		float vis = t < 4.1f ? 1.0f : 0.0f;
		actor(g, hgt, wid, hip, lean, 0.28f, 0.0f, ps, vis);

		collapseFx(g, t, hs, seed, tImp);
	}

	static void sceneCollapse(KillGfx g, float t, float hgt, float wid, int seed) {
		if (g.vKind == 0) bipedCollapse(g, t, hgt, wid, seed);
		else bodyCollapse(g, t, hgt, wid, seed);
	}

	/**
	 * Падение для любого существа (четвероногие, летающие, пауки, слаймы): ноги сгибать нельзя, поэтому тело целиком
	 * приседает, затем опрокидывается через нижнюю кромку, как твёрдый брусок. Высота центра считается по габаритам,
	 * поэтому тело всегда лежит на земле и не уходит в неё. Плоские существа (пауки, черепахи) переворачиваются на спину.
	 */
	private static void bodyCollapse(KillGfx g, float t, float hgt, float wid, int seed) {
		float hs = hs(hgt);
		float sc = g.realVictim ? g.victimScale : 1.0f;
		float hH = Math.max(0.3f, hgt) * sc;
		float wW = Math.max(0.2f, wid) * sc;
		boolean flat = wW > hH * 0.95f;
		float side = (seed & 1) == 0 ? 1.0f : -1.0f;
		float tImp = 1.55f + 0.80f;

		float flinch = sm(0.0f, 0.12f, t) * (1.0f - sm(0.12f, 0.42f, t));
		float buckle = sm(0.30f, 1.05f, t);
		float fall = cl((t - 1.55f) / 0.80f);
		float fallE = fall * fall;
		float after = Math.max(0.0f, t - tImp);
		float bounce = (float) (Math.exp(-after * 7.0f) * Math.abs(Math.sin(after * 12.0f)));

		float sy = lerp(1.0f, 0.82f, buckle) + 0.05f * flinch;
		float sxz = lerp(1.0f, 1.07f, buckle);
		sy = lerp(sy, 0.93f, sm(1.8f, 2.4f, t));
		sxz = lerp(sxz, 1.03f, sm(1.8f, 2.4f, t));
		float angMax = flat ? 3.1416f : 1.5708f;
		float ang = angMax * fallE - 0.05f * bounce;
		float hy = hH * 0.5f * sy;
		float hx = wW * 0.5f * sxz;
		float vertical = hy * (float) Math.abs(Math.cos(ang)) + hx * (float) Math.abs(Math.sin(ang));
		if (flat) vertical = Math.max(vertical, hx * 0.8f);
		float hip = vertical + 0.03f * hH * bounce;
		float drift = side * 0.45f * hy * sin(Math.min(ang, 1.5708f));
		float sway = sin(t * 3.1f) * 0.02f * hH * buckle * (1.0f - sm(1.4f, 1.8f, t));
		float roll = -side * ang + sin(t * 2.3f) * 0.03f * buckle * (1.0f - fall);
		float lean = -0.10f * flinch + 0.05f * buckle;
		float hop = 0.05f * hH * flinch;

		contactShadow(g, 0.62f * hs * (0.5f + 0.5f * sm(0.8f, 2.4f, t)), 0.32f * sm(0.5f, 2.4f, t) * (1.0f - sm(4.0f, 4.3f, t)));
		float vis = t < 4.1f ? 1.0f : 0.0f;
		actorG(g, hgt, wid, drift + sway, hip + hop, 0.0f, 0.15f * side, roll, lean, sxz, sy, sxz, null, vis);
		collapseFx(g, t, hs, seed, tImp);
	}

	private static void collapseFx(KillGfx g, float t, float hs, int seed, float tImp) {
		dustRing(g, t, 0.95f, 8, seed, 0.9f * hs, 1.0f, 1.0f);
		dustRing(g, t, tImp, 14, seed + 5, 1.5f * hs, 1.3f, 1.1f);

		if (t > 4.1f) {
			float age = t - 4.1f;
			float u = cl(age / 0.8f);
			for (int k = 0; k < 20; k++) {
				float a = rnd(k, seed + 9) * 6.2832f;
				float rr = (0.2f + 0.7f * rnd(k, seed + 10)) * hs * eo(age / 0.5f);
				float y = 0.1f + 0.8f * hs * rnd(k, seed + 11) * eo(age / 0.7f);
				dust(g, cos(a) * rr, y, sin(a) * rr, (0.12f + 0.2f * u) * hs, 0.55f * (1.0f - u), 1.5f);
			}
			g.emissive = true;
			for (int k = 0; k < 16; k++) {
				float a = rnd(k, seed + 12) * 6.2832f;
				float rr = (0.1f + 0.5f * rnd(k, seed + 13)) * hs;
				float y = 0.1f + (0.5f + 1.2f * rnd(k, seed + 14)) * hs * eo(age / 0.8f);
				float sz = 0.025f * hs * (1.0f - u);
				g.mat(1.0f, 0.95f, 0.8f, al(1.0f - u));
				g.box(cos(a) * rr, y, sin(a) * rr, sz, sz, sz);
			}
			g.emissive = false;
		}
	}

	// ---------- 2 и 4. Каменная статуя и обугливание ----------

	/** Пара коротких цилиндров не нужна: осколки это обычные кубы, их положение считается шагами по времени. */
	private static void chunks(KillGfx g, float age, float life, float hgt, float hs, int seed, boolean ash) {
		int n = ash ? 150 : 84;
		float fadeOut = 1.0f - sm(life - 1.0f, life - 0.15f, age + 0.0f);
		for (int k = 0; k < n; k++) {
			boolean bigOne = !ash && k < 6;
			boolean mid = !ash && k >= 6 && k < 36;
			float size = ash ? (0.016f + 0.03f * rnd(k, seed + 20)) * hs
					: (bigOne ? 0.13f + 0.06f * rnd(k, seed + 20) : (mid ? 0.06f + 0.045f * rnd(k, seed + 20) : 0.022f + 0.025f * rnd(k, seed + 20))) * hs;
			float px = (rnd(k, seed) - 0.5f) * 0.5f * hs;
			float pz = (rnd(k, seed + 1) - 0.5f) * 0.28f * hs;
			float py = bigOne ? hgt * (0.12f + 0.8f * (k / 6.0f)) : rnd(k, seed + 2) * hgt;
			float dl = (float) Math.sqrt(px * px + pz * pz);
			float dx = dl > 0.01f ? px / dl : 1.0f;
			float dz = dl > 0.01f ? pz / dl : 0.0f;
			float spd = (ash ? 0.15f + 0.7f * rnd(k, seed + 3) : 0.7f + 2.2f * rnd(k, seed + 3)) * hs;
			if (bigOne) spd *= 0.55f;
			float vx = dx * spd + (rnd(k, seed + 4) - 0.5f) * 0.5f;
			float vz = dz * spd + (rnd(k, seed + 5) - 0.5f) * 0.5f;
			float vy = ash ? 0.6f + 1.8f * rnd(k, seed + 6) : 0.5f + 2.2f * rnd(k, seed + 6);
			float wx = (rnd(k, seed + 7) - 0.5f) * (ash ? 5.0f : 9.0f);
			float wy = (rnd(k, seed + 8) - 0.5f) * (ash ? 5.0f : 9.0f);
			float x = px;
			float y = py;
			float z = pz;
			float rx = rnd(k, seed + 9) * 6.0f;
			float ry = rnd(k, seed + 10) * 6.0f;
			float gravity = ash ? 1.7f : 9.8f;
			int steps = (int) (age * 60.0f);
			float dt = 1.0f / 60.0f;
			for (int s = 0; s < steps; s++) {
				vy -= gravity * dt;
				if (ash) {
					float drag = 1.0f - 1.6f * dt;
					vx = vx * drag + sin(s * 0.05f + k) * 0.5f * dt;
					vz = vz * drag + cos(s * 0.04f + k * 1.3f) * 0.5f * dt;
					vy *= 1.0f - 0.6f * dt;
				}
				x += vx * dt;
				y += vy * dt;
				z += vz * dt;
				float floor = size * (ash ? 0.5f : 0.9f);
				if (y < floor) {
					y = floor;
					if (ash) {
						vx *= 0.3f;
						vz *= 0.3f;
						vy = 0.0f;
						wx = 0.0f;
						wy = 0.0f;
					} else {
						if (vy < -0.5f) {
							vy = -vy * 0.30f;
							vx *= 0.72f;
							vz *= 0.72f;
							wx *= 0.55f;
							wy *= 0.55f;
						} else {
							vy = 0.0f;
							vx *= 0.90f;
							vz *= 0.90f;
							wx *= 0.85f;
							wy *= 0.85f;
						}
					}
				}
				rx += wx * dt;
				ry += wy * dt;
			}
			float shrink = ash ? fadeOut : fadeOut;
			float sz = size * shrink;
			if (sz < 0.004f) continue;
			float tone = 0.78f + 0.4f * rnd(k, seed + 11);
			g.push();
			g.translate(x, y, z);
			g.rotY(ry);
			g.rotX(rx);
			g.emissive = false;
			if (ash) {
				float c = 0.07f + 0.13f * rnd(k, seed + 12);
				g.mat(c, c * 0.95f, c * 0.95f, 1.0f);
				g.box(0.0f, 0.0f, 0.0f, sz, sz * 0.3f, sz * (0.7f + 0.6f * rnd(k, seed + 13)));
			} else {
				float c = 0.46f * tone;
				g.mat(c, c * 0.98f, c * 1.02f, 1.0f);
				g.box(0.0f, 0.0f, 0.0f, sz, sz * (0.6f + 0.5f * rnd(k, seed + 13)), sz * (0.7f + 0.5f * rnd(k, seed + 14)));
				if (bigOne) {
					g.mat(c * 0.8f, c * 0.8f, c * 0.84f, 1.0f);
					g.box(sz * 0.55f, sz * 0.2f, 0.0f, sz * 0.5f, sz * 0.55f, sz * 0.8f);
				}
			}
			g.pop();
		}
	}

	static void sceneCrumble(KillGfx g, float t, float hgt, float wid, int seed, boolean ash) {
		float hs = hs(hgt);
		float sc = g.realVictim ? g.victimScale : 1.0f;
		float standHip = Math.max(0.3f, hgt) * g.vPivot * sc;
		float cover = ash ? 2.6f : 2.2f;
		float tBreak = ash ? 3.4f : 3.9f;
		float life = ash ? LIFE[ASH] : LIFE[STONE];
		float prog = sm(0.15f, cover, t);
		float front = lerp(-0.45f, Math.max(0.3f, hgt) * sc + 0.55f, prog);
		float freeze = cl(front / Math.max(0.3f, hgt));

		// земля: трещины, у золы ещё тёплое свечение
		KillModels.cracks(g, sm(0.9f, 2.3f, t) * (1.0f - sm(life - 0.8f, life, t)), 0.95f, seed, 1.5f * hs);
		if (ash) {
			float gl = sm(0.2f, 1.6f, t) * (1.0f - sm(tBreak, tBreak + 1.4f, t));
			g.emissive = true;
			g.mat(1.0f, 0.38f, 0.06f, al(0.40f * gl));
			g.disc(0.0f, 0.016f, 0.0f, 1.25f * hs * eo(t / 1.2f), 22);
			g.mat(1.0f, 0.62f, 0.15f, al(0.55f * gl));
			g.ring(0.0f, 0.018f, 0.0f, 0.78f * hs * eo(t / 1.2f), 0.9f * hs * eo(t / 1.2f), 22);
			g.emissive = false;
		} else {
			g.mat(0.30f, 0.30f, 0.32f, al(0.7f * sm(0.2f, 1.2f, t) * (1.0f - sm(life - 0.8f, life, t))));
			g.disc(0.0f, 0.016f, 0.0f, 1.2f * hs * eo(t / 1.0f), 22);
		}

		if (t < tBreak) {
			float amp = 1.0f - freeze;
			float[] ps = new float[10];
			float scare = ash ? 1.0f : 0.0f;
			float a0 = (ash ? -1.35f : -0.95f) + sin(t * 9.0f) * (ash ? 0.5f : 0.25f) * amp;
			float a1 = (ash ? -1.35f : -0.95f) + sin(t * 9.0f + 1.7f) * (ash ? 0.5f : 0.25f) * amp;
			if (ash && t > 1.7f) {
				// стоит обугленный и сутулится
				float slump = sm(1.7f, 2.8f, t);
				a0 = lerp(a0, -0.35f, slump);
				a1 = lerp(a1, -0.35f, slump);
			}
			ps[0] = -0.2f + (ash ? 0.7f * sm(1.8f, 2.8f, t) : 0.0f);
			ps[2] = a0;
			ps[3] = 0.30f;
			ps[4] = a1;
			ps[5] = 0.30f;
			ps[6] = sin(t * 10.0f) * 0.22f * amp * (0.4f + scare);
			ps[7] = 0.08f;
			ps[8] = -sin(t * 10.0f) * 0.22f * amp * (0.4f + scare);
			ps[9] = 0.08f;
			float shake = 0.0f;
			float lean = 0.0f;
			if (t > cover + 0.2f) {
				float k = sm(cover + 0.2f, tBreak, t);
				shake = sin(t * 55.0f) * 0.012f * k * (ash ? 0.5f : 1.0f);
				lean = sin(t * 37.0f) * 0.012f * k;
			}
			if (ash) lean += 0.10f * sm(1.7f, 2.8f, t);
			actor(g, hgt, wid, standHip, lean, 0.0f, shake, ps, 1.0f);
			g.vMode = ash ? 2 : 1;
			g.vFront = front;
			g.vBand = ash ? 0.55f : 0.35f;
			g.vOver = ash ? 0.97f : 1.0f;

			// пыль или искры на линии превращения
			if (front < hgt + 0.3f && front > -0.2f) {
				for (int k = 0; k < 16; k++) {
					float a = t * 3.2f + k * 0.39f;
					float rr = (0.40f + 0.12f * sin(k * 2.1f + t * 4.0f)) * hs;
					float y = Math.max(0.03f, front - rnd(k, seed) * 0.35f);
					float sz = 0.028f * hs * (0.6f + rnd(k, seed + 2));
					if (ash) {
						g.emissive = true;
						g.mat(1.0f, 0.45f + 0.3f * rnd(k, seed + 1), 0.08f, al(0.95f));
					} else {
						g.emissive = false;
						g.mat(0.55f, 0.55f, 0.58f, 1.0f);
					}
					g.box(cos(a) * rr, y, sin(a) * rr, sz, sz, sz);
				}
				g.emissive = false;
			}
			if (ash) {
				// искры по всему телу, пока оно горит
				g.emissive = true;
				float on = sm(0.2f, 0.8f, t);
				for (int k = 0; k < 14; k++) {
					float ph = (t * 0.8f + rnd(k, seed + 3) * 3.0f) % 1.0f;
					float y = Math.min(front, hgt) * rnd(k, seed + 4) + ph * 0.8f;
					float a = rnd(k, seed + 5) * 6.2832f;
					float rr = (0.2f + 0.2f * rnd(k, seed + 6)) * hs;
					float sz = 0.016f * hs * (1.0f - ph);
					g.mat(1.0f, 0.55f, 0.12f, al(on * (1.0f - ph)));
					g.box(cos(a) * rr, y, sin(a) * rr, sz, sz, sz);
				}
				g.emissive = false;
			}
		} else {
			float age = t - tBreak;
			chunks(g, age, life - tBreak, hgt, hs, seed, ash);
			if (!ash) dustRing(g, t, tBreak, 16, seed + 30, 1.1f * hs, 1.4f, 0.9f);
			if (ash) {
				float pile = sm(0.0f, 1.4f, age) * (1.0f - sm(life - tBreak - 1.0f, life - tBreak, age));
				g.mat(0.07f, 0.065f, 0.065f, 1.0f);
				g.ell(0.0f, 0.03f * hs, 0.0f, 0.55f * hs * pile, 0.05f * hs * pile, 0.45f * hs * pile, 3, 8);
				// дым и горячие искры
				for (int k = 0; k < 10; k++) {
					float ph = (age * 0.5f + rnd(k, seed + 40) * 2.0f) % 1.0f;
					float a = rnd(k, seed + 41) * 6.2832f;
					float rr = 0.5f * hs * rnd(k, seed + 42);
					KillModels.smoke(g, cos(a) * rr, 0.2f + ph * 1.8f * hs, sin(a) * rr, (0.10f + 0.12f * ph) * hs, 0.16f * (1.0f - ph) * (1.0f - sm(life - tBreak - 0.8f, life - tBreak, age)), 3.0f);
				}
				g.emissive = true;
				for (int k = 0; k < 30; k++) {
					float ph = (age * 0.55f + rnd(k, seed + 43)) % 1.0f;
					float a = rnd(k, seed + 44) * 6.2832f + age * 0.6f * (k % 2 == 0 ? 1.0f : -1.0f);
					float rr = (0.15f + 0.6f * rnd(k, seed + 45)) * hs * (0.4f + ph);
					float y = 0.05f + ph * (1.5f + rnd(k, seed + 46)) * hs;
					float sz = 0.014f * hs * (1.0f - ph);
					float fade = 1.0f - sm(life - tBreak - 1.0f, life - tBreak, age);
					g.mat(1.0f, 0.4f + 0.4f * rnd(k, seed + 47), 0.08f, al((1.0f - ph) * fade));
					g.box(cos(a) * rr, y, sin(a) * rr, sz, sz, sz);
				}
				g.emissive = false;
			}
			// вспышка пыли в момент разрушения
			if (age < 0.5f) {
				float u = age / 0.5f;
				g.emissive = false;
				for (int k = 0; k < 12; k++) {
					float a = rnd(k, seed + 50) * 6.2832f;
					float rr = (0.2f + 0.9f * rnd(k, seed + 51)) * hs * eo(age / 0.4f);
					float y = (0.2f + 1.3f * rnd(k, seed + 52)) * hs;
					dust(g, cos(a) * rr, y, sin(a) * rr, (0.16f + 0.2f * u) * hs, 0.6f * (1.0f - u), ash ? 0.35f : 1.0f);
				}
			}
		}
	}

	// ---------- 3. Печать рун ----------

	private static final float[][] GLYPHS = {
			{0, -.5f, 0, .5f, 0, 0, -.34f, .5f, 0, 0, .34f, .5f},
			{-.3f, -.5f, -.3f, .5f, -.3f, .3f, .3f, .02f, .3f, .02f, -.3f, -.26f},
			{0, .5f, -.38f, 0, -.38f, 0, 0, -.5f, 0, -.5f, .38f, 0, .38f, 0, 0, .5f},
			{-.3f, -.5f, 0, .5f, 0, .5f, .3f, -.5f, -.18f, -.1f, .18f, -.1f},
			{0, -.5f, 0, .5f, 0, .5f, .32f, .25f, 0, -.5f, .32f, -.25f},
			{-.32f, .5f, .32f, .5f, 0, .5f, 0, -.5f, -.32f, -.5f, .32f, -.5f},
			{-.3f, -.5f, -.3f, .5f, -.3f, .5f, .3f, 0, .3f, 0, -.3f, -.5f},
			{-.35f, .4f, .35f, -.4f, -.35f, -.4f, .35f, .4f},
			{-.3f, .5f, -.3f, -.5f, -.3f, 0, .3f, .5f, -.3f, 0, .3f, -.5f},
			{0, .5f, -.3f, -.5f, 0, .5f, .3f, -.5f, -.3f, -.5f, .3f, -.5f},
			{-.3f, .45f, .3f, .45f, .3f, .45f, 0, -.5f, 0, -.5f, -.3f, .45f},
			{0, .5f, 0, -.5f, -.3f, .2f, 0, 0, .3f, .2f, 0, 0},
	};

	/** Одна линия толщиной w в плоскости, заданной осями u и v. */
	private static void stroke(KillGfx g, float x0, float y0, float z0, float x1, float y1, float z1,
							  float nx, float ny, float nz, float w) {
		g.flat(x0 - nx * w, y0 - ny * w, z0 - nz * w, x0 + nx * w, y0 + ny * w, z0 + nz * w,
				x1 + nx * w, y1 + ny * w, z1 + nz * w, x1 - nx * w, y1 - ny * w, z1 - nz * w);
	}

	/** Руна в плоскости осей u и v с центром c. */
	private static void glyph(KillGfx g, int id, float cx, float cy, float cz, float ux, float uy, float uz,
							  float vx, float vy, float vz, float size, float w) {
		float[] gl = GLYPHS[Math.floorMod(id, GLYPHS.length)];
		for (int i = 0; i + 3 < gl.length; i += 4) {
			float ax = gl[i];
			float ay = gl[i + 1];
			float bx = gl[i + 2];
			float by = gl[i + 3];
			float dx = bx - ax;
			float dy = by - ay;
			float dl = (float) Math.sqrt(dx * dx + dy * dy);
			if (dl < 1.0e-4f) continue;
			float px = -dy / dl;
			float py = dx / dl;
			float nx = ux * px + vx * py;
			float ny = uy * px + vy * py;
			float nz = uz * px + vz * py;
			stroke(g, cx + (ux * ax + vx * ay) * size, cy + (uy * ax + vy * ay) * size, cz + (uz * ax + vz * ay) * size,
					cx + (ux * bx + vx * by) * size, cy + (uy * bx + vy * by) * size, cz + (uz * bx + vz * by) * size,
					nx, ny, nz, w);
		}
	}

	private static void line2(KillGfx g, float x0, float z0, float x1, float z1, float y, float w) {
		float dx = x1 - x0;
		float dz = z1 - z0;
		float dl = (float) Math.sqrt(dx * dx + dz * dz);
		if (dl < 1.0e-4f) return;
		stroke(g, x0, y, z0, x1, y, z1, -dz / dl, 0.0f, dx / dl, w);
	}

	static void sceneRunes(KillGfx g, float t, float hgt, float wid, int seed) {
		float hs = hs(hgt);
		float sc = g.realVictim ? g.victimScale : 1.0f;
		float standHip = Math.max(0.3f, hgt) * g.vPivot * sc;
		float tV = 3.7f;
		float appear = eo(t / 0.9f);
		float end = sm(tV, 4.6f, t);
		float R = 1.75f * hs;
		float pulse = 0.88f + 0.12f * sin(t * 5.0f);
		float base = al(0.97f * appear * pulse * (1.0f - end));

		// печать на земле
		float sealR = R * (1.0f + 0.5f * end);
		float spin = t * 0.5f + 0.5f * t * t * 0.08f;
		g.emissive = true;
		g.mat(0.55f, 0.30f, 1.0f, al(0.16f * appear * (1.0f - end)));
		g.disc(0.0f, 0.012f, 0.0f, sealR * 0.98f, 40);
		g.mat(0.60f, 0.35f, 1.0f, base);
		g.ring(0.0f, 0.02f, 0.0f, sealR * 0.955f, sealR, 48);
		g.ring(0.0f, 0.02f, 0.0f, sealR * 0.60f, sealR * 0.625f, 48);
		g.mat(0.40f, 0.85f, 1.0f, base);
		g.ring(0.0f, 0.02f, 0.0f, sealR * 0.67f, sealR * 0.678f, 48);
		g.ring(0.0f, 0.02f, 0.0f, sealR * 0.93f, sealR * 0.938f, 48);
		// руны между кольцами
		for (int k = 0; k < 12; k++) {
			float a = k * 6.2832f / 12.0f + spin;
			float ca = cos(a);
			float sa = sin(a);
			g.mat(0.45f + 0.2f * rnd(k, seed), 0.8f, 1.0f, base);
			glyph(g, k + seed % 5, ca * sealR * 0.80f, 0.024f, sa * sealR * 0.80f, -sa, 0.0f, ca, ca, 0.0f, sa,
					0.105f * hs * sealR / R, 0.012f * hs);
		}
		// две звезды из треугольников, вращаются в разные стороны
		g.mat(0.65f, 0.40f, 1.0f, base);
		for (int s = 0; s < 2; s++) {
			float a0 = (s == 0 ? -spin * 1.3f : spin * 1.1f) + s * 1.0472f;
			float rr = sealR * 0.58f;
			for (int k = 0; k < 3; k++) {
				float aa = a0 + k * 2.0944f;
				float bb = a0 + (k + 1) * 2.0944f;
				line2(g, cos(aa) * rr, sin(aa) * rr, cos(bb) * rr, sin(bb) * rr, 0.026f, 0.010f * hs);
			}
		}
		// вертикальные столбы света
		g.mat(0.5f, 0.55f, 1.0f, al(0.26f * appear * (1.0f - end)));
		for (int k = 0; k < 8; k++) {
			float a = k * 0.7854f + spin * 0.4f;
			float h = 2.6f * hs * eo((t - 0.4f) / 1.0f) * (0.75f + 0.25f * sin(t * 3.0f + k));
			g.box(cos(a) * sealR * 0.94f, h * 0.5f, sin(a) * sealR * 0.94f, 0.022f * hs, h * 0.5f, 0.022f * hs);
		}

		// парящие кольца рун вокруг жертвы
		float lift = 0.85f * hs * sm(0.6f, 2.2f, t);
		for (int i = 0; i < 3; i++) {
			float on = sm(0.8f + 0.25f * i, 1.5f + 0.25f * i, t);
			if (on <= 0.01f) continue;
			float dirK = (i % 2 == 0) ? 1.0f : -1.0f;
			float y = (0.35f + 0.75f * i) * hs + lift * 0.45f + (t > tV ? (t - tV) * (t - tV) * 2.0f * (1.0f + i) : 0.0f);
			float rr = (0.95f + 0.06f * i) * hs * (1.0f + 0.9f * end);
			float a0 = dirK * (t * (0.9f + 0.25f * i) + 0.4f * t * t * 0.1f);
			float vis = al(on * (1.0f - end));
			g.mat(0.5f, 0.45f, 1.0f, al(0.6f * vis));
			g.torus(0.0f, y, 0.0f, rr, 0.012f * hs, 36, 4);
			for (int k = 0; k < 8; k++) {
				float a = a0 + k * 0.7854f;
				float ca = cos(a);
				float sa = sin(a);
				g.mat(0.45f + 0.15f * rnd(k, seed + i), 0.85f, 1.0f, vis);
				// панель стоит вертикально, лицом наружу: ось u идёт вдоль кольца, v вверх
				glyph(g, k * 3 + i + seed % 7, ca * rr, y, sa * rr, -sa, 0.0f, ca, 0.0f, 1.0f, 0.0f, 0.13f * hs, 0.011f * hs);
			}
		}

		// жертва: поднимается, раскинув руки, вращается
		if (t < tV) {
			float hover = lift;
			float yaw = 0.4f * t + 0.12f * t * t;
			float[] ps = new float[10];
			float arms = sm(0.5f, 1.6f, t);
			float shiver = sin(t * 18.0f) * 0.02f * sm(2.6f, tV, t);
			ps[0] = -0.45f * arms;
			ps[2] = -0.06f * arms;
			ps[3] = 1.30f * arms + shiver;
			ps[4] = -0.06f * arms;
			ps[5] = 1.30f * arms - shiver;
			ps[6] = 0.06f * arms;
			ps[7] = 0.10f * arms;
			ps[8] = -0.04f * arms;
			ps[9] = 0.10f * arms;
			actor(g, hgt, wid, standHip + hover, -0.10f * arms, yaw, 0.0f, ps, 1.0f);
		}

		// развоплощение: вспышка, ударная волна, искры
		if (t >= tV) {
			float age = t - tV;
			float cy = standHip + lift + 0.5f * hs;
			float fl = 1.0f - sm(0.0f, 0.5f, age);
			g.mat(0.9f, 0.85f, 1.0f, al(0.75f * fl * fl));
			g.ell(0.0f, cy, 0.0f, (0.2f + 0.7f * eo(age / 0.35f)) * hs, (0.3f + 0.9f * eo(age / 0.35f)) * hs, (0.2f + 0.7f * eo(age / 0.35f)) * hs, 6, 10);
			float wave = eo(age / 1.1f);
			g.mat(0.6f, 0.4f, 1.0f, al(0.9f * (1.0f - wave)));
			g.ring(0.0f, 0.03f, 0.0f, (0.3f + 2.8f * wave) * hs, (0.38f + 2.8f * wave) * hs, 48);
			g.mat(0.45f, 0.9f, 1.0f, al(0.7f * (1.0f - wave)));
			g.ring(0.0f, 0.03f, 0.0f, (0.2f + 2.2f * wave) * hs, (0.24f + 2.2f * wave) * hs, 48);
			for (int k = 0; k < 44; k++) {
				float a = rnd(k, seed + 60) * 6.2832f;
				float el = (rnd(k, seed + 61) - 0.2f) * 1.6f;
				float sp = (1.0f + 2.4f * rnd(k, seed + 62)) * hs;
				float ca = cos(el);
				float x = cos(a) * ca * sp * eo(age / 0.9f);
				float y = cy + sin(el) * sp * eo(age / 0.9f) + 0.4f * age;
				float z = sin(a) * ca * sp * eo(age / 0.9f);
				float u = cl(age / 1.5f);
				float sz = 0.03f * hs * (1.0f - u);
				g.mat(0.5f + 0.3f * rnd(k, seed + 63), 0.7f + 0.3f * rnd(k, seed + 64), 1.0f, al(1.0f - u));
				g.box(x, y, z, sz, sz, sz);
			}
		}
		g.emissive = false;
	}
}
