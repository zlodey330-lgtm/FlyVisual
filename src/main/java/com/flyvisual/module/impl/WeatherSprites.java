package com.flyvisual.module.impl;

/**
 * Атлас спрайтов погоды: снежинки, листья, лепестки, капли, лужи и свечения.
 * Всё рисуется программно (без файлов картинок) один раз при включении погоды, в фоновом потоке.
 * Этот класс не зависит от Minecraft: он только заполняет массив пикселей (формат ABGR).
 * Светящиеся спрайты (additive) хранят яркость в цвете, а прозрачность у них всегда 1.
 */
final class WeatherSprites {
	static final int CELL = 64;
	static final int GRID = 8;
	static final int SIZE = CELL * GRID;

	static final int SNOW0 = 0; // 0..7
	static final int LEAF0 = 8; // 8..15
	static final int PETAL0 = 16; // 16..21
	static final int DROP = 22;
	static final int SPLASH = 23;
	static final int GLOW = 24;
	static final int RING = 25;
	static final int PUDDLE0 = 26; // 26..27
	static final int RAY = 28;
	static final int SEED = 29;
	static final int SPARKLE = 30;
	static final int FIREFLY = 31;
	static final int PATCH = 32;
	static final int COUNT = 33;

	static final int SNOW_KINDS = 8;
	static final int LEAF_KINDS = 8;
	static final int PETAL_KINDS = 6;

	private static volatile int[] pixels;
	private static boolean started;

	private WeatherSprites() {
	}

	/** Запускает генерацию в фоне (один раз). */
	static synchronized void start() {
		if (started) return;
		started = true;
		Thread t = new Thread(() -> {
			try {
				pixels = generate();
			} catch (Throwable error) {
				started = false;
			}
		}, "FlyVisual-WeatherSprites");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		t.start();
	}

	/** Готовые пиксели или null, если ещё считаются. */
	static int[] ready() {
		return pixels;
	}

	static boolean isAdditive(int id) {
		return id == GLOW || id == RAY || id == SPARKLE || id == FIREFLY;
	}

	/** Левый край ячейки в долях атласа (с отступом в полпикселя). */
	static float u0(int id) {
		return ((id % GRID) * CELL + 0.5f) / SIZE;
	}

	static float u1(int id) {
		return ((id % GRID + 1) * CELL - 0.5f) / SIZE;
	}

	static float v0(int id) {
		return ((id / GRID) * CELL + 0.5f) / SIZE;
	}

	static float v1(int id) {
		return ((id / GRID + 1) * CELL - 0.5f) / SIZE;
	}

	// ---------- генерация ----------

	private static final int SS = 3;

	// Результат sample(): прозрачность и цвет (0..1)
	private static float oa;
	private static float or;
	private static float og;
	private static float ob;

	static int[] generate() {
		int[] px = new int[SIZE * SIZE];
		for (int id = 0; id < COUNT; id++) {
			paintCell(px, id);
		}
		return px;
	}

	private static void paintCell(int[] px, int id) {
		int ox = (id % GRID) * CELL;
		int oy = (id / GRID) * CELL;
		boolean add = isAdditive(id);
		for (int cy = 0; cy < CELL; cy++) {
			for (int cx = 0; cx < CELL; cx++) {
				float sa = 0.0f;
				float sr = 0.0f;
				float sg = 0.0f;
				float sb = 0.0f;
				for (int j = 0; j < SS; j++) {
					for (int i = 0; i < SS; i++) {
						float x = ((cx + (i + 0.5f) / SS) / CELL) * 2.0f - 1.0f;
						float y = 1.0f - ((cy + (j + 0.5f) / SS) / CELL) * 2.0f;
						oa = 0.0f;
						or = og = ob = 1.0f;
						sample(id, x, y);
						sa += oa;
						sr += oa * or;
						sg += oa * og;
						sb += oa * ob;
					}
				}
				float n = SS * SS;
				float a = sa / n;
				float r = 1.0f;
				float g = 1.0f;
				float b = 1.0f;
				if (sa > 1.0e-5f) {
					r = sr / sa;
					g = sg / sa;
					b = sb / sa;
				}
				int ia;
				int ir;
				int ig;
				int ib;
				if (add) {
					// яркость в цвете, прозрачность 1
					ia = 255;
					ir = to255(r * a);
					ig = to255(g * a);
					ib = to255(b * a);
				} else {
					ia = to255(a);
					ir = to255(r);
					ig = to255(g);
					ib = to255(b);
				}
				// ABGR
				px[(oy + cy) * SIZE + ox + cx] = (ia << 24) | (ib << 16) | (ig << 8) | ir;
			}
		}
	}

