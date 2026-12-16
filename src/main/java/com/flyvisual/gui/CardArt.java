package com.flyvisual.gui;

import com.flyvisual.module.impl.TargetHudStyles;
import com.flyvisual.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.util.Identifier;

/**
 * Превью внутри карточек. Всё рисуется обычными 2D-примитивами (дёшево, без нагрузки на FPS),
 * персонаж собирается из настоящего скина игрока. Время t идёт только пока курсор на карточке,
 * поэтому при уходе курсора картинка замирает в последнем положении.
 */
final class CardArt {
	private CardArt() {
	}

	enum Kind {
		HUD, WINGS, HAT, MASK, BACKPACK, PET, CROSSHAIR, TRAIL, JUMP, KILL, ESP, AURA, DAMAGE, SKY, CURSOR, SWING, STYLE, GLINT, SKIN3D
	}

	/** Какие настройки показываются карточками. null = обычная строка. */
	static Kind of(String module, String setting) {
		switch (module + "." + setting) {
			case "TargetHUD.HUD style": return Kind.HUD;
			case "Wings.Wings": return Kind.WINGS;
			case "Hat.Hat": return Kind.HAT;
			case "Mask.Mask": return Kind.MASK;
			case "Backpack.Backpack": return Kind.BACKPACK;
			case "Pet.Pet": return Kind.PET;
			case "Crosshair.Style": return Kind.CROSSHAIR;
			case "Trail.Style": return Kind.TRAIL;
			case "Jump Effect.Effect style": return Kind.JUMP;
			case "Kill Effect.Effect": return Kind.KILL;
			case "TargetESP.Style": return Kind.ESP;
			case "Aura.Pattern": return Kind.AURA;
			case "Damage Particles.Type": return Kind.DAMAGE;
			case "Sky.Sky mode": return Kind.SKY;
			case "Enchant Glint.Glint color": return Kind.GLINT;
			case "Cosmetic Style.Cosmetic style": return Kind.STYLE;
			case "Custom Skin.3D-персонаж": return Kind.SKIN3D;
			case "Menu Cursor.Cursor style": return Kind.CURSOR;
			case "Swing Animation.Swing style": return Kind.SWING;
			default: return null;
		}
	}

	static boolean has(String module, String setting) {
		return of(module, setting) != null;
	}

	private static int hueOf(String name, int idx) {
		int h = name == null ? idx : name.hashCode();
		return Math.floorMod(h * 37 + idx * 53, 360);
	}

	private static int col(float hue, float s, float v, float a) {
		return (Math.max(0, Math.min(255, (int) (a * 255))) << 24) | ColorUtil.hsv(hue, s, v);
	}

	private static void dot(DrawContext c, float x, float y, int sz, int argb) {
		int ix = Math.round(x);
		int iy = Math.round(y);
		c.fill(ix - sz / 2, iy - sz / 2, ix - sz / 2 + sz, iy - sz / 2 + sz, argb);
	}

	private static void line(DrawContext c, float x0, float y0, float x1, float y1, int sz, int argb) {
		float d = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
		int n = Math.max(1, (int) d);
		for (int i = 0; i <= n; i++) {
			float k = i / (float) n;
			dot(c, x0 + (x1 - x0) * k, y0 + (y1 - y0) * k, sz, argb);
		}
	}

