package com.flyvisual.util;

import static com.flyvisual.util.CharacterKit.*;
import static com.flyvisual.util.CharactersA.begin;

/** Персонажи: Мшистый голем, Снеговик-маг Иней, Дракончик Угль, Пришелец Зорг. */
final class CharactersB {
	private CharactersB() {
	}

	// ------------------------------------------------------------------------------------------------ Мшистый голем
	static CharacterModel golem() {
		final int stone = 0x7d8a80;
		final int stoneD = 0x55605a;
		final int moss = 0x4f9a3a;
		final int rune = 0x6dffc0;
		CharacterModel m = begin("Мшистый голем", 44);
		m.armAmp = 0.55f;
		m.legAmp = 0.7f;
		m.idleAmp = 0.6f;
		m.leanAmp = 0.4f;
		m.backExtra = 0.17f;
		m.headExtra = 0.14f;
		m.shoulderExtra = 0.05f;
		P rock = (x, y, z) -> {
			float n = Voxels.noise(x * 0.3f, y * 0.3f, z * 0.3f);
			float g = Voxels.grain(x, y, z, 1.0f) - 0.5f;
			int c = Voxels.mix(stoneD, stone, n);
			float mo = Voxels.noise(x * 0.28f + 9, y * 0.28f, z * 0.28f + 4);
			if (mo > 0.62f && y > 14.0f || mo > 0.78f) c = Voxels.mix(c, moss, 0.85f);
			return Voxels.lum(c, 1.0f + g * 0.2f);
		};

		m.body = mk(m, "body", m.root, 0, 11, 0, -10, 6, -6, 10, 30, 6, b -> {
			b.ell(0, 21.0, 0, 7.4, 7.4, 4.6, rock);
			b.ell(0, 13.5, 0, 5.4, 4.2, 4.0, rock);
			b.ell(0, 27.2, -0.4, 9.2, 3.0, 4.8, rock);
			// руны на груди
			b.paintIn(-6, 12, 3, 6, 26, 6, (x, y, z) -> z > 2.5f && (segDist(x, y, -3, 22, 0, 26) < 0.45f || segDist(x, y, 0, 26, 3, 22) < 0.45f
					|| segDist(x, y, -3, 22, 3, 22) < 0.45f || segDist(x, y, 0, 21, 0, 15) < 0.45f
					|| Math.abs(Math.hypot(x, y - 17.5f) - 3.0f) < 0.4f), flat(rune));
			// плащ из лиан на спине
			for (int i = -3; i <= 3; i += 2) {
				b.tube(i * 2.4, 26, -4.2, 0.55, i * 2.4 + Math.sin(i) * 0.6, 15 - Math.abs(i), -4.5, 0.5, flat(0x3c7f2c));
			}
		});
		m.halo(m.body, 0, 18, 4.9f, 5.0f, rune, 1.0f);

		m.head = mk(m, "head", m.body, 0, 29, 1.0f, -6, 27, -5, 6, 42, 7, h -> {
			h.ell(0, 32.0, 1.2, 3.9, 3.3, 3.6, rock);
			h.box(-3.4, 30.8, 3.6, 3.4, 31.8, 4.3, flat(stoneD));
			h.paintIn(-5, 30.5, 3, 5, 33.5, 6, (x, y, z) -> z > 3.2f && y > 32.2f && y < 33.4f && Math.abs(Math.abs(x) - 1.8f) < 1.0f, flat(rune));
			// мшистая «шевелюра» и цветы
			for (int i = 0; i < 9; i++) {
				double a = i / 9.0 * Math.PI * 2;
				h.ell(Math.cos(a) * 2.6, 35.1 + (i % 2) * 0.5, 1.0 + Math.sin(a) * 2.2, 1.5, 1.2, 1.5, tex(moss, 0.25, 0.3f));
			}
			h.ell(0.6, 36.2, 1.0, 2.0, 1.2, 2.0, tex(moss, 0.25, 0.3f));
			h.ell(-2.0, 36.6, 1.5, 0.9, 0.9, 0.9, flat(0xff8fb3));
			h.ell(2.2, 36.9, 0.2, 0.8, 0.8, 0.8, flat(0xfff1a0));
			// росток
			h.tube(0, 36.5, 1.0, 0.35, 0.6, 40.2, 1.0, 0.25, flat(0x3c7f2c));
			h.ell(1.6, 40.6, 1.0, 1.6, 0.5, 0.9, flat(0x5cc04a));
		});
		m.halo(m.head, -1.8f, 32.9f, 4.6f, 3.4f, rune, 1.8f);
		m.halo(m.head, 1.8f, 32.9f, 4.6f, 3.4f, rune, 1.8f);

		m.rArm = golemArm(m, -1, rock, rune);
		m.lArm = golemArm(m, 1, rock, rune);
		m.rLeg = golemLeg(m, -1, rock);
		m.lLeg = golemLeg(m, 1, rock);
		m.emit(m.body, 0, 22, 0, 10, 14, 0x9affa0, 0.8f, 7);
		return m;
	}

