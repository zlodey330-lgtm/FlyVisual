package com.flyvisual.util;

import static com.flyvisual.util.CharacterKit.*;
import static com.flyvisual.util.CharactersA.begin;

/** Персонажи: Джек-тыква, Призрачный самурай Тень, Ведьма Луна, Панда Бамбук. */
final class CharactersC {
	private CharactersC() {
	}

	// ------------------------------------------------------------------------------------------------ Джек-тыква
	static CharacterModel pumpkin() {
		final int pump = 0xe8791a;
		final int pumpD = 0x9c4608;
		final int burlap = 0xc9a56a;
		final int patch = 0x7a4a8c;
		final int straw = 0xe8cf64;
		final int candle = 0xffd34a;
		CharacterModel m = begin("Джек-тыква", 40);
		m.armAmp = 1.2f;
		m.legAmp = 1.0f;
		m.idleAmp = 1.2f;
		m.headExtra = 0.2f;
		m.backExtra = 0.04f;
		P bur = (x, y, z) -> {
			float g = Voxels.grain(x, y, z, 1.0f) - 0.5f;
			boolean weave = (((int) Math.floor(x) + (int) Math.floor(y)) & 1) == 0;
			return Voxels.lum(burlap, (weave ? 1.0f : 0.9f) + g * 0.12f);
		};
		m.body = mk(m, "body", m.root, 0, 12, 0, -6, 5, -4, 6, 26, 4, b -> {
			b.ell(0, 18.8, 0, 4.4, 6.4, 2.8, bur);
			b.ell(0, 12.8, 0, 3.8, 3.0, 2.4, tex(0x4a2a58, 0.15, 0.25f));
			b.paintIn(-5, 12, 2, 5, 24, 4, (x, y, z) -> z > 1.9f && x > -3.0f && x < -0.4f && y > 15.0f && y < 19.0f, flat(patch));
			// шов-крестики по центру груди
			b.paintIn(-1, 10, 2, 1, 25, 4, (x, y, z) -> z > 2.0f && Math.abs(x) < 0.35f && (((int) Math.floor(y)) & 1) == 0, flat(0x3a2410));
			// торчащая солома у воротника и пояса
			for (int i = -2; i <= 2; i++) b.tube(i * 1.6, 24.6, 0.4, 0.4, i * 2.0, 27.8 + (i & 1), 1.0 + i * 0.3, 0.05, flat(straw));
			b.box(-4.2, 11.2, -2.8, 4.2, 12.6, 2.8, flat(0x5a3a1c));
			b.box(-1, 11.0, 2.6, 1, 12.8, 3.0, flat(0xd8b24a));
		});
		var crow = mk(m, "crow", m.body, 5.4f, 24.5f, 0, 3, 24, -3, 9, 31, 4, c -> {
			c.ell(5.6, 26.0, 0, 2.0, 1.7, 2.6, tex(0x16161c, 0.2, 0.2f));
			c.ell(5.6, 28.0, 1.6, 1.4, 1.3, 1.4, tex(0x1d1d26, 0.2, 0.2f));
			c.tube(5.6, 28.0, 2.6, 0.5, 5.6, 27.6, 4.4, 0.0, flat(0xe8a020));
			c.dot(6.3, 28.5, 2.5, 0xfff2a0);
			c.dot(4.9, 28.5, 2.5, 0xfff2a0);
			c.tube(5.6, 25.8, -1.8, 0.9, 5.6, 25.0, -4.6, 0.3, flat(0x0e0e12));
		});
		m.head = mk(m, "head", m.body, 0, 26, 0, -9, 24, -8, 9, 43, 8, h -> {
			P pk = (x, y, z) -> {
				double a = Math.atan2(z, x);
				float rib = (float) Math.abs(Math.sin(a * 5.0));
				float g = Voxels.grain(x, y, z, 1.0f) - 0.5f;
				return Voxels.lum(Voxels.mix(pumpD, pump, 0.35f + 0.65f * rib), 1.0f + g * 0.1f);
			};
			h.ell(0, 31.4, 0, 7.2, 6.0, 6.6, pk);
			h.ell(-4.0, 31.2, 0, 4.0, 5.6, 5.6, pk);
			h.ell(4.0, 31.2, 0, 4.0, 5.6, 5.6, pk);
			// вырезанное лицо светится изнутри: треугольные глаза, нос и зубастая улыбка
			P face = (x, y, z) -> Voxels.mix(0xffd24a, 0xfff2a8, Voxels.noise(x * 0.5f, y * 0.5f, 3.0f));
			for (int si = -1; si <= 1; si += 2) {
				final int s = si;
				h.paintIn(s * 3.2f - 2.4f, 31.0f, 4.0f, s * 3.2f + 2.4f, 36.0f, 8.0f,
						(x, y, z) -> z > 4.0f && y > 32.0f && y < 35.6f && Math.abs(x - s * 3.2f) < (35.6f - y) * 0.62f, face);
			}
			h.paintIn(-1.2, 29.6, 4, 1.2, 32.0, 8, (x, y, z) -> z > 4.0f && y > 30.0f && y < 31.8f && Math.abs(x) < (31.8f - y) * 0.7f + 0.2f, face);
			h.paintIn(-5.2, 26.0, 4, 5.2, 30.0, 8, (x, y, z) -> z > 3.6f && y > 26.8f && y < 29.4f + 0.9f * (float) Math.cos(x * 0.5f) - Math.abs(x) * 0.12f
					&& Math.abs(x) < 4.8f && !(((int) Math.floor(x + 20.0f)) % 3 == 0 && y > 28.0f), face);
			// чёрный стебель с листом
			h.tube(0, 36.5, 0, 1.3, 0.6, 40.0, -0.4, 1.0, tex(0x3f6b25, 0.2, 0.3f));
			h.tube(0.6, 40.0, -0.4, 1.0, 2.6, 41.8, -0.4, 0.5, tex(0x3f6b25, 0.2, 0.3f));
			h.ell(-1.6, 38.6, 0.4, 2.4, 0.4, 1.0, flat(0x4f8a2f));
		});
		m.halo(m.head, 0, 32, 6.2f, 9.0f, candle, 3.5f);
		m.halo(m.head, 0, 31, 0.0f, 7.5f, 0xff9020, 2.7f);

		m.rArm = jackArm(m, -1, bur, straw, patch);
		m.lArm = jackArm(m, 1, bur, straw, patch);
		m.rLeg = jackLeg(m, -1);
		m.lLeg = jackLeg(m, 1);
		m.emit(m.head, 0, 40, 0, 4, 12, candle, 0.8f, 6);
		m.rig = mm -> {
			float t = mm.time;
			crow.ry = (float) Math.sin(t * 0.9f) * 24.0f;
			crow.rx = (float) Math.max(0.0, Math.sin(t * 2.3f)) * 8.0f;
			mm.head.rz += (float) Math.sin(t * 1.0f) * 2.4f;
		};
		return m;
	}

