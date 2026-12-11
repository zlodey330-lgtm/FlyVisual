package com.flyvisual.util;

/** Чистая математика боя FakePlayer-бота (без Minecraft): урон, броня, взрывы, уровни сложности. */
public final class FakeCombat {
	private FakeCombat() {
	}

	/** Ванильное снижение урона бронёй. */
	public static float armor(float dmg, float armor, float toughness) {
		float f = 2.0f + toughness / 4.0f;
		float g = Math.max(armor * 0.2f, Math.min(20.0f, armor - dmg / f));
		g = Math.min(20.0f, g);
		return dmg * (1.0f - g / 25.0f);
	}

	/** Снижение чарами защиты: epf — сумма очков защиты, максимум 20. */
	public static float epf(float dmg, int epf) {
		return dmg * (1.0f - Math.max(0, Math.min(20, epf)) / 25.0f);
	}

	/** Урон от взрыва по ванильной формуле. power: кристалл 6, TNT-вагонетка 4. */
	public static float explosion(double dist, double power, double exposure) {
		double q = power * 2.0;
		if (dist >= q || exposure <= 0.0) return 0.0f;
		double impact = (1.0 - dist / q) * exposure;
		return (float) ((impact * impact + impact) / 2.0 * 7.0 * q + 1.0);
	}

	/** Сила взрыва для отбрасывания: та же величина impact. */
	public static double impact(double dist, double power, double exposure) {
		double q = power * 2.0;
		if (dist >= q) return 0.0;
		return (1.0 - dist / q) * exposure;
	}

	/** Множитель урона от прогресса кулдауна. */
	public static float cdScale(float cd) {
		return 0.2f + cd * cd * 0.8f;
	}

	public static int cdTicks(double attackSpeed) {
		return (int) Math.ceil(20.0 / Math.max(0.1, attackSpeed));
	}

	public static float cdProgress(int ticksSince, int cdMax) {
		float p = (ticksSince + 0.5f) / (float) Math.max(1, cdMax);
		return Math.max(0.0f, Math.min(1.0f, p));
	}

	/** Параметры сложности. */
	public static final class Profile {
		public final String name;
		/** Задержка реакции перед первым ударом (тики). */
		public final int react;
		/** Шанс попасть, если цель в зоне досягаемости. */
		public final float accuracy;
		/** Минимальный прогресс кулдауна для обычного удара. */
		public final float minCd;
		/** Для режима Бисты: порог кулдауна (спам-удары). */
		public final float spamCd;
		/** Поворот головы, градусов за тик. */
		public final float turn;
		/** Скорость относительно обычной. */
		public final float speed;
		/** Доля HP, ниже которой бот ест яблоко. */
		public final float eatFrac;
		public final boolean pearls;
		public final boolean wtap;
		public final boolean retreat;
		/** Реакция щитом (0..1). */
		public final float shield;
		/** Как часто бот меняет сторону стрейфа (шанс за тик). */
		public final float strafe;
		/** Пауза между ставками вагонеток и кристаллов (тики). */
		public final int cartEvery;
		public final int crystalEvery;
		/** Фитиль вагонетки и задержка подрыва кристалла (тики). */
		public final int cartFuse;
		public final int crystalDelay;
		/** Дальность удара бота (блоки). */
		public final float reach;

		Profile(String name, int react, float accuracy, float minCd, float spamCd, float turn, float speed, float eatFrac,
				boolean pearls, boolean wtap, boolean retreat, float shield, float strafe, int cartEvery, int crystalEvery,
				int cartFuse, int crystalDelay, float reach) {
			this.name = name;
			this.react = react;
			this.accuracy = accuracy;
			this.minCd = minCd;
			this.spamCd = spamCd;
			this.turn = turn;
			this.speed = speed;
			this.eatFrac = eatFrac;
			this.pearls = pearls;
			this.wtap = wtap;
			this.retreat = retreat;
			this.shield = shield;
			this.strafe = strafe;
			this.cartEvery = cartEvery;
			this.crystalEvery = crystalEvery;
			this.cartFuse = cartFuse;
			this.crystalDelay = crystalDelay;
			this.reach = reach;
		}
	}

	private static final Profile[] PROFILES = {
			//        имя         реакц точн   minCd  spam  поворот скор  еда   перл   wtap   отступ щит  стрейф cart cryst fuse  delay reach
			new Profile("Лёгкий",    12, 0.45f, 0.70f, 0.55f, 14.0f, 0.78f, 0.25f, false, false, false, 0.10f, 0.020f, 220, 120, 80, 18, 2.8f),
			new Profile("Средний",    8, 0.65f, 0.85f, 0.65f, 24.0f, 0.88f, 0.35f, false, false, false, 0.35f, 0.035f, 160,  80, 70, 11, 2.9f),
			new Profile("Сложный",    5, 0.82f, 0.93f, 0.72f, 42.0f, 0.95f, 0.45f, true,  true,  true,  0.65f, 0.050f, 110,  48, 55,  7, 3.0f),
			new Profile("Эксперт",    3, 0.93f, 0.97f, 0.78f, 70.0f, 1.00f, 0.55f, true,  true,  true,  0.85f, 0.065f,  75,  28, 42,  4, 3.0f),
			new Profile("Максимум",   1, 1.00f, 1.00f, 0.85f, 180.0f, 1.04f, 0.60f, true,  true,  true,  1.00f, 0.080f,  50,  14, 30,  2, 3.0f),
	};

	public static Profile profile(int level) {
		return PROFILES[Math.max(0, Math.min(PROFILES.length - 1, level))];
	}
}
