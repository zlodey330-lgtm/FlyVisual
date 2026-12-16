package com.flyvisual.util;

import static com.flyvisual.util.CharacterKit.*;

/** Персонажи: Демон Аншела, Лисица Нова, Робот Гайка, Капитан Кость. Все придуманы с нуля. */
final class CharactersA {
	private CharactersA() {
	}

	static CharacterModel begin(String name, float height) {
		CharacterModel m = new CharacterModel();
		m.name = name;
		m.heightPx = height;
		m.root = node(m, "root", null, 0, 14, 0);
		return m;
	}

	// ------------------------------------------------------------------------------------------------ Демон Аншела
	static CharacterModel demon() {
		final int skin = 0x8e1b24;
		final int dark = 0x4a0d14;
		final int bone = 0xd9cdb4;
		final int ember = 0xff7a1e;
		final int gold = 0xe0b040;
		CharacterModel m = begin("Демон Аншела", 40);
		m.armAmp = 0.9f;
		m.legAmp = 0.92f;
		m.backExtra = 0.12f;
		m.headExtra = 0.06f;

		m.body = mk(m, "body", m.root, 0, 12, 0, -7, 5, -5, 7, 27, 4, b -> {
			b.ell(0, 19.6, 0, 4.7, 6.2, 2.8, tex(skin, 0.14, 0.3f));
			b.ell(0, 14.4, 0, 3.7, 3.3, 2.4, tex(skin, 0.14, 0.3f));
			b.ell(0, 11.8, 0, 3.9, 2.3, 2.5, tex(dark, 0.1, 0.2f));
			// мышцы груди и пресса
			b.paintIn(-5, 12, 1.2, 5, 25, 3.2, (x, y, z) -> z > 1.0f && (Math.abs(x) < 0.45f && y < 18.5f || segDist(Math.abs(x), y, 0.4f, 20.6f, 3.6f, 18.0f) < 0.5f),
					(x, y, z) -> Voxels.lum(skin, 0.62f));
			// трещины с жаром
			b.paintIn(-5, 8, 1, 5, 26, 3.4, (x, y, z) -> z > 0.8f && Math.abs(Voxels.noise(x * 0.42f + 3, y * 0.42f, 2.0f) - 0.5f) < 0.04f,
					(x, y, z) -> Voxels.mix(ember, 0xffd04a, Voxels.noise(x, y, 1.0f)));
			// пояс с черепом
			b.paintIn(-5, 10.9, -3, 5, 12.7, 3.4, (x, y, z) -> true, tex(gold, 0.16, 0.2f));
			b.box(-1.4, 10.4, 2.4, 1.4, 12.9, 3.1, flat(bone));
			// лохмотья набедренной повязки спереди и сзади
			b.box(-3.6, 6.3, 2.2, 3.6, 10.9, 2.9, tex(dark, 0.18, 0.3f));
			b.box(-3.6, 6.3, -2.9, 3.6, 10.9, -2.2, tex(dark, 0.18, 0.3f));
			b.carve(-4, 5, -4, 4, 9.5, 4, (x, y, z) -> y < 8.4f + 1.5f * (float) Math.sin(x * 1.9f + 1.0f) && Math.abs(z) > 2.0f);
			// гребень шипов на спине
			for (int i = 0; i < 4; i++) {
				float y = 23.0f - i * 2.8f;
				b.tube(0, y, -2.5, 1.0, 0, y + 0.8f, -4.3 - (i == 1 ? 0.3f : 0), 0.1, flat(bone));
			}
		});

		m.head = mk(m, "head", m.body, 0, 25, 0, -9, 24, -6, 9, 43, 5, h -> {
			P hs = tex(skin, 0.12, 0.25f);
			h.ell(0, 28.9, 0.2, 3.9, 4.4, 3.8, hs);
			h.ell(0, 26.3, 1.6, 2.6, 1.9, 2.5, hs);
			h.box(-3.7, 30.2, 3.0, 3.7, 31.1, 3.9, flat(Voxels.lum(skin, 0.55f)));
			for (int si = -1; si <= 1; si += 2) {
				final int s = si;
				// глаза: жёлтое свечение со зрачком-щелью
				h.paintEll(s * 1.9, 29.5, 3.5, 1.15, 0.7, 0.9, (x, y, z) -> Math.abs(x - s * 1.9f) < 0.22f ? 0x2a0508 : 0xffe45a);
				// клыки
				h.tube(s * 1.2, 26.9, 3.5, 0.4, s * 1.2, 25.4, 3.8, 0.0, flat(bone));
				// уши
				h.tube(s * 3.7, 29.2, 0.0, 0.9, s * 6.6, 30.9, -0.9, 0.1, tex(skin));
				// рога: изгиб назад и вверх, кольцами
				P horn = (x, y, z) -> ((int) Math.floor(y * 0.7f) & 1) == 0 ? bone : Voxels.lum(bone, 0.7f);
				h.tube(s * 2.6, 31.0, 0.6, 1.4, s * 4.3, 34.0, -0.6, 1.0, horn);
				h.tube(s * 4.3, 34.0, -0.6, 1.0, s * 4.7, 37.4, -2.2, 0.6, horn);
				h.tube(s * 4.7, 37.4, -2.2, 0.6, s * 3.6, 40.0, -3.8, 0.15, horn);
				h.dot(s * 0.5f, 28.0f, 3.9f, 0x20060a);
			}
			h.paintIn(-3, 26.2, 3.2, 3, 27.0, 5, (x, y, z) -> z > 3.0f && Math.abs(x) < 2.2f, flat(0x2a0508));
			// пламенные волосы
			for (int i = -1; i <= 1; i++) {
				h.tube(i * 1.6, 32.3, -0.8, 1.1, i * 2.0, 35.5, -3.2 - Math.abs(i) * -0.6f, 0.2, grad(dark, 0xff6a1a, 33, 36.5f, 0.1f));
			}
		});
		m.halo(m.head, -1.9f, 29.5f, 3.8f, 2.6f, 0xffd24a, 0.0f);
		m.halo(m.head, 1.9f, 29.5f, 3.8f, 2.6f, 0xffd24a, 0.0f);
		m.halo(m.body, 0, 17.5f, 3.2f, 4.5f, ember, 1.4f);

		m.rArm = demonArm(m, -1, skin, dark, bone, gold);
		m.lArm = demonArm(m, 1, skin, dark, bone, gold);
		m.rLeg = demonLeg(m, -1, skin, dark);
		m.lLeg = demonLeg(m, 1, skin, dark);

		// хвост из трёх звеньев с наконечником-стрелой
		var t1 = mk(m, "tail1", m.body, 0, 11.5, -2.4, -2, 7, -9, 2, 13, -1, t -> t.tube(0, 11.3, -2.4, 1.4, 0, 9.4, -6.6, 1.1, tex(skin)));
		var t2 = mk(m, "tail2", t1, 0, 9.4, -6.6, -2, 7, -13, 2, 13, -5, t -> t.tube(0, 9.4, -6.6, 1.1, 0, 10.2, -11.2, 0.8, tex(skin)));
		var t3 = mk(m, "tail3", t2, 0, 10.2, -11.2, -3, 6, -19, 3, 16, -10, t -> {
			t.tube(0, 10.2, -11.2, 0.8, 0, 11.4, -14.2, 0.6, tex(dark));
			t.fill(-1, 8.0, -19, 1, 15.0, -13.2, (x, y, z) -> Math.abs(x) < 0.7f && Math.abs(y - 11.6f) < (z + 19.0f) * 0.62f && z < -13.2f, tex(0xc8283a, 0.1, 0.2f));
		});
		t3.glow = 0.0f;
		m.halo(t3, 0, 11.6f, -16.5f, 3.0f, ember, 1.1f);

		// крылья летучей мыши
		float[] mem = {0, 0, 7, 6, 15, 9.5f, 20, 3, 19, -4, 12, -6.5f, 5, -4};
		var rw = demonWing(m, -1, mem, dark, skin);
		var lw = demonWing(m, 1, mem, dark, skin);

		m.emit(m.body, 0, 20, -3, 9, 16, ember, 1.1f, 8);
		m.rig = mm -> {
			float t = mm.time;
			float k = Math.min(1.0f, mm.limbSpeed);
			float f = 14.0f + 9.0f * (float) Math.sin(t * 1.5f) + mm.air * 36.0f * (0.6f + 0.4f * (float) Math.sin(t * 9.0f)) + k * 10.0f;
			lw.rz = f;
			rw.rz = -f;
			lw.ry = -20.0f + 6.0f * (float) Math.sin(t * 1.5f + 0.4f);
			rw.ry = 20.0f - 6.0f * (float) Math.sin(t * 1.5f + 0.4f);
			float sw = (float) Math.sin(t * 1.7f);
			t1.ry = sw * 9.0f;
			t2.ry = (float) Math.sin(t * 1.7f - 0.9f) * 15.0f;
			t3.ry = (float) Math.sin(t * 1.7f - 1.8f) * 22.0f;
			t1.rx = -6.0f - k * 14.0f - mm.air * 8.0f;
			t2.rx = -4.0f - k * 10.0f;
			t3.rx = -3.0f - k * 8.0f;
		};
		return m;
	}

