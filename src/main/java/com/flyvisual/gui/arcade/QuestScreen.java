package com.flyvisual.gui.arcade;

import com.flyvisual.arcade.ArcadeStore;
import com.flyvisual.arcade.QuestStore;
import com.flyvisual.gui.MenuStyles;
import com.flyvisual.gui.UiShapes;
import com.flyvisual.util.ExclusiveModels;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Квесты: прогресс из мини-игр и убийств игроков, награды опытом и эксклюзивными предметами. Награда выдаётся один раз. */
public class QuestScreen extends ArcadeBase {
	private static final int ROW_H = 44;
	private float scroll;
	private float shown;
	private String message = "";
	private long messageAt;
	private final float[] hov = new float[QuestStore.ALL.length];
	private long last = System.nanoTime();
	private int areaTop, areaBottom;

	public QuestScreen(Screen parent) {
		super(parent, "Квесты");
	}

	private static String itemName(String id) {
		for (int i = 0; i < ExclusiveModels.IDS.length; i++) {
			if (ExclusiveModels.IDS[i].equals(id)) return ExclusiveModels.NAMES[i];
		}
		return id;
	}

	@Override
	public void render(DrawContext c, int mx, int my, float delta) {
		beginFrame(mx, my);
		long now = System.nanoTime();
		float dt = Math.min(0.05f, (now - last) / 1.0e9f);
		last = now;
		dim(c);
		int pw = Math.min(width - 20, 560), ph = Math.min(height - 20, 340);
		int px = (width - pw) / 2, py = (height - ph) / 2;
		UiShapes.roundRect(c, px - 1, py - 1, pw + 2, ph + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.3f));
		UiShapes.roundRect(c, px, py, pw, ph, 8, MenuStyles.panel());
		text(c, "Квесты", px + 14, py + 12, MenuStyles.text(), 1.6f);
		xpBadge(c, px + pw - 12, py + 12);
		c.drawText(textRenderer, "Убийства считаются только настоящих игроков; один и тот же ник повторно не засчитывается 30 минут.", px + 14, py + 36, MenuStyles.textDim(), false);

		areaTop = py + 50;
		areaBottom = py + ph - 34;
		int viewH = areaBottom - areaTop;
		int total = QuestStore.ALL.length * ROW_H;
		float maxScroll = Math.max(0, total - viewH);
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		shown += (scroll - shown) * Math.min(1f, dt * 14f);

		c.enableScissor(px + 8, areaTop, px + pw - 8, areaBottom);
		for (int i = 0; i < QuestStore.ALL.length; i++) {
			int y = areaTop + i * ROW_H - Math.round(shown);
			if (y + ROW_H < areaTop || y > areaBottom) continue;
			row(c, QuestStore.ALL[i], i, px + 14, y, pw - 28 - 6, ROW_H - 6, dt);
		}
		c.disableScissor();
		if (maxScroll > 0) {
			int bh = Math.max(16, (int) (viewH * (viewH / (float) total)));
			int by = areaTop + (int) ((viewH - bh) * (shown / maxScroll));
			UiShapes.roundRect(c, px + pw - 10, by, 3, bh, 1, UiShapes.mulA(MenuStyles.accent(), 0.7f));
		}
		btn(c, px + 14, py + ph - 28, 90, 20, "Назад", 100, false);
		if (!message.isEmpty() && System.currentTimeMillis() - messageAt < 4000L) {
			c.drawText(textRenderer, message, px + 116, py + ph - 22, 0xFFFFFFFF, false);
		}
	}

	private void row(DrawContext c, QuestStore.Quest q, int i, int x, int y, int w, int h, float dt) {
		boolean visible = y >= areaTop - 2 && y + h <= areaBottom + 2;
		boolean hv = in(mouseX, mouseY, x, y, w, h) && mouseY >= areaTop && mouseY < areaBottom;
		hov[i] += ((hv ? 1f : 0f) - hov[i]) * Math.min(1f, dt * 12f);
		boolean claimed = QuestStore.claimed(q);
		boolean ready = QuestStore.ready(q);
		int acc = MenuStyles.accent();
		if (ready) UiShapes.roundRect(c, x - 2, y - 2, w + 4, h + 4, 8, UiShapes.mulA(acc, 0.35f + 0.25f * (float) Math.sin(System.nanoTime() / 3.0e8)));
		UiShapes.roundRect(c, x, y, w, h, 6, UiShapes.lerp(MenuStyles.tile(), MenuStyles.tileHover(), hov[i]));
		c.drawText(textRenderer, q.title, x + 8, y + 5, claimed ? MenuStyles.textDim() : MenuStyles.text(), false);
		c.drawText(textRenderer, q.desc, x + 8, y + 16, MenuStyles.textDim(), false);
		int prog = QuestStore.progress(q);
		float k = prog / (float) q.target;
		int bw = w - 150, by = y + h - 9;
		UiShapes.roundRect(c, x + 8, by, bw, 5, 2, 0x55000000);
		if (k > 0.01f) UiShapes.roundRect(c, x + 8, by, Math.max(4, (int) (bw * Math.min(1f, k))), 5, 2, claimed ? MenuStyles.off() : acc);
		String pt = prog + " / " + q.target;
		c.drawText(textRenderer, pt, x + 14 + bw, by - 2, MenuStyles.textDim(), false);
		StringBuilder rw = new StringBuilder();
		if (q.xp > 0) rw.append("+").append(q.xp).append(" XP");
		if (q.item != null) rw.append(rw.length() > 0 ? " и " : "").append(itemName(q.item));
		String rs = textRenderer.trimToWidth(rw.toString(), 138);
		c.drawText(textRenderer, rs, x + w - 8 - textRenderer.getWidth(rs), y + 5, 0xFFFFD25A, false);
		if (claimed) {
			String s = "Получено";
			c.drawText(textRenderer, s, x + w - 8 - textRenderer.getWidth(s), y + h - 14, MenuStyles.textDim(), false);
		} else if (ready && visible) {
			btn(c, x + w - 8 - 80, y + h - 20, 80, 16, "Забрать", 500 + i, true);
		}
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		scroll -= (float) amount * 26f;
		return true;
	}

	@Override
	protected void onHit(int id) {
		if (id == 100) {
			close();
		} else if (id >= 500 && id < 500 + QuestStore.ALL.length) {
			String r = QuestStore.claim(QuestStore.ALL[id - 500]);
			message = r != null ? r : "Награду уже забрали";
			messageAt = System.currentTimeMillis();
		}
	}
}
