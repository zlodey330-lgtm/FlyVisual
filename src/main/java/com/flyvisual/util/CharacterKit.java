package com.flyvisual.util;

import java.util.function.Consumer;

/**
 * Помощники для сборки персонажей: все размеры в пикселях (1/16 блока), как у скина.
 * Форма задаётся эллипсоидами, трубками и коробками, цвет задаётся функцией от точки.
 * Один и тот же код даёт и блочную (Voxel), и гладкую детализированную (HD, Shader) модель.
 */
final class CharacterKit {
	private static final float R = CharacterModel.R;

	/** Цвет в точке (в пикселях). */
	interface P {
		int c(float x, float y, float z);
	}

	private CharacterKit() {
	}

	/** Обёртка над Voxels с пиксельными координатами. */
	static final class Px {
		final Voxels v;

		Px(Voxels v) {
			this.v = v;
		}

		private static final double D = CharacterModel.R;

		private static Voxels.Paint w(P p) {
			return (x, y, z) -> p.c(x / R, y / R, z / R);
		}

		private static Voxels.Shape sh(Shape s) {
			return (x, y, z) -> s.in(x / R, y / R, z / R);
		}

		interface Shape {
			boolean in(float x, float y, float z);
		}

		void ell(double cx, double cy, double cz, double rx, double ry, double rz, P p) {
			v.ellipsoid((float) (cx * D), (float) (cy * D), (float) (cz * D), (float) (rx * D), (float) (ry * D), (float) (rz * D), w(p));
		}

		void box(double x0, double y0, double z0, double x1, double y1, double z1, P p) {
			v.box((float) (x0 * D), (float) (y0 * D), (float) (z0 * D), (float) (x1 * D), (float) (y1 * D), (float) (z1 * D), w(p));
		}

		void tube(double ax, double ay, double az, double ra, double bx, double by, double bz, double rb, P p) {
			v.tube((float) (ax * D), (float) (ay * D), (float) (az * D), (float) (ra * D), (float) (bx * D), (float) (by * D), (float) (bz * D), (float) (rb * D), w(p));
		}

		/** Произвольная форма внутри габаритов. */
		void fill(double x0, double y0, double z0, double x1, double y1, double z1, Shape s, P p) {
			v.fill((float) (x0 * D), (float) (y0 * D), (float) (z0 * D), (float) (x1 * D), (float) (y1 * D), (float) (z1 * D), sh(s), w(p));
		}

		void paintEll(double cx, double cy, double cz, double rx, double ry, double rz, P p) {
			v.paintEllipsoid((float) (cx * D), (float) (cy * D), (float) (cz * D), (float) (rx * D), (float) (ry * D), (float) (rz * D), w(p));
		}

		void paintIn(double x0, double y0, double z0, double x1, double y1, double z1, Shape s, P p) {
			v.paintOver((float) (x0 * D), (float) (y0 * D), (float) (z0 * D), (float) (x1 * D), (float) (y1 * D), (float) (z1 * D), sh(s), w(p));
		}

		void carve(double x0, double y0, double z0, double x1, double y1, double z1, Shape s) {
			v.carve((float) (x0 * D), (float) (y0 * D), (float) (z0 * D), (float) (x1 * D), (float) (y1 * D), (float) (z1 * D), sh(s));
		}

		void carveEll(double cx, double cy, double cz, double rx, double ry, double rz) {
			v.carve((float) ((cx - rx) * D), (float) ((cy - ry) * D), (float) ((cz - rz) * D), (float) ((cx + rx) * D), (float) ((cy + ry) * D), (float) ((cz + rz) * D), (x, y, z) -> {
				double a = (x / D - cx) / rx;
				double b = (y / D - cy) / ry;
				double c = (z / D - cz) / rz;
				return a * a + b * b + c * c <= 1.0;
			});
		}

		void dot(double x, double y, double z, int rgb) {
			v.dot((float) (x * D), (float) (y * D), (float) (z * D), rgb);
		}
	}