	private static PetModel.Part demonWing(CharacterModel m, int s, float[] mem, int dark, int skin) {
		final float ox = s * 2.6f;
		final float oy = 21.5f;
		final float oz = -2.7f;
		return mk(m, s < 0 ? "rwing" : "lwing", m.body, ox, oy, oz, Math.min(ox, ox + s * 21), 13, -9, Math.max(ox, ox + s * 21), 33, 2, w -> {
			P bonec = tex(0x2b0a10, 0.1, 0.2f);
			w.tube(ox, oy, oz, 1.0, ox + s * 7, oy + 6, oz - 1.0f, 0.9, bonec);
			w.tube(ox + s * 7, oy + 6, oz - 1.0f, 0.9, ox + s * 15, oy + 9.5f, oz - 1.5f, 0.6, bonec);
			float[][] tips = {{20, 3}, {19, -4}, {12, -6.5f}};
			for (float[] t : tips) {
				w.tube(ox + s * 15, oy + 9.5f, oz - 1.5f, 0.45, ox + s * t[0], oy + t[1], oz - 2.0f, 0.2, bonec);
			}
			final float[] poly = new float[mem.length];
			for (int i = 0; i < mem.length; i += 2) {
				poly[i] = ox + s * mem[i];
				poly[i + 1] = oy + mem[i + 1];
			}
			w.fill(Math.min(poly[0], poly[4]) - 22, oy - 8, oz - 3, Math.max(poly[0], poly[4]) + 22, oy + 12, oz + 0.5f,
					(x, y, z) -> Math.abs(z - (oz - 1.6f)) < 0.55f && inPoly(x, y, poly) && (x - ox) * s > 0.5f,
					(x, y, z) -> Voxels.mix(0x6a1020, 0xb02a3a, Voxels.noise(x * 0.4f, y * 0.4f, 0.0f)));
		});
	}

