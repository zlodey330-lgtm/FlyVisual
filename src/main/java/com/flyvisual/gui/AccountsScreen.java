package com.flyvisual.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.flyvisual.gui.QuadBatch.TWO_PI;
import static com.flyvisual.gui.QuadBatch.col;

/**
 * Окно аккаунтов: список, переключение, добавление, переименование и удаление.
 * Рисуется в стиле главного меню (тот же фон, тот же цвет оформления).
 */
public class AccountsScreen extends Screen {
	private static final Style UI = Style.EMPTY.withFont(new Identifier("flyvisual", "ui"));
	private static final int PW = 320;
	private static final int ROW = 32;
	private static final int MAX_ROWS = 6;

	private final Screen parent;
	private final QuadBatch fx = new QuadBatch();
	private final Map<String, Text> cache = new HashMap<>();
	private final List<String> names = new ArrayList<>();
	private float[] hover = new float[0];
	private float openT;
	private long last = System.nanoTime();
	private int scroll;

	/** 0 список, 1 добавление, 2 переименование. */
	private int mode;
	private String editing = "";
	private final StringBuilder input = new StringBuilder();
	private String error = "";
	private int hit = -1; // что под курсором: строка i, 1000 + i правка, 2000 + i удалить, 3000 добавить, 3001 ок, 3002 отмена, 3003 закрыть

