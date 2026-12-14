package com.flyvisual.gui.arcade;

import com.flyvisual.arcade.ArcadeStore;
import com.flyvisual.arcade.CheckersGame;
import com.flyvisual.gui.MenuStyles;
import com.flyvisual.gui.UiShapes;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Шашки против бота с настройкой правил: обязательный бой, взятие назад, ходы назад, летающие дамки. */
public class CheckersScreen extends ArcadeBase {
	private static final String GAME = "checkers";
	private static final String[] DIFF_SUB = {"Часто ошибается", "Думает на 3 хода", "Считает комбинации", "Глубокий расчёт"};

	private static final class Saved {
		CheckersGame g;
		boolean playerWhite;
		int diff, moves;
		long elapsed;
	}

	private static Saved saved;
	private static final CheckersGame.Rules RULES = new CheckersGame.Rules();

	private int diff = 1;
	private int colorChoice = 0;
	private boolean playing;
	private CheckersGame g;
	private boolean playerWhite = true;
	private int playerMoves;
	private long startMs, carriedMs;
	private int selected = -1;
	private List<CheckersGame.Move> targets = new ArrayList<>();
	private boolean over;
	private int result; // для игрока
	private boolean resigned;
	private ArcadeStore.Reward reward;

	private int[] animBoard;
	private CheckersGame.Move animMove;
	private long animStart;
	private int animSegs;
	private static final long SEG_MS = 230;
	private long fadeStart;
	private int[] fadeCaps = new int[0];
	private int[] fadeVals = new int[0];

	private volatile CheckersGame.Move botMove;
	private volatile boolean thinking;
	private int bx, by, bs;

	public CheckersScreen(Screen parent) {
		super(parent, "Шашки");
	}