	private static PetModel.Part demonArm(CharacterModel m, int s, int skin, int dark, int bone, int gold) {
		float x = s * 5.9f;
		return mk(m, s < 0 ? "rarm" : "larm", m.body, x, 22.6f, 0, Math.min(x - 4, x + 4), 4, -4, Math.max(x - 4, x + 4) + (s > 0 ? 2.5f : 0), 29, 4, a -> {
			a.tube(x, 22.4, 0, 2.1, x + s * 0.3f, 16.5, 0.2, 1.7, tex(skin, 0.14, 0.3f));
			a.tube(x + s * 0.3f, 16.5, 0.2, 1.7, x + s * 0.4f, 10.2, 0.6, 1.3, tex(skin, 0.14, 0.3f));
			a.paintIn(x - 3, 11.2, -3, x + 3, 14.2, 3, (xx, yy, zz) -> true, tex(gold, 0.16, 0.2f));
			a.ell(x + s * 0.4f, 8.7, 0.8, 1.7, 1.9, 1.6, tex(dark));
			for (int c = -1; c <= 1; c++) {
				a.tube(x + s * 0.4f + c * 0.9f, 7.6, 1.2, 0.45, x + s * 0.4f + c * 0.9f, 5.4, 2.0, 0.0, flat(bone));
			}
			// наплечник с шипом
			a.ell(x + s * 0.2f, 24.4, 0, 3.1, 1.9, 3.0, tex(dark, 0.12, 0.2f));
			a.paintIn(x - 4, 23, -4, x + 4, 26, 4, (xx, yy, zz) -> Math.abs(yy - 23.2f) < 0.5f, flat(gold));
			a.tube(x + s * 0.6f, 25.2, 0, 1.3, x + s * 2.2f, 29.0, -0.6, 0.0, flat(bone));
		});
	}

	private static PetModel.Part demonLeg(CharacterModel m, int s, int skin, int dark) {
		float x = s * 2.4f;
		return mk(m, s < 0 ? "rleg" : "lleg", m.root, x, 12, 0, x - 3.5f, 0, -3, x + 3.5f, 13, 3.4f, l -> {
			l.tube(x, 12, 0, 2.7, x, 6.6, 0.8, 2.1, tex(skin, 0.14, 0.3f));
			l.tube(x, 6.6, 0.8, 2.1, x, 2.6, -0.3, 1.4, tex(skin, 0.14, 0.3f));
			l.box(x - 1.7, 0, -1.7, x + 1.7, 2.3, 2.4, tex(dark));
			l.carve(x - 0.15, 0, 0, x + 0.15, 2.4, 3, (xx, yy, zz) -> zz > 0.8f);
		});
	}

