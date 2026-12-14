package com.flyvisual.gui.arcade;

import com.flyvisual.arcade.ArcadeStore;
import com.flyvisual.arcade.DurakBot;
import com.flyvisual.arcade.DurakGame;
import com.flyvisual.gui.MenuStyles;
import com.flyvisual.gui.UiShapes;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Дурак против бота: подкидной, переводной, колода 36/52, рука 4 или 6, джокеры. Настройки перед партией, анимация карт. */
public class DurakScreen extends ArcadeBase {
	private static final String GAME = "durak";
	private static final String[] DIFF_SUB = {"Играет почти наугад", "Экономит козыри", "Просчитывает ходы", "Угадывает твои карты"};
	private static final String[] PRE_NAMES = {"Классический", "Переводной", "На 4 карты", "С джокерами", "Перевод+джокеры", "Колода 52"};
	private static final String[] PRE_SUB = {"36 карт, по 6", "Можно переводить", "В руке по 4", "+2 старших козыря", "Всё сразу", "52 карты, по 6"};
	// transfer, jokers, big, hand4
	private static final boolean[][] PRE = {{false, false, false, false}, {true, false, false, false}, {false, false, false, true},
			{false, true, false, false}, {true, true, false, false}, {false, false, true, false}};

	private static final class Saved {
		DurakGame g;
		int diff, moves;
		long elapsed;
	}

	private static Saved saved;
	private static boolean fTransfer, fJokers, fBig, fHand4;
	private static int diff = 1;

	private DurakGame g;
	private boolean playing, over;
	private ArcadeStore.Reward reward;
	private int playerMoves;
	private long carriedMs, startMs;
	private int pending = -1;
	private String resultText = "";
	private final Random rnd = new Random();
	private volatile int[] botMove;
	private boolean thinking;
	private long nextAt;
	private final Map<Integer, long[]> appear = new HashMap<>();
	private final List<Ghost> ghosts = new ArrayList<>();
	private final float[] handHover = new float[80];
	private long lastNs = System.nanoTime();
	private float dt;

	private static final class Ghost {
		int card;
		float x0, y0, x1, y1;
		long t0;
	}

	// раскладка
	private int cw, ch, tableX, tableY, slotW, slotH, handX0, handW, handY, deckX, deckY, botY, rightX, rightW, panelX, panelY, panelW, panelH;

	/** preset: 0 классический, 1 переводной, -1 оставить прошлые настройки. */
	public DurakScreen(Screen parent, int preset) {
		super(parent, "Дурак");
		if (preset >= 0) applyPreset(preset);
	}

	private static void applyPreset(int i) {
		fTransfer = PRE[i][0];
		fJokers = PRE[i][1];
		fBig = PRE[i][2];
		fHand4 = PRE[i][3];
	}

	private static boolean presetMatches(int i) {
		return fTransfer == PRE[i][0] && fJokers == PRE[i][1] && fBig == PRE[i][2] && fHand4 == PRE[i][3];
	}

	private void start() {
		DurakGame.Rules r = new DurakGame.Rules();
		r.transfer = fTransfer;
		r.jokers = fJokers;
		r.big = fBig;
		r.hand = fHand4 ? 4 : 6;
		g = new DurakGame(r, rnd);
		playing = true;
		over = false;
		reward = null;
		playerMoves = 0;
		carriedMs = 0;
		startMs = System.currentTimeMillis();
		pending = -1;
		resetAnim();
		saved = null;
	}

	private void resume() {
		Saved s = saved;
		if (s == null) return;
		g = s.g;
		diff = s.diff;
		playerMoves = s.moves;
		carriedMs = s.elapsed;
		startMs = System.currentTimeMillis();
		playing = true;
		over = false;
		pending = -1;
		saved = null;
		resetAnim();
	}

	private void resetAnim() {
		appear.clear();
		ghosts.clear();
		thinking = false;
		botMove = null;
		nextAt = System.currentTimeMillis() + 700;
	}

	@Override
	public void close() {
		if (playing && !over && g != null) {
			Saved s = new Saved();
			s.g = g;
			s.diff = diff;
			s.moves = playerMoves;
			s.elapsed = carriedMs + System.currentTimeMillis() - startMs;
			saved = s;
		}
		super.close();
	}

	// ------------------------------------------------------------------ действия