	private static PetModel.Part jackArm(CharacterModel m, int s, P bur, int straw, int patch) {
		float x = s * 5.3f;
		return mk(m, s < 0 ? "rarm" : "larm", m.body, x, 22.6f, 0, x - 3, 6, -3, x + 3, 25, 3, a -> {
			a.tube(x, 22.4, 0, 1.9, x, 14.0, 0.1, 1.8, bur);
			a.tube(x, 14.0, 0.1, 1.5, x, 11.0, 0.2, 1.0, tex(0x6b4a24, 0.2, 0.2f));
			for (int c = -2; c <= 2; c++) a.tube(x + c * 0.5f, 11.0, 0.2, 0.35, x + c * 0.8f, 7.6 + (c & 1), 0.5, 0.05, flat(straw));
			a.paintIn(x - 3, 17, -3, x + 3, 20, 3, (xx, yy, zz) -> xx * s > x * s - 0.4f && zz > -0.5f, flat(patch));
		});
	}

	private static PetModel.Part jackLeg(CharacterModel m, int s) {
		float x = s * 2.2f;
		return mk(m, s < 0 ? "rleg" : "lleg", m.root, x, 12, 0, x - 3, 0, -3, x + 3, 13, 4.5f, l -> {
			l.tube(x, 12, 0, 2.5, x, 5, 0.1, 2.1, tex(0x4a2a58, 0.15, 0.25f));
			l.box(x - 2.2, 0, -2.4, x + 2.2, 4.6, 2.4, tex(0x2c1a14, 0.15, 0.2f));
			l.paintIn(x - 3, 6, -3, x + 3, 10, 3, (xx, yy, zz) -> zz > 1.2f && Math.abs(xx - x) < 1.4f && Math.abs(yy - 8.0f) < 1.4f, flat(0xc9a56a));
			for (int c = -1; c <= 1; c++) l.tube(x + c * 0.9f, 4.6, 1.8, 0.3, x + c * 1.1f, 3.4, 2.6, 0.05, flat(0xe8cf64));
		});
	}

