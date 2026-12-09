package com.flyvisual.arcade;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Шахматы: полные правила (рокировка, взятие на проходе, превращение, мат, пат, 50 ходов, троекратное повторение,
 * недостаток материала) и бот на альфа-бета поиске с квиесценцией и итеративным углублением.
 * Клетки: индекс r*8+c, r=0 — восьмая горизонталь. Фигуры: 1 пешка, 2 конь, 3 слон, 4 ладья, 5 ферзь, 6 король; белые >0.
 */
public final class ChessGame {
	public static final class Move {
		public int from, to, promo, flags;

		public Move(int f, int t, int p, int fl) {
			from = f; to = t; promo = p; flags = fl;
		}
	}

	public static final int EP = 1, CASTLE = 2, DOUBLE = 4, CAPTURE = 8;
	private static final int[] VAL = {0, 100, 320, 330, 500, 900, 20000};

	public final int[] b = new int[64];
	public boolean white = true;
	/** Биты: 1 — белая короткая, 2 — белая длинная, 4 — чёрная короткая, 8 — чёрная длинная. */
	public int castle = 15;
	public int ep = -1;
	public int half;
	public final List<String> history = new ArrayList<>();

	public ChessGame() {
		int[] back = {4, 2, 3, 5, 6, 3, 2, 4};
		for (int c = 0; c < 8; c++) {
			b[c] = -back[c];
			b[8 + c] = -1;
			b[48 + c] = 1;
			b[56 + c] = back[c];
		}
		history.add(key());
	}

	private ChessGame(ChessGame o) {
		System.arraycopy(o.b, 0, b, 0, 64);
		white = o.white;
		castle = o.castle;
		ep = o.ep;
		half = o.half;
	}

	public ChessGame copy() {
		return new ChessGame(this);
	}

	private String key() {
		StringBuilder sb = new StringBuilder(80);
		for (int v : b) sb.append((char) ('a' + v + 8));
		sb.append(white ? 'w' : 'b').append(castle).append(ep);
		return sb.toString();
	}

	private static boolean on(int r, int c) {
		return r >= 0 && r < 8 && c >= 0 && c < 8;
	}