	public AccountsScreen(Screen parent) {
		super(Text.literal("Аккаунты"));
		this.parent = parent;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public void close() {
		MinecraftClient.getInstance().setScreen(parent);
	}

	private Text t(String s) {
		return cache.computeIfAbsent(s, k -> Text.literal(k).setStyle(UI));
	}

	private void rebuild() {
		names.clear();
		names.add(AccountStore.mainName());
		for (String a : AccountStore.offline()) {
			if (!names.contains(a)) names.add(a);
		}
		if (hover.length != names.size()) hover = java.util.Arrays.copyOf(hover, names.size());
		int maxScroll = Math.max(0, names.size() - MAX_ROWS);
		scroll = Math.max(0, Math.min(maxScroll, scroll));
	}

	// ---------- геометрия ----------

	private int rows() {
		return Math.min(MAX_ROWS, names.size());
	}

	private int ph() {
		return 54 + rows() * ROW + (mode == 0 ? 56 : 84);
	}

	private int px() {
		return (width - PW) / 2;
	}

	private int py() {
		return Math.max(8, (height - ph()) / 2);
	}

	private int rowY(int i) {
		return py() + 48 + i * ROW;
	}

	private int footY() {
		return py() + 52 + rows() * ROW;
	}

	private int pick(double mx, double my) {
		int x = px();
		int y = py();
		if (mx >= x + PW - 26 && mx <= x + PW - 8 && my >= y + 8 && my <= y + 26) return 3003 + 0;
		if (mode == 0) {
			for (int i = 0; i < rows(); i++) {
				int ry = rowY(i);
				if (mx >= x + 12 && mx <= x + PW - 12 && my >= ry && my < ry + ROW - 2) {
					int idx = i + scroll;
					boolean main = idx == 0;
					if (!main && mx >= x + PW - 36 && mx <= x + PW - 14) return 2000 + idx;
					if (!main && mx >= x + PW - 62 && mx < x + PW - 38) return 1000 + idx;
					return idx;
				}
			}
			int fy = footY();
			if (mx >= x + 12 && mx <= x + PW - 12 && my >= fy + 8 && my <= fy + 34) return 3000;
		} else {
			int fy = footY();
			if (mx >= x + PW - 118 && mx <= x + PW - 64 && my >= fy + 50 && my <= fy + 72) return 3001;
			if (mx >= x + PW - 60 && mx <= x + PW - 12 && my >= fy + 50 && my <= fy + 72) return 3002;
		}
		return -1;
	}

	// ---------- отрисовка ----------

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		long now = System.nanoTime();
		float dt = Math.min(0.05f, (now - last) / 1.0e9f);
		last = now;
		openT = Math.min(1.0f, openT + dt * 4.0f);
		rebuild();
		hit = pick(mouseX, mouseY);
		float k = 1.0f - (float) Math.exp(-dt * 14.0f);
		for (int i = 0; i < hover.length; i++) {
			int idx = i;
			boolean on = hit == idx || hit == 1000 + idx || hit == 2000 + idx;
			hover[i] += ((on ? 1.0f : 0.0f) - hover[i]) * k;
		}

		BeamScene.drawAuto(ctx, width, height, mouseX, mouseY);
		float e = 1.0f - (1.0f - openT) * (1.0f - openT);
		int x = px();
		int y = py() + (int) ((1.0f - e) * 14.0f);
		int h = ph();

		fx.setTint(TitleTheme.matrix());
		fx.begin(ctx.getMatrices());
		try {
			fx.additive(true);
			fx.glow(x + PW / 2.0f, y + h / 2.0f, PW * 0.9f, col(0.10f * e, 0x9B6BFF), col(0.0f, 0x9B6BFF));
			fx.additive(false);
			panel(x, y, PW, h, e);
			// закрыть
			boolean cl = hit == 3003;
			fx.disc(x + PW - 17, y + 17, 9.0f, col(e * (cl ? 0.5f : 0.22f), 0xC9B3FF));
			fx.rotRect(x + PW - 17, y + 17, 4.2f, 0.8f, 0.785f, col(e, 0xFFFFFF));
			fx.rotRect(x + PW - 17, y + 17, 4.2f, 0.8f, -0.785f, col(e, 0xFFFFFF));
			fx.rect(x + 14, y + 38, x + PW - 14, y + 39, col(0.12f * e, 0xFFFFFF));

			String active = AccountStore.activeName();
			for (int i = 0; i < rows(); i++) {
				int idx = i + scroll;
				row(idx, x + 12, rowY(i) + (int) ((1.0f - e) * 6.0f), PW - 24, names.get(idx).equals(active), e);
			}
			footer(x, y + (footY() - py()), e);
		} finally {
			fx.flush();
		}

		// тексты
		int a = (int) (255.0f * e);
		ctx.drawText(textRenderer, t("Аккаунты"), x + 16, y + 14, (a << 24) | 0xFFFFFF, false);
		String active = AccountStore.activeName();
		for (int i = 0; i < rows(); i++) {
			int idx = i + scroll;
			String n = names.get(idx);
			int ry = rowY(i) + (int) ((1.0f - e) * 6.0f);
			boolean act = n.equals(active);
			ctx.drawText(textRenderer, t(String.valueOf(n.charAt(0)).toUpperCase(Locale.ROOT)),
					x + 12 + 19 - textRenderer.getWidth(String.valueOf(n.charAt(0)).toUpperCase(Locale.ROOT)) / 2, ry + 10,
					(a << 24) | 0xFFFFFF, false);
			ctx.drawText(textRenderer, t(n), x + 12 + 40, ry + 6, (a << 24) | (TitleTheme.map(0xEFE8FF) & 0xFFFFFF), false);
			String sub = idx == 0 ? "Основной аккаунт" : "Офлайн";
			ctx.drawText(textRenderer, t(sub), x + 12 + 40, ry + 17, ((int) (a * 0.55f) << 24) | (TitleTheme.map(0xCFC6EE) & 0xFFFFFF), false);
			if (act) {
				String bt = "Активен";
				int bw = textRenderer.getWidth(bt);
				int bx = idx == 0 ? x + PW - 12 - 12 - bw : x + PW - 12 - 70 - bw;
				ctx.drawText(textRenderer, t(bt), bx, ry + 11, (a << 24) | (TitleTheme.map(0xB8F5C8) & 0xFFFFFF), false);
			}
		}
		int fy = y + (footY() - py());
		if (mode == 0) {
			String at = "Добавить аккаунт";
			ctx.drawText(textRenderer, t(at), x + (PW - textRenderer.getWidth(at)) / 2, fy + 17, (a << 24) | 0xFFFFFF, false);
		} else {
			String title = mode == 1 ? "Новый аккаунт: введи ник" : "Новый ник для " + editing;
			ctx.drawText(textRenderer, t(title), x + 16, fy + 8, (a << 24) | (TitleTheme.map(0xCFC6EE) & 0xFFFFFF), false);
			boolean caret = (System.nanoTime() / 500_000_000L) % 2 == 0;
			String shown = input.toString() + (caret ? "_" : "");
			ctx.drawText(textRenderer, t(shown.isEmpty() ? " " : shown), x + 20, fy + 25, (a << 24) | 0xFFFFFF, false);
			if (!error.isEmpty()) {
				ctx.drawText(textRenderer, t(error), x + 16, fy + 40, (a << 24) | 0xFF8A8A, false);
			}
			ctx.drawText(textRenderer, t("Готово"), x + PW - 118 + (54 - textRenderer.getWidth("Готово")) / 2, fy + 57, (a << 24) | 0xFFFFFF, false);
			ctx.drawText(textRenderer, t("Отмена"), x + PW - 60 + (48 - textRenderer.getWidth("Отмена")) / 2, fy + 57, (a << 24) | 0xFFFFFF, false);
		}
		if (names.size() > MAX_ROWS) {
			String s = (scroll + 1) + "-" + Math.min(names.size(), scroll + MAX_ROWS) + " из " + names.size();
			ctx.drawText(textRenderer, t(s), x + PW - 16 - textRenderer.getWidth(s), y + 14, ((int) (a * 0.5f) << 24) | 0xCFC6EE, false);
		}
	}