	private void perform(int[] m, boolean byPlayer) {
		List<Integer> pa = new ArrayList<>(g.attacks), pb = new ArrayList<>(g.beats);
		int defender = g.defender();
		boolean taking = g.phase == DurakGame.TAKING;
		long now = System.currentTimeMillis();
		int actor = byPlayer ? 0 : 1;
		if (m[0] == 0) {
			pa.add(m[1]);
			pb.add(0);
			appear.put(m[1], new long[]{now, actor});
		} else if (m[0] == 1) {
			pb.set(m[2], m[1]);
			appear.put(m[1], new long[]{now, actor});
		} else if (m[0] == 2) {
			pa.add(m[1]);
			pb.add(0);
			appear.put(m[1], new long[]{now, actor});
		}
		boolean tookNow = taking || m[0] == 3;
		int dd = defender;
		DurakBot.apply(g, m);
		if (!pa.isEmpty() && g.attacks.isEmpty()) {
			for (int i = 0; i < pa.size(); i++) {
				addGhost(pa.get(i), i, false, tookNow, dd);
				if (pb.get(i) != 0) addGhost(pb.get(i), i, true, tookNow, dd);
			}
		}
		pending = -1;
		nextAt = now + 650;
		if (g.over()) finishGame(g.winner == DurakGame.PLAYER ? 1 : g.winner == DurakGame.BOT ? -1 : 0);
	}

	private void addGhost(int card, int slot, boolean beaten, boolean took, int defender) {
		Ghost gh = new Ghost();
		gh.card = card;
		int[] p = slotPos(slot);
		gh.x0 = p[0] + (beaten ? cw * 0.3f : 0);
		gh.y0 = p[1] + (beaten ? ch * 0.16f : 0);
		if (took) {
			gh.x1 = panelX + panelW / 2f;
			gh.y1 = defender == DurakGame.PLAYER ? panelY + panelH : panelY - ch;
		} else {
			gh.x1 = panelX + 20;
			gh.y1 = gh.y0 - 20;
		}
		gh.t0 = System.currentTimeMillis();
		ghosts.add(gh);
	}

	private void finishGame(int result) {
		over = true;
		long ms = carriedMs + System.currentTimeMillis() - startMs;
		reward = ArcadeStore.finishGame(GAME, diff, result, playerMoves, 4, ms);
		resultText = result > 0 ? "Бот остался в дураках!" : result < 0 ? "Ты остался в дураках" : "Ничья";
		saved = null;
	}

	private List<Integer> targets(int c) {
		List<Integer> t = new ArrayList<>();
		for (int i = 0; i < g.attacks.size(); i++) if (g.canBeat(i, c)) t.add(i);
		return t;
	}

	private boolean playerCanAct() {
		return playing && !over && g.turnOf() == DurakGame.PLAYER;
	}

	private boolean playable(int c) {
		if (!playerCanAct()) return false;
		if (g.phase == DurakGame.DEFEND) return !targets(c).isEmpty() || g.canTransfer(c);
		return g.attacker == DurakGame.PLAYER && g.canAttackWith(c);
	}

	private void clickCard(int idx) {
		if (!playerCanAct()) return;
		List<Integer> hand = g.hands.get(0);
		if (idx >= hand.size()) return;
		int c = hand.get(idx);
		if (g.phase != DurakGame.DEFEND) {
			if (g.canAttackWith(c)) {
				playerMoves++;
				perform(new int[]{0, c, 0}, true);
			}
			return;
		}
		if (pending == c) {
			pending = -1;
			return;
		}
		List<Integer> t = targets(c);
		boolean tr = g.canTransfer(c);
		if (t.size() == 1 && !tr) {
			playerMoves++;
			perform(new int[]{1, c, t.get(0)}, true);
		} else if (t.isEmpty() && tr) {
			playerMoves++;
			perform(new int[]{2, c, 0}, true);
		} else if (!t.isEmpty() || tr) {
			pending = c;
		}
	}

	// ------------------------------------------------------------------ раскладка и позиции

