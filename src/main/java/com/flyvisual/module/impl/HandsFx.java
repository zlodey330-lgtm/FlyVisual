package com.flyvisual.module.impl;

import com.flyvisual.config.FlyConfig;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.ItemSearchScreen;
import com.flyvisual.module.ItemSelection;
import com.flyvisual.module.Module;
import com.flyvisual.util.ColorUtil;
import com.flyvisual.util.HandPalette;
import com.flyvisual.util.ShaderConsumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Hand Shader: переливающийся шейдер на руках и предметах в руках.
 * Поверх обычной модели рисуются три слоя: блеск на самой поверхности (цвет плывёт по модели,
 * по краям ярче) и два мягких ореола чуть больше модели. Каждая вершина красится по формуле,
 * грани для этого режутся на мелкие ячейки (ShaderConsumer), поэтому переход цветов плавный.
 * Виден только тебе. Если эффект выключен или предмет не выбран, ничего лишнего не рисуется.
 */
public class HandsFx extends Module implements ItemSelection {
	private static final String[] MODES = {"Перелив", "Волна", "Полосы", "Пульс", "Искры", "Спираль"};
	private static final String[] DIRS = {"Вправо", "Влево", "Вверх", "Вниз", "Вверх-вправо", "Вниз-вправо", "От центра", "К центру"};
	private static final String[] COUNTS = {"2 цвета", "3 цвета"};
	private static final float TAU = (float) (Math.PI * 2.0);

	private final Set<Item> picked = new HashSet<>();

	private final DoubleSetting onHands = addToggle("Shader on hands", true);
	private final DoubleSetting onItems = addToggle("Shader on items", true);
	private final DoubleSetting palette = addChoice("Palette", 0, HandPalette.NAMES);
	private final DoubleSetting mode = addChoice("Effect mode", 0, MODES);
	private final DoubleSetting dir = addChoice("Flow direction", 0, DIRS);
	private final DoubleSetting speed = addSetting("Shimmer speed", 1.0, 0.1, 4.0, 0.1);
	private final DoubleSetting size = addSetting("Pattern size", 1.0, 0.4, 3.0, 0.1);
	private final DoubleSetting bright = addSetting("Brightness", 1.0, 0.4, 1.5, 0.05);
	private final DoubleSetting sat = addSetting("Color saturation", 1.0, 0.0, 1.5, 0.05);
	private final DoubleSetting glow = addSetting("Glow intensity", 1.0, 0.0, 2.0, 0.1);
	private final DoubleSetting thick = addSetting("Edge thickness", 1.0, 0.2, 3.0, 0.1);
	private final DoubleSetting vis = addSetting("Edge visibility", 1.0, 0.0, 1.0, 0.05);
	private final DoubleSetting shimmer = addSetting("Surface shimmer", 0.5, 0.0, 1.0, 0.05);
	private final DoubleSetting customCount = addChoice("Custom colors count", 1, COUNTS);
	private final DoubleSetting hue1 = addSetting("Custom color 1", 190.0, 0.0, 355.0, 5.0);
	private final DoubleSetting hue2 = addSetting("Custom color 2", 300.0, 0.0, 355.0, 5.0);
	private final DoubleSetting hue3 = addSetting("Custom color 3", 50.0, 0.0, 355.0, 5.0);
	private final DoubleSetting pick = addToggle("Choose items", false);

	private boolean busy;
	private long lastNs;
	private float clock;
	/** Центр предмета в системе координат руки: от него растягиваем оболочки. */
	private float cx, cy, cz;
	private final IdentityHashMap<RenderLayer, Boolean> glintCache = new IdentityHashMap<>();
	private final Look look = new Look();

	public HandsFx() {
		super("Hand Shader", "Shimmering shader on your hands and held items");
		for (String id : FlyConfig.get().handItems) {
			Identifier identifier = Identifier.tryParse(id);
			if (identifier != null && Registries.ITEM.containsId(identifier)) {
				Item item = Registries.ITEM.get(identifier);
				if (item != Items.AIR) picked.add(item);
			}
		}
	}

	@Override
	public void onTick(MinecraftClient client) {
		super.onTick(client);
		if (pick.getBool()) {
			pick.set(0.0);
			client.setScreen(new ItemSearchScreen(client.currentScreen, this));
		}
	}

	// ---------- Выбор предметов ----------

	@Override
	public boolean isPicked(Item item) {
		return picked.contains(item);
	}

	@Override
	public int pickedCount() {
		return picked.size();
	}

