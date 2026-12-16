package com.flyvisual.util;

import java.util.function.Supplier;

/**
 * Каталог 3D-персонажей для функции «Свой скин». Все персонажи придуманы для этого клиента:
 * у каждого своя фигура, палитра, детали одежды и собственная анимация хвостов, крыльев, шарфов и плащей.
 * Сборка занимает десятки миллисекунд, готовая модель кэшируется на стиль (Voxel или HD).
 */
public final class Characters {
	public static final String[] NAMES = {
			"Демон Аншела", "Лисица Нова", "Робот Гайка", "Капитан Кость", "Мшистый голем", "Снеговик-маг Иней",
			"Дракончик Угль", "Пришелец Зорг", "Джек-тыква", "Самурай Тень", "Ведьма Луна", "Панда Бамбук"};

	public static final String[] DESCRIPTIONS = {
			"Высокий демон: изогнутые рога, крылья, хвост-стрела, трещины с жаром на груди",
			"Киберлиса с пушистым хвостом, бирюзовым визором и развевающимся шарфом",
			"Квадратный робот с экраном-лицом, антенной и реактивными двигателями",
			"Скелет-пират в треуголке, с повязкой, золотым зубом и кушаком",
			"Каменный великан, поросший мхом, с рунами и ростком на голове",
			"Круглый снеговик в шляпе мага, рядом парит ледяной кристалл",
			"Малыш-дракон с большой головой, крылышками и хвостом с шипом",
			"Худой инопланетянин с огромной головой и огромными глазами, парит над землёй",
			"Пугало с тыквой вместо головы, светящимся лицом и вороной на плече",
			"Призрачный самурай в маске демона, с золотым полумесяцем на шлеме и плащом",
			"Ведьма в звёздном платье, с метлой за спиной, колдовской шляпой и зелёным зельем",
			"Пухлая панда-монах с красной повязкой и бамбуковым посохом"};

	/** Цвет акцента для карточек. */
	public static final int[] ACCENTS = {
			0xFF3A2A, 0xFF8A1E, 0x44E8FF, 0xE8E2CC, 0x6DFFC0, 0x7FE4FF, 0x2FCB9A, 0x7FB6FF, 0xFFB020, 0xB3232E, 0xB070FF, 0xF6F4EE};

	public static final int COUNT = NAMES.length;

	private static final Supplier<CharacterModel>[] MAKERS = makers();

	@SuppressWarnings("unchecked")
	private static Supplier<CharacterModel>[] makers() {
		return new Supplier[]{CharactersA::demon, CharactersA::fox, CharactersA::robot, CharactersA::skeleton,
				CharactersB::golem, CharactersB::snowman, CharactersB::dragon, CharactersB::alien,
				CharactersC::pumpkin, CharactersC::samurai, CharactersC::witch, CharactersC::panda};
	}

	private Characters() {
	}

	/** Находит самую высокую точку модели в позе покоя: по ней считается масштаб и высота для карточек. */
	private static void measure(CharacterModel m) {
		for (PetModel.Part p : m.parts) p.reset();
		m.updateWorld();
		float top = 0.0f;
		for (PetModel.Part p : m.parts) {
			if (p.mesh == null) continue;
			float[] w = p.world;
			float[] pos = p.mesh.pos;
			for (int i = 0; i < p.mesh.vertices; i++) {
				int o = i * 3;
				float y = w[1] * pos[o] + w[5] * pos[o + 1] + w[9] * pos[o + 2] + w[13];
				if (y > top) top = y;
			}
		}
		m.heightPx = Math.max(16.0f, top / CharacterModel.R);
		m.fit = Math.min(1.0f, 40.0f / m.heightPx);
	}

	/**
	 * Собирает персонажа. hd = гладкая сборка с мелкой клеткой (стили HD и Shader), иначе блочные кубики.
	 * Вызывать из потока отрисовки: сборка использует общие настройки Voxels.
	 */
	public static CharacterModel build(int id, boolean hd) {
		int i = Math.max(0, Math.min(COUNT - 1, id));
		try {
			Voxels.beginHd(hd, 0.6f);
			CharacterModel m = MAKERS[i].get();
			m.name = NAMES[i];
			measure(m);
			return m;
		} finally {
			Voxels.endHd();
		}
	}
}
