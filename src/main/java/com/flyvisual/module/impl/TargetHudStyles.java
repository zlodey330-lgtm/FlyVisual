package com.flyvisual.module.impl;

import com.flyvisual.config.Theme;
import com.flyvisual.gui.UiShapes;
import com.flyvisual.util.Bold;
import com.flyvisual.util.ColorUtil;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

import java.util.Locale;

/**
 * Варианты оформления Target HUD. Один и тот же код рисует и сам HUD в игре, и превью в карточках выбора,
 * поэтому в карточке видно ровно то, что будет на экране.
 */
public final class TargetHudStyles {
	public static final String[] NAMES = {"Классика", "Минимал", "Стекло", "Неон", "Плитка"};
	public static final int W = 150;
	private static final int CELL = 22;

	private TargetHudStyles() {
	}

	/** Данные для отрисовки. */
	public static final class Data {
		public String name = "";
		public float hp;
		public float frac = 1.0f;
		public float trail = 1.0f;
		public final ItemStack[] stacks = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
		/** Текстура скина цели (для стиля «Плитка»), null = просто буква. */
		public Identifier skin;
	}

	/** Настройки показа. */
	public static final class Opts {
		public boolean armor = true;
		public boolean bar = true;
		public boolean percent = true;
		public boolean accentBar = true;
		public int bg = 0xCC101014;
	}

	private static int armorBlockH(Opts o) {
		return 16 + (o.bar ? 3 : 0) + (o.percent ? 7 : 0);
	}

	private static int baseH(int style) {
		return switch (style) {
			case 1 -> 22;
			case 4 -> 40;
			default -> 38;
		};
	}

	public static int width(int style) {
		return style == 1 ? 128 : W;
	}

	public static int height(int style, Opts o) {
		return baseH(style) + (o.armor ? armorBlockH(o) + 4 : 0);
	}

	private static int hpColor(float frac) {
		return 0xFF000000 | ColorUtil.hsv(frac * 120.0f, 0.8f, 0.95f);
	}

	private static void label(DrawContext ctx, TextRenderer tr, String s, int x, int y, int color) {
		if (((color >>> 24) & 0xFF) >= 12) Bold.draw(ctx, tr, s, x, y, color);
	}

