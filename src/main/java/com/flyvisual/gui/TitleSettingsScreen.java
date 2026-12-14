package com.flyvisual.gui;

import com.flyvisual.module.impl.ThemeSwitch;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Настройки оформления прямо из главного меню: тема, живая заставка при загрузке, цвет классического меню.
 * Меню остаётся на фоне и меняется сразу. Esc и «Готово» возвращают в главное меню клиента.
 */
public class TitleSettingsScreen extends Screen {
	private static final int[] COLORS = {0, 0x4DA3FF, 0x39D98A, 0xFF5C8A, 0xFFB020, 0xFF6A3D, 0x22D3EE, 0xE5E7EB};
	private Screen menu;
	private final List<int[]> zones = new ArrayList<>();
	private final float[] hover = new float[40];
	private long lastNs = System.nanoTime();

	public TitleSettingsScreen(Screen menu) {
		super(Text.literal("Оформление"));
		this.menu = menu;
	}

	@Override
	protected void init() {
		menu.init(client, width, height);
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return true;
	}

	@Override
	public void close() {
		client.setScreen(menu);
	}

	private boolean silver() {
		return ThemeSwitch.silver();
	}

	private int accent() {
		return silver() ? 0xB8BDC5 : TitleTheme.map(0xB79CFF);
	}

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		long now = System.nanoTime();
		float dt = Math.min(0.05f, (now - lastNs) / 1.0e9f);
		lastNs = now;
		menu.render(ctx, -10000, -10000, delta);
		ctx.fill(0, 0, width, height, 0xA0000000);
		zones.clear();
		int pw = Math.min(width - 16, 372), ph = Math.min(height - 16, 300);
		int px = (width - pw) / 2, py = (height - ph) / 2;
		int acc = accent();
		UiShapes.roundRect(ctx, px - 1, py - 1, pw + 2, ph + 2, 9, UiShapes.mulA(0xFF000000 | acc, 0.35f));
		UiShapes.roundRect(ctx, px, py, pw, ph, 8, silver() ? 0xF01E2024 : 0xF0141024);
		ctx.drawText(textRenderer, "Оформление меню и загрузки", px + 14, py + 12, 0xFFFFFFFF, false);

		int y = py + 32;
		label(ctx, "Тема главного меню", px + 14, y);
		int cw = (pw - 28 - 8) / 2;
		card(ctx, 0, px + 14, y + 12, cw, 32, "Классика", "Фиолетовая, с цветом на выбор", !silver(), mx, my);
		card(ctx, 1, px + 14 + cw + 8, y + 12, cw, 32, "Серебро", "Серая, строгая", silver(), mx, my);

		y += 54;
		label(ctx, "Экран загрузки Minecraft", px + 14, y);
		boolean forced = silver();
		toggle(ctx, 2, px + 14, y + 12, pw - 28, forced ? "Живая заставка (в теме «Серебро» всегда включена)" : "Живая заставка вместо экрана Mojang",
				forced || ThemeSwitch.liveSplash(), !forced, mx, my);
		toggle(ctx, 3, px + 14, y + 36, pw - 28, "Звук вспышки в конце заставки", ThemeSwitch.chime(), true, mx, my);
		boolean splash = ThemeSwitch.splashActive();
		int ry = y + 62;
		ctx.drawText(textRenderer, "Минимум показа: " + String.format("%.1f", ThemeSwitch.minSeconds()) + " с", px + 14, ry + 5, splash ? 0xFFDDE0E8 : 0xFF777A82, false);
		small(ctx, 4, px + pw - 14 - 50, ry, 24, 18, "−", splash, mx, my);
		small(ctx, 5, px + pw - 14 - 24, ry, 24, 18, "+", splash, mx, my);