	// ------------------------------------------------------------------------------------------------ Лисица Нова
	static CharacterModel fox() {
		final int fur = 0xe8761c;
		final int cream = 0xfdf1dd;
		final int black = 0x1d1613;
		final int cyan = 0x35e6ff;
		final int teal = 0x16a6a0;
		CharacterModel m = begin("Лисица Нова", 36);
		m.armAmp = 1.1f;
		m.legAmp = 1.05f;
		m.backExtra = 0.05f;

		m.body = mk(m, "body", m.root, 0, 12, 0, -6, 6, -4, 6, 26, 4, b -> {
			b.ell(0, 18.8, 0, 4.0, 5.9, 2.7, tex(fur, 0.18, 0.2f));
			b.ell(0, 13.4, 0, 3.7, 3.2, 2.4, tex(fur, 0.18, 0.2f));
			b.ell(0, 11.6, 0, 3.8, 2.0, 2.5, tex(black, 0.1, 0.1f));
			b.paintIn(-5, 8, 1.2, 5, 24, 4, (x, y, z) -> z > 1.0f && x * x * 0.8f + (y - 17.0f) * (y - 17.0f) * 0.045f < 4.2f, tex(cream, 0.12, 0.12f));
			// шарф бирюзовый
			b.ell(0, 23.7, 0, 4.4, 1.5, 3.3, tex(teal, 0.1, 0.25f));
			// неоновые линии на боках и сердечник на груди
			b.paintIn(-5, 8, -3, 5, 24, 3, (x, y, z) -> Math.abs(Math.abs(x) - 3.7f) < 0.35f && y > 9 && y < 20, flat(cyan));
			b.paintEll(0, 17.2, 2.7, 0.9, 0.9, 0.5, flat(cyan));
		});
		m.halo(m.body, 0, 17.2f, 3.2f, 2.5f, cyan, 1.6f);

		m.head = mk(m, "head", m.body, 0, 24.5f, 0, -7, 24, -5, 7, 42, 9, h -> {
			P fp = tex(fur, 0.2, 0.2f);
			h.ell(0, 28.6, 0, 4.3, 3.8, 3.7, fp);
			h.ell(0, 27.2, 4.0, 2.0, 1.6, 2.6, (x, y, z) -> y < 27.4f ? cream : fur);
			h.ell(0, 27.9, 6.1, 0.8, 0.65, 0.6, flat(black));
			for (int s = -1; s <= 1; s += 2) {
				h.ell(s * 3.6, 27.0, 0.9, 1.9, 1.8, 2.1, tex(cream, 0.2, 0.1f));
				// уши: высокие, с тёмной вставкой и чёрным кончиком
				h.tube(s * 2.5, 31.0, -0.4, 2.0, s * 3.9, 37.8, -0.9, 0.1,
						(x, y, z) -> y > 35.6f ? black : (z > -0.8f && y < 35.0f ? 0xd7a0a0 : fur));
				h.paintIn(s * 3.4f - 1.2f, 28, 2.8, s * 3.4f + 1.2f, 29.8, 4.6, (x, y, z) -> true, flat(0x0b0b14));
				h.dot(s * 0.7f, 26.2f, 5.9f, 0x201010);
			}
			// визор с бирюзовым стеклом
			h.box(-4.1, 28.4, 3.0, 4.1, 30.2, 4.5, (x, y, z) -> (Math.abs(x) > 3.6f || y < 28.7f || y > 29.9f) ? 0x1a2230 : cyan);
			h.paintIn(-4.2, 26, 5.2, 4.2, 27, 7.5, (x, y, z) -> z > 5.0f && Math.abs(x) < 1.2f && y < 26.6f, flat(0x2a1a14));
		});
		m.halo(m.head, -2.0f, 29.3f, 4.7f, 3.0f, cyan, 0.0f);
		m.halo(m.head, 2.0f, 29.3f, 4.7f, 3.0f, cyan, 0.0f);

		m.rArm = foxArm(m, -1, fur, black, cyan);
		m.lArm = foxArm(m, 1, fur, black, cyan);
		m.rLeg = foxLeg(m, -1, fur, black);
		m.lLeg = foxLeg(m, 1, fur, black);

		// пушистый хвост из трёх звеньев, кончик белый
		P tf = tex(fur, 0.3, 0.18f);
		var t1 = mk(m, "tail1", m.body, 0, 11.5f, -2.2f, -4, 6, -10, 4, 17, 0, t -> t.tube(0, 11.8, -2.4, 2.0, 0, 12.4, -6.6, 2.9, tf));
		var t2 = mk(m, "tail2", t1, 0, 12.4f, -6.6f, -5, 7, -14, 5, 19, -4, t -> t.tube(0, 12.4, -6.6, 2.9, 0, 13.6, -11.2, 3.2, tf));
		var t3 = mk(m, "tail3", t2, 0, 13.6f, -11.2f, -5, 8, -18, 5, 21, -8, t -> t.tube(0, 13.6, -11.2, 3.2, 0, 15.0, -15.0, 0.9,
				(x, y, z) -> z < -13.2f ? Voxels.lum(cream, 0.97f + (Voxels.grain(x, y, z, 1.0f) - 0.5f) * 0.12f) : Voxels.lum(fur, 1.0f + (Voxels.grain(x, y, z, 1.0f) - 0.5f) * 0.3f)));
		// шарф: свободный хвост за спиной
		var sc1 = mk(m, "scarf1", m.body, 0, 23, -3, -2.5f, 14, -8, 2.5f, 25, -2, s -> s.box(-1.9, 18.5, -4.6, 1.9, 24.0, -2.8, tex(teal, 0.1, 0.25f)));
		var sc2 = mk(m, "scarf2", sc1, 0, 18.5f, -3.6f, -2.5f, 8, -8, 2.5f, 20, -2, s -> s.box(-1.9, 12.5, -4.6, 1.9, 18.5, -3.2, (x, y, z) -> y < 14.0f && ((int) Math.floor(x + 10) & 1) == 0 ? 0x0f7a76 : teal));
		m.emit(m.body, 0, 14, -3, 6, 8, cyan, 0.7f, 5);
		m.rig = mm -> {
			float t = mm.time;
			float k = Math.min(1.0f, mm.limbSpeed);
			t1.ry = (float) Math.sin(t * 1.8f) * 12.0f;
			t2.ry = (float) Math.sin(t * 1.8f - 0.8f) * 16.0f;
			t3.ry = (float) Math.sin(t * 1.8f - 1.6f) * 20.0f;
			t1.rx = -12.0f - k * 22.0f - mm.air * 10.0f;
			t2.rx = -6.0f - k * 12.0f;
			t3.rx = -4.0f - k * 8.0f;
			sc1.rx = 8.0f + k * 38.0f + mm.air * 20.0f + (float) Math.sin(t * 3.0f) * 4.0f;
			sc2.rx = 6.0f + k * 22.0f + (float) Math.sin(t * 3.4f + 1.0f) * 8.0f;
			sc1.ry = (float) Math.sin(t * 2.0f) * 5.0f;
			sc2.ry = (float) Math.sin(t * 2.0f - 0.8f) * 9.0f;
		};
		return m;
	}

