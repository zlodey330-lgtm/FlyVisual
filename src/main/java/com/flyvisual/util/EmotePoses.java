package com.flyvisual.util;

/**
 * Позы трёх эксклюзивных эмоций из магазина. Чистая математика без зависимости от игры: одни и те же углы
 * используются и в игре (модель игрока), и в карточках магазина (воксельный персонаж), поэтому они совпадают.
 * Углы в радианах в соглашении ванильной модели: тангаж, рысканье, крен. Порядок частей:
 * голова, тело, правая рука, левая рука, правая нога, левая нога (по три числа).
 * root: [0] поворот всей модели вокруг вертикали, [1] подъём над землёй в блоках, [2] наклон вперёд вокруг бёдер, [3] крен вбок.
 */
public final class EmotePoses {
	private EmotePoses() {
	}

	public static final int COUNT = 3;
	public static final String[] NAMES = {"Пируэт", "Парящий герой", "Рок-звезда"};
	public static final float[] DURATION = {8.0f, 7.5f, 8.5f};
	public static final int HEAD = 0, BODY = 1, RARM = 2, LARM = 3, RLEG = 4, LLEG = 5;

	static float sm(float x) {
		x = Math.max(0.0f, Math.min(1.0f, x));
		return x * x * (3.0f - 2.0f * x);
	}

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	private static void set(float[] p, int part, float pitch, float yaw, float roll) {
		p[part * 3] = pitch;
		p[part * 3 + 1] = yaw;
		p[part * 3 + 2] = roll;
	}

	/** Заполняет p[18] и root[4] для эмоции k в момент t (секунды, без учёта плавного входа и выхода). */
	public static void sample(int k, float t, float[] p, float[] root) {
		java.util.Arrays.fill(p, 0.0f);
		java.util.Arrays.fill(root, 0.0f);
		switch (k) {
			case 0 -> pirouette(t, p, root);
			case 1 -> hero(t, p, root);
			default -> rock(t, p, root);
		}
	}

	/** Сколько оборотов уже сделано в «Пируэте» (для спирали лепестков и превью). */
	public static float pirouetteSpin(float t) {
		return (float) (Math.PI * 2.0) * 3.0f * sm((t - 1.2f) / 5.0f);
	}

	private static void pirouette(float t, float[] p, float[] root) {
		float prep = sm(t / 1.0f);
		float s = sm((t - 1.0f) / 0.8f) * (1.0f - sm((t - 6.4f) / 0.8f));
		float g = sm((t - 6.5f) / 0.7f) * (1.0f - sm((t - 7.7f) / 0.3f));
		root[0] = pirouetteSpin(t);
		// Руки: из первой позиции (внизу, округлые) в пятую (над головой), в финале раскрываются
		float ap = lerp(-0.95f * prep, -2.85f, s);
		float ar = lerp(0.28f * prep, 0.14f, s);
		ap = lerp(ap, -0.45f, g);
		ar = lerp(ar, 1.15f, g);
		set(p, RARM, ap, 0.0f, ar);
		set(p, LARM, ap, 0.0f, -ar);
		// Опорная нога прямая, левая в «пассе»: колено вперёд и в сторону
		set(p, RLEG, 0.0f, 0.0f, 0.03f);
		set(p, LLEG, -1.15f * s, 0.0f, -0.42f * s - 0.03f);
		set(p, BODY, -0.04f * s + 0.0f, 0.0f, 0.0f);
		set(p, HEAD, 0.38f * g, 0.0f, 0.12f * s);
		root[1] = 0.11f * s + 0.015f * (float) Math.sin(t * 9.0f) * s;
		root[2] = 0.3f * g;
	}

	private static void hero(float t, float[] p, float[] root) {
		float up = sm(t / 1.5f);
		float down = sm((t - 6.0f) / 1.5f);
		float fl = up * (1.0f - down);
		float flutter = (float) Math.sin(t * 5.0f) * fl;
		root[1] = 1.1f * fl + 0.1f * (float) Math.sin(t * 2.2f) * fl;
		root[2] = 1.25f * fl;
		root[3] = 0.1f * (float) Math.sin(t * 1.4f) * fl;
		// Правая рука вперёд по ходу полёта, левая прижата назад вдоль тела
		set(p, RARM, lerp(-0.9f * up, -3.05f, fl), 0.0f, -0.06f * fl);
		set(p, LARM, 0.45f * fl, 0.0f, 0.22f * fl);
		set(p, RLEG, 0.12f * fl + 0.12f * flutter, 0.0f, 0.04f);
		set(p, LLEG, 0.12f * fl - 0.12f * flutter, 0.0f, -0.04f);
		set(p, HEAD, -0.88f * fl, 0.0f, 0.0f);
		set(p, BODY, 0.0f, 0.0f, 0.0f);
	}

	private static void rock(float t, float[] p, float[] root) {
		float in = sm(t / 0.8f);
		float fin = sm((t - 6.5f) / 0.5f) * (1.0f - sm((t - 8.1f) / 0.4f));
		float main = in * (1.0f - fin);
		float tau = (float) (Math.PI * 2.0);
		float beat = (float) Math.sin(t * tau * 2.0f);
		float strum = (float) Math.sin(t * tau * 5.0f);
		// Гриф держит левая рука, правая бьёт по струнам, в финале левая взлетает вверх
		set(p, LARM, lerp(-1.15f + 0.1f * (float) Math.sin(t * 3.0f), -2.95f, fin) * in, 0.0f, lerp(-0.42f, -0.35f, fin) * in);
		set(p, RARM, (-0.72f + 0.3f * strum) * in, 0.18f * strum * in, (0.25f + 0.1f * strum) * in);
		set(p, BODY, (-0.1f + 0.08f * beat) * main - 0.25f * fin, (-0.32f + 0.1f * beat) * main, 0.07f * beat * main);
		set(p, HEAD, (0.12f + 0.45f * beat) * main - 0.3f * fin, -0.3f * main, 0.1f * beat * main);
		float tap = Math.max(0.0f, (float) Math.sin(t * tau * 2.0f));
		set(p, RLEG, -0.12f * in, 0.0f, 0.28f * in);
		set(p, LLEG, (0.22f - 0.32f * tap) * in, 0.0f, -0.28f * in);
		root[1] = 0.04f * Math.abs(beat) * main;
		if (t > 6.5f && t < 7.6f) {
			float u = (t - 6.5f) / 1.1f;
			root[1] += 0.65f * 4.0f * u * (1.0f - u);
		}
		root[2] = -0.35f * fin;
	}
}
