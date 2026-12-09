package com.flyvisual.gui.arcade;

import com.flyvisual.arcade.ArcadeStore;
import com.flyvisual.gui.MenuStyles;
import com.flyvisual.gui.UiShapes;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Общая основа экранов мини-игр: кнопки, зоны кликов, панель опыта, оформление цветами темы клиента. */
abstract class ArcadeBase extends Screen {
	protected final Screen parent;
	private final List<int[]> hits = new ArrayList<>();
	protected int mouseX, mouseY;
	private final long t0 = System.nanoTime();

	protected ArcadeBase(Screen parent, String title) {
		super(Text.literal(title));
		this.parent = parent;
	}

	protected float time() {
		return (System.nanoTime() - t0) / 1.0e9f;
	}

	protected static boolean in(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	/** Регистрирует зону клика и возвращает true, если курсор над ней. */
	protected boolean hit(int x, int y, int w, int h, int id) {
		hits.add(new int[]{x, y, w, h, id});
		return in(mouseX, mouseY, x, y, w, h);
	}

	protected void beginFrame(int mx, int my) {
		mouseX = mx;
		mouseY = my;
		hits.clear();
	}

	protected boolean btn(DrawContext c, int x, int y, int w, int h, String label, int id, boolean primary) {
		boolean hv = hit(x, y, w, h, id);
		int base = primary ? UiShapes.lerp(MenuStyles.tile(), MenuStyles.accent(), 0.35f) : MenuStyles.tile();
		int hover = primary ? UiShapes.lerp(MenuStyles.tileHover(), MenuStyles.accent(), 0.5f) : MenuStyles.tileHover();
		UiShapes.roundRect(c, x, y, w, h, 6, hv ? hover : base);
		int lw = textRenderer.getWidth(label);
		c.drawText(textRenderer, label, x + (w - lw) / 2, y + (h - 8) / 2, MenuStyles.text(), false);
		return hv;
	}

	protected void text(DrawContext c, String s, int x, int y, int color, float scale) {
		c.getMatrices().push();
		c.getMatrices().translate(x, y, 0);
		c.getMatrices().scale(scale, scale, 1.0f);
		c.drawText(textRenderer, s, 0, 0, color, false);
		c.getMatrices().pop();
	}

	protected void centerText(DrawContext c, String s, int cx, int y, int color, float scale) {
		int w = (int) (textRenderer.getWidth(s) * scale);
		text(c, s, cx - w / 2, y, color, scale);
	}

	protected void dim(DrawContext c) {
		c.fill(0, 0, width, height, 0xE0090B10);
	}

	protected void xpBadge(DrawContext c, int right, int y) {
		String s = ArcadeStore.xp() + " XP";
		int w = textRenderer.getWidth(s) + 20;
		UiShapes.roundRect(c, right - w, y, w, 18, 9, UiShapes.mulA(MenuStyles.accent(), 0.3f));
		c.drawText(textRenderer, s, right - w + 10, y + 5, 0xFFFFFFFF, false);
	}

	/** Карточка выбора (сложность и т.п.): выбранная подсвечивается цветом темы. */
	protected void choiceCard(DrawContext c, int x, int y, int w, int h, String title, String sub, boolean selected, int id) {
		boolean hv = hit(x, y, w, h, id);
		int acc = MenuStyles.accent();
		if (selected) UiShapes.roundRect(c, x - 2, y - 2, w + 4, h + 4, 8, UiShapes.mulA(acc, 0.55f));
		else if (hv) UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 7, UiShapes.mulA(acc, 0.22f));
		UiShapes.roundRect(c, x, y, w, h, 6, hv ? MenuStyles.tileHover() : MenuStyles.tile());
		centerText(c, title, x + w / 2, y + 6, selected ? 0xFFFFFFFF : MenuStyles.text(), 1.0f);
		if (sub != null) centerText(c, sub, x + w / 2, y + h - 14, MenuStyles.textDim(), 1.0f);
	}

	/** Переключатель-строка настроек. */
	protected void toggleRow(DrawContext c, int x, int y, int w, String label, boolean on, int id) {
		boolean hv = hit(x, y, w, 20, id);
		UiShapes.roundRect(c, x, y, w, 20, 6, hv ? MenuStyles.tileHover() : MenuStyles.tile());
		c.drawText(textRenderer, label, x + 8, y + 6, MenuStyles.text(), false);
		int sw = 28;
		UiShapes.roundRect(c, x + w - sw - 8, y + 4, sw, 12, 6, on ? MenuStyles.accent() : MenuStyles.off());
		int kx = on ? x + w - 8 - 12 : x + w - sw - 8;
		UiShapes.roundRect(c, kx + 1, y + 5, 10, 10, 5, 0xFFFFFFFF);
	}

	protected abstract void onHit(int id);

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0) {
			for (int i = hits.size() - 1; i >= 0; i--) {
				int[] h = hits.get(i);
				if (in((int) mx, (int) my, h[0], h[1], h[2], h[3])) {
					onHit(h[4]);
					return true;
				}
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public void close() {
		MinecraftClient.getInstance().setScreen(parent);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	protected static float smooth(float v) {
		v = Math.max(0f, Math.min(1f, v));
		return v * v * (3f - 2f * v);
	}
}
