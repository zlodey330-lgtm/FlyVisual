package com.flyvisual.gui.arcade;

import com.flyvisual.arcade.ArcadeStore;
import com.flyvisual.gui.MenuStyles;
import com.flyvisual.gui.UiShapes;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Главная вкладка «Мини-игры»: карточки игр с живыми превью, опыт игрока и статистика. Магазин и квесты подключаются сюда же. */
public class ArcadeScreen extends ArcadeBase {
	private static final String[] NAMES = {"Шашки", "Шахматы", "Дурак", "Переводной дурак"};
	private static final String[] SUBS = {"Правила на выбор, 4 уровня бота", "Полные правила, 4 уровня бота", "Подкидной, джокеры, 4 карты", "Перевод карт, 4 уровня бота"};
	private static final boolean[] READY = {true, true, true, true};
	private final float[] hov = new float[NAMES.length];
	private final float[] anim = new float[NAMES.length];
	private long last = System.nanoTime();
	private long resetUntil;

	public ArcadeScreen(Screen parent) {
		super(parent, "Мини-игры");
	}

	@Override
	public void render(DrawContext c, int mx, int my, float delta) {
		beginFrame(mx, my);
		long now = System.nanoTime();
		float dt = Math.min(0.05f, (now - last) / 1.0e9f);
		last = now;
		dim(c);
		int pw = Math.min(width - 30, 560), ph = Math.min(height - 30, 300);
		int px = (width - pw) / 2, py = (height - ph) / 2;
		UiShapes.roundRect(c, px - 1, py - 1, pw + 2, ph + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.3f));
		UiShapes.roundRect(c, px, py, pw, ph, 8, MenuStyles.panel());
		text(c, "Мини-игры", px + 14, py + 12, MenuStyles.text(), 1.6f);
		xpBadge(c, px + pw - 12, py + 12);
		int[] sh = ArcadeStore.stat("checkers"), sc = ArcadeStore.stat("chess"), sd = ArcadeStore.stat("durak");
		c.drawText(textRenderer, "Побед: шашки " + sh[1] + "/" + sh[0] + "   шахматы " + sc[1] + "/" + sc[0] + "   дурак " + sd[1] + "/" + sd[0], px + 14, py + 38, MenuStyles.textDim(), false);
		int cw = (pw - 28 - 3 * 8) / 4, ch = ph - 100;
		for (int i = 0; i < NAMES.length; i++) {
			int x = px + 14 + i * (cw + 8), y = py + 56;
			boolean h = hit(x, y, cw, ch, i);
			hov[i] += ((h ? 1f : 0f) - hov[i]) * Math.min(1f, dt * 12f);
			if (h && READY[i]) anim[i] += dt;
			int acc = MenuStyles.accent();
			if (hov[i] > 0.02f && READY[i]) UiShapes.roundRect(c, x - 2, y - 2, cw + 4, ch + 4, 9, UiShapes.mulA(acc, 0.5f * hov[i]));
			UiShapes.roundRect(c, x, y, cw, ch, 7, UiShapes.lerp(MenuStyles.tile(), MenuStyles.tileHover(), hov[i]));
			centerText(c, NAMES[i], x + cw / 2, y + 6, READY[i] ? MenuStyles.text() : MenuStyles.textOff(), 1.0f);
			int ax = x + 5, ay = y + 20, aw = cw - 10, ah = ch - 44;
			UiShapes.roundRect(c, ax, ay, aw, ah, 5, 0x66000000);
			c.enableScissor(ax, ay, ax + aw, ay + ah);
			art(c, i, ax, ay, aw, ah, anim[i]);
			c.disableScissor();
			String sub = SUBS[i];
			if (textRenderer.getWidth(sub) > cw - 8) sub = textRenderer.trimToWidth(sub, cw - 14) + "…";
			centerText(c, sub, x + cw / 2, y + ch - 14, MenuStyles.textDim(), 1.0f);
		}
		btn(c, px + 14, py + ph - 30, 90, 22, "Назад", 100, false);
		btn(c, px + 112, py + ph - 30, 90, 22, "Магазин", 101, true);
		btn(c, px + 208, py + ph - 30, 90, 22, "Квесты", 102, false);
		boolean armed = System.nanoTime() < resetUntil;
		btn(c, px + pw - 14 - 130, py + ph - 30, 130, 22, armed ? "Точно обнулить?" : "Обнулить XP", 103, armed);
	}

	private void art(DrawContext c, int i, int x, int y, int w, int h, float t) {
		int s = Math.min(w, h);
		switch (i) {
			case 0 -> {
				int cell = Math.max(6, s / 6), ox = x + (w - cell * 6) / 2, oy = y + (h - cell * 6) / 2;
				for (int r = 0; r < 6; r++) {
					for (int q = 0; q < 6; q++) {
						c.fill(ox + q * cell, oy + r * cell, ox + (q + 1) * cell, oy + (r + 1) * cell, (r + q) % 2 == 1 ? 0xFF6F5946 : 0xFFE8E1CF);
					}
				}
				float k = (float) (0.5 + 0.5 * Math.sin(t * 2.5));
				int[][] wp = {{1, 4}, {3, 4}, {5, 4}, {0, 5}, {2, 5}};
				int[][] bp = {{0, 1}, {2, 1}, {4, 1}, {1, 0}, {3, 0}};
				for (int[] p : bp) disc(c, ox + p[0] * cell, oy + p[1] * cell, cell, false);
				for (int j = 0; j < wp.length; j++) {
					int yy = oy + wp[j][1] * cell - (j == 1 ? (int) (k * cell * 0.4f) : 0);
					disc(c, ox + wp[j][0] * cell - (j == 1 ? (int) (k * cell * 0.3f) : 0), yy, cell, true);
				}
			}
			case 1 -> {
				int ps = Math.max(16, s * 2 / 5);
				float bob = (float) Math.sin(t * 3) * 3;
				PieceArt.draw(c, 6, true, x + w / 2 - ps - 2, y + h / 2 - ps / 2 + (int) bob, ps, 1f);
				PieceArt.draw(c, 2, false, x + w / 2 + 2, y + h / 2 - ps / 2 - (int) bob, ps, 1f);
			}
			default -> {
				int cwd = Math.max(18, s * 3 / 8), chh = cwd * 10 / 7;
				float bob = (float) Math.sin(t * 3) * 3;
				int mx = x + w / 2, my = y + h / 2 - chh / 2;
				cardArt(c, mx - cwd - cwd / 4, my + (int) bob + 4, cwd, chh, 0, false);
				cardArt(c, mx - cwd / 2, my - (int) bob, cwd, chh, 1, false);
				cardArt(c, mx + cwd / 4, my + (int) bob + 4, cwd, chh, i == 3 ? 4 : 2, i == 2);
				if (i == 3) {
					float[] arrow = {0, 35, 58, 35, 58, 8, 100, 50, 58, 92, 58, 65, 0, 65};
					int as = Math.max(14, s / 5);
					PieceArt.fillPoly(c, arrow, x + w - as - 4 + (int) (Math.sin(t * 5) * 2), y + 4, as / 100f, 0xFFFFFFFF, Integer.MIN_VALUE, Integer.MAX_VALUE);
				}
			}
		}
	}

	private void cardArt(DrawContext c, int x, int y, int w, int h, int suit, boolean trump) {
		UiShapes.roundRect(c, x + 1, y + 2, w, h, 4, 0x55000000);
		UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 5, trump ? 0xFFE2B341 : 0xFF14161C);
		if (suit == 4) {
			UiShapes.roundRect(c, x, y, w, h, 4, 0xFF2D1B55);
			SuitArt.star(c, x + w / 5, y + h / 2 - w * 3 / 10, w * 3 / 5, 0xFFFFD25A);
			return;
		}
		UiShapes.roundRect(c, x, y, w, h, 4, 0xFFF4F0E8);
		int col = suit == 1 || suit == 2 ? 0xFFD3343C : 0xFF1B1E29;
		int sz = w / 2;
		SuitArt.draw(c, suit, x + (w - sz) / 2, y + h / 2 - sz / 2, sz, col);
		SuitArt.draw(c, suit, x + 3, y + 3, Math.max(5, w / 5), col);
	}

	private void disc(DrawContext c, int x, int y, int cell, boolean white) {
		int d = cell - 3;
		UiShapes.roundRect(c, x + 1, y + 1, d, d, d / 2, white ? 0xFFF1E8D6 : 0xFF2A2A33);
		UiShapes.roundRect(c, x + 3, y + 2, d - 4, d / 2, d / 4, white ? 0xFFFFFFFF : 0xFF4A4A57);
	}

	@Override
	protected void onHit(int id) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (id == 100) close();
		else if (id == 101) mc.setScreen(new ShopScreen(this));
		else if (id == 102) mc.setScreen(new QuestScreen(this));
		else if (id == 103) {
			// Двойное нажатие: первое просит подтверждение на 3 секунды, второе обнуляет баланс
			if (System.nanoTime() < resetUntil) {
				com.flyvisual.arcade.ArcadeStore.resetXp();
				resetUntil = 0;
			} else {
				resetUntil = System.nanoTime() + 3_000_000_000L;
			}
		}
		else if (id == 0) mc.setScreen(new CheckersScreen(this));
		else if (id == 1) mc.setScreen(new ChessScreen(this));
		else if (id == 2) mc.setScreen(new DurakScreen(this, 0));
		else if (id == 3) mc.setScreen(new DurakScreen(this, 1));
	}
}