	@Override
	public void togglePicked(Item item) {
		String id = Registries.ITEM.getId(item).toString();
		List<String> saved = FlyConfig.get().handItems;
		if (picked.remove(item)) {
			saved.remove(id);
		} else {
			picked.add(item);
			if (!saved.contains(id)) saved.add(id);
		}
		FlyConfig.save();
	}

	@Override
	public void clearPicked() {
		picked.clear();
		FlyConfig.get().handItems.clear();
		FlyConfig.save();
	}

	private boolean applies(ItemStack stack) {
		if (stack.isEmpty()) return false;
		return picked.isEmpty() || picked.contains(stack.getItem());
	}

	// ---------- Формула цвета ----------

	/** Формула окраски одной вершины. Параметры слоя меняются между проходами. */
	private final class Look implements ShaderConsumer.Shader {
		float ax, ay, az;
		float t;
		int pal, md, dr;
		float freq, br, sa;
		final int[] custom = new int[3];
		int customN;
		final float[] col = new float[3];
		// параметры слоя
		float base, floor, rimExp;
		float sheenK;

		void prepare(float anchorX, float anchorY, float anchorZ) {
			ax = anchorX;
			ay = anchorY;
			az = anchorZ;
			t = clock;
			pal = palette.getInt();
			md = mode.getInt();
			dr = dir.getInt();
			freq = 2.0f * size.getFloat();
			br = bright.getFloat();
			sa = sat.getFloat();
			custom[0] = ColorUtil.hsv(hue1.getFloat(), 0.9f, 1.0f);
			custom[1] = ColorUtil.hsv(hue2.getFloat(), 0.9f, 1.0f);
			custom[2] = ColorUtil.hsv(hue3.getFloat(), 0.9f, 1.0f);
			customN = customCount.getInt() == 0 ? 2 : 3;
			sheenK = 0.42f * shimmer.getFloat();
		}

		void layer(float baseAlpha, float floorK, float exp) {
			base = baseAlpha;
			floor = floorK;
			rimExp = exp;
		}

		@Override
		public void apply(float x, float y, float z, float nx, float ny, float nz, float[] out) {
			float rx = x - ax;
			float ry = y - ay;
			float rz = z - az;
			// край: чем больше грань повёрнута боком к камере, тем ближе к 1
			float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
			float vl = (float) Math.sqrt(x * x + y * y + z * z);
			float d = 0.0f;
			if (nl > 1.0e-4f && vl > 1.0e-4f) {
				d = Math.abs(nx * -x + ny * -y + nz * -z) / (nl * vl);
			}
			float rim = 1.0f - Math.min(1.0f, d);
			rim = (float) Math.pow(rim, rimExp);

			float q = switch (dr) {
				case 1 -> -rx;
				case 2 -> ry;
				case 3 -> -ry;
				case 4 -> (rx + ry) * 0.7071f;
				case 5 -> (rx - ry) * 0.7071f;
				case 6 -> (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
				case 7 -> -(float) Math.sqrt(rx * rx + ry * ry + rz * rz);
				default -> rx;
			};
			float phase = q * freq - t * 0.25f;
			float p = phase;
			float mod = 1.0f;
			switch (md) {
				case 1 -> p = phase + 0.16f * (float) Math.sin((ry * 1.3f - rx * 0.9f + rz * 0.6f) * 9.0f + t * TAU * 0.6f);
				case 2 -> mod = 0.55f + 0.45f * smooth((float) Math.sin(phase * TAU * 4.0f));
				case 3 -> {
					p = phase * 0.35f;
					mod = 0.6f + 0.4f * (0.5f + 0.5f * (float) Math.sin(t * TAU * 0.9f));
				}
				case 4 -> {
					float s = (float) Math.sin((x * 41.0f + y * 37.0f + z * 29.0f) + t * TAU * 1.6f);
					s = Math.max(0.0f, s);
					mod = 0.5f + 0.5f * s * s * s;
				}
				case 5 -> p = (float) Math.atan2(ry, rx) / TAU * 2.0f + phase * 0.5f;
				default -> {
				}
			}
			// Радужный отлив: цвет слегка сдвигается в зависимости от угла к камере, как на мыльном пузыре
			p += (rim - 0.35f) * 0.20f;
			HandPalette.at(pal, custom, customN, p, col);

			// Мягкое объёмное освещение: свет сверху-слева-спереди, тени не чернее 64 %
			float ndl = 0.0f;
			if (nl > 1.0e-4f) {
				ndl = (nx * -0.39f + ny * 0.68f + nz * 0.58f) / nl;
			}
			float light = 0.82f + 0.18f * ndl;

			// Бегущий блик: узкая светлая полоса, плывёт вдоль выбранного направления
			float sw = 0.5f + 0.5f * (float) Math.sin((q * freq * 0.7f - t * 0.9f) * TAU);
			float sheen = Math.max(0.0f, Math.min(1.0f, (sw - 0.84f) / 0.16f));
			sheen = sheen * sheen * (3.0f - 2.0f * sheen) * sheenK;
			float whiten = sheen + rim * 0.10f;

			float lum = col[0] * 0.3f + col[1] * 0.59f + col[2] * 0.11f;
			for (int i = 0; i < 3; i++) {
				float c = lum + (col[i] - lum) * sa;
				c = c * br * light;
				c = c + (1.0f - c) * whiten;
				out[i] = Math.max(0.0f, Math.min(1.0f, c));
			}
			float a = base * mod * (floor + (1.0f - floor) * rim);
			// В шейдере сущностей прозрачность ниже 0.1 просто отбрасывается: держим выше, чтобы не было ступенек
			out[3] = Math.max(0.12f, Math.min(0.92f, a));
		}

		private float smooth(float v) {
			float k = Math.max(0.0f, Math.min(1.0f, v * 0.5f + 0.5f));
			return k * k * (3.0f - 2.0f * k);
		}
	}