	private void layout() {
		panelW = Math.min(width - 16, 680);
		panelH = Math.min(height - 16, 390);
		panelX = (width - panelW) / 2;
		panelY = (height - panelH) / 2;
		ch = Math.max(34, Math.min(68, (panelH - 96) * 10 / 36));
		cw = ch * 7 / 10;
		rightW = 118;
		rightX = panelX + panelW - rightW - 10;
		deckX = panelX + 14;
		deckY = panelY + panelH / 2 - ch / 2 - 6;
		slotW = cw + Math.max(8, cw / 3);
		slotH = ch + 6;
		int tw = 3 * slotW + 2 * 12;
		int midL = panelX + 14 + cw + 30, midR = rightX - 8;
		tableX = midL + (midR - midL - tw) / 2;
		tableY = panelY + 38 + ch * 6 / 10 + 8;
		handX0 = midL;
		handW = midR - midL;
		handY = panelY + panelH - ch - 12;
		botY = panelY + 30;
	}

	private int[] slotPos(int i) {
		return new int[]{tableX + (i % 3) * (slotW + 12), tableY + (i / 3) * (slotH + 6)};
	}

	// ------------------------------------------------------------------ рисование

	@Override
	public void render(DrawContext c, int mx, int my, float delta) {
		beginFrame(mx, my);
		long nowNs = System.nanoTime();
		dt = Math.min(0.05f, (nowNs - lastNs) / 1.0e9f);
		lastNs = nowNs;
		if (!playing) {
			renderSetup(c);
			return;
		}
		layout();
		stepBot();
		dim(c);
		int acc = MenuStyles.accent();
		UiShapes.roundRect(c, panelX - 1, panelY - 1, panelW + 2, panelH + 2, 9, UiShapes.mulA(acc, 0.3f));
		UiShapes.roundRect(c, panelX, panelY, panelW, panelH, 8, MenuStyles.panel());
		// стол
		UiShapes.roundRect(c, panelX + 8, panelY + 26 + ch * 6 / 10, panelW - 16 - rightW - 14, panelH - 40 - ch * 6 / 10 - ch - 6, 8, 0x40000000);
		text(c, "Дурак", panelX + 14, panelY + 10, MenuStyles.text(), 1.3f);
		c.drawText(textRenderer, variantText(), panelX + 80, panelY + 13, MenuStyles.textDim(), false);
		xpBadge(c, panelX + panelW - 12, panelY + 9);
		drawBotHand(c);
		drawDeck(c);
		drawTable(c);
		drawGhosts(c);
		drawHand(c);
		drawControls(c);
		if (over) drawResult(c);
	}

	private String variantText() {
		DurakGame.Rules r = g.rules;
		StringBuilder sb = new StringBuilder(r.transfer ? "Переводной" : "Подкидной");
		if (r.jokers) sb.append(" · джокеры");
		sb.append(" · ").append(r.big ? 52 : 36).append(r.jokers ? "+2" : "").append(" карт · по ").append(r.hand);
		sb.append(" · ").append(ArcadeStore.DIFF_NAMES[diff]);
		return sb.toString();
	}

	private static String rankStr(int c) {
		int r = DurakGame.rank(c);
		return switch (r) {
			case 11 -> "В";
			case 12 -> "Д";
			case 13 -> "К";
			case 14 -> "Т";
			default -> Integer.toString(r);
		};
	}

	private static int suitColor(int suit) {
		return suit == 1 || suit == 2 ? 0xFFD3343C : 0xFF1B1E29;
	}