	private static PetModel.Part foxArm(CharacterModel m, int s, int fur, int black, int cyan) {
		float x = s * 5.4f;
		return mk(m, s < 0 ? "rarm" : "larm", m.body, x, 22.4f, 0, x - 3, 9, -3, x + 3, 25, 3, a -> {
			a.tube(x, 22.2, 0, 1.9, x, 16.0, 0.3, 1.6, tex(fur, 0.2, 0.2f));
			a.tube(x, 16.0, 0.3, 1.6, x, 11.0, 0.6, 1.5, (xx, yy, zz) -> yy < 14.6f ? black : Voxels.lum(fur, 1.0f + (Voxels.grain(xx, yy, zz, 1.0f) - 0.5f) * 0.2f));
			a.ell(x, 10.2, 0.7, 1.8, 1.7, 1.8, flat(black));
			a.paintIn(x - 3, 15.0, -3, x + 3, 16.1, 3, (xx, yy, zz) -> true, flat(cyan));
		});
	}

	private static PetModel.Part foxLeg(CharacterModel m, int s, int fur, int black) {
		float x = s * 2.2f;
		return mk(m, s < 0 ? "rleg" : "lleg", m.root, x, 12, 0, x - 3, 0, -3, x + 3, 13, 4.5f, l -> {
			l.tube(x, 12, 0, 2.5, x, 6.2, 0.3, 2.0, tex(fur, 0.2, 0.2f));
			l.tube(x, 6.2, 0.3, 2.0, x, 3.0, 0.1, 1.9, flat(black));
			l.box(x - 1.9, 0, -1.2, x + 1.9, 2.6, 3.8, flat(black));
		});
	}