	private static int to255(float v) {
		int i = Math.round(v * 255.0f);
		return i < 0 ? 0 : (i > 255 ? 255 : i);
	}

	private static void sample(int id, float x, float y) {
		if (id < LEAF0) {
			snow(id - SNOW0, x, y);
		} else if (id < PETAL0) {
			leaf(id - LEAF0, x, y);
		} else if (id < DROP) {
			petal(id - PETAL0, x, y);
		} else {
			switch (id) {
				case DROP -> drop(x, y);
				case SPLASH -> splash(x, y);
				case GLOW -> glow(x, y);
				case RING -> ring(x, y);
				case PUDDLE0 -> puddle(0, x, y);
				case PUDDLE0 + 1 -> puddle(1, x, y);
				case RAY -> ray(x, y);
				case SEED -> seed(x, y);
				case SPARKLE -> sparkle(x, y);
				case FIREFLY -> firefly(x, y);
				case PATCH -> patch(x, y);
				default -> {
				}
			}
		}
	}

	// ---------- вспомогательное ----------

	private static float sstep(float a, float b, float v) {
		float t = (v - a) / (b - a);
		t = t < 0.0f ? 0.0f : (t > 1.0f ? 1.0f : t);
		return t * t * (3.0f - 2.0f * t);
	}

	private static float segDist(float px, float py, float ax, float ay, float bx, float by) {
		float dx = bx - ax;
		float dy = by - ay;
		float l2 = dx * dx + dy * dy;
		float t = l2 < 1.0e-9f ? 0.0f : ((px - ax) * dx + (py - ay) * dy) / l2;
		t = t < 0.0f ? 0.0f : (t > 1.0f ? 1.0f : t);
		float cx = ax + dx * t - px;
		float cy = ay + dy * t - py;
		return (float) Math.sqrt(cx * cx + cy * cy);
	}

	private static float hexDist(float x, float y) {
		float a = Math.abs(y);
		float b = Math.abs(x * 0.8660254f + y * 0.5f);
		float c = Math.abs(x * 0.8660254f - y * 0.5f);
		return Math.max(a, Math.max(b, c));
	}

	// ---------- снежинки ----------

	private static final float C60 = 0.5f;
	private static final float S60 = 0.8660254f;

