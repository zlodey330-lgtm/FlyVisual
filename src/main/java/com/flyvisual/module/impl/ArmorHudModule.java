package com.flyvisual.module.impl;

import com.flyvisual.config.Theme;
import com.flyvisual.gui.UiShapes;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.HudModule;
import com.flyvisual.util.Bold;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/**
 * Броня на тебе: карточки со слотами шлем-нагрудник-поножи-ботинки, шкала и процент прочности.
 * Пустые слоты показываются силуэтом, поэтому на экране никогда не бывает «ничего»; низкая прочность мягко мигает.
 */
public class ArmorHudModule extends HudModule {
	private static final int CELL_W = 30;
	private static final int GAP = 3;

	private static final String[][] GLYPH = {
			{"...######...", "..########..", ".##########.", ".##########.", ".###....###.", ".###....###.", ".##......##."},
			{"##........##", "###......###", "############", ".##########.", ".##########.", ".##########.", "..########.."},
			{".##########.", ".##########.", ".####..####.", ".###....###.", ".###....###.", ".###....###.", ".##......##."},
			{"............", ".###....###.", ".###....###.", ".###....###.", "####....####", "####....####"}
	};

	private final DoubleSetting showPercent;
	private final DoubleSetting showBar;
	private final DoubleSetting showEmpty;
	private final DoubleSetting warnBelow;
	private final float[] shown = {1f, 1f, 1f, 1f};
	private final float[] appear = new float[4];
	private long lastNs;

	public ArmorHudModule() {
		super("Armor HUD", "Your armor and its durability", 4, 166);
		showPercent = addToggle("Show durability %", true);
		showBar = addToggle("Show durability bar", true);
		showEmpty = addToggle("Show empty slots", true);
		warnBelow = addSetting("Warn below %", 20, 0, 50, 5);
		accentBar = addToggle("Accent bar", true);
	}

	@Override
	protected boolean enabledByDefault() {
		return false;
	}

