package com.flyvisual.util;

/**
 * Эксклюзивные предметы магазина (по два на каждую премиум-эмоцию).
 * Головные: начало в центре верха головы, перёд +Z, голова 0,5 блока (лицо на z = 0,25, глаза около y = -0,28).
 * Спинные: начало в середине спины на поверхности корпуса, спина в -Z, Y вверх.
 */
public final class ExclusiveModels {
	public static final String[] NAMES = {"Тиара балерины", "Лебединые перья", "Маска героя", "Плащ героя", "Ирокез-пламя", "Гитара рок-звезды",
			"Корона короля", "Рога демона", "Нимб", "Шляпа волшебника", "Катана", "Реактивный ранец", "Колчан", "Часовой механизм",
			"Золотые кольца", "Огненный вихрь", "Звёздная пыль", "Лепестки сакуры", "Грозовая аура"};
	public static final String[] IDS = {"item_tiara", "item_swan", "item_mask", "item_cape", "item_mohawk", "item_guitar",
			"item_crown", "item_horns", "item_halo", "item_wizard", "item_katana", "item_jetpack", "item_quiver", "item_gear",
			"item_a_rings", "item_a_flame", "item_a_stars", "item_a_sakura", "item_a_storm"};
	/** Куда надевается предмет: 0 голова, 1 спина, 2 аура (эффект вокруг тела). */
	private static final int[] SLOT = {0, 1, 0, 1, 0, 1, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 2};
	public static final String[] SLOT_KEYS = {"head", "back", "aura"};
	public static final String[] DESC = {
			"Серебряная диадема с сапфиром и лунными зубцами. К эмоции «Пируэт».",
			"Веер белых перьев с розовым отливом, раскрывается за спиной. К эмоции «Пируэт».",
			"Синяя маска с золотой окантовкой и острыми уголками. К эмоции «Парящий герой».",
			"Алый плащ с золотой каймой и эмблемой, плавно расходится книзу. К эмоции «Парящий герой».",
			"Огненный гребень от лба до затылка, от красного до жёлтого. К эмоции «Рок-звезда».",
			"Электрогитара на лямке за спиной, красный корпус и хромированная фурнитура. К эмоции «Рок-звезда».",
			"Золотой обруч с восемью зубцами, арками, рубином, сапфиром и изумрудом, внутри бархат.",
			"Два изогнутых рога от чёрно-багрового основания до костяных кончиков.",
			"Светящийся золотой обруч над головой с четырьмя звёздными лучами.",
			"Остроконечная шляпа с изгибом, звёздами, луной и широкими полями.",
			"Катана в чёрных лакированных ножнах, рукоять с оплёткой, золотая цуба.",
			"Два баллона с красной полосой, сопла, пульт с огоньками и крепёжные ремни.",
			"Кожаный колчан с пятью стрелами и пёстрым оперением.",
			"Латунная шестерня с окошками, две малых шестерёнки и голубой кристалл на оси.",
			"Три золотых кольца вращаются вокруг тела под разными углами, вспыхивают искры.",
			"Спираль живого огня поднимается вокруг тела, вверх летят искры.",
			"Звёзды разных размеров кружат вокруг и мерцают голубым и фиолетовым светом.",
			"Лепестки сакуры плавно кружатся и опускаются вокруг тебя.",
			"Грозовая туча над головой, ветвистые молнии бьют вокруг, по земле пробегают разряды."};
	/** true — предмет на голове, false — на спине. */
	public static boolean isHead(int i) {
		return slot(i) == 0;
	}

	public static int slot(int i) {
		return SLOT[Math.max(0, Math.min(SLOT.length - 1, i))];
	}

	public static String slotKey(int i) {
		return SLOT_KEYS[slot(i)];
	}

	private static final VoxelPart[] CACHE = new VoxelPart[NAMES.length];

	private ExclusiveModels() {
	}