	// ------------------------------------------------------------------------------------------------ Призрачный самурай Тень
	static CharacterModel samurai() {
		final int armor = 0x1d2340;
		final int armorL = 0x34406e;
		final int lace = 0xb3232e;
		final int gold = 0xe0b040;
		final int spirit = 0x6ad8ff;
		CharacterModel m = begin("Самурай Тень", 40);
		m.armAmp = 0.8f;
		m.legAmp = 0.75f;
		m.leanAmp = 1.4f;
		m.hoverBob = 0.5f;
		m.backExtra = 0.12f;
		m.headExtra = 0.1f;
		P ar = (x, y, z) -> {
			float g = Voxels.grain(x, y, z, 1.0f) - 0.5f;
			boolean plates = (((int) Math.floor(y * 0.7f)) & 1) == 0;
			return Voxels.lum(plates ? armorL : armor, 1.0f + g * 0.1f);
		};
		m.body = mk(m, "body", m.root, 0, 12, 0, -8, 5, -5, 8, 27, 5, b -> {
			b.ell(0, 19.2, 0, 4.9, 6.2, 3.1, ar);
			b.ell(0, 13.0, 0, 4.2, 3.4, 2.7, ar);
			// шнуровка кирасы и мон на груди
			b.paintIn(-5, 8, 2, 5, 26, 4, (x, y, z) -> z > 1.8f && (Math.abs(x) < 0.4f || Math.abs(Math.abs(x) - 2.4f) < 0.3f) && y > 12 && y < 24, flat(lace));
			b.paintEll(0, 21.5, 3.0, 1.2, 1.2, 0.6, flat(gold));
			// пояс-оби, катана в ножнах слева
			b.box(-4.9, 11.4, -3.3, 4.9, 13.2, 3.3, flat(lace));
			b.tube(5.0, 12.2, -1.0, 0.8, 7.2, 9.0, 5.0, 0.7, flat(0x14141c));
			b.box(5.4, 11.2, -1.8, 7.0, 13.2, -0.2, flat(gold));
			b.tube(4.6, 12.6, -2.4, 0.9, 4.2, 13.6, -4.4, 0.7, flat(0x2a1a14));
			// набедренные пластины
			for (int s = -1; s <= 1; s += 2) b.box(s * 3.2f - 1.4f, 7.2f, 2.0f, s * 3.2f + 1.4f, 11.2f, 3.0f, ar);
		});
		var cape = mk(m, "cape", m.body, 0, 24.5f, -3.5f, -6, 4, -10, 6, 26, -2, c -> {
			c.box(-4.2, 8.0, -5.0, 4.2, 24.6, -3.4, (x, y, z) -> {
				float edge = Math.abs(x) > 3.6f ? 0.8f : 1.0f;
				return Voxels.lum(Voxels.mix(0x2a1030, 0x4a2870, Voxels.noise(x * 0.3f, y * 0.3f, 1.0f)), edge);
			});
			c.carve(-6, 6, -8, 6, 10.5f, -2, (x, y, z) -> y < 10.0f + 2.0f * (float) Math.sin(x * 1.4f));
		});
		m.head = mk(m, "head", m.body, 0, 25, 0, -9, 24, -6, 9, 43, 6, h -> {
			h.ell(0, 29.0, 0, 3.9, 4.2, 3.8, tex(0x2a2f48, 0.1, 0.15f));
			// маска-менпо: красное демоническое лицо с клыками
			h.paintIn(-4, 26.0, 2.2, 4, 31.0, 5, (x, y, z) -> z > 1.8f, (x, y, z) -> {
				if (y < 28.0f && Math.abs(x) < 1.8f && ((int) Math.floor(x * 2.0f) & 1) == 0) return 0xf2ead0;
				return Voxels.lum(lace, 0.9f + (Voxels.grain(x, y, z, 1.0f) - 0.5f) * 0.2f);
			});
			for (int si = -1; si <= 1; si += 2) {
				final int s = si;
				h.paintIn(s * 2.0f - 1.3f, 29.4f, 2.4f, s * 2.0f + 1.3f, 30.6f, 5, (x, y, z) -> z > 2.0f && Math.abs(y - 30.0f) < 0.5f - Math.abs(x - s * 2.0f) * 0.1f, flat(spirit));
				h.tube(s * 2.0, 31.4, 3.2, 0.5, s * 3.4, 32.4, 3.0, 0.1, flat(0x1a0c10));
			}
			// кабуто: шлем с золотым полумесяцем-маэдатэ
			h.ell(0, 32.4, -0.2, 4.7, 2.4, 4.6, ar);
			h.ell(0, 31.2, -3.6, 5.5, 3.6, 1.6, ar);
			h.fill(-5.2, 32.4, 2.6, 5.2, 38.0, 4.4, (x, y, z) -> {
				float r = (float) Math.hypot(x, y - 32.4f);
				return r < 5.0f && r > 2.6f && y > 32.4f && z > 2.6f;
			}, flat(gold));
		});
		m.halo(m.head, -2.0f, 30.0f, 4.5f, 2.4f, spirit, 0.0f);
		m.halo(m.head, 2.0f, 30.0f, 4.5f, 2.4f, spirit, 0.0f);
		m.rArm = samuraiArm(m, -1, ar, lace, gold);
		m.lArm = samuraiArm(m, 1, ar, lace, gold);
		m.rLeg = samuraiLeg(m, -1);
		m.lLeg = samuraiLeg(m, 1);
		m.emit(m.root, 0, 3, 0, 8, 22, spirit, 0.8f, 9);
		m.rig = mm -> {
			float t = mm.time;
			float k = Math.min(1.0f, mm.limbSpeed);
			cape.rx = 5.0f + k * 36.0f + mm.air * 20.0f + (float) Math.sin(t * 2.2f) * 5.0f;
			cape.ry = (float) Math.sin(t * 1.6f) * 4.0f;
		};
		return m;
	}