	private static void snow(int k, float x, float y) {
		float r = (float) Math.sqrt(x * x + y * y);
		if (r > 1.0f) return;
		float a = 0.0f;
		float shade = 1.0f;
		if (k == 7) {
			// мягкая пушистая снежинка
			float v = (float) Math.exp(-r * r * 6.0f);
			oa = v;
			or = 1.0f;
			og = 1.0f;
			ob = 1.0f;
			return;
		}
		if (k == 5) {
			// кристалл-столбик, повёрнутый
			float ca = 0.9063f;
			float sa = 0.4226f;
			float xr = x * ca - y * sa;
			float yr = x * sa + y * ca;
			float hw = 0.12f * (1.0f - 0.55f * sstep(0.55f, 0.9f, Math.abs(yr)));
			if (Math.abs(yr) < 0.9f && Math.abs(xr) < hw) {
				a = 1.0f;
				shade = 0.78f + 0.22f * (1.0f - Math.abs(xr) / hw);
				if (Math.abs(xr) < 0.014f) shade = 1.0f;
				if (Math.abs(yr) > 0.82f) a = 0.7f;
			}
			float cap = hexDist(xr * 1.0f, (yr - 0.0f) * 0.0f + xr * 0.0f);
			if (cap > 5.0f) a = 0.0f;
			oa = a;
			or = shade;
			og = shade;
			ob = Math.min(1.0f, shade + 0.04f);
			return;
		}
		// шестилучевые формы: проверяем каждый из 6 лучей
		boolean hit = false;
		float edge = 0.0f;
		for (int i = 0; i < 6 && !hit; i++) {
			float ang = i * (float) (Math.PI / 3.0);
			float ca = (float) Math.cos(ang);
			float sa = (float) Math.sin(ang);
			float qx = x * ca + y * sa;
			float qy = Math.abs(-x * sa + y * ca);
			switch (k) {
				case 0 -> {
					if (qx > 0.0f && qx < 0.94f && qy < 0.045f * (1.0f - 0.35f * qx)) hit = true;
					float[] ts = {0.30f, 0.52f, 0.72f};
					float[] ls = {0.34f, 0.27f, 0.17f};
					for (int t = 0; t < 3 && !hit; t++) {
						float d = segDist(qx, qy, ts[t], 0.0f, ts[t] + ls[t] * C60, ls[t] * S60);
						if (d < 0.034f * (1.0f - 0.3f * (ts[t] + ls[t]))) hit = true;
					}
				}
				case 2 -> {
					if (qx > 0.0f && qx < 0.9f && qy < 0.05f) hit = true;
					float d1 = segDist(qx, qy, 0.64f, 0.0f, 0.64f + 0.22f * 0.7071f, 0.22f * 0.7071f);
					float d2 = segDist(qx, qy, 0.40f, 0.0f, 0.40f + 0.15f * 0.7071f, 0.15f * 0.7071f);
					float d3 = segDist(qx, qy, 0.9f, 0.0f, 0.97f, 0.06f);
					if (Math.min(d1, Math.min(d2, d3)) < 0.034f) hit = true;
				}
				case 3 -> {
					if (qx > 0.0f && qx < 0.8f && qy < 0.07f) hit = true;
					float px = qx - 0.68f;
					if (hexDist(px, qy) < 0.2f && hexDist(px, qy) > 0.0f) {
						hit = true;
						edge = hexDist(px, qy) > 0.14f ? 1.0f : 0.0f;
					}
				}
				case 4 -> {
					if (qx > 0.0f && qx < 0.95f && qy < 0.032f) hit = true;
					for (int t = 0; t < 6 && !hit; t++) {
						float tt = 0.16f + t * 0.125f;
						float ln = 0.3f * (1.0f - tt) + 0.05f;
						float d = segDist(qx, qy, tt, 0.0f, tt + ln * 0.57f, ln * 0.82f);
						if (d < 0.026f) hit = true;
					}
				}
				case 6 -> {
					if (qx > 0.0f && qx < 0.72f && qy < 0.05f) hit = true;
					float dx = qx - 0.8f;
					if (dx * dx + qy * qy < 0.13f * 0.13f) hit = true;
					float rr = (float) Math.sqrt(x * x + y * y);
					if (Math.abs(rr - 0.34f) < 0.028f) hit = true;
				}
				default -> {
				}
			}
		}
		if (k == 1) {
			float h = hexDist(x, y);
			float ang = (float) Math.atan2(y, x);
			float arm = Math.abs((float) Math.sin(ang * 3.0f));
			float rq = r * (float) Math.abs(Math.sin(ang * 3.0f));
			float inner = 1.0f;
			if (h < 0.84f) {
				a = 0.46f;
				if (h > 0.74f) a = 1.0f;
				if (Math.abs(h - 0.42f) < 0.035f) a = 1.0f;
				if (h < 0.13f) a = 1.0f;
				float archk = Math.abs((float) Math.sin(ang * 3.0f));
				if (archk < 0.1f && r < 0.8f) a = 0.95f;
				shade = 0.92f + 0.08f * (1.0f - h);
			}
			oa = a;
			or = shade;
			og = shade;
			ob = Math.min(1.0f, shade + 0.05f);
			return;
		}
		if (hit) {
			a = 1.0f;
			shade = 0.9f + 0.1f * (1.0f - r);
			if (edge > 0.5f) shade = 0.8f;
		}
		// светлое ядро
		if (r < 0.12f && k != 5) {
			a = 1.0f;
			shade = 1.0f;
		}
		oa = a;
		or = shade;
		og = shade;
		ob = Math.min(1.0f, shade + 0.05f);
	}

	// ---------- листья ----------