	private static PetModel.Part golemArm(CharacterModel m, int s, P rock, int rune) {
		float x = s * 10.2f;
		return mk(m, s < 0 ? "rarm" : "larm", m.body, x, 26.5f, 0, x - 6, 3, -5, x + 6, 31, 5, a -> {
			a.ell(x, 25.5, 0, 4.2, 3.8, 4.2, rock);
			a.ell(x + s * 0.4f, 18.5, 0.3, 3.2, 5.6, 3.2, rock);
			a.ell(x + s * 0.6f, 9.8, 0.6, 4.1, 4.6, 4.1, rock);
			a.paintIn(x - 3, 17, -3, x + 3, 21, 3, (xx, yy, zz) -> Math.abs(yy - 18.8f) < 0.4f, flat(rune));
			a.ell(x + s * 0.6f, 6.4, 2.0, 1.4, 1.1, 1.0, flat(0x5a6560));
		});
	}

	private static PetModel.Part golemLeg(CharacterModel m, int s, P rock) {
		float x = s * 4.1f;
		return mk(m, s < 0 ? "rleg" : "lleg", m.root, x, 11, 0, x - 5, 0, -4, x + 5, 12, 5.5f, l -> {
			l.ell(x, 7.2, 0, 3.8, 5.2, 3.6, rock);
			l.ell(x, 2.2, 0.8, 4.4, 2.4, 4.6, rock);
		});
	}