	private static PetModel.Part samuraiArm(CharacterModel m, int s, P ar, int lace, int gold) {
		float x = s * 6.2f;
		return mk(m, s < 0 ? "rarm" : "larm", m.body, x, 23.6f, 0, x - 4, 7, -4, x + 4, 28, 4, a -> {
			// наплечник сод: слои пластин
			for (int i = 0; i < 3; i++) a.box(x - 3.2 + i * 0.0, 25.6 - i * 1.6, -3.2, x + 3.2, 27.0 - i * 1.6, 3.2, (xx, yy, zz) -> Math.abs(yy - 25.6f) < 0.3f ? lace : Voxels.lum(0x34406e, 1.0f));
			a.tube(x, 22.2, 0, 1.8, x, 15.0, 0.1, 1.6, ar);
			a.tube(x, 15.0, 0.1, 1.9, x, 10.4, 0.4, 1.7, tex(0x16182a, 0.1, 0.1f));
			a.paintIn(x - 3, 14.6, -3, x + 3, 15.6, 3, (xx, yy, zz) -> true, flat(gold));
			a.ell(x, 8.8, 0.6, 1.6, 1.8, 1.6, tex(0x16182a, 0.1, 0.1f));
		});
	}

	private static PetModel.Part samuraiLeg(CharacterModel m, int s) {
		float x = s * 2.6f;
		return mk(m, s < 0 ? "rleg" : "lleg", m.root, x, 12, 0, x - 4, 0, -3.5f, x + 4, 13, 4.5f, l -> {
			l.tube(x, 12, 0, 3.4, x, 5.0, 0.0, 3.0, tex(0x161a30, 0.1, 0.2f));
			l.box(x - 2.4, 0, -2.4, x + 2.4, 4.6, 2.4, tex(0x161a30, 0.1, 0.2f));
			l.box(x - 2.6, 0, -2.4, x + 2.6, 2.0, 4.4, tex(0x2a1a14, 0.15, 0.2f));
			l.paintIn(x - 4, 4.0, -4, x + 4, 5.0, 4, (xx, yy, zz) -> true, flat(0xb3232e));
		});
	}