	/** Модель предмета; для аур (слот 2) её нет — их рисует AuraFx. */
	public static VoxelPart get(int i) {
		i = Math.max(0, Math.min(NAMES.length - 1, i));
		if (CACHE[i] == null) {
			CACHE[i] = switch (i) {
				case 0 -> tiara();
				case 1 -> swan();
				case 2 -> mask();
				case 3 -> cape();
				case 4 -> mohawk();
				case 5 -> guitar();
				case 6 -> ExclusiveModels2.crown();
				case 7 -> ExclusiveModels2.horns();
				case 8 -> ExclusiveModels2.halo();
				case 9 -> ExclusiveModels2.wizard();
				case 10 -> ExclusiveModels2.katana();
				case 11 -> ExclusiveModels2.jetpack();
				case 12 -> ExclusiveModels2.quiver();
				case 13 -> ExclusiveModels2.gear();
				default -> null;
			};
		}
		return CACHE[i];
	}

	private static int mix(int a, int b, float t) {
		return Voxels.mix(a, b, Math.max(0.0f, Math.min(1.0f, t)));
	}

	private static Sdf shell(float cx, float cy, float cz, float hx, float hy, float hz, float inX, float inZ) {
		Sdf outer = Sdf.box(cx, cy, cz, hx, hy, hz);
		Sdf inner = Sdf.box(cx, cy, cz, inX, hy + 0.5f, inZ);
		return Sdf.subtract(outer, inner);
	}

	private static VoxelPart tiara() {
		Sdf band = shell(0, -0.07f, 0, 0.275f, 0.045f, 0.275f, 0.252f, 0.252f);
		Sdf gem = Sdf.ellipsoid(0, 0.1f, 0.275f, 0.055f, 0.1f, 0.03f);
		Sdf peak = Sdf.capsule(0, -0.03f, 0.275f, 0, 0.2f, 0.275f, 0.05f, 0.012f);
		Sdf[] sp = new Sdf[4];
		for (int k = 0; k < 4; k++) {
			float sx = (k < 2 ? -1 : 1) * (k % 2 == 0 ? 0.11f : 0.2f);
			float h = k % 2 == 0 ? 0.13f : 0.07f;
			sp[k] = Sdf.capsule(sx, -0.03f, 0.275f, sx, h, 0.275f, 0.03f, 0.008f);
		}
		Sdf front = Sdf.smooth(0.02f, peak, Sdf.union(sp));
		Sdf all = Sdf.union(band, front, gem);
		Sdf.Paint paint = (x, y, z) -> {
			float dg = (x * x) / (0.055f * 0.055f) + ((y - 0.1f) * (y - 0.1f)) / (0.1f * 0.1f);
			if (z > 0.26f && dg < 1.0f && y > 0.0f) return mix(0x1E5BD6, 0x7FD0FF, Voxels.noise(x * 40, y * 40, z * 40));
			if (z > 0.26f && y < 0.0f && Math.abs(x) < 0.05f) return 0x3C8DFF;
			return mix(0xC9D3E3, 0xFFFFFF, Voxels.noise(x * 30, y * 30, z * 30));
		};
		return VoxelPart.buildCell(0.017f, -0.32f, -0.15f, -0.32f, 0.32f, 0.25f, 0.32f, all, paint, 0, 0, 0, 1.0f);
	}

	private static VoxelPart swan() {
		// Веер из 7 перьев на каждую сторону, правая половина зеркалится
		Sdf[] f = new Sdf[7];
		for (int k = 0; k < 7; k++) {
			float a = (float) Math.toRadians(18 + k * 17);
			float len = 0.46f + 0.2f * (float) Math.sin(Math.PI * (k + 0.8f) / 7.8f);
			float x0 = 0.07f;
			float y0 = 0.2f - k * 0.015f;
			float tx = x0 + (float) Math.cos(a) * len;
			float ty = y0 + (float) Math.sin(a) * len * 0.95f;
			float z0 = -0.05f - k * 0.012f;
			float z1 = z0 - 0.1f - k * 0.012f;
			Sdf feather = Sdf.capsule(x0, y0, z0, tx, ty, z1, 0.052f, 0.014f);
			f[k] = Sdf.flatZ(feather, z0, 0.32f);
		}
		Sdf wing = Sdf.mirrorX(Sdf.union(f));
		Sdf mount = Sdf.ellipsoid(0, 0.18f, -0.05f, 0.13f, 0.13f, 0.045f);
		Sdf all = Sdf.smooth(0.015f, wing, mount);
		Sdf.Paint paint = (x, y, z) -> {
			float r = (float) Math.sqrt(x * x + (y - 0.2f) * (y - 0.2f));
			float t = Math.min(1.0f, r / 0.7f);
			int base = mix(0xFFFFFF, 0xF7D9EA, t * t);
			if (Voxels.grain(x, y, z, 0.05f) > 0.9f) return 0xFFFFFF;
			return mix(base, 0xE9C9F5, Voxels.noise(x * 22, y * 22, z * 22) * 0.35f);
		};
		return VoxelPart.buildCell(0.022f, -0.95f, -0.3f, -0.4f, 0.95f, 0.95f, 0.1f, all, paint, 0, 0, 0, 1.0f);
	}