	// ------------------------------------------------------------------------------------------------ Снеговик-маг Иней
	static CharacterModel snowman() {
		final int snow = 0xf4f9ff;
		final int shade = 0xc9dcf0;
		final int coal = 0x1b1b22;
		final int ice = 0x7fe4ff;
		final int blue = 0x2d4a8c;
		CharacterModel m = begin("Снеговик-маг Иней", 36);
		m.armAmp = 0.7f;
		m.legAmp = 0.45f;
		m.idleAmp = 1.3f;
		m.leanAmp = 0.5f;
		m.backExtra = 0.17f;
		m.headExtra = -0.35f;
		m.shoulderExtra = -0.3f;
		P sn = (x, y, z) -> {
			float g = Voxels.grain(x, y, z, 0.9f) - 0.5f;
			float n = Voxels.noise(x * 0.4f, y * 0.4f, z * 0.4f);
			return Voxels.lum(Voxels.mix(shade, snow, 0.55f + 0.45f * n), 1.0f + g * 0.07f);
		};

		m.body = mk(m, "body", m.root, 0, 9, 0, -7, 0, -7, 7, 21, 7, b -> {
			b.ell(0, 5.6, 0, 5.8, 5.6, 5.4, sn);
			b.ell(0, 14.2, 0, 4.5, 4.4, 4.0, sn);
			// угольные пуговицы и красный шарф
			for (int i = 0; i < 3; i++) b.ell(0, 15.5 - i * 3.6, 4.0 - i * 0.2 + (i == 2 ? 0.9 : 0), 0.65, 0.65, 0.5, flat(coal));
			b.ell(0, 17.9, 0, 4.9, 1.4, 4.4, tex(0xc2343a, 0.1, 0.2f));
		});
		var sc = mk(m, "scarf", m.body, 3.2f, 17.4f, 3.0f, 1, 8, 1, 8, 19, 8, s -> {
			s.box(2.0, 10.6, 3.2, 4.6, 17.8, 4.3, (x, y, z) -> ((int) Math.floor(y * 0.6f) & 1) == 0 ? 0xc2343a : 0x8f2228);
		});
		m.head = mk(m, "head", m.body, 0, 18.5f, 0, -8, 17, -8, 8, 33, 8, h -> {
			h.ell(0, 22.4, 0, 3.8, 3.7, 3.7, sn);
			h.ell(-1.4, 23.2, 3.3, 0.8, 0.8, 0.5, flat(coal));
			h.ell(1.4, 23.2, 3.3, 0.8, 0.8, 0.5, flat(coal));
			h.dot(-1.1, 23.5, 3.7, 0xffffff);
			h.dot(1.7, 23.5, 3.7, 0xffffff);
			// морковный нос
			h.tube(0, 22.0, 3.4, 0.9, 0, 21.8, 7.6, 0.0, grad(0xe0551a, 0xff8f30, 3, 8, 0.1f));
			// румянец и улыбка из угольков
			h.paintEll(-2.7, 21.5, 3.0, 0.9, 0.6, 0.6, flat(0xffb2c0));
			h.paintEll(2.7, 21.5, 3.0, 0.9, 0.6, 0.6, flat(0xffb2c0));
			for (int i = -2; i <= 2; i++) h.dot(i * 0.95, 19.9 + Math.abs(i) * 0.3, 3.4, coal);
			// шляпа мага
			h.ell(0, 25.8, 0, 5.4, 0.9, 5.4, flat(blue));
			h.tube(0, 25.8, 0, 3.4, 1.0, 31.6, -0.6, 2.2, (x, y, z) -> y < 27.0f ? 0xf2c14e : Voxels.mix(0x2d4a8c, 0x6a8be0, Voxels.noise(x * 0.4f, y * 0.4f, z * 0.4f)));
			h.tube(1.0, 31.6, -0.6, 2.2, 3.4, 34.4, -1.6, 0.2, flat(0x2d4a8c));
			h.ell(3.4, 34.8, -1.6, 1.1, 1.1, 1.1, flat(ice));
		});
		m.halo(m.head, 3.4f, 34.8f, -1.6f, 3.0f, ice, 2.0f);

		m.rArm = snowArm(m, -1);
		m.lArm = snowArm(m, 1);
		m.rLeg = mk(m, "rleg", m.root, -2.6f, 9, 0, -5, 0, -3, 0, 6, 5, l -> l.ell(-2.6, 1.8, 1.6, 2.2, 1.8, 2.8, flat(coal)));
		m.lLeg = mk(m, "lleg", m.root, 2.6f, 9, 0, 0, 0, -3, 5, 6, 5, l -> l.ell(2.6, 1.8, 1.6, 2.2, 1.8, 2.8, flat(coal)));

		// парящий кристалл-посох
		var crystal = mk(m, "crystal", m.root, 9.5f, 16, 2, 6, 8, -2, 13, 26, 6, c -> {
			c.ell(9.5, 16.5, 2.0, 1.7, 3.6, 1.7, (x, y, z) -> Voxels.mix(0x4cc8ff, 0xd8f6ff, Voxels.smooth(12.0f, 21.0f, y)));
			c.ell(9.5, 12.8, 2.0, 0.9, 1.4, 0.9, flat(0x9fe8ff));
			c.ell(9.5, 20.2, 2.0, 0.9, 1.4, 0.9, flat(0xdff9ff));
		});
		crystal.glow = 1.0f;
		m.halo(crystal, 9.5f, 16.5f, 2.0f, 4.0f, ice, 1.5f);
		m.emit(m.root, 0, 34, 0, 9, -26, 0xffffff, 0.8f, 10);
		m.rig = mm -> {
			float t = mm.time;
			float k = Math.min(1.0f, mm.limbSpeed);
			mm.body.rz += (float) Math.sin(mm.limbPos * 0.6662f) * 5.0f * k;
			mm.body.ty += (float) Math.abs(Math.sin(mm.limbPos * 0.6662f)) * R3 * k;
			crystal.ty = (float) Math.sin(t * 1.6f) * 0.06f;
			crystal.ry = t * 55.0f;
			sc.rx = 6.0f + k * 34.0f + (float) Math.sin(t * 3.0f) * 5.0f;
			sc.ry = (float) Math.sin(t * 2.0f) * 6.0f;
		};
		return m;
	}

	private static final float R3 = 0.07f;

