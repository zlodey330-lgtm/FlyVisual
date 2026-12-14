package com.flyvisual.gui.arcade;

import net.minecraft.client.gui.DrawContext;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;

/** Шахматные фигуры, нарисованные многоугольниками (без текстур): объёмная заливка, свет слева, тень справа, контур. */
final class PieceArt {
	private PieceArt() {
	}

	private static final float[][][] SHAPES = new float[7][][];

	private static float[] mirror(float[] half) {
		int n = half.length / 2;
		float[] out = new float[n * 4];
		for (int i = 0; i < n; i++) {
			out[i * 2] = 50f + half[i * 2];
			out[i * 2 + 1] = half[i * 2 + 1];
		}
		for (int i = 0; i < n; i++) {
			out[(n + i) * 2] = 50f - half[(n - 1 - i) * 2];
			out[(n + i) * 2 + 1] = half[(n - 1 - i) * 2 + 1];
		}
		return out;
	}

	private static float[] circle(float cx, float cy, float r) {
		float[] o = new float[32];
		for (int i = 0; i < 16; i++) {
			double a = i * Math.PI * 2 / 16;
			o[i * 2] = cx + (float) Math.cos(a) * r;
			o[i * 2 + 1] = cy + (float) Math.sin(a) * r;
		}
		return o;
	}

	private static float[] rect(float x0, float y0, float x1, float y1) {
		return new float[]{x0, y0, x1, y0, x1, y1, x0, y1};
	}

	static {
		float[] base = rect(22, 82, 78, 92);
		float[] base2 = rect(28, 76, 72, 84);
		// 1 пешка
		SHAPES[1] = new float[][]{mirror(new float[]{0, 38, 8, 40, 11, 46, 9, 54, 12, 62, 16, 72, 22, 78}), circle(50, 30, 13), base};
		// 2 конь
		SHAPES[2] = new float[][]{{26, 82, 30, 66, 38, 52, 36, 44, 24, 46, 20, 40, 34, 24, 38, 12, 44, 18, 52, 14, 62, 28, 72, 50, 74, 70, 76, 82}, base};
		// 3 слон
		SHAPES[3] = new float[][]{mirror(new float[]{0, 10, 7, 20, 11, 32, 8, 42, 12, 47, 10, 52, 6, 54, 9, 66, 16, 76, 22, 80}), circle(50, 9, 4), base};
		// 4 ладья
		SHAPES[4] = new float[][]{rect(28, 14, 38, 28), rect(45, 14, 55, 28), rect(62, 14, 72, 28),
				{30, 26, 70, 26, 68, 40, 64, 66, 72, 76, 72, 82, 28, 82, 28, 76, 36, 66, 32, 40}, base};
		// 5 ферзь
		SHAPES[5] = new float[][]{{22, 28, 34, 62, 38, 38, 44, 62, 50, 24, 56, 62, 62, 38, 66, 62, 78, 28, 72, 74, 76, 80, 24, 80, 28, 74},
				circle(22, 25, 4.5f), circle(36, 33, 4), circle(50, 19, 4.5f), circle(64, 33, 4), circle(78, 25, 4.5f), base};
		// 6 король
		SHAPES[6] = new float[][]{mirror(new float[]{0, 26, 12, 30, 15, 38, 11, 50, 9, 62, 14, 72, 22, 78}),
				rect(46, 5, 54, 26), rect(40, 10, 60, 17), base, base2};
	}

	// Пакетная отрисовка: все полосы фигуры уходят видеокарте одним вызовом (раньше каждая полоса была отдельным вызовом,
	// и одна доска с фигурами давала тысячи вызовов за кадр)
	private static VertexConsumer bvc;
	private static Matrix4f bm;
	private static boolean batching;
	private static float[] xs = new float[64];

	static void beginBatch(DrawContext c) {
		bvc = c.getVertexConsumers().getBuffer(RenderLayer.getGui());
		bm = c.getMatrices().peek().getPositionMatrix();
		batching = true;
	}

