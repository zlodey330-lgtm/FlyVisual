package com.flyvisual.util;

import org.joml.Matrix4f;

/**
 * Мини-игра на экране очков. Герой повторяет движения игрока: бег, прыжок, приседание.
 * Мир листается со скоростью игрока, высота прыжка берётся из реальной высоты над землёй.
 */
public final class MarioScreen {
	private static final int W = 30;
	private static final int H = 19;
	private static final int GROUND = 3;
	private static final int HERO_X = 8;

	private final int[] px = new int[W * H];
	private float scroll;
	private float runPhase;
	private float heroH;
	private float groundY = Float.NaN;
	private float crouch;
	private float speed;
	private int coins;
	private int lastCoinCell = Integer.MIN_VALUE;
	private long lastNs;
	private float jumpPrev;

	private static final String[][] FRAMES = {
			{"  RRRR ", " RRRRRR", " KKSSKS", " KSSSSS", "  SSSS ", " RRBRR ", "RRRBBRR", "SSBBBBS", " BBBBB ", " NN NN "},
			{"  RRRR ", " RRRRRR", " KKSSKS", " KSSSSS", "  SSSS ", " RRBRR ", "SRRBBRR", " SBBBBS", " BB BB ", "NN   NN"},
			{"  RRRR ", " RRRRRR", " KKSSKS", " KSSSSS", "  SSSS ", " RRBRR ", "RRRBBRS", "SBBBBBS", "  BBB  ", "  NNN  "},
			{"  RRRR ", " RRRRRR", " KKSSKS", " KSSSSS", "S SSS S", "SRRBRRS", "SRRBBRS", " RBBBR ", " BB BB ", "NN   NN"},
	};
	private static final String[] CROUCH = {"  RRRR ", " RRRRRR", " KKSSKS", " KSSSSS", "RRRBRRR", " BBBBB ", "NN   NN"};

	private static int heroColor(char c) {
		return switch (c) {
			case 'R' -> 0xE52521;
			case 'S' -> 0xFFC08A;
			case 'B' -> 0x2A4FD6;
			case 'N' -> 0x6B3A12;
			case 'K' -> 0x4A2A0E;
			default -> -1;
		};
	}

	private static int hash(int a) {
		int h = a * 374761393;
		h = (h ^ (h >>> 13)) * 1274126177;
		return (h ^ (h >>> 16)) & 0x7FFFFFFF;
	}

	/** Обновляет состояние. onGround, sneaking, speed в блоках за тик, y - высота игрока. */
	public void update(boolean onGround, boolean sneaking, boolean sprinting, double horizSpeed, double y) {
		long now = System.nanoTime();
		float dt = lastNs == 0 ? 0.016f : Math.min(0.1f, (now - lastNs) / 1.0e9f);
		lastNs = now;
		float target = (float) Math.min(horizSpeed * 20.0, 7.0);
		speed += (target - speed) * Math.min(1.0f, dt * 10.0f);
		if (speed < 0.05f) speed = 0;
		float pxPerSec = 6.0f + speed * 7.0f;
		if (speed > 0) {
			scroll += pxPerSec * dt;
			runPhase += (3.0f + speed * 2.6f) * dt;
		}
		if (Float.isNaN(groundY) || onGround) groundY = (float) y;
		float want = (float) Math.min(9.0, Math.max(0.0, (y - groundY) * 5.0));
		heroH += (want - heroH) * Math.min(1.0f, dt * 22.0f);
		crouch += ((sneaking && onGround ? 1.0f : 0.0f) - crouch) * Math.min(1.0f, dt * 18.0f);
		jumpPrev = want;
	}

	private void set(int x, int y, int c) {
		if (x < 0 || x >= W || y < 0 || y >= H) return;
		px[y * W + x] = c;
	}

