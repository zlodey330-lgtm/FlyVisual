package com.flyvisual.fpsboost;

import com.flyvisual.config.Theme;
import com.flyvisual.gui.UiShapes;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** Общие кусочки оформления для окон автонастройки и профилей: плавность, текст с прозрачностью, кольцо, спиннер, частицы. */
final class PerfUi {
	static final int W = 440;
	static final int H = 250;

	private PerfUi() {
	}

	static float clamp01(float v) {
		return v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);
	}

	/** Плавное 0..1 (smoothstep). */
	static float ease(float v) {
		v = clamp01(v);
		return v * v * (3.0f - 2.0f * v);
	}

	/** Мягкий выезд с небольшим перелётом. */
	static float back(float v) {
		v = clamp01(v);
		float c = 1.4f;
		float t = v - 1.0f;
		return 1.0f + (c + 1.0f) * t * t * t + c * t * t;
	}

	static int argb(int rgb, float alpha) {
		int a = Math.round(clamp01(alpha) * 255.0f);
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	static int accent() {
		return Theme.accent() & 0xFFFFFF;
	}

	static void text(DrawContext c, TextRenderer tr, String s, int x, int y, int rgb, float alpha) {
		int a = Math.round(clamp01(alpha) * 255.0f);
		if (a <= 6 || s == null || s.isEmpty()) return;
		c.drawText(tr, s, x, y, (a << 24) | (rgb & 0xFFFFFF), false);
	}

	static void textCenter(DrawContext c, TextRenderer tr, String s, int cx, int y, int rgb, float alpha) {
		text(c, tr, s, cx - tr.getWidth(s) / 2, y, rgb, alpha);
	}

	/** Печатает строку по буквам: progress 0..1. */
	static String typed(String s, float progress) {
		int n = Math.round(s.length() * clamp01(progress));
		return s.substring(0, n);
	}

	static String fit(TextRenderer tr, String s, int width) {
		return tr.getWidth(s) <= width ? s : tr.trimToWidth(s, Math.max(0, width - 6)) + "…";
	}

	/** Кольцо из точек: заполнено frac (0..1) по часовой от верха. */
	static void ring(DrawContext c, int cx, int cy, int r, float frac, int rgbOn, float alpha) {
		int n = 72;
		for (int i = 0; i < n; i++) {
			double a = -Math.PI / 2 + i * (Math.PI * 2 / n);
			int x = cx + (int) Math.round(Math.cos(a) * r);
			int y = cy + (int) Math.round(Math.sin(a) * r);
			boolean on = i < frac * n;
			int col = on ? argb(rgbOn, alpha) : argb(0xFFFFFF, 0.08f * alpha);
			c.fill(x - 1, y - 1, x + 2, y + 2, col);
		}
	}

	/** Крутящийся спиннер из восьми точек. */
	static void spinner(DrawContext c, int cx, int cy, int r, float time, int rgb, float alpha) {
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4;
			float k = ((time * 1.6f - i / 8.0f) % 1.0f + 1.0f) % 1.0f;
			int x = cx + (int) Math.round(Math.cos(a) * r);
			int y = cy + (int) Math.round(Math.sin(a) * r);
			c.fill(x, y, x + 2, y + 2, argb(rgb, alpha * (0.25f + 0.75f * (1.0f - k))));
		}
	}

	/** Галочка из пикселей. */
	static void check(DrawContext c, int x, int y, int rgb, float alpha) {
		int col = argb(rgb, alpha);
		c.fill(x, y + 4, x + 2, y + 6, col);
		c.fill(x + 1, y + 5, x + 3, y + 7, col);
		c.fill(x + 2, y + 4, x + 4, y + 6, col);
		c.fill(x + 3, y + 3, x + 5, y + 5, col);
		c.fill(x + 4, y + 2, x + 6, y + 4, col);
		c.fill(x + 5, y + 1, x + 7, y + 3, col);
	}

	/** Плавающий фон: мягкие светящиеся шары и искры. */
	static void background(DrawContext c, int w, int h, float t, int rgb) {
		c.fill(0, 0, w, h, 0xC00A0E15);
		for (int i = 0; i < 4; i++) {
			float x = w * (0.5f + 0.38f * (float) Math.sin(t * 0.21f + i * 1.7f));
			float y = h * (0.5f + 0.34f * (float) Math.cos(t * 0.17f + i * 2.3f));
			for (int k = 0; k < 3; k++) {
				int r = 64 - k * 16;
				UiShapes.roundRect(c, (int) x - r, (int) y - r, r * 2, r * 2, r, argb(rgb, 0.025f));
			}
		}
		for (int i = 0; i < 26; i++) {
			float seed = i * 12.9898f;
			float fx = (float) ((Math.sin(seed) * 43758.5453) % 1.0);
			if (fx < 0) fx += 1.0f;
			float sp = 0.03f + 0.04f * ((i * 7) % 5) / 5.0f;
			float fy = 1.0f - ((t * sp + i * 0.137f) % 1.0f);
			int x = (int) (fx * w);
			int y = (int) (fy * h);
			float a = 0.5f * (float) Math.sin(Math.PI * fy);
			c.fill(x, y, x + 2, y + 2, argb(rgb, a * 0.5f));
		}
	}

	/** Панель с мерцающей рамкой. */
	static void panel(DrawContext c, int x, int y, int w, int h, float t, int rgb, float alpha) {
		float glow = 0.5f + 0.5f * (float) Math.sin(t * 2.0f);
		UiShapes.roundRect(c, x - 2, y - 2, w + 4, h + 4, 10, argb(rgb, (0.10f + 0.12f * glow) * alpha));
		UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 9, argb(rgb, (0.35f + 0.25f * glow) * alpha));
		UiShapes.roundRect(c, x, y, w, h, 8, argb(0x10151E, 0.97f * alpha));
	}

	/** Полоса с бегущим бликом. */
	static void bar(DrawContext c, int x, int y, int w, int h, float frac, float t, int rgb, float alpha) {
		UiShapes.roundRect(c, x, y, w, h, h / 2, argb(0xFFFFFF, 0.08f * alpha));
		int fw = Math.round(w * clamp01(frac));
		if (fw < h) fw = frac > 0.0f ? h : 0;
		if (fw > 0) {
			UiShapes.roundRect(c, x, y, fw, h, h / 2, argb(rgb, alpha));
			int sx = x + (int) (((t * 0.9f) % 1.0f) * (fw + 24)) - 24;
			int x0 = Math.max(x + 2, sx);
			int x1 = Math.min(x + fw - 2, sx + 18);
			if (x1 > x0) c.fill(x0, y + 1, x1, y + h - 1, argb(0xFFFFFF, 0.28f * alpha));
		}
	}
}