	private void drawCardFace(DrawContext c, int code, int x, int y, int w, int h, boolean trump, float dim, boolean glow) {
		int acc = MenuStyles.accent();
		if (glow) UiShapes.roundRect(c, x - 2, y - 2, w + 4, h + 4, 6, UiShapes.mulA(acc, 0.85f));
		UiShapes.roundRect(c, x + 1, y + 2, w, h, 4, 0x55000000);
		UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 5, trump ? 0xFFE2B341 : 0xFF14161C);
		int suit = DurakGame.suit(code);
		float s = Math.max(0.7f, w / 38f);
		if (suit == 4) {
			boolean big = DurakGame.rank(code) == 2;
			UiShapes.roundRect(c, x, y, w, h, 4, big ? 0xFF2D1B55 : 0xFF3B2347);
			UiShapes.roundRect(c, x + 2, y + 2, w - 4, h / 2, 3, 0x22FFFFFF);
			int sz = w * 3 / 5;
			SuitArt.star(c, x + (w - sz) / 2, y + (h - sz) / 2 - 2, sz, big ? 0xFFFFD25A : 0xFFFF8AD0);
			text(c, "JK", x + 3, y + 3, 0xFFFFFFFF, s * 0.85f);
			centerText(c, big ? "Ст" : "Мл", x + w / 2, y + h - (int) (9 * s) - 2, 0xFFE8E0F8, s * 0.8f);
		} else {
			UiShapes.roundRect(c, x, y, w, h, 4, 0xFFF4F0E8);
			UiShapes.roundRect(c, x + 1, y + 1, w - 2, h / 3, 3, 0x30FFFFFF);
			int col = suitColor(suit);
			text(c, rankStr(code), x + 3, y + 3, col, s);
			SuitArt.draw(c, suit, x + 3, y + 3 + (int) (9 * s), (int) (6 * s) + 1, col);
			int sz = (int) (w * 0.52f);
			SuitArt.draw(c, suit, x + (w - sz) / 2, y + h / 2 - sz / 2 + 2, sz, col);
			String rs = rankStr(code);
			text(c, rs, x + w - 3 - (int) (textRenderer.getWidth(rs) * s), y + h - 3 - (int) (8 * s), col, s);
		}
		if (dim > 0f) UiShapes.roundRect(c, x, y, w, h, 4, ((int) (dim * 150) << 24));
	}

	private void drawCardBack(DrawContext c, int x, int y, int w, int h) {
		int acc = MenuStyles.accent();
		UiShapes.roundRect(c, x + 1, y + 2, w, h, 4, 0x55000000);
		UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 5, 0xFF14161C);
		UiShapes.roundRect(c, x, y, w, h, 4, UiShapes.lerp(0xFF20232E, acc, 0.35f));
		UiShapes.roundRect(c, x + 3, y + 3, w - 6, h - 6, 3, UiShapes.lerp(0xFF20232E, acc, 0.6f));
		int d = Math.max(6, w / 2);
		SuitArt.draw(c, 2, x + (w - d) / 2, y + (h - d) / 2, d, 0xAAFFFFFF);
	}

	private void drawBotHand(DrawContext c) {
		int n = g.hands.get(1).size();
		int bh = ch * 6 / 10;
		int step = n <= 1 ? 0 : Math.min(cw * 6 / 10, Math.max(3, (handW - cw) / (n - 1)));
		int total = cw + step * (n - 1);
		int x0 = handX0 + (handW - total) / 2;
		c.enableScissor(0, panelY, width, botY + bh);
		for (int i = 0; i < n; i++) drawCardBack(c, x0 + i * step, botY + 4 - ch * 4 / 10, cw, ch);
		c.disableScissor();
		String t = "Бот: " + n;
		c.drawText(textRenderer, t, handX0, botY + bh - 8, MenuStyles.textDim(), false);
	}

	private void drawDeck(DrawContext c) {
		int acc = MenuStyles.accent();
		int trumpSuit = g.trump;
		if (!g.deck.isEmpty()) {
			drawCardFace(c, g.trumpCard, deckX + cw / 3 + 8, deckY + ch / 3, cw, ch, true, 0f, false);
			int layers = Math.min(4, 1 + g.deck.size() / 8);
			for (int i = layers - 1; i >= 0; i--) drawCardBack(c, deckX + i, deckY - i, cw, ch);
			centerText(c, Integer.toString(g.deck.size()), deckX + cw / 2, deckY + ch / 2 - 4, 0xFFFFFFFF, 1.0f);
		} else {
			UiShapes.roundRect(c, deckX - 1, deckY - 1, cw + 2, ch + 2, 5, UiShapes.mulA(acc, 0.25f));
			int sz = cw * 6 / 10;
			SuitArt.draw(c, trumpSuit, deckX + (cw - sz) / 2, deckY + ch / 2 - sz / 2, sz, suitColor(trumpSuit) == 0xFFD3343C ? 0xFFFF5A62 : 0xFFE6E9F2);
		}
		centerText(c, "Козырь", deckX + cw / 2 + 4, deckY + ch + 14, MenuStyles.textDim(), 0.9f);
		int sz = 9;
		SuitArt.draw(c, trumpSuit, deckX + cw / 2 + 4 - sz / 2, deckY + ch + 26, sz, suitColor(trumpSuit) == 0xFFD3343C ? 0xFFFF5A62 : 0xFFE6E9F2);
		c.drawText(textRenderer, "Бито: " + g.discard.size(), deckX, deckY + ch + 42, MenuStyles.textDim(), false);
	}

	private float[] appearPos(int card, int tx, int ty) {
		long[] a = appear.get(card);
		if (a == null) return new float[]{tx, ty, 1f};
		float t = smooth((System.currentTimeMillis() - a[0]) / 300f);
		if (t >= 1f) {
			appear.remove(card);
			return new float[]{tx, ty, 1f};
		}
		float fx = handX0 + handW / 2f - cw / 2f, fy = a[1] == 0 ? panelY + panelH : panelY + 10;
		return new float[]{fx + (tx - fx) * t, fy + (ty - fy) * t, t};
	}

	private void drawTable(DrawContext c) {
		boolean selecting = pending >= 0;
		if (selecting) hit(tableX - 10, tableY - 6, 3 * slotW + 44, 2 * slotH + 24, 2999);
		for (int i = 0; i < g.attacks.size() && i < 6; i++) {
			int[] p = slotPos(i);
			int a = g.attacks.get(i);
			float[] ap = appearPos(a, p[0], p[1]);
			boolean valid = selecting && g.canBeat(i, pending);
			if (valid) {
				boolean hv = hit(p[0] - 3, p[1] - 3, slotW + 6, slotH + 6, 2000 + i);
				UiShapes.roundRect(c, p[0] - 3, p[1] - 3, slotW + 6, slotH + 6, 7, UiShapes.mulA(MenuStyles.accent(), hv ? 0.55f : 0.28f));
			}
			drawCardFace(c, a, Math.round(ap[0]), Math.round(ap[1]), cw, ch, g.isTrump(a), 0f, false);
			int b = g.beats.get(i);
			if (b != 0) {
				float[] bp = appearPos(b, p[0] + cw * 3 / 10, p[1] + ch * 16 / 100);
				drawCardFace(c, b, Math.round(bp[0]), Math.round(bp[1]), cw, ch, g.isTrump(b), 0f, false);
			}
		}
	}

	private void drawGhosts(DrawContext c) {
		long now = System.currentTimeMillis();
		for (int i = ghosts.size() - 1; i >= 0; i--) {
			Ghost gh = ghosts.get(i);
			float t = (now - gh.t0) / 420f;
			if (t >= 1f) {
				ghosts.remove(i);
				continue;
			}
			float e = smooth(t);
			int x = Math.round(gh.x0 + (gh.x1 - gh.x0) * e), y = Math.round(gh.y0 + (gh.y1 - gh.y0) * e);
			drawCardFace(c, gh.card, x, y, cw, ch, g.isTrump(gh.card), e * 0.9f, false);
		}
	}

	private void drawHand(DrawContext c) {
		List<Integer> hand = g.hands.get(0);
		int n = hand.size();
		if (n == 0) return;
		int step = n <= 1 ? 0 : Math.min(cw + 4, Math.max(5, (handW - cw) / (n - 1)));
		int total = cw + step * (n - 1);
		int x0 = handX0 + (handW - total) / 2;
		boolean can = playerCanAct();
		for (int i = 0; i < n && i < handHover.length; i++) {
			int code = hand.get(i);
			int x = x0 + i * step;
			boolean ok = playable(code);
			int zw = i == n - 1 ? cw : step;
			boolean hv = hit(x, handY - 12, zw, ch + 12, 1000 + i);
			float target = (hv && ok ? 10f : 0f) + (code == pending ? 14f : 0f) + (ok && can ? 3f : 0f);
			handHover[i] += (target - handHover[i]) * Math.min(1f, dt * 14f);
			float[] ap = appearPos(code, x, Math.round(handY - handHover[i]));
			drawCardFace(c, code, Math.round(ap[0]), Math.round(ap[1]), cw, ch, g.isTrump(code), can && !ok ? 0.55f : 0f, ok && (hv || code == pending));
		}
		c.drawText(textRenderer, "Ты: " + n, handX0, handY - 14, MenuStyles.textDim(), false);
	}

	private void drawControls(DrawContext c) {
		int x = rightX, y = panelY + 34, w = rightW;
		UiShapes.roundRect(c, x, y, w, panelH - 46, 7, 0x30000000);
		String status;
		if (over) status = resultText;
		else if (!playerCanAct()) status = thinking || g.turnOf() == DurakGame.BOT ? "Бот думает…" : "…";
		else if (g.phase == DurakGame.DEFEND) status = pending >= 0 ? "Выбери карту на столе" + (g.canTransfer(pending) ? " или переведи" : "") : "Отбивайся или возьми";
		else if (g.phase == DurakGame.TAKING) status = "Бот берёт: подкинь или «Всё»";
		else if (g.attacks.isEmpty()) status = "Твой ход: выложи карту";
		else status = "Подкинь или «Бито»";
		wrap(c, status, x + 8, y + 8, w - 16, 0xFFFFFFFF);
		if (!g.lastEvent.isEmpty()) wrap(c, g.lastEvent, x + 8, y + 44, w - 16, MenuStyles.textDim());
		int by = y + 78;
		if (playerCanAct() && !over) {
			if (g.phase == DurakGame.DEFEND) {
				btn(c, x + 8, by, w - 16, 22, "Взять", 42, false);
				by += 28;
				if (pending >= 0 && g.canTransfer(pending)) {
					btn(c, x + 8, by, w - 16, 22, "Перевести", 43, true);
					by += 28;
				}
			} else if (g.phase == DurakGame.TAKING) {
				btn(c, x + 8, by, w - 16, 22, "Всё", 41, true);
				by += 28;
			} else if (g.canPass()) {
				btn(c, x + 8, by, w - 16, 22, "Бито", 40, true);
				by += 28;
			}
		}
		int bottom = panelY + panelH - 12 - 22;
		btn(c, x + 8, bottom - 28, w - 16, 22, "Сдаться", 44, false);
		btn(c, x + 8, bottom, w - 16, 22, "Выйти", 45, false);
		if (over) btn(c, x + 8, by, w - 16, 22, "Ещё раз", 46, true);
	}

	private void wrap(DrawContext c, String s, int x, int y, int w, int color) {
		List<net.minecraft.text.OrderedText> lines = textRenderer.wrapLines(net.minecraft.text.Text.literal(s), w);
		for (int i = 0; i < lines.size() && i < 4; i++) c.drawText(textRenderer, lines.get(i), x, y + i * 10, color, false);
	}

	private void drawResult(DrawContext c) {
		int w = 230, h = 92;
		int x = tableX + (3 * slotW + 24 - w) / 2, y = tableY + 10;
		UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.6f));
		UiShapes.roundRect(c, x, y, w, h, 8, 0xF0141620);
		centerText(c, resultText, x + w / 2, y + 12, 0xFFFFFFFF, 1.3f);
		String rw = reward == null ? "" : (reward.xp > 0 ? "+" + reward.xp + " XP" : "Опыт не начислен");
		centerText(c, rw, x + w / 2, y + 36, reward != null && reward.xp > 0 ? 0xFF8CFF9B : MenuStyles.textDim(), 1.1f);
		if (reward != null && !reward.note.isEmpty()) {
			String n = reward.note;
			if (textRenderer.getWidth(n) > w - 10) n = textRenderer.trimToWidth(n, w - 16) + "…";
			centerText(c, n, x + w / 2, y + 56, MenuStyles.textDim(), 0.9f);
		}
	}

	// ------------------------------------------------------------------ бот

	private void stepBot() {
		if (over || g.over() || g.turnOf() != DurakGame.BOT) return;
		long now = System.currentTimeMillis();
		if (!thinking && now >= nextAt) {
			thinking = true;
			botMove = null;
			final DurakGame snap = g.copy();
			final int lv = diff;
			final long budget = lv >= 3 ? 1400 : 120;
			Thread th = new Thread(() -> {
				int[] m;
				try {
					m = DurakBot.choose(snap, lv, new Random(), budget);
				} catch (Throwable t) {
					m = DurakBot.heuristic(snap, 1, new Random());
				}
				botMove = m;
			}, "flyvisual-durak");
			th.setDaemon(true);
			th.setPriority(Thread.MIN_PRIORITY);
			th.start();
		} else if (thinking && botMove != null && now >= nextAt) {
			int[] m = botMove;
			botMove = null;
			thinking = false;
			boolean legal = false;
			for (int[] l : DurakBot.legal(g)) if (Arrays.equals(l, m)) legal = true;
			if (!legal) m = DurakBot.heuristic(g, 1, rnd);
			perform(m, false);
		}
	}

	// ------------------------------------------------------------------ настройки

	private void renderSetup(DrawContext c) {
		int pw = 470, ph = 336;
		int px = (width - pw) / 2, py = (height - ph) / 2;
		dim(c);
		UiShapes.roundRect(c, px - 1, py - 1, pw + 2, ph + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.3f));
		UiShapes.roundRect(c, px, py, pw, ph, 8, MenuStyles.panel());
		text(c, "Дурак", px + 14, py + 12, MenuStyles.text(), 1.6f);
		xpBadge(c, px + pw - 12, py + 12);
		c.drawText(textRenderer, "Вариант игры", px + 14, py + 38, MenuStyles.textDim(), false);
		int cwid = (pw - 28 - 2 * 6) / 3;
		for (int i = 0; i < 6; i++) {
			int x = px + 14 + (i % 3) * (cwid + 6), y = py + 52 + (i / 3) * 40;
			choiceCard(c, x, y, cwid, 34, PRE_NAMES[i], PRE_SUB[i], presetMatches(i), 20 + i);
		}
		c.drawText(textRenderer, "Правила", px + 14, py + 136, MenuStyles.textDim(), false);
		int rw = (pw - 28 - 6) / 2;
		toggleRow(c, px + 14, py + 150, rw, "Переводной", fTransfer, 30);
		toggleRow(c, px + 14 + rw + 6, py + 150, rw, "Джокеры (2 шт.)", fJokers, 31);
		toggleRow(c, px + 14, py + 174, rw, "Колода 52 карты", fBig, 32);
		toggleRow(c, px + 14 + rw + 6, py + 174, rw, "В руке по 4 карты", fHand4, 33);
		c.drawText(textRenderer, "Сложность бота", px + 14, py + 204, MenuStyles.textDim(), false);
		int dw = (pw - 28 - 3 * 6) / 4;
		for (int i = 0; i < 4; i++) choiceCard(c, px + 14 + i * (dw + 6), py + 218, dw, 34, ArcadeStore.DIFF_NAMES[i], null, diff == i, 10 + i);
		c.drawText(textRenderer, DIFF_SUB[diff], px + 14, py + 258, MenuStyles.textDim(), false);
		btn(c, px + 14, py + 276, 160, 26, "Новая партия", 1, true);
		if (saved != null) btn(c, px + 186, py + 276, 170, 26, "Продолжить партию", 2, false);
		btn(c, px + 14, py + 308, 80, 20, "Назад", 3, false);
		c.drawText(textRenderer, "Опыт даётся только за завершённые партии", px + 106, py + 314, MenuStyles.textDim(), false);
	}

	@Override
	protected void onHit(int id) {
		if (!playing) {
			switch (id) {
				case 1 -> start();
				case 2 -> resume();
				case 3 -> close();
				case 30 -> fTransfer = !fTransfer;
				case 31 -> fJokers = !fJokers;
				case 32 -> fBig = !fBig;
				case 33 -> fHand4 = !fHand4;
				default -> {
					if (id >= 10 && id <= 13) diff = id - 10;
					else if (id >= 20 && id <= 25) applyPreset(id - 20);
				}
			}
			return;
		}
		if (id >= 1000 && id < 1100) {
			clickCard(id - 1000);
			return;
		}
		if (id >= 2000 && id < 2100) {
			int i = id - 2000;
			if (pending >= 0 && playerCanAct() && g.canBeat(i, pending)) {
				playerMoves++;
				perform(new int[]{1, pending, i}, true);
			}
			return;
		}
		switch (id) {
			case 2999 -> pending = -1;
			case 40 -> {
				if (playerCanAct() && g.canPass()) {
					playerMoves++;
					perform(new int[]{4, 0, 0}, true);
				}
			}
			case 41 -> {
				if (playerCanAct() && g.phase == DurakGame.TAKING) {
					playerMoves++;
					perform(new int[]{4, 0, 0}, true);
				}
			}
			case 42 -> {
				if (playerCanAct() && g.phase == DurakGame.DEFEND) {
					playerMoves++;
					perform(new int[]{3, 0, 0}, true);
				}
			}
			case 43 -> {
				if (playerCanAct() && pending >= 0 && g.canTransfer(pending)) {
					playerMoves++;
					perform(new int[]{2, pending, 0}, true);
				}
			}
			case 44 -> {
				if (!over) finishGame(-1);
			}
			case 45 -> close();
			case 46 -> {
				playing = false;
				over = false;
			}
			default -> {
			}
		}
	}
}