	private void advance() {
		long now = System.nanoTime();
		if (lastNs != 0) {
			float dt = (now - lastNs) / 1.0e9f;
			// Второй вызов в том же кадре (рука и предмет) время не двигает
			if (dt > 0.002f) {
				clock += Math.min(dt, 0.1f) * speed.getFloat();
				if (clock > 1000.0f) clock -= 1000.0f;
				lastNs = now;
			}
		} else {
			lastNs = now;
		}
	}

	private boolean isGlint(RenderLayer layer) {
		Boolean cached = glintCache.get(layer);
		if (cached == null) {
			cached = layer.toString().toLowerCase().contains("glint");
			glintCache.put(layer, cached);
		}
		return cached;
	}

	// ---------- Предметы ----------

	/** Рисует слои поверх предмета. Вызывается после обычной отрисовки предмета у игрока. */
	public void renderShader(LivingEntity entity, ItemStack stack, ModelTransformationMode mode, boolean leftHanded,
							 MatrixStack matrices, VertexConsumerProvider consumers) {
		if (busy || !isEnabled() || !onItems.getBool()) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (entity != mc.player || !applies(stack)) return;

		busy = true;
		try {
			BakedModel bm = mc.getItemRenderer().getModel(stack, entity.getWorld(), entity, 0);
			// Щиты, трезубцы, сундуки и т.п. рисуются особым способом: их не трогаем, чтобы не портить текстуру
			if (bm.isBuiltin()) return;
			try {
				Vector3f tr = bm.getTransformation().getTransformation(mode).translation;
				cx = leftHanded ? -tr.x() : tr.x();
				cy = tr.y();
				cz = tr.z();
			} catch (Throwable e) {
				cx = 0.0f;
				cy = 0.0f;
				cz = 0.0f;
			}
			advance();
			Vector3f anchor = new Vector3f(0.0f, 0.0f, 0.0f).mulPosition(matrices.peek().getPositionMatrix());
			look.prepare(anchor.x(), anchor.y(), anchor.z());
			float g = glow.getFloat();
			float v = vis.getFloat();
			float th = thick.getFloat();
			float sh = shimmer.getFloat();

			// Слои почти не увеличивают предмет: блеск лежит на самой поверхности, а тонкая кайма
			// выступает максимум на 3-6 % и не закрывает обзор.
			if (sh > 0.01f && g > 0.01f) {
				look.layer(Math.min(1.0f, (0.14f + 0.42f * sh) * g), 0.45f, 1.3f);
				itemPass(entity, stack, mode, leftHanded, matrices, consumers, 1.004f);
			}
			if (v > 0.01f && g > 0.01f) {
				look.layer(Math.min(1.0f, 0.40f * v * g), 0.15f, 1.4f);
				itemPass(entity, stack, mode, leftHanded, matrices, consumers, 1.0f + Math.min(0.03f, 0.010f * th));
				look.layer(Math.min(1.0f, 0.22f * v * g), 0.10f, 1.2f);
				itemPass(entity, stack, mode, leftHanded, matrices, consumers, 1.0f + Math.min(0.06f, 0.022f * th));
			}
		} catch (Throwable ignored) {
			// Эффект не должен ронять игру
		} finally {
			busy = false;
		}
	}

