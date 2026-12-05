package com.flyvisual.gui;

import com.flyvisual.config.FlyConfig;
import com.flyvisual.config.Theme;
import com.flyvisual.fpsboost.HardwareInfo;
import com.flyvisual.hud.Notifications;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Lang;
import com.flyvisual.module.impl.WeatherModule;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.List;

/**
 * Окно «Настроить» для функции «Погода»: сверху настройки выбранной погоды и общие, внизу автонастройка
 * (слабый, средний, сильный и «Авто» по характеристикам ПК или телефона).
 */
public class WeatherSetupScreen extends Screen {
	private static final int PANEL_W = 380;
	private static final int PANEL_H = 280;
	private static final int FOOT_H = 62;
	private static final int HEAD_H = 26;
	private static final int PANEL_BG = 0xF0121820;
	private static final int PANEL_BORDER = 0xFF2A3342;
	private static final int ROW = 0xFF1B222D;
	private static final int ROW_HOVER = 0xFF232C3A;
	private static final int TRACK = 0xFF0E131A;
	private static final int TEXT = 0xFFEDEDF2;
	private static final int TEXT_DIM = 0xFF8C93A0;
	private static final int GREEN = 0xFF7FD88C;

	private static final String[] TIER_NAMES = {"Слабый", "Средний", "Сильный"};

	private final Screen parent;
	private final WeatherModule module;
	private List<Object> items;
	private int px;
	private int py;
	private int ph;
	private double scroll;
	private DoubleSetting dragging;
	private String status = "";
	private int activeTier = -1;

	public WeatherSetupScreen(Screen parent, WeatherModule module) {
		super(Text.literal("Погода"));
		this.parent = parent;
		this.module = module;
	}

