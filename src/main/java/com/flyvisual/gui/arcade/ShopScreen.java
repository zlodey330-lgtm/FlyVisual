package com.flyvisual.gui.arcade;

import com.flyvisual.arcade.ArcadeStore;
import com.flyvisual.gui.CardScene3d;
import com.flyvisual.gui.MenuStyles;
import com.flyvisual.gui.UiShapes;
import com.flyvisual.module.impl.EmoteModule;
import com.flyvisual.util.EmotePoses;
import com.flyvisual.util.ExclusiveModels;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.List;

/**
 * Магазин: три эксклюзивные эмоции (500 опыта) и шесть предметов (300 опыта). Карточки с живым 3D-превью при наведении.
 * Покупки навсегда сохраняются; предметы можно надевать и снимать (по одному на голову и на спину).
 */
public class ShopScreen extends ArcadeBase {
	public static final int EMOTE_PRICE = 500;
	public static final int ITEM_PRICE = 300;
	private static final String[] EMOTE_DESC = {
			"Три оборота на носке, руки по позициям, лепестки и золотые кольца под ногами.",
			"Взлёт, полёт с вытянутой рукой, ветер и золотая аура, мягкая посадка.",
			"Гитарный рифф, кивки головой, прожектор, ноты и кольца в такт."};
	private static final float[] REP = {3.0f, 3.4f, 3.2f};

	private int tab;
	private final float[] hov = new float[9];
	private final float[] anim = new float[9];
	private long last = System.nanoTime();
	private String message = "";
	private long messageAt;

	public ShopScreen(Screen parent) {
		super(parent, "Магазин");
	}

	private static String emoteId(int k) {
		return EmoteModule.PREMIUM_IDS[k];
	}

	@Override
	public void render(DrawContext c, int mx, int my, float delta) {
		beginFrame(mx, my);
		long now = System.nanoTime();
		float dt = Math.min(0.05f, (now - last) / 1.0e9f);
		last = now;
		dim(c);
		int pw = Math.min(width - 20, 600), ph = Math.min(height - 20, 350);
		int px = (width - pw) / 2, py = (height - ph) / 2;
		UiShapes.roundRect(c, px - 1, py - 1, pw + 2, ph + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.3f));
		UiShapes.roundRect(c, px, py, pw, ph, 8, MenuStyles.panel());
		text(c, "Магазин", px + 14, py + 12, MenuStyles.text(), 1.6f);
		xpBadge(c, px + pw - 12, py + 12);
		btn(c, px + pw - 12 - 90 - 80, py + 10, 74, 22, "Квесты", 200, true);

		// Вкладки
		int ty = py + 38;
		tabBtn(c, px + 14, ty, 100, 20, "Эмоции", 0);
		tabBtn(c, px + 120, ty, 100, 20, "Предметы", 1);

