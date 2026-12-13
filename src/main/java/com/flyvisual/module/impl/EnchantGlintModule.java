package com.flyvisual.module.impl;

import com.flyvisual.config.Theme;
import com.flyvisual.fpsboost.FpsBoostInit;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.flyvisual.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.ResourceTexture;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.util.Optional;

/**
 * Цвет блика зачарования. Ванильные текстуры блика (на предметах и на броне) подменяются перекрашенной копией,
 * поэтому на рендер это ничего не добавляет: игра рисует блик как обычно, только другим цветом.
 * Цвет можно менять в любой момент, радуга перекрашивает блик плавно. При выключении возвращается оригинал.
 */
public class EnchantGlintModule extends Module {
	public static final String[] NAMES = {
			"Классика", "Красный", "Оранжевый", "Золотой", "Жёлтый", "Лайм", "Зелёный", "Бирюзовый",
			"Голубой", "Синий", "Фиолетовый", "Розовый", "Белый", "Тема меню", "Радуга", "Свой цвет"
	};
	private static final int[] RGB = {
			0x8040FF, 0xFF2A2A, 0xFF7A1A, 0xFFC21F, 0xFFF036, 0x9CFF2E, 0x22E05A, 0x1FE6C8,
			0x33B8FF, 0x2F5BFF, 0xA23BFF, 0xFF4FB4, 0xFFFFFF, 0, 0, 0xFFFFFF
	};
	private static final String[] IDS = {"textures/misc/enchanted_glint_item.png", "textures/misc/enchanted_glint_entity.png"};

	private final DoubleSetting color = addChoice("Glint color", 1, NAMES);
	private final DoubleSetting brightness = addSetting("Glint brightness", 1.0, 0.3, 2.0, 0.05);
	private final DoubleSetting rainbowSpeed = addSetting("Rainbow speed", 1.0, 0.1, 4.0, 0.1);
	private final DoubleSetting red = addSetting("Glint red", 255.0, 0.0, 255.0, 1.0);
	private final DoubleSetting green = addSetting("Glint green", 80.0, 0.0, 255.0, 1.0);
	private final DoubleSetting blue = addSetting("Glint blue", 255.0, 0.0, 255.0, 1.0);

	private static final class Slot {
		final Identifier id;
		int w, h;
		float[] v;
		int[] a;
		NativeImageBackedTexture tex;
		boolean tried;

		Slot(String path) {
			id = new Identifier(path);
		}
	}

	private final Slot[] slots = {new Slot(IDS[0]), new Slot(IDS[1])};
	private long lastKey = Long.MIN_VALUE;
	private boolean active;
	private boolean broken;

	public EnchantGlintModule() {
		super("Enchant Glint", "Custom enchantment glint color");
	}

	/** Цвет для карточки выбора (0xRRGGBB). */
	public static int previewRgb(int idx, float t) {
		idx = Math.max(0, Math.min(NAMES.length - 1, idx));
		if (idx == 13) return Theme.accent() & 0xFFFFFF;
		if (idx == 14) return ColorUtil.hsv(t * 90.0f, 0.75f, 1.0f);
		if (idx == 15) return 0xFF80FF;
		return RGB[idx] & 0xFFFFFF;
	}

	private int currentRgb(float time) {
		int idx = color.getInt();
		if (idx == 13) return Theme.accent() & 0xFFFFFF;
		if (idx == 14) return ColorUtil.hsv(time * 40.0f * rainbowSpeed.getFloat(), 0.75f, 1.0f);
		if (idx == 15) return (red.getInt() << 16) | (green.getInt() << 8) | blue.getInt();
		return RGB[Math.max(0, Math.min(NAMES.length - 1, idx))];
	}

	@Override
	public void onEnable() {
		lastKey = Long.MIN_VALUE;
	}

	@Override
	public void onDisable() {
		restore();
	}