	@Override
	protected void init() {
		items = module.setupItems();
		ph = Math.min(PANEL_H, Math.max(180, this.height - 8));
		px = (this.width - PANEL_W) / 2;
		py = Math.max(4, (this.height - ph) / 2);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void close() {
		FlyConfig.save();
		if (this.client != null) this.client.setScreen(parent);
	}

	private int listTop() {
		return py + HEAD_H + 4;
	}

	private int listBottom() {
		return py + ph - FOOT_H - 4;
	}

	private static int rowH(Object o) {
		if (o instanceof String) return 20;
		DoubleSetting s = (DoubleSetting) o;
		return s.isToggle() || s.isChoice() || s.isButton() ? 20 : 26;
	}

	private int totalH() {
		int h = 0;
		for (Object o : items) h += rowH(o);
		return h;
	}

	private double maxScroll() {
		return Math.max(0, totalH() - (listBottom() - listTop()));
	}

	private int footX(int i) {
		int bw = (PANEL_W - 20 - 3 * 6) / 4;
		return px + 10 + i * (bw + 6);
	}

	private int footW() {
		return (PANEL_W - 20 - 3 * 6) / 4;
	}

	private int footY() {
		return py + ph - FOOT_H + 22;
	}

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		ctx.fill(0, 0, this.width, this.height, 0x99000000);
		UiShapes.roundRect(ctx, px - 1, py - 1, PANEL_W + 2, ph + 2, 6, PANEL_BORDER);
		UiShapes.roundRect(ctx, px, py, PANEL_W, ph, 6, PANEL_BG);
		int accent = Theme.accent() | 0xFF000000;

		ctx.drawText(textRenderer, "Настройка погоды", px + 12, py + 9, TEXT, false);
		String closeL = "Закрыть";
		int cw = textRenderer.getWidth(closeL) + 14;
		int cx = px + PANEL_W - cw - 8;
		boolean ch = mx >= cx && mx < cx + cw && my >= py + 5 && my < py + 21;
		UiShapes.roundRect(ctx, cx, py + 5, cw, 16, 4, ch ? accent : ROW_HOVER);
		ctx.drawText(textRenderer, closeL, cx + 7, py + 9, ch ? 0xFF101010 : TEXT, false);

		int lt = listTop();
		int lb = listBottom();
		int vx = px + 10;
		int vw = PANEL_W - 20 - 8;
		ctx.enableScissor(vx, lt, vx + vw + 8, lb);
		int y = lt - (int) scroll;
		for (Object o : items) {
			int h = rowH(o);
			if (y + h >= lt && y <= lb) renderRow(ctx, o, vx, y, vw, h, mx, my, accent);
			y += h;
		}
		ctx.disableScissor();
		if (maxScroll() > 0) {
			int sx = vx + vw + 2;
			ctx.fill(sx, lt, sx + 5, lb, TRACK);
			int barH = Math.max(18, (int) ((lb - lt) * ((lb - lt) / (double) totalH())));
			int barY = lt + (int) ((lb - lt - barH) * (scroll / maxScroll()));
			UiShapes.roundRect(ctx, sx, barY, 5, barH, 2, accent);
		}

		// Нижний блок: автонастройка
		int fy = py + ph - FOOT_H;
		ctx.fill(px + 10, fy, px + PANEL_W - 10, fy + 1, 0x33FFFFFF);
		ctx.drawText(textRenderer, "АВТОНАСТРОЙКА", px + 12, fy + 7, TEXT_DIM, false);
		String info = "Подберёт частицы и эффекты под ваш ПК или телефон";
		ctx.drawText(textRenderer, info, px + PANEL_W - 12 - textRenderer.getWidth(info), fy + 7, TEXT_DIM, false);
		String[] labels = {"Слабый", "Средний", "Сильный", "Авто"};
		for (int i = 0; i < 4; i++) {
			int bx = footX(i);
			int by = footY();
			boolean hover = mx >= bx && mx < bx + footW() && my >= by && my < by + 18;
			boolean active = i == activeTier;
			int bg = i == 3 ? (hover ? accent : 0xFF2B3A52) : active ? GREEN : hover ? accent : ROW_HOVER;
			UiShapes.roundRect(ctx, bx, by, footW(), 18, 4, bg);
			boolean dark = (i != 3 && active) || hover;
			ctx.drawCenteredTextWithShadow(textRenderer, labels[i], bx + footW() / 2, by + 5, dark ? 0xFF101010 : TEXT);
		}
		String foot = status.isEmpty() ? "Esc — закрыть. Изменения сохраняются сразу." : status;
		ctx.drawText(textRenderer, foot, px + 12, py + ph - 14, status.isEmpty() ? TEXT_DIM : GREEN, false);
		super.render(ctx, mx, my, delta);
	}

	private void renderRow(DrawContext ctx, Object o, int x, int y, int w, int h, int mx, int my, int accent) {
		if (o instanceof String head) {
			ctx.drawText(textRenderer, head, x + 2, y + 9, TEXT_DIM, false);
			ctx.fill(x + 2, y + 18, x + w, y + 19, 0x33FFFFFF);
			return;
		}
		DoubleSetting s = (DoubleSetting) o;
		String label = Lang.setting(s.getName());
		boolean hover = mx >= x && mx < x + w && my >= y && my < y + h && my >= listTop() && my < listBottom();
		UiShapes.roundRect(ctx, x, y + 1, w, h - 2, 4, hover ? ROW_HOVER : ROW);
		if (s.isToggle()) {
			ctx.drawText(textRenderer, fit(label, w - 60), x + 8, y + 6, TEXT, false);
			boolean on = s.getBool();
			UiShapes.roundRect(ctx, x + w - 34, y + 5, 26, 10, 5, on ? accent : TRACK);
			int kx = on ? x + w - 18 : x + w - 32;
			UiShapes.roundRect(ctx, kx, y + 6, 8, 8, 4, 0xFFFFFFFF);
		} else if (s.isChoice()) {
			String val = s.format();
			ctx.drawText(textRenderer, fit(label, w - 24 - textRenderer.getWidth(val)), x + 8, y + 6, TEXT, false);
			ctx.drawText(textRenderer, val, x + w - 8 - textRenderer.getWidth(val), y + 6, accent, false);
		} else if (s.isButton()) {
			ctx.drawCenteredTextWithShadow(textRenderer, label, x + w / 2, y + 6, TEXT);
		} else {
			String val = s.format();
			ctx.drawText(textRenderer, fit(label, w - 24 - textRenderer.getWidth(val)), x + 8, y + 3, TEXT, false);
			ctx.drawText(textRenderer, val, x + w - 8 - textRenderer.getWidth(val), y + 3, TEXT_DIM, false);
			int tx0 = x + 8;
			int tx1 = x + w - 8;
			int cy = y + 18;
			double frac = (s.get() - s.getMin()) / (s.getMax() - s.getMin());
			int fx = tx0 + (int) Math.round(frac * (tx1 - tx0));
			UiShapes.roundRect(ctx, tx0, cy - 1, tx1 - tx0, 3, 1, TRACK);
			if (fx > tx0) UiShapes.roundRect(ctx, tx0, cy - 1, fx - tx0, 3, 1, accent);
			UiShapes.roundRect(ctx, fx - 3, cy - 3, 6, 7, 3, 0xFFFFFFFF);
		}
	}