	/** Рисует панель выбранного стиля. Возвращает её высоту. */
	public static int draw(DrawContext ctx, TextRenderer tr, int style, int px, int py, float alpha, Data d, Opts o) {
		style = Math.max(0, Math.min(NAMES.length - 1, style));
		int w = width(style);
		int h = height(style, o);
		int accent = Theme.accent();
		int name = UiShapes.mulA(Theme.TEXT, alpha);
		int dim = UiShapes.mulA(Theme.TEXT_DIM, alpha);
		int textX;
		switch (style) {
			case 1 -> {
				// Минимал: без панели, имя с тенью и тонкая полоска
				textX = px + 2;
				label(ctx, tr, Bold.fit(tr, d.name, w - 40), textX, py + 2, name);
				String hpS = String.format(Locale.ROOT, "%.1f", d.hp);
				label(ctx, tr, hpS, px + w - 2 - Bold.width(tr, hpS), py + 2, dim);
				int by = py + 14;
				UiShapes.roundRect(ctx, px, by, w, 3, 1, UiShapes.mulA(0x66000000, alpha));
				int tw = Math.round(w * d.trail);
				if (tw > 1) UiShapes.roundRect(ctx, px, by, tw, 3, 1, UiShapes.mulA(0xFFFFFFFF, 0.3f * alpha));
				int fw = Math.round(w * d.frac);
				if (fw > 1) UiShapes.roundRect(ctx, px, by, fw, 3, 1, UiShapes.mulA(hpColor(d.frac), alpha));
			}
			case 2 -> {
				// Стекло: светлая полупрозрачная панель с бликом
				UiShapes.roundRect(ctx, px, py, w, h, 9, UiShapes.mulA(0x66FFFFFF & 0x00FFFFFF | 0x55000000, alpha));
				UiShapes.roundRect(ctx, px + 1, py + 1, w - 2, h - 2, 8, UiShapes.mulA(0x30FFFFFF, alpha));
				UiShapes.roundRect(ctx, px + 6, py + 2, w - 12, 1, 0, UiShapes.mulA(0x66FFFFFF, alpha));
				textX = px + 10;
				label(ctx, tr, Bold.fit(tr, d.name, w - 56), textX, py + 6, name);
				String hpS = String.format(Locale.ROOT, "%.1f", d.hp);
				label(ctx, tr, hpS, px + w - 10 - Bold.width(tr, hpS), py + 6, UiShapes.mulA(accent, alpha));
				int bx = textX;
				int by = py + 20;
				int bw = w - 20;
				UiShapes.roundRect(ctx, bx, by, bw, 8, 4, UiShapes.mulA(0x55000000, alpha));
				int tw = Math.round(bw * d.trail);
				if (tw > 2) UiShapes.roundRect(ctx, bx, by, tw, 8, 4, UiShapes.mulA(0x55FFFFFF, alpha));
				int fw = Math.round(bw * d.frac);
				if (fw > 2) {
					UiShapes.roundRect(ctx, bx, by, fw, 8, 4, UiShapes.mulA(hpColor(d.frac), alpha));
					UiShapes.roundRect(ctx, bx + 2, by + 1, Math.max(0, fw - 4), 2, 1, UiShapes.mulA(0x66FFFFFF, alpha));
				}
			}
			case 3 -> {
				// Неон: тёмная панель с цветной светящейся обводкой и секциями здоровья
				UiShapes.roundRect(ctx, px - 2, py - 2, w + 4, h + 4, 9, UiShapes.mulA(accent, 0.12f * alpha));
				UiShapes.roundRect(ctx, px - 1, py - 1, w + 2, h + 2, 8, UiShapes.mulA(accent, 0.85f * alpha));
				UiShapes.roundRect(ctx, px, py, w, h, 7, UiShapes.mulA(0xF00A0A10, alpha));
				textX = px + 8;
				label(ctx, tr, Bold.fit(tr, d.name, w - 16), textX, py + 5, UiShapes.mulA(accent, alpha));
				int segs = 10;
				int bw = w - 16;
				int sw = (bw - (segs - 1) * 2) / segs;
				for (int i = 0; i < segs; i++) {
					int sx = px + 8 + i * (sw + 2);
					float seg = Math.max(0.0f, Math.min(1.0f, d.frac * segs - i));
					UiShapes.roundRect(ctx, sx, py + 17, sw, 6, 2, UiShapes.mulA(0xFF22222C, alpha));
					if (seg > 0.02f) {
						int fw = Math.max(1, Math.round(sw * seg));
						UiShapes.roundRect(ctx, sx, py + 17, fw, 6, 2, UiShapes.mulA(accent, alpha));
					}
				}
				label(ctx, tr, String.format(Locale.ROOT, "%.1f ХП", d.hp), textX, py + 27, dim);
			}
			case 4 -> {
				// Плитка: большое лицо слева, справа имя и здоровье
				UiShapes.roundRect(ctx, px, py, w, h, 8, UiShapes.mulA(o.bg, alpha));
				int fs = 28;
				int fx = px + 6;
				int fy = py + 6;
				UiShapes.roundRect(ctx, fx - 1, fy - 1, fs + 2, fs + 2, 5, UiShapes.mulA(accent, alpha));
				if (d.skin != null && alpha > 0.5f) {
					ctx.drawTexture(d.skin, fx, fy, fs, fs, 8.0f, 8.0f, 8, 8, 64, 64);
					ctx.drawTexture(d.skin, fx, fy, fs, fs, 40.0f, 8.0f, 8, 8, 64, 64);
				} else {
					UiShapes.roundRect(ctx, fx, fy, fs, fs, 4, UiShapes.mulA(0xFF2A2A34, alpha));
					String ch = d.name.isEmpty() ? "?" : d.name.substring(0, 1).toUpperCase(Locale.ROOT);
					label(ctx, tr, ch, fx + (fs - Bold.width(tr, ch)) / 2, fy + 10, name);
				}
				textX = fx + fs + 7;
				label(ctx, tr, Bold.fit(tr, d.name, px + w - 6 - textX), textX, py + 7, name);
				int by = py + 19;
				int bw = px + w - 6 - textX;
				UiShapes.roundRect(ctx, textX, by, bw, 5, 2, UiShapes.mulA(0xFF2A2A2E, alpha));
				int tw = Math.round(bw * d.trail);
				if (tw > 1) UiShapes.roundRect(ctx, textX, by, tw, 5, 2, UiShapes.mulA(0xFFFFFFFF, 0.3f * alpha));
				int fw = Math.round(bw * d.frac);
				if (fw > 1) UiShapes.roundRect(ctx, textX, by, fw, 5, 2, UiShapes.mulA(hpColor(d.frac), alpha));
				label(ctx, tr, String.format(Locale.ROOT, "%.1f ХП", d.hp), textX, py + 27, dim);
				textX = px + 8;
			}
			default -> {
				UiShapes.roundRect(ctx, px, py, w, h, 7, UiShapes.mulA(o.bg, alpha));
				if (o.accentBar) UiShapes.roundRect(ctx, px + 4, py + 6, 2, h - 12, 1, UiShapes.mulA(accent, alpha));
				textX = px + (o.accentBar ? 11 : 8);
				label(ctx, tr, Bold.fit(tr, d.name, px + w - 8 - textX), textX, py + 5, name);
				int bx = textX;
				int by = py + 17;
				int bw = px + w - 8 - bx;
				UiShapes.roundRect(ctx, bx, by, bw, 6, 3, UiShapes.mulA(0xFF2A2A2E, alpha));
				int tw = Math.round(bw * d.trail);
				if (tw > 1) UiShapes.roundRect(ctx, bx, by, tw, 6, 3, UiShapes.mulA(0xFFFFFFFF, 0.35f * alpha));
				int fw = Math.round(bw * d.frac);
				if (fw > 1) UiShapes.roundRect(ctx, bx, by, fw, 6, 3, UiShapes.mulA(hpColor(d.frac), alpha));
				label(ctx, tr, String.format(Locale.ROOT, "%.1f ХП", d.hp), textX, py + 27, dim);
			}
		}
		if (o.armor) {
			int ax = style == 1 ? px + 2 : style == 4 ? px + 8 : style == 2 ? px + 10 : style == 3 ? px + 8 : px + (o.accentBar ? 11 : 8);
			drawArmor(ctx, tr, ax, py + baseH(style), alpha, d, o);
		}
		return h;
	}