	@Override
	public void render(DrawContext ctx, float tickDelta) {
		MinecraftClient mc = mc();
		if (mc.player == null) return;
		TextRenderer tr = mc.textRenderer;
		long now = System.nanoTime();
		float dt = lastNs == 0 ? 0.016f : Math.min(0.1f, (now - lastNs) / 1.0e9f);
		lastNs = now;

		boolean pct = showPercent.getBool();
		boolean bar = showBar.getBool();
		int cellH = 4 + 16 + (bar ? 5 : 2) + (pct ? 10 : 0) + 2;
		boxW = CELL_W * 4 + GAP * 3;
		boxH = cellH;

		// Никогда не рисуем за границей экрана: сохранённая позиция могла остаться от другого размера окна
		int sw = mc.getWindow().getScaledWidth();
		int sh = mc.getWindow().getScaledHeight();
		float sc = Math.max(0.1f, getScale());
		int maxX = Math.max(0, (int) (sw - boxW * sc));
		int maxY = Math.max(0, (int) (sh - boxH * sc));
		if (x < 0 || x > maxX) x = Math.max(0, Math.min(maxX, x));
		if (y < 0 || y > maxY) y = Math.max(0, Math.min(maxY, y));

		float pulse = 0.5f + 0.5f * (float) Math.sin(now / 1.0e9 * 5.0);
		boolean editor = mc.currentScreen instanceof com.flyvisual.gui.HudEditorScreen;

		for (int i = 0; i < 4; i++) {
			ItemStack stack = mc.player.getInventory().getArmorStack(3 - i);
			boolean empty = stack.isEmpty();
			if (empty && !showEmpty.getBool() && !editor) continue;
			int cx = x + i * (CELL_W + GAP);
			float ap = Math.min(1f, appear[i] + dt * 5f);
			appear[i] = ap;
			float a = ap * ap * (3f - 2f * ap);

			float frac = 1f;
			boolean damageable = !empty && stack.isDamageable() && stack.getMaxDamage() > 0;
			if (damageable) frac = 1f - stack.getDamage() / (float) stack.getMaxDamage();
			float target = frac;
			shown[i] += (target - shown[i]) * Math.min(1f, dt * 8f);
			if (Math.abs(shown[i] - target) < 0.002f) shown[i] = target;
			int percent = Math.round(frac * 100f);
			boolean low = damageable && percent <= warnBelow.get();

			// карточка
			int base = (bg() & 0xFF000000) | 0x0C0F15;
			int card = UiShapes.mulA(base == 0 ? 0x66000000 : base, a);
			UiShapes.roundRect(ctx, cx, y, CELL_W, cellH, 5, card);
			if (low) {
				UiShapes.roundRect(ctx, cx, y, CELL_W, cellH, 5, UiShapes.mulA(0xFFFF8A1F, (0.10f + 0.16f * pulse) * a));
			} else if (!empty && showAccentBar()) {
				ctx.fill(cx + 5, y + cellH - 1, cx + CELL_W - 5, y + cellH, UiShapes.mulA(Theme.accent() | 0xFF000000, 0.55f * a));
			}

			int ix = cx + (CELL_W - 16) / 2;
			int iy = y + 4;
			if (empty) {
				drawGlyph(ctx, i, ix + 2, iy + 2, UiShapes.mulA(0xFFB8BEC8, 0.22f * a));
				if (pct) {
					String dash = "–";
					Bold.draw(ctx, tr, dash, cx + (CELL_W - Bold.width(tr, dash)) / 2, y + 4 + 16 + (bar ? 5 : 2), UiShapes.mulA(0xFFB8BEC8, 0.35f * a));
				}
				continue;
			}

			ctx.drawItem(stack, ix, iy);

			int ty = iy + 16 + 2;
			if (bar) {
				int bw = CELL_W - 10;
				int bx = cx + 5;
				UiShapes.roundRect(ctx, bx, ty, bw, 2, 1, UiShapes.mulA(0xFF000000, 0.5f * a));
				if (damageable) {
					int fw = Math.max(1, Math.round(bw * shown[i]));
					UiShapes.roundRect(ctx, bx, ty, fw, 2, 1, UiShapes.mulA(barColor(shown[i]), a));
				} else {
					UiShapes.roundRect(ctx, bx, ty, bw, 2, 1, UiShapes.mulA(Theme.accent() | 0xFF000000, 0.6f * a));
				}
				ty += 3;
			} else {
				ty += 0;
			}
			if (pct) {
				String text = damageable ? percent + "%" : "∞";
				int color = low ? UiShapes.lerp(0xFFFFAA00, 0xFFFFE0A0, pulse) : Theme.TEXT;
				Bold.draw(ctx, tr, text, cx + (CELL_W - Bold.width(tr, text)) / 2, ty + 2, UiShapes.mulA(color | 0xFF000000, a));
			}
		}
	}

	private static int barColor(float f) {
		f = Math.max(0f, Math.min(1f, f));
		int c;
		if (f > 0.5f) c = UiShapes.lerp(0xFFE8C547, 0xFF4BD27A, (f - 0.5f) * 2f);
		else c = UiShapes.lerp(0xFFE5534B, 0xFFE8C547, f * 2f);
		return c | 0xFF000000;
	}

	private static void drawGlyph(DrawContext ctx, int slot, int x0, int y0, int color) {
		String[] g = GLYPH[slot];
		int oy = (12 - g.length) / 2;
		for (int r = 0; r < g.length; r++) {
			String row = g[r];
			int run = -1;
			for (int c = 0; c <= row.length(); c++) {
				boolean on = c < row.length() && row.charAt(c) == '#';
				if (on && run < 0) run = c;
				if (!on && run >= 0) {
					ctx.fill(x0 + run, y0 + oy + r, x0 + c, y0 + oy + r + 1, color);
					run = -1;
				}
			}
		}
	}
}