	private void rect(int x0, int y0, int x1, int y1, int c) {
		for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) set(x, y, c);
	}

	private void sprite(String[] rows, int x, int yBottom, int mirrorW) {
		int hgt = rows.length;
		for (int r = 0; r < hgt; r++) {
			String row = rows[r];
			for (int i = 0; i < row.length() && i < 7; i++) {
				int c = heroColor(row.charAt(i));
				if (c >= 0) set(x + i, yBottom + (hgt - 1 - r), c);
			}
		}
	}

	private void compose() {
		int sc = (int) Math.floor(scroll);
		// небо
		for (int y = 0; y < H; y++) {
			int c = Voxels.mix(0x6EC3FF, 0xB9E6FF, (float) y / H * 0.0f + (1.0f - (float) y / H));
			for (int x = 0; x < W; x++) px[y * W + x] = c;
		}
		// облака (медленно)
		int cs = (int) Math.floor(scroll * 0.25f);
		for (int k = -1; k < 4; k++) {
			int cell = (cs / 14) + k;
			int h = hash(cell + 9);
			int cx = cell * 14 - cs + (h % 6);
			int cy = 13 + (h >> 4) % 4;
			rect(cx + 1, cy, cx + 5, cy + 1, 0xFFFFFF);
			rect(cx + 2, cy + 2, cx + 4, cy + 2, 0xFFFFFF);
		}
		// холмы
		int hs = (int) Math.floor(scroll * 0.5f);
		for (int x = 0; x < W; x++) {
			int wx = x + hs;
			float hill = 3.0f + 2.2f * (float) Math.sin(wx * 0.19f) + 1.4f * (float) Math.sin(wx * 0.07f + 2.0f);
			int top = GROUND + Math.round(Math.max(0, hill));
			for (int y = GROUND; y < top && y < H; y++) set(x, y, (y == top - 1) ? 0x4FC24A : 0x2E9A3A);
		}
		// объекты мира
		for (int x = 0; x < W; x++) {
			int wx = x + sc;
			int cell = Math.floorDiv(wx, 15);
			int off = Math.floorMod(wx, 15);
			int h = hash(cell);
			int kind = h % 7;
			if (kind == 0) { // труба
				int th = 2 + (h >> 3) % 2;
				if (off >= 4 && off <= 8) {
					boolean lip = off == 4 || off == 8;
					for (int y = 0; y < th; y++) {
						int yy = GROUND + y;
						boolean top = y == th - 1;
						int c = (top || lip) ? 0x2BB04A : 0x1F8A3A;
						if (!top && !lip) c = (off == 5) ? 0x4ED86A : 0x1F8A3A;
						if (top && (off == 4 || off == 8)) c = 0x14602A;
						set(x, yy, c);
					}
					if (off >= 4 && off <= 8) set(x, GROUND + th, 0);
				}
			} else if (kind == 1) { // блок ?
				if (off >= 5 && off <= 6) {
					int by = GROUND + 4;
					set(x, by, off == 5 ? 0xFFB300 : 0xE08A00);
					set(x, by + 1, off == 5 ? 0xFFD54A : 0xFFB300);
					if (off == 5) set(x, by, 0xFFF1A8);
				}
			} else if (kind == 2) { // кирпичи
				if (off >= 3 && off <= 8) {
					int by = GROUND + 4;
					set(x, by, ((off + by) & 1) == 0 ? 0xC4622D : 0x9A4A20);
					set(x, by + 1, ((off + by + 1) & 1) == 0 ? 0xC4622D : 0x7E3A18);
				}
			} else if (kind == 3) { // гумба
				int gx = off - 6 + (int) (Math.floor(scroll * 0.0f));
				int step = ((int) (scroll * 0.6f) / 2) & 1;
				if (off >= 5 && off <= 9) {
					int lx = off - 5;
					int[] body = {1, 3, 4, 4, 3};
					int hgt = 4;
					int yy = GROUND;
					int c = 0x8B4A1C;
					if (lx >= 1 && lx <= 3) set(x, yy + 3, c);
					set(x, yy + 2, c);
					set(x, yy + 1, lx == 1 || lx == 3 ? 0xFFE2B0 : c);
					if (lx == 1 || lx == 3) set(x, yy + 2, 0xFFFFFF);
					set(x, yy, (lx == 0 || lx == 4) == (step == 0) ? 0x2A1608 : 0x8B4A1C);
				}
			} else if (kind == 4) { // монеты
				if (off >= 4 && off <= 10 && (off % 2 == 0)) {
					int ph = ((int) (scroll * 0.5f) + off) & 3;
					int cy = GROUND + 5 + ((h >> 5) % 2);
					set(x, cy, ph == 0 ? 0xFFF1A8 : 0xFFC400);
					set(x, cy + 1, 0xFFC400);
					if (ph != 2) set(x, cy + 2, 0xE0A000);
				}
			}
		}
		// земля
		for (int x = 0; x < W; x++) {
			int wx = x + sc;
			for (int y = 0; y < GROUND; y++) {
				boolean brickRow = y == 1;
				int shift = brickRow ? 2 : 0;
				boolean seam = ((wx + shift) % 4 == 0) || y == 0 && false;
				int c = y == GROUND - 1 ? ((wx & 1) == 0 ? 0x5CC85A : 0x49B04A) : (seam ? 0x7A3E14 : (brickRow ? 0xC4622D : 0xB05A28));
				px[y * W + x] = c;
			}
		}
		// счётчик монет считаем, когда игрок «проходит» монетный участок
		int hcell = Math.floorDiv(HERO_X + sc, 15);
		if (hcell != lastCoinCell) {
			lastCoinCell = hcell;
			if (hash(hcell) % 7 == 4) coins++;
		}
		// герой
		int hy = GROUND + Math.round(heroH);
		boolean air = heroH > 0.6f;
		if (crouch > 0.5f && !air) {
			sprite(CROUCH, HERO_X, hy, 7);
		} else {
			String[] f;
			if (air) f = FRAMES[3];
			else if (speed < 0.2f) f = FRAMES[0];
			else f = FRAMES[1 + ((int) runPhase & 1)];
			sprite(f, HERO_X, hy, 7);
		}
		// тень под героем в воздухе
		if (air) {
			set(HERO_X + 2, GROUND, 0x2E7A30);
			set(HERO_X + 3, GROUND, 0x2E7A30);
			set(HERO_X + 4, GROUND, 0x2E7A30);
		}
		// счётчик: жёлтые точки сверху справа
		int n = Math.min(coins % 8, 7);
		set(W - 3, H - 2, 0xFFC400);
		set(W - 3, H - 3, 0xFFC400);
		for (int i = 0; i < n; i++) set(W - 5 - i, H - 2, 0xFFFFFF);
	}

	/** Рисует экран в текущей матрице. Размеры берутся из MaskModels. */
	public void draw(Matrix4f m, Draw3d d, float bright) {
		compose();
		float w = MaskModels.SCREEN_W;
		float h = MaskModels.SCREEN_H;
		float cw = w / W;
		float ch = h / H;
		float z = MaskModels.SCREEN_Z;
		float x0 = -w / 2;
		float y0 = -h / 2;
		for (int y = 0; y < H; y++) {
			int x = 0;
			while (x < W) {
				int c = px[y * W + x];
				int e = x + 1;
				while (e < W && px[y * W + e] == c) e++;
				float r = ((c >> 16) & 0xFF) / 255.0f * bright;
				float g = ((c >> 8) & 0xFF) / 255.0f * bright;
				float b = (c & 0xFF) / 255.0f * bright;
				// экран смотрит в +Z: обход против часовой при взгляде спереди (без отсечения граней всё равно видно)
				float xa = -(x0 + x * cw);
				float xb = -(x0 + e * cw);
				float ya = y0 + y * ch;
				float yb = ya + ch;
				d.vertex(m, xa, ya, z, r, g, b, 1.0f);
				d.vertex(m, xb, ya, z, r, g, b, 1.0f);
				d.vertex(m, xb, yb, z, r, g, b, 1.0f);
				d.vertex(m, xa, yb, z, r, g, b, 1.0f);
				x = e;
			}
		}
	}
}