	static P flat(int rgb) {
		return (x, y, z) -> rgb;
	}

	/** Цвет с лёгкой зернистостью и мягкими пятнами: живая поверхность вместо плоской заливки. */
	static P tex(int base, double grain, double blotch) {
		return (x, y, z) -> {
			float g = (Voxels.grain(x, y, z, 1.0f) - 0.5f) * (float) grain;
			float b = (Voxels.noise(x * 0.35f, y * 0.35f, z * 0.35f) - 0.5f) * (float) blotch;
			return Voxels.lum(base, 1.0f + g + b);
		};
	}

	static P tex(int base) {
		return tex(base, 0.12f, 0.22f);
	}

	/** Смешивает две краски по высоте (градиент снизу вверх между y0 и y1). */
	static P grad(int lo, int hi, double y0, double y1, double grain) {
		return (x, y, z) -> {
			float t = Voxels.smooth((float) y0, (float) y1, y);
			float g = (Voxels.grain(x, y, z, 1.0f) - 0.5f) * (float) grain;
			return Voxels.lum(Voxels.mix(lo, hi, t), 1.0f + g);
		};
	}

	/** Полосы вдоль оси Y: цвет a и b с периодом period. */
	static P stripes(int a, int b, float period, float phase) {
		return (x, y, z) -> {
			float t = ((y + phase) / period) % 1.0f;
			if (t < 0) t += 1.0f;
			return t < 0.5f ? a : b;
		};
	}

	static boolean inPoly(float x, float y, float[] poly) {
		boolean in = false;
		int n = poly.length / 2;
		for (int i = 0, j = n - 1; i < n; j = i++) {
			float xi = poly[i * 2];
			float yi = poly[i * 2 + 1];
			float xj = poly[j * 2];
			float yj = poly[j * 2 + 1];
			if (((yi > y) != (yj > y)) && (x < (xj - xi) * (y - yi) / (yj - yi) + xi)) in = !in;
		}
		return in;
	}

	/**
	 * Создаёт часть: габариты (x0..x1 и т.д.) в пикселях, точка вращения (px, py, pz) в пикселях, рисует функция f.
	 * Габариты расширяются на пиксель, чтобы сглаживание не обрезало края.
	 */
	static PetModel.Part mk(CharacterModel m, String name, PetModel.Part parent, double pvx, double pvy, double pvz,
							double x0, double y0, double z0, double x1, double y1, double z1, Consumer<Px> f) {
		double pad = 1.0;
		Voxels v = new Voxels(R, (float) ((x0 - pad) * R), (float) ((y0 - pad) * R), (float) ((z0 - pad) * R), (float) ((x1 + pad) * R), (float) ((y1 + pad) * R), (float) ((z1 + pad) * R));
		f.accept(new Px(v));
		return m.addBlocky(name, parent, (float) (pvx * R), (float) (pvy * R), (float) (pvz * R), v);
	}

	/** Пустая часть-узел (без сетки): корень, суставы. */
	static PetModel.Part node(CharacterModel m, String name, PetModel.Part parent, double pvx, double pvy, double pvz) {
		return m.add(name, parent, (float) (pvx * R), (float) (pvy * R), (float) (pvz * R), null);
	}

	static int rgb(int r, int g, int b) {
		return (r << 16) | (g << 8) | b;
	}

	/** Точка на расстоянии от отрезка (для рисования линий и жилок). */
	static float segDist(float x, float y, float ax, float ay, float bx, float by) {
		float dx = bx - ax;
		float dy = by - ay;
		float l2 = dx * dx + dy * dy;
		float t = l2 < 1.0e-6f ? 0.0f : ((x - ax) * dx + (y - ay) * dy) / l2;
		t = Math.max(0.0f, Math.min(1.0f, t));
		float px = ax + dx * t - x;
		float py = ay + dy * t - y;
		return (float) Math.sqrt(px * px + py * py);
	}
}
