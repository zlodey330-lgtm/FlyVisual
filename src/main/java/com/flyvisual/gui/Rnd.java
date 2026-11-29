package com.flyvisual.gui;

/** Таблица псевдослучайных чисел: считается один раз, дальше только чтение (раньше sin считался тысячи раз за кадр). */
final class Rnd {
	private static final int N = 400;
	private static final int K = 64;
	private static final float[] T = new float[N * K];

	static {
		for (int i = 0; i < N; i++) {
			for (int k = 0; k < K; k++) {
				float v = (float) Math.sin(i * 12.9898 + k * 78.233) * 43758.5453f;
				T[i * K + k] = v - (float) Math.floor(v);
			}
		}
	}

	private Rnd() {
	}

	static float get(int i, int k) {
		if (i >= 0 && i < N && k >= 0 && k < K) return T[i * K + k];
		float v = (float) Math.sin(i * 12.9898 + k * 78.233) * 43758.5453f;
		return v - (float) Math.floor(v);
	}
}