	private static PetModel.Part snowArm(CharacterModel m, int s) {
		float x = s * 4.8f;
		return mk(m, s < 0 ? "rarm" : "larm", m.body, x, 16, 0, x - 8, 6, -3, x + 8, 20, 3, a -> {
			P br = tex(0x6b4423, 0.25, 0.3f);
			a.tube(x, 15.8, 0, 0.9, x + s * 3.4f, 12.2, 0.4, 0.8, br);
			a.tube(x + s * 3.4f, 12.2, 0.4, 0.8, x + s * 6.2f, 8.6, 0.8, 0.55, br);
			a.tube(x + s * 4.6f, 11.0, 0.5, 0.5, x + s * 7.0f, 11.6, 1.1, 0.2, br);
			a.tube(x + s * 5.2f, 10.0, 0.6, 0.45, x + s * 7.6f, 9.2, 1.3, 0.15, br);
			a.ell(x + s * 0.4f, 16.0, 0, 1.4, 1.4, 1.4, flat(0xe8f1ff));
		});
	}

	// ------------------------------------------------------------------------------------------------ Дракончик Угль
	static CharacterModel dragon() {
		final int scale = 0x2f9e7a;
		final int scaleD = 0x1d6b57;
		final int belly = 0xf2d98a;
		final int orange = 0xff8a2a;
		final int horn = 0xf4ead0;
		CharacterModel m = begin("Дракончик Угль", 30);
		m.armAmp = 0.8f;
		m.legAmp = 0.9f;
		m.idleAmp = 1.2f;
		m.backExtra = 0.1f;
		m.headExtra = -0.12f;
		m.shoulderExtra = -0.17f;
		P sc = (x, y, z) -> {
			float g = Voxels.grain(x, y, z, 1.0f) - 0.5f;
			float n = Voxels.noise(x * 0.5f, y * 0.5f, z * 0.5f);
			boolean scales = (((int) Math.floor(x * 0.6f) + (int) Math.floor(y * 0.6f)) & 1) == 0;
			return Voxels.lum(Voxels.mix(scaleD, scale, 0.5f + 0.5f * n), (scales ? 1.04f : 0.94f) + g * 0.1f);
		};

		m.body = mk(m, "body", m.root, 0, 9, 0, -6, 3, -5, 6, 20, 5, b -> {
			b.ell(0, 11.5, -0.2, 4.6, 5.6, 3.8, sc);
			b.paintIn(-5, 5, 1.5, 5, 18, 5, (x, y, z) -> z > 0.9f && Math.abs(x) < 3.0f && y < 16.8f, (x, y, z) -> (((int) Math.floor(y * 0.8f) & 1) == 0) ? belly : Voxels.lum(belly, 0.9f));
			// гребень спинных шипов
			for (int i = 0; i < 5; i++) {
				double y = 16.5 - i * 2.2;
				b.tube(0, y, -3.4, 1.1, 0, y + 1.5, -5.2, 0.0, flat(orange));
			}
		});
		m.head = mk(m, "head", m.body, 0, 17.5f, 0.6f, -8, 15, -6, 8, 31, 9, h -> {
			h.ell(0, 22.2, 0.8, 5.2, 4.6, 4.6, sc);
			h.ell(0, 20.6, 4.7, 2.9, 2.1, 2.9, sc);
			h.ell(0, 19.3, 4.4, 2.5, 1.0, 2.7, (x, y, z) -> belly);
			h.dot(-1.3, 21.5, 7.4, 0x0e2a22);
			h.dot(1.3, 21.5, 7.4, 0x0e2a22);
			for (int si = -1; si <= 1; si += 2) {
				final int s = si;
				h.ell(s * 3.0, 24.0, 3.3, 1.7, 1.9, 1.0, (x, y, z) -> Math.abs(x - s * 3.0f) < 0.4f && Math.abs(y - 24.0f) > 0.2f ? 0x241006 : 0xffc23a);
				h.paintEll(s * 3.0, 24.0, 4.2, 0.35, 1.5, 0.2, flat(0x241006));
				h.tube(s * 2.4, 25.8, 0.0, 1.2, s * 3.6, 29.0, -2.6, 0.0, flat(horn));
				h.tube(s * 5.0, 21.4, 0.0, 1.3, s * 7.4, 22.6, -1.8, 0.2, (x, y, z) -> Voxels.mix(orange, 0xffd36a, Voxels.noise(x, y, 0.0f)));
				h.paintEll(s * 3.8, 19.8, 3.8, 0.9, 0.55, 0.4, flat(0xff9aa0));
			}
		});
		m.halo(m.head, -3.0f, 24.0f, 4.5f, 2.4f, 0xffc23a, 0.0f);
		m.halo(m.head, 3.0f, 24.0f, 4.5f, 2.4f, 0xffc23a, 0.0f);
		m.rArm = dragonArm(m, -1, sc, belly);
		m.lArm = dragonArm(m, 1, sc, belly);
		m.rLeg = dragonLeg(m, -1, sc, belly);
		m.lLeg = dragonLeg(m, 1, sc, belly);

		var t1 = mk(m, "tail1", m.body, 0, 7.8f, -3.0f, -3, 3, -10, 3, 13, 0, t -> t.tube(0, 7.8, -3.0, 2.8, 0, 6.2, -8.0, 2.0, sc));
		var t2 = mk(m, "tail2", t1, 0, 6.2f, -8.0f, -3, 2, -15, 3, 11, -5, t -> t.tube(0, 6.2, -8.0, 2.0, 0, 6.6, -13.0, 1.2, sc));
		var t3 = mk(m, "tail3", t2, 0, 6.6f, -13.0f, -3, 2, -20, 3, 12, -11, t -> {
			t.tube(0, 6.6, -13.0, 1.2, 0, 7.4, -16.0, 0.8, sc);
			t.fill(-0.7, 3.0, -21, 0.7, 12.0, -15.0, (x, y, z) -> Math.abs(y - 7.6f) < (z + 21.0f) * 0.75f && z < -15.0f, tex(orange, 0.1, 0.2f));
		});
		float[] mem = {0, 0, 5, 5.5f, 11, 6, 14, 1, 11, -3.5f, 5, -4};
		var rw = dragonWing(m, -1, mem, scaleD, orange);
		var lw = dragonWing(m, 1, mem, scaleD, orange);
		m.emit(m.head, 0, 20.6f, 7.4f, 1.6f, 7.0f, orange, 0.8f, 6);
		m.rig = mm -> {
			float t = mm.time;
			float k = Math.min(1.0f, mm.limbSpeed);
			float f = 8.0f + 12.0f * (float) Math.sin(t * 2.6f) + mm.air * 40.0f * (0.7f + 0.3f * (float) Math.sin(t * 11.0f));
			lw.rz = f;
			rw.rz = -f;
			lw.ry = -18.0f;
			rw.ry = 18.0f;
			t1.ry = (float) Math.sin(t * 2.0f) * 11.0f;
			t2.ry = (float) Math.sin(t * 2.0f - 0.9f) * 17.0f;
			t3.ry = (float) Math.sin(t * 2.0f - 1.8f) * 24.0f;
			t1.rx = -5.0f - k * 10.0f;
			mm.head.rz += (float) Math.sin(t * 1.1f) * 3.0f;
		};
		return m;
	}

