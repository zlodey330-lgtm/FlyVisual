package com.flyvisual.fpsboost;

import com.flyvisual.gui.UiShapes;
import com.flyvisual.hud.Notifications;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/**
 * Окно «Автонастройка»: по шагам показывает, как определяются характеристики ПК, как оценивается система
 * и как подбирается и применяется профиль. Настройки применяются на предпоследнем шаге (Esc до этого = отмена).
 */
public class AutoTuneScreen extends Screen {
	private static final String[] STEP_NAMES = {"Обнаружение характеристик", "Процессор", "Видеокарта", "Оперативная память",
			"Анализ возможностей", "Подбор параметров", "Применение настроек"};
	private static final float FIRST = 0.5f;
	private static final float GAP = 1.3f;
	private static final float APPLY_AT = FIRST + 6 * GAP + 0.7f;
	private static final float TOTAL = FIRST + 6 * GAP + 1.7f;

	private final Screen parent;
	private HardwareInfo hw;
	private int tier;
	private final String[] details = new String[7];
	private long startMs;
	private boolean applied;
	private boolean closing;
	private long closeMs;

	public AutoTuneScreen(Screen parent) {
		super(Text.literal("Автонастройка"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		if (hw == null) {
			startMs = Util.getMeasuringTimeMs();
			hw = HardwareInfo.get();
			tier = hw.tier();
			details[0] = "Опрос системы и видеодрайвера";
			details[1] = hw.cpuName + "  ·  потоков: " + hw.threads;
			details[2] = hw.gpuName;
			details[3] = gb(hw.ramTotalMb) + " ГБ всего  ·  игре доступно " + gb(hw.heapMaxMb) + " ГБ";
			details[4] = "Оценка " + hw.score + " из 100  ·  " + tierWord(tier);
			details[5] = "Профиль «" + PerfProfile.NAMES[tier] + "»";
			details[6] = "Оптимизация и меню «Настроить»";
		}
	}

	static String gb(long mb) {
		double g = mb / 1024.0;
		return g >= 10 ? String.valueOf(Math.round(g)) : String.format(java.util.Locale.ROOT, "%.1f", g);
	}

	static String tierWord(int tier) {
		return tier == 0 ? "слабый ПК" : tier == 1 ? "средний ПК" : "мощный ПК";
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
		if (keyCode == 256 || (time() > TOTAL + 0.3f && (keyCode == 257 || keyCode == 335))) {
			beginClose();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	private void beginClose() {
		if (!closing) {
			closing = true;
			closeMs = Util.getMeasuringTimeMs();
		}
	}

	private float scale() {
		return Math.min(1.0f, Math.min((this.width - 8.0f) / PerfUi.W, (this.height - 8.0f) / PerfUi.H));
	}

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		float t = time();
		if (!applied && t >= APPLY_AT) {
			applied = true;
			try {
				PerfProfile.apply(tier, hw);
				Notifications.push("Автонастройка: применён профиль «" + PerfProfile.NAMES[tier] + "»", true);
			} catch (Throwable e) {
				FpsBoostInit.LOGGER.warn("Автонастройка: не удалось применить", e);
			}
		}
		float fade = Math.min(1.0f, t / 0.4f);
		if (closing) {
			fade *= 1.0f - PerfUi.clamp01((Util.getMeasuringTimeMs() - closeMs) / 250.0f);
			if (fade <= 0.0f) {
				close();
				return;
			}
		}
		int accent = PerfUi.accent();
		int tierColor = PerfProfile.COLORS[tier] & 0xFFFFFF;

		if (parent != null) parent.render(ctx, -1, -1, delta);
		PerfUi.background(ctx, this.width, this.height, t, accent);

		float sc = scale();
		int ox = (int) ((this.width - PerfUi.W * sc) / 2);
		int oy = (int) ((this.height - PerfUi.H * sc) / 2);
		float pop = 0.94f + 0.06f * PerfUi.ease(t / 0.5f);
		ctx.getMatrices().push();
		ctx.getMatrices().translate(this.width / 2.0f, this.height / 2.0f, 0.0f);
		ctx.getMatrices().scale(sc * pop, sc * pop, 1.0f);
		ctx.getMatrices().translate(-PerfUi.W / 2.0f, -PerfUi.H / 2.0f, 0.0f);

		PerfUi.panel(ctx, 0, 0, PerfUi.W, PerfUi.H, t, accent, fade);
		boolean done = t >= TOTAL;

		// Заголовок
		PerfUi.text(ctx, textRenderer, "АВТОНАСТРОЙКА", 18, 14, accent, fade);
		PerfUi.text(ctx, textRenderer, done ? "Готово: настройки применены" : "Подбираем настройки под ваш компьютер",
				18, 26, 0xFFFFFF, fade * 0.75f);
		ctx.fill(18, 38, PerfUi.W - 18, 39, PerfUi.argb(0xFFFFFF, 0.10f * fade));

		// Шаги
		for (int i = 0; i < STEP_NAMES.length; i++) {
			float start = FIRST + i * GAP;
			float a = PerfUi.ease((t - start) / 0.4f);
			if (a <= 0.0f) continue;
			int y = 46 + i * 24;
			int x = 18 + (int) ((1.0f - a) * 14.0f);
			boolean finished = t >= start + (i == 6 ? 1.2f : GAP - 0.1f) && (i < 6 || done || t >= TOTAL - 0.3f);
			if (finished) {
				PerfUi.check(ctx, x, y + 1, 0x7FD88C, fade * a);
			} else {
				PerfUi.spinner(ctx, x + 3, y + 4, 4, t, accent, fade * a);
			}
			PerfUi.text(ctx, textRenderer, STEP_NAMES[i], x + 14, y, finished ? 0xEDEDF2 : 0xFFFFFF, fade * a * (finished ? 0.9f : 1.0f));
			String d = PerfUi.typed(details[i], (t - start - 0.25f) / 0.8f);
			PerfUi.text(ctx, textRenderer, PerfUi.fit(textRenderer, d, 232), x + 14, y + 11, finished ? 0xA9B1C0 : 0xC5CCD8, fade * a);
		}

		// Правая колонка: сканер, затем кольцо с оценкой
		int cx = 352;
		int cy = 92;
		float analysisStart = FIRST + 4 * GAP;
		float ringA = PerfUi.ease((t - analysisStart) / 0.5f);
		if (ringA <= 0.0f) {
			// Радар: расходящиеся кольца и вращающаяся точка
			for (int k = 0; k < 3; k++) {
				float p = ((t * 0.5f + k / 3.0f) % 1.0f);
				PerfUi.ring(ctx, cx, cy, 8 + (int) (p * 40), 1.0f, accent, fade * (1.0f - p) * 0.5f);
			}
			double ang = t * 3.0;
			int rx = cx + (int) Math.round(Math.cos(ang) * 22);
			int ry = cy + (int) Math.round(Math.sin(ang) * 22);
			ctx.fill(rx - 2, ry - 2, rx + 3, ry + 3, PerfUi.argb(accent, fade));
			PerfUi.textCenter(ctx, textRenderer, "Сканирование...", cx, cy + 56, 0xFFFFFF, fade * 0.7f);
		} else {
			float fill = PerfUi.ease((t - analysisStart - 0.2f) / 1.4f);
			PerfUi.ring(ctx, cx, cy, 40, hw.score / 100.0f * fill, tierColor, fade * ringA);
			PerfUi.ring(ctx, cx, cy, 34, 0.0f, tierColor, fade * ringA * 0.5f);
			PerfUi.textCenter(ctx, textRenderer, String.valueOf(Math.round(hw.score * fill)), cx, cy - 8, 0xFFFFFF, fade * ringA);
			PerfUi.textCenter(ctx, textRenderer, "из 100", cx, cy + 4, 0xA9B1C0, fade * ringA);
			String[] labels = {"Процессор", "Видеокарта", "Память ПК", "Память игры"};
			int[] vals = {hw.cpuScore, hw.gpuScore, hw.ramScore, hw.heapScore};
			for (int i = 0; i < 4; i++) {
				float ba = PerfUi.ease((t - analysisStart - 0.5f - i * 0.15f) / 0.4f);
				if (ba <= 0.0f) continue;
				int by = 142 + i * 14;
				PerfUi.text(ctx, textRenderer, labels[i], 296, by, 0xC5CCD8, fade * ba);
				float bf = vals[i] / 100.0f * PerfUi.ease((t - analysisStart - 0.6f - i * 0.15f) / 0.9f);
				PerfUi.bar(ctx, 358, by + 2, 66, 5, bf, t, tierColor, fade * ba);
			}
		}
		float profA = PerfUi.back((t - (FIRST + 5 * GAP)) / 0.5f);
		if (profA > 0.0f) {
			String name = "«" + PerfProfile.NAMES[tier] + "»";
			PerfUi.textCenter(ctx, textRenderer, "Профиль", cx, 204, 0xA9B1C0, fade * PerfUi.clamp01(profA));
			PerfUi.textCenter(ctx, textRenderer, name, cx, 215, tierColor, fade * PerfUi.clamp01(profA));
		}

		// Общий прогресс
		float prog = PerfUi.clamp01(t / TOTAL);
		PerfUi.bar(ctx, 18, PerfUi.H - 24, PerfUi.W - 36 - 70, 6, prog, t, done ? 0x7FD88C : accent, fade);
		PerfUi.text(ctx, textRenderer, Math.round(prog * 100) + "%", PerfUi.W - 18 - 62, PerfUi.H - 26, 0xFFFFFF, fade);
		if (done) {
			int bx = PerfUi.W - 18 - 50;
			int by = PerfUi.H - 30;
			boolean hover = hit(mx, my, bx, by, 50, 16);
			UiShapes.roundRect(ctx, bx - 14, by - 2, 64, 16, 5, PerfUi.argb(hover ? 0x7FD88C : accent, 0.9f * fade));
			PerfUi.textCenter(ctx, textRenderer, "Закрыть", bx + 18, by + 2, 0x101010, fade);
		} else if (!applied) {
			PerfUi.text(ctx, textRenderer, "Esc — отмена", 18, PerfUi.H - 14, 0x8C93A0, fade * 0.8f);
		}
		ctx.getMatrices().pop();
	}

	/** Попадание мыши в прямоугольник в координатах панели (учитывает масштаб). */
	private boolean hit(int mx, int my, int x, int y, int w, int h) {
		float sc = scale();
		float lx = (mx - this.width / 2.0f) / sc + PerfUi.W / 2.0f;
		float ly = (my - this.height / 2.0f) / sc + PerfUi.H / 2.0f;
		return lx >= x - 14 && lx < x + w && ly >= y - 2 && ly < y + h;
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0 && time() >= TOTAL && hit((int) mx, (int) my, PerfUi.W - 18 - 50, PerfUi.H - 30, 50, 16)) {
			beginClose();
			return true;
		}
		return super.mouseClicked(mx, my, button);
	}
}