		int top = ty + 28;
		int bottom = py + ph - 36;
		if (tab == 0) {
			int gap = 8, cw = (pw - 28 - 2 * gap) / 3, ch = bottom - top;
			for (int i = 0; i < 3; i++) emoteCard(c, i, px + 14 + i * (cw + gap), top, cw, ch, dt);
		} else {
			int gap = 8, cw = (pw - 28 - 2 * gap) / 3, ch = (bottom - top - gap) / 2;
			for (int i = 0; i < 6; i++) {
				itemCard(c, i, px + 14 + (i % 3) * (cw + gap), top + (i / 3) * (ch + gap), cw, ch, dt);
			}
		}
		btn(c, px + 14, py + ph - 28, 90, 20, "Назад", 100, false);
		if (!message.isEmpty() && System.currentTimeMillis() - messageAt < 4000L) {
			c.drawText(textRenderer, message, px + 116, py + ph - 22, 0xFFFFFFFF, false);
		} else {
			c.drawText(textRenderer, "Опыт зарабатывается в мини-играх и квестах. Наведи на карточку, чтобы увидеть в движении.", px + 116, py + ph - 22, MenuStyles.textDim(), false);
		}
	}

	private void tabBtn(DrawContext c, int x, int y, int w, int h, String label, int which) {
		boolean hv = hit(x, y, w, h, 300 + which);
		boolean sel = tab == which;
		if (sel) UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 7, UiShapes.mulA(MenuStyles.accent(), 0.6f));
		UiShapes.roundRect(c, x, y, w, h, 6, hv ? MenuStyles.tileHover() : MenuStyles.tile());
		int lw = textRenderer.getWidth(label);
		c.drawText(textRenderer, label, x + (w - lw) / 2, y + (h - 8) / 2, sel ? 0xFFFFFFFF : MenuStyles.text(), false);
	}

	private void frame(DrawContext c, int x, int y, int w, int h, int idx, boolean hv, boolean highlight) {
		int acc = MenuStyles.accent();
		if (highlight) UiShapes.roundRect(c, x - 2, y - 2, w + 4, h + 4, 9, UiShapes.mulA(acc, 0.65f));
		else if (hv) UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 8, UiShapes.mulA(acc, 0.3f));
		UiShapes.roundRect(c, x, y, w, h, 7, hv ? MenuStyles.tileHover() : MenuStyles.tile());
	}

	private void scene(DrawContext c, int kind, int idx, int x, int y, int w, int h, float t) {
		UiShapes.roundRect(c, x, y, w, h, 5, 0x77000000);
		c.draw();
		c.enableScissor(x, y, x + w, y + h);
		CardScene3d.drawShop(c, kind, idx, x, y, w, h, t);
		c.draw();
		c.disableScissor();
	}

	private void emoteCard(DrawContext c, int k, int x, int y, int w, int h, float dt) {
		int btnY = y + h - 26;
		boolean hv = in(mouseX, mouseY, x, y, w, h);
		hov[k] += ((hv ? 1f : 0f) - hov[k]) * Math.min(1f, dt * 12f);
		if (hv) anim[k] += dt;
		boolean owned = ArcadeStore.owns(emoteId(k));
		hit(x, y, w, h - 30, 400 + k);
		frame(c, x, y, w, h, k, hv, owned);
		centerText(c, EmotePoses.NAMES[k], x + w / 2, y + 6, MenuStyles.text(), 1.0f);
		int descLines = 3;
		int sh = h - 22 - 22 - descLines * 10 - 36;
		scene(c, 0, k, x + 5, y + 20, w - 10, Math.max(40, sh), REP[k] + anim[k]);
		int dy = y + 20 + Math.max(40, sh) + 4;
		List<OrderedText> lines = textRenderer.wrapLines(Text.literal(EMOTE_DESC[k]), w - 12);
		for (int i = 0; i < lines.size() && i < descLines; i++) {
			c.drawText(textRenderer, lines.get(i), x + 6, dy + i * 10, MenuStyles.textDim(), false);
		}
		if (owned) {
			btn(c, x + 6, btnY, w - 12, 20, "Куплено · открой в меню эмоций", 900, false);
		} else {
			boolean can = ArcadeStore.xp() >= EMOTE_PRICE;
			btn(c, x + 6, btnY, w - 12, 20, "Купить за " + EMOTE_PRICE + " XP" + (can ? "" : " (мало опыта)"), 10 + k, can);
		}
	}

	private void itemCard(DrawContext c, int i, int x, int y, int w, int h, float dt) {
		int idx = 3 + i;
		boolean hv = in(mouseX, mouseY, x, y, w, h);
		hov[idx] += ((hv ? 1f : 0f) - hov[idx]) * Math.min(1f, dt * 12f);
		if (hv) anim[idx] += dt;
		String id = ExclusiveModels.IDS[i];
		boolean owned = ArcadeStore.owns(id);
		String slot = ExclusiveModels.isHead(i) ? "head" : "back";
		boolean worn = owned && id.equals(ArcadeStore.get().chosen.get(slot));
		frame(c, x, y, w, h, idx, hv, worn);
		int side = h - 10;
		scene(c, 1, i, x + 5, y + 5, side, side, 0.6f + anim[idx]);
		int tx = x + side + 12, tw = w - side - 18;
		c.drawText(textRenderer, ExclusiveModels.NAMES[i], tx, y + 6, MenuStyles.text(), false);
		c.drawText(textRenderer, ExclusiveModels.isHead(i) ? "На голову" : "На спину", tx, y + 17, MenuStyles.accent(), false);
		List<OrderedText> lines = textRenderer.wrapLines(Text.literal(ExclusiveModels.DESC[i]), tw);
		int maxLines = Math.max(1, (h - 62) / 10);
		for (int j = 0; j < lines.size() && j < maxLines; j++) {
			c.drawText(textRenderer, lines.get(j), tx, y + 30 + j * 10, MenuStyles.textDim(), false);
		}
		int by = y + h - 24;
		if (owned) {
			btn(c, tx, by, tw, 18, worn ? "Снять" : "Надеть", 30 + i, !worn);
		} else {
			boolean can = ArcadeStore.xp() >= ITEM_PRICE;
			btn(c, tx, by, tw, 18, ITEM_PRICE + " XP" + (can ? "" : " (мало)"), 20 + i, can);
		}
	}

	private void say(String s) {
		message = s;
		messageAt = System.currentTimeMillis();
	}

	@Override
	protected void onHit(int id) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (id == 100) {
			close();
		} else if (id == 200) {
			mc.setScreen(new QuestScreen(this));
		} else if (id == 300 || id == 301) {
			tab = id - 300;
		} else if (id >= 10 && id < 13) {
			int k = id - 10;
			say(ArcadeStore.buy(emoteId(k), EMOTE_PRICE) ? "Куплено: " + EmotePoses.NAMES[k] + ". Запусти её в меню эмоций." : "Не хватает опыта");
		} else if (id >= 20 && id < 26) {
			int i = id - 20;
			say(ArcadeStore.buy(ExclusiveModels.IDS[i], ITEM_PRICE) ? "Куплено: " + ExclusiveModels.NAMES[i] : "Не хватает опыта");
		} else if (id >= 30 && id < 36) {
			int i = id - 30;
			String itemId = ExclusiveModels.IDS[i];
			if (!ArcadeStore.owns(itemId)) return;
			String slot = ExclusiveModels.isHead(i) ? "head" : "back";
			ArcadeStore.Data d = ArcadeStore.get();
			if (itemId.equals(d.chosen.get(slot))) {
				d.chosen.remove(slot);
				say("Снято");
			} else {
				d.chosen.put(slot, itemId);
				say("Надето: " + ExclusiveModels.NAMES[i]);
			}
			ArcadeStore.save();
		}
	}
}