	private static PetModel.Part dragonWing(CharacterModel m, int s, float[] mem, int dark, int orange) {
		final float ox = s * 2.4f;
		final float oy = 15.5f;
		final float oz = -3.5f;
		return mk(m, s < 0 ? "rwing" : "lwing", m.body, ox, oy, oz, Math.min(ox, ox + s * 15), 8, -8, Math.max(ox, ox + s * 15), 25, 2, w -> {
			w.tube(ox, oy, oz, 0.8, ox + s * 5, oy + 5.5f, oz - 0.5f, 0.7, flat(dark));
			w.tube(ox + s * 5, oy + 5.5f, oz - 0.5f, 0.7, ox + s * 11, oy + 6, oz - 1.0f, 0.5, flat(dark));
			w.tube(ox + s * 11, oy + 6, oz - 1.0f, 0.4, ox + s * 14, oy + 1, oz - 1.2f, 0.2, flat(dark));
			final float[] poly = new float[mem.length];
			for (int i = 0; i < mem.length; i += 2) {
				poly[i] = ox + s * mem[i];
				poly[i + 1] = oy + mem[i + 1];
			}
			w.fill(ox - 16, oy - 6, oz - 3, ox + 16, oy + 9, oz + 1, (x, y, z) -> Math.abs(z - (oz - 0.9f)) < 0.6f && inPoly(x, y, poly) && (x - ox) * s > 0.4f,
					(x, y, z) -> Voxels.mix(0xff6a1a, 0xffc15a, Voxels.noise(x * 0.35f, y * 0.35f, 1.0f)));
		});
	}