		y = ry + 28;
		label(ctx, silver() ? "Цвет классического меню (сейчас выбрана «Серебро»)" : "Цвет классического меню", px + 14, y);
		int sw = Math.min(30, (pw - 28 - 7 * 6) / 8);
		int cur = TitleTheme.color();
		for (int i = 0; i < COLORS.length; i++) {
			int x = px + 14 + i * (sw + 6);
			int c = COLORS[i] == 0 ? TitleTheme.DEFAULT : COLORS[i];
			boolean sel = (COLORS[i] == 0 ? TitleTheme.DEFAULT : COLORS[i]) == cur;
			boolean hv = zone(10 + i, x, y + 12, sw, 18, mx, my);
			float h = anim(10 + i, hv, dt);
			UiShapes.roundRect(ctx, x - 2, y + 10, sw + 4, 22, 6, sel ? 0xFFFFFFFF : UiShapes.mulA(0xFFFFFFFF, 0.12f + 0.3f * h));
			UiShapes.roundRect(ctx, x, y + 12, sw, 18, 5, 0xFF000000 | c);
		}
		y += 40;
		label(ctx, "Шрифт меню и экранов", px + 14, y);
		int fw = (pw - 28 - 2 * 6) / 3;
		for (int i = 0; i < com.flyvisual.util.UiFont.NAMES.length; i++) {
			int x = px + 14 + i * (fw + 6);
			boolean sel = com.flyvisual.util.UiFont.mode() == i;
			boolean fh = zone(20 + i, x, y + 12, fw, 20, mx, my);
			float fe = anim(20 + i, fh, dt);
			UiShapes.roundRect(ctx, x - 1, y + 11, fw + 2, 22, 7, sel ? (0xFF000000 | acc) : UiShapes.mulA(0xFFFFFFFF, 0.1f + 0.2f * fe));
			UiShapes.roundRect(ctx, x, y + 12, fw, 20, 6, silver() ? 0xFF2B2E33 : 0xFF1D1633);
			net.minecraft.text.Text ft = net.minecraft.text.Text.literal(com.flyvisual.util.UiFont.NAMES[i]).setStyle(
					i == 0 ? net.minecraft.text.Style.EMPTY.withFont(new net.minecraft.util.Identifier("flyvisual", "ui"))
							: i == 1 ? net.minecraft.text.Style.EMPTY.withFont(new net.minecraft.util.Identifier("flyvisual", "ui2"))
							: net.minecraft.text.Style.EMPTY);
			ctx.drawCenteredTextWithShadow(textRenderer, ft, x + fw / 2, y + 18, 0xFFFFFFFF);
		}
		int bw = 110;
		int bx = px + pw - 14 - bw, by = py + ph - 14 - 24;
		boolean hv = zone(30, bx, by, bw, 24, mx, my);
		float h = anim(30, hv, dt);
		UiShapes.roundRect(ctx, bx - 1, by - 1, bw + 2, 26, 7, UiShapes.mulA(0xFF000000 | acc, 0.4f + 0.4f * h));
		UiShapes.roundRect(ctx, bx, by, bw, 24, 6, silver() ? 0xFF2B2E33 : 0xFF1D1633);
		ctx.drawCenteredTextWithShadow(textRenderer, "Готово", bx + bw / 2, by + 8, 0xFFFFFFFF);
	}

	private float anim(int id, boolean hv, float dt) {
		hover[id] += ((hv ? 1f : 0f) - hover[id]) * Math.min(1f, dt * 14f);
		return hover[id];
	}

	private boolean zone(int id, int x, int y, int w, int h, int mx, int my) {
		zones.add(new int[]{id, x, y, w, h});
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}

	private void label(DrawContext ctx, String s, int x, int y) {
		ctx.drawText(textRenderer, s, x, y, 0xFF9AA0AA, false);
	}

	private void card(DrawContext ctx, int id, int x, int y, int w, int h, String title, String sub, boolean sel, int mx, int my) {
		boolean hv = zone(id, x, y, w, h, mx, my);
		float e = anim(id, hv, 0.016f);
		int acc = accent();
		UiShapes.roundRect(ctx, x - 1, y - 1, w + 2, h + 2, 7, sel ? (0xFF000000 | acc) : UiShapes.mulA(0xFFFFFFFF, 0.1f + 0.2f * e));
		UiShapes.roundRect(ctx, x, y, w, h, 6, silver() ? 0xFF2B2E33 : 0xFF1D1633);
		ctx.drawText(textRenderer, title, x + 8, y + 6, 0xFFFFFFFF, false);
		String s = textRenderer.getWidth(sub) > w - 14 ? textRenderer.trimToWidth(sub, w - 20) + "…" : sub;
		ctx.drawText(textRenderer, s, x + 8, y + 18, 0xFF9AA0AA, false);
	}

	private void toggle(DrawContext ctx, int id, int x, int y, int w, String text, boolean on, boolean enabled, int mx, int my) {
		boolean hv = enabled && zone(id, x, y, w, 20, mx, my);
		float e = anim(id, hv, 0.016f);
		int acc = accent();
		UiShapes.roundRect(ctx, x, y, w, 20, 6, UiShapes.mulA(0xFFFFFFFF, enabled ? 0.06f + 0.06f * e : 0.03f));
		String t = textRenderer.getWidth(text) > w - 50 ? textRenderer.trimToWidth(text, w - 56) + "…" : text;
		ctx.drawText(textRenderer, t, x + 8, y + 6, enabled ? 0xFFE6E9EF : 0xFF777A82, false);
		int sx = x + w - 34, sy = y + 4;
		UiShapes.roundRect(ctx, sx, sy, 26, 12, 6, on ? (0xFF000000 | acc) : 0xFF3A3D44);
		int kx = on ? sx + 15 : sx + 2;
		UiShapes.roundRect(ctx, kx, sy + 2, 9, 8, 4, 0xFFFFFFFF);
	}

	private void small(DrawContext ctx, int id, int x, int y, int w, int h, String s, boolean enabled, int mx, int my) {
		boolean hv = enabled && zone(id, x, y, w, h, mx, my);
		float e = anim(id, hv, 0.016f);
		UiShapes.roundRect(ctx, x, y, w, h, 5, UiShapes.mulA(0xFFFFFFFF, enabled ? 0.08f + 0.1f * e : 0.03f));
		ctx.drawCenteredTextWithShadow(textRenderer, s, x + w / 2, y + 5, enabled ? 0xFFFFFFFF : 0xFF777A82);
	}

	private void swapMenu() {
		Screen next = TitleNav.create();
		if (next != null) {
			menu = next;
			menu.init(client, width, height);
		}
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button != 0) return super.mouseClicked(mx, my, button);
		for (int i = zones.size() - 1; i >= 0; i--) {
			int[] z = zones.get(i);
			if (mx >= z[1] && mx <= z[1] + z[3] && my >= z[2] && my <= z[2] + z[4]) {
				click(z[0]);
				return true;
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	private void click(int id) {
		MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
		switch (id) {
			case 0 -> {
				if (silver()) {
					ThemeSwitch.setSilver(false);
					swapMenu();
				}
			}
			case 1 -> {
				if (!silver()) {
					ThemeSwitch.setSilver(true);
					swapMenu();
				}
			}
			case 2 -> ThemeSwitch.setLiveSplash(!ThemeSwitch.liveSplash());
			case 3 -> ThemeSwitch.setChime(!ThemeSwitch.chime());
			case 4 -> ThemeSwitch.setMinSeconds(ThemeSwitch.minSeconds() - 0.2f);
			case 5 -> ThemeSwitch.setMinSeconds(ThemeSwitch.minSeconds() + 0.2f);
			case 20, 21, 22 -> {
				com.flyvisual.util.UiFont.setMode(id - 20);
				swapMenu();
			}
			case 30 -> close();
			default -> {
				if (id >= 10 && id < 10 + COLORS.length) {
					TitleTheme.setColor(COLORS[id - 10]);
					com.flyvisual.config.FlyConfig.save();
				}
			}
		}
	}
}