	private void panel(int x, int y, int w, int h, float e) {
		fx.rect(x + 4, y, x + w - 4, y + h, col(0.80f * e, 0x0E0A1E));
		fx.rect(x, y + 4, x + w, y + h - 4, col(0.80f * e, 0x0E0A1E));
		fx.fan(x + 4, y + 4, 4, 4, 3.1415927f, 4.712389f, col(0.80f * e, 0x0E0A1E), col(0.80f * e, 0x0E0A1E));
		fx.fan(x + w - 4, y + 4, 4, 4, 4.712389f, TWO_PI, col(0.80f * e, 0x0E0A1E), col(0.80f * e, 0x0E0A1E));
		fx.fan(x + 4, y + h - 4, 4, 4, 1.5707964f, 3.1415927f, col(0.80f * e, 0x0E0A1E), col(0.80f * e, 0x0E0A1E));
		fx.fan(x + w - 4, y + h - 4, 4, 4, 0.0f, 1.5707964f, col(0.80f * e, 0x0E0A1E), col(0.80f * e, 0x0E0A1E));
		fx.outline(x, y, x + w, y + h, col(0.22f * e, 0xC9B3FF));
		fx.gradV(x + 4, y, x + w - 4, y + 36, col(0.16f * e, 0x9B6BFF), col(0.0f, 0x9B6BFF));
	}

	private void row(int idx, int x, int y, int w, boolean active, float e) {
		float hv = idx - scroll >= 0 && idx < hover.length ? hover[idx] : 0.0f;
		fx.rect(x, y, x + w, y + ROW - 2, col(e * (0.10f + 0.12f * hv + (active ? 0.10f : 0.0f)), active ? 0x9B6BFF : 0xFFFFFF));
		if (active) fx.rect(x, y, x + 2, y + ROW - 2, col(e, 0xB48CFF));
		fx.fan(x + 19, y + 15, 12, 12, 0.0f, TWO_PI, col(e, 0xB48CFF), col(e, 0x7A4DFF));
		fx.ring(x + 19, y + 15, 11.2f, 12.0f, col(e * 0.5f, 0xFFFFFF));
		if (idx != 0) {
			float ic = 0.5f + 0.5f * hv;
			// карандаш
			int ex = x + w - 50;
			boolean he = hit == 1000 + idx;
			fx.rect(ex - 11, y + 4, ex + 11, y + ROW - 6, col(e * (he ? 0.30f : 0.0f), 0xC9B3FF));
			fx.rotRect(ex, y + 14, 5.5f, 1.4f, -0.785f, col(e * ic, 0xEFE8FF));
			fx.tri(ex - 5.8f, y + 18.8f, col(e * ic, 0xEFE8FF), ex - 3.2f, y + 19.4f, col(e * ic, 0xEFE8FF), ex - 4.6f, y + 16.4f, col(e * ic, 0xEFE8FF));
			// корзина
			int dx = x + w - 24;
			boolean hd = hit == 2000 + idx;
			fx.rect(dx - 11, y + 4, dx + 11, y + ROW - 6, col(e * (hd ? 0.34f : 0.0f), 0xFF5A6E));
			int tc = col(e * ic, hd ? 0xFFB0B8 : 0xEFE8FF);
			fx.rect(dx - 4.5f, y + 11, dx + 4.5f, y + 12.3f, tc);
			fx.rect(dx - 1.6f, y + 9.4f, dx + 1.6f, y + 11, tc);
			fx.rect(dx - 3.6f, y + 13.2f, dx + 3.6f, y + 21, col(e * ic * 0.9f, hd ? 0xFFB0B8 : 0xEFE8FF));
		}
	}

