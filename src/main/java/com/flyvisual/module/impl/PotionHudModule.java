package com.flyvisual.module.impl;

import com.flyvisual.config.Theme;
import com.flyvisual.gui.HudEditorScreen;
import com.flyvisual.gui.UiShapes;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.HudModule;
import com.flyvisual.util.Bold;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.StatusEffectSpriteManager;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Эффекты зелий: аккуратные карточки с иконкой, уровнем, временем и тонкой полосой остатка.
 * Новые эффекты плавно выезжают, ушедшие растворяются, ряды перестраиваются без рывков,
 * в последние секунды время мягко пульсирует. Полезные эффекты в цвет темы, вредные красноватые.
 */
public class PotionHudModule extends HudModule {
	private static final int ROW_H = 20;
	private static final int GAP = 3;
	private static final int ICON = 14;
	private static final int BAD = 0xFFE5534B;

	private final DoubleSetting showTimer;
	private final DoubleSetting showNames;
	private final DoubleSetting showBar;
	private final DoubleSetting animate;

	private static final class Entry {
		StatusEffect type;
		int amp;
		int dur;
		int maxDur = 1;
		boolean infinite;
		boolean alive;
		float vis;
		float row = -1f;
		String name = "";
		int timeSec = -2;
		boolean timeShown;
		String timeStr = "";
		int lvl = -1;
		String title = "";
		boolean titleNames;
	}

	private final Map<StatusEffect, Entry> entries = new LinkedHashMap<>();
	private long lastNs;

	public PotionHudModule() {
		super("Potion Status", "Active potion effects", 4, 204);
		showTimer = addToggle("Show timer", true);
		showNames = addToggle("Show names", true);
		showBar = addToggle("Timer bar", true);
		animate = addToggle("Animate effects", true);
		accentBar = addToggle("Accent bar", true);
	}

	private static String roman(int n) {
		String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
		return n >= 1 && n < r.length ? r[n] : String.valueOf(n);
	}

