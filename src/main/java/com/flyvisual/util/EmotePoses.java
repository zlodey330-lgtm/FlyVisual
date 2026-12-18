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

	public static final int COUNT = 12;
	public static final String[] NAMES = {"Пируэт", "Парящий герой", "Рок-звезда", "Диско", "Королевский реверанс", "Победный клич",
			"Танец ниндзя", "Волна", "Дирижёр", "Поза дерева", "Фехтовальщик", "Фокусник"};
	public static final String[] IDS = {"emote_pirouette", "emote_hero", "emote_rock", "emote_disco", "emote_curtsy", "emote_victory",
			"emote_ninja", "emote_wave", "emote_conductor", "emote_tree", "emote_fencer", "emote_magician"};
	public static final float[] DURATION = {8.0f, 7.5f, 8.5f, 6.0f, 5.5f, 5.2f, 8.0f, 5.0f, 7.0f, 8.0f, 6.5f, 9.0f};
	public static final String[] DESC = {
			"Три оборота на носке, руки по позициям, лепестки и золотые кольца под ногами.",
			"Взлёт, полёт с вытянутой рукой, ветер и золотая аура, мягкая посадка.",
			"Гитарный рифф, кивки головой, прожектор, ноты и кольца в такт.",
			"Рука к небу, рука к бедру, разворот и качание в такт. Зеркальный шар и цветной танцпол.",
			"Лёгкий реверанс с придержанной юбкой и поклоном головы. Лепестки и золотые искры.",
			"Три прыжка с кулаками вверх, на последнем оборот. Конфетти и круги от приземления.",
			"Стойка, серия ударов, вращающийся удар ногой и сальто. Дым, дуги клинка и сюрикены.",
			"Руки по очереди пускают волну, тело качается следом. По полу бегут светящиеся круги.",
			"Взмахи палочкой в такт, нарастающее крещендо левой рукой и резкий финал. Нотный стан и ноты.",
			"Стойка на одной ноге, руки раскрываются как ветви и смыкаются над головой. Листья и светлячки.",
			"Салют клинком, стойка, три выпада и поклон. Серебряные дуги и искры.",
			"Приветствие шляпой, пассы руками, раскрытие и поклон. Карты, золотые кольца и белые голуби."};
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
			case 2 -> rock(t, p, root);
			case 3 -> disco(t, p, root);
			case 4 -> curtsy(t, p, root);
			case 5 -> victory(t, p, root);
			case 6 -> ninja(t, p, root);
			case 7 -> wave(t, p, root);
			case 8 -> conductor(t, p, root);
			case 9 -> tree(t, p, root);
			case 10 -> fencer(t, p, root);
			default -> magician(t, p, root);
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

	private static final float TAU = (float) (Math.PI * 2.0);

	private static float sn(float x) {
		return (float) Math.sin(x);
	}

	private static float cs(float x) {
		return (float) Math.cos(x);
	}

	/** Вход и выход эмоции: 0 в начале и в конце, 1 в основной части. */
	private static float env(float t, float dur, float in, float out) {
		return sm(t / in) * sm((dur - t) / out);
	}

	/** Пик 0..1..0 на отрезке [a, b]. */
	private static float hump(float t, float a, float b) {
		float u = (t - a) / (b - a);
		return u <= 0.0f || u >= 1.0f ? 0.0f : 4.0f * u * (1.0f - u);
	}

	/** Полный оборот на отрезке [a, b]; после конца угол возвращается к нулю (2π и 0 совпадают, а плавный выход не закручивает тело). */
	private static float turn(float t, float a, float b) {
		return t >= b ? 0.0f : TAU * step(t, a, b);
	}

	/** Гладкая ступенька: 0 до a, 1 после b. */
	private static float step(float t, float a, float b) {
		return sm((t - a) / (b - a));
	}

	// ---------- Диско ----------

	/** Какая рука сейчас вверху: 1 — правая, 0 — левая (плавный переход раз в секунду). */
	static float discoSide(float t) {
		return sm((sn(t * (float) Math.PI) * 1.8f + 1.0f) * 0.5f);
	}

	private static void disco(float t, float[] p, float[] root) {
		float m = env(t, 6.0f, 0.6f, 0.6f);
		float u = discoSide(t);
		float beat = Math.abs(sn(t * TAU));
		set(p, RARM, lerp(-0.35f, -2.75f, u) * m, 0.0f, lerp(0.25f, 0.5f, u) * m);
		set(p, LARM, lerp(-2.75f, -0.35f, u) * m, 0.0f, -lerp(0.5f, 0.25f, u) * m);
		set(p, RLEG, -0.28f * u * beat * m, 0.0f, (0.12f + 0.18f * u) * m);
		set(p, LLEG, -0.28f * (1.0f - u) * beat * m, 0.0f, -(0.12f + 0.18f * (1.0f - u)) * m);
		set(p, HEAD, 0.05f * m, 0.3f * sn(t * (float) Math.PI) * m, 0.1f * sn(t * TAU) * m);
		root[0] = 0.45f * sn(t * (float) Math.PI) * m;
		root[1] = 0.035f * beat * m;
		root[2] = 0.04f * sn(t * TAU) * m;
		root[3] = 0.07f * sn(t * (float) Math.PI) * m;
	}

	// ---------- Королевский реверанс ----------

	private static void curtsy(float t, float[] p, float[] root) {
		float d = step(t, 0.4f, 1.9f) * (1.0f - step(t, 3.6f, 5.0f));
		float hold = sn(t * 1.7f) * 0.5f * d;
		set(p, RARM, (-0.25f + 0.04f * sn(t * 5.0f)) * d, 0.0f, 0.6f * d);
		set(p, LARM, (-0.25f + 0.04f * sn(t * 5.0f + 1.0f)) * d, 0.0f, -0.6f * d);
		set(p, RLEG, -0.08f * d, 0.0f, 0.04f * d);
		set(p, LLEG, 0.75f * d, 0.0f, -0.32f * d);
		set(p, HEAD, 0.32f * d, 0.1f * hold, 0.06f * hold);
		root[2] = 0.22f * d;
		root[3] = 0.03f * hold;
		root[1] = 0.0f;
	}

	// ---------- Победный клич ----------

	private static void victory(float t, float[] p, float[] root) {
		float j1 = hump(t, 0.6f, 1.4f);
		float j2 = hump(t, 1.7f, 2.5f);
		float j3 = hump(t, 2.9f, 4.0f);
		float air = Math.max(j1, Math.max(j2, j3));
		float fin = step(t, 4.0f, 4.5f) * (1.0f - step(t, 4.9f, 5.2f));
		float pump = 0.5f + 0.5f * sn(t * TAU * 1.5f);
		float main = env(t, 5.2f, 0.3f, 0.3f);
		float up = Math.max(air, fin);
		float ground = (1.0f - up) * main;
		// Кулаки вверх в воздухе и в финале, между прыжками — энергичные хуки
		set(p, RARM, lerp(0.1f - 0.9f * pump, -2.95f, up) * main, 0.0f, lerp(0.22f, 0.3f, up) * main);
		set(p, LARM, lerp(0.1f - 0.9f * (1.0f - pump), -2.95f, up) * main, 0.0f, -lerp(0.22f, 0.3f, up) * main);
		set(p, RLEG, -0.45f * air * main, 0.0f, 0.15f * air * main);
		set(p, LLEG, -0.3f * air * main, 0.0f, -0.15f * air * main);
		set(p, HEAD, -0.5f * up * main + 0.15f * ground, 0.0f, 0.0f);
		root[1] = (0.55f * j1 + 0.55f * j2 + 0.85f * j3) * main;
		root[0] = turn(t, 3.0f, 3.9f) * main;
		root[2] = 0.12f * ground * sn(t * 9.0f);
	}

	// ---------- Танец ниндзя ----------

	private static void ninja(float t, float[] p, float[] root) {
		float stance = step(t, 0.0f, 0.8f) * (1.0f - step(t, 6.3f, 7.0f));
		float strikes = step(t, 1.0f, 1.2f) * (1.0f - step(t, 3.1f, 3.3f));
		float kick = hump(t, 3.3f, 4.5f);
		float flip = hump(t, 4.8f, 6.1f);
		float end = step(t, 6.4f, 7.0f) * (1.0f - step(t, 7.7f, 8.0f));
		// Ударная рука: четыре удара по очереди раз в 0.55 секунды
		float ph = (t - 1.0f) / 0.55f;
		int idx = (int) Math.floor(ph);
		float local = ph - idx;
		float punch = (local < 0.4f ? sm(local / 0.4f) : 1.0f - sm((local - 0.4f) / 0.5f)) * strikes;
		boolean rightHand = idx % 2 == 0;
		float guardR = -1.15f, guardL = -0.85f;
		float rp = lerp(guardR, -1.57f, rightHand ? punch : 0.0f);
		float lp = lerp(guardL, -1.57f, rightHand ? 0.0f : punch);
		float air = Math.max(kick, flip);
		float calm = 1.0f - air;
		set(p, RARM, lerp(lerp(rp, -0.2f, kick), -2.45f, flip) * stance, 0.0f, lerp(0.15f, 1.4f, kick) * stance);
		set(p, LARM, lerp(lerp(lp, -0.2f, kick), -2.45f, flip) * stance, 0.0f, -lerp(0.45f, 1.4f, kick) * stance);
		set(p, RLEG, lerp(lerp(-0.25f, -1.45f, kick), -1.4f, flip) * stance, 0.0f, lerp(0.5f, 0.35f, kick) * stance * calm + 0.05f);
		set(p, LLEG, lerp(lerp(0.1f, 0.2f, kick), -1.4f, flip) * stance, 0.0f, -0.5f * stance * calm - 0.05f);
		set(p, HEAD, 0.05f, 0.0f, 0.0f);
		float twist = (rightHand ? -1.0f : 1.0f) * 0.35f * punch;
		root[0] = twist * stance + turn(t, 3.4f, 4.2f);
		root[1] = (0.35f * kick + 0.9f * flip) * stance;
		root[2] = 0.18f * stance * calm + turn(t, 4.9f, 5.9f) + 0.25f * end;
		root[3] = 0.0f;
		set(p, RARM, lerp(p[RARM * 3], -1.0f, end), 0.0f, lerp(p[RARM * 3 + 2], -0.5f, end));
		set(p, LARM, lerp(p[LARM * 3], -1.0f, end), 0.0f, lerp(p[LARM * 3 + 2], 0.5f, end));
	}

	// ---------- Волна ----------

	private static void wave(float t, float[] p, float[] root) {
		float m = env(t, 5.0f, 0.6f, 0.6f);
		float w = t * TAU * 0.9f;
		set(p, RARM, -2.7f * m, 0.0f, (0.35f + 0.55f * sn(w)) * m);
		set(p, LARM, -2.7f * m, 0.0f, -(0.35f + 0.55f * sn(w - 1.6f)) * m);
		set(p, HEAD, 0.0f, 0.15f * sn(w - 0.8f) * m, 0.25f * sn(w - 0.8f) * m);
		set(p, RLEG, 0.0f, 0.0f, (0.1f + 0.08f * sn(w)) * m);
		set(p, LLEG, 0.0f, 0.0f, -(0.1f + 0.08f * sn(w + 3.1416f)) * m);
		root[3] = 0.1f * sn(w - 0.4f) * m;
		root[1] = 0.03f * sn(2.0f * w) * m;
		root[0] = 0.15f * sn(w * 0.5f) * m;
	}

	// ---------- Дирижёр ----------

	private static void conductor(float t, float[] p, float[] root) {
		float m = env(t, 7.0f, 0.6f, 0.5f);
		float cresc = step(t, 1.0f, 5.5f);
		float cut = step(t, 5.9f, 6.1f) * (1.0f - step(t, 6.6f, 7.0f));
		float bar = t * TAU;
		float ra = lerp(-1.25f + 0.45f * cs(bar), -2.7f, cut);
		float rr = lerp(0.3f + 0.2f * sn(bar * 2.0f), 0.55f, cut);
		set(p, RARM, ra * m, 0.45f * sn(bar * 0.5f) * m * (1.0f - cut), rr * m);
		float la = lerp(-0.9f, -2.4f, cresc) + 0.12f * sn(bar * 0.5f);
		set(p, LARM, lerp(la, -2.7f, cut) * m, 0.0f, -lerp(0.5f + 0.3f * sn(bar * 0.5f), 0.55f, cut) * m);
		set(p, HEAD, (0.12f + 0.1f * cs(bar)) * m, 0.25f * sn(t * (float) Math.PI) * m, 0.0f);
		set(p, RLEG, 0.0f, 0.0f, 0.1f * m);
		set(p, LLEG, -0.12f * Math.max(0.0f, sn(bar)) * m, 0.0f, -0.1f * m);
		root[3] = 0.05f * sn(t * (float) Math.PI) * m;
		root[0] = 0.2f * sn(t * (float) Math.PI * 0.5f) * m;
		root[2] = 0.45f * step(t, 6.3f, 6.8f) * (1.0f - step(t, 6.9f, 7.0f)) + 0.04f * cs(bar) * m;
	}

	// ---------- Поза дерева ----------

	private static void tree(float t, float[] p, float[] root) {
		float lift = step(t, 0.8f, 2.0f) * (1.0f - step(t, 6.6f, 7.4f));
		float arms = step(t, 2.2f, 3.4f);
		float over = step(t, 4.0f, 5.2f) * (1.0f - step(t, 6.2f, 7.0f));
		float breathe = 0.5f + 0.5f * sn(t * 1.6f);
		float low = 1.0f - step(t, 6.2f, 7.0f);
		float side = arms * (1.0f - over) * low;
		float ra = lerp(0.0f, -0.15f, arms * low);
		ra = lerp(ra, -3.0f, over);
		float rr = lerp(0.0f, 1.4f, side);
		rr = lerp(rr, 0.12f, over);
		set(p, RARM, ra, 0.0f, rr + 0.04f * breathe * arms);
		set(p, LARM, ra, 0.0f, -(rr + 0.04f * breathe * arms));
		set(p, RLEG, 0.0f, 0.0f, 0.02f);
		set(p, LLEG, -0.7f * lift, 0.0f, -1.15f * lift);
		set(p, HEAD, -0.08f * lift, 0.0f, 0.0f);
		root[3] = 0.035f * sn(t * 0.9f) * lift;
		root[1] = 0.012f * breathe * lift;
	}

	// ---------- Фехтовальщик ----------

	private static void fencer(float t, float[] p, float[] root) {
		float salute = hump(t, 0.0f, 1.9f) + hump(t, 5.2f, 6.5f);
		salute = Math.min(1.0f, salute * 1.1f);
		float guard = step(t, 1.7f, 2.4f) * (1.0f - step(t, 5.0f, 5.5f));
		float l1 = hump(t, 2.6f, 3.2f), l2 = hump(t, 3.6f, 4.2f), l3 = hump(t, 4.4f, 5.0f);
		float lunge = Math.max(l1, Math.max(l2, l3)) * guard;
		float ra = lerp(-1.15f, -1.57f, lunge);
		ra = lerp(ra, -2.35f, salute);
		set(p, RARM, ra * Math.max(guard, salute), 0.0f, lerp(0.1f, 0.12f, salute) * Math.max(guard, salute));
		set(p, LARM, lerp(-2.05f, -2.2f, lunge) * guard, 0.0f, -0.7f * guard);
		set(p, RLEG, lerp(-0.55f, -0.95f, lunge) * guard, 0.0f, 0.2f * guard);
		set(p, LLEG, lerp(0.35f, 0.6f, lunge) * guard, 0.0f, -0.2f * guard);
		set(p, HEAD, 0.25f * salute * (1.0f - guard), 0.0f, 0.0f);
		root[2] = (0.22f * guard + 0.3f * lunge) + 0.3f * salute * (1.0f - guard);
		root[0] = -0.35f * guard;
		root[1] = 0.0f;
	}

	// ---------- Фокусник ----------

	private static void magician(float t, float[] p, float[] root) {
		float tip = hump(t, 0.0f, 1.8f);
		float pass = step(t, 1.5f, 1.9f) * (1.0f - step(t, 3.6f, 4.0f));
		float rev = step(t, 3.7f, 4.6f) * (1.0f - step(t, 7.0f, 7.5f));
		float point = step(t, 5.3f, 5.8f) * (1.0f - step(t, 6.8f, 7.2f));
		float bow = step(t, 7.2f, 8.0f) * (1.0f - step(t, 8.5f, 9.0f));
		float w = t * TAU * 0.9f;
		float ra = lerp(-2.5f, -1.45f, pass);
		ra = lerp(ra, -2.7f, rev);
		ra = lerp(ra, -1.5f, point);
		ra = lerp(ra, -0.4f, bow);
		float rr = lerp(-0.25f, 0.2f + 0.25f * sn(w), pass);
		rr = lerp(rr, 0.9f, rev);
		rr = lerp(rr, 0.2f, point);
		rr = lerp(rr, 0.8f, bow);
		float la = lerp(0.0f, -1.45f, pass);
		la = lerp(la, -2.7f, rev);
		la = lerp(la, -0.7f, point);
		la = lerp(la, -0.4f, bow);
		float lr = lerp(0.0f, -(0.2f + 0.25f * cs(w)), pass);
		lr = lerp(lr, -0.9f, rev);
		lr = lerp(lr, -0.3f, point);
		lr = lerp(lr, -0.8f, bow);
		float own = step(t, 0.0f, 0.4f) * (1.0f - step(t, 8.4f, 9.0f));
		set(p, RARM, ra * own, 0.7f * point, rr * own);
		set(p, LARM, la * own, 0.0f, lr * own);
		set(p, RLEG, 0.0f, 0.0f, 0.06f);
		set(p, LLEG, 0.0f, 0.0f, -0.06f);
		set(p, HEAD, 0.3f * tip + 0.45f * bow - 0.3f * rev, 0.5f * point, 0.0f);
		root[2] = 0.25f * tip + 0.55f * bow;
		root[0] = 0.5f * sn(w * 0.5f) * rev - 0.5f * point;
		root[1] = 0.02f * sn(w * 2.0f) * pass;
	}
}
