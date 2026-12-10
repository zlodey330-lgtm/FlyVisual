package com.flyvisual.gui;

import com.flyvisual.module.impl.BackpackModule;
import com.flyvisual.module.impl.HatModule;
import com.flyvisual.module.impl.MaskModule;
import com.flyvisual.module.impl.TargetEspModule;
import com.flyvisual.module.impl.WingsModule;
import com.flyvisual.util.CosmeticAnchor;
import com.flyvisual.util.Draw3d;
import com.flyvisual.util.PetRenderer;
import com.flyvisual.util.VoxelHuman;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.ByteBuffer;

/**
 * Настоящие 3D-модели в карточках: те же крылья, шляпы, маски, рюкзаки и питомцы, что и в игре (одни и те же
 * классы и одни и те же привязки), на воксельном персонаже с твоим скином. Время t идёт только пока курсор на карточке.
 */
public final class CardScene3d {
	private static final Draw3d SOLID = new Draw3d(false);
	private static final Draw3d GLASS = new Draw3d(true);
	private static final Draw3d ADD = new Draw3d(true, true);
	private static VoxelHuman human;
	private static Identifier humanFor;

	private CardScene3d() {
	}

	private static float smooth(float v) {
		v = Math.max(0f, Math.min(1f, v));
		return v * v * (3f - 2f * v);
	}

