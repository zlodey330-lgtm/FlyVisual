package com.flyvisual.arcade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Бот для дурака. Уровни: 0 лёгкий (случайный), 1 средний (экономит козыри),
 * 2 сложный (считает карты, осторожнее с козырями), 3 максимум (выборка скрытых карт соперника и розыгрыши партии).
 * Ход: {тип, a, b}: 0 выложить a, 1 отбить стол b картой a, 2 перевести a, 3 взять, 4 бито/всё.
 */
public final class DurakBot {
	private DurakBot() {
	}

	public static void apply(DurakGame g, int[] m) {
		switch (m[0]) {
			case 0 -> g.attack(m[1]);
			case 1 -> g.beat(m[2], m[1]);
			case 2 -> g.transfer(m[1]);
			case 3 -> g.take();
			default -> g.finishBout();
		}
	}

	public static List<int[]> legal(DurakGame g) {
		List<int[]> out = new ArrayList<>();
		int who = g.turnOf();
		List<Integer> hand = g.hands.get(who);
		if (g.phase == DurakGame.DEFEND) {
			out.add(new int[]{3, 0, 0});
			for (int c : hand) {
				if (g.canTransfer(c)) out.add(new int[]{2, c, 0});
				for (int i = 0; i < g.attacks.size(); i++) if (g.canBeat(i, c)) out.add(new int[]{1, c, i});
			}
		} else {
			for (int c : hand) if (g.canAttackWith(c)) out.add(new int[]{0, c, 0});
			if (!g.attacks.isEmpty() && (g.phase == DurakGame.TAKING || g.canPass())) out.add(new int[]{4, 0, 0});
		}
		return out;
	}

	public static int[] choose(DurakGame g, int level, Random r, long budgetMs) {
		if (level >= 2) {
			List<int[]> lg = legal(g);
			if (lg.size() > 1) return monteCarlo(g, lg, r, budgetMs);
			if (lg.size() == 1) return lg.get(0);
		}
		return heuristic(g, level, r);
	}

	/** Эвристика: level 0..2. */
	public static int[] heuristic(DurakGame g, int level, Random r) {
		int who = g.turnOf();
		List<Integer> hand = g.hands.get(who);
		if (g.phase == DurakGame.DEFEND) return defend(g, who, hand, level, r);
		List<Integer> cand = new ArrayList<>();
		for (int c : hand) if (g.canAttackWith(c)) cand.add(c);
		if (g.attacks.isEmpty()) {
			if (cand.isEmpty()) return new int[]{4, 0, 0};
			if (level == 0) return new int[]{0, cand.get(r.nextInt(cand.size())), 0};
			int best = cand.get(0);
			double bs = 1e9;
			for (int c : cand) {
				int same = 0;
				for (int h : hand) if (DurakGame.rank(h) == DurakGame.rank(c) && DurakGame.suit(h) != 4) same++;
				double sc = g.value(c) - (same - 1) * 3.0 + (level >= 2 && g.deck.isEmpty() ? 0 : 0);
				if (sc < bs) {
					bs = sc;
					best = c;
				}
			}
			return new int[]{0, best, 0};
		}
		if (cand.isEmpty()) return new int[]{4, 0, 0};
		if (level == 0) {
			if (r.nextInt(2) == 0) return new int[]{4, 0, 0};
			return new int[]{0, cand.get(r.nextInt(cand.size())), 0};
		}
		boolean taking = g.phase == DurakGame.TAKING;
		int best = -1;
		for (int c : cand) {
			if (g.isTrump(c) && !(g.deck.isEmpty() && taking)) continue;
			if (!taking && DurakGame.rank(c) > 10 && !g.deck.isEmpty()) continue;
			if (best < 0 || g.value(c) < g.value(best)) best = c;
		}
		if (best < 0) return new int[]{4, 0, 0};
		// подкидывать, когда у защитника в руке почти пусто, бессмысленно только если он уже отбился
		return new int[]{0, best, 0};
	}

