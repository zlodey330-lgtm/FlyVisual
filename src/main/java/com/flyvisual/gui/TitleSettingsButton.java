package com.flyvisual.gui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** Небольшая кнопка «Оформление» в углу главного меню: открывает настройки темы, заставки и цвета. */
final class TitleSettingsButton {
	static final int W = 104, H = 18;
	private int x, y;
	private float hover;
	private long lastNs = System.nanoTime();

	void draw(DrawContext ctx, TextRenderer tr, int px, int py, int mx, int my, float alpha, boolean silver) {
		x = px;
		y = py;
		long now = System.nanoTime();
		float dt = Math.min(0.05f, (now - lastNs) / 1.0e9f);
		lastNs = now;
		boolean hv = hit(mx, my);
		hover += ((hv ? 1f : 0f) - hover) * Math.min(1f, dt * 14f);
		int a = Math.max(0, Math.min(255, (int) (alpha * 255)));
		if (a < 8) return;
		int base = silver ? 0xB8BDC5 : TitleTheme.map(0xB79CFF);
		int body = silver ? 0x2B2E33 : TitleTheme.map(0x1D1633);
		UiShapes.roundRect(ctx, x - 1, y - 1, W + 2, H + 2, 7, (int) (a * (0.18f + 0.35f * hover)) << 24 | (base & 0xFFFFFF));
		UiShapes.roundRect(ctx, x, y, W, H, 6, (int) (a * (0.80f + 0.12f * hover)) << 24 | (body & 0xFFFFFF));
		// значок-ползунки
		int ix = x + 8, iy = y + 5;
		int ic = a << 24 | 0xE6E9EF;
		for (int k = 0; k < 3; k++) {
			ctx.fill(ix, iy + k * 4, ix + 9, iy + k * 4 + 1, ic);
			int kx = ix + (k == 0 ? 2 : k == 1 ? 6 : 3);
			ctx.fill(kx - 1, iy + k * 4 - 1, kx + 2, iy + k * 4 + 2, a << 24 | (base & 0xFFFFFF));
		}
		ctx.drawText(tr, "Оформление", x + 22, y + 5, (a << 24) | (hv ? 0xFFFFFF : 0xDDE0E8), false);
	}

	boolean hit(double mx, double my) {
		return mx >= x && mx <= x + W && my >= y && my <= y + H;
	}
}
