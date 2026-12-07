package com.flyvisual.gui;

import com.flyvisual.config.FlyConfig;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Lang;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * Единое окно выбора карточками: квадратные карточки одного размера, наверху название, внутри превью.
 * Наведи курсор — превью оживает, убери — замирает. Клик выбирает вариант (края карточки подсвечиваются цветом темы).
 */
public class CardPickerScreen extends Screen {
	private int cw = 96;
	private int ch = 96;
	private static final int GAP = 8;
	private static final int HEAD = 30;

	private final Screen parent;
	private final DoubleSetting setting;
	private final CardArt.Kind kind;
	private final String[] labels;
	private final float[] animT;
	private final float[] hov;
	private final float[] sel;
	private int px, py, pw, ph, cols;
	private double scroll;
	private long last = System.nanoTime();

	public CardPickerScreen(Screen parent, String module, DoubleSetting setting) {
		super(Text.literal(Lang.setting(setting.getName())));
		this.parent = parent;
		this.setting = setting;
		this.kind = CardArt.of(module, setting.getName());
		this.labels = setting.getLabels();
		if (kind == CardArt.Kind.HUD) {
			cw = 176;
		}
		ch = 17 + CardArt.innerH(kind, cw - 8) + 4 + (kind == CardArt.Kind.HUD ? 0 : 4);
		this.animT = new float[labels.length];
		this.hov = new float[labels.length];
		this.sel = new float[labels.length];
		for (int i = 0; i < labels.length; i++) sel[i] = i == setting.getInt() ? 1.0f : 0.0f;
	}

	@Override
	protected void init() {
		cols = Math.max(1, Math.min(6, (this.width - 60 + GAP) / (cw + GAP)));
		cols = Math.min(cols, labels.length);
		pw = cols * (cw + GAP) - GAP + 24;
		ph = Math.min(this.height - 16, HEAD + 14 + ((labels.length + cols - 1) / cols) * (ch + GAP) + 6);
		px = (this.width - pw) / 2;
		py = (this.height - ph) / 2;
	}

	private int gridTop() {
		return py + HEAD;
	}

	private int gridBottom() {
		return py + ph - 8;
	}

	private int cardX(int i) {
		return px + 12 + (i % cols) * (cw + GAP);
	}

	private int cardY(int i) {
		return gridTop() + 4 + (i / cols) * (ch + GAP) - (int) scroll;
	}

	private double maxScroll() {
		int rows = (labels.length + cols - 1) / cols;
		return Math.max(0, rows * (ch + GAP) + 4 - (gridBottom() - gridTop()));
	}

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		long now = System.nanoTime();
		float dt = Math.min(0.05f, (now - last) / 1.0e9f);
		last = now;
		ctx.fill(0, 0, this.width, this.height, 0xB0080A10);
		UiShapes.roundRect(ctx, px - 1, py - 1, pw + 2, ph + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.35f));
		UiShapes.roundRect(ctx, px, py, pw, ph, 8, MenuStyles.panel());
		ctx.drawText(textRenderer, getTitle().getString(), px + 12, py + 10, MenuStyles.text(), false);
		String back = "Назад";
		int bw = textRenderer.getWidth(back) + 16;
		boolean bh = mx >= px + pw - bw - 8 && mx < px + pw - 8 && my >= py + 5 && my < py + 23;
		UiShapes.roundRect(ctx, px + pw - bw - 8, py + 5, bw, 18, 6, bh ? MenuStyles.tileHover() : MenuStyles.tile());
		ctx.drawText(textRenderer, back, px + pw - bw, py + 10, MenuStyles.text(), false);

		ctx.enableScissor(px, gridTop(), px + pw, gridBottom());
		for (int i = 0; i < labels.length; i++) {
			int x = cardX(i);
			int y = cardY(i);
			if (y + ch < gridTop() || y > gridBottom()) continue;
			boolean h = mx >= x && mx < x + cw && my >= y && my < y + ch && my >= gridTop() && my < gridBottom();
			hov[i] += ((h ? 1.0f : 0.0f) - hov[i]) * Math.min(1.0f, dt * 14.0f);
			sel[i] += ((i == setting.getInt() ? 1.0f : 0.0f) - sel[i]) * Math.min(1.0f, dt * 12.0f);
			if (h) animT[i] += dt;
			card(ctx, i, x, y, h);
		}
		ctx.disableScissor();
	}

	private void card(DrawContext ctx, int i, int x, int y, boolean h) {
		int acc = MenuStyles.accent();
		float sl = sel[i];
		float hv = hov[i];
		// Края: цвет темы, мягко, без кислотной яркости
		if (sl > 0.02f) UiShapes.roundRect(ctx, x - 2, y - 2, cw + 4, ch + 4, 9, UiShapes.mulA(acc, 0.55f * sl));
		else if (hv > 0.02f) UiShapes.roundRect(ctx, x - 1, y - 1, cw + 2, ch + 2, 8, UiShapes.mulA(acc, 0.22f * hv));
		UiShapes.roundRect(ctx, x, y, cw, ch, 7, UiShapes.lerp(MenuStyles.tile(), MenuStyles.tileHover(), hv));
		String name = Lang.setting(labels[i]);
		if (textRenderer.getWidth(name) > cw - 8) name = textRenderer.trimToWidth(name, cw - 14) + "…";
		ctx.drawText(textRenderer, name, x + (cw - textRenderer.getWidth(name)) / 2, y + 5, i == setting.getInt() ? 0xFFFFFFFF : MenuStyles.text(), false);
		int ix = x + 4;
		int iy = y + 17;
		int iw = cw - 8;
		int ih = ch - 21;
		UiShapes.roundRect(ctx, ix, iy, iw, ih, 5, 0x66000000);
		ctx.enableScissor(ix, Math.max(iy, gridTop()), ix + iw, Math.min(iy + ih, gridBottom()));
		CardArt.draw(ctx, textRenderer, kind, labels[i], i, ix, iy, iw, animT[i], 1.0f);
		ctx.disableScissor();
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		String back = "Назад";
		int bw = textRenderer.getWidth(back) + 16;
		if (mx >= px + pw - bw - 8 && mx < px + pw - 8 && my >= py + 5 && my < py + 23) {
			close();
			return true;
		}
		if (button == 0 && my >= gridTop() && my < gridBottom()) {
			for (int i = 0; i < labels.length; i++) {
				int x = cardX(i);
				int y = cardY(i);
				if (mx >= x && mx < x + cw && my >= y && my < y + ch) {
					setting.set(i);
					FlyConfig.save();
					return true;
				}
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		scroll = Math.max(0, Math.min(maxScroll(), scroll - amount * 24));
		return true;
	}

	@Override
	public void close() {
		MinecraftClient.getInstance().setScreen(parent);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