	private static int[] defend(DurakGame g, int who, List<Integer> hand, int level, Random r) {
		// перевод
		if (g.rules.transfer && level >= 1) {
			int best = -1;
			for (int c : hand) {
				if (g.canTransfer(c) && (!g.isTrump(c) || g.deck.isEmpty())) {
					if (best < 0 || g.value(c) < g.value(best)) best = c;
				}
			}
			if (best >= 0 && (level == 1 || g.hands.get(g.attacker).size() > g.attacks.size() + 1 || r.nextInt(3) > 0)) {
				return new int[]{2, best, 0};
			}
		} else if (g.rules.transfer && r.nextInt(5) == 0) {
			for (int c : hand) if (g.canTransfer(c)) return new int[]{2, c, 0};
		}
		List<Integer> un = new ArrayList<>();
		for (int i = 0; i < g.attacks.size(); i++) if (g.beats.get(i) == 0) un.add(i);
		if (level == 0) {
			if (r.nextInt(4) == 0 && g.beatenCount() == 0) return new int[]{3, 0, 0};
			List<int[]> opts = new ArrayList<>();
			for (int i : un) for (int c : hand) if (g.canBeat(i, c)) opts.add(new int[]{1, c, i});
			if (opts.isEmpty()) return new int[]{3, 0, 0};
			return opts.get(r.nextInt(opts.size()));
		}
		// жадный план: каждую карту отбиваем самой слабой подходящей
		List<Integer> pool = new ArrayList<>(hand);
		pool.sort((a, b) -> Integer.compare(g.value(a), g.value(b)));
		int[] plan = new int[un.size()];
		boolean ok = true;
		int maxTrumpRank = 0;
		boolean usesTrump = false;
		int idxFirst = -1;
		// сначала самые сильные карты стола
		List<Integer> order = new ArrayList<>(un);
		order.sort((a, b) -> Integer.compare(g.value(g.attacks.get(b)), g.value(g.attacks.get(a))));
		int k = 0;
		int[] firstMove = null;
		for (int i : order) {
			int pick = -1;
			for (int c : pool) {
				if (g.beats(g.attacks.get(i), c)) {
					pick = c;
					break;
				}
			}
			if (pick < 0) {
				ok = false;
				break;
			}
			pool.remove((Integer) pick);
			if (g.isTrump(pick) && !g.isTrump(g.attacks.get(i))) {
				usesTrump = true;
				maxTrumpRank = Math.max(maxTrumpRank, DurakGame.suit(pick) == 4 ? 20 : DurakGame.rank(pick));
			}
			if (firstMove == null) firstMove = new int[]{1, pick, i};
			k++;
		}
		if (!ok) return new int[]{3, 0, 0};
		if (g.beatenCount() == 0 && !g.deck.isEmpty() && usesTrump) {
			int thr = level >= 2 ? 10 : 12;
			int cardsHeld = hand.size();
			boolean lowAttack = true;
			for (int i : un) if (DurakGame.rank(g.attacks.get(i)) > 10) lowAttack = false;
			if (maxTrumpRank >= thr && lowAttack && (level == 1 || cardsHeld < 10)) return new int[]{3, 0, 0};
			if (level >= 2 && un.size() >= 3 && maxTrumpRank >= 8) return new int[]{3, 0, 0};
		}
		// отбиваем первой по порядку картой (порядок плана), без привязки к позиции
		return firstMove;
	}

	/** Определёнными картами соперника случайно подбираем скрытое и играем партию до конца. */
	private static int[] monteCarlo(DurakGame g, List<int[]> moves, Random r, long budgetMs) {
		int who = g.turnOf();
		int opp = 1 - who;
		List<Integer> unseen = new ArrayList<>();
		List<Integer> known = new ArrayList<>();
		boolean[] seen = new boolean[500];
		for (int c : g.hands.get(who)) seen[c] = true;
		for (int c : g.discard) seen[c] = true;
		for (int c : g.attacks) seen[c] = true;
		for (int c : g.beats) if (c != 0) seen[c] = true;
		if (opp == DurakGame.PLAYER) {
			for (int c : g.takenByPlayer) {
				if (!seen[c]) {
					known.add(c);
					seen[c] = true;
				}
			}
		}
		if (g.deck.isEmpty() && !seen[g.trumpCard]) {
			known.add(g.trumpCard);
			seen[g.trumpCard] = true;
		}
		if (!g.deck.isEmpty()) seen[g.trumpCard] = true;
		List<Integer> all = new ArrayList<>();
		for (int s = 0; s < 4; s++) for (int rk = g.rules.big ? 2 : 6; rk <= 14; rk++) all.add(s * 100 + rk);
		if (g.rules.jokers) {
			all.add(401);
			all.add(402);
		}
		for (int c : all) if (!seen[c]) unseen.add(c);
		int oppSize = g.hands.get(opp).size();
		int hiddenOpp = oppSize - known.size();
		int deckHidden = g.deck.size() - (g.deck.isEmpty() ? 0 : 1);
		if (hiddenOpp < 0 || hiddenOpp + deckHidden != unseen.size()) return heuristic(g, 2, r);
		double[] score = new double[moves.size()];
		int[] cnt = new int[moves.size()];
		long end = System.currentTimeMillis() + budgetMs;
		int round = 0;
		int minRounds = 6;
		while (round < minRounds || System.currentTimeMillis() < end) {
			round++;
			if (round > 4000) break;
			Collections.shuffle(unseen, r);
			DurakGame base = g.copy();
			List<Integer> oh = base.hands.get(opp);
			oh.clear();
			oh.addAll(known);
			for (int i = 0; i < hiddenOpp; i++) oh.add(unseen.get(i));
			base.deck.clear();
			for (int i = hiddenOpp; i < unseen.size(); i++) base.deck.add(unseen.get(i));
			if (g.deck.size() > 0) base.deck.add(g.trumpCard);
			for (int mi = 0; mi < moves.size(); mi++) {
				DurakGame sim = base.copy();
				apply(sim, moves.get(mi));
				int steps = 0;
				while (!sim.over() && steps++ < 160) {
					int[] m = heuristic(sim, 1, r);
					apply(sim, m);
				}
				double res;
				if (sim.winner == who) res = 1;
				else if (sim.winner == 2) res = 0.5;
				else if (!sim.over()) res = 0.5;
				else res = 0;
				score[mi] += res;
				cnt[mi]++;
			}
		}
		int bi = 0;
		double bs = -1;
		for (int i = 0; i < moves.size(); i++) {
			double s = cnt[i] == 0 ? 0 : score[i] / cnt[i];
			if (s > bs + 1e-9) {
				bs = s;
				bi = i;
			}
		}
		return moves.get(bi);
	}
}