	/** Форма листа задаётся полуширинами; y вверх, черешок снизу. */
	private static void leaf(int k, float x, float y) {
		float a = 0.0f;
		float shade = 1.0f;
		float vein = 0.0f;
		switch (k) {
			case 0 -> {
				// клён: 5 лопастей
				float cx0 = 0.0f;
				float cy0 = -0.18f;
				float dx = x - cx0;
				float dy = y - cy0;
				float rr = (float) Math.sqrt(dx * dx + dy * dy);
				float th = (float) Math.atan2(dy, dx);
				float[] ca = {90.0f, 38.0f, 142.0f, -12.0f, 192.0f};
				float[] am = {1.0f, 0.84f, 0.84f, 0.56f, 0.56f};
				float lobe = 0.0f;
				float bestD = 9.0f;
				int bi = 0;
				for (int i = 0; i < 5; i++) {
					float d = angDiff(th, (float) Math.toRadians(ca[i]));
					float l = (float) Math.exp(-(d / 0.3f) * (d / 0.3f)) * am[i];
					if (l > lobe) lobe = l;
					if (Math.abs(d) < bestD) {
						bestD = Math.abs(d);
						bi = i;
					}
				}
				float re = 0.98f * (0.34f + 0.66f * lobe) * (1.0f + 0.045f * (float) Math.sin(th * 21.0f));
				if (rr < re) {
					a = 1.0f;
					// жилки к вершинам лопастей
					float vd = rr * (float) Math.abs(Math.sin(angDiff(th, (float) Math.toRadians(ca[bi]))));
					if (vd < 0.022f && rr < re * 0.92f) vein = 1.0f;
					if (rr > re - 0.035f) shade = 0.84f;
				}
				if (Math.abs(x) < 0.028f && y < cy0 && y > -0.97f) {
					a = 1.0f;
					vein = 1.0f;
				}
				shade *= 0.93f + 0.07f * (x > 0 ? 1.0f : 0.0f);
			}
			case 1 -> {
				float t = (y + 0.82f) / 1.72f;
				if (t > 0.0f && t < 1.0f) {
					float hw = 0.42f * (float) Math.pow(Math.sin(Math.PI * Math.pow(t, 0.85)), 0.85)
							* (1.0f + 0.27f * (float) Math.sin(t * Math.PI * 8.0f));
					if (Math.abs(x) < hw) {
						a = 1.0f;
						if (Math.abs(x) > hw - 0.03f) shade = 0.84f;
						if (isVein(x, y, -0.82f, 0.0f)) vein = 1.0f;
					}
				}
				if (inStem(x, y, -0.82f)) {
					a = 1.0f;
					vein = 1.0f;
				}
			}
			case 2 -> {
				float t = (y + 0.8f) / 1.7f;
				if (t > 0.0f && t < 1.0f) {
					float hw = 0.56f * (float) Math.pow(Math.sin(Math.PI * Math.pow(t, 0.7)), 0.95)
							* (0.95f + 0.07f * Math.abs((float) Math.sin(t * 40.0f)));
					if (Math.abs(x) < hw) {
						a = 1.0f;
						if (Math.abs(x) > hw - 0.03f) shade = 0.84f;
						if (isVein(x, y, -0.8f, 0.0f)) vein = 1.0f;
					}
				}
				if (inStem(x, y, -0.8f)) {
					a = 1.0f;
					vein = 1.0f;
				}
			}
			case 3 -> {
				float t = (y + 0.75f) / 1.7f;
				float ex = x / 0.66f;
				float ey = (t - 0.5f) / 0.5f;
				float tip = t > 0.9f ? (1.0f - (t - 0.9f) / 0.1f) : 1.0f;
				if (ex * ex + ey * ey < 1.0f && Math.abs(x) < 0.66f * tip) {
					a = 1.0f;
					if (ex * ex + ey * ey > 0.9f) shade = 0.85f;
					if (isVein(x, y, -0.75f, 0.0f)) vein = 1.0f;
				}
				if (inStem(x, y, -0.78f)) {
					a = 1.0f;
					vein = 1.0f;
				}
			}
			case 4 -> {
				float t = (y + 0.8f) / 1.7f;
				if (t > 0.0f && t < 1.0f) {
					float prof = (float) Math.pow(Math.sin(Math.PI * Math.pow(t, 0.8)), 0.9);
					float ser = 0.94f + 0.08f * Math.abs((float) Math.sin(t * 46.0f));
					float hwl = 0.42f * prof * ser;
					float hwr = 0.30f * prof * ser;
					float ax = x < 0 ? -x : x;
					float lim = x < 0 ? hwl : hwr;
					if (ax < lim) {
						a = 1.0f;
						if (ax > lim - 0.03f) shade = 0.84f;
						if (isVein(x + 0.06f * t, y, -0.8f, 0.0f)) vein = 1.0f;
					}
				}
				if (inStem(x, y, -0.8f)) {
					a = 1.0f;
					vein = 1.0f;
				}
			}
			case 5 -> {
				// гингко: веер
				float dx = x;
				float dy = y + 0.78f;
				float rr = (float) Math.sqrt(dx * dx + dy * dy);
				float th = (float) Math.atan2(dy, dx);
				float d = th - (float) (Math.PI / 2.0);
				if (rr < 1.36f && rr > 0.1f && Math.abs(d) < 0.8f) {
					boolean notch = Math.abs(d) < 0.07f && rr > 0.95f;
					float wave = 1.0f - 0.03f * (float) Math.abs(Math.sin(d * 14.0f));
					if (!notch && rr < 1.36f * wave) {
						a = 1.0f;
						float sec = (float) ((d * 28.0f) % 1.0f);
						if (sec < 0) sec += 1.0f;
						if (Math.abs(sec - 0.5f) > 0.42f && rr > 0.25f) vein = 1.0f;
						if (rr > 1.3f) shade = 0.86f;
					}
				}
				if (Math.abs(x) < 0.03f && y < -0.7f && y > -0.97f) {
					a = 1.0f;
					vein = 1.0f;
				}
			}
			case 6 -> {
				float t = (y + 0.85f) / 1.75f;
				if (t > 0.0f && t < 1.0f) {
					float hw = 0.2f * (float) Math.pow(Math.sin(Math.PI * t), 0.9);
					if (Math.abs(x) < hw) {
						a = 1.0f;
						if (Math.abs(x) > hw - 0.02f) shade = 0.84f;
						if (Math.abs(x) < 0.016f) vein = 1.0f;
						else if (isVein(x * 1.8f, y, -0.85f, 0.0f)) vein = 0.7f;
					}
				}
				if (inStem(x, y, -0.85f)) {
					a = 1.0f;
					vein = 1.0f;
				}
			}
			default -> {
				// каштан: удлинённый зубчатый лист
				float t = (y + 0.84f) / 1.76f;
				if (t > 0.0f && t < 1.0f) {
					float hw = 0.33f * (float) Math.sin(Math.PI * Math.pow(t, 0.75))
							* (1.0f + 0.16f * (float) Math.sin(t * Math.PI * 11.0f));
					if (Math.abs(x) < hw) {
						a = 1.0f;
						if (Math.abs(x) > hw - 0.03f) shade = 0.84f;
						if (isVein(x, y, -0.84f, 0.0f)) vein = 1.0f;
					}
				}
				if (inStem(x, y, -0.84f)) {
					a = 1.0f;
					vein = 1.0f;
				}
			}
		}
		if (vein > 0.0f) shade *= 1.0f - 0.38f * vein;
		oa = a;
		or = shade;
		og = shade;
		ob = shade;
	}

