package com.flyvisual.arcade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Дурак для двоих (игрок и бот): подкидной, переводной, колода 36/52, рука 4 или 6 карт, два джокера.
 * Карта кодируется числом: масть*100 + ранг (масти 0..3, ранги 2..14), джокеры: 401 и 402.
 * Джокер — козырь старше любого козыря; джокера бьёт только старший джокер.
 */
public final class DurakGame {
	public static final class Rules {
		public boolean transfer;
		public boolean jokers;
		public boolean big;       // колода 52 вместо 36
		public int hand = 6;
	}

	public static final int PLAYER = 0, BOT = 1;
	public static final int ATTACK = 0, DEFEND = 1, TAKING = 2, OVER = 3;

	public final Rules rules;
	public final List<Integer> deck = new ArrayList<>();
	public final List<Integer> discard = new ArrayList<>();
	public final List<List<Integer>> hands = new ArrayList<>();
	public final List<Integer> attacks = new ArrayList<>();
	public final List<Integer> beats = new ArrayList<>();
	public int trump;
	public int trumpCard;
	public int attacker, phase;
	/** -1 идёт, 0 победил игрок, 1 победил бот, 2 ничья. */
	public int winner = -1;
	public String lastEvent = "";
	/** Карты, которые противник гарантированно держит (он их взял). */
	public final List<Integer> takenByPlayer = new ArrayList<>();

	public DurakGame(Rules r, Random rnd) {
		rules = r;
		List<Integer> all = new ArrayList<>();
		for (int s = 0; s < 4; s++) for (int rk = r.big ? 2 : 6; rk <= 14; rk++) all.add(s * 100 + rk);
		if (r.jokers) {
			all.add(401);
			all.add(402);
		}
		do {
			Collections.shuffle(all, rnd);
		} while (suit(all.get(0)) == 4 || r.jokers && suit(all.get(all.size() - 1)) == 4);
		deck.addAll(all);
		trumpCard = deck.get(deck.size() - 1);
		trump = suit(trumpCard);
		hands.add(new ArrayList<>());
		hands.add(new ArrayList<>());
		for (int i = 0; i < r.hand; i++) {
			hands.get(0).add(draw());
			hands.get(1).add(draw());
		}
		attacker = lowestTrumpOwner();
		phase = ATTACK;
		sortHands();
	}

	private DurakGame(DurakGame o) {
		rules = o.rules;
		deck.addAll(o.deck);
		discard.addAll(o.discard);
		hands.add(new ArrayList<>(o.hands.get(0)));
		hands.add(new ArrayList<>(o.hands.get(1)));
		attacks.addAll(o.attacks);
		beats.addAll(o.beats);
		trump = o.trump;
		trumpCard = o.trumpCard;
		attacker = o.attacker;
		phase = o.phase;
		winner = o.winner;
		takenByPlayer.addAll(o.takenByPlayer);
	}

	public DurakGame copy() {
		return new DurakGame(this);
	}

	private int lowestTrumpOwner() {
		int best = 99, who = 0;
		for (int p = 0; p < 2; p++) {
			for (int c : hands.get(p)) {
				if (suit(c) == trump && rank(c) < best) {
					best = rank(c);
					who = p;
				}
			}
		}
		return who;
	}

	public static int suit(int c) {
		return c / 100;
	}

	public static int rank(int c) {
		return c % 100;
	}

	public boolean isTrump(int c) {
		return suit(c) == trump || suit(c) == 4;
	}

	private int draw() {
		return deck.remove(0);
	}

	public void sortHands() {
		for (List<Integer> h : hands) h.sort((a, b) -> Integer.compare(value(a), value(b)));
	}

	/** Сила карты для сортировки и оценок: козыри выше всех, джокеры выше козырей. */
	public int value(int c) {
		if (suit(c) == 4) return 100 + rank(c);
		return (suit(c) == trump ? 30 : 0) + rank(c);
	}

	public int defender() {
		return 1 - attacker;
	}

	public boolean beats(int a, int d) {
		if (suit(a) == 4) return suit(d) == 4 && rank(d) > rank(a);
		if (suit(d) == 4) return true;
		if (suit(d) == suit(a)) return rank(d) > rank(a);
		return suit(d) == trump;
	}

	public int unbeaten() {
		int n = 0;
		for (int b : beats) if (b == 0) n++;
		return n;
	}

	public int beatenCount() {
		return attacks.size() - unbeaten();
	}

	private int limit() {
		return Math.min(6, hands.get(defender()).size() + beatenCount());
	}

	public boolean rankOnTable(int c) {
		if (attacks.isEmpty()) return true;
		for (int i = 0; i < attacks.size(); i++) {
			if (rank(attacks.get(i)) == rank(c) && suit(c) != 4 && suit(attacks.get(i)) != 4) return true;
			if (beats.get(i) != 0 && rank(beats.get(i)) == rank(c) && suit(c) != 4 && suit(beats.get(i)) != 4) return true;
		}
		return false;
	}

