package com.flyvisual.gui.arcade;

import com.flyvisual.arcade.ArcadeStore;
import com.flyvisual.arcade.ChessGame;
import com.flyvisual.gui.MenuStyles;
import com.flyvisual.gui.UiShapes;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Шахматы против бота: выбор сложности и цвета, полная доска с анимацией ходов, продолжение прерванной партии. */
public class ChessScreen extends ArcadeBase {
	private static final String GAME = "chess";
	private static final String[] DIFF_SUB = {"Часто ошибается", "Играет осмысленно", "Считает тактику", "Глубокий расчёт"};

	/** Прерванная партия, к которой можно вернуться. */
	private static final class Saved {
		ChessGame g;
		boolean playerWhite;
		int diff, moves;
		long elapsed;
		List<String> log;
	}

	private static Saved saved;

	private int diff = 1;
	private int colorChoice = 0; // 0 белые, 1 чёрные, 2 случайно
	private boolean playing;
	private ChessGame g;
	private boolean playerWhite = true;
	private int playerMoves;
	private long startMs;
	private long carriedMs;
	private final List<String> log = new ArrayList<>();
	private int selected = -1;
	private List<ChessGame.Move> targets = new ArrayList<>();
	private List<ChessGame.Move> promoChoices;
	private int lastFrom = -1, lastTo = -1;
	private boolean over;
	private int overState;
	private boolean resigned;
	private ArcadeStore.Reward reward;
	private int resultForPlayer;

	// анимация хода
	private int[] animBoard;
	private ChessGame.Move animMove;
	private long animStart;
	private static final long ANIM_MS = 260;

	// бот
	private volatile ChessGame.Move botMove;
	private volatile boolean thinking;
	private final Random rnd = new Random();

	private int bx, by, bs;

	public ChessScreen(Screen parent) {
		super(parent, "Шахматы");
	}

	private void start() {
		g = new ChessGame();
		playerWhite = colorChoice == 0 || (colorChoice == 2 && rnd.nextBoolean());
		playing = true;
		over = false;
		resigned = false;
		reward = null;
		playerMoves = 0;
		carriedMs = 0;
		startMs = System.currentTimeMillis();
		log.clear();
		selected = -1;
		targets.clear();
		lastFrom = lastTo = -1;
		animBoard = null;
		saved = null;
		maybeBot();
	}

	private void resume() {
		Saved s = saved;
		if (s == null) return;
		g = s.g;
		playerWhite = s.playerWhite;
		diff = s.diff;
		playerMoves = s.moves;
		carriedMs = s.elapsed;
		startMs = System.currentTimeMillis();
		log.clear();
		log.addAll(s.log);
		playing = true;
		over = false;
		saved = null;
		maybeBot();
	}

	private void leave() {
		if (playing && !over && g != null) {
			Saved s = new Saved();
			s.g = g;
			s.playerWhite = playerWhite;
			s.diff = diff;
			s.moves = playerMoves;
			s.elapsed = carriedMs + System.currentTimeMillis() - startMs;
			s.log = new ArrayList<>(log);
			saved = s;
		}
		close();
	}

	private boolean playerTurn() {
		return g.white == playerWhite;
	}

	private void maybeBot() {
		if (over || playerTurn() || thinking || g.state() != 0) return;
		thinking = true;
		final ChessGame snap = g.copy();
		final int d = diff;
		Thread t = new Thread(() -> {
			try {
				ChessGame.Move m = snap.bestMove(d, new Random());
				botMove = m;
			} catch (Throwable e) {
				botMove = null;
			} finally {
				thinking = false;
			}
		}, "flyvisual-chess-bot");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		t.start();
	}

	private static String sq(int s) {
		return "" + (char) ('a' + s % 8) + (8 - s / 8);
	}

	private void doMove(ChessGame.Move m, boolean byPlayer) {
		animBoard = g.b.clone();
		animMove = m;
		animStart = System.currentTimeMillis();
		log.add((g.white ? (log.size() / 2 + 1) + ". " : "") + sq(m.from) + "-" + sq(m.to));
		g.play(m);
		lastFrom = m.from;
		lastTo = m.to;
		if (byPlayer) playerMoves++;
		selected = -1;
		targets.clear();
		int st = g.state();
		if (st != 0) {
			finish(st, false);
		} else {
			maybeBot();
		}
	}