	private static PetModel.Part dragonArm(CharacterModel m, int s, P sc, int belly) {
		float x = s * 5.2f;
		return mk(m, s < 0 ? "rarm" : "larm", m.body, x, 14.5f, 0.6f, x - 3, 6, -2, x + 3, 17, 5, a -> {
			a.tube(x, 14.3, 0.6, 1.7, x + s * 0.2f, 9.4, 1.4, 1.5, sc);
			a.ell(x + s * 0.2f, 8.4, 1.8, 1.9, 1.6, 2.0, sc);
			for (int c = -1; c <= 1; c++) a.tube(x + s * 0.2f + c * 0.9f, 7.8, 3.0, 0.45, x + s * 0.2f + c * 1.0f, 7.0, 4.2, 0.0, flat(0xf4ead0));
		});
	}

	private static PetModel.Part dragonLeg(CharacterModel m, int s, P sc, int belly) {
		float x = s * 2.9f;
		return mk(m, s < 0 ? "rleg" : "lleg", m.root, x, 8, 0, x - 3.5f, 0, -3, x + 3.5f, 9, 5.5f, l -> {
			l.ell(x, 5.0, 0, 2.7, 4.2, 2.8, sc);
			l.ell(x, 1.4, 1.6, 2.5, 1.5, 3.2, sc);
			for (int c = -1; c <= 1; c++) l.tube(x + c * 0.9f, 1.2, 3.8, 0.4, x + c * 1.0f, 0.8, 5.0, 0.0, flat(0xf4ead0));
		});
	}

