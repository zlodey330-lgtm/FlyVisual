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
		HUD, WINGS, HAT, MASK, BACKPACK, PET, CROSSHAIR, TRAIL, JUMP, KILL, ESP, AURA, DAMAGE, SKY, CURSOR, SWING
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
			case "Sky.Sky style": return Kind.SKY;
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
			case HUD -> hud(c, tr, idx, x, y, s, t, a);
			case WINGS -> {
				int top = y + s / 2 - 12 * u;
				float flap = (float) Math.sin(t * 6.0f) * 0.45f;
				for (int side = -1; side <= 1; side += 2) {
					for (int f = 0; f < 5; f++) {
						float ang = (float) Math.toRadians(-100 + f * 22) + flap * (0.4f + f * 0.15f);
						float len = (9 + (f == 1 || f == 2 ? 6 : 3 + f)) * u;
						float x0 = cx + side * 3 * u;
						float y0 = top + 10 * u;
						float x1 = x0 + side * (float) Math.cos(ang) * -len * -1;
						float y1 = y0 + (float) Math.sin(ang) * len * 1.2f;
						line(c, x0, y0, x1, y1, Math.max(2, u + 1), col(hue + f * 6, 0.55f, 1.0f - f * 0.05f, a));
					}
				}
				doll(c, cx, top, u, 0);
			}
			case HAT -> {
				int top = y + s / 2 - 10 * u;
				float wob = (float) Math.sin(t * 5.0f) * 1.2f;
				doll(c, cx, top + 6 * u, u, wob);
				int hc = col(hue, 0.6f, 0.9f, a);
				int hd = col(hue, 0.7f, 0.6f, a);
				int hx = Math.round(cx + wob);
				int hy = top + 6 * u;
				switch (idx % 5) {
					case 0 -> { c.fill(hx - 4 * u, hy - 5 * u, hx + 4 * u, hy, hc); c.fill(hx - 6 * u, hy - u, hx + 6 * u, hy + u / 2 + 1, hd); }
					case 1 -> { for (int i = 0; i < 4; i++) c.fill(hx - 4 * u + i * 2 * u, hy - (i % 2 == 0 ? 5 : 3) * u, hx - 2 * u + i * 2 * u, hy, hc); }
					case 2 -> { c.fill(hx - 3 * u, hy - 3 * u, hx + 3 * u, hy, hc); c.fill(hx - 7 * u, hy - u, hx + 7 * u, hy + 1, hd); }
					case 3 -> { for (int i = 0; i < 7; i++) c.fill(hx - (7 - i) * u / 2 - u, hy - i * u, hx + (7 - i) * u / 2 + u, hy - i * u + u, i % 2 == 0 ? hc : hd); }
					default -> { c.fill(hx - 5 * u, hy - 4 * u, hx - 3 * u, hy, hc); c.fill(hx + 3 * u, hy - 4 * u, hx + 5 * u, hy, hc); c.fill(hx - 4 * u, hy - u, hx + 4 * u, hy + 1, hd); }
				}
			}
			case MASK -> {
				int top = y + s / 2 - 14 * u;
				float wob = (float) Math.sin(t * 4.0f) * 1.2f;
				doll(c, cx, top, u, wob);
				int hx = Math.round(cx + wob);
				int mc = col(hue, 0.45f, 0.95f, a);
				int dk = col(hue, 0.6f, 0.25f, a);
				switch (idx % 3) {
					case 0 -> { c.fill(hx - 4 * u, top + 3 * u, hx + 4 * u, top + 5 * u, dk); c.fill(hx - 3 * u, top + 3 * u + 1, hx + 3 * u, top + 4 * u, mc); }
					case 1 -> { c.fill(hx - 4 * u, top + 4 * u, hx + 4 * u, top + 8 * u, mc); c.fill(hx - 2 * u, top + 6 * u, hx - u, top + 7 * u, dk); c.fill(hx + u, top + 6 * u, hx + 2 * u, top + 7 * u, dk); }
					default -> { c.fill(hx - 4 * u, top + 2 * u, hx + 4 * u, top + 8 * u, mc); c.fill(hx - 3 * u, top + 4 * u, hx - u, top + 5 * u, dk); c.fill(hx + u, top + 4 * u, hx + 3 * u, top + 5 * u, dk); }
				}
			}
			case BACKPACK -> {
				int top = y + s / 2 - 14 * u;
				float wob = (float) Math.sin(t * 5.0f) * u * 0.8f;
				int bx = cx + 4 * u;
				int bc = col(hue, 0.6f, 0.85f, a);
				c.fill(bx, Math.round(top + 9 * u + wob), bx + 6 * u, Math.round(top + 18 * u + wob), bc);
				c.fill(bx + u, Math.round(top + 11 * u + wob), bx + 5 * u, Math.round(top + 13 * u + wob), col(hue, 0.7f, 0.55f, a));
				doll(c, cx - u, top, u, 0);
			}
			case PET -> {
				int top = y + s / 2 - 14 * u;
				doll(c, cx - 7 * u, top, u, 0);
				float hop = Math.abs((float) Math.sin(t * 4.5f)) * 5 * u;
				int px = cx + 8 * u;
				int py = Math.round(y + s - 12 * u - hop);
				int pc = col(hue, 0.55f, 0.95f, a);
				c.fill(px - 4 * u, py - 4 * u, px + 4 * u, py + 3 * u, pc);
				c.fill(px - 2 * u, py - 2 * u, px - u, py - u, 0xFF101014);
				c.fill(px + u, py - 2 * u, px + 2 * u, py - u, 0xFF101014);
				c.fill(px - 3 * u, py + 3 * u, px + 3 * u, py + 3 * u + 1, 0x55000000);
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
			case ESP -> {
				doll(c, cx, y + s / 2 - 14 * u, u, 0);
				for (int i = 0; i < 4; i++) {
					double an = t * 2.5 + i * Math.PI / 2;
					float px = cx + (float) Math.cos(an) * s * 0.34f;
					float py = y + s / 2 + (float) Math.sin(an) * 6 - (idx % 2 == 0 ? 0 : 10);
					dot(c, px, py, 4, col(hue + i * 20, 0.6f, 1.0f, a));
				}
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
			case SKY -> {
				int h0 = Math.round(hue);
				c.fillGradient(x, y, x + s, y + s, col(h0, 0.55f, 0.95f, a), col(h0 + 50, 0.5f, 0.55f, a));
				for (int i = 0; i < 6; i++) {
					float px = x + ((i * 37 + t * 8) % s);
					dot(c, px, y + 8 + (i * 13) % (s / 2), 2, col(0, 0, 1, a * 0.7f));
				}
				c.fill(x, y + s - 14, x + s, y + s, col(120, 0.5f, 0.3f, a));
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

	private static void hud(DrawContext c, TextRenderer tr, int idx, int x, int y, int s, float t, float a) {
		MinecraftClient mc = MinecraftClient.getInstance();
		TargetHudStyles.Data d = new TargetHudStyles.Data();
		d.name = mc.player != null ? mc.player.getName().getString() : "Player";
		d.frac = 0.6f + 0.35f * (float) Math.sin(t * 2.0f);
		d.trail = Math.min(1.0f, d.frac + 0.08f);
		d.hp = d.frac * 20.0f;
		d.skin = skin();
		TargetHudStyles.Opts o = new TargetHudStyles.Opts();
		o.armor = false;
		float sc = Math.min(0.62f, (s - 8) / (float) TargetHudStyles.width(idx));
		doll(c, x + s / 2, y + 5, 1, (float) Math.sin(t * 3) * 1.5f);
		c.getMatrices().push();
		c.getMatrices().translate(x + (s - TargetHudStyles.width(idx) * sc) / 2f, y + s - 42 * sc - 6, 0);
		c.getMatrices().scale(sc, sc, 1.0f);
		TargetHudStyles.draw(c, tr, idx, 0, 0, a, d, o);
		c.getMatrices().pop();
	}
}