	private static VoxelPart mask() {
		// Повязка вокруг головы на уровне глаз, спереди вырезы под глаза и острые уголки
		Sdf band = shell(0, -0.285f, 0, 0.272f, 0.085f, 0.272f, 0.252f, 0.252f);
		Sdf wingL = Sdf.capsule(-0.2f, -0.255f, 0.275f, -0.36f, -0.2f, 0.26f, 0.05f, 0.008f);
		Sdf wingR = Sdf.capsule(0.2f, -0.255f, 0.275f, 0.36f, -0.2f, 0.26f, 0.05f, 0.008f);
		Sdf nose = Sdf.capsule(0, -0.26f, 0.275f, 0, -0.36f, 0.27f, 0.05f, 0.02f);
		Sdf solid = Sdf.smooth(0.02f, band, wingL, wingR, nose);
		Sdf eyeL = Sdf.ellipsoid(-0.125f, -0.288f, 0.27f, 0.07f, 0.042f, 0.12f);
		Sdf eyeR = Sdf.ellipsoid(0.125f, -0.288f, 0.27f, 0.07f, 0.042f, 0.12f);
		Sdf all = Sdf.subtract(Sdf.subtract(solid, eyeL), eyeR);
		Sdf.Paint paint = (x, y, z) -> {
			if (z > 0.2f) {
				float e1 = ((Math.abs(x) - 0.125f) / 0.098f) * ((Math.abs(x) - 0.125f) / 0.098f) + ((y + 0.288f) / 0.07f) * ((y + 0.288f) / 0.07f);
				if (e1 < 1.0f) return 0xFFD34A;
				if (y > -0.215f || y < -0.37f) return 0xFFD34A;
			}
			if (y > -0.212f) return 0xFFD34A;
			return mix(0x1F4FD6, 0x3B7BFF, Voxels.noise(x * 26, y * 26, z * 26));
		};
		return VoxelPart.buildCell(0.016f, -0.4f, -0.4f, -0.32f, 0.4f, -0.17f, 0.32f, all, paint, 0, 0, 0, 1.0f);
	}

	private static VoxelPart cape() {
		// Лист плаща от плеч вниз, чем ниже тем шире и дальше от спины
		Sdf sheet = (x, y, z) -> {
			float h = Math.max(0.0f, 0.35f - y);
			float zc = -0.03f - h * h * 0.2f - h * 0.05f;
			float w = 0.29f + h * 0.17f;
			float dz = Math.abs(z - zc) - 0.022f;
			float dx = Math.abs(x) - w;
			float dy = Math.max(y - 0.37f, -1.0f - y);
			return Math.max(dz, Math.max(dx, dy));
		};
		Sdf collar = Sdf.ellipsoid(0, 0.35f, -0.04f, 0.3f, 0.06f, 0.08f);
		Sdf all = Sdf.smooth(0.01f, sheet, collar);
		Sdf.Paint paint = (x, y, z) -> {
			float h = Math.max(0.0f, 0.35f - y);
			float w = 0.29f + h * 0.17f;
			if (Math.abs(x) > w - 0.035f || y < -0.96f) return 0xF2C230;
			// Эмблема молнии/ромба по центру
			float ex = Math.abs(x) / 0.1f;
			float ey = Math.abs(y + 0.3f) / 0.15f;
			if (z < -0.05f && ex + ey < 1.0f) return 0xF2C230;
			float t = Math.min(1.0f, h / 1.2f);
			return mix(0xD6232F, 0x8E0F1F, t * 0.8f + Voxels.noise(x * 14, y * 9, z * 14) * 0.2f);
		};
		return VoxelPart.buildCell(0.022f, -0.6f, -1.05f, -0.42f, 0.6f, 0.42f, 0.05f, all, paint, 0, 0, 0, 1.0f);
	}