	private void itemPass(LivingEntity entity, ItemStack stack, ModelTransformationMode mode, boolean leftHanded,
						  MatrixStack matrices, VertexConsumerProvider real, float scale) {
		RenderLayer target = RenderLayer.getEntityTranslucentCull(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
		VertexConsumerProvider tinted = layer -> new ShaderConsumer(
				isGlint(layer) ? null : real.getBuffer(target), look, false, 0.0f, 0.0f);
		matrices.push();
		// Растягиваем от центра предмета, а не от руки: ореол обливает предмет со всех сторон поровну
		float k = scale - 1.0f;
		matrices.translate(-k * cx, -k * cy, -k * cz);
		matrices.scale(scale, scale, scale);
		MinecraftClient.getInstance().getItemRenderer().renderItem(entity, stack, mode, leftHanded, matrices, tinted,
				entity.getWorld(), 15728880, OverlayTexture.DEFAULT_UV, 0);
		matrices.pop();
	}

	// ---------- Руки ----------

	/** Рисует слои поверх руки от первого лица. Вызывается из PlayerArmShaderMixin после обычной отрисовки. */
	public void renderArm(MatrixStack matrices, VertexConsumerProvider real, AbstractClientPlayerEntity player,
						  ModelPart arm, ModelPart sleeve, boolean rightArm) {
		if (busy || !isEnabled() || !onHands.getBool()) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (player != mc.player) return;
		float g = glow.getFloat();
		if (g < 0.01f) return;

		busy = true;
		ModelPart part = sleeve.visible ? sleeve : arm;
		float oldX = part.xScale;
		float oldZ = part.zScale;
		float oldPivot = part.pivotX;
		try {
			advance();
			Sprite white = mc.getSpriteAtlas(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE).apply(new Identifier("minecraft:block/white_concrete"));
			float u = white.getFrameU(8.0);
			float v = white.getFrameV(8.0);
			Vector3f anchor = new Vector3f(0.0f, 0.0f, 0.0f).mulPosition(matrices.peek().getPositionMatrix());
			look.prepare(anchor.x(), anchor.y(), anchor.z());
			RenderLayer target = RenderLayer.getEntityTranslucentCull(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
			boolean slim = "slim".equals(player.getModel());
			float centerPx = (rightArm ? -1.0f : 1.0f) * (slim ? 0.5f : 1.0f);
			float th = thick.getFloat();
			float vi = vis.getFloat();
			float sh = shimmer.getFloat();

			if (sh > 0.01f) {
				look.layer(Math.min(1.0f, (0.16f + 0.46f * sh) * g), 0.45f, 1.3f);
				armPass(matrices, real, target, part, centerPx, 1.012f, u, v);
			}
			if (vi > 0.01f) {
				look.layer(Math.min(1.0f, 0.40f * vi * g), 0.18f, 1.4f);
				armPass(matrices, real, target, part, centerPx, 1.0f + Math.min(0.08f, 0.03f * th), u, v);
				look.layer(Math.min(1.0f, 0.22f * vi * g), 0.12f, 1.2f);
				armPass(matrices, real, target, part, centerPx, 1.0f + Math.min(0.16f, 0.06f * th), u, v);
			}
		} catch (Throwable ignored) {
			// Эффект не должен ронять игру
		} finally {
			part.xScale = oldX;
			part.zScale = oldZ;
			part.pivotX = oldPivot;
			busy = false;
		}
	}

	private void armPass(MatrixStack matrices, VertexConsumerProvider real, RenderLayer target, ModelPart part,
						 float centerPx, float scale, float u, float v) {
		float oldX = part.xScale;
		float oldZ = part.zScale;
		float oldPivot = part.pivotX;
		// Расширяем руку вокруг её оси, а не вокруг плеча
		part.xScale = oldX * scale;
		part.zScale = oldZ * scale;
		part.pivotX = oldPivot + (1.0f - scale) * centerPx;
		VertexConsumer buffer = new ShaderConsumer(real.getBuffer(target), look, true, u, v);
		part.render(matrices, buffer, 15728880, OverlayTexture.DEFAULT_UV);
		part.xScale = oldX;
		part.zScale = oldZ;
		part.pivotX = oldPivot;
	}
}