	@Override
	public void onTick(MinecraftClient client) {
		if (broken || client == null) return;
		try {
			if (color.getInt() == 0) {
				if (active) restore();
				return;
			}
			float time = (client.world != null ? client.world.getTime() : (int) (System.currentTimeMillis() / 50L)) / 20.0f;
			int rgb = currentRgb(time);
			if (color.getInt() == 14) {
				// Тон квантуем, чтобы лишний раз не перезаливать одну и ту же картинку
				rgb &= 0xFFFFFF;
			}
			long key = ((long) rgb << 20) | ((long) Math.round(brightness.getFloat() * 100.0f) << 4) | (active ? 1 : 0);
			boolean lost = false;
			for (Slot s : slots) {
				if (s.tex != null && client.getTextureManager().getTexture(s.id) != s.tex) {
					// После перезагрузки ресурсов (F3+T) ванильная текстура вернулась: красим заново
					s.tex = null;
					s.v = null;
					s.tried = false;
					lost = true;
				}
			}
			if (key == lastKey && !lost) return;
			lastKey = key;
			apply(client, rgb, brightness.getFloat());
			active = true;
		} catch (Throwable t) {
			broken = true;
			FpsBoostInit.LOGGER.warn("Enchant Glint: ошибка, функция остановлена", t);
			restore();
		}
	}

	private void loadBase(MinecraftClient mc, Slot s) {
		if (s.v != null || s.tried) return;
		s.tried = true;
		Optional<Resource> res = mc.getResourceManager().getResource(s.id);
		if (res.isEmpty()) return;
		try (InputStream in = res.get().getInputStream(); NativeImage img = NativeImage.read(in)) {
			s.w = img.getWidth();
			s.h = img.getHeight();
			s.v = new float[s.w * s.h];
			s.a = new int[s.w * s.h];
			float mx = 1.0f;
			for (int y = 0; y < s.h; y++) {
				for (int x = 0; x < s.w; x++) {
					int abgr = img.getColor(x, y);
					int r = abgr & 0xFF;
					int g = (abgr >> 8) & 0xFF;
					int b = (abgr >> 16) & 0xFF;
					float m = Math.max(r, Math.max(g, b));
					s.v[y * s.w + x] = m;
					s.a[y * s.w + x] = (abgr >>> 24) & 0xFF;
					if (m > mx) mx = m;
				}
			}
			for (int i = 0; i < s.v.length; i++) s.v[i] /= mx;
		} catch (Throwable t) {
			s.v = null;
			FpsBoostInit.LOGGER.warn("Enchant Glint: не удалось прочитать {}", s.id, t);
		}
	}

	private void apply(MinecraftClient mc, int rgb, float bright) {
		float cr = ColorUtil.red(rgb);
		float cg = ColorUtil.green(rgb);
		float cb = ColorUtil.blue(rgb);
		for (Slot s : slots) {
			loadBase(mc, s);
			if (s.v == null) continue;
			boolean fresh = s.tex == null;
			if (fresh) s.tex = new NativeImageBackedTexture(new NativeImage(s.w, s.h, false));
			NativeImage img = s.tex.getImage();
			if (img == null) continue;
			for (int y = 0; y < s.h; y++) {
				for (int x = 0; x < s.w; x++) {
					int i = y * s.w + x;
					float k = s.v[i] * bright;
					int r = Math.min(255, Math.round(255.0f * cr * k));
					int g = Math.min(255, Math.round(255.0f * cg * k));
					int b = Math.min(255, Math.round(255.0f * cb * k));
					img.setColor(x, y, (s.a[i] << 24) | (b << 16) | (g << 8) | r);
				}
			}
			if (fresh) {
				mc.getTextureManager().registerTexture(s.id, s.tex);
			} else {
				s.tex.upload();
			}
		}
	}

	private void restore() {
		MinecraftClient mc = MinecraftClient.getInstance();
		try {
			if (mc != null) {
				for (Slot s : slots) {
					if (s.tex != null) {
						AbstractTexture cur = mc.getTextureManager().getTexture(s.id);
						if (cur == s.tex) mc.getTextureManager().registerTexture(s.id, new ResourceTexture(s.id));
					}
					s.tex = null;
					s.tried = false;
				}
			}
		} catch (Throwable t) {
			FpsBoostInit.LOGGER.warn("Enchant Glint: не удалось вернуть оригинальную текстуру", t);
		}
		active = false;
		lastKey = Long.MIN_VALUE;
	}
}
