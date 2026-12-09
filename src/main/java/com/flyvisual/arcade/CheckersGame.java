package com.flyvisual.arcade;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Шашки (русские по умолчанию). Настройки: обязательный бой, шашки бьют назад, ходят ли обычные шашки назад,
 * летающие дамки. Доска 8x8, белые снизу ходят вверх (к строке 0).
 * Значения клеток: 1 белая, 2 белая дамка, -1 чёрная, -2 чёрная дамка.
 */
public final class CheckersGame {
	public static final class Rules {
		public boolean forced = true;
		public boolean menCaptureBack = true;
		public boolean menMoveBack = false;
		public boolean flyingKings = true;
	}

	public static final class Move {
		public int[] path;
		public int[] caps;

		public int from() {
			return path[0];
		}

		public int to() {
			return path[path.length - 1];
		}
	}

	private static final int[] DR = {-1, -1, 1, 1};
	private static final int[] DC = {-1, 1, -1, 1};

	public final int[] b = new int[64];
	public final Rules rules;
	public boolean whiteToMove = true;
	/** Ходов без взятия и без хода простой шашкой подряд (для ничьей). */
	public int quiet;

	public CheckersGame(Rules r) {
		rules = r;
		for (int r0 = 0; r0 < 8; r0++) {
			for (int c = 0; c < 8; c++) {
				if ((r0 + c) % 2 == 1) {
					if (r0 < 3) b[r0 * 8 + c] = -1;
					else if (r0 > 4) b[r0 * 8 + c] = 1;
				}
			}
		}
	}

	private CheckersGame(CheckersGame o) {
		rules = o.rules;
		System.arraycopy(o.b, 0, b, 0, 64);
		whiteToMove = o.whiteToMove;
		quiet = o.quiet;
	}

	public CheckersGame copy() {
		return new CheckersGame(this);
	}

	private static boolean on(int r, int c) {
		return r >= 0 && r < 8 && c >= 0 && c < 8;
	}

	private boolean mine(int v, boolean white) {
		return white ? v > 0 : v < 0;
	}

	public List<Move> moves() {
		return moves(whiteToMove);
	}

	public List<Move> moves(boolean white) {
		List<Move> caps = new ArrayList<>();
		List<Move> quietMoves = new ArrayList<>();
		for (int sq = 0; sq < 64; sq++) {
			int v = b[sq];
			if (!mine(v, white)) continue;
			captureFrom(sq, v, white, caps);
		}
		if (!caps.isEmpty() && rules.forced) return caps;
		for (int sq = 0; sq < 64; sq++) {
			int v = b[sq];
			if (!mine(v, white)) continue;
			simple(sq, v, white, quietMoves);
		}
		if (rules.forced) return quietMoves;
		caps.addAll(quietMoves);
		return caps;
	}

	private void simple(int sq, int v, boolean white, List<Move> out) {
		int r = sq / 8, c = sq % 8;
		boolean king = Math.abs(v) == 2;
		for (int d = 0; d < 4; d++) {
			boolean fwd = white ? DR[d] < 0 : DR[d] > 0;
			if (!king && !fwd && !rules.menMoveBack) continue;
			int nr = r + DR[d], nc = c + DC[d];
			while (on(nr, nc) && b[nr * 8 + nc] == 0) {
				Move m = new Move();
				m.path = new int[]{sq, nr * 8 + nc};
				m.caps = new int[0];
				out.add(m);
				if (!king || !rules.flyingKings) break;
				nr += DR[d];
				nc += DC[d];
			}
		}
	}

	private void captureFrom(int sq, int v, boolean white, List<Move> out) {
		int[] bb = b.clone();
		bb[sq] = 0;
		boolean[] capd = new boolean[64];
		List<Integer> path = new ArrayList<>();
		path.add(sq);
		dfs(bb, sq, Math.abs(v) == 2, white, path, new ArrayList<>(), capd, out);
	}

	private boolean dfs(int[] bb, int sq, boolean king, boolean white, List<Integer> path, List<Integer> caps, boolean[] capd, List<Move> out) {
		int r = sq / 8, c = sq % 8;
		boolean any = false;
		for (int d = 0; d < 4; d++) {
			boolean fwd = white ? DR[d] < 0 : DR[d] > 0;
			if (!king && !fwd && !rules.menCaptureBack) continue;
			int nr = r + DR[d], nc = c + DC[d];
			if (king && rules.flyingKings) {
				while (on(nr, nc) && bb[nr * 8 + nc] == 0) {
					nr += DR[d];
					nc += DC[d];
				}
			}
			if (!on(nr, nc)) continue;
			int mid = nr * 8 + nc;
			if (bb[mid] == 0 || capd[mid] || !(white ? bb[mid] < 0 : bb[mid] > 0)) continue;
			int lr = nr + DR[d], lc = nc + DC[d];
			List<int[]> lands = new ArrayList<>();
			while (on(lr, lc) && bb[lr * 8 + lc] == 0) {
				lands.add(new int[]{lr * 8 + lc});
				if (!(king && rules.flyingKings)) break;
				lr += DR[d];
				lc += DC[d];
			}
			if (lands.isEmpty()) continue;
			any = true;
			capd[mid] = true;
			caps.add(mid);
			List<int[]> cont = new ArrayList<>();
			for (int[] l : lands) {
				boolean becomes = king || (white ? l[0] / 8 == 0 : l[0] / 8 == 7);
				path.add(l[0]);
				List<Move> sub = new ArrayList<>();
				boolean more = dfs(bb, l[0], becomes, white, path, caps, capd, sub);
				path.remove(path.size() - 1);
				if (more) {
					cont.add(l);
					out.addAll(sub);
				}
			}
			if (cont.isEmpty()) {
				for (int[] l : lands) {
					Move m = new Move();
					m.path = new int[path.size() + 1];
					for (int i = 0; i < path.size(); i++) m.path[i] = path.get(i);
					m.path[path.size()] = l[0];
					m.caps = new int[caps.size()];
					for (int i = 0; i < caps.size(); i++) m.caps[i] = caps.get(i);
					out.add(m);
				}
			}
			caps.remove(caps.size() - 1);
			capd[mid] = false;
		}
		return any;
	}

