package com.flyvisual.gui.arcade;

import net.minecraft.client.gui.DrawContext;

/** Масти и звезда джокера, нарисованные многоугольниками (без зависимости от шрифта). Порядок мастей: 0 пики, 1 черви, 2 бубны, 3 трефы. */
final class SuitArt {
	private SuitArt() {
	}

	private static final float[] HEART = heart(false);
	private static final float[] SPADE_TOP = heart(true);
	private static final float[] DIAMOND = {50, 0, 88, 50, 50, 100, 12, 50};
	private static final float[] SPADE_STEM = {44, 66, 56, 66, 64, 100, 36, 100};
	private static final float[] CLUB_STEM = {44, 55, 56, 55, 64, 100, 36, 100};
	private static final float[] C1 = circle(50, 27, 24), C2 = circle(26, 60, 24), C3 = circle(74, 60, 24), CC = circle(50, 55, 14);
	private static final float[] STAR = star();

	private static float[] heart(boolean flip) {
		int n = 56;
		float[] p = new float[n * 2];
		float minX = 1e9f, maxX = -1e9f, minY = 1e9f, maxY = -1e9f;
		float[] raw = new float[n * 2];
		for (int i = 0; i < n; i++) {
			double t = Math.PI * 2 * i / n;
			double x = 16 * Math.pow(Math.sin(t), 3);
			double y = -(13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t));
			raw[i * 2] = (float) x;
			raw[i * 2 + 1] = (float) y;
			minX = Math.min(minX, (float) x);
			maxX = Math.max(maxX, (float) x);
			minY = Math.min(minY, (float) y);
			maxY = Math.max(maxY, (float) y);
		}
		float hh = flip ? 76f : 100f;
		for (int i = 0; i < n; i++) {
			float nx = (raw[i * 2] - minX) / (maxX - minX) * 100f;
			float ny = (raw[i * 2 + 1] - minY) / (maxY - minY);
			p[i * 2] = nx;
			p[i * 2 + 1] = flip ? (1f - ny) * hh : ny * hh;
		}
		return p;
	}

	private static float[] circle(float cx, float cy, float r) {
		int n = 22;
		float[] p = new float[n * 2];
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			p[i * 2] = cx + (float) Math.cos(a) * r;
			p[i * 2 + 1] = cy + (float) Math.sin(a) * r;
		}
		return p;
	}

	private static float[] star() {
		float[] p = new float[20];
		for (int i = 0; i < 10; i++) {
			double a = -Math.PI / 2 + Math.PI * i / 5;
			float r = i % 2 == 0 ? 50 : 21;
			p[i * 2] = 50 + (float) Math.cos(a) * r;
			p[i * 2 + 1] = 52 + (float) Math.sin(a) * r;
		}
		return p;
	}

	static void draw(DrawContext c, int suit, int x, int y, int size, int argb) {
		float s = size / 100f;
		int lo = Integer.MIN_VALUE, hi = Integer.MAX_VALUE;
		switch (suit) {
			case 0 -> {
				PieceArt.fillPoly(c, SPADE_TOP, x, y, s, argb, lo, hi);
				PieceArt.fillPoly(c, SPADE_STEM, x, y, s, argb, lo, hi);
			}
			case 1 -> PieceArt.fillPoly(c, HEART, x, y, s, argb, lo, hi);
			case 2 -> PieceArt.fillPoly(c, DIAMOND, x, y, s, argb, lo, hi);
			default -> {
				PieceArt.fillPoly(c, C1, x, y, s, argb, lo, hi);
				PieceArt.fillPoly(c, C2, x, y, s, argb, lo, hi);
				PieceArt.fillPoly(c, C3, x, y, s, argb, lo, hi);
				PieceArt.fillPoly(c, CC, x, y, s, argb, lo, hi);
				PieceArt.fillPoly(c, CLUB_STEM, x, y, s, argb, lo, hi);
			}
		}
	}

	static void star(DrawContext c, int x, int y, int size, int argb) {
		PieceArt.fillPoly(c, STAR, x, y, size / 100f, argb, Integer.MIN_VALUE, Integer.MAX_VALUE);
	}
}