	@Override
	public void render(DrawContext ctx, float tickDelta) {
		MinecraftClient mc = mc();
		if (mc.player == null) return;
		TextRenderer tr = mc.textRenderer;
		StatusEffectSpriteManager sprites = mc.getStatusEffectSpriteManager();
		long now = System.nanoTime();
		float dt = lastNs == 0 ? 0.016f : Math.min(0.1f, (now - lastNs) / 1.0e9f);
		lastNs = now;
		boolean anim = animate.getBool();

		// синхронизация с реальными эффектами
		for (Entry e : entries.values()) e.alive = false;
		for (StatusEffectInstance inst : mc.player.getStatusEffects()) {
			StatusEffect type = inst.getEffectType();
			Entry e = entries.get(type);
			if (e == null) {
				e = new Entry();
				e.type = type;
				entries.put(type, e);
				if (!anim) e.vis = 1f;
			}
			e.alive = true;
			e.amp = inst.getAmplifier();
			e.infinite = inst.isInfinite();
			int d = inst.getDuration();
			if (d > e.dur || e.maxDur < d) e.maxDur = Math.max(d, 1);
			e.dur = d;
			if (e.name.isEmpty()) e.name = type.getName().getString();
		}
		for (Iterator<Entry> it = entries.values().iterator(); it.hasNext(); ) {
			Entry e = it.next();
			float k = anim ? dt * 6f : 1f;
			e.vis = e.alive ? Math.min(1f, e.vis + k) : Math.max(0f, e.vis - k);
			if (!e.alive && e.vis <= 0.01f) it.remove();
		}

		boolean sample = false;
		List<Entry> list = new ArrayList<>(entries.values());
		if (list.isEmpty() && mc.currentScreen instanceof HudEditorScreen) {
			sample = true;
		}

		// безопасная позиция
		int sw = mc.getWindow().getScaledWidth();
		int sh = mc.getWindow().getScaledHeight();
		if (x < 0 || x > sw - 20) x = Math.max(0, Math.min(sw - 20, x));
		if (y < 0 || y > sh - 20) y = Math.max(0, Math.min(sh - 20, y));

		int maxW = 60;
		int rows = 0;
		float flow = (float) (now / 1.0e9);
		int accent = Theme.accent() | 0xFF000000;
		for (int idx = 0; idx < list.size(); idx++) {
			Entry e = list.get(idx);
			float target = idx;
			e.row = e.row < 0f || !anim ? target : e.row + (target - e.row) * Math.min(1f, dt * 10f);
			float v = e.vis * e.vis * (3f - 2f * e.vis);

			boolean names = showNames.getBool();
			if (e.lvl != e.amp || e.titleNames != names) {
				String level = e.amp > 0 ? roman(e.amp + 1) : "";
				e.title = names ? e.name + (level.isEmpty() ? "" : " " + level) : level;
				e.lvl = e.amp;
				e.titleNames = names;
			}
			String title = e.title;
			String time = "";
			if (showTimer.getBool()) {
				if (e.infinite) {
					time = "∞";
				} else {
					int seconds = Math.max(0, e.dur / 20);
					if (seconds != e.timeSec || !e.timeShown) {
						e.timeStr = seconds >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
								: String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
						e.timeSec = seconds;
						e.timeShown = true;
					}
					time = e.timeStr;
				}
			}
			int titleW = title.isEmpty() ? 0 : Bold.width(tr, title);
			int timeW = time.isEmpty() ? 0 : Bold.width(tr, time);
			int w = 6 + ICON + 6 + titleW + (titleW > 0 && timeW > 0 ? 10 : 0) + timeW + 8;
			w = Math.max(w, 52);
			int ry = y + Math.round(e.row * (ROW_H + GAP));
			int rx = x + (anim ? Math.round((1f - v) * -14f) : 0);
			boolean good = e.type.isBeneficial();
			int tint = good ? accent : BAD;
			boolean low = !e.infinite && e.dur < 200 && e.alive;
			float pulse = low ? 0.5f + 0.5f * (float) Math.sin(flow * 6.0) : 0f;

			int base = (bg() & 0xFF000000) | 0x0C0F15;
			if ((base >>> 24) == 0) base = 0x660C0F15;
			UiShapes.roundRect(ctx, rx, ry, w, ROW_H, 5, UiShapes.mulA(base, v));
			if (low) UiShapes.roundRect(ctx, rx, ry, w, ROW_H, 5, UiShapes.mulA(0xFFFF8A1F, (0.08f + 0.14f * pulse) * v));
			if (showAccentBar()) {
				UiShapes.roundRect(ctx, rx + 1, ry + 4, 2, ROW_H - 8, 1, UiShapes.mulA(tint, v));
			}
			// подложка иконки
			UiShapes.roundRect(ctx, rx + 5, ry + (ROW_H - ICON - 2) / 2, ICON + 2, ICON + 2, 4, UiShapes.mulA(tint, 0.20f * v));
			Sprite sprite = sprites.getSprite(e.type);
			ctx.setShaderColor(1f, 1f, 1f, v);
			ctx.drawSprite(rx + 6, ry + (ROW_H - ICON) / 2, 0, ICON, ICON, sprite);
			ctx.setShaderColor(1f, 1f, 1f, 1f);

			int textY = ry + (showBar.getBool() ? 5 : (ROW_H - 8) / 2);
			int tx = rx + 6 + ICON + 6;
			if (!title.isEmpty()) {
				Bold.draw(ctx, tr, title, tx, textY, UiShapes.mulA(Theme.TEXT | 0xFF000000, v));
			}
			if (!time.isEmpty()) {
				int col = low ? UiShapes.lerp(0xFFFFAA00, 0xFFFFE0A0, pulse) : 0xFFB8BEC8;
				Bold.draw(ctx, tr, time, rx + w - 8 - timeW, textY, UiShapes.mulA(col | 0xFF000000, v));
			}
			if (showBar.getBool()) {
				int bx = rx + 6;
				int bw = w - 12;
				int by = ry + ROW_H - 5;
				UiShapes.roundRect(ctx, bx, by, bw, 2, 1, UiShapes.mulA(0xFF000000, 0.45f * v));
				float frac = e.infinite ? 1f : Math.max(0f, Math.min(1f, e.dur / (float) e.maxDur));
				int fw = Math.max(1, Math.round(bw * frac));
				int bc = low ? UiShapes.lerp(0xFFFF8A1F, 0xFFFFC066, pulse) : tint;
				UiShapes.roundRect(ctx, bx, by, fw, 2, 1, UiShapes.mulA(bc | 0xFF000000, v));
				if (e.infinite) {
					// бегущий блик на бесконечном эффекте
					float s = (flow * 0.6f) % 1f;
					int gx = bx + Math.round((bw - 10) * s);
					ctx.fill(gx, by, gx + 10, by + 2, UiShapes.mulA(0xFFFFFFFF, 0.35f * v));
				}
			}
			maxW = Math.max(maxW, w);
			rows = Math.max(rows, idx + 1);
		}

		if (sample) {
			String t = "Эффекты зелий";
			int w = Math.max(80, Bold.width(tr, t) + 16);
			int base = (bg() & 0xFF000000) | 0x0C0F15;
			if ((base >>> 24) == 0) base = 0x660C0F15;
			UiShapes.roundRect(ctx, x, y, w, ROW_H, 5, base);
			if (showAccentBar()) UiShapes.roundRect(ctx, x + 1, y + 4, 2, ROW_H - 8, 1, accent);
			Bold.draw(ctx, tr, t, x + 8, y + (ROW_H - 8) / 2, Theme.TEXT_DIM);
			maxW = w;
			rows = 1;
		}

		boxW = maxW;
		boxH = rows == 0 ? ROW_H : rows * (ROW_H + GAP) - GAP;
	}
}
