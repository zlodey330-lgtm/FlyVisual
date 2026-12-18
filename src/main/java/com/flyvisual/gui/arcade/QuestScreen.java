package com.flyvisual.gui.arcade;

import com.flyvisual.arcade.ArcadeStore;
import com.flyvisual.arcade.Catalog;
import com.flyvisual.arcade.Promo;
import com.flyvisual.arcade.QuestStore;
import com.flyvisual.gui.CardScene3d;
import com.flyvisual.gui.MenuStyles;
import com.flyvisual.gui.UiShapes;
import com.flyvisual.hud.Notifications;
import com.flyvisual.util.EmotePoses;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Единый интерфейс мини-игр: вкладки «Квесты» и «Магазин», кнопка «Промокод».
 * Квесты: ежедневные, недельные, основные (цепочки), редкие и долгие. Магазин: эмоции, головные, спинные предметы и ауры.
 * Покупки, награды и промокоды сохраняются в flyvisual_arcade.json и выдаются один раз.
 */
public class QuestScreen extends ArcadeBase {
	private static final int ROW_H = 46;
	private static final int[] RAR = Catalog.RARITY_COLOR;
	private static final String[] FILTERS = {"Эмоции", "Головные", "Спина", "Ауры"};
	private static final String[] FILTER_SLOT = {"emote", "head", "back", "aura"};
	private static final String[] SLOT_LABEL = {"Эмоция", "На голову", "На спину", "Аура"};
	private static final String[] CAT_HINT = {
			"Ежедневные обновляются каждые сутки: 4 случайных квеста.",
			"Недельные обновляются каждую неделю: 3 квеста с наградами побольше.",
			"Основные: цепочки по этапам, следующий этап открывается после награды.",
			"Редкие квесты: сложные условия и ценные награды, часть вещей можно получить только здесь.",
			"Долгие испытания: большие цели с крупными наградами."};

	private int main;
	private int qcat;
	private int sf;
	private final float[] scrollQ = new float[QuestStore.CAT_NAMES.length];
	private final float[] scrollS = new float[FILTERS.length];
	private float shown;
	private int shownCtx = -1;
	private String message = "";
	private long messageAt;
	private long last = System.nanoTime();
	private int frame;
	private List<QuestStore.Quest> quests = new ArrayList<>();
	private final int[] ready = new int[QuestStore.CAT_NAMES.length];
	private List<Catalog.Entry> entries = new ArrayList<>();
	private final float[] hov = new float[128];
	private final float[] anim = new float[Catalog.total()];
	private int areaTop, areaBottom;
	private List<Text> tooltip;

	private boolean promoOpen;
	private final StringBuilder promoText = new StringBuilder();
	private String promoMsg = "";
	private boolean promoOk;

	public QuestScreen(Screen parent) {
		this(parent, 0);
	}

	QuestScreen(Screen parent, int startTab) {
		super(parent, "Квесты и магазин");
		main = startTab;
		refresh();
		rebuildEntries();
	}

	private void refresh() {
		quests = QuestStore.visible(qcat);
		for (int i = 0; i < ready.length; i++) ready[i] = QuestStore.readyCount(i);
	}

	private void rebuildEntries() {
		List<Catalog.Entry> out = new ArrayList<>();
		if (sf == 0) {
			for (Catalog.Entry e : Catalog.EMOTES) out.add(e);
		} else {
			for (Catalog.Entry e : Catalog.ITEMS) if (e.slot.equals(FILTER_SLOT[sf])) out.add(e);
		}
		entries = out;
	}

	private int gidx(Catalog.Entry e) {
		return e.kind == Catalog.EMOTE ? e.idx : Catalog.EMOTES.length + e.idx;
	}

	private void say(String s) {
		message = s;
		messageAt = System.currentTimeMillis();
	}

	// ---------- общий каркас ----------

	@Override
	public void render(DrawContext c, int mx, int my, float delta) {
		beginFrame(promoOpen ? -1000 : mx, promoOpen ? -1000 : my);
		int realX = mx, realY = my;
		long now = System.nanoTime();
		float dt = Math.min(0.05f, (now - last) / 1.0e9f);
		last = now;
		if (frame++ % 15 == 0) refresh();
		tooltip = null;
		dim(c);
		int pw = Math.min(width - 20, 620), ph = Math.min(height - 20, 360);
		int px = (width - pw) / 2, py = (height - ph) / 2;
		UiShapes.roundRect(c, px - 1, py - 1, pw + 2, ph + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.3f));
		UiShapes.roundRect(c, px, py, pw, ph, 8, MenuStyles.panel());