	/** Можно ли атакующему выложить (подкинуть) карту. */
	public boolean canAttackWith(int c) {
		if (phase != ATTACK && phase != TAKING) return false;
		if (!hands.get(attacker).contains(c)) return false;
		if (attacks.size() >= limit()) return false;
		return attacks.isEmpty() || rankOnTable(c);
	}

	public boolean canBeat(int tableIndex, int c) {
		return phase == DEFEND && beats.get(tableIndex) == 0 && hands.get(defender()).contains(c) && beats(attacks.get(tableIndex), c);
	}

	/** Перевод: нет ни одной отбитой карты, карта того же ранга, у нового защитника хватает карт. */
	public boolean canTransfer(int c) {
		if (!rules.transfer || phase != DEFEND || beatenCount() > 0 || attacks.isEmpty()) return false;
		if (suit(c) == 4 || !hands.get(defender()).contains(c)) return false;
		int r = rank(c);
		for (int a : attacks) if (suit(a) == 4 || rank(a) != r) return false;
		return attacks.size() + 1 <= Math.min(6, hands.get(attacker).size());
	}

	public boolean canPass() {
		return phase == ATTACK && !attacks.isEmpty() && unbeaten() == 0;
	}

	public boolean canAdd() {
		if (phase != ATTACK && phase != TAKING) return false;
		for (int c : hands.get(attacker)) if (canAttackWith(c)) return true;
		return false;
	}

	public void attack(int c) {
		hands.get(attacker).remove((Integer) c);
		attacks.add(c);
		beats.add(0);
		if (phase == ATTACK) phase = DEFEND;
		lastEvent = (attacker == PLAYER ? "Ты ходишь" : "Бот ходит");
		checkAuto();
	}

	public void beat(int tableIndex, int c) {
		hands.get(defender()).remove((Integer) c);
		beats.set(tableIndex, c);
		if (unbeaten() == 0) phase = ATTACK;
		checkAuto();
	}

	public void transfer(int c) {
		int d = defender();
		hands.get(d).remove((Integer) c);
		attacks.add(c);
		beats.add(0);
		// перевёл защитник: теперь он атакующий, а защищается прежний атакующий
		attacker = d;
		phase = DEFEND;
		lastEvent = (d == PLAYER ? "Ты перевёл" : "Бот перевёл");
	}

	/** Защитник берёт: атакующий может подкинуть ещё. */
	public void take() {
		phase = TAKING;
		lastEvent = defender() == PLAYER ? "Ты берёшь" : "Бот берёт";
		checkAuto();
	}

	/** Атакующий закончил: «Бито» или «Всё». */
	public void finishBout() {
		boolean took = phase == TAKING;
		int d = defender();
		if (took) lastEvent = d == PLAYER ? "Ты взял карты" : "Бот взял карты";
		if (took) {
			for (int i = 0; i < attacks.size(); i++) {
				hands.get(d).add(attacks.get(i));
				if (beats.get(i) != 0) hands.get(d).add(beats.get(i));
			}
			if (d == PLAYER) {
				for (int a : attacks) takenByPlayer.add(a);
				for (int b : beats) if (b != 0) takenByPlayer.add(b);
			}
		} else {
			for (int i = 0; i < attacks.size(); i++) {
				discard.add(attacks.get(i));
				if (beats.get(i) != 0) discard.add(beats.get(i));
			}
			takenByPlayer.removeIf(discard::contains);
			lastEvent = "Бито";
		}
		attacks.clear();
		beats.clear();
		refill(attacker);
		refill(d);
		if (!took) attacker = d;
		phase = ATTACK;
		takenByPlayer.removeIf(c -> !hands.get(PLAYER).contains(c));
		sortHands();
		checkEnd();
	}

	private void refill(int p) {
		List<Integer> h = hands.get(p);
		while (h.size() < rules.hand && !deck.isEmpty()) h.add(draw());
	}

	/** Автозавершение: подкидывать нечем — раунд кончается. */
	private void checkAuto() {
		if (phase == OVER) return;
		if ((phase == ATTACK && unbeaten() == 0 && !attacks.isEmpty() && !canAdd()) || (phase == TAKING && !canAdd())) {
			finishBout();
		}
	}

	private void checkEnd() {
		if (!deck.isEmpty()) return;
		boolean e0 = hands.get(0).isEmpty(), e1 = hands.get(1).isEmpty();
		if (e0 && e1) winner = 2;
		else if (e0) winner = PLAYER;
		else if (e1) winner = BOT;
		if (winner >= 0) phase = OVER;
	}

	public boolean over() {
		return phase == OVER;
	}

	/** Чей сейчас ход. */
	public int turnOf() {
		return switch (phase) {
			case DEFEND -> defender();
			default -> attacker;
		};
	}
}