	private void start() {
		CheckersGame.Rules rc = new CheckersGame.Rules();
		rc.forced = RULES.forced;
		rc.menCaptureBack = RULES.menCaptureBack;
		rc.menMoveBack = RULES.menMoveBack;
		rc.flyingKings = RULES.flyingKings;
		g = new CheckersGame(rc);
		playerWhite = colorChoice == 0 || (colorChoice == 2 && new Random().nextBoolean());
		playing = true;
		over = false;
		resigned = false;
		reward = null;
		playerMoves = 0;
		carriedMs = 0;
		startMs = System.currentTimeMillis();
		selected = -1;
		targets.clear();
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
			saved = s;
		}
		close();
	}

	private boolean playerTurn() {
		return g.whiteToMove == playerWhite;
	}

	private void maybeBot() {
		if (over || playerTurn() || thinking || g.result() != 0) return;
		thinking = true;
		final CheckersGame snap = g.copy();
		final int d = diff;
		Thread t = new Thread(() -> {
			try {
				botMove = snap.bestMove(d, new Random());
			} catch (Throwable e) {
				botMove = null;
			} finally {
				thinking = false;
			}
		}, "flyvisual-checkers-bot");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		t.start();
	}

	private void doMove(CheckersGame.Move m, boolean byPlayer) {
		animBoard = g.b.clone();
		animMove = m;
		animStart = System.currentTimeMillis();
		animSegs = m.path.length - 1;
		fadeStart = animStart + animSegs * SEG_MS;
		fadeCaps = m.caps.clone();
		fadeVals = new int[m.caps.length];
		for (int i = 0; i < m.caps.length; i++) fadeVals[i] = g.b[m.caps[i]];
		g.apply(m);
		if (byPlayer) playerMoves++;
		selected = -1;
		targets.clear();
		int r = g.result();
		if (r != 0) {
			finish(r, false);
		} else {
			maybeBot();
		}
	}

	private void finish(int r, boolean resign) {
		over = true;
		resigned = resign;
		if (resign) result = -1;
		else if (r == 2) result = 0;
		else result = (r == 1) == playerWhite ? 1 : -1;
		long ms = carriedMs + System.currentTimeMillis() - startMs;
		reward = ArcadeStore.finishGame(GAME, diff, result, playerMoves, 8, ms);
	}

	@Override
	public void render(DrawContext c, int mx, int my, float delta) {
		beginFrame(mx, my);
		dim(c);
		CheckersGame.Move bm = botMove;
		if (bm != null && playing && !over && !playerTurn()) {
			botMove = null;
			doMove(bm, false);
		}
		if (!playing) {
			renderSetup(c);
			return;
		}
		renderGame(c, time());
	}

	private void renderSetup(DrawContext c) {
		int pw = 380, ph = 300;
		int px = (width - pw) / 2, py = (height - ph) / 2;
		UiShapes.roundRect(c, px - 1, py - 1, pw + 2, ph + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.3f));
		UiShapes.roundRect(c, px, py, pw, ph, 8, MenuStyles.panel());
		text(c, "Шашки", px + 14, py + 12, MenuStyles.text(), 1.6f);
		xpBadge(c, px + pw - 12, py + 12);
		c.drawText(textRenderer, "Сложность бота", px + 14, py + 40, MenuStyles.textDim(), false);
		int cw = 85, gap = 6;
		for (int i = 0; i < 4; i++) {
			choiceCard(c, px + 14 + i * (cw + gap), py + 54, cw, 44, ArcadeStore.DIFF_NAMES[i], null, diff == i, 10 + i);
		}
		c.drawText(textRenderer, DIFF_SUB[diff], px + 14, py + 104, MenuStyles.textDim(), false);
		c.drawText(textRenderer, "Правила", px + 14, py + 122, MenuStyles.textDim(), false);
		int rw = (pw - 28 - 6) / 2;
		toggleRow(c, px + 14, py + 136, rw, "Обязательный бой", RULES.forced, 30);
		toggleRow(c, px + 14 + rw + 6, py + 136, rw, "Бой назад шашкой", RULES.menCaptureBack, 31);
		toggleRow(c, px + 14, py + 160, rw, "Ход назад шашкой", RULES.menMoveBack, 32);
		toggleRow(c, px + 14 + rw + 6, py + 160, rw, "Летающие дамки", RULES.flyingKings, 33);
		c.drawText(textRenderer, "Твой цвет", px + 14, py + 188, MenuStyles.textDim(), false);
		String[] cn = {"Белые", "Чёрные", "Случайно"};
		for (int i = 0; i < 3; i++) choiceCard(c, px + 14 + i * 120, py + 200, 114, 26, cn[i], null, colorChoice == i, 20 + i);
		btn(c, px + 14, py + 238, 160, 26, "Новая партия", 1, true);
		if (saved != null) btn(c, px + 186, py + 238, 170, 26, "Продолжить партию", 2, false);
		btn(c, px + 14, py + 270, 80, 20, "Назад", 3, false);
		c.drawText(textRenderer, "Опыт даётся только за завершённые партии", px + 106, py + 276, MenuStyles.textDim(), false);
	}

	private int[] cellOf(int sq) {
		int r = sq / 8, cc = sq % 8;
		if (!playerWhite) {
			r = 7 - r;
			cc = 7 - cc;
		}
		int cell = bs / 8;
		return new int[]{bx + cc * cell, by + r * cell};
	}

	private void disc(DrawContext c, int x, int y, int size, int v, float alpha) {
		boolean white = v > 0;
		int a = (int) (alpha * 255) << 24;
		int d = size - 8;
		UiShapes.roundRect(c, x + 4, y + 7, d, d, d / 2, a | 0x22000000);
		UiShapes.roundRect(c, x + 4, y + 4, d, d, d / 2, a | (white ? 0xBDB39E : 0x0E0E12));
		UiShapes.roundRect(c, x + 6, y + 6, d - 4, d - 4, (d - 4) / 2, a | (white ? 0xF4ECDC : 0x30303A));
		UiShapes.roundRect(c, x + 6 + d / 8, y + 6 + d / 10, d / 2, d / 3, d / 6, a | (white ? 0xFFFFFF : 0x4C4C5A));
		if (Math.abs(v) == 2) {
			int cx = x + size / 2, cy = y + size / 2 - 1;
			int col = a | (white ? 0xC79A2E : 0xE8B93C);
			UiShapes.roundRect(c, cx - d / 4, cy - d / 8, d / 2, d / 4, 3, col);
			c.fill(cx - d / 4, cy - d / 4, cx - d / 4 + 3, cy - d / 8, col);
			c.fill(cx - 1, cy - d / 4 - 2, cx + 2, cy - d / 8, col);
			c.fill(cx + d / 4 - 3, cy - d / 4, cx + d / 4, cy - d / 8, col);
		}
	}

	private void renderGame(DrawContext c, float t) {
		bs = Math.max(160, Math.min(height - 40, width - 260) / 8 * 8);
		int cell = bs / 8;
		bx = (width - bs - 220) / 2;
		by = (height - bs) / 2;
		int acc = MenuStyles.accent();
		UiShapes.roundRect(c, bx - 6, by - 6, bs + 12, bs + 12, 8, UiShapes.mulA(acc, 0.4f));
		int lightSq = UiShapes.lerp(0xFFE8E1CF, acc, 0.08f);
		int darkSq = UiShapes.lerp(0xFF6F5946, acc, 0.16f);
		long now = System.currentTimeMillis();
		boolean animating = animBoard != null && now - animStart < animSegs * SEG_MS;
		if (!animating && animBoard != null && now - fadeStart > 260) animBoard = null;
		int[] board = animBoard != null ? animBoard : g.b;
		if (animBoard != null && !animating) board = g.b;
		for (int sq = 0; sq < 64; sq++) {
			int[] p = cellOf(sq);
			boolean dark = (sq / 8 + sq % 8) % 2 == 1;
			c.fill(p[0], p[1], p[0] + cell, p[1] + cell, dark ? darkSq : lightSq);
			if (sq == selected) c.fill(p[0], p[1], p[0] + cell, p[1] + cell, UiShapes.mulA(acc, 0.55f));
		}
		// подсветка фигур, которыми можно бить / ходить
		for (CheckersGame.Move m : targets) {
			int[] p = cellOf(m.to());
			int d = cell / 3;
			UiShapes.roundRect(c, p[0] + (cell - d) / 2, p[1] + (cell - d) / 2, d, d, d / 2, UiShapes.mulA(acc, 0.85f));
		}
		int mover = -1;
		if (animating) mover = animMove.from();
		float moverX = 0, moverY = 0;
		int moverV = 0;
		java.util.Set<Integer> hidden = new java.util.HashSet<>();
		if (animating) {
			int seg = (int) Math.min(animSegs - 1, (now - animStart) / SEG_MS);
			float k = smooth(((now - animStart) - seg * SEG_MS) / (float) SEG_MS);
			int[] a = cellOf(animMove.path[seg]), z = cellOf(animMove.path[seg + 1]);
			moverX = a[0] + (z[0] - a[0]) * k;
			moverY = a[1] + (z[1] - a[1]) * k - (float) Math.sin(k * Math.PI) * 6;
			moverV = animBoard[animMove.from()];
			// съеденные исчезают, когда фигура прошла сегмент
			for (int i = 0; i < animMove.caps.length; i++) {
				if (i < seg || (i == seg && k > 0.55f)) hidden.add(animMove.caps[i]);
			}
		}
		for (int sq = 0; sq < 64; sq++) {
			int v = board[sq];
			if (v == 0 || sq == mover || hidden.contains(sq)) continue;
			int[] p = cellOf(sq);
			disc(c, p[0], p[1], cell, v, 1f);
		}
		if (animating) disc(c, (int) moverX, (int) moverY, cell, moverV, 1f);
		// выбранная шашка
		if (selected >= 0) {
			int[] p = cellOf(selected);
			int w = 2, col = UiShapes.mulA(acc, 0.95f);
			c.fill(p[0], p[1], p[0] + cell, p[1] + w, col);
			c.fill(p[0], p[1] + cell - w, p[0] + cell, p[1] + cell, col);
			c.fill(p[0], p[1], p[0] + w, p[1] + cell, col);
			c.fill(p[0] + cell - w, p[1], p[0] + cell, p[1] + cell, col);
		}
		int sx = bx + bs + 22, sw = 190;
		UiShapes.roundRect(c, sx, by - 6, sw, bs + 12, 8, MenuStyles.panel());
		text(c, "Шашки", sx + 10, by + 4, MenuStyles.text(), 1.4f);
		xpBadge(c, sx + sw - 10, by + 28);
		c.drawText(textRenderer, "Бот: " + ArcadeStore.DIFF_NAMES[diff], sx + 10, by + 34, MenuStyles.textDim(), false);
		String status;
		if (over) status = resultText();
		else if (thinking || !playerTurn()) status = "Бот думает" + ".".repeat(1 + (int) (t * 3) % 3);
		else status = "Твой ход";
		c.drawText(textRenderer, status, sx + 10, by + 52, over ? 0xFFFFFFFF : MenuStyles.text(), false);
		int ly = by + 70;
		String[] rl = {"Бой обязателен: " + yn(RULES.forced), "Бой назад: " + yn(RULES.menCaptureBack), "Ход назад: " + yn(RULES.menMoveBack), "Лет. дамки: " + yn(RULES.flyingKings)};
		for (String s : rl) {
			c.drawText(textRenderer, s, sx + 10, ly, MenuStyles.textDim(), false);
			ly += 11;
		}
		int bb = by + bs - 70;
		if (!over) btn(c, sx + 10, bb, sw - 20, 20, "Сдаться", 5, false);
		btn(c, sx + 10, bb + 24, sw - 20, 20, "Новая партия", 6, true);
		btn(c, sx + 10, bb + 48, sw - 20, 20, over ? "Назад в меню" : "Выйти (партия сохранится)", 7, false);
		if (over) {
			int w = 240, h = 86;
			int x = bx + bs / 2 - w / 2, y = by + bs / 2 - h / 2;
			UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 9, UiShapes.mulA(acc, 0.6f));
			UiShapes.roundRect(c, x, y, w, h, 8, MenuStyles.panel());
			centerText(c, resultText(), x + w / 2, y + 10, 0xFFFFFFFF, 1.3f);
			centerText(c, reward != null ? "+" + reward.xp + " XP" : "", x + w / 2, y + 34, acc | 0xFF000000, 1.5f);
			if (reward != null && !reward.note.isEmpty()) centerText(c, reward.note, x + w / 2, y + 56, MenuStyles.textDim(), 0.9f);
		}
	}

	private static String yn(boolean b) {
		return b ? "да" : "нет";
	}

	private String resultText() {
		if (resigned) return "Ты сдался";
		return result > 0 ? "Победа!" : result < 0 ? "Бот победил" : "Ничья";
	}

	@Override
	public boolean mouseClicked(double mxd, double myd, int button) {
		int mx = (int) mxd, my = (int) myd;
		if (playing && !over && playerTurn() && !thinking && button == 0 && in(mx, my, bx, by, bs, bs)) {
			int cell = bs / 8;
			int cc = (mx - bx) / cell, r = (my - by) / cell;
			if (!playerWhite) {
				cc = 7 - cc;
				r = 7 - r;
			}
			clickSquare(r * 8 + cc);
			return true;
		}
		return super.mouseClicked(mxd, myd, button);
	}

	private void clickSquare(int sq) {
		CheckersGame.Move best = null;
		for (CheckersGame.Move m : targets) {
			if (m.to() == sq && (best == null || m.caps.length > best.caps.length)) best = m;
		}
		if (best != null) {
			doMove(best, true);
			return;
		}
		int v = g.b[sq];
		if (v != 0 && (v > 0) == playerWhite) {
			List<CheckersGame.Move> mv = new ArrayList<>();
			for (CheckersGame.Move m : g.moves()) if (m.from() == sq) mv.add(m);
			if (!mv.isEmpty()) {
				selected = sq;
				targets = mv;
				return;
			}
		}
		selected = -1;
		targets.clear();
	}

	@Override
	protected void onHit(int id) {
		switch (id) {
			case 1, 6 -> start();
			case 2 -> resume();
			case 3, 7 -> {
				if (id == 7 && over) playing = false;
				else leave();
			}
			case 5 -> {
				if (!over) finish(0, true);
			}
			case 30 -> RULES.forced = !RULES.forced;
			case 31 -> RULES.menCaptureBack = !RULES.menCaptureBack;
			case 32 -> RULES.menMoveBack = !RULES.menMoveBack;
			case 33 -> RULES.flyingKings = !RULES.flyingKings;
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
