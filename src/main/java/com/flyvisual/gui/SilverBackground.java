package com.flyvisual.gui;

import net.minecraft.client.gui.DrawContext;

import static com.flyvisual.gui.QuadBatch.col;

/**
 * Фон темы «Серебро»: графитово-серый градиент, несколько очень мягких пятен света, которые медленно дрейфуют,
 * редкая пыль и виньетка. Всё спокойно и без резких движений; от мыши не зависит. Один пакет за кадр.
 */
public final class SilverBackground {
	private static final QuadBatch FX = new QuadBatch();

	private SilverBackground() {
	}

	public static void draw(DrawContext ctx, int w, int h, float t) {
		FX.setTint(null);
		FX.begin(ctx.getMatrices());
		try {
			FX.gradV(0, 0, w, h, 0xFF121315, 0xFF1D1F22);
			FX.additive(true);
			for (int i = 0; i < 4; i++) {
				float ph = i * 1.7f;
				float x = w * (0.18f + 0.22f * i + 0.04f * (float) Math.sin(t * 0.11f + ph));
				float y = h * (0.30f + 0.22f * (i % 2) + 0.05f * (float) Math.sin(t * 0.09f + ph * 1.4f));
				float r = h * (0.55f + 0.08f * (float) Math.sin(t * 0.07f + ph));
				FX.glow(x, y, r, col(0.075f, 0xA9AEB6), col(0.0f, 0xA9AEB6));
			}
			float k = Math.max(1.0f, h / 540.0f);
			for (int i = 0; i < 46; i++) {
				float sp = 2.0f + Rnd.get(i, 3) * 5.0f;
				float x = (Rnd.get(i, 1) * w + t * sp * k) % w;
				float y = ((Rnd.get(i, 2) * h - t * sp * 0.6f * k) % h + h) % h;
				float tw = 0.5f + 0.5f * (float) Math.sin(t * (0.5f + Rnd.get(i, 4)) + i);
				float a = (0.05f + 0.20f * tw) * (0.4f + 0.6f * Rnd.get(i, 5));
				float sz = (Rnd.get(i, 6) > 0.9f ? 2.0f : 1.2f) * k;
				FX.rect(x, y, x + sz, y + sz, col(a, 0xD5D9DF));
			}
			FX.additive(false);
			FX.gradV(0, h * 0.7f, w, h, 0x00000000, 0x66000000);
			FX.gradV(0, 0, w, h * 0.18f, 0x4D000000, 0x00000000);
		} finally {
			FX.flush();
		}
	}
}
