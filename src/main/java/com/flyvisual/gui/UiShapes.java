package com.flyvisual.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;

/** Небольшие помощники для рисования: закруглённые прямоугольники и работа с цветом. */
public final class UiShapes {
	private UiShapes() {
	}

	public static float clamp01(float v) {
		return Math.max(0.0f, Math.min(1.0f, v));
	}

	/** Умножает прозрачность цвета ARGB на m (0..1). */
	public static int mulA(int argb, float m) {
		int a = Math.round(((argb >>> 24) & 0xFF) * clamp01(m));
		return (a << 24) | (argb & 0xFFFFFF);
	}

	public static int lerp(int c1, int c2, float t) {
		t = clamp01(t);
		int a = Math.round(((c1 >>> 24) & 0xFF) * (1 - t) + ((c2 >>> 24) & 0xFF) * t);
		int r = Math.round(((c1 >> 16) & 0xFF) * (1 - t) + ((c2 >> 16) & 0xFF) * t);
		int g = Math.round(((c1 >> 8) & 0xFF) * (1 - t) + ((c2 >> 8) & 0xFF) * t);
		int b = Math.round((c1 & 0xFF) * (1 - t) + (c2 & 0xFF) * t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	/** Заготовленные отступы скруглений для радиусов 0..32 (чтобы не считать корни каждый кадр). */
	private static final int[][] INSETS = new int[33][];

	private static int[] insets(int r) {
		int[] t = r < INSETS.length ? INSETS[r] : null;
		if (t != null) return t;
		t = new int[r];
		for (int row = 0; row < r; row++) {
			double dy = r - (row + 0.5);
			double dx = Math.sqrt(Math.max(0.0, (double) r * r - dy * dy));
			t[row] = (int) Math.round(r - dx);
		}
		if (r < INSETS.length) INSETS[r] = t;
		return t;
	}

	/** Закруглённый прямоугольник, рисуется построчно. */
	public static void roundRect(DrawContext ctx, int x, int y, int w, int h, int radius, int argb) {
		if (((argb >>> 24) & 0xFF) == 0 || w <= 0 || h <= 0) return;
		int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
		if (r == 0) {
			ctx.fill(x, y, x + w, y + h, argb);
			return;
		}

		// Все полосы пишутся в один буфер и уходят видеокарте одним вызовом (раньше каждая полоса была отдельным вызовом,
		// из-за чего HUD с десятком плашек заметно ронял FPS)
		Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
		VertexConsumer vc = ctx.getVertexConsumers().getBuffer(RenderLayer.getGui());
		int midTop = r;
		int midBottom = h - r;
		if (midBottom > midTop) {
			quad(vc, m, x, y + midTop, x + w, y + midBottom, argb);
		}
		int[] ins = insets(r);
		for (int row = 0; row < r; row++) {
			int inset = ins[row];
			quad(vc, m, x + inset, y + row, x + w - inset, y + row + 1, argb);
			int rowB = h - 1 - row;
			if (rowB >= midTop && rowB != row) {
				quad(vc, m, x + inset, y + rowB, x + w - inset, y + rowB + 1, argb);
			}
		}
		ctx.draw();
	}

	private static void quad(VertexConsumer vc, Matrix4f m, float x1, float y1, float x2, float y2, int argb) {
		if (x2 <= x1 || y2 <= y1) return;
		vc.vertex(m, x1, y1, 0.0f).color(argb).next();
		vc.vertex(m, x1, y2, 0.0f).color(argb).next();
		vc.vertex(m, x2, y2, 0.0f).color(argb).next();
		vc.vertex(m, x2, y1, 0.0f).color(argb).next();
	}
}