	private static void drawArmor(DrawContext ctx, TextRenderer tr, int x0, int y0, float alpha, Data d, Opts o) {
		int labelColor = UiShapes.mulA(Theme.TEXT_DIM, alpha);
		boolean any = false;
		for (ItemStack st : d.stacks) {
			if (!st.isEmpty()) any = true;
		}
		label(ctx, tr, any ? "Броня:" : "Броня: нет", x0, y0 + 4, labelColor);
		if (!any) return;
		int cx = x0 + Bold.width(tr, "Броня:") + 6;
		for (ItemStack st : d.stacks) {
			if (st.isEmpty()) continue;
			if (alpha > 0.6f) ctx.drawItem(st, cx, y0);
			int ny = y0 + 17;
			if (st.isDamageable()) {
				float frac = UiShapes.clamp01(1.0f - st.getDamage() / (float) Math.max(1, st.getMaxDamage()));
				if (o.bar) {
					UiShapes.roundRect(ctx, cx, ny, 16, 2, 1, UiShapes.mulA(0xFF2A2A2E, alpha));
					int w = Math.max(1, Math.round(16 * frac));
					UiShapes.roundRect(ctx, cx, ny, w, 2, 1, UiShapes.mulA(0xFF000000 | ColorUtil.hsv(frac * 120.0f, 0.85f, 0.95f), alpha));
					ny += 3;
				}
				int pctColor = UiShapes.mulA(Theme.TEXT, alpha);
				if (o.percent && ((pctColor >>> 24) & 0xFF) >= 12) {
					String t = Math.round(frac * 100.0f) + "%";
					MatrixStack ms = ctx.getMatrices();
					ms.push();
					ms.translate(cx + 8.0f - Bold.width(tr, t) * 0.3f, ny + 1.0f, 0.0f);
					ms.scale(0.6f, 0.6f, 1.0f);
					Bold.draw(ctx, tr, t, 0, 0, pctColor);
					ms.pop();
				}
			}
			cx += CELL;
		}
	}
}