	static void endBatch(DrawContext c) {
		batching = false;
		bvc = null;
		bm = null;
		c.draw();
	}

	private static void quad(float x1, float y1, float x2, float y2, int argb) {
		bvc.vertex(bm, x1, y1, 0.0f).color(argb).next();
		bvc.vertex(bm, x1, y2, 0.0f).color(argb).next();
		bvc.vertex(bm, x2, y2, 0.0f).color(argb).next();
		bvc.vertex(bm, x2, y1, 0.0f).color(argb).next();
	}

	static void fillPoly(DrawContext c, float[] p, int ox, int oy, float s, int argb, int clipL, int clipR) {
		boolean own = !batching;
		if (own) beginBatch(c);
		int n = p.length / 2;
		float minY = 1e9f, maxY = -1e9f;
		for (int i = 0; i < n; i++) {
			minY = Math.min(minY, p[i * 2 + 1]);
			maxY = Math.max(maxY, p[i * 2 + 1]);
		}
		int y0 = (int) Math.floor(oy + minY * s), y1 = (int) Math.ceil(oy + maxY * s);
		if (xs.length < n + 2) xs = new float[n + 2];
		for (int y = y0; y <= y1; y++) {
			float yy = (y + 0.5f - oy) / s;
			int cnt = 0;
			for (int i = 0; i < n; i++) {
				int j = (i + 1) % n;
				float ay = p[i * 2 + 1], by = p[j * 2 + 1];
				if ((ay <= yy && by > yy) || (by <= yy && ay > yy)) {
					float t = (yy - ay) / (by - ay);
					xs[cnt++] = p[i * 2] + (p[j * 2] - p[i * 2]) * t;
				}
			}
			java.util.Arrays.sort(xs, 0, cnt);
			for (int k = 0; k + 1 < cnt; k += 2) {
				int xa = Math.max(clipL, (int) Math.floor(ox + xs[k] * s));
				int xb = Math.min(clipR, (int) Math.ceil(ox + xs[k + 1] * s));
				if (xb > xa) quad(xa, y, xb, y + 1, argb);
			}
		}
		if (own) endBatch(c);
	}

	/** Рисует фигуру type (1..6) в квадрате (x,y,size). */
	static void draw(DrawContext c, int type, boolean white, int x, int y, int size, float alpha) {
		float[][] polys = SHAPES[type];
		float s = size / 100.0f;
		beginBatch(c);
		int a = (int) (Math.max(0f, Math.min(1f, alpha)) * 255) << 24;
		int outline = white ? 0x55503C28 : 0xCC000000;
		int body = white ? 0xF2EBDD : 0x2B2B33;
		int light = white ? 0xFFFFFF : 0x5A5A68;
		int shade = white ? 0xC9BBA0 : 0x14141A;
		for (float[] p : polys) {
			fillPoly(c, p, x - 1, y, s, a | outline, Integer.MIN_VALUE, Integer.MAX_VALUE);
			fillPoly(c, p, x + 1, y, s, a | outline, Integer.MIN_VALUE, Integer.MAX_VALUE);
			fillPoly(c, p, x, y - 1, s, a | outline, Integer.MIN_VALUE, Integer.MAX_VALUE);
		}
		int cx = x + size / 2;
		for (float[] p : polys) {
			fillPoly(c, p, x, y, s, a | body, Integer.MIN_VALUE, Integer.MAX_VALUE);
			fillPoly(c, p, x, y, s, a | shade, cx + size / 9, Integer.MAX_VALUE);
			fillPoly(c, p, x, y, s, a | light, Integer.MIN_VALUE, cx - size / 6);
		}
		if (type == 2) {
			int ex = x + (int) (44 * s), ey = y + (int) (30 * s);
			quad(ex, ey, ex + Math.max(2, (int) (4 * s)), ey + Math.max(2, (int) (4 * s)), a | (white ? 0x222222 : 0xDDDDDD));
		}
		endBatch(c);
	}
}