	// ------------------------------------------------------------------------------------------------ Робот Гайка
	static CharacterModel robot() {
		final int steel = 0x8fa3b8;
		final int steelD = 0x5a6b80;
		final int yellow = 0xf2b632;
		final int cyan = 0x44f0ff;
		final int dark = 0x1b2230;
		CharacterModel m = begin("Робот Гайка", 36);
		m.armAmp = 0.9f;
		m.legAmp = 0.85f;
		m.leanAmp = 0.5f;
		m.backExtra = 0.18f;
		m.headExtra = 0.18f;
		P plate = (x, y, z) -> {
			float e = Voxels.grain(x, y, z, 1.0f) - 0.5f;
			boolean seam = Math.abs(x % 4.0f) < 0.18f || Math.abs((y + 1) % 5.0f) < 0.18f;
			return Voxels.lum(steel, (seam ? 0.72f : 1.0f) + e * 0.08f);
		};

		m.body = mk(m, "body", m.root, 0, 12, 0, -8, 5, -5, 8, 26, 5, b -> {
			b.box(-5.5, 13, -3.4, 5.5, 25.4, 3.4, plate);
			b.box(-4.2, 8.2, -2.8, 4.2, 13.4, 2.8, tex(steelD, 0.1, 0.1f));
			b.ell(0, 11.6, 0, 3.0, 1.8, 2.4, flat(dark));
			// панель на груди: окошки и вентиляция
			b.paintIn(-4, 14, 3.0, 4, 24, 3.6, (x, y, z) -> z > 3.0f, (x, y, z) -> {
				if (y > 20.5f && y < 23.5f) return (Math.floor(x + 4) % 2 == 0) ? 0x3df08a : (Math.floor(x + 5) % 3 == 0 ? yellow : 0xff5555);
				if (y > 15.0f && y < 19.0f) return ((int) Math.floor(y * 1.6f) & 1) == 0 ? dark : steelD;
				return Voxels.lum(steel, 0.9f);
			});
			b.paintIn(-6, 12.2, -4, 6, 13.2, 4, (x, y, z) -> true, flat(yellow));
			// два реактивных двигателя на спине
			for (int s = -1; s <= 1; s += 2) {
				b.tube(s * 3.0, 14.0, -3.6, 1.8, s * 3.0, 22.5, -3.6, 1.8, tex(steelD, 0.1, 0.1f));
				b.tube(s * 3.0, 13.3, -3.6, 1.35, s * 3.0, 14.2, -3.6, 1.9, flat(0xff8a2a));
			}
		});
		m.halo(m.body, -3.0f, 13.0f, -3.6f, 3.0f, 0xff8a2a, 2.2f);
		m.halo(m.body, 3.0f, 13.0f, -3.6f, 3.0f, 0xff8a2a, 2.2f);
		m.halo(m.body, 0, 20.5f, 3.9f, 3.0f, 0x3df08a, 1.3f);

		m.head = mk(m, "head", m.body, 0, 26, 0, -6, 25, -5, 6, 41, 5, h -> {
			h.box(-4.8, 26.3, -4.0, 4.8, 33.6, 4.0, plate);
			h.box(-5.4, 28.0, -1.8, -4.7, 31.5, 1.8, flat(steelD));
			h.box(4.7, 28.0, -1.8, 5.4, 31.5, 1.8, flat(steelD));
			// экран лица
			h.box(-3.9, 27.5, 3.9, 3.9, 32.2, 4.4, flat(dark));
			h.paintIn(-4, 27.5, 3.9, 4, 32.5, 4.6, (x, y, z) -> z > 3.9f && ((Math.abs(x - 1.9f) < 1.0f || Math.abs(x + 1.9f) < 1.0f) && y > 29.3f && y < 31.2f), flat(cyan));
			h.paintIn(-4, 27.5, 3.9, 4, 32.5, 4.6, (x, y, z) -> z > 3.9f && Math.abs(x) < 2.0f && y > 27.9f && y < 28.7f, (x, y, z) -> ((int) Math.floor(x + 3) & 1) == 0 ? cyan : 0x14707a);
			// антенна с лампочкой
			h.tube(1.5, 33.5, 0, 0.4, 1.8, 37.4, 0, 0.35, flat(steelD));
			h.ell(1.8, 38.4, 0, 1.3, 1.3, 1.3, flat(0xff5a3a));
		});
		m.halo(m.head, -1.9f, 30.2f, 4.6f, 2.6f, cyan, 0.0f);
		m.halo(m.head, 1.9f, 30.2f, 4.6f, 2.6f, cyan, 0.0f);
		m.halo(m.head, 1.8f, 38.4f, 0.0f, 3.2f, 0xff5a3a, 3.0f);

		m.rArm = robotArm(m, -1, plate, steelD, yellow, dark);
		m.lArm = robotArm(m, 1, plate, steelD, yellow, dark);
		m.rLeg = robotLeg(m, -1, plate, steelD, yellow, dark);
		m.lLeg = robotLeg(m, 1, plate, steelD, yellow, dark);
		m.emit(m.body, 0, 12.8f, -3.6f, 3.0f, -9.0f, 0xffb050, 0.7f, 6);
		m.rig = mm -> {
			float t = mm.time;
			mm.head.rz += (float) Math.sin(t * 2.3f) * 1.4f;
			mm.head.rx += (float) Math.sin(t * 0.9f) * 1.0f;
		};
		return m;
	}

	private static PetModel.Part robotArm(CharacterModel m, int s, P plate, int steelD, int yellow, int dark) {
		float x = s * 7.4f;
		return mk(m, s < 0 ? "rarm" : "larm", m.body, x, 23, 0, x - 4, 6, -4, x + 4, 27, 4, a -> {
			a.ell(x, 23.2, 0, 2.7, 2.7, 2.7, flat(yellow));
			a.tube(x, 22.0, 0, 1.4, x, 16.0, 0, 1.4, flat(steelD));
			a.box(x - 2, 10.0, -2, x + 2, 16.2, 2, plate);
			a.paintIn(x - 3, 15.2, -3, x + 3, 16.2, 3, (xx, yy, zz) -> true, flat(yellow));
			for (int c = -1; c <= 1; c += 2) a.box(x + c * 1.25f - 0.55f, 6.4f, -0.8f, x + c * 1.25f + 0.55f, 10.2f, 0.8f, flat(steelD));
		});
	}

	private static PetModel.Part robotLeg(CharacterModel m, int s, P plate, int steelD, int yellow, int dark) {
		float x = s * 2.9f;
		return mk(m, s < 0 ? "rleg" : "lleg", m.root, x, 12, 0, x - 3.5f, 0, -3, x + 3.5f, 13, 5, l -> {
			l.tube(x, 12, 0, 1.8, x, 7, 0, 1.8, flat(steelD));
			l.ell(x, 7.0, 0, 2.3, 2.0, 2.3, flat(yellow));
			l.box(x - 2.3, 2.0, -2.3, x + 2.3, 6.4, 2.3, plate);
			l.tube(x, 6.0, 2.5, 0.6, x, 2.5, 2.5, 0.6, flat(0xc9d6e4));
			l.box(x - 2.8, 0, -2.2, x + 2.8, 2.2, 4.4, tex(dark, 0.1, 0.1f));
		});
	}