	// ------------------------------------------------------------------------------------------------ Ведьма Луна
	static CharacterModel witch() {
		final int purple = 0x5a2a8a;
		final int purpleD = 0x3b1b5e;
		final int skin = 0xe9cdb8;
		final int hair = 0x1c8a8a;
		final int gold = 0xf0c850;
		CharacterModel m = begin("Ведьма Луна", 40);
		m.armAmp = 1.0f;
		m.legAmp = 0.8f;
		m.idleAmp = 1.2f;
		m.headExtra = 0.55f;
		m.backExtra = 0.16f;
		P dress = (x, y, z) -> {
			float g = Voxels.grain(x, y, z, 1.0f) - 0.5f;
			float n = Voxels.noise(x * 0.3f, y * 0.3f, z * 0.3f);
			boolean star = Voxels.grain(x * 2.0f, y * 2.0f, z * 2.0f, 2.0f) > 0.93f;
			return star ? gold : Voxels.lum(Voxels.mix(purpleD, purple, n), 1.0f + g * 0.1f);
		};
		m.body = mk(m, "body", m.root, 0, 12, 0, -7, 6, -6, 7, 26, 5, b -> {
			b.ell(0, 19.0, 0, 3.8, 5.8, 2.4, dress);
			b.ell(0, 14.0, 0, 3.4, 3.2, 2.2, dress);
			b.ell(0, 25.0, 0, 4.4, 1.1, 3.2, tex(0xf2eadc, 0.1, 0.1f));
			b.box(-3.6, 12.2, -2.6, 3.6, 13.4, 2.6, flat(0x2a1640));
			b.box(-0.9, 11.9, 2.4, 0.9, 13.7, 2.9, flat(gold));
			// кулон-полумесяц и зелёный флакон
			b.ell(0, 22.4, 2.3, 1.1, 1.1, 0.5, flat(0xfff2a0));
			b.tube(3.8, 11.4, 1.5, 0.9, 3.8, 13.4, 1.5, 0.9, (x, y, z) -> y > 12.7f ? 0x7a5a2a : 0x6dff8a);
			// метла за спиной
			b.tube(-2.0, 6.0, -4.2, 0.55, 2.4, 29.0, -4.6, 0.55, flat(0x6b4a24));
			b.tube(-2.4, 4.2, -4.2, 1.0, -2.0, 7.0, -4.2, 2.2, (x, y, z) -> Voxels.lum(0xc9a050, 0.9f + (Voxels.grain(x, y, z, 1.0f) - 0.5f) * 0.4f));
		});
		m.halo(m.body, 0, 22.4f, 2.9f, 3.2f, 0xfff2a0, 1.2f);
		var skirt = mk(m, "skirt", m.body, 0, 13.5f, 0, -8, 3, -8, 8, 14, 8, s -> {
			s.fill(-7.4, 4.0, -7.4, 7.4, 13.6, 7.4, (x, y, z) -> {
				float r = (float) Math.hypot(x, z);
				float t = (13.6f - y) / 9.6f;
				float rr = 3.6f + t * 3.8f + 0.6f * (float) Math.sin(Math.atan2(z, x) * 7.0f) * t;
				return r < rr && r > rr - 1.5f || y > 12.4f && r < 3.8f;
			}, dress);
			s.paintIn(-8, 3.5, -8, 8, 5.6, 8, (x, y, z) -> y < 5.2f, flat(gold));
		});
		m.head = mk(m, "head", m.body, 0, 25, 0, -10, 24, -9, 10, 52, 9, h -> {
			h.ell(0, 29.0, 0, 3.8, 4.0, 3.6, flat(skin));
			h.ell(0, 29.6, -1.0, 4.3, 4.3, 4.2, tex(hair, 0.2, 0.2f));
			h.ell(0, 29.0, 2.6, 3.4, 3.8, 1.6, flat(skin));
			for (int si = -1; si <= 1; si += 2) {
				final int s = si;
				h.paintEll(s * 1.7, 29.6, 3.6, 1.0, 1.15, 0.5, (x, y, z) -> Math.abs(x - s * 1.7f) < 0.28f ? 0x101010 : 0xa8ff5a);
				h.paintEll(s * 2.9, 27.7, 3.2, 0.9, 0.5, 0.4, flat(0xf2a0a8));
			}
			h.paintIn(-1, 26.6, 3, 1, 27.2, 5, (x, y, z) -> z > 3.0f, flat(0xb04060));
			h.dot(0, 28.2, 4.3, 0xd9a890);
			// шляпа: широкие поля, высокий изогнутый конус
			h.ell(0, 32.8, 0, 8.6, 0.9, 8.6, flat(purpleD));
			h.tube(0, 33.0, 0, 5.2, 0.4, 38.4, -0.4, 3.6, dress);
			h.tube(0.4, 38.4, -0.4, 3.6, 2.6, 43.8, -1.8, 2.2, dress);
			h.tube(2.6, 43.8, -1.8, 2.2, 5.0, 47.4, -3.6, 0.2, dress);
			h.paintIn(-6, 33.2, -6, 6, 36.0, 6, (x, y, z) -> y < 35.4f, flat(0x2a1640));
			h.box(-1.5, 33.4, 4.5, 1.5, 35.4, 5.4, flat(gold));
			h.ell(5.0, 47.8, -3.6, 1.0, 1.0, 1.0, flat(0xfff2a0));
		});
		var hairBack = mk(m, "hairback", m.head, 0, 30.5f, -3.5f, -5, 10, -9, 5, 32, -1, hb -> {
			hb.ell(0, 25.0, -4.4, 3.8, 6.8, 1.8, tex(hair, 0.2, 0.2f));
			hb.ell(0, 20.5, -4.0, 2.8, 3.0, 1.5, tex(hair, 0.2, 0.2f));
			hb.paintIn(-4, 15, -6, 4, 32, 0, (x, y, z) -> Math.abs(x - 1.0f) < 0.6f, flat(0xf2eadc));
		});
		m.halo(m.head, 5.0f, 47.8f, -3.6f, 3.0f, 0xfff2a0, 1.8f);
		m.rArm = witchArm(m, -1, dress, skin);
		m.lArm = witchArm(m, 1, dress, skin);
		m.rLeg = witchLeg(m, -1);
		m.lLeg = witchLeg(m, 1);
		m.emit(m.body, 0, 12, 4, 6, 10, 0x7dffa0, 0.7f, 5);
		m.rig = mm -> {
			float t = mm.time;
			float k = Math.min(1.0f, mm.limbSpeed);
			skirt.rx = (float) Math.cos(mm.limbPos * 0.6662f) * 12.0f * k + (float) Math.sin(t * 1.5f) * 1.5f;
			skirt.rz = (float) Math.sin(t * 1.3f) * 2.0f;
			hairBack.rx = 4.0f + k * 22.0f + mm.air * 18.0f + (float) Math.sin(t * 2.0f) * 3.0f;
			hairBack.ry = (float) Math.sin(t * 1.4f) * 5.0f;
		};
		return m;
	}