	private static float angDiff(float a, float b) {
		float d = a - b;
		while (d > Math.PI) d -= 2.0f * (float) Math.PI;
		while (d < -Math.PI) d += 2.0f * (float) Math.PI;
		return d;
	}

	private static boolean inStem(float x, float y, float base) {
		return Math.abs(x) < 0.028f && y < base + 0.06f && y > -0.97f;
	}

	/** Боковые жилки под углом около 50 градусов к центральной. */
	private static boolean isVein(float x, float y, float base, float shift) {
		if (y < base) return false;
		float mid = Math.abs(x) < 0.016f ? 1.0f : 0.0f;
		if (mid > 0.0f) return true;
		float u = (y - base) - Math.abs(x) * 0.9f;
		if (u < 0.05f) return false;
		float f = (u * 5.5f) % 1.0f;
		return f < 0.07f;
	}

	// ---------- лепестки ----------

	private static void petal(int k, float x, float y) {
		float a = 0.0f;
		float shade = 1.0f;
		float cr = 1.0f;
		float cg = 1.0f;
		float cb = 1.0f;
		switch (k) {
			case 0 -> {
				float t = (y + 0.9f) / 1.8f;
				if (t > 0.0f && t < 1.0f) {
					float hw = 0.64f * (float) Math.pow(Math.sin(Math.PI * Math.pow(t, 0.95)), 0.7);
					boolean notch = y > 0.58f + 1.5f * Math.abs(x);
					if (Math.abs(x) < hw && !notch) {
						a = 1.0f;
						shade = 0.8f + 0.2f * t;
						if (Math.abs(x) > hw - 0.04f) shade *= 0.93f;
						float vr = Math.abs((float) Math.sin(Math.atan2(y + 0.95f, x) * 9.0f));
						if (vr > 0.93f && t < 0.7f) shade *= 0.93f;
						cg = 0.94f + 0.06f * t;
					}
				}
			}
			case 1 -> {
				float t = (y + 0.85f) / 1.7f;
				float prof = (float) Math.sqrt(Math.max(0.0f, 1.0f - (float) Math.pow((t - 0.55f) / 0.55f, 2.0)));
				float hw = 0.58f * prof * (t < 0.55f ? (0.5f + 0.5f * t / 0.55f) : 1.0f);
				if (t > 0.0f && t < 1.0f && Math.abs(x) < hw) {
					a = 1.0f;
					shade = 0.82f + 0.18f * t;
					if (Math.abs(x) > hw - 0.04f) shade *= 0.93f;
				}
			}
			case 2 -> {
				float t = (y + 0.92f) / 1.84f;
				if (t > 0.0f && t < 1.0f) {
					float hw = 0.26f * (float) Math.pow(Math.sin(Math.PI * Math.pow(t, 0.8)), 0.8);
					if (Math.abs(x) < hw) {
						a = 1.0f;
						shade = 0.84f + 0.16f * t;
						if (Math.abs(x) < 0.012f && t < 0.8f) shade *= 0.93f;
					}
				}
			}
			case 3 -> {
				float ex = x / 0.78f;
				float ey = y / 0.9f;
				float ox = (x + 0.34f) / 0.7f;
				float oy = (y - 0.04f) / 0.82f;
				if (ex * ex + ey * ey < 1.0f && ox * ox + oy * oy > 1.0f) {
					a = 1.0f;
					shade = 0.84f + 0.16f * (x * 0.6f + 0.5f);
				}
			}
			case 4 -> {
				float rr = (float) Math.sqrt(x * x + y * y);
				float th = (float) Math.atan2(y, x);
				float best = 9.0f;
				for (int i = 0; i < 5; i++) {
					float d = Math.abs(angDiff(th, (float) Math.toRadians(90.0 + 72.0 * i)));
					if (d < best) best = d;
				}
				float rp = 0.94f * (float) Math.pow(Math.max(0.0f, Math.cos(best * 1.28f)), 0.55f);
				rp -= 0.13f * (float) Math.exp(-(best / 0.09f) * (best / 0.09f));
				if (rr < rp) {
					a = 1.0f;
					shade = 0.85f + 0.15f * rr;
					cg = 0.93f + 0.07f * rr;
					cb = 0.95f + 0.05f * rr;
					if (best > 0.52f && rr < 0.5f) shade *= 0.92f;
				}
				if (rr < 0.16f) {
					a = 1.0f;
					cr = 1.0f;
					cg = 0.82f;
					cb = 0.35f;
					shade = 0.95f;
				}
				// тычинки
				for (int i = 0; i < 10; i++) {
					float aa = i * 0.6283f;
					float sx = (float) Math.cos(aa) * 0.27f;
					float sy = (float) Math.sin(aa) * 0.27f;
					if ((x - sx) * (x - sx) + (y - sy) * (y - sy) < 0.03f * 0.03f) {
						a = 1.0f;
						cr = 1.0f;
						cg = 0.78f;
						cb = 0.3f;
						shade = 0.9f;
					}
				}
			}
			default -> {
				float rr = (float) Math.sqrt(x * x + y * y);
				if (rr < 0.8f) {
					a = 1.0f - sstep(0.45f, 0.8f, rr);
					shade = 0.9f + 0.1f * (1.0f - rr);
				}
			}
		}
		oa = a;
		or = shade * cr;
		og = shade * cg;
		ob = shade * cb;
	}