	// ------------------------------------------------------------------------------------------------ Капитан Кость
	static CharacterModel skeleton() {
		final int bone = 0xe8e2cc;
		final int boneD = 0xb8b095;
		final int red = 0xb3262e;
		final int coat = 0x2c3a5c;
		final int gold = 0xe0b040;
		final int green = 0x66ffb0;
		CharacterModel m = begin("Капитан Кость", 36);
		m.armAmp = 1.15f;
		m.legAmp = 1.1f;
		m.idleAmp = 1.3f;
		m.headExtra = 0.17f;
		P bn = tex(bone, 0.14, 0.18f);

		m.body = mk(m, "body", m.root, 0, 12, 0, -7, 6, -5, 7, 26, 4, b -> {
			// позвоночник и рёбра
			b.tube(0, 12, -1.2, 0.9, 0, 24, -1.2, 0.9, bn);
			for (int i = 0; i < 5; i++) {
				float y = 14.5f + i * 2.1f;
				final float rr = 2.7f + 1.1f * (float) Math.sin((i + 0.6f) * 0.62f);
				b.fill(-5, y - 0.6f, -3.5, 5, y + 0.6f, 3.5, (x, yy, z) -> {
					float d = (x * x) / (rr * rr * 1.5f) + ((z - 0.4f) * (z - 0.4f)) / (rr * rr * 0.55f);
					return d > 0.62f && d < 1.0f && Math.abs(yy - y) < 0.62f;
				}, bn);
			}
			b.tube(0, 13.6, 2.3, 0.55, 0, 22.8, 2.3, 0.55, bn);
			b.ell(0, 11.6, -0.3, 3.6, 1.7, 2.2, bn);
			// алый пояс-кушак с узлом
			b.paintIn(-5, 11.0, -4, 5, 13.2, 4, (x, y, z) -> false, flat(red));
			b.box(-4.6, 10.9, -2.9, 4.6, 13.0, 2.9, tex(red, 0.1, 0.3f));
			b.box(-4.3, 11.2, -2.6, 4.3, 12.7, 2.6, tex(red, 0.1, 0.3f));
			// ножны сабли на левом бедре
			b.tube(5.2, 12.5, -2.5, 0.8, 6.2, 5.0, 1.8, 0.7, flat(0x3a2418));
			b.box(4.2, 11.6, -3.4, 6.4, 13.6, -1.6, flat(gold));
			// лохмотья расстёгнутого кафтана на плечах
			b.ell(0, 24.6, -0.6, 5.6, 1.2, 3.0, tex(coat, 0.12, 0.3f));
		});
		var sash = mk(m, "sash", m.body, 3.4f, 11.4f, 3.0f, 2, 3, 2, 6, 13, 6, s -> {
			s.box(2.6, 4.0, 2.6, 4.4, 12.4, 3.4, tex(red, 0.1, 0.3f));
		});
		m.head = mk(m, "head", m.body, 0, 25, 0, -8, 24, -6, 8, 44, 6, h -> {
			P hb = tex(bone, 0.16, 0.2f);
			h.ell(0, 29.3, 0, 3.9, 4.3, 3.7, hb);
			h.ell(0, 26.5, 1.0, 2.5, 1.2, 2.4, hb);
			for (int s = -1; s <= 1; s += 2) {
				h.paintEll(s * 1.9, 29.7, 3.2, 1.15, 1.25, 1.2, (x, y, z) -> 0x120d0b);
				h.dot(s * 1.9f, 29.4f, 3.7f, green);
			}
			h.paintIn(-1, 27.6, 3.2, 1, 28.8, 4.4, (x, y, z) -> z > 3.0f, flat(0x1a120f));
			h.paintIn(-3.8, 26.9, 3, 3.8, 27.6, 4.4, (x, y, z) -> z > 3.0f && ((int) Math.floor(x + 6) & 1) == 0, flat(0x2a211a));
			// чёрная повязка на правом глазу с ремешком
			h.paintIn(-4.2, 28.3, 2.2, 0.4, 31.2, 4.4, (x, y, z) -> x < -0.6f && x > -3.3f && y > 28.4f && y < 31.0f && z > 3.0f, flat(0x0d0d10));
			h.paintIn(-4.2, 30.4, -4, 4.2, 31.4, 4, (x, y, z) -> true, flat(0x0d0d10));
			// золотой зуб
			h.box(1.4, 26.6, 3.7, 2.2, 27.5, 4.1, flat(gold));
			// треуголка
			h.ell(0, 33.2, 0, 5.4, 1.0, 5.6, flat(0x14141a));
			h.box(-5.8, 33.2, -5.0, 5.8, 34.0, 5.4, (x, y, z) -> {
				if (Math.abs(x) > 5.0f || z > 4.8f || z < -4.4f) return gold;
				return 0x14141a;
			});
			h.tube(-5.8, 33.4, 0, 1.1, -5.8, 37.4, 0, 0.8, flat(0x14141a));
			h.tube(5.8, 33.4, 0, 1.1, 5.8, 37.4, 0, 0.8, flat(0x14141a));
			h.ell(0, 36.2, 0, 4.2, 2.2, 4.3, flat(0x14141a));
			h.paintEll(0, 36.4, 4.3, 1.7, 1.5, 0.6, flat(bone));
			// серьга
			h.tube(3.8, 28.2, 0.3, 0.4, 3.8, 26.6, 0.3, 0.4, flat(gold));
		});
		var jaw = mk(m, "jaw", m.head, 0, 26.6f, 1.0f, -3, 22, -2, 3, 28, 6, j -> {
			j.ell(0, 25.8, 2.6, 2.4, 1.1, 2.1, tex(bone, 0.16, 0.2f));
			for (int i = -1; i <= 1; i++) j.box(i * 1.0f - 0.35f, 26.2f, 4.0f, i * 1.0f + 0.35f, 27.3f, 4.5f, flat(0xf3eedc));
		});
		m.halo(m.head, -1.9f, 29.5f, 3.7f, 2.4f, green, 2.4f);
		m.halo(m.head, 1.9f, 29.5f, 3.7f, 2.4f, green, 2.4f);

		m.rArm = skelArm(m, -1, bn, boneD, bone, coat);
		m.lArm = skelArm(m, 1, bn, boneD, bone, coat);
		m.rLeg = skelLeg(m, -1, bn, boneD);
		m.lLeg = skelLeg(m, 1, bn, boneD);
		m.emit(m.head, 0, 31, 0, 6, 10, green, 0.7f, 5);
		m.rig = mm -> {
			float t = mm.time;
			float talk = (float) Math.max(0.0, Math.sin(t * 2.6f)) * (float) Math.max(0.0, Math.sin(t * 0.7f)) * 14.0f;
			jaw.rx = 3.0f + talk + mm.use * 6.0f;
			sash.rx = 5.0f + Math.min(1.0f, mm.limbSpeed) * 30.0f + (float) Math.sin(t * 3.0f) * 4.0f;
			mm.head.rz += (float) Math.sin(t * 1.3f) * 2.0f;
		};
		return m;
	}