		int total = 0;
		for (int v : ready) total += v;
		mainTab(c, px + 14, py + 10, 96, 24, "Квесты", 1, main == 0, total);
		mainTab(c, px + 116, py + 10, 96, 24, "Магазин", 2, main == 1, 0);
		String xs = ArcadeStore.xp() + " XP";
		int bw = textRenderer.getWidth(xs) + 20;
		xpBadge(c, px + pw - 12, py + 13);
		btn(c, px + pw - 12 - bw - 8 - 86, py + 12, 86, 20, "Промокод", 3, false);

		int top = py + 42;
		int bottom = py + ph - 36;
		if (main == 0) questsTab(c, px, top, pw, bottom, dt);
		else shopTab(c, px, top, pw, bottom, dt);

		btn(c, px + 14, py + ph - 28, 90, 20, "Назад", 100, false);
		String foot = !message.isEmpty() && System.currentTimeMillis() - messageAt < 4500L ? message
				: main == 0 ? CAT_HINT[qcat] : "Опыт даётся за мини-игры и квесты. Наведи на карточку, чтобы увидеть описание и анимацию.";
		boolean msg = foot == message;
		c.drawText(textRenderer, textRenderer.trimToWidth(foot, pw - 130), px + 116, py + ph - 22, msg ? 0xFFFFFFFF : MenuStyles.textDim(), false);