	/** Читает скин с видеокарты в массив ARGB 64x64 (с запасом по размеру текстуры). */
	private static int[] readSkin(Identifier id) {
		int prev = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
		try {
			AbstractTexture tex = MinecraftClient.getInstance().getTextureManager().getTexture(id);
			RenderSystem.bindTexture(tex.getGlId());
			int w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
			int h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
			if (w < 64 || h < 32 || w > 4096 || h > 4096) return null;
			ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);
			GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
			int[] px = new int[64 * 64];
			for (int y = 0; y < 64; y++) {
				for (int x = 0; x < 64; x++) {
					int sx = x * w / 64;
					int sy = Math.min(h - 1, y * w / 64);
					int o = (sy * w + sx) * 4;
					int r = buf.get(o) & 0xFF;
					int g = buf.get(o + 1) & 0xFF;
					int b = buf.get(o + 2) & 0xFF;
					int a = buf.get(o + 3) & 0xFF;
					px[y * 64 + x] = (a << 24) | (r << 16) | (g << 8) | b;
				}
			}
			return px;
		} catch (Throwable t) {
			return null;
		} finally {
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, prev);
		}
	}

	private static VoxelHuman human() {
		MinecraftClient mc = MinecraftClient.getInstance();
		Identifier id = mc.player != null ? mc.player.getSkinTexture() : DefaultSkinHelper.getTexture();
		if (human != null && id.equals(humanFor)) return human;
		humanFor = id;
		int[] px = readSkin(id);
		if (px == null) {
			px = new int[64 * 64];
			java.util.Arrays.fill(px, 0xFF8C6A55);
		}
		human = new VoxelHuman(px);
		return human;
	}

	/** Рисует сцену в квадрате карточки. */
	static void draw(DrawContext ctx, CardArt.Kind kind, int idx, int x, int y, int w, int h, float t) {
		ctx.draw();
		MatrixStack ms = ctx.getMatrices();
		float side = Math.min(w, h);
		float scale;
		float yaw;
		float focus;
		boolean withHuman = kind != CardArt.Kind.PET;
		switch (kind) {
			case HAT, MASK -> {
				scale = side / 1.5f;
				yaw = 180.0f + 22.0f + 12.0f * (float) Math.sin(t * 1.3f);
				focus = 1.62f;
			}
			case ESP -> {
				scale = side / 3.1f;
				yaw = 180.0f;
				focus = 1.0f;
			}
			case PET -> {
				scale = side / 2.0f;
				yaw = 180.0f + 28.0f + t * 34.0f;
				focus = 0.55f;
			}
			default -> {
				scale = side / 2.35f;
				yaw = 28.0f + t * 48.0f;
				focus = 0.92f;
			}
		}
		ms.push();
		ms.translate(x + w / 2.0f, y + h / 2.0f, 150.0f);
		ms.scale(scale, -scale, -scale);
		ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
		ms.translate(0.0, -focus, 0.0);
		try {
			if (withHuman) {
				VoxelHuman hm = human();
				ms.push();
				ms.scale(CosmeticAnchor.U, CosmeticAnchor.U, CosmeticAnchor.U);
				hm.headYaw = 0.0f;
				hm.headPitch = 0.0f;
				hm.limbSpeed = 0.0f;
				hm.sneak = 0.0f;
				hm.draw(ms, SOLID, 1.0f);
				ms.pop();
				SOLID.flush();
			}
			float air = 0.4f + 0.6f * smooth(t * 1.6f);
			switch (kind) {
				case ESP -> TargetEspModule.preview(ms, idx, t);
				case WINGS -> WingsModule.previewDraw(ms, idx, t, air);
				case HAT -> HatModule.preview(ms, SOLID, idx);
				case MASK -> MaskModule.preview(ms, SOLID, idx, t);
				case BACKPACK -> BackpackModule.preview(ms, SOLID, idx, t);
				case PET -> {
					float hover = PetRenderer.hoverFor(idx);
					ms.push();
					ms.translate(0.0, PetRenderer.FLYING[Math.max(0, Math.min(PetRenderer.FLYING.length - 1, idx))] ? hover : 0.0, 0.0);
					PetRenderer.draw(idx, ms, SOLID, GLASS, 1.0f, t, t * 7.0f, t > 0.0f ? 0.7f : 0.0f, 0.0f, 0.0f);
					ms.pop();
					SOLID.flush();
					GLASS.flush();
				}
				default -> {
				}
			}
		} catch (Throwable e) {
			try {
				SOLID.flush();
				GLASS.flush();
			} catch (Throwable ignored) {
			}
		}
		ms.pop();
		// Сбрасываем глубину внутри карточки: следующие элементы интерфейса рисуются как обычно
		RenderSystem.clear(256, MinecraftClient.IS_SYSTEM_MAC);
	}

	/** Карточка магазина: kind 0 = эксклюзивная эмоция idx (0..2), kind 1 = предмет idx (0..5). t — время анимации. */
	public static void drawShop(DrawContext ctx, int kind, int idx, int x, int y, int w, int h, float t) {
		ctx.draw();
		MatrixStack ms = ctx.getMatrices();
		float side = Math.min(w, h);
		boolean head = kind == 1 && com.flyvisual.util.ExclusiveModels.isHead(idx);
		float scale = kind == 0 ? side / 2.7f : head ? side / 1.5f : side / 2.35f;
		float yaw = kind == 0 ? 180.0f + 50.0f + 18.0f * (float) Math.sin(t * 0.8f)
				: head ? 180.0f + 20.0f + 14.0f * (float) Math.sin(t * 1.3f) : 28.0f + t * 48.0f;
		float focus = kind == 0 ? 1.05f : head ? 1.62f : 0.92f;
		ms.push();
		ms.translate(x + w / 2.0f, y + h / 2.0f, 150.0f);
		ms.scale(scale, -scale, -scale);
		ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
		ms.translate(0.0, -focus, 0.0);
		try {
			VoxelHuman hm = human();
			hm.headYaw = 0.0f;
			hm.headPitch = 0.0f;
			hm.limbSpeed = 0.0f;
			hm.sneak = 0.0f;
			if (kind == 0) {
				int k = Math.max(0, Math.min(2, idx));
				float dur = com.flyvisual.util.EmotePoses.DURATION[k];
				float te = t % dur;
				float[] p = new float[18];
				com.flyvisual.util.EmotePoses.sample(k, te, p, new float[4]);
				ms.push();
				com.flyvisual.module.impl.EmoteModule.rootTransform(ms, k, te, 1.0f);
				ms.push();
				ms.scale(CosmeticAnchor.U, CosmeticAnchor.U, CosmeticAnchor.U);
				hm.custom = p;
				hm.draw(ms, SOLID, 1.0f);
				hm.custom = null;
				ms.pop();
				SOLID.flush();
				ms.pop();
				com.flyvisual.util.EmoteFx.draw(k, ms, ADD, SOLID, te, 1.0f, 0.0f);
				ADD.flush();
				SOLID.flush();
			} else {
				ms.push();
				ms.scale(CosmeticAnchor.U, CosmeticAnchor.U, CosmeticAnchor.U);
				hm.draw(ms, SOLID, 1.0f);
				ms.pop();
				SOLID.flush();
				com.flyvisual.arcade.ShopRender.item(ms, SOLID, Math.max(0, Math.min(5, idx)), false, 1.0f, -1, 0.0f, 0.0f);
				SOLID.flush();
			}
		} catch (Throwable e) {
			try {
				SOLID.flush();
				ADD.flush();
			} catch (Throwable ignored) {
			}
		}
		ms.pop();
		RenderSystem.clear(256, MinecraftClient.IS_SYSTEM_MAC);
	}
}