	private void finish(int st, boolean resign) {
		over = true;
		overState = st;
		resigned = resign;
		int res;
		if (resign) res = -1;
		else if (st == 1) res = g.white == playerWhite ? -1 : 1;
		else res = 0;
		resultForPlayer = res;
		long ms = carriedMs + System.currentTimeMillis() - startMs;
		reward = ArcadeStore.finishGame(GAME, diff, res, playerMoves, 10, ms);
	}

	@Override
	public void render(DrawContext c, int mx, int my, float delta) {
		beginFrame(mx, my);
		dim(c);
		float t = time();
		// применяем ход бота
		ChessGame.Move bm = botMove;
		if (bm != null && playing && !over && !playerTurn()) {
			botMove = null;
			doMove(bm, false);
		}
		if (!playing) {
			renderSetup(c, t);
			return;
		}
		renderGame(c, t);
	}

	private void renderSetup(DrawContext c, float t) {
		int pw = 360, ph = 250;
		int px = (width - pw) / 2, py = (height - ph) / 2;
		UiShapes.roundRect(c, px - 1, py - 1, pw + 2, ph + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.3f));
		UiShapes.roundRect(c, px, py, pw, ph, 8, MenuStyles.panel());
		text(c, "Шахматы", px + 14, py + 12, MenuStyles.text(), 1.6f);
		xpBadge(c, px + pw - 12, py + 12);
		c.drawText(textRenderer, "Сложность бота", px + 14, py + 40, MenuStyles.textDim(), false);
		int cw = 80, gap = 6;
		for (int i = 0; i < 4; i++) {
			int x = px + 14 + i * (cw + gap);
			choiceCard(c, x, py + 54, cw, 46, ArcadeStore.DIFF_NAMES[i], "x" + new String[]{"1", "2", "3.5", "6"}[i] + " опыт", diff == i, 10 + i);
		}
		c.drawText(textRenderer, DIFF_SUB[diff], px + 14, py + 106, MenuStyles.textDim(), false);
		c.drawText(textRenderer, "Твой цвет", px + 14, py + 124, MenuStyles.textDim(), false);
		String[] cn = {"Белые", "Чёрные", "Случайно"};
		for (int i = 0; i < 3; i++) {
			choiceCard(c, px + 14 + i * 112, py + 138, 106, 28, cn[i], null, colorChoice == i, 20 + i);
		}
		btn(c, px + 14, py + 180, 160, 26, "Новая партия", 1, true);
		if (saved != null) btn(c, px + 186, py + 180, 160, 26, "Продолжить партию", 2, false);
		btn(c, px + 14, py + 214, 100, 22, "Назад", 3, false);
		c.drawText(textRenderer, "Опыт даётся только за завершённые партии", px + 126, py + 220, MenuStyles.textDim(), false);
	}

	private int[] cellOf(int sq) {
		int r = sq / 8, cc = sq % 8;
		if (!playerWhite) {
			r = 7 - r;
			cc = 7 - cc;
		}
		return new int[]{bx + cc * (bs / 8), by + r * (bs / 8)};
	}

	private void renderGame(DrawContext c, float t) {
		bs = Math.min(height - 40, width - 260) / 8 * 8;
		bs = Math.max(160, bs);
		int cell = bs / 8;
		bx = (width - bs - 220) / 2;
		by = (height - bs) / 2;
		int acc = MenuStyles.accent();
		UiShapes.roundRect(c, bx - 6, by - 6, bs + 12, bs + 12, 8, UiShapes.mulA(acc, 0.4f));
		int lightSq = UiShapes.lerp(0xFFE8E1CF, acc, 0.08f);
		int darkSq = UiShapes.lerp(0xFF7C6650, acc, 0.14f);
		boolean animating = animBoard != null && System.currentTimeMillis() - animStart < ANIM_MS;
		if (!animating) animBoard = null;
		int[] board = animating ? animBoard : g.b;
		for (int sq = 0; sq < 64; sq++) {
			int[] p = cellOf(sq);
			boolean dark = (sq / 8 + sq % 8) % 2 == 1;
			c.fill(p[0], p[1], p[0] + cell, p[1] + cell, dark ? darkSq : lightSq);
			if (sq == lastFrom || sq == lastTo) c.fill(p[0], p[1], p[0] + cell, p[1] + cell, UiShapes.mulA(acc, 0.28f));
			if (sq == selected) c.fill(p[0], p[1], p[0] + cell, p[1] + cell, UiShapes.mulA(acc, 0.55f));
		}
		int king = g.inCheck(g.white) ? g.kingSquare(g.white) : -1;
		if (king >= 0) {
			int[] p = cellOf(king);
			c.fill(p[0], p[1], p[0] + cell, p[1] + cell, 0x66FF3030);
		}
		for (int i = 0; i < 8; i++) {
			int[] pf = cellOf(playerWhite ? 56 + i : 7 - i);
			c.drawText(textRenderer, "" + (char) ('a' + (playerWhite ? i : 7 - i)), pf[0] + cell - 7, pf[1] + cell - 10, 0x99000000, false);
			int[] pr = cellOf(playerWhite ? i * 8 : 56 - i * 8);
			c.drawText(textRenderer, "" + (playerWhite ? 8 - i : i + 1), pr[0] + 2, pr[1] + 2, 0x99000000, false);
		}
		int psize = cell - 6;
		float k = animating ? smooth((System.currentTimeMillis() - animStart) / (float) ANIM_MS) : 1f;
		for (int sq = 0; sq < 64; sq++) {
			int v = board[sq];
			if (v == 0) continue;
			if (animating && sq == animMove.from) continue;
			int[] p = cellOf(sq);
			float al = 1f;
			if (animating && sq == animMove.to) al = 1f - k;
			PieceArt.draw(c, Math.abs(v), v > 0, p[0] + 3, p[1] + 3, psize, al);
		}
		if (animating) {
			int v = board[animMove.from];
			int[] a = cellOf(animMove.from), z = cellOf(animMove.to);
			int x = (int) (a[0] + (z[0] - a[0]) * k), y = (int) (a[1] + (z[1] - a[1]) * k - Math.sin(k * Math.PI) * 4);
			PieceArt.draw(c, Math.abs(v), v > 0, x + 3, y + 3, psize, 1f);
		}
		for (ChessGame.Move m : targets) {
			int[] p = cellOf(m.to);
			int d = (m.flags & ChessGame.CAPTURE) != 0 ? cell - 4 : cell / 4;
			int cx = p[0] + cell / 2, cy = p[1] + cell / 2;
			if ((m.flags & ChessGame.CAPTURE) != 0) {
				int w = 3;
				int col = UiShapes.mulA(acc, 0.9f);
				c.fill(p[0], p[1], p[0] + cell, p[1] + w, col);
				c.fill(p[0], p[1] + cell - w, p[0] + cell, p[1] + cell, col);
				c.fill(p[0], p[1], p[0] + w, p[1] + cell, col);
				c.fill(p[0] + cell - w, p[1], p[0] + cell, p[1] + cell, col);
			} else {
				UiShapes.roundRect(c, cx - d / 2, cy - d / 2, d, d, d / 2, UiShapes.mulA(acc, 0.8f));
			}
		}
		// Панель справа
		int sx = bx + bs + 22, sw = 190;
		UiShapes.roundRect(c, sx, by - 6, sw, bs + 12, 8, MenuStyles.panel());
		text(c, "Шахматы", sx + 10, by + 4, MenuStyles.text(), 1.4f);
		xpBadge(c, sx + sw - 10, by + 28);
		c.drawText(textRenderer, "Бот: " + ArcadeStore.DIFF_NAMES[diff], sx + 10, by + 34, MenuStyles.textDim(), false);
		String status;
		if (over) status = resultText();
		else if (thinking || !playerTurn()) status = "Бот думает" + ".".repeat(1 + (int) (t * 3) % 3);
		else status = g.inCheck(g.white) ? "Твой ход. Шах!" : "Твой ход";
		c.drawText(textRenderer, status, sx + 10, by + 52, over ? 0xFFFFFFFF : MenuStyles.text(), false);
		int ly = by + 70;
		int from = Math.max(0, log.size() - 10);
		for (int i = from; i < log.size(); i++) {
			c.drawText(textRenderer, log.get(i), sx + 10, ly, MenuStyles.textDim(), false);
			ly += 11;
		}
		int bb = by + bs - 70;
		if (!over) btn(c, sx + 10, bb, sw - 20, 20, "Сдаться", 5, false);
		btn(c, sx + 10, bb + 24, sw - 20, 20, "Новая партия", 6, true);
		btn(c, sx + 10, bb + 48, sw - 20, 20, over ? "Назад в меню" : "Выйти (партия сохранится)", 7, false);
		if (promoChoices != null) renderPromo(c);
		if (over) renderOver(c);
	}

	private String resultText() {
		if (resigned) return "Ты сдался";
		return switch (overState) {
			case 1 -> resultForPlayer > 0 ? "Мат! Ты победил" : "Мат. Бот победил";
			case 2 -> "Пат: ничья";
			case 3 -> "Ничья: 50 ходов";
			case 4 -> "Ничья: повторение";
			default -> "Ничья: мало материала";
		};
	}

	private void renderOver(DrawContext c) {
		int w = 240, h = 86;
		int x = bx + bs / 2 - w / 2, y = by + bs / 2 - h / 2;
		UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.6f));
		UiShapes.roundRect(c, x, y, w, h, 8, MenuStyles.panel());
		centerText(c, resultText(), x + w / 2, y + 10, 0xFFFFFFFF, 1.3f);
		String xp = reward != null ? "+" + reward.xp + " XP" : "";
		centerText(c, xp, x + w / 2, y + 34, MenuStyles.accent() | 0xFF000000, 1.5f);
		if (reward != null && !reward.note.isEmpty()) centerText(c, reward.note, x + w / 2, y + 56, MenuStyles.textDim(), 0.9f);
	}

	private void renderPromo(DrawContext c) {
		int w = 4 * 44 + 20, h = 64;
		int x = bx + bs / 2 - w / 2, y = by + bs / 2 - h / 2;
		UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.6f));
		UiShapes.roundRect(c, x, y, w, h, 8, MenuStyles.panel());
		int[] types = {5, 4, 3, 2};
		for (int i = 0; i < 4; i++) {
			boolean hv = hit(x + 10 + i * 44, y + 10, 40, 44, 100 + types[i]);
			UiShapes.roundRect(c, x + 10 + i * 44, y + 10, 40, 44, 6, hv ? MenuStyles.tileHover() : MenuStyles.tile());
			PieceArt.draw(c, types[i], playerWhite, x + 14 + i * 44, y + 14, 32, 1f);
		}
	}

	@Override
	public boolean mouseClicked(double mxd, double myd, int button) {
		int mx = (int) mxd, my = (int) myd;
		if (playing && !over && promoChoices == null && playerTurn() && !thinking && button == 0 && in(mx, my, bx, by, bs, bs)) {
			int cell = bs / 8;
			int cc = (mx - bx) / cell, r = (my - by) / cell;
			if (!playerWhite) {
				cc = 7 - cc;
				r = 7 - r;
			}
			int sq = r * 8 + cc;
			clickSquare(sq);
			return true;
		}
		return super.mouseClicked(mxd, myd, button);
	}

	private void clickSquare(int sq) {
		for (ChessGame.Move m : targets) {
			if (m.to == sq) {
				List<ChessGame.Move> same = new ArrayList<>();
				for (ChessGame.Move o : targets) if (o.to == sq) same.add(o);
				if (same.size() > 1) {
					promoChoices = same;
					return;
				}
				doMove(m, true);
				return;
			}
		}
		int v = g.b[sq];
		if (v != 0 && (v > 0) == playerWhite) {
			selected = sq;
			targets = new ArrayList<>();
			for (ChessGame.Move m : g.legal()) if (m.from == sq) targets.add(m);
		} else {
			selected = -1;
			targets.clear();
		}
	}

	@Override
	protected void onHit(int id) {
		if (id >= 100) {
			if (promoChoices != null) {
				for (ChessGame.Move m : promoChoices) {
					if (m.promo == id - 100) {
						promoChoices = null;
						doMove(m, true);
						return;
					}
				}
			}
			return;
		}
		switch (id) {
			case 1, 6 -> start();
			case 2 -> resume();
			case 3, 7 -> {
				if (id == 7 && over) playing = false;
				else leave();
			}
			case 5 -> {
				if (!over) finish(1, true);
			}
			default -> {
				if (id >= 10 && id < 14) diff = id - 10;
				else if (id >= 20 && id < 23) colorChoice = id - 20;
			}
		}
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == 256) {
			if (playing && !over) leave();
			else if (playing) playing = false;
			else close();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}
}