	private String fit(String s, int width) {
		return textRenderer.getWidth(s) <= width ? s : textRenderer.trimToWidth(s, Math.max(0, width - 6)) + "…";
	}

	private void applyTier(int tier, boolean auto) {
		module.applyPerf(tier);
		activeTier = auto ? -1 : tier;
		if (auto) {
			HardwareInfo hw = HardwareInfo.get();
			status = "Авто: " + hw.gpuName + ", оценка " + hw.score + "/100, выбрано «" + TIER_NAMES[tier] + "»";
		} else {
			status = "Применено: «" + TIER_NAMES[tier] + "»";
		}
		try {
			Notifications.push("Погода: " + (auto ? "автонастройка, " : "") + TIER_NAMES[tier].toLowerCase(), true);
		} catch (Throwable ignored) {
		}
	}

	private DoubleSetting settingAt(double mx, double my) {
		int lt = listTop();
		int lb = listBottom();
		if (my < lt || my >= lb || mx < px + 10 || mx >= px + PANEL_W - 10) return null;
		int y = lt - (int) scroll;
		for (Object o : items) {
			int h = rowH(o);
			if (my >= y && my < y + h) return o instanceof DoubleSetting s ? s : null;
			y += h;
		}
		return null;
	}

	private void dragTo(DoubleSetting s, double mx) {
		double x0 = px + 18;
		double x1 = px + PANEL_W - 10 - 8 - 8;
		double t = Math.max(0.0, Math.min(1.0, (mx - x0) / (x1 - x0)));
		s.set(s.getMin() + t * (s.getMax() - s.getMin()));
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0) {
			String closeL = "Закрыть";
			int cw = textRenderer.getWidth(closeL) + 14;
			int cx = px + PANEL_W - cw - 8;
			if (mx >= cx && mx < cx + cw && my >= py + 5 && my < py + 21) {
				close();
				return true;
			}
			for (int i = 0; i < 4; i++) {
				int bx = footX(i);
				if (mx >= bx && mx < bx + footW() && my >= footY() && my < footY() + 18) {
					if (i == 3) applyTier(module.autoTier(), true);
					else applyTier(i, false);
					return true;
				}
			}
			DoubleSetting s = settingAt(mx, my);
			if (s != null) {
				if (s.isButton()) {
					s.press();
				} else if (s.isToggle()) {
					s.flip();
					FlyConfig.save();
				} else if (s.isChoice()) {
					int next = s.getInt() + 1;
					s.set(next > s.getMax() ? s.getMin() : next);
					FlyConfig.save();
				} else {
					dragging = s;
					dragTo(s, mx);
				}
				activeTier = -1;
				return true;
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (dragging != null) {
			dragTo(dragging, mx);
			return true;
		}
		return super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		if (dragging != null) {
			dragging = null;
			FlyConfig.save();
			return true;
		}
		return super.mouseReleased(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		scroll = Math.max(0, Math.min(maxScroll(), scroll - amount * 20.0));
		return true;
	}
}