	private static final int[][] KN = {{-2, -1}, {-2, 1}, {-1, -2}, {-1, 2}, {1, -2}, {1, 2}, {2, -1}, {2, 1}};
	private static final int[][] DIAG = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};
	private static final int[][] ORTH = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

	/** Атакована ли клетка sq стороной byWhite. */
	public boolean attacked(int sq, boolean byWhite) {
		int r = sq / 8, c = sq % 8;
		int s = byWhite ? 1 : -1;
		int pr = r + (byWhite ? 1 : -1);
		for (int dc = -1; dc <= 1; dc += 2) {
			if (on(pr, c + dc) && b[pr * 8 + c + dc] == s) return true;
		}
		for (int[] k : KN) {
			if (on(r + k[0], c + k[1]) && b[(r + k[0]) * 8 + c + k[1]] == 2 * s) return true;
		}
		for (int dr = -1; dr <= 1; dr++) {
			for (int dc = -1; dc <= 1; dc++) {
				if ((dr != 0 || dc != 0) && on(r + dr, c + dc) && b[(r + dr) * 8 + c + dc] == 6 * s) return true;
			}
		}
		for (int[] d : DIAG) {
			int nr = r + d[0], nc = c + d[1];
			while (on(nr, nc)) {
				int v = b[nr * 8 + nc];
				if (v != 0) {
					if (v == 3 * s || v == 5 * s) return true;
					break;
				}
				nr += d[0];
				nc += d[1];
			}
		}
		for (int[] d : ORTH) {
			int nr = r + d[0], nc = c + d[1];
			while (on(nr, nc)) {
				int v = b[nr * 8 + nc];
				if (v != 0) {
					if (v == 4 * s || v == 5 * s) return true;
					break;
				}
				nr += d[0];
				nc += d[1];
			}
		}
		return false;
	}

	public int kingSquare(boolean w) {
		for (int i = 0; i < 64; i++) if (b[i] == (w ? 6 : -6)) return i;
		return -1;
	}

	public boolean inCheck(boolean w) {
		int k = kingSquare(w);
		return k >= 0 && attacked(k, !w);
	}

	private void add(List<Move> out, int f, int t, int fl, boolean promoRow) {
		if (promoRow) {
			for (int p = 5; p >= 2; p--) out.add(new Move(f, t, p, fl));
		} else {
			out.add(new Move(f, t, 0, fl));
		}
	}

	private List<Move> pseudo() {
		List<Move> out = new ArrayList<>(48);
		int s = white ? 1 : -1;
		for (int sq = 0; sq < 64; sq++) {
			int v = b[sq];
			if (v == 0 || (v > 0) != white) continue;
			int r = sq / 8, c = sq % 8;
			int t = Math.abs(v);
			switch (t) {
				case 1 -> {
					int dr = white ? -1 : 1;
					int nr = r + dr;
					boolean promo = white ? nr == 0 : nr == 7;
					if (on(nr, c) && b[nr * 8 + c] == 0) {
						add(out, sq, nr * 8 + c, 0, promo);
						int start = white ? 6 : 1;
						if (r == start && b[(r + 2 * dr) * 8 + c] == 0) out.add(new Move(sq, (r + 2 * dr) * 8 + c, 0, DOUBLE));
					}
					for (int dc = -1; dc <= 1; dc += 2) {
						int nc = c + dc;
						if (!on(nr, nc)) continue;
						int to = nr * 8 + nc;
						if (b[to] != 0 && (b[to] > 0) != white) add(out, sq, to, CAPTURE, promo);
						else if (to == ep) out.add(new Move(sq, to, 0, EP | CAPTURE));
					}
				}
				case 2 -> {
					for (int[] k : KN) {
						int nr = r + k[0], nc = c + k[1];
						if (!on(nr, nc)) continue;
						int tv = b[nr * 8 + nc];
						if (tv == 0) out.add(new Move(sq, nr * 8 + nc, 0, 0));
						else if ((tv > 0) != white) out.add(new Move(sq, nr * 8 + nc, 0, CAPTURE));
					}
				}
				case 3, 4, 5 -> {
					for (int pass = 0; pass < 2; pass++) {
						if (pass == 0 && t == 4) continue;
						if (pass == 1 && t == 3) continue;
						int[][] dirs = pass == 0 ? DIAG : ORTH;
						for (int[] d : dirs) {
							int nr = r + d[0], nc = c + d[1];
							while (on(nr, nc)) {
								int tv = b[nr * 8 + nc];
								if (tv == 0) out.add(new Move(sq, nr * 8 + nc, 0, 0));
								else {
									if ((tv > 0) != white) out.add(new Move(sq, nr * 8 + nc, 0, CAPTURE));
									break;
								}
								nr += d[0];
								nc += d[1];
							}
						}
					}
				}
				default -> {
					for (int dr = -1; dr <= 1; dr++) {
						for (int dc = -1; dc <= 1; dc++) {
							if (dr == 0 && dc == 0) continue;
							int nr = r + dr, nc = c + dc;
							if (!on(nr, nc)) continue;
							int tv = b[nr * 8 + nc];
							if (tv == 0) out.add(new Move(sq, nr * 8 + nc, 0, 0));
							else if ((tv > 0) != white) out.add(new Move(sq, nr * 8 + nc, 0, CAPTURE));
						}
					}
					int home = white ? 60 : 4;
					if (sq == home && !attacked(home, !white)) {
						int ks = white ? 1 : 4, qs = white ? 2 : 8;
						if ((castle & ks) != 0 && b[home + 1] == 0 && b[home + 2] == 0 && b[home + 3] == 4 * s
								&& !attacked(home + 1, !white) && !attacked(home + 2, !white)) {
							out.add(new Move(sq, home + 2, 0, CASTLE));
						}
						if ((castle & qs) != 0 && b[home - 1] == 0 && b[home - 2] == 0 && b[home - 3] == 0 && b[home - 4] == 4 * s
								&& !attacked(home - 1, !white) && !attacked(home - 2, !white)) {
							out.add(new Move(sq, home - 2, 0, CASTLE));
						}
					}
				}
			}
		}
		return out;
	}

	public void make(Move m) {
		int v = b[m.from];
		int s = v > 0 ? 1 : -1;
		boolean pawn = Math.abs(v) == 1;
		boolean cap = (m.flags & CAPTURE) != 0;
		b[m.from] = 0;
		if ((m.flags & EP) != 0) b[m.to + (white ? 8 : -8)] = 0;
		b[m.to] = m.promo != 0 ? m.promo * s : v;
		if ((m.flags & CASTLE) != 0) {
			if (m.to > m.from) {
				b[m.to - 1] = b[m.to + 1];
				b[m.to + 1] = 0;
			} else {
				b[m.to + 1] = b[m.to - 2];
				b[m.to - 2] = 0;
			}
		}
		if (Math.abs(v) == 6) castle &= white ? ~3 : ~12;
		if (m.from == 63 || m.to == 63) castle &= ~1;
		if (m.from == 56 || m.to == 56) castle &= ~2;
		if (m.from == 7 || m.to == 7) castle &= ~4;
		if (m.from == 0 || m.to == 0) castle &= ~8;
		ep = (m.flags & DOUBLE) != 0 ? (m.from + m.to) / 2 : -1;
		half = (pawn || cap) ? 0 : half + 1;
		white = !white;
	}

	public List<Move> legal() {
		List<Move> ps = pseudo();
		List<Move> out = new ArrayList<>(ps.size());
		boolean me = white;
		for (Move m : ps) {
			ChessGame g = copy();
			g.make(m);
			if (!g.inCheck(me)) out.add(m);
		}
		return out;
	}

	/** Делает ход и записывает позицию в историю (для повторений). */
	public void play(Move m) {
		make(m);
		history.add(key());
	}

	/** 0 идёт; 1 мат (проиграла сторона на ходу); 2 пат; 3 пятьдесят ходов; 4 повторение; 5 недостаточно материала. */
	public int state() {
		if (legal().isEmpty()) return inCheck(white) ? 1 : 2;
		if (half >= 100) return 3;
		String k = history.get(history.size() - 1);
		int n = 0;
		for (String h : history) if (h.equals(k)) n++;
		if (n >= 3) return 4;
		int minor = 0;
		for (int v : b) {
			int t = Math.abs(v);
			if (t == 1 || t == 4 || t == 5) return 0;
			if (t == 2 || t == 3) minor++;
		}
		return minor <= 1 ? 5 : 0;
	}

	// ---------------- Бот ----------------
	private static final int[] PST_P = {
			0, 0, 0, 0, 0, 0, 0, 0, 50, 50, 50, 50, 50, 50, 50, 50, 10, 10, 20, 30, 30, 20, 10, 10, 5, 5, 10, 25, 25, 10, 5, 5,
			0, 0, 0, 20, 20, 0, 0, 0, 5, -5, -10, 0, 0, -10, -5, 5, 5, 10, 10, -20, -20, 10, 10, 5, 0, 0, 0, 0, 0, 0, 0, 0};
	private static final int[] PST_N = {
			-50, -40, -30, -30, -30, -30, -40, -50, -40, -20, 0, 0, 0, 0, -20, -40, -30, 0, 10, 15, 15, 10, 0, -30, -30, 5, 15, 20, 20, 15, 5, -30,
			-30, 0, 15, 20, 20, 15, 0, -30, -30, 5, 10, 15, 15, 10, 5, -30, -40, -20, 0, 5, 5, 0, -20, -40, -50, -40, -30, -30, -30, -30, -40, -50};
	private static final int[] PST_B = {
			-20, -10, -10, -10, -10, -10, -10, -20, -10, 0, 0, 0, 0, 0, 0, -10, -10, 0, 5, 10, 10, 5, 0, -10, -10, 5, 5, 10, 10, 5, 5, -10,
			-10, 0, 10, 10, 10, 10, 0, -10, -10, 10, 10, 10, 10, 10, 10, -10, -10, 5, 0, 0, 0, 0, 5, -10, -20, -10, -10, -10, -10, -10, -10, -20};
	private static final int[] PST_K = {
			-30, -40, -40, -50, -50, -40, -40, -30, -30, -40, -40, -50, -50, -40, -40, -30, -30, -40, -40, -50, -50, -40, -40, -30, -30, -40, -40, -50, -50, -40, -40, -30,
			-20, -30, -30, -40, -40, -30, -30, -20, -10, -20, -20, -20, -20, -20, -20, -10, 20, 20, 0, 0, 0, 0, 20, 20, 20, 30, 10, 0, 0, 10, 30, 20};

	private static int pst(int t, int sq, boolean w) {
		int i = w ? sq : (7 - sq / 8) * 8 + sq % 8;
		return switch (t) {
			case 1 -> PST_P[i];
			case 2 -> PST_N[i];
			case 3 -> PST_B[i];
			case 6 -> PST_K[i];
			default -> 0;
		};
	}

	private int eval() {
		int s = 0;
		for (int sq = 0; sq < 64; sq++) {
			int v = b[sq];
			if (v == 0) continue;
			int t = Math.abs(v);
			int val = VAL[t] + pst(t, sq, v > 0);
			s += v > 0 ? val : -val;
		}
		return white ? s : -s;
	}

	private static long deadline;
	private static boolean timeUp;
	private static int nodes;

	private int order(Move m) {
		int sc = 0;
		if ((m.flags & CAPTURE) != 0) {
			int victim = (m.flags & EP) != 0 ? 1 : Math.abs(b[m.to]);
			sc += 10 * VAL[victim] / 100 * 100 - VAL[Math.abs(b[m.from])] / 10 + 10000;
		}
		if (m.promo != 0) sc += 9000;
		return sc;
	}

	private int quiesce(int alpha, int beta, int ply) {
		int stand = eval();
		if (stand >= beta) return beta;
		if (stand > alpha) alpha = stand;
		if (ply > 6) return alpha;
		List<Move> ms = pseudo();
		ms.removeIf(m -> (m.flags & CAPTURE) == 0 && m.promo == 0);
		ms.sort((x, y) -> order(y) - order(x));
		boolean me = white;
		for (Move m : ms) {
			ChessGame g = copy();
			g.make(m);
			if (g.inCheck(me)) continue;
			int sc = -g.quiesce(-beta, -alpha, ply + 1);
			if (sc >= beta) return beta;
			if (sc > alpha) alpha = sc;
		}
		return alpha;
	}

	private int search(int depth, int alpha, int beta, int ply) {
		if ((++nodes & 1023) == 0 && System.currentTimeMillis() > deadline) timeUp = true;
		if (timeUp) return 0;
		boolean chk = inCheck(white);
		if (chk) depth++;
		if (depth <= 0) return quiesce(alpha, beta, 0);
		List<Move> ms = pseudo();
		ms.sort((x, y) -> order(y) - order(x));
		boolean me = white;
		int legal = 0;
		for (Move m : ms) {
			ChessGame g = copy();
			g.make(m);
			if (g.inCheck(me)) continue;
			legal++;
			int sc = -g.search(depth - 1, -beta, -alpha, ply + 1);
			if (timeUp) return 0;
			if (sc >= beta) return beta;
			if (sc > alpha) alpha = sc;
		}
		if (legal == 0) return chk ? -100000 + ply : 0;
		return alpha;
	}

	/** diff 0..3. Лёгкий: смотрит на 1 ход и часто ошибается; максимум: глубокий поиск с ограничением по времени. */
	public Move bestMove(int diff, Random rnd) {
		List<Move> ms = legal();
		if (ms.isEmpty()) return null;
		if (ms.size() == 1) return ms.get(0);
		if (diff == 0 && rnd.nextFloat() < 0.35f) return ms.get(rnd.nextInt(ms.size()));
		int[] depths = {1, 2, 3, 5};
		long[] budget = {150, 500, 1500, 3500};
		deadline = System.currentTimeMillis() + budget[diff];
		timeUp = false;
		nodes = 0;
		Move best = ms.get(0);
		List<Move> ordered = new ArrayList<>(ms);
		ordered.sort((x, y) -> order(y) - order(x));
		for (int d = 1; d <= depths[diff]; d++) {
			Move bm = null;
			int alpha = -1000000;
			for (Move m : ordered) {
				ChessGame g = copy();
				g.make(m);
				int sc = -g.search(d - 1, -1000000, -alpha, 1);
				if (diff <= 1) sc += rnd.nextInt(diff == 0 ? 60 : 15);
				if (timeUp) break;
				if (sc > alpha || bm == null) {
					alpha = sc;
					bm = m;
				}
			}
			if (timeUp) break;
			if (bm != null) {
				best = bm;
				ordered.remove(bm);
				ordered.add(0, bm);
			}
		}
		return best;
	}
}
