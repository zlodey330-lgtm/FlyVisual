package com.flyvisual.fpsboost;

import com.flyvisual.hud.Notifications;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.List;

/**
 * Окно готового профиля: показывает найденные характеристики, выбранный профиль и снизу индикатор применения.
 * Без длинной анимации анализа. Esc до применения = отмена.
 */
public class ProfileScreen extends Screen {
	private static final float APPLY_AT = 1.9f;
	private static final float TOTAL = 3.2f;
	private static final float AUTO_CLOSE = 4.6f;

	private final Screen parent;
	private final int tier;
	private HardwareInfo hw;
	private List<String> highlights;
	private long startMs;
	private boolean applied;
	private boolean closing;
	private long closeMs;

	public ProfileScreen(Screen parent, int tier) {
		super(Text.literal("Профиль"));
		this.parent = parent;
		this.tier = Math.max(0, Math.min(2, tier));
	}

	@Override
	protected void init() {
		if (hw == null) {
			startMs = Util.getMeasuringTimeMs();
			hw = HardwareInfo.get();
			highlights = PerfProfile.highlights(tier, null);
		}
	}

	private float time() {
		return (Util.getMeasuringTimeMs() - startMs) / 1000.0f;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void close() {
		if (this.client != null) this.client.setScreen(parent);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == 256 || keyCode == 257 || keyCode == 335) {
			if (!closing) {
				closing = true;
				closeMs = Util.getMeasuringTimeMs();
			}
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (time() >= TOTAL && !closing) {
			closing = true;
			closeMs = Util.getMeasuringTimeMs();
			return true;
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		float t = time();
		if (!applied && t >= APPLY_AT) {
			applied = true;
			try {
				PerfProfile.apply(tier, null);
				Notifications.push("Профиль «" + PerfProfile.NAMES[tier] + "» применён", true);
			} catch (Throwable e) {
				FpsBoostInit.LOGGER.warn("Профиль: не удалось применить", e);
			}
		}
		float fade = Math.min(1.0f, t / 0.35f);
		if (closing || t >= AUTO_CLOSE) {
			if (!closing) {
				closing = true;
				closeMs = Util.getMeasuringTimeMs();
			}
			fade *= 1.0f - PerfUi.clamp01((Util.getMeasuringTimeMs() - closeMs) / 250.0f);
			if (fade <= 0.0f) {
				close();
				return;
			}
		}
		int accent = PerfUi.accent();
		int col = PerfProfile.COLORS[tier] & 0xFFFFFF;
		if (parent != null) parent.render(ctx, -1, -1, delta);
		PerfUi.background(ctx, this.width, this.height, t, col);

		final int w = 380;
		final int h = 214;
		float sc = Math.min(1.0f, Math.min((this.width - 8.0f) / w, (this.height - 8.0f) / h));
		float pop = 0.94f + 0.06f * PerfUi.ease(t / 0.4f);
		ctx.getMatrices().push();
		ctx.getMatrices().translate(this.width / 2.0f, this.height / 2.0f, 0.0f);
		ctx.getMatrices().scale(sc * pop, sc * pop, 1.0f);
		ctx.getMatrices().translate(-w / 2.0f, -h / 2.0f, 0.0f);
		PerfUi.panel(ctx, 0, 0, w, h, t, col, fade);

		PerfUi.text(ctx, textRenderer, "ПРОФИЛЬ ПРОИЗВОДИТЕЛЬНОСТИ", 18, 14, 0xA9B1C0, fade);
		PerfUi.text(ctx, textRenderer, "«" + PerfProfile.NAMES[tier] + "»", 18, 26, col, fade);
		PerfUi.text(ctx, textRenderer, PerfProfile.SUBTITLES[tier], 18 + textRenderer.getWidth("«" + PerfProfile.NAMES[tier] + "»") + 8, 26,
				0xFFFFFF, fade * 0.7f);
		ctx.fill(18, 40, w - 18, 41, PerfUi.argb(0xFFFFFF, 0.10f * fade));

		// Найденные характеристики
		String[] labels = {"Процессор", "Видеокарта", "Память"};
		String[] values = {hw.cpuName + "  ·  потоков: " + hw.threads, hw.gpuName,
				AutoTuneScreen.gb(hw.ramTotalMb) + " ГБ  ·  игре доступно " + AutoTuneScreen.gb(hw.heapMaxMb) + " ГБ"};
		for (int i = 0; i < 3; i++) {
			float a = PerfUi.ease((t - 0.25f - i * 0.2f) / 0.35f);
			if (a <= 0.0f) continue;
			int y = 50 + i * 22;
			int x = 18 + (int) ((1.0f - a) * 12.0f);
			PerfUi.text(ctx, textRenderer, labels[i], x, y, 0x8C93A0, fade * a);
			PerfUi.text(ctx, textRenderer, PerfUi.fit(textRenderer, values[i], w - 36), x, y + 10, 0xEDEDF2, fade * a);
		}
		// Что включит профиль
		float ha = PerfUi.ease((t - 0.9f) / 0.4f);
		PerfUi.text(ctx, textRenderer, "Что изменится", 18, 120, 0x8C93A0, fade * ha);
		for (int i = 0; i < highlights.size(); i++) {
			float a = PerfUi.ease((t - 1.0f - i * 0.15f) / 0.35f);
			if (a <= 0.0f) continue;
			int y = 132 + i * 11;
			ctx.fill(18, y + 3, 21, y + 6, PerfUi.argb(col, fade * a));
			PerfUi.text(ctx, textRenderer, highlights.get(i), 26 + (int) ((1.0f - a) * 10.0f), y, 0xDDE2EA, fade * a);
		}
		// Подсказка, подходит ли профиль железу
		int rec = hw.tier();
		float ra = PerfUi.ease((t - 1.6f) / 0.4f);
		if (rec != tier) {
			PerfUi.text(ctx, textRenderer, "Ваш ПК: оценка " + hw.score + "/100, лучше подойдёт «" + PerfProfile.NAMES[rec] + "»",
					18, 178, 0xFFD27F, fade * ra);
		} else {
			PerfUi.text(ctx, textRenderer, "Ваш ПК: оценка " + hw.score + "/100, этот профиль вам подходит", 18, 178, 0x7FD88C, fade * ra);
		}

		// Индикатор применения
		float prog = PerfUi.clamp01((t - 0.6f) / (TOTAL - 0.6f));
		boolean done = t >= TOTAL;
		String stage = t < APPLY_AT ? "Подготовка параметров..." : done ? "Готово" : "Применение настроек...";
		PerfUi.text(ctx, textRenderer, stage, 18, h - 31, done ? 0x7FD88C : 0xFFFFFF, fade);
		PerfUi.text(ctx, textRenderer, Math.round(prog * 100) + "%", w - 18 - textRenderer.getWidth(Math.round(prog * 100) + "%"), h - 31,
				0xFFFFFF, fade);
		PerfUi.bar(ctx, 18, h - 18, w - 36, 6, prog, t, done ? 0x7FD88C : col, fade);
		ctx.getMatrices().pop();
	}
}