	// ------------------------------------------------------------------------------------------------ Пришелец Зорг
	static CharacterModel alien() {
		final int skin = 0x9bd6a8;
		final int skinD = 0x6faa86;
		final int suit = 0xc9d3e0;
		final int glowC = 0x58d8ff;
		CharacterModel m = begin("Пришелец Зорг", 42);
		m.armAmp = 0.8f;
		m.legAmp = 0.75f;
		m.idleAmp = 1.2f;
		m.hover = 1.4f;
		m.hoverBob = 0.9f;
		m.leanAmp = 0.6f;
		m.headExtra = 0.2f;
		m.shoulderExtra = 0.0f;
		P sk = (x, y, z) -> {
			float n = Voxels.noise(x * 0.3f, y * 0.3f, z * 0.3f);
			float g = Voxels.grain(x, y, z, 1.0f) - 0.5f;
			return Voxels.lum(Voxels.mix(skinD, skin, 0.4f + 0.6f * n), 1.0f + g * 0.08f);
		};
		P su = (x, y, z) -> {
			float g = Voxels.grain(x, y, z, 1.0f) - 0.5f;
			return Voxels.lum(suit, 0.95f + g * 0.06f);
		};

		m.body = mk(m, "body", m.root, 0, 12, 0, -6, 6, -4, 6, 27, 4, b -> {
			b.ell(0, 19.4, 0, 3.8, 6.0, 2.3, su);
			b.ell(0, 13.6, 0, 3.2, 3.4, 2.1, su);
			b.ell(0, 25.0, 0, 2.2, 1.6, 1.8, sk);
			// светящиеся линии костюма
			b.paintIn(-5, 8, 1, 5, 26, 3, (x, y, z) -> z > 1.0f && (Math.abs(Math.abs(x) - 1.7f) < 0.28f && y > 11 && y < 24 || Math.abs(y - 16.5f) < 0.28f), flat(glowC));
			b.paintEll(0, 20.2, 2.2, 1.1, 1.1, 0.6, flat(0xffffff));
			b.ell(0, 11.4, 0, 3.3, 1.6, 2.2, flat(0x4a5870));
		});
		m.halo(m.body, 0, 20.2f, 2.7f, 3.4f, glowC, 1.7f);

		m.head = mk(m, "head", m.body, 0, 26, 0, -8, 25, -6, 8, 46, 7, h -> {
			h.ell(0, 33.2, 0.4, 5.3, 6.2, 5.0, sk);
			h.ell(0, 28.3, 1.6, 2.6, 1.8, 2.7, sk);
			for (int si = -1; si <= 1; si += 2) {
				final int s = si;
				// огромные миндалевидные чёрные глаза с бликами
				h.paintIn(s * 2.8f - 2.8f, 30.4f, 3.0f, s * 2.8f + 2.8f, 35.2f, 6.0f,
						(x, y, z) -> {
							float ex = (x - s * 2.8f) / 2.7f;
							float ey = (y - 32.8f + (x - s * 2.8f) * s * 0.22f) / 2.3f;
							return ex * ex + ey * ey <= 1.0f && z > 3.0f;
						}, flat(0x07090f));
				h.dot(s * 2.0f + s * 0.0f, 33.8f, 5.0f, 0xffffff);
				h.dot(s * 3.4f, 31.9f, 4.9f, 0x6a7fa8);
			}
			h.dot(-0.4, 29.3, 4.5, 0x3a6a4a);
			h.dot(0.4, 29.3, 4.5, 0x3a6a4a);
			h.paintIn(-1.2, 27.4, 3, 1.2, 28.2, 5, (x, y, z) -> z > 3.0f, flat(0x35604a));
			// антенны с огоньками
			for (int s = -1; s <= 1; s += 2) {
				h.tube(s * 2.2, 38.8, 0.5, 0.45, s * 3.6, 44.4, 0.6, 0.3, flat(skinD));
				h.ell(s * 3.7, 45.2, 0.6, 1.0, 1.0, 1.0, flat(0xffe36a));
			}
		});
		m.halo(m.head, -3.7f, 45.2f, 0.6f, 3.4f, 0xffe36a, 2.4f);
		m.halo(m.head, 3.7f, 45.2f, 0.6f, 3.4f, 0xffe36a, 2.4f);
		m.halo(m.head, -2.6f, 33.4f, 5.6f, 2.0f, 0x7fb6ff, 0.0f);
		m.halo(m.head, 2.6f, 33.4f, 5.6f, 2.0f, 0x7fb6ff, 0.0f);

		m.rArm = alienArm(m, -1, sk, su, glowC);
		m.lArm = alienArm(m, 1, sk, su, glowC);
		m.rLeg = alienLeg(m, -1, sk, su);
		m.lLeg = alienLeg(m, 1, sk, su);
		m.emit(m.root, 0, 0, 0, 5, 6, glowC, 0.7f, 6);
		m.rig = mm -> {
			float t = mm.time;
			mm.head.rz += (float) Math.sin(t * 1.2f) * 3.0f;
			mm.head.rx += (float) Math.sin(t * 0.7f) * 1.5f;
		};
		return m;
	}

	private static PetModel.Part alienArm(CharacterModel m, int s, P sk, P su, int glowC) {
		float x = s * 4.9f;
		return mk(m, s < 0 ? "rarm" : "larm", m.body, x, 23.6f, 0, x - 3, 4, -3, x + 3, 26, 3, a -> {
			a.tube(x, 23.4, 0, 1.3, x, 16.0, 0.2, 0.9, su);
			a.tube(x, 16.0, 0.2, 0.9, x, 8.6, 0.6, 0.75, sk);
			a.paintIn(x - 2, 15.0, -2, x + 2, 16.6, 2, (xx, yy, zz) -> true, flat(glowC));
			for (int c = -1; c <= 1; c++) a.tube(x + c * 0.8f, 8.4, 0.6, 0.35, x + c * 0.9f, 4.4, 1.4, 0.15, sk);
		});
	}

	private static PetModel.Part alienLeg(CharacterModel m, int s, P sk, P su) {
		float x = s * 2.1f;
		return mk(m, s < 0 ? "rleg" : "lleg", m.root, x, 12, 0, x - 2.5f, 0, -2, x + 2.5f, 13, 4, l -> {
			l.tube(x, 12, 0, 1.6, x, 6, 0.2, 1.2, su);
			l.tube(x, 6, 0.2, 1.2, x, 2.4, 0.0, 1.0, sk);
			l.ell(x, 1.2, 1.0, 1.6, 1.0, 2.6, sk);
		});
	}
}
