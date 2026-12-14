package com.flyvisual.gui.arcade;

import com.flyvisual.config.FlyConfig;
import com.flyvisual.gui.MenuStyles;
import com.flyvisual.gui.UiShapes;
import com.flyvisual.module.ModuleManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Окно слов для «Упоминания ника»: добавить, изменить и удалить слова. Всё сохраняется сразу. */
public class MentionScreen extends ArcadeBase {
	private static final int MAX_WORDS = 24;
	private static final int MAX_LEN = 32;
	private static final int ROW_H = 22;

	private final List<String> words;
	private int focus = -1;
	private float scroll;
	private int areaTop;
	private int areaBottom;

	public MentionScreen(Screen parent) {
		super(parent, "Упоминание ника");
		FlyConfig cfg = FlyConfig.get();
		if (cfg.mentionWords == null) cfg.mentionWords = new ArrayList<>();
		words = cfg.mentionWords;
	}

	@Override
	public void render(DrawContext c, int mx, int my, float delta) {
		beginFrame(mx, my);
		dim(c);
		int pw = Math.min(width - 20, 400), ph = Math.min(height - 20, 320);
		int px = (width - pw) / 2, py = (height - ph) / 2;
		UiShapes.roundRect(c, px - 1, py - 1, pw + 2, ph + 2, 9, UiShapes.mulA(MenuStyles.accent(), 0.3f));
		UiShapes.roundRect(c, px, py, pw, ph, 8, MenuStyles.panel());
		text(c, "Упоминание ника", px + 14, py + 12, MenuStyles.text(), 1.5f);
		c.drawText(textRenderer, "Звук играет, когда в чате есть любое из этих слов", px + 14, py + 34, MenuStyles.textDim(), false);

		areaTop = py + 50;
		areaBottom = py + ph - 36;
		int viewH = areaBottom - areaTop;
		int total = words.size() * ROW_H;
		float maxScroll = Math.max(0, total - viewH);
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;

		c.enableScissor(px + 8, areaTop, px + pw - 8, areaBottom);
		for (int i = 0; i < words.size(); i++) {
			int y = areaTop + i * ROW_H - Math.round(scroll);
			if (y + ROW_H < areaTop || y > areaBottom) continue;
			int fx = px + 14, fw = pw - 28 - 6 - 26;
			boolean f = focus == i;
			boolean hv = y >= areaTop && y + 18 <= areaBottom && hit(fx, y, fw, 18, 1000 + i);
			UiShapes.roundRect(c, fx - 1, y - 1, fw + 2, 20, 6, f ? UiShapes.mulA(MenuStyles.accent(), 0.85f) : UiShapes.mulA(0xFFFFFFFF, hv ? 0.18f : 0.08f));
			UiShapes.roundRect(c, fx, y, fw, 18, 5, MenuStyles.tile());
			String s = words.get(i);
			if (s.isEmpty() && !f) {
				c.drawText(textRenderer, "Ник или слово", fx + 6, y + 5, MenuStyles.textDim(), false);
			} else {
				String shown = s;
				while (!shown.isEmpty() && textRenderer.getWidth(shown) > fw - 14) shown = shown.substring(1);
				c.drawText(textRenderer, shown, fx + 6, y + 5, MenuStyles.text(), false);
				if (f && blink) {
					int cx = fx + 6 + textRenderer.getWidth(shown);
					c.fill(cx, y + 4, cx + 1, y + 14, MenuStyles.text());
				}
			}
			int dx = fx + fw + 6;
			boolean dh = y >= areaTop && y + 18 <= areaBottom && hit(dx, y, 22, 18, 2000 + i);
			UiShapes.roundRect(c, dx, y, 22, 18, 5, dh ? 0xFFB8434B : MenuStyles.tile());
			c.drawCenteredTextWithShadow(textRenderer, "×", dx + 11, y + 5, 0xFFFFFFFF);
		}
		c.disableScissor();
		if (words.isEmpty()) {
			c.drawText(textRenderer, "Список пуст. Нажми «Добавить».", px + 14, areaTop + 6, MenuStyles.textDim(), false);
		}
		if (maxScroll > 0) {
			int bh = Math.max(16, (int) (viewH * (viewH / (float) total)));
			int by = areaTop + (int) ((viewH - bh) * (scroll / maxScroll));
			UiShapes.roundRect(c, px + pw - 10, by, 3, bh, 1, UiShapes.mulA(MenuStyles.accent(), 0.7f));
		}
		btn(c, px + 14, py + ph - 28, 90, 20, "Добавить", 101, true);
		btn(c, px + 112, py + ph - 28, 110, 20, "Проверить звук", 102, false);
		btn(c, px + pw - 14 - 80, py + ph - 28, 80, 20, "Готово", 100, false);
	}

	@Override
	protected void onHit(int id) {
		if (id == 100) {
			close();
		} else if (id == 101) {
			if (words.size() < MAX_WORDS) {
				words.add("");
				focus = words.size() - 1;
				scroll = Math.max(0, words.size() * ROW_H - (areaBottom - areaTop));
			}
		} else if (id == 102) {
			ModuleManager.mention().playSound();
		} else if (id >= 2000 && id - 2000 < words.size()) {
			words.remove(id - 2000);
			focus = -1;
			FlyConfig.save();
		} else if (id >= 1000 && id - 1000 < words.size()) {
			focus = id - 1000;
		}
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		int before = focus;
		boolean r = super.mouseClicked(mx, my, button);
		// клик мимо поля снимает фокус
		if (r && focus == before && before >= 0 && !(my >= areaTop && my < areaBottom)) focus = -1;
		return r;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		scroll -= (float) amount * ROW_H;
		return true;
	}

	@Override
	public boolean charTyped(char chr, int modifiers) {
		if (focus >= 0 && focus < words.size() && chr >= 32 && chr != 127) {
			String s = words.get(focus);
			if (s.length() < MAX_LEN) {
				words.set(focus, s + chr);
				FlyConfig.save();
			}
			return true;
		}
		return super.charTyped(chr, modifiers);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (focus >= 0 && focus < words.size()) {
			String s = words.get(focus);
			if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
				focus = -1;
				return true;
			}
			if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
				if (!s.isEmpty()) words.set(focus, s.substring(0, s.length() - 1));
				FlyConfig.save();
				return true;
			}
			if (Screen.isPaste(keyCode)) {
				String clip = MinecraftClient.getInstance().keyboard.getClipboard();
				if (clip != null) {
					clip = clip.replace("\n", "").replace("\r", "");
					words.set(focus, (s + clip).substring(0, Math.min(MAX_LEN, s.length() + clip.length())));
					FlyConfig.save();
				}
				return true;
			}
			if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
				focus = -1;
				return true;
			}
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void close() {
		// пустые строки не нужны
		words.removeIf(w -> w == null || w.trim().isEmpty());
		FlyConfig.save();
		super.close();
	}
}