	private static Identifier skin() {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player != null) return mc.player.getSkinTexture();
		return DefaultSkinHelper.getTexture();
	}

	/** Кукла из скина игрока (вид спереди). u = пикселей экрана на пиксель скина. Возвращает верх головы. */
	private static void doll(DrawContext c, int cx, int top, int u, float sway) {
		Identifier sk = skin();
		int sx = Math.round(sway);
		c.drawTexture(sk, cx - 2 * u + sx, top + 8 * u, 4 * u, 12 * u, 4.0f, 20.0f, 4, 12, 64, 64);
		c.drawTexture(sk, cx + sx, top + 8 * u, 4 * u, 12 * u, 20.0f, 52.0f, 4, 12, 64, 64);
		c.drawTexture(sk, cx - 4 * u + sx, top + 8 * u, 8 * u, 12 * u, 20.0f, 20.0f, 8, 12, 64, 64);
		c.drawTexture(sk, cx - 8 * u + sx, top + 8 * u, 4 * u, 12 * u, 44.0f, 20.0f, 4, 12, 64, 64);
		c.drawTexture(sk, cx + 4 * u + sx, top + 8 * u, 4 * u, 12 * u, 36.0f, 52.0f, 4, 12, 64, 64);
		c.drawTexture(sk, cx - 4 * u + sx, top, 8 * u, 8 * u, 8.0f, 8.0f, 8, 8, 64, 64);
		c.drawTexture(sk, cx - 4 * u + sx, top, 8 * u, 8 * u, 40.0f, 8.0f, 8, 8, 64, 64);
	}

	/** Рисует превью варианта idx внутри квадрата (x, y, s). t — время анимации в секундах. */
	static void draw(DrawContext c, TextRenderer tr, Kind kind, String name, int idx, int x, int y, int s, float t, float a) {
		int cx = x + s / 2;
		float hue = hueOf(name, idx);
		int u = Math.max(1, s / 44);
		switch (kind) {
			case HUD -> {
				doll(c, x + s / 2, y + 4, 1, (float) Math.sin(t * 3) * 1.5f);
				com.flyvisual.module.impl.TargetHudModule.drawPreview(c, tr, idx, x + (s - TargetHudStyles.width(idx)) / 2, y + 40, 0.6f + 0.35f * (float) Math.sin(t * 2.0f));
			}
			case WINGS, HAT, MASK, BACKPACK, PET, ESP, SKIN3D -> CardScene3d.draw(c, kind, idx, x, y, s, innerH(kind, s), t);
			case STYLE -> {
				// Один и тот же герой в трёх стилях: Voxel (кубики), HD (гладкая модель), Shader (HD плюс живой свет и свечение)
				Boolean oldF = com.flyvisual.util.CosmeticStyle.force;
				Boolean oldS = com.flyvisual.util.CosmeticStyle.forceShader;
				com.flyvisual.util.CosmeticStyle.force = idx >= 1;
				com.flyvisual.util.CosmeticStyle.forceShader = idx >= 2;
				try {
					CardScene3d.draw(c, Kind.SKIN3D, 0, x, y, s, innerH(kind, s), t);
				} finally {
					com.flyvisual.util.CosmeticStyle.force = oldF;
					com.flyvisual.util.CosmeticStyle.forceShader = oldS;
				}
			}
			case CROSSHAIR -> {
				int cc = col(hue, 0.0f, 1.0f, a);
				switch (idx) {
					case 0 -> { c.fill(cx - 1, cy(y, s) - 7, cx + 1, cy(y, s) + 7, cc); c.fill(cx - 7, cy(y, s) - 1, cx + 7, cy(y, s) + 1, cc); }
					case 1 -> { line(c, cx - 7, cy(y, s) - 7, cx + 7, cy(y, s) + 7, 2, cc); line(c, cx - 7, cy(y, s) + 7, cx + 7, cy(y, s) - 7, 2, cc); }
					case 2 -> c.fill(cx - 2, cy(y, s) - 2, cx + 2, cy(y, s) + 2, cc);
					default -> { for (int i = 0; i < 24; i++) { double an = i / 24.0 * Math.PI * 2; dot(c, cx + (float) Math.cos(an) * 8, cy(y, s) + (float) Math.sin(an) * 8, 2, cc); } }
				}
			}
			case TRAIL -> {
				int n = 14;
				for (int i = 0; i < n; i++) {
					float k = i / (float) n;
					float px = x + 8 + (s - 16) * (1 - k) * 0.85f + (float) (Math.sin(t * 3) * 3);
					float py = cy(y, s) + (float) Math.sin(t * 4 - k * 5) * 10 * (idx == 4 ? 1.5f : 0.6f);
					int cc = col(hue + k * 60, 0.6f, 1.0f, a * (1 - k));
					int sz = 3 + (int) ((1 - k) * 3);
					switch (idx % 6) {
						case 1 -> c.fill(Math.round(px) - sz / 2, Math.round(py) - sz / 2, Math.round(px) + sz / 2 + 1, Math.round(py) + sz / 2 + 1, cc);
						case 2 -> { dot(c, px, py, 1, cc); line(c, px - sz / 2f, py, px + sz / 2f, py, 1, cc); line(c, px, py - sz / 2f, px, py + sz / 2f, 1, cc); }
						case 3 -> line(c, px, py - sz, px + 1, py + sz, 1, cc);
						case 5 -> { for (int q = 0; q < 8; q++) { double an = q / 8.0 * Math.PI * 2; dot(c, px + (float) Math.cos(an) * sz, py + (float) Math.sin(an) * sz / 2, 1, cc); } }
						default -> dot(c, px, py, sz, cc);
					}
				}
				dot(c, x + 8 + (s - 16) * 0.85f + (float) (Math.sin(t * 3) * 3), cy(y, s), 6, col(hue, 0.2f, 1.0f, a));
			}
			case JUMP -> {
				int gy = y + s - 20;
				float k = (t * 1.2f) % 1.0f;
				doll(c, cx, y + 6 + (int) (Math.abs(Math.sin(t * 2.4)) * 6), Math.max(1, u - 0), 0);
				int rings = idx % 4 == 1 ? 2 : 1;
				for (int r = 0; r < rings; r++) {
					float kk = (k + r * 0.3f) % 1.0f;
					int rw = (int) (6 + kk * (s * 0.8f));
					int cc = col(hue, 0.6f, 1.0f, a * (1 - kk));
					for (int q = 0; q < 28; q++) { double an = q / 28.0 * Math.PI * 2; dot(c, cx + (float) Math.cos(an) * rw / 2f, gy + (float) Math.sin(an) * rw / 6f, 2, cc); }
				}
				if (idx % 4 == 3) c.fill(cx - 2, gy - (int) (k * 40), cx + 2, gy, col(hue, 0.4f, 1.0f, a * (1 - k)));
			}
			case KILL -> {
				float k = (t * 0.9f) % 1.0f;
				int n = 14;
				for (int i = 0; i < n; i++) {
					double an = i / (double) n * Math.PI * 2 + idx;
					float r = k * s * 0.4f * (0.6f + (i % 3) * 0.25f);
					float py = cy(y, s) + (float) Math.sin(an) * r + k * k * 10;
					dot(c, cx + (float) Math.cos(an) * r, py, 3, col(hue + i * 4, 0.6f, 1.0f, a * (1 - k)));
				}
				dot(c, cx, cy(y, s), Math.max(1, (int) (8 * (1 - k))), col(hue, 0.1f, 1.0f, a));
			}
			case AURA -> {
				doll(c, cx, y + s / 2 - 14 * u, u, 0);
				for (int i = 0; i < 10; i++) {
					double an = t * 1.8 + i * Math.PI / 5;
					float py = y + s / 2 + (float) Math.sin(t * 2 + i) * 14 + (idx % 2) * 4 - 4;
					dot(c, cx + (float) Math.cos(an) * s * 0.36f, py, 3, col(hue + i * 10, 0.6f, 1.0f, a * 0.85f));
				}
			}
			case DAMAGE -> {
				float k = (t * 1.1f) % 1.0f;
				for (int i = 0; i < 9; i++) {
					double an = -Math.PI / 2 + (i - 4) * 0.28;
					float r = k * s * 0.4f;
					dot(c, cx + (float) Math.cos(an) * r, cy(y, s) + 8 + (float) Math.sin(an) * r + k * k * 14, 3, col(hue + i * 8, 0.7f, 1.0f, a * (1 - k)));
				}
				String dmg = "-" + (3 + idx % 5);
				c.drawText(tr, dmg, cx - tr.getWidth(dmg) / 2, cy(y, s) - 4 - (int) (k * 12), (Math.max(0, (int) (255 * (1 - k))) << 24) | 0xFF5555, false);
			}
			case SKY -> com.flyvisual.util.SkyEngine.preview(c, idx, x, y, s, t, a);
			case GLINT -> {
				int rgb = com.flyvisual.module.impl.EnchantGlintModule.previewRgb(idx, t);
				int al = Math.max(0, Math.min(255, Math.round(a * 255.0f)));
				int base = (al << 24) | rgb;
				int soft = (Math.round(al * 0.35f) << 24) | rgb;
				int pad = Math.max(10, s / 5);
				int x0 = x + pad;
				int x1 = x + s - pad;
				int y0 = y + pad - 2;
				int y1 = y + s - pad - 2;
				// Клинок на тёмной подложке, поверх него бежит цветной блик
				c.fill(x0 - 3, y0 - 3, x1 + 3, y1 + 3, (Math.round(al * 0.45f) << 24) | 0x0B0D12);
				line(c, x0 + 2, y1 - 2, x1 - 2, y0 + 2, 5, (al << 24) | 0x9AA4B8);
				line(c, x0 + 2, y1 - 2, x1 - 2, y0 + 2, 3, soft);
				float sh = (t * 0.8f) % 1.0f;
				for (int k = 0; k < 9; k++) {
					float f = ((k / 9.0f) + sh) % 1.0f;
					float px = x0 + 2 + (x1 - x0 - 4) * f;
					float py = y1 - 2 - (y1 - y0 - 4) * f;
					float fall = 1.0f - Math.abs(f - 0.5f) * 1.2f;
					int ga = Math.round(al * Math.max(0.15f, fall));
					dot(c, px, py, 3, (ga << 24) | rgb);
				}
				c.fill(x0, y1 + 6, x1, y1 + 9, base);
				c.fill(x0, y1 + 6, x0 + Math.round((x1 - x0) * (0.35f + 0.65f * (float) (0.5 + 0.5 * Math.sin(t * 2.2)))), y1 + 9, (al << 24) | 0xFFFFFF);
			}
			case CURSOR -> {
				float px = x + s * 0.3f + (float) Math.sin(t * 2.2) * s * 0.18f;
				float py = y + s * 0.3f + (float) Math.cos(t * 1.7) * s * 0.14f;
				int cc = col(hue, 0.4f, 1.0f, a);
				for (int i = 6; i >= 1; i--) dot(c, px - i * 2, py - i * 1.5f, 3, col(hue, 0.5f, 1.0f, a * 0.1f * (7 - i)));
				if (idx == 1) { for (int q = 0; q < 16; q++) { double an = q / 16.0 * Math.PI * 2; dot(c, px + (float) Math.cos(an) * 6, py + (float) Math.sin(an) * 6, 2, cc); } }
				else if (idx == 2) dot(c, px, py, 5, cc);
				else line(c, px, py, px + 7, py + 11, 2, cc);
			}
			case SWING -> {
				doll(c, cx - 8, y + s / 2 - 14 * u, u, 0);
				float k = (t * 1.3f) % 1.0f;
				float e = idx % 3 == 0 ? k : idx % 3 == 1 ? k * k : (float) Math.sin(k * Math.PI / 2);
				double an = -2.2 + e * 2.4;
				float px = cx + 4 * u;
				float py = y + s / 2 - 2 * u;
				line(c, px, py, px + (float) Math.cos(an) * s * 0.42f, py + (float) Math.sin(an) * s * 0.42f, 3, col(hue, 0.3f, 1.0f, a));
				for (int i = 1; i < 5; i++) {
					double a2 = an - i * 0.16;
					dot(c, px + (float) Math.cos(a2) * s * 0.42f, py + (float) Math.sin(a2) * s * 0.42f, 3, col(hue, 0.4f, 1.0f, a * (0.5f - i * 0.1f)));
				}
			}
		}
	}

	private static int cy(int y, int s) {
		return y + s / 2;
	}

	/** Высота области превью: у Target HUD она больше (панель вытянута), у остальных квадрат. */
	static int innerH(Kind kind, int w) {
		return kind == Kind.HUD ? 112 : w;
	}
}