	// ---------- капли, кольца, лужи ----------

	/** Капля дождя: яркая «головка» внизу, вытянутый хвост вверх. */
	private static void drop(float x, float y) {
		float s = (y + 1.0f) * 0.5f;
		if (s < 0.0f || s > 1.0f) return;
		float hw = 0.16f * (0.55f + 0.45f * sstep(0.0f, 0.1f, s)) * (1.0f - 0.75f * s);
		if (s < 0.07f) hw *= (float) Math.sqrt(s / 0.07f);
		if (hw < 0.004f) return;
		float e = x / hw;
		float across = (float) Math.exp(-e * e * 1.6f);
		float along = (float) Math.pow(1.0f - s, 1.2f);
		float a = across * (0.25f + 0.75f * along);
		float head = s < 0.1f ? 1.0f : 0.0f;
		oa = Math.min(1.0f, a * 1.2f);
		float sh = 0.82f + 0.18f * head + 0.1f * (1.0f - Math.abs(e));
		or = Math.min(1.0f, sh);
		og = Math.min(1.0f, sh);
		ob = 1.0f;
	}

	private static void splash(float x, float y) {
		// маленькая капля-слеза, острый кончик вверх
		float cy = -0.18f;
		float dx = x;
		float dy = y - cy;
		float r = (float) Math.sqrt(dx * dx + dy * dy);
		float a = 0.0f;
		if (r < 0.48f) a = 1.0f;
		float tipH = 0.78f;
		if (y > cy && y < cy + tipH) {
			float hw = 0.48f * (1.0f - (y - cy) / tipH);
			hw = hw * hw / 0.48f;
			if (Math.abs(x) < hw) a = 1.0f;
		}
		oa = a * (1.0f - 0.2f * sstep(0.3f, 0.5f, r));
		float hl = Math.max(0.0f, 1.0f - (float) Math.sqrt((x + 0.15f) * (x + 0.15f) + (y - 0.0f) * (y - 0.0f)) * 5.0f);
		or = 0.78f + 0.22f * hl;
		og = 0.86f + 0.14f * hl;
		ob = 1.0f;
	}