	public void apply(Move m) {
		int v = b[m.from()];
		boolean white = v > 0;
		b[m.from()] = 0;
		for (int cp : m.caps) b[cp] = 0;
		int to = m.to();
		boolean promoted = false;
		if (Math.abs(v) == 1) {
			for (int sq : m.path) {
				if (white ? sq / 8 == 0 : sq / 8 == 7) promoted = true;
			}
		}
		b[to] = promoted ? (white ? 2 : -2) : v;
		if (m.caps.length > 0 || Math.abs(v) == 1) quiet = 0;
		else quiet++;
		whiteToMove = !whiteToMove;
	}

	/** 0 — партия идёт, 1 — победили белые, -1 — чёрные, 2 — ничья. */
	public int result() {
		if (moves().isEmpty()) return whiteToMove ? -1 : 1;
		if (quiet >= 30) return 2;
		return 0;
	}

	// ---------------- Бот ----------------

	private int eval() {
		int s = 0;
		for (int sq = 0; sq < 64; sq++) {
			int v = b[sq];
			if (v == 0) continue;
			int r = sq / 8, c = sq % 8;
			int val;
			if (Math.abs(v) == 2) {
				val = rules.flyingKings ? 330 : 240;
				int dc = Math.abs(c - 3) + Math.abs(r - 3);
				val -= dc;
			} else {
				int adv = v > 0 ? 7 - r : r;
				val = 100 + adv * 5;
				if ((v > 0 && r == 7) || (v < 0 && r == 0)) val += 8;
				if (c == 0 || c == 7) val -= 2;
				if (c >= 2 && c <= 5 && r >= 2 && r <= 5) val += 3;
			}
			s += v > 0 ? val : -val;
		}
		return s;
	}

	private long deadline;
	private boolean timeUp;

	private int search(int depth, int alpha, int beta, boolean white) {
		if ((System.nanoTime() & 0xFF) == 0 && System.currentTimeMillis() > deadline) timeUp = true;
		List<Move> ms = moves(white);
		if (ms.isEmpty()) return white ? -100000 - depth : 100000 + depth;
		if (depth <= 0) return eval();
		if (timeUp) return eval();
		ms.sort((x, y) -> y.caps.length - x.caps.length);
		if (white) {
			int best = Integer.MIN_VALUE;
			for (Move m : ms) {
				CheckersGame g = copy();
				g.apply(m);
				int ext = m.caps.length > 0 && depth == 1 ? 1 : 0;
				int sc = g.search(depth - 1 + ext, alpha, beta, false);
				if (sc > best) best = sc;
				if (best > alpha) alpha = best;
				if (alpha >= beta || timeUp) break;
			}
			return best;
		} else {
			int best = Integer.MAX_VALUE;
			for (Move m : ms) {
				CheckersGame g = copy();
				g.apply(m);
				int ext = m.caps.length > 0 && depth == 1 ? 1 : 0;
				int sc = g.search(depth - 1 + ext, alpha, beta, true);
				if (sc < best) best = sc;
				if (best < beta) beta = best;
				if (alpha >= beta || timeUp) break;
			}
			return best;
		}
	}

	/** Выбор хода ботом. diff 0..3: чем выше, тем глубже расчёт; лёгкий иногда играет случайно. */
	public Move bestMove(int diff, Random rnd) {
		List<Move> ms = moves();
		if (ms.isEmpty()) return null;
		if (ms.size() == 1) return ms.get(0);
		if (diff == 0 && rnd.nextFloat() < 0.4f) return ms.get(rnd.nextInt(ms.size()));
		if (diff == 1 && rnd.nextFloat() < 0.12f) return ms.get(rnd.nextInt(ms.size()));
		int[] depths = {1, 3, 6, 10};
		long[] budget = {200, 500, 1200, 2500};
		boolean white = whiteToMove;
		deadline = System.currentTimeMillis() + budget[diff];
		timeUp = false;
		Move best = ms.get(0);
		for (int d = 1; d <= depths[diff]; d++) {
			Move bm = null;
			int bs = white ? Integer.MIN_VALUE : Integer.MAX_VALUE;
			List<Move> ordered = new ArrayList<>(ms);
			ordered.sort((x, y) -> y.caps.length - x.caps.length);
			if (d > 1) {
				ordered.remove(best);
				ordered.add(0, best);
			}
			for (Move m : ordered) {
				CheckersGame g = copy();
				g.apply(m);
				int sc = g.search(d - 1, Integer.MIN_VALUE + 1, Integer.MAX_VALUE - 1, !white);
				sc += rnd.nextInt(diff >= 2 ? 1 : 6);
				if (timeUp && bm != null) break;
				if (white ? sc > bs : sc < bs) {
					bs = sc;
					bm = m;
				}
			}
			if (bm != null && !(timeUp && d > 1)) best = bm;
			if (timeUp) break;
		}
		return best;
	}
}