		if (tooltip != null && !promoOpen) c.drawTooltip(textRenderer, tooltip, realX, realY);
		if (promoOpen) {
			beginFrameKeepHits(realX, realY);
			promoModal(c);
		}
	}

	private void beginFrameKeepHits(int mx, int my) {
		mouseX = mx;
		mouseY = my;
	}

	private void mainTab(DrawContext c, int x, int y, int w, int h, String label, int id, boolean sel, int badge) {
		boolean hv = hit(x, y, w, h, id);
		if (sel) UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 8, UiShapes.mulA(MenuStyles.accent(), 0.7f));
		UiShapes.roundRect(c, x, y, w, h, 7, sel ? UiShapes.lerp(MenuStyles.tile(), MenuStyles.accent(), 0.35f) : hv ? MenuStyles.tileHover() : MenuStyles.tile());
		int lw = textRenderer.getWidth(label);
		c.drawText(textRenderer, label, x + (w - lw) / 2, y + (h - 8) / 2, sel ? 0xFFFFFFFF : MenuStyles.text(), false);
		if (badge > 0) {
			String b = String.valueOf(Math.min(99, badge));
			int bw = textRenderer.getWidth(b) + 8;
			UiShapes.roundRect(c, x + w - bw + 3, y - 5, bw, 12, 6, 0xFFE0453A);
			c.drawText(textRenderer, b, x + w - bw + 7, y - 3, 0xFFFFFFFF, false);
		}
	}

	private void chip(DrawContext c, int x, int y, int w, int h, String label, int id, boolean sel, int dot) {
		boolean hv = hit(x, y, w, h, id);
		UiShapes.roundRect(c, x, y, w, h, 6, sel ? UiShapes.lerp(MenuStyles.tile(), MenuStyles.accent(), 0.4f) : hv ? MenuStyles.tileHover() : MenuStyles.tile());
		if (sel) UiShapes.roundRect(c, x + 8, y + h - 2, w - 16, 2, 1, MenuStyles.accent());
		int lw = textRenderer.getWidth(label);
		c.drawText(textRenderer, label, x + (w - lw) / 2, y + (h - 8) / 2, sel ? 0xFFFFFFFF : MenuStyles.text(), false);
		if (dot > 0) UiShapes.roundRect(c, x + w - 8, y + 3, 5, 5, 2, 0xFFE0453A);
	}

	private float smoothScroll(int ctx, float target, float dt) {
		if (shownCtx != ctx) {
			shownCtx = ctx;
			shown = target;
		}
		shown += (target - shown) * Math.min(1f, dt * 14f);
		return shown;
	}

	private void scrollBar(DrawContext c, int x, int top, int bottom, float shownV, float max, int total) {
		if (max <= 0) return;
		int viewH = bottom - top;
		int bh = Math.max(16, (int) (viewH * (viewH / (float) total)));
		int by = top + (int) ((viewH - bh) * (shownV / max));
		UiShapes.roundRect(c, x, by, 3, bh, 1, UiShapes.mulA(MenuStyles.accent(), 0.7f));
	}

	// ---------- квесты ----------

	private void questsTab(DrawContext c, int px, int top, int pw, int bottom, float dt) {
		int n = QuestStore.CAT_NAMES.length;
		int gap = 6, cw = (pw - 28 - gap * (n - 1)) / n;
		for (int i = 0; i < n; i++) {
			chip(c, px + 14 + i * (cw + gap), top, cw, 18, QuestStore.CAT_NAMES[i], 10 + i, qcat == i, ready[i]);
		}
		areaTop = top + 26;
		areaBottom = bottom;
		int viewH = areaBottom - areaTop;
		int total = quests.size() * ROW_H;
		float max = Math.max(0, total - viewH);
		scrollQ[qcat] = Math.max(0, Math.min(max, scrollQ[qcat]));
		float sh = smoothScroll(qcat, scrollQ[qcat], dt);
		c.enableScissor(px + 8, areaTop, px + pw - 8, areaBottom);
		for (int i = 0; i < quests.size(); i++) {
			int y = areaTop + i * ROW_H - Math.round(sh);
			if (y + ROW_H < areaTop || y > areaBottom) continue;
			row(c, quests.get(i), i, px + 14, y, pw - 28 - 6, ROW_H - 6, dt);
		}
		c.disableScissor();
		scrollBar(c, px + pw - 10, areaTop, areaBottom, sh, max, total);
	}

	private void row(DrawContext c, QuestStore.Quest q, int i, int x, int y, int w, int h, float dt) {
		boolean vis = y >= areaTop - 2 && y + h <= areaBottom + 2;
		boolean hv = in(mouseX, mouseY, x, y, w, h) && mouseY >= areaTop && mouseY < areaBottom;
		hov[i] += ((hv ? 1f : 0f) - hov[i]) * Math.min(1f, dt * 12f);
		boolean claimed = QuestStore.claimed(q);
		boolean rd = QuestStore.ready(q);
		int acc = MenuStyles.accent();
		if (rd) UiShapes.roundRect(c, x - 2, y - 2, w + 4, h + 4, 8, UiShapes.mulA(acc, 0.35f + 0.25f * (float) Math.sin(System.nanoTime() / 3.0e8)));
		UiShapes.roundRect(c, x, y, w, h, 6, UiShapes.lerp(MenuStyles.tile(), MenuStyles.tileHover(), hov[i]));
		String title = q.title;
		int tcol = claimed ? MenuStyles.textDim() : MenuStyles.text();
		c.drawText(textRenderer, title, x + 8, y + 5, tcol, false);
		int[] ch = QuestStore.chainState(q);
		if (ch[1] > 0) {
			String s = "этап " + Math.min(ch[1], ch[0] + (claimed ? 0 : 1)) + "/" + ch[1];
			c.drawText(textRenderer, s, x + 14 + textRenderer.getWidth(title), y + 5, MenuStyles.accent(), false);
		}
		c.drawText(textRenderer, textRenderer.trimToWidth(q.desc, w - 170), x + 8, y + 17, MenuStyles.textDim(), false);
		int prog = QuestStore.progress(q);
		float k = prog / (float) q.target;
		int bw = w - 160, by = y + h - 9;
		UiShapes.roundRect(c, x + 8, by, bw, 5, 2, 0x55000000);
		if (k > 0.01f) UiShapes.roundRect(c, x + 8, by, Math.max(4, (int) (bw * Math.min(1f, k))), 5, 2, claimed ? MenuStyles.off() : acc);
		String pt = fmt(prog) + " / " + fmt(q.target);
		c.drawText(textRenderer, pt, x + 14 + bw, by - 2, MenuStyles.textDim(), false);
		// награда: опыт и вещь с цветом редкости
		int rx = x + w - 8;
		if (q.item != null) {
			Catalog.Entry e = Catalog.find(q.item);
			String nm = textRenderer.trimToWidth(Catalog.nameOf(q.item), 138);
			rx -= textRenderer.getWidth(nm);
			c.drawText(textRenderer, nm, rx, y + 5, e == null ? 0xFFFFD25A : RAR[e.rarity], false);
			if (q.xp > 0) {
				String xs = "+" + fmt(q.xp) + " XP  ";
				rx -= textRenderer.getWidth(xs);
				c.drawText(textRenderer, xs, rx, y + 5, 0xFFFFD25A, false);
			}
		} else if (q.xp > 0) {
			String xs = "+" + fmt(q.xp) + " XP";
			c.drawText(textRenderer, xs, rx - textRenderer.getWidth(xs), y + 5, 0xFFFFD25A, false);
		}
		if (claimed) {
			String s = "Получено";
			c.drawText(textRenderer, s, x + w - 8 - textRenderer.getWidth(s), y + h - 14, MenuStyles.textDim(), false);
		} else if (rd && vis) {
			btn(c, x + w - 8 - 80, y + h - 20, 80, 16, "Забрать", 1000 + i, true);
		}
	}

	private static String fmt(int v) {
		if (v < 10000) return String.valueOf(v);
		return String.format(java.util.Locale.ROOT, "%,d", v).replace(',', ' ');
	}

	// ---------- магазин ----------

	private void shopTab(DrawContext c, int px, int top, int pw, int bottom, float dt) {
		int n = FILTERS.length;
		int gap = 6, cw = 86;
		for (int i = 0; i < n; i++) {
			int own = 0, all = 0;
			for (Catalog.Entry e : i == 0 ? Catalog.EMOTES : Catalog.ITEMS) {
				if (i != 0 && !e.slot.equals(FILTER_SLOT[i])) continue;
				all++;
				if (ArcadeStore.owns(e.id)) own++;
			}
			chip(c, px + 14 + i * (cw + gap), top, cw, 18, FILTERS[i] + " " + own + "/" + all, 20 + i, sf == i, 0);
		}
		String col = "Коллекция: " + Catalog.ownedCount() + "/" + Catalog.total();
		c.drawText(textRenderer, col, px + pw - 14 - textRenderer.getWidth(col), top + 5, MenuStyles.textDim(), false);

		areaTop = top + 26;
		areaBottom = bottom;
		int gapC = 8, cols = 3;
		int cardW = (pw - 28 - 6 - gapC * (cols - 1)) / cols;
		int viewH = areaBottom - areaTop;
		int cardH = Math.max(104, (viewH - gapC) / 2);
		int rows = (entries.size() + cols - 1) / cols;
		int total = rows * (cardH + gapC);
		float max = Math.max(0, total - viewH - 0);
		scrollS[sf] = Math.max(0, Math.min(max, scrollS[sf]));
		float sh = smoothScroll(100 + sf, scrollS[sf], dt);
		c.enableScissor(px + 8, areaTop, px + pw - 8, areaBottom);
		for (int i = 0; i < entries.size(); i++) {
			int x = px + 14 + (i % cols) * (cardW + gapC);
			int y = areaTop + (i / cols) * (cardH + gapC) - Math.round(sh);
			if (y + cardH < areaTop || y > areaBottom) continue;
			card(c, entries.get(i), x, y, cardW, cardH, dt);
		}
		c.disableScissor();
		scrollBar(c, px + pw - 10, areaTop, areaBottom, sh, max, total);
	}

	private void card(DrawContext c, Catalog.Entry e, int x, int y, int w, int h, float dt) {
		int g = gidx(e);
		boolean hv = in(mouseX, mouseY, x, y, w, h) && mouseY >= areaTop && mouseY < areaBottom;
		hov[g] += ((hv ? 1f : 0f) - hov[g]) * Math.min(1f, dt * 12f);
		if (hv) anim[g] += dt;
		boolean owned = ArcadeStore.owns(e.id);
		boolean worn = owned && e.kind == Catalog.ITEM && e.id.equals(ArcadeStore.get().chosen.get(e.slot));
		int acc = MenuStyles.accent();
		int rc = RAR[e.rarity];
		if (worn) UiShapes.roundRect(c, x - 2, y - 2, w + 4, h + 4, 9, UiShapes.mulA(acc, 0.65f));
		else if (hv) UiShapes.roundRect(c, x - 1, y - 1, w + 2, h + 2, 8, UiShapes.mulA(rc, 0.45f));
		UiShapes.roundRect(c, x, y, w, h, 7, UiShapes.lerp(MenuStyles.tile(), MenuStyles.tileHover(), hov[g]));
		UiShapes.roundRect(c, x + 8, y + 1, w - 16, 2, 1, UiShapes.mulA(rc, 0.9f));
		int sh = h - 56;
		boolean fullyVisible = y + 4 >= areaTop - sh / 2 && y + h <= areaBottom + sh / 2;
		UiShapes.roundRect(c, x + 5, y + 6, w - 10, sh, 5, 0x66000000);
		if (fullyVisible) {
			c.draw();
			c.enableScissor(x + 5, Math.max(y + 6, areaTop), x + w - 5, Math.min(y + 6 + sh, areaBottom));
			float t = e.kind == Catalog.EMOTE ? EmotePoses.DURATION[e.idx] * 0.45f + anim[g] : 0.6f + anim[g];
			CardScene3d.drawShop(c, e.kind, e.idx, x + 5, y + 6, w - 10, sh, e.slot.equals("aura") ? 2.0f + anim[g] : t);
			c.draw();
			c.disableScissor();
		}
		int ty = y + 6 + sh + 4;
		c.drawText(textRenderer, textRenderer.trimToWidth(e.name, w - 12), x + 6, ty, rc, false);
		int slotI = 0;
		for (int i = 0; i < FILTER_SLOT.length; i++) if (FILTER_SLOT[i].equals(e.slot)) slotI = i;
		c.drawText(textRenderer, SLOT_LABEL[slotI] + " · " + Catalog.RARITY[e.rarity], x + 6, ty + 10, MenuStyles.textDim(), false);
		int by = y + h - 18;
		if (owned) {
			if (e.kind == Catalog.ITEM) btn(c, x + 6, by, w - 12, 15, worn ? "Снять" : "Надеть", 2200 + g, !worn);
			else btn(c, x + 6, by, w - 12, 15, "Есть · запуск в меню эмоций", 9999, false);
		} else if (e.buyable()) {
			boolean can = ArcadeStore.xp() >= e.price;
			btn(c, x + 6, by, w - 12, 15, fmt(e.price) + " XP" + (can ? "" : " (мало)"), 2000 + g, can);
		} else {
			String qn = Catalog.questFor(e.id);
			String s = textRenderer.trimToWidth("Награда: " + (qn == null ? "квест" : qn), w - 20);
			UiShapes.roundRect(c, x + 6, by, w - 12, 15, 6, UiShapes.mulA(0xFF000000, 0.35f));
			c.drawText(textRenderer, s, x + 10, by + 4, 0xFFFFD25A, false);
		}
		if (hv && tooltip == null) {
			List<Text> tt = new ArrayList<>();
			tt.add(Text.literal(e.name).styled(st -> st.withColor(rc & 0xFFFFFF)));
			tt.add(Text.literal(Catalog.RARITY[e.rarity] + " · " + SLOT_LABEL[slotI]).styled(st -> st.withColor(0xAAAAAA)));
			for (String ln : wrap(e.desc, 210)) tt.add(Text.literal(ln));
			if (!owned) {
				if (e.buyable()) tt.add(Text.literal("Цена: " + fmt(e.price) + " XP").styled(st -> st.withColor(0xFFD25A)));
				else tt.add(Text.literal("Только за квест: " + (Catalog.questFor(e.id) == null ? "?" : Catalog.questFor(e.id))).styled(st -> st.withColor(0xFFD25A)));
			}
			tooltip = tt;
		}
	}

	private List<String> wrap(String s, int width) {
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : s.split(" ")) {
			String test = line.length() == 0 ? word : line + " " + word;
			if (textRenderer.getWidth(test) > width && line.length() > 0) {
				out.add(line.toString());
				line = new StringBuilder(word);
			} else {
				line = new StringBuilder(test);
			}
		}
		if (line.length() > 0) out.add(line.toString());
		return out;
	}

	// ---------- промокод ----------

	private void promoModal(DrawContext c) {
		c.fill(0, 0, width, height, 0xB0000000);
		int mw = 250, mh = 118;
		int x = (width - mw) / 2, y = (height - mh) / 2;
		UiShapes.roundRect(c, x - 1, y - 1, mw + 2, mh + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.5f));
		UiShapes.roundRect(c, x, y, mw, mh, 8, MenuStyles.panel());
		text(c, "Промокод", x + 14, y + 10, MenuStyles.text(), 1.3f);
		int ix = x + 14, iy = y + 34, iw = mw - 28;
		UiShapes.roundRect(c, ix - 1, iy - 1, iw + 2, 22, 6, UiShapes.mulA(MenuStyles.accent(), 0.5f));
		UiShapes.roundRect(c, ix, iy, iw, 20, 6, MenuStyles.tile());
		String t = promoText.toString();
		if (t.isEmpty()) {
			c.drawText(textRenderer, "Введи код", ix + 8, iy + 6, MenuStyles.textDim(), false);
		} else {
			c.drawText(textRenderer, textRenderer.trimToWidth(t, iw - 16), ix + 8, iy + 6, MenuStyles.text(), false);
		}
		if ((System.nanoTime() / 500_000_000L) % 2 == 0) {
			int cx = ix + 8 + Math.min(iw - 16, textRenderer.getWidth(t));
			c.fill(cx, iy + 4, cx + 1, iy + 15, MenuStyles.text());
		}
		if (!promoMsg.isEmpty()) {
			c.drawText(textRenderer, textRenderer.trimToWidth(promoMsg, mw - 20), x + 10, y + 62, promoOk ? 0xFF6CE08A : 0xFFFF7A7A, false);
		}
		int bw = (mw - 36) / 2;
		btn(c, x + 14, y + mh - 28, bw, 20, "Активировать", 601, true);
		btn(c, x + 22 + bw, y + mh - 28, bw, 20, "Закрыть", 602, false);
	}

	private void activate() {
		Promo.Result r = Promo.redeem(promoText.toString());
		promoMsg = r.message;
		promoOk = r.ok;
		if (r.ok) {
			promoText.setLength(0);
			Notifications.push(r.message, true);
			say(r.message);
			refresh();
		}
	}

	@Override
	public boolean charTyped(char ch, int modifiers) {
		if (promoOpen) {
			if (ch >= 32 && ch != 127 && promoText.length() < 32) {
				promoText.append(ch);
				promoMsg = "";
			}
			return true;
		}
		return super.charTyped(ch, modifiers);
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (promoOpen) {
			if (key == 256) {
				promoOpen = false;
			} else if (key == 259) {
				if (promoText.length() > 0) promoText.setLength(promoText.length() - 1);
				promoMsg = "";
			} else if (key == 257 || key == 335) {
				activate();
			} else if (key == 86 && (mods & 2) != 0) {
				try {
					String clip = MinecraftClient.getInstance().keyboard.getClipboard();
					if (clip != null) {
						for (char ch : clip.toCharArray()) {
							if (ch >= 32 && ch != 127 && promoText.length() < 32) promoText.append(ch);
						}
						promoMsg = "";
					}
				} catch (Throwable ignored) {
				}
			}
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		if (promoOpen) return true;
		if (main == 0) scrollQ[qcat] -= (float) amount * 30f;
		else scrollS[sf] -= (float) amount * 40f;
		return true;
	}

	@Override
	protected void onHit(int id) {
		if (promoOpen) {
			if (id == 601) activate();
			else if (id == 602) promoOpen = false;
			return;
		}
		if (id == 100) {
			close();
		} else if (id == 1 || id == 2) {
			main = id - 1;
		} else if (id == 3) {
			promoOpen = true;
			promoMsg = "";
		} else if (id >= 10 && id < 10 + QuestStore.CAT_NAMES.length) {
			qcat = id - 10;
			refresh();
		} else if (id >= 20 && id < 20 + FILTERS.length) {
			sf = id - 20;
			rebuildEntries();
		} else if (id >= 1000 && id < 1000 + quests.size()) {
			String r = QuestStore.claim(quests.get(id - 1000));
			say(r != null ? r : "Награду уже забрали");
			if (r != null) Notifications.push(r, true);
			refresh();
		} else if (id >= 2000 && id < 2200) {
			Catalog.Entry e = byG(id - 2000);
			if (e == null || !e.buyable()) return;
			say(ArcadeStore.buy(e.id, e.price) ? "Куплено: " + e.name + (e.kind == Catalog.EMOTE ? ". Запусти её в меню эмоций." : "") : "Не хватает опыта");
			refresh();
		} else if (id >= 2200 && id < 2400) {
			Catalog.Entry e = byG(id - 2200);
			if (e == null || e.kind != Catalog.ITEM || !ArcadeStore.owns(e.id)) return;
			ArcadeStore.Data d = ArcadeStore.get();
			if (e.id.equals(d.chosen.get(e.slot))) {
				d.chosen.remove(e.slot);
				say("Снято: " + e.name);
			} else {
				d.chosen.put(e.slot, e.id);
				say("Надето: " + e.name);
			}
			ArcadeStore.save();
		}
	}

	private Catalog.Entry byG(int g) {
		if (g < Catalog.EMOTES.length) return Catalog.EMOTES[g];
		int i = g - Catalog.EMOTES.length;
		return i >= 0 && i < Catalog.ITEMS.length ? Catalog.ITEMS[i] : null;
	}
}