	private static void glow(float x, float y) {
		float r = (float) Math.sqrt(x * x + y * y);
		if (r >= 1.0f) return;
		float v = (float) Math.pow(1.0f - r, 2.0f) * (0.4f + 0.6f * (float) Math.exp(-r * r * 14.0f));
		oa = Math.min(1.0f, v * 1.4f);
	}

	private static void ring(float x, float y) {
		float r = (float) Math.sqrt(x * x + y * y);
		if (r >= 1.0f) return;
		float v = (float) Math.exp(-((r - 0.84f) / 0.055f) * ((r - 0.84f) / 0.055f));
		v += 0.5f * (float) Math.exp(-((r - 0.62f) / 0.05f) * ((r - 0.62f) / 0.05f));
		v += 0.22f * (float) Math.exp(-((r - 0.42f) / 0.05f) * ((r - 0.42f) / 0.05f));
		v *= 1.0f - sstep(0.88f, 1.0f, r);
		oa = Math.min(1.0f, v);
		or = 0.9f;
		og = 0.96f;
		ob = 1.0f;
	}

	/** Лужа: неровная форма, тёмная мокрая кромка, светлое «отражение неба» к одному краю. */
	private static void puddle(int variant, float x, float y) {
		float r = (float) Math.sqrt(x * x + y * y);
		float th = (float) Math.atan2(y, x);
		float p1 = variant == 0 ? 0.7f : 2.4f;
		float p2 = variant == 0 ? 2.1f : 0.5f;
		float p3 = variant == 0 ? 4.0f : 1.3f;
		float re = 0.74f * (1.0f + 0.13f * (float) Math.sin(2.0f * th + p1) + 0.10f * (float) Math.sin(3.0f * th + p2)
				+ 0.06f * (float) Math.sin(5.0f * th + p3) + 0.03f * (float) Math.sin(9.0f * th + p1 * 2.0f));
		float halo = re + 0.2f;
		if (r > halo) return;
		if (r < re) {
			float edge = sstep(re - 0.16f, re, r);
			float inside = 0.62f + 0.2f * (float) Math.sqrt(1.0f - edge);
			// плавное нарастание прозрачности к центру: края мягкие
			float soft = 1.0f - 0.8f * sstep(re - 0.08f, re, r);
			oa = inside * soft;
			float sky = 0.55f + 0.45f * (y * 0.5f + 0.5f);
			float rim = 1.0f - 0.35f * edge;
			float sheen = (float) Math.exp(-((x + 0.15f * y) / 0.35f) * ((x + 0.15f * y) / 0.35f)) * 0.12f * (y > 0 ? 1.0f : 0.5f);
			float v = (sky * rim + sheen);
			or = Math.min(1.0f, v * 0.94f);
			og = Math.min(1.0f, v * 0.98f);
			ob = Math.min(1.0f, v * 1.02f);
		} else {
			float t = (r - re) / (halo - re);
			oa = 0.3f * (1.0f - t) * (1.0f - t);
			or = 0.3f;
			og = 0.33f;
			ob = 0.38f;
		}
	}