	private static PetModel.Part witchArm(CharacterModel m, int s, P dress, int skin) {
		float x = s * 4.9f;
		return mk(m, s < 0 ? "rarm" : "larm", m.body, x, 22.8f, 0, x - 3.5f, 8, -3, x + 3.5f, 25, 3, a -> {
			a.tube(x, 22.6, 0, 1.6, x, 15.5, 0.1, 1.5, dress);
			a.tube(x, 15.5, 0.1, 2.3, x, 11.5, 0.3, 2.6, dress);
			a.tube(x, 11.5, 0.3, 1.1, x, 9.0, 0.5, 1.0, flat(skin));
			a.ell(x, 8.0, 0.6, 1.3, 1.4, 1.3, flat(skin));
		});
	}

	private static PetModel.Part witchLeg(CharacterModel m, int s) {
		float x = s * 1.9f;
		return mk(m, s < 0 ? "rleg" : "lleg", m.root, x, 12, 0, x - 2.5f, 0, -2.5f, x + 2.5f, 13, 4.5f, l -> {
			l.tube(x, 12, 0, 1.5, x, 4, 0.0, 1.4, (xx, yy, zz) -> ((int) Math.floor(yy * 0.8f) & 1) == 0 ? 0x2a1640 : 0xb03a8a);
			l.box(x - 2.0, 0, -1.8, x + 2.0, 3.6, 2.0, tex(0x1a0f26, 0.1, 0.15f));
			l.tube(x, 1.2, 2.0, 1.2, x, 2.2, 4.6, 0.3, tex(0x1a0f26, 0.1, 0.15f));
		});
	}