	private static PetModel.Part skelArm(CharacterModel m, int s, P bn, int boneD, int bone, int coat) {
		float x = s * 5.2f;
		return mk(m, s < 0 ? "rarm" : "larm", m.body, x, 22.5f, 0, x - 3, 8, -3, x + 3, 25, 3, a -> {
			a.tube(x, 22.3, 0, 1.0, x, 16.5, 0.1, 0.9, bn);
			a.ell(x, 16.4, 0.1, 1.3, 1.1, 1.3, bn);
			a.tube(x, 16.4, 0.1, 0.9, x, 10.5, 0.4, 0.85, bn);
			for (int c = -1; c <= 1; c++) a.tube(x + c * 0.7f, 10.2, 0.4, 0.35, x + c * 0.7f, 8.4, 0.9, 0.2, bn);
			a.ell(x, 23.5, 0, 2.4, 1.4, 2.3, tex(coat, 0.1, 0.3f));
			a.box(x - 2.0, 12.8, -1.9, x + 2.0, 15.0, 1.9, tex(0xf0e6c8, 0.1, 0.3f));
		});
	}

	private static PetModel.Part skelLeg(CharacterModel m, int s, P bn, int boneD) {
		float x = s * 2.2f;
		return mk(m, s < 0 ? "rleg" : "lleg", m.root, x, 12, 0, x - 3, 0, -3, x + 3, 13, 5, l -> {
			l.tube(x, 12, 0, 1.05, x, 7.2, 0.2, 0.95, bn);
			l.ell(x, 7.0, 0.3, 1.5, 1.3, 1.4, bn);
			l.tube(x, 7.0, 0.3, 0.9, x, 3.2, 0.1, 0.9, bn);
			// сапог с отворотом
			l.box(x - 2.4, 0, -2.2, x + 2.4, 5.3, 2.3, tex(0x3a2418, 0.12, 0.25f));
			l.box(x - 2.7, 4.2, -2.5, x + 2.7, 6.2, 2.6, tex(0x4a3020, 0.12, 0.25f));
			l.box(x - 1.0, 4.6, 2.5, x + 1.0, 5.9, 2.9, flat(0xe0b040));
			l.box(x - 2.4, 0, 1.8, x + 2.4, 1.9, 4.6, tex(0x3a2418, 0.12, 0.25f));
		});
	}
}