	// ---------- лето ----------

	private static void ray(float x, float y) {
		float s = (y + 1.0f) * 0.5f;
		float across = (float) Math.exp(-(x / 0.6f) * (x / 0.6f) * 2.4f);
		float along = sstep(0.0f, 0.3f, s) * (1.0f - sstep(0.5f, 1.0f, s));
		float streak = 0.82f + 0.18f * (float) Math.sin(x * 9.0f + 1.0f);
		oa = across * along * streak;
	}

	private static void seed(float x, float y) {
		float a = 0.0f;
		float shade = 1.0f;
		// пушинки веером от верхней точки
		float px = 0.0f;
		float py = -0.1f;
		float ang = (float) Math.atan2(y - py, x - px);
		float r = (float) Math.sqrt((x - px) * (x - px) + (y - py) * (y - py));
		for (int i = 0; i < 15; i++) {
			float aa = (float) Math.toRadians(8.0 + i * (164.0 / 14.0));
			float d = segDist(x, y, px, py, px + (float) Math.cos(aa) * 0.78f, py + (float) Math.sin(aa) * 0.78f);
			if (d < 0.018f) {
				a = Math.max(a, 0.75f);
			}
			float tx = px + (float) Math.cos(aa) * 0.78f;
			float ty = py + (float) Math.sin(aa) * 0.78f;
			float dt = (x - tx) * (x - tx) + (y - ty) * (y - ty);
			if (dt < 0.05f * 0.05f) a = Math.max(a, 0.85f);
		}
		if (segDist(x, y, 0.0f, -0.1f, 0.0f, -0.62f) < 0.022f) a = Math.max(a, 0.9f);
		float bx = x;
		float by = (y + 0.76f) / 1.9f;
		if (bx * bx / 0.0121f + by * by / 0.0121f < 1.0f && y < -0.6f) {
			a = 1.0f;
			shade = 0.55f;
		}
		oa = a;
		or = shade;
		og = shade;
		ob = shade;
	}

	private static void sparkle(float x, float y) {
		float ax = Math.abs(x);
		float ay = Math.abs(y);
		float v = (float) Math.max(Math.exp(-ax * ay * 0.0 - x * x * 90.0f - ay * 3.2f),
				Math.exp(-y * y * 90.0f - ax * 3.2f));
		float r2 = x * x + y * y;
		v = Math.max(v, (float) Math.exp(-r2 * 26.0f));
		// диагональные короткие лучики
		float d1 = Math.abs(x - y) * 0.7071f;
		float d2 = Math.abs(x + y) * 0.7071f;
		float rr = (float) Math.sqrt(r2);
		v = Math.max(v, 0.35f * (float) Math.max(Math.exp(-d1 * d1 * 220.0f - rr * 5.0f),
				Math.exp(-d2 * d2 * 220.0f - rr * 5.0f)));
		v *= 1.0f - sstep(0.85f, 1.0f, rr);
		oa = Math.min(1.0f, v);
	}

	/** Мягкое неровное пятно снега. */
	private static void patch(float x, float y) {
		float r = (float) Math.sqrt(x * x + y * y);
		float th = (float) Math.atan2(y, x);
		float re = 0.72f * (1.0f + 0.12f * (float) Math.sin(2.0f * th + 0.4f) + 0.09f * (float) Math.sin(3.0f * th + 1.9f)
				+ 0.05f * (float) Math.sin(6.0f * th + 0.8f));
		if (r >= re) return;
		float edge = sstep(re - 0.3f, re, r);
		oa = (1.0f - edge) * (1.0f - edge) * 0.9f + 0.1f * (1.0f - edge);
		float sh = 0.95f + 0.05f * (float) Math.sin(x * 6.0f) * (float) Math.cos(y * 5.0f);
		or = sh;
		og = sh;
		ob = Math.min(1.0f, sh + 0.03f);
	}

	private static void firefly(float x, float y) {
		float r = (float) Math.sqrt(x * x + y * y);
		if (r >= 1.0f) return;
		float v = (float) Math.exp(-r * r * 16.0f) + 0.35f * (float) Math.pow(1.0f - r, 2.0f);
		v *= 1.0f - sstep(0.8f, 1.0f, r);
		oa = Math.min(1.0f, v);
		or = 1.0f;
		og = 1.0f;
		ob = 0.9f;
	}
}