	// ------------------------------------------------------------------------------------------------ Панда Бамбук
	static CharacterModel panda() {
		final int white = 0xf6f4ee;
		final int black = 0x1b1b20;
		final int red = 0xc2343a;
		final int gold = 0xe8c050;
		final int bamboo = 0x6bb04a;
		CharacterModel m = begin("Панда Бамбук", 34);
		m.armAmp = 0.8f;
		m.legAmp = 0.75f;
		m.idleAmp = 1.3f;
		m.leanAmp = 0.5f;
		m.backExtra = 0.15f;
		m.headExtra = -0.08f;
		m.shoulderExtra = -0.09f;
		P fur = (x, y, z) -> {
			float g = Voxels.grain(x, y, z, 0.9f) - 0.5f;
			return Voxels.lum(white, 0.97f + g * 0.1f);
		};
		P blk = (x, y, z) -> Voxels.lum(black, 1.0f + (Voxels.grain(x, y, z, 0.9f) - 0.5f) * 0.3f);
		m.body = mk(m, "body", m.root, 0, 11, 0, -8, 3, -7, 8, 25, 6, b -> {
			b.ell(0, 14.8, 0, 6.9, 7.2, 5.2, fur);
			// красный пояс монаха с золотым узлом
			b.paintIn(-8, 11.0, -6, 8, 13.4, 6, (x, y, z) -> true, tex(red, 0.1, 0.2f));
			b.ell(0, 12.2, 5.3, 1.6, 1.6, 0.7, flat(gold));
			b.paintIn(-8, 14, -6, 8, 22, 6, (x, y, z) -> Math.abs(x) > 4.6f && y > 14.6f && z > 0.0f && y < 22.0f, blk);
			// посох из бамбука за спиной
			for (int i = 0; i < 4; i++) {
				double y0 = 4.0 + i * 9.0;
				b.tube(-3.0 + i * 0.3, y0, -5.8, 0.9, -3.0 + i * 0.3 + 0.3, y0 + 8.6, -5.8, 0.9, flat(i % 2 == 0 ? bamboo : Voxels.lum(bamboo, 0.85f)));
				b.ell(-3.0 + (i + 1) * 0.3, y0 + 8.9, -5.8, 1.15, 0.35, 1.15, flat(0x4f8a3a));
			}
			b.ell(-1.4, 38.5, -5.8, 2.2, 0.5, 0.9, flat(0x5cc04a));
		});
		m.head = mk(m, "head", m.body, 0, 22.5f, 0, -9, 20, -7, 9, 36, 8, h -> {
			h.ell(0, 27.2, 0, 6.2, 5.1, 5.5, fur);
			h.ell(0, 25.0, 4.6, 2.8, 2.0, 2.4, fur);
			h.ell(0, 26.0, 6.6, 1.0, 0.8, 0.8, flat(black));
			for (int si = -1; si <= 1; si += 2) {
				final int s = si;
				h.ell(s * 4.4, 31.6, -0.4, 2.3, 2.3, 1.6, blk);
				// чёрные пятна вокруг глаз, наклонённые, с белыми зрачками
				h.paintIn(s * 3.0f - 2.2f, 24.4f, 3.0f, s * 3.0f + 2.2f, 29.8f, 6.0f, (x, y, z) -> {
					float ex = (x - s * 3.0f) / 2.0f;
					float ey = (y - 27.0f + (x - s * 3.0f) * s * 0.55f) / 1.5f;
					return ex * ex + ey * ey < 1.0f && z > 3.0f;
				}, blk);
				h.paintEll(s * 3.0, 27.4, 5.0, 0.5, 0.55, 0.3, flat(0xffffff));
				h.paintEll(s * 4.9, 24.6, 4.0, 0.9, 0.55, 0.4, flat(0xf2a0a0));
			}
			h.paintIn(-1.2, 24.0, 5, 1.2, 24.8, 8, (x, y, z) -> z > 5.0f && Math.abs(x) > 0.5f, flat(0x2a1a1a));
			// монашеская повязка на лбу
			h.paintIn(-7, 29.8, -6, 7, 31.2, 6, (x, y, z) -> true, flat(red));
			h.box(4.6, 28.6, -2.2, 5.4, 31.6, 2.2, flat(red));
		});
		var tie = mk(m, "tie", m.head, 5.0f, 30.4f, -2.0f, 3, 20, -9, 9, 34, -1, t -> t.box(4.6, 24.6, -3.6, 5.4, 30.6, -2.4, flat(red)));
		m.rArm = pandaArm(m, -1, blk);
		m.lArm = pandaArm(m, 1, blk);
		m.rLeg = pandaLeg(m, -1, blk);
		m.lLeg = pandaLeg(m, 1, blk);
		m.emit(m.head, 0, 36, 0, 8, 9, 0x9cff8a, 0.7f, 4);
		m.rig = mm -> {
			float t = mm.time;
			float k = Math.min(1.0f, mm.limbSpeed);
			mm.body.rz += (float) Math.sin(mm.limbPos * 0.6662f) * 4.5f * k;
			tie.rx = 6.0f + k * 30.0f + (float) Math.sin(t * 3.0f) * 5.0f;
			tie.ry = (float) Math.sin(t * 2.0f) * 8.0f;
			mm.head.rz += (float) Math.sin(t * 0.9f) * 2.0f;
		};
		return m;
	}

	private static PetModel.Part pandaArm(CharacterModel m, int s, P blk) {
		float x = s * 7.0f;
		return mk(m, s < 0 ? "rarm" : "larm", m.body, x, 20.6f, 0, x - 4, 7, -4, x + 4, 24, 4, a -> {
			a.tube(x, 20.4, 0, 2.7, x + s * 0.4f, 14.5, 0.4, 2.5, blk);
			a.ell(x + s * 0.5f, 12.4, 0.8, 2.7, 2.6, 2.6, blk);
			a.ell(x + s * 0.5f, 10.6, 1.6, 1.6, 0.7, 1.2, flat(0x3a3a44));
		});
	}

	private static PetModel.Part pandaLeg(CharacterModel m, int s, P blk) {
		float x = s * 3.4f;
		return mk(m, s < 0 ? "rleg" : "lleg", m.root, x, 11, 0, x - 4, 0, -4, x + 4, 12, 5.5f, l -> {
			l.tube(x, 11, 0, 3.4, x, 4, 0.2, 3.0, blk);
			l.ell(x, 2.2, 1.2, 3.2, 2.4, 3.6, blk);
			l.ell(x, 1.4, 3.8, 1.8, 0.7, 1.4, flat(0x3a3a44));
		});
	}
}