	private static VoxelPart mohawk() {
		// Гребень зубцов вдоль головы (от лба к затылку), выше посередине
		Sdf[] sp = new Sdf[8];
		for (int k = 0; k < 8; k++) {
			float z = 0.2f - k * 0.058f;
			float hh = 0.17f + 0.2f * (float) Math.sin(Math.PI * (k + 0.5f) / 8.0f);
			float lean = -0.07f - k * 0.008f;
			sp[k] = Sdf.capsule(0, -0.02f, z, 0, hh, z + lean, 0.052f, 0.01f);
		}
		Sdf base = Sdf.box(0, -0.005f, 0, 0.05f, 0.025f, 0.26f);
		Sdf all = Sdf.smooth(0.025f, base, Sdf.union(sp));
		Sdf.Paint paint = (x, y, z) -> {
			float t = Math.max(0.0f, Math.min(1.0f, (y + 0.02f) / 0.4f));
			int c = mix(0xE0161B, 0xFF8A12, t * 1.1f);
			c = mix(c, 0xFFE45A, Math.max(0.0f, t - 0.6f) * 2.2f);
			return mix(c, 0xFFFFFF, Voxels.grain(x, y, z, 0.05f) > 0.92f ? 0.4f : 0.0f);
		};
		return VoxelPart.buildCell(0.02f, -0.12f, -0.07f, -0.34f, 0.12f, 0.52f, 0.3f, all, paint, 0, 0, 0, 1.0f);
	}

	private static VoxelPart guitar() {
		// Гитара стоит вертикально (гриф вверх), при отрисовке её наклоняют
		Sdf lower = Sdf.ellipsoid(0, -0.36f, 0, 0.21f, 0.21f, 0.045f);
		Sdf upper = Sdf.ellipsoid(0, -0.12f, 0, 0.155f, 0.15f, 0.045f);
		Sdf body = Sdf.smooth(0.07f, lower, upper);
		Sdf neck = Sdf.box(0, 0.4f, 0.0f, 0.034f, 0.42f, 0.03f);
		Sdf head = Sdf.box(0.0f, 0.88f, -0.004f, 0.052f, 0.09f, 0.026f);
		Sdf all = Sdf.union(body, neck, head);
		Sdf.Paint paint = (x, y, z) -> {
			if (y > 0.79f) return 0x15151A;
			if (y > -0.04f && Math.abs(x) < 0.04f) {
				if (z > 0.0f && ((int) Math.floor((y + 1.0f) / 0.07f)) % 2 == 0 && y > 0.1f) return 0xE3DCB8;
				return 0x4A2E18;
			}
			float rr = (x * x) / (0.075f * 0.075f) + ((y + 0.25f) * (y + 0.25f)) / (0.075f * 0.075f);
			if (rr < 1.0f) return 0x120C0C;
			if (Math.abs(y + 0.44f) < 0.02f && Math.abs(x) < 0.09f) return 0xD7DBE3;
			if (y > -0.5f && y < -0.1f && Math.abs(x) > 0.15f) return 0x3A0A12;
			float g = Voxels.noise(x * 14, y * 14, z * 14);
			return mix(0xC4101C, 0xFF3A3A, g * 0.6f + (0.2f * (z > 0.0f ? 1 : 0)));
		};
		return VoxelPart.buildCell(0.022f, -0.3f, -0.62f, -0.08f, 0.3f, 1.0f, 0.08f, all, paint, 0, 0, 0, 1.0f);
	}
}