	private void footer(int x, int fy, float e) {
		if (mode == 0) {
			boolean on = hit == 3000;
			fx.rect(x + 12, fy + 8, x + PW - 12, fy + 34, col(e * (on ? 0.38f : 0.22f), 0x7A4DFF));
			fx.outline(x + 12, fy + 8, x + PW - 12, fy + 34, col(e * (on ? 0.6f : 0.3f), 0xC9B3FF));
		} else {
			fx.rect(x + 12, fy + 22, x + PW - 12, fy + 38, col(e * 0.35f, 0x000000));
			fx.outline(x + 12, fy + 22, x + PW - 12, fy + 38, col(e * 0.5f, 0xC9B3FF));
			boolean ok = hit == 3001;
			boolean no = hit == 3002;
			fx.rect(x + PW - 118, fy + 50, x + PW - 64, fy + 72, col(e * (ok ? 0.55f : 0.35f), 0x7A4DFF));
			fx.rect(x + PW - 60, fy + 50, x + PW - 12, fy + 72, col(e * (no ? 0.35f : 0.16f), 0xFFFFFF));
		}
	}

	// ---------- управление ----------

	private void startAdd() {
		mode = 1;
		editing = "";
		input.setLength(0);
		error = "";
	}

	private void startRename(String name) {
		mode = 2;
		editing = name;
		input.setLength(0);
		input.append(name);
		error = "";
	}

	private void commit() {
		String n = input.toString().trim();
		String err = AccountStore.validate(n, mode == 2 ? editing : "");
		if (err != null) {
			error = err;
			return;
		}
		if (mode == 1) {
			AccountStore.add(n);
		} else if (!n.equals(editing)) {
			AccountStore.rename(editing, n);
		}
		mode = 0;
		error = "";
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button != 0) return super.mouseClicked(mx, my, button);
		int h = pick(mx, my);
		if (h == 3003) {
			close();
			return true;
		}
		if (h == 3000) {
			startAdd();
		} else if (h == 3001) {
			commit();
		} else if (h == 3002) {
			mode = 0;
			error = "";
		} else if (h >= 2000 && h < 3000) {
			int idx = h - 2000;
			if (idx < names.size()) AccountStore.remove(names.get(idx));
		} else if (h >= 1000 && h < 2000) {
			int idx = h - 1000;
			if (idx < names.size()) startRename(names.get(idx));
		} else if (h >= 0 && h < names.size()) {
			String n = names.get(h);
			if (h == 0) AccountStore.switchToMain();
			else AccountStore.switchTo(n);
			net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
					net.minecraft.client.sound.PositionedSoundInstance.master(net.minecraft.sound.SoundEvents.UI_BUTTON_CLICK, 1.0f));
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		if (mode == 0 && names.size() > MAX_ROWS) {
			scroll = Math.max(0, Math.min(names.size() - MAX_ROWS, scroll - (int) Math.signum(amount)));
			return true;
		}
		return super.mouseScrolled(mx, my, amount);
	}

	@Override
	public boolean charTyped(char c, int modifiers) {
		if (mode != 0 && input.length() < 16 && (Character.isLetterOrDigit(c) || c == '_') && c < 128) {
			input.append(c);
			error = "";
			return true;
		}
		return super.charTyped(c, modifiers);
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (key == GLFW.GLFW_KEY_ESCAPE) {
			if (mode != 0) {
				mode = 0;
				error = "";
			} else {
				close();
			}
			return true;
		}
		if (mode != 0) {
			if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
				commit();
				return true;
			}
			if (key == GLFW.GLFW_KEY_BACKSPACE && input.length() > 0) {
				input.setLength(input.length() - 1);
				error = "";
				return true;
			}
			if (key == GLFW.GLFW_KEY_V && Screen.hasControlDown()) {
				String clip = MinecraftClient.getInstance().keyboard.getClipboard();
				for (int i = 0; i < clip.length() && input.length() < 16; i++) {
					char c = clip.charAt(i);
					if ((Character.isLetterOrDigit(c) || c == '_') && c < 128) input.append(c);
				}
				return true;
			}
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}
}
