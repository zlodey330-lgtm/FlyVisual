package com.flyvisual.gui;

import com.flyvisual.config.FlyConfig;
import com.flyvisual.config.Theme;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Lang;
import com.flyvisual.module.Module;
import com.flyvisual.module.ModuleManager;
import com.flyvisual.module.impl.MacroModule;
import com.flyvisual.module.impl.RecordingModule;
import com.flyvisual.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Главное меню FlyVisual (Right Shift). Широкая панель:
 * слева сетка плиток-модулей, справа настройки выбранного модуля.
 * ЛКМ по плитке: включить/выключить и выбрать. ПКМ: только выбрать. Колесо мыши: прокрутка сетки.
 * Меню плавно открывается и закрывается, переключатели плавно двигаются.
 */
public class FlyMenuScreen extends Screen {
	private static final int MAX_W = 540;
	private static final int MAX_H = 296;
	private static final int HEAD = 48;
	private static final int FOOT = 38;
	private static final int PAD = 8;
	private static final int PANE_W = 178;
	private static final int COLS = 3;
	private static final int TILE_H = 34;
	private static final int GAP = 6;
	private static final int SW = 12;
	private static final int SW_GAP = 5;
	private static final int BTN_W = 86;
	private static final int BTN_H = 16;
	private static final int ROW_H = 24;
	private static final float OPEN_TIME = 0.22f;


	private Module selected;
	private int scroll;
	private float scrollF;
	private float scrollTarget;
	private Module descMod;
	private int descLines = 2;
	private DoubleSetting dragging;

	// Выбор любого цвета темы
	private static final int PICK_W = 128;
	private static final int SV_W = 112;
	private static final int SV_H = 70;
	private static final int HUE_H = 10;
	private boolean pickerOpen;
	private boolean dragSv;
	private boolean dragHue;
	private float pickH;
	private float pickS;
	private float pickV;

	/** Прогресс открытия 0..1 (линейный), из него считаются прозрачность и размер. */
	private float open = 0.0f;
	private boolean closing;
	private long lastNanos = System.nanoTime();

	private float alpha = 0.0f;
	private float scale = 0.9f;
	/** Дополнительный множитель прозрачности (для плавной смены панели настроек). */
	private float extra = 1.0f;
	private float paneAlpha = 1.0f;

	/** Редкие анимации с постоянными строковыми ключами (кнопки записи, поле поиска). */
	private final Map<String, Float> anims = new HashMap<>();
	/** Состояния анимаций настроек: на каждую настройку свой маленький массив (без склейки строк каждый кадр). */
	private final java.util.IdentityHashMap<Object, float[]> animObj = new java.util.IdentityHashMap<>();
	/** Состояния плиток: 0 включён, 1 наведение, 2 затемнение поиском, 3 блик, 4 был ли курсор, 5 волна от клика. */
	private float[][] tileSt = new float[0][];
	private String[] tileTitle = new String[0];
	private int tileTitleW = -1;

	/** Время с открытия меню и с выбора функции (для поэтапного появления). */
	private float age;
	private float paneAge = 1.0f;

	/** Автоматический облегчённый режим для слабых устройств. */
	private float perfAvg = 0.016f;
	private int perfFrames;
	private boolean lite;

	// Очередь текста: сначала рисуются все фигуры слоя, потом весь текст разом (в разы меньше переключений).
	private Object[] tqText = new Object[192];
	private int[] tqX = new int[192];
	private int[] tqY = new int[192];
	private int[] tqC = new int[192];
	private int tqN;
	private boolean defer;
	/** Если dimA больше нуля, текст смешивается с этим цветом (затемнение выключенных функций). */
	private int dimRgb;
	private float dimA;

	// Кэш описания выбранной функции
	private List<OrderedText> descCache = new ArrayList<>();
	private int descCacheLines;

	/** Экран, на который вернёмся при закрытии (главное меню или null в игре). */
	private final Screen parent;

	public FlyMenuScreen() {
		this(null);
	}

	public FlyMenuScreen(Screen parent) {
		super(Text.literal("FlyVisual"));
		this.parent = parent;
		List<Module> all = ModuleManager.all();
		if (!all.isEmpty()) {
			selected = all.get(0);
			String last = FlyConfig.get().lastModule;
			for (Module m : all) {
				if (m.getName().equals(last)) {
					selected = m;
					break;
				}
			}
			scroll = Math.max(0, FlyConfig.get().lastScroll);
			scrollF = scroll;
			scrollTarget = scroll;
		}
	}

	// ---------- Геометрия ----------

	private int pw() {
		return Math.min(width - 16, MAX_W);
	}

	private int ph() {
		return Math.min(height - 16, MAX_H);
	}

	private int left() {
		return (width - pw()) / 2;
	}

	private int top() {
		return (height - ph()) / 2;
	}

	private int right() {
		return left() + pw();
	}

	private int bottom() {
		return top() + ph();
	}

	private int gx1() {
		return left() + PAD;
	}

	private int gx2() {
		return right() - PAD - PANE_W - PAD;
	}

	private int gy1() {
		return top() + HEAD;
	}

	private int gy2() {
		return bottom() - FOOT;
	}

	private int px1() {
		return right() - PAD - PANE_W;
	}

	private int px2() {
		return right() - PAD;
	}

	private int tileW() {
		return (gx2() - gx1() - GAP * (COLS - 1)) / COLS;
	}

	// ---------- Вкладки ----------
	private int tab;
	private int[] slotArr = new int[0];
	private int slotCount;
	private final float[] tabAnim = new float[ModuleCategory.TABS.length];

	private void rebuildSlots() {
		List<Module> all = ModuleManager.all();
		slotArr = new int[all.size()];
		slotCount = 0;
		for (int i = 0; i < all.size(); i++) {
			boolean show = tab == ModuleCategory.ALL || ModuleCategory.of(all.get(i).getName()) == tab;
			slotArr[i] = show ? slotCount++ : -1;
		}
	}

	/** Место плитки в сетке для текущей вкладки или -1, если плитка скрыта. */
	private int slot(int i) {
		if (slotArr.length != ModuleManager.all().size()) rebuildSlots();
		return i >= 0 && i < slotArr.length ? slotArr[i] : -1;
	}

	private void setTab(int t) {
		if (t == tab) return;
		tab = t;
		rebuildSlots();
		scroll = 0;
		scrollF = 0;
		scrollTarget = 0;
		age = Math.min(age, 0.05f);
	}

	private int tabX(int i) {
		int n = ModuleCategory.TABS.length;
		int w = (pw() - 2 * PAD - (n - 1) * 4) / n;
		return left() + PAD + i * (w + 4);
	}

	private int tabW() {
		int n = ModuleCategory.TABS.length;
		return (pw() - 2 * PAD - (n - 1) * 4) / n;
	}

	private int tabY() {
		return top() + 28;
	}

	private void drawTabs(DrawContext ctx, int mouseX, int mouseY, float dt) {
		beginPass(ctx);
		int y = tabY();
		int w = tabW();
		for (int i = 0; i < ModuleCategory.TABS.length; i++) {
			int x = tabX(i);
			boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 15;
			float target = i == tab ? 1.0f : hover ? 0.45f : 0.0f;
			tabAnim[i] += (target - tabAnim[i]) * Math.min(1.0f, dt * 16.0f);
			float k = tabAnim[i];
			rr(ctx, x, y, w, 15, 5, lerp(MenuStyles.tile(), mulA(MenuStyles.accent(), 0.85f), k));
			String name = ModuleCategory.TABS[i];
			text(ctx, name, x + (w - textRenderer.getWidth(name)) / 2, y + 4, lerp(MenuStyles.textDim(), 0xFFFFFFFF, Math.min(1.0f, k * 1.4f)));
		}
		endPass(ctx);
	}

	private boolean tabClick(double mx, double my) {
		int y = tabY();
		if (my < y || my >= y + 15) return false;
		int w = tabW();
		for (int i = 0; i < ModuleCategory.TABS.length; i++) {
			int x = tabX(i);
			if (mx >= x && mx < x + w) {
				if (i == ModuleCategory.CONFIGS) {
					MinecraftClient.getInstance().setScreen(new ConfigsScreen(this));
				} else if (i == ModuleCategory.SHOP) {
					MinecraftClient.getInstance().setScreen(new com.flyvisual.gui.arcade.ShopScreen(this));
				} else if (i == ModuleCategory.MINIGAMES) {
					MinecraftClient.getInstance().setScreen(new com.flyvisual.gui.arcade.ArcadeScreen(this));
				} else {
					setTab(i);
				}
				return true;
			}
		}
		return false;
	}

	private int rows() {
		if (slotArr.length != ModuleManager.all().size()) rebuildSlots();
		return (slotCount + COLS - 1) / COLS;
	}

	private int contentH() {
		return rows() * (TILE_H + GAP) - GAP;
	}

	private int viewH() {
		return gy2() - gy1();
	}

	private int maxScroll() {
		return Math.max(0, contentH() - viewH());
	}

	private int tileX(int i) {
		return gx1() + (slot(i) % COLS) * (tileW() + GAP);
	}

	private int tileY(int i) {
		return gy1() + (slot(i) / COLS) * (TILE_H + GAP) - scroll;
	}

	private int btnX() {
		return right() - PAD - BTN_W;
	}

	private static final int CFG_W = 64;

	private int cfgX() {
		return swatchX(0) - 10 - CFG_W;
	}

	private int btnY() {
		return top() + 6;
	}

	private int swatchX(int i) {
		int n = Theme.PRESETS.length + 1;
		return btnX() - 12 - (n * (SW + SW_GAP) - SW_GAP) + i * (SW + SW_GAP);
	}

	private int swatchY() {
		return top() + 8;
	}

	private int pickX() {
		return right() - PAD - PICK_W;
	}

	private int pickY() {
		return top() + HEAD + 2;
	}

	private int pickHeight() {
		return 8 + SV_H + 6 + HUE_H + 8 + 12 + 6 + 18;
	}

	private int svX() {
		return pickX() + (PICK_W - SV_W) / 2;
	}

	private int svY() {
		return pickY() + 8;
	}

	private int hueY() {
		return svY() + SV_H + 6;
	}

	private void openPicker() {
		int rgb = FlyConfig.get().accentColor;
		float[] hsb = Color.RGBtoHSB((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, null);
		pickH = hsb[0];
		pickS = hsb[1];
		pickV = hsb[2];
		pickerOpen = true;
	}

	private void applyPicker() {
		FlyConfig.get().accentColor = Color.HSBtoRGB(pickH, pickS, pickV) & 0xFFFFFF;
		FlyConfig.get().menuTint = true;
	}

	private void dragPicker(double mx, double my) {
		if (dragSv) {
			pickS = (float) Math.max(0.0, Math.min(1.0, (mx - svX()) / (double) (SV_W - 1)));
			pickV = 1.0f - (float) Math.max(0.0, Math.min(1.0, (my - svY()) / (double) (SV_H - 1)));
			applyPicker();
		} else if (dragHue) {
			pickH = (float) Math.max(0.0, Math.min(0.999, (mx - svX()) / (double) (SV_W - 1)));
			applyPicker();
		}
	}

	private boolean inPicker(double mx, double my) {
		return mx >= pickX() && mx < pickX() + PICK_W && my >= pickY() && my < pickY() + pickHeight();
	}

	private int settingsTop() {
		return gy1() + 30 + descLineCount() * 10;
	}

	/** Сколько строк занимает описание выбранной функции (до 4), считаем один раз на функцию. */
	private int descLineCount() {
		if (selected == null) return 2;
		if (descMod != selected) {
			descMod = selected;
			String d = Lang.description(selected.getName(), selected.getDescription());
			descCache = textRenderer.wrapLines(Text.literal(d), PANE_W - 16);
			descLines = Math.max(1, Math.min(6, descCache.size()));
		}
		return descLines;
	}

	/** Высота блока с кнопками вверху настроек (у записи это «Начать запись» и «Автонастройка»). */
	private static final int REC_HEAD_H = 90;

	private int settingsScroll;

	private int headerH() {
		return selected instanceof RecordingModule ? REC_HEAD_H : 0;
	}

	private int rowY(int k) {
		return settingsTop() + headerH() - settingsScroll + k * ROW_H;
	}

	/** Насколько можно прокрутить список настроек (если он не помещается в панель). */
	private int settingsMaxScroll() {
		if (selected == null) return 0;
		int total = headerH() + selected.getVisibleSettings().size() * ROW_H;
		return Math.max(0, total - (gy2() - settingsTop()) + 2);
	}

	/** Красивый блок записи: большая кнопка начала и остановки, автонастройка с полосой хода, статус. */
	private void drawRecordHeader(DrawContext ctx, RecordingModule rec, int mouseX, int mouseY, float dt) {
		int x1 = px1() + 8;
		int w = px2() - px1() - 16;
		int y0 = settingsTop() - settingsScroll;
		long now = System.nanoTime();
		boolean recording = rec.isRecording();
		boolean tuning = rec.isTuning();

		// 1. Большая кнопка записи (красная, когда идёт запись)
		int by = y0 + 2;
		int bh = 30;
		boolean bHover = mouseX >= x1 && mouseX < x1 + w && mouseY >= by && mouseY < by + bh;
		float bv = animate("rec#start", bHover ? 1.0f : 0.0f, dt, 16.0f);
		int red = 0xFFE5484D;
		int base = recording ? red : MenuStyles.accent();
		float pulse = recording ? 0.5f + 0.5f * (float) Math.sin(now / 1.0e9 * 5.0) : 0.0f;
		rr(ctx, x1 - 2, by - 2, w + 4, bh + 4, 11, mulA(base, 0.14f + 0.26f * bv + 0.28f * pulse));
		rr(ctx, x1, by, w, bh, 9, lerp(MenuStyles.tile(), base, 0.55f + 0.38f * bv));
		int cx = x1 + 19;
		int cy = by + bh / 2;
		if (recording) {
			rr(ctx, cx - 6, cy - 6, 12, 12, 3, 0xFFFFFFFF);
		} else {
			rr(ctx, cx - 8, cy - 8, 16, 16, 8, 0xFFFFFFFF);
			rr(ctx, cx - 5, cy - 5, 10, 10, 5, red);
		}
		String startLabel;
		if (recording) {
			long sec = rec.recordingSeconds();
			startLabel = String.format(java.util.Locale.ROOT, "Остановить  %02d:%02d", sec / 60, sec % 60);
		} else {
			startLabel = "Начать запись";
		}
		text(ctx, startLabel, x1 + 36, by + (bh - 8) / 2, 0xFFFFFFFF);
		textRight(ctx, "F9", x1 + w - 9, by + (bh - 8) / 2, 0xB0FFFFFF);

		// 2. Автонастройка: во время подбора полоса показывает ход
		int ay = by + bh + 6;
		int ah = 26;
		boolean aHover = !tuning && mouseX >= x1 && mouseX < x1 + w && mouseY >= ay && mouseY < ay + ah;
		float av = animate("rec#tune", aHover ? 1.0f : 0.0f, dt, 16.0f);
		rr(ctx, x1, ay, w, ah, 8, lerp(MenuStyles.tile(), MenuStyles.tileHover(), av));
		if (tuning) {
			int fill = Math.max(10, (int) (w * clamp01(rec.tuneProgress())));
			rr(ctx, x1, ay, fill, ah, 8, mulA(MenuStyles.accent(), 0.55f));
		}
		rr(ctx, x1, ay, 4, ah, 2, MenuStyles.accent());
		String tuneLabel = tuning ? "Подбор настроек… " + (int) (rec.tuneProgress() * 100.0f) + "%" : "Автонастройка под мой ПК";
		text(ctx, tuneLabel, x1 + 14, ay + (ah - 8) / 2, MenuStyles.text());

		// 3. Статус: ход подбора, результат или подсказка
		String status = rec.tuneStatus();
		if (status == null || status.isEmpty()) {
			status = "Подберёт качество, разрешение и FPS так, чтобы не лагало ни запись, ни игра";
		}
		java.util.List<net.minecraft.text.OrderedText> lines = textRenderer.wrapLines(net.minecraft.text.Text.literal(status), w);
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			textOrdered(ctx, lines.get(i), x1 + 2, ay + ah + 7 + i * 10, MenuStyles.textDim());
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	// ---------- Цвета и анимации ----------

	private static float clamp01(float v) {
		return Math.max(0.0f, Math.min(1.0f, v));
	}

	private static int mulA(int argb, float m) {
		int a = Math.round(((argb >>> 24) & 0xFF) * clamp01(m));
		return (a << 24) | (argb & 0xFFFFFF);
	}

	private static int lerp(int c1, int c2, float t) {
		t = clamp01(t);
		int a = Math.round(((c1 >>> 24) & 0xFF) * (1 - t) + ((c2 >>> 24) & 0xFF) * t);
		int r = Math.round(((c1 >> 16) & 0xFF) * (1 - t) + ((c2 >> 16) & 0xFF) * t);
		int g = Math.round(((c1 >> 8) & 0xFF) * (1 - t) + ((c2 >> 8) & 0xFF) * t);
		int b = Math.round((c1 & 0xFF) * (1 - t) + (c2 & 0xFF) * t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	/** Цвет с учётом общей прозрачности меню. */
	private int col(int argb) {
		return mulA(argb, alpha * extra);
	}

	private void rect(DrawContext ctx, int x1, int y1, int x2, int y2, int argb) {
		int c = col(argb);
		if ((c >>> 24) == 0) return;
		ctx.fill(x1, y1, x2, y2, c);
	}

	/** Закруглённый прямоугольник с учётом прозрачности меню. */
	private void rr(DrawContext ctx, int x, int y, int w, int h, int r, int argb) {
		int c = col(argb);
		if ((c >>> 24) == 0) return;
		UiShapes.roundRect(ctx, x, y, w, h, r, c);
	}

	/** Круглый переключатель: серый выключен, горит цветом темы включён. Без надписей. */
	private void pill(DrawContext ctx, int px, int py, int pw, int ph, float on) {
		if (on > 0.03f) {
			rr(ctx, px - 2, py - 2, pw + 4, ph + 4, ph / 2 + 2, mulA(MenuStyles.accent(), 0.28f * on));
		}
		rr(ctx, px, py, pw, ph, ph / 2, lerp(MenuStyles.off(), MenuStyles.accent(), on));
		int knob = ph - 4;
		// во время переключения шарик чуть вытягивается, как капля
		int kw = knob + Math.round(4.0f * (float) Math.sin(Math.PI * on));
		int kx = px + 2 + Math.round((pw - kw - 4) * on);
		rr(ctx, kx, py + 2, kw, knob, knob / 2, lerp(0xFFB0B0B0, 0xFFFFFFFF, on));
	}

	private void outline(DrawContext ctx, int x1, int y1, int x2, int y2, int argb) {
		rect(ctx, x1, y1, x2, y1 + 1, argb);
		rect(ctx, x1, y2 - 1, x2, y2, argb);
		rect(ctx, x1, y1, x1 + 1, y2, argb);
		rect(ctx, x2 - 1, y1, x2, y2, argb);
	}

	// ---------- Очередь текста ----------

	private void growQueue() {
		int n = tqText.length * 2;
		tqText = java.util.Arrays.copyOf(tqText, n);
		tqX = java.util.Arrays.copyOf(tqX, n);
		tqY = java.util.Arrays.copyOf(tqY, n);
		tqC = java.util.Arrays.copyOf(tqC, n);
	}

	private void queue(Object t, int x, int y, int c) {
		if (tqN == tqText.length) growQueue();
		tqText[tqN] = t;
		tqX[tqN] = x;
		tqY[tqN] = y;
		tqC[tqN] = c;
		tqN++;
	}

	private int dimmed(int c) {
		if (dimA <= 0.0f) return c;
		return (c & 0xFF000000) | (lerp(c | 0xFF000000, dimRgb | 0xFF000000, dimA) & 0xFFFFFF);
	}

	/** Начало слоя: фигуры и свечения копятся, текст встаёт в очередь. */
	private void beginPass(DrawContext ctx) {
		MenuStyles.gfx().begin(ctx);
		tqN = 0;
		defer = true;
	}

	/** Отправляет на экран накопленное по порядку: фигуры, блики, потом текст. */
	private void flushNow(DrawContext ctx) {
		MenuStyles.gfx().flush();
		if (tqN == 0) return;
		ctx.draw();
		for (int i = 0; i < tqN; i++) {
			Object o = tqText[i];
			if (o instanceof String str) {
				ctx.drawText(textRenderer, str, tqX[i], tqY[i], tqC[i], true);
			} else {
				ctx.drawText(textRenderer, (OrderedText) o, tqX[i], tqY[i], tqC[i], true);
			}
			tqText[i] = null;
		}
		tqN = 0;
		ctx.draw();
	}

	private void endPass(DrawContext ctx) {
		flushNow(ctx);
		defer = false;
	}

	private void text(DrawContext ctx, String s, int x, int y, int argb) {
		int c = dimmed(col(argb));
		// Ванильный шрифт считает почти прозрачный цвет непрозрачным, поэтому такой текст не рисуем
		if (((c >>> 24) & 0xFF) < 12) return;
		if (defer) {
			queue(s, x, y, c);
			return;
		}
		ctx.draw(); // порядок слоёв: всё нарисованное раньше уходит на экран до текста
		ctx.drawText(textRenderer, s, x, y, c, true);
		ctx.draw();
	}

	private void textOrdered(DrawContext ctx, OrderedText s, int x, int y, int argb) {
		int c = dimmed(col(argb));
		if (((c >>> 24) & 0xFF) < 12) return;
		if (defer) {
			queue(s, x, y, c);
			return;
		}
		ctx.draw();
		ctx.drawText(textRenderer, s, x, y, c, true);
		ctx.draw();
	}

	private void textRight(DrawContext ctx, String s, int xRight, int y, int argb) {
		text(ctx, s, xRight - textRenderer.getWidth(s), y, argb);
	}

	/** Плавно двигает значение к цели; вызывается раз за кадр на каждый ключ. */
	private float animate(String key, float target, float dt, float speed) {
		float v = anims.getOrDefault(key, target);
		v += (target - v) * (1.0f - (float) Math.exp(-speed * dt));
		if (Math.abs(target - v) < 0.002f) v = target;
		anims.put(key, v);
		return v;
	}

	/** Массив состояний анимаций для объекта (настройки). Значения начинаются как «не задано». */
	private float[] st(Object o) {
		float[] a = animObj.get(o);
		if (a == null) {
			a = new float[4];
			java.util.Arrays.fill(a, Float.NaN);
			animObj.put(o, a);
		}
		return a;
	}

	/** Двигает a[i] к цели; первое обращение сразу ставит цель (без «разгона» при открытии). */
	private static float an(float[] a, int i, float target, float dt, float speed) {
		float v = a[i];
		if (Float.isNaN(v)) v = target;
		v += (target - v) * (1.0f - (float) Math.exp(-speed * dt));
		if (Math.abs(target - v) < 0.002f) v = target;
		a[i] = v;
		return v;
	}

	/** Обрезка по области с учётом масштаба анимации открытия. Всё накопленное до этого рисуется без обрезки. */
	private void scissor(DrawContext ctx, int x1, int y1, int x2, int y2) {
		flushNow(ctx);
		float cx = left() + pw() / 2.0f;
		float cy = top() + ph() / 2.0f;
		int a = Math.round(cx + (x1 - cx) * scale);
		int b = Math.round(cy + (y1 - cy) * scale);
		int c = Math.round(cx + (x2 - cx) * scale);
		int d = Math.round(cy + (y2 - cy) * scale);
		ctx.enableScissor(a, b, c, d);
	}

	/** Снимает обрезку, сначала дорисовав всё, что было внутри неё. */
	private void unscissor(DrawContext ctx) {
		flushNow(ctx);
		ctx.disableScissor();
	}

	/** Обрезает текст с «…», если он шире max пикселей. */
	private String fit(String s, int max) {
		if (textRenderer.getWidth(s) <= max) return s;
		if (ellW < 0) ellW = textRenderer.getWidth("…");
		return textRenderer.trimToWidth(s, Math.max(0, max - ellW)) + "…";
	}

	private int ellW = -1;

	private void select(Module m) {
		if (selected != m) {
			selected = m;
			paneAlpha = 0.0f;
			paneAge = 0.0f;
			settingsScroll = 0;
		}
		// Файл настроек не пишем на каждом клике: последний выбор сохранится при закрытии меню
		FlyConfig.get().lastModule = m.getName();
	}

	// ---------- Отрисовка ----------

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		long now = System.nanoTime();
		float raw = (now - lastNanos) / 1.0e9f;
		float dt = Math.min(raw, 0.05f);
		lastDt = dt;
		lastNanos = now;
		age = Math.min(age + dt, 100.0f);
		paneAge = Math.min(paneAge + dt, 5.0f);
		trackPerf(raw);

		open = clamp01(open + (closing ? -dt : dt) / OPEN_TIME);
		if (closing && open <= 0.0f) {
			// Возвращаемся на экран, откуда открыли (в главном меню это наше главное меню, а не ванильное)
			MinecraftClient.getInstance().setScreen(parent);
			return;
		}
		float inv = 1.0f - open;
		alpha = 1.0f - inv * inv * inv;
		// при открытии окно чуть «перелетает» размер и возвращается, при закрытии просто сжимается
		float e;
		if (closing) {
			e = alpha;
		} else {
			float x = open - 1.0f;
			e = 1.0f + 2.2f * x * x * x + 1.2f * x * x;
		}
		scale = 0.92f + 0.08f * e;
		paneAlpha += (1.0f - paneAlpha) * (1.0f - (float) Math.exp(-16.0f * dt));
		scrollTarget = Math.max(0, Math.min(scrollTarget, maxScroll()));
		scrollF += (scrollTarget - scrollF) * (1.0f - (float) Math.exp(-14.0f * dt));
		if (Math.abs(scrollTarget - scrollF) < 0.4f) scrollF = scrollTarget;
		scroll = Math.max(0, Math.min(maxScroll(), Math.round(scrollF)));
		extra = 1.0f;

		// Всё меню одной пачкой: ни одного лишнего сброса отрисовки внутри кадра
		ctx.draw(() -> renderAll(ctx, mouseX, mouseY, dt));
		super.render(ctx, mouseX, mouseY, delta);
	}

	/** Следит за скоростью кадров: если слабое устройство, декор автоматически облегчается. */
	private void trackPerf(float raw) {
		if (++perfFrames < 8) return;
		perfAvg += (Math.min(raw, 0.2f) - perfAvg) * 0.06f;
		boolean want = lite ? perfAvg > 0.024f : perfAvg > 0.034f;
		if (want != lite) {
			lite = want;
			MenuStyles.setLite(lite);
		}
	}

	private void renderAll(DrawContext ctx, int mouseX, int mouseY, float dt) {
		updateSearch(dt);
		MenuStyles.update(dt);
		MenuStyles.drawBackground(ctx, width, height, alpha);

		MatrixStack ms = ctx.getMatrices();
		ms.push();
		float cx = left() + pw() / 2.0f;
		float cy = top() + ph() / 2.0f;
		ms.translate(cx, cy, 0.0f);
		ms.scale(scale, scale, 1.0f);
		ms.translate(-cx, -cy, 0.0f);

		drawFrame(ctx, mouseX, mouseY);
		boolean covered = searchCovers(mouseX, mouseY);
		int tmx = covered ? -10000 : mouseX;
		int tmy = covered ? -10000 : mouseY;
		String hover = drawTiles(ctx, tmx, tmy, dt);
		drawTabs(ctx, tmx, tmy, dt);
		drawPane(ctx, tmx, tmy, dt);
		drawFooter(ctx, hover, mouseX, mouseY, dt);
		drawPicker(ctx);
		drawSearch(ctx, mouseX, mouseY, dt);
		MenuStyles.drawFront(ctx, left(), top(), right(), bottom(), alpha, mouseX, mouseY);

		ms.pop();
	}

	private void drawFrame(DrawContext ctx, int mouseX, int mouseY) {
		int l = left();
		int t = top();
		int r = right();
		int b = bottom();

		rr(ctx, l, t, r - l, b - t, 8, MenuStyles.panel());
		scissor(ctx, l, t, r, b);
		MenuStyles.drawPanelDecor(ctx, l, t, r, b, alpha);
		ctx.disableScissor();
		MenuStyles.drawBorder(ctx, l, t, r, b, alpha);

		beginPass(ctx);
		rr(ctx, l + 8, t, r - l - 16, 2, 1, MenuStyles.accent());
		rect(ctx, l, t + HEAD - 1, r, t + HEAD, MenuStyles.line());
		// мягкое свечение под цветной линией и бегущий блик
		MenuGfx g = MenuStyles.gfx();
		g.gradV(l + 10, t + 2, r - 10, t + 14, col(mulA(MenuStyles.accent(), 0.10f)), col(mulA(MenuStyles.accent(), 0.0f)));
		float cyc = (age % 3.6f) / 3.6f;
		float sweep = cyc * cyc * (3.0f - 2.0f * cyc);
		g.softBand(l - 40 + (r - l + 80) * sweep, 44.0f, t, t + 2, 0xFFFFFF, 0.75f * alpha, l + 8, r - 8);

		int flyW = textRenderer.getWidth("Fly");
		text(ctx, "Fly", l + PAD, t + 11, MenuStyles.accent());
		text(ctx, "Visual", l + PAD + flyW, t + 11, MenuStyles.text());

		// Цвета темы + свой цвет (радужный квадрат); при поиске плавно уходят, освобождая место
		extra = 1.0f - sf;
		int cur = FlyConfig.get().accentColor;
		boolean preset = false;
		for (int c : Theme.PRESETS) {
			if (c == cur) preset = true;
		}
		int n = Theme.PRESETS.length;
		for (int i = 0; i <= n; i++) {
			int sx = swatchX(i);
			int sy = swatchY();
			boolean custom = i == n;
			boolean sel = custom ? (!preset || pickerOpen) : Theme.PRESETS[i] == cur;
			if (sel) {
				rr(ctx, sx - 2, sy - 2, SW + 4, SW + 4, 5, 0xFFFFFFFF);
			}
			if (custom) {
				for (int xx = 0; xx < SW; xx += 2) {
					rect(ctx, sx + xx, sy + 1, sx + xx + 2, sy + SW - 1, 0xFF000000 | ColorUtil.hsv(xx / (float) SW * 360.0f, 0.85f, 1.0f));
				}
			} else {
				rr(ctx, sx, sy, SW, SW, 4, 0xFF000000 | Theme.PRESETS[i]);
			}
		}

		extra = 1.0f;
		// Кнопка HUD-редактора
		int bx = btnX();
		int by = btnY();
		boolean hover = mouseX >= bx && mouseX < bx + BTN_W && mouseY >= by && mouseY < by + BTN_H;
		rr(ctx, bx, by, BTN_W, BTN_H, 6, hover ? MenuStyles.btnHover() : MenuStyles.btn());
		String label = "Редактор HUD";
		text(ctx, label, bx + (BTN_W - textRenderer.getWidth(label)) / 2, by + 4, MenuStyles.text());

		extra = 1.0f - sf;
		int cx = cfgX();
		boolean hov2 = mouseX >= cx && mouseX < cx + CFG_W && mouseY >= by && mouseY < by + BTN_H;
		rr(ctx, cx, by, CFG_W, BTN_H, 6, hov2 ? MenuStyles.btnHover() : MenuStyles.btn());
		String l2 = "Конфиги";
		text(ctx, l2, cx + (CFG_W - textRenderer.getWidth(l2)) / 2, by + 4, MenuStyles.text());
		extra = 1.0f;
		endPass(ctx);
	}

	private void ensureTiles(int n) {
		if (tileSt.length == n) return;
		tileSt = new float[n][];
		tileTitle = new String[n];
		tileTitleW = -1;
		for (int i = 0; i < n; i++) {
			float[] a = new float[6];
			a[0] = Float.NaN;
			a[1] = Float.NaN;
			a[2] = Float.NaN;
			a[3] = 1.0f;
			tileSt[i] = a;
		}
	}

	/** Рисует сетку плиток. Возвращает описание модуля под курсором (или null). */
	private String drawTiles(DrawContext ctx, int mouseX, int mouseY, float dt) {
		List<Module> mods = ModuleManager.all();
		ensureTiles(mods.size());
		String hoverDesc = null;
		int gy1 = gy1();
		int gy2 = gy2();
		int tw = tileW();
		if (tw != tileTitleW) {
			tileTitleW = tw;
			for (int i = 0; i < mods.size(); i++) {
				tileTitle[i] = fit(Lang.module(mods.get(i).getName()), tw - 16);
			}
		}
		boolean searching = !query.isBlank();
		MenuGfx g = MenuStyles.gfx();

		scissor(ctx, gx1() - 2, gy1, gx2() + 2, gy2);
		beginPass(ctx);
		for (int i = 0; i < mods.size(); i++) {
			Module m = mods.get(i);
			int sl = slot(i);
			if (sl < 0) continue;
			int tx = tileX(i);
			int ty = tileY(i);
			if (ty + TILE_H <= gy1 || ty >= gy2) continue;
			float[] st = tileSt[i];

			boolean hover = mouseX >= tx && mouseX < tx + tw
					&& mouseY >= Math.max(ty, gy1) && mouseY < Math.min(ty + TILE_H, gy2);
			float en = an(st, 0, m.isEnabled() ? 1.0f : 0.0f, dt, 14.0f);
			float hv = an(st, 1, hover ? 1.0f : 0.0f, dt, 18.0f);
			float dim = an(st, 2, !searching || matchMods.contains(i) ? 1.0f : 0.32f, dt, 12.0f);

			// блик пробегает по плитке при наведении
			if (hover) {
				if (st[4] < 0.5f) st[3] = 0.0f;
				st[4] = 1.0f;
			} else {
				st[4] = 0.0f;
			}
			if (st[3] < 1.0f) st[3] = Math.min(1.0f, st[3] + dt * 2.6f);
			if (st[5] > 0.0f) st[5] = Math.max(0.0f, st[5] - dt * 2.4f);

			// появление волной от левого верхнего угла
			float ap = clamp01((age - 0.04f - (sl % COLS + sl / COLS) * 0.035f) / 0.26f);
			ap = 1.0f - (1.0f - ap) * (1.0f - ap) * (1.0f - ap);
			int dy = Math.round((1.0f - ap) * 9.0f);
			int y = ty + dy;
			extra = dim * ap;

			if (flashModT > 0.01f && m.getName().equals(flashMod)) {
				rr(ctx, tx - 3, y - 3, tw + 6, TILE_H + 6, 9, mulA(MenuStyles.accent(), 0.55f * flashModT));
			}
			if (st[5] > 0.01f) {
				int e = Math.round((1.0f - st[5]) * 8.0f) + 1;
				rr(ctx, tx - e, y - e, tw + 2 * e, TILE_H + 2 * e, 6 + e, mulA(MenuStyles.accent(), 0.42f * st[5]));
			}
			if (m == selected) {
				float pulse = 0.5f + 0.5f * (float) Math.sin(age * 3.0f);
				rr(ctx, tx - 3, y - 3, tw + 6, TILE_H + 6, 9, mulA(MenuStyles.accent(), 0.07f + 0.10f * pulse));
				rr(ctx, tx - 1, y - 1, tw + 2, TILE_H + 2, 7, MenuStyles.accent());
			}
			rr(ctx, tx, y, tw, TILE_H, 6, lerp(MenuStyles.tile(), MenuStyles.tileHover(), hv));
			if (st[3] < 1.0f && hv > 0.05f) {
				float p = st[3] * st[3] * (3.0f - 2.0f * st[3]);
				g.softBand(tx - 14 + (tw + 28) * p, 16.0f, y + 1, y + TILE_H - 1, 0xFFFFFF, 0.16f * alpha * extra, tx + 3, tx + tw - 3);
			}

			MenuStyles.tileDecor(g, i, tx, y, tw, TILE_H, alpha * extra);
			text(ctx, tileTitle[i], tx + 8, y + 6, lerp(MenuStyles.textOff(), MenuStyles.text(), en));

			// Переключатель
			pill(ctx, tx + 8, y + 19, 26, 12, en);

			if (hover) {
				hoverDesc = Lang.module(m.getName()) + ": " + Lang.description(m.getName(), m.getDescription());
			}
			extra = 1.0f;
		}
		unscissor(ctx);
		beginPass(ctx);

		// Полоса прокрутки
		if (maxScroll() > 0) {
			int vh = viewH();
			int barH = Math.max(12, vh * vh / contentH());
			int barY = gy1 + (vh - barH) * scroll / maxScroll();
			rect(ctx, gx2() + 3, barY, gx2() + 5, barY + barH, 0x60FFFFFF);
		}
		endPass(ctx);
		return hoverDesc;
	}

	/** Строки описания выбранной функции: считаем один раз на функцию и ширину. */
	private List<OrderedText> descLines() {
		descLineCount();
		return descCache;
	}

	private void drawPane(DrawContext ctx, int mouseX, int mouseY, float dt) {
		beginPass(ctx);
		drawPaneInner(ctx, mouseX, mouseY, dt);
		dimA = 0.0f;
		extra = 1.0f;
		endPass(ctx);
	}

	private void drawPaneInner(DrawContext ctx, int mouseX, int mouseY, float dt) {
		int px1 = px1();
		int px2 = px2();
		int gy1 = gy1();
		int gy2 = gy2();

		rr(ctx, px1, gy1, px2 - px1, gy2 - gy1, 6, MenuStyles.pane());
		if (selected == null) {
			String hint = "Выбери модуль";
			text(ctx, hint, px1 + (PANE_W - textRenderer.getWidth(hint)) / 2, gy1 + 20, MenuStyles.textDim());
			return;
		}

		extra = paneAlpha;

		text(ctx, fit(Lang.module(selected.getName()), PANE_W - 16), px1 + 8, gy1 + 8, MenuStyles.accent());

		List<OrderedText> lines = descLines();
		for (int i = 0; i < Math.min(6, lines.size()); i++) {
			textOrdered(ctx, lines.get(i), px1 + 8, gy1 + 22 + i * 10, MenuStyles.textDim());
		}
		rect(ctx, px1 + 8, settingsTop() - 4, px2 - 8, settingsTop() - 3, MenuStyles.line());

		if (selected instanceof MacroModule) {
			drawMacroPane(ctx, mouseX, mouseY);
			return;
		}

		List<DoubleSetting> settings = selected.getVisibleSettings();
		if (settings.isEmpty()) {
			text(ctx, "Настроек нет, только вкл/выкл", px1 + 8, settingsTop() + 4, MenuStyles.textDim());
			return;
		}

		settingsScroll = Math.max(0, Math.min(settingsMaxScroll(), settingsScroll));
		scissor(ctx, px1, settingsTop() - 3, px2, gy2);
		beginPass(ctx);
		if (selected instanceof RecordingModule rec) {
			drawRecordHeader(ctx, rec, mouseX, mouseY, dt);
		}
		boolean off = !selected.isEnabled();
		int stTop = settingsTop() - 3;
		for (int k = 0; k < settings.size(); k++) {
			DoubleSetting s = settings.get(k);
			int ry = rowY(k);
			if (ry + ROW_H <= stTop) continue;
			if (ry >= gy2) break;
			float[] ss = st(s);
			// строки появляются по очереди
			float rowIn = clamp01(paneAge * 9.0f - Math.min(k, 8) * 0.5f);
			extra = paneAlpha * rowIn;
			boolean cardRow = isCard(s);
			boolean dimRow = off && !s.isButton() && !cardRow;
			if (dimRow) {
				dimRgb = MenuStyles.disabled() & 0xFFFFFF;
				dimA = ((MenuStyles.disabled() >>> 24) & 0xFF) / 255.0f;
			}

			String label = Lang.setting(s.getName());
			if (flashSetT > 0.01f && k == flashSetIdx && selected.getName().equals(flashSetMod)) {
				rr(ctx, px1 + 4, ry, px2 - px1 - 8, ROW_H, 6, mulA(MenuStyles.accent(), 0.38f * flashSetT));
			}
			if (s.isButton() || cardRow) {
				int bx1 = px1 + 8;
				int bw = px2 - px1 - 16;
				boolean bh = mouseX >= bx1 && mouseX < bx1 + bw && mouseY >= ry + 1 && mouseY < ry + ROW_H - 1
						&& mouseY >= gy1 && mouseY < gy2;
				float hv = an(ss, 1, bh ? 1.0f : 0.0f, dt, 18.0f);
				rr(ctx, bx1 - 1, ry + 1, bw + 2, ROW_H - 2, 7, mulA(MenuStyles.accent(), 0.20f + 0.35f * hv));
				rr(ctx, bx1, ry + 2, bw, ROW_H - 4, 6, lerp(MenuStyles.tile(), MenuStyles.accent(), 0.45f + 0.4f * hv));
				String bl = cardRow ? fit(label + ": " + s.format(), bw - 22) + "  >" : label + "  >";
				text(ctx, bl, bx1 + (bw - textRenderer.getWidth(bl)) / 2, ry + 8, 0xFFFFFFFF);
			} else if (s.isToggle()) {
				float on = an(ss, 0, s.getBool() ? 1.0f : 0.0f, dt, 16.0f);
				int labW = px2 - px1 - 16 - 26 - 8;
				if (textRenderer.getWidth(label) <= labW) {
					text(ctx, label, px1 + 8, ry + 8, MenuStyles.text());
				} else {
					String[] two = twoLines(label, labW);
					text(ctx, two[0], px1 + 8, ry + 3, MenuStyles.text());
					text(ctx, two[1], px1 + 8, ry + 13, MenuStyles.text());
				}

				pill(ctx, px2 - 8 - 26, ry + 6, 26, 12, on);
			} else {
				String val = fit(s.format(), 70);
				boolean hueRow = isHueSetting(s);
				int swW = hueRow ? 18 : 0;
				text(ctx, fit(label, px2 - px1 - 16 - textRenderer.getWidth(val) - 8 - swW), px1 + 8, ry + 3, MenuStyles.text());
				textRight(ctx, val, px2 - 8 - swW, ry + 3, MenuStyles.textDim());
				if (hueRow) {
					// Окошко с выбранным цветом: видно, какой именно оттенок стоит
					int cw = 14;
					int cx = px2 - 8 - cw;
					rr(ctx, cx - 1, ry + 2, cw + 2, 12, 4, 0xB0FFFFFF);
					rr(ctx, cx, ry + 3, cw, 10, 3, 0xFF000000 | ColorUtil.hsv((float) s.get(), 0.9f, 1.0f));
				}

				int x1 = px1 + 8;
				int x2 = px2 - 8;
				int cy = ry + 17;
				boolean sh = dragging == s || (mouseX >= x1 - 4 && mouseX < x2 + 4 && mouseY >= ry + 8 && mouseY < ry + ROW_H
						&& mouseY >= gy1 && mouseY < gy2);
				float hv = an(ss, 2, sh ? 1.0f : 0.0f, dt, 18.0f);
				double frac = (s.get() - s.getMin()) / (s.getMax() - s.getMin());
				int fx = x1 + (int) Math.round(frac * (x2 - x1));
				if (isHueSetting(s)) {
					// Радужная дорожка: выбирай любой оттенок
					for (int xx = x1; xx < x2; xx += 3) {
						float hh = (xx - x1) / (float) (x2 - x1) * 360.0f;
						rect(ctx, xx, cy - 2, Math.min(xx + 3, x2), cy + 2, 0xFF000000 | ColorUtil.hsv(hh, 0.9f, 1.0f));
					}
				} else {
					rr(ctx, x1, cy - 2, x2 - x1, 4, 2, MenuStyles.off());
					if (fx > x1) {
						rr(ctx, x1, cy - 2, fx - x1, 4, 2, MenuStyles.accent());
					}
				}
				int kr = 4 + Math.round(1.5f * hv);
				if (hv > 0.03f) rr(ctx, fx - kr - 2, cy - kr - 2, 2 * kr + 4, 2 * kr + 4, kr + 2, mulA(MenuStyles.accent(), 0.30f * hv));
				rr(ctx, fx - kr, cy - kr, 2 * kr, 2 * kr, kr, 0xFFFFFFFF);
			}
			if (dimRow) {
				// Функция выключена: настройки затемнены и не меняются
				rect(ctx, px1 + 4, ry, px2 - 4, ry + ROW_H, MenuStyles.disabled());
				dimA = 0.0f;
			}
		}
		extra = 1.0f;
		unscissor(ctx);
		beginPass(ctx);
	}

	/** Ползунок выбора оттенка: в названии есть (hue) или это «Custom color N». */
	private static boolean isHueSetting(com.flyvisual.module.DoubleSetting s) {
		String n = s.getName();
		return n.endsWith("(hue)") || n.startsWith("Custom color ");
	}

	private static final int MROW = 20;
	private int macroFocus = -1;
	private int macroBind = -1;

	private int mFieldX() {
		return px1() + 8;
	}

	private int mFieldW() {
		return PANE_W - 16 - 50;
	}

	private int mKeyX() {
		return px2() - 8 - 46;
	}

	private int mRowY(int i) {
		return settingsTop() + i * MROW;
	}

	/** Какая строка макросов под мышкой (-1 нет) и что именно: 0 поле, 1 клавиша. */
	private int[] macroHit(double mx, double my) {
		for (int i = 0; i < MacroModule.COUNT; i++) {
			int ry = mRowY(i);
			if (ry + 16 > gy2()) break;
			if (my >= ry && my < ry + 16) {
				if (mx >= mFieldX() && mx < mFieldX() + mFieldW()) return new int[]{i, 0};
				if (mx >= mKeyX() && mx < mKeyX() + 46) return new int[]{i, 1};
			}
		}
		return new int[]{-1, -1};
	}

	private String macroText(int i) {
		String[] m = FlyConfig.get().macros;
		return m != null && i < m.length && m[i] != null ? m[i] : "";
	}

	private void setMacroText(int i, String s) {
		FlyConfig cfg = FlyConfig.get();
		if (cfg.macros == null || cfg.macros.length < MacroModule.COUNT) {
			String[] n = new String[MacroModule.COUNT];
			for (int k = 0; k < n.length; k++) n[k] = macroText(k);
			cfg.macros = n;
		}
		cfg.macros[i] = s;
		FlyConfig.save();
	}

	private int macroKey(int i) {
		int[] k = FlyConfig.get().macroKeys;
		return k != null && i < k.length ? k[i] : 0;
	}

	private void setMacroKey(int i, int code) {
		FlyConfig cfg = FlyConfig.get();
		if (cfg.macroKeys == null || cfg.macroKeys.length < MacroModule.COUNT) cfg.macroKeys = new int[MacroModule.COUNT];
		cfg.macroKeys[i] = code;
		FlyConfig.save();
	}

	/** Макросы прямо в меню: строка = поле текста/команды + кнопка клавиши. */
	private void drawMacroPane(DrawContext ctx, int mouseX, int mouseY) {
		boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
		for (int i = 0; i < MacroModule.COUNT; i++) {
			int ry = mRowY(i);
			if (ry + 16 > gy2()) break;
			int fx = mFieldX();
			int fw = mFieldW();
			boolean focus = macroFocus == i;
			rr(ctx, fx - 1, ry - 1, fw + 2, 18, 5, focus ? mulA(MenuStyles.accent(), 0.8f) : 0xFF2A2A2E);
			rr(ctx, fx, ry, fw, 16, 4, 0xFF1C1C20);
			String s = macroText(i);
			if (s.isEmpty() && !focus) {
				text(ctx, "Текст или /команда", fx + 4, ry + 4, 0xFF666670);
			} else {
				String shown = s;
				while (shown.length() > 0 && textRenderer.getWidth(shown) > fw - 10) shown = shown.substring(1);
				text(ctx, shown, fx + 4, ry + 4, MenuStyles.text());
				if (focus && blink) {
					rect(ctx, fx + 4 + textRenderer.getWidth(shown), ry + 3, fx + 5 + textRenderer.getWidth(shown), ry + 13, MenuStyles.text());
				}
			}
			int kx = mKeyX();
			boolean binding = macroBind == i;
			boolean hover = mouseX >= kx && mouseX < kx + 46 && mouseY >= ry && mouseY < ry + 16;
			rr(ctx, kx, ry, 46, 16, 4, binding ? MenuStyles.accent() : (hover ? 0xFF3A3A40 : 0xFF2A2A2E));
			String label;
			if (binding) {
				label = "...";
			} else if (macroKey(i) == 0) {
				label = "Клавиша";
			} else {
				label = macroKey(i) >= 1000 ? "Мышь " + (macroKey(i) - 999)
						: InputUtil.fromKeyCode(macroKey(i), 0).getLocalizedText().getString();
			}
			label = textRenderer.trimToWidth(label, 40);
			text(ctx, label, kx + (46 - textRenderer.getWidth(label)) / 2, ry + 4, MenuStyles.text());
		}
	}

	@Override
	public boolean charTyped(char chr, int modifiers) {
		if (macroFocus < 0 && macroBind < 0 && chr >= 32 && chr != 127 && !closing) {
			// Любая печатаемая буква сразу начинает поиск, ничего нажимать не нужно
			if (!(chr == ' ' && query.isEmpty())) {
				focusSearch();
				if (query.length() < 40) setQuery(query + chr);
			}
			return true;
		}
		if (macroFocus >= 0 && chr >= 32 && chr != 127) {
			String s = macroText(macroFocus);
			if (s.length() < 256) setMacroText(macroFocus, s + chr);
			return true;
		}
		return super.charTyped(chr, modifiers);
	}

	private int tintRowY() {
		return hueY() + HUE_H + 8 + 18;
	}

	private boolean inTintRow(double mx, double my) {
		return mx >= svX() && mx < svX() + SV_W && my >= tintRowY() - 2 && my < tintRowY() + 14;
	}

	private float tintAnim = Float.NaN;

	private void drawPicker(DrawContext ctx) {
		if (!pickerOpen) return;
		beginPass(ctx);
		int x = pickX();
		int y = pickY();
		rr(ctx, x - 1, y - 1, PICK_W + 2, pickHeight() + 2, 8, 0xFF3A3A3E);
		rr(ctx, x, y, PICK_W, pickHeight(), 7, 0xFF1A1A1E);

		int sx = svX();
		int sy = svY();
		for (int i = 0; i < SV_W; i++) {
			float sat = i / (float) (SV_W - 1);
			int topColor = 0xFF000000 | (Color.HSBtoRGB(pickH, sat, 1.0f) & 0xFFFFFF);
			ctx.fillGradient(sx + i, sy, sx + i + 1, sy + SV_H, col(topColor), col(0xFF000000));
		}
		int cx = sx + Math.round(pickS * (SV_W - 1));
		int cy = sy + Math.round((1.0f - pickV) * (SV_H - 1));
		rr(ctx, cx - 4, cy - 4, 8, 8, 4, 0xFFFFFFFF);
		rr(ctx, cx - 3, cy - 3, 6, 6, 3, 0xFF000000 | (Color.HSBtoRGB(pickH, pickS, pickV) & 0xFFFFFF));

		int hy = hueY();
		for (int i = 0; i < SV_W; i += 2) {
			rect(ctx, sx + i, hy, sx + i + 2, hy + HUE_H, 0xFF000000 | (Color.HSBtoRGB(i / (float) SV_W, 1.0f, 1.0f) & 0xFFFFFF));
		}
		int hx = sx + Math.round(pickH * (SV_W - 1));
		rr(ctx, hx - 2, hy - 2, 4, HUE_H + 4, 2, 0xFFFFFFFF);

		int rgb = FlyConfig.get().accentColor & 0xFFFFFF;
		rr(ctx, sx, hy + HUE_H + 8, 12, 12, 4, 0xFF000000 | rgb);
		text(ctx, String.format("#%06X", rgb), sx + 18, hy + HUE_H + 10, MenuStyles.text());

		// Переключатель: красить ли все стили в выбранный цвет
		int ty = tintRowY();
		tintAnim = an1(tintAnim, FlyConfig.get().menuTint ? 1.0f : 0.0f, 0.05f, 16.0f);
		text(ctx, "Все стили", sx, ty + 2, MenuStyles.text());
		pill(ctx, sx + SV_W - 26, ty, 26, 12, tintAnim);
		endPass(ctx);
	}

	private float an1(float v, float target, float dt, float speed) {
		if (Float.isNaN(v)) return target;
		v += (target - v) * (1.0f - (float) Math.exp(-speed * lastDt));
		return Math.abs(target - v) < 0.002f ? target : v;
	}

	private float lastDt = 0.016f;

	private String footSrc;
	private int footMax;
	private String[] footOut;

	/** Режет строку на одну или две строки по ширине: перенос по пробелу, хвост с «…». */
	private String[] twoLines(String s, int max) {
		if (textRenderer.getWidth(s) <= max) return new String[] {s, ""};
		String head = textRenderer.trimToWidth(s, max);
		int sp = head.lastIndexOf(' ');
		if (sp < head.length() / 3) sp = head.length();
		String first = head.substring(0, sp).trim();
		String rest = s.substring(Math.min(s.length(), sp)).trim();
		return new String[] {first, fit(rest, max)};
	}

	private String[] footFit(String s, int max) {
		if (s.equals(footSrc) && max == footMax) return footOut;
		footSrc = s;
		footMax = max;
		footOut = twoLines(s, max);
		return footOut;
	}

	private void footText(DrawContext ctx, String s, int max, int x, int y, int color) {
		String[] l = footFit(s, max);
		boolean two = !l[1].isEmpty();
		text(ctx, l[0], x, two ? y - 1 : y + 6, color);
		if (two) text(ctx, l[1], x, y + 9, color);
	}

	private void drawFooter(DrawContext ctx, String hoverDesc, int mouseX, int mouseY, float dt) {
		beginPass(ctx);
		drawFooterInner(ctx, hoverDesc, mouseX, mouseY, dt);
		endPass(ctx);
	}

	private void drawFooterInner(DrawContext ctx, String hoverDesc, int mouseX, int mouseY, float dt) {
		int fy = bottom() - FOOT + 2;
		int chip = chipAt(mouseX, mouseY);
		if (pickerOpen && inTintRow(mouseX, mouseY)) {
			footText(ctx, "Красит текущий стиль в выбранный цвет. При смене стиля цвет сбрасывается, и стиль возвращается к своей палитре",
					right() - left() - 2 * PAD, left() + PAD, fy, MenuStyles.text());
		} else if (chip >= 0) {
			footText(ctx, MenuStyles.DESCRIPTIONS[chip], right() - left() - 2 * PAD, left() + PAD, fy, MenuStyles.text());
		} else if (hoverDesc != null) {
			footText(ctx, hoverDesc, right() - left() - 2 * PAD, left() + PAD, fy, MenuStyles.text());
		} else if (selected != null && !selected.isEnabled() && !selected.getSettings().isEmpty()
				&& !(selected instanceof MacroModule)) {
			footText(ctx, "Включи функцию «" + Lang.module(selected.getName()) + "», чтобы менять её настройки",
					right() - left() - 2 * PAD, left() + PAD, fy, 0xFFFF6B6B);
		} else {
			footText(ctx, "ЛКМ: вкл/выкл  |  ПКМ: настройки  |  Колесо: прокрутка  |  Right Shift: закрыть",
					right() - left() - 2 * PAD, left() + PAD, fy, MenuStyles.textDim());
		}
		drawStyleBar(ctx, mouseX, mouseY, dt);
	}

	// ---------- Переключатель стилей оформления (самый низ меню) ----------

	private static final int CHIP_H = 12;

	private int styleBarY() {
		return bottom() - CHIP_H - 4;
	}

	// Раскладка кнопок стилей считается один раз на ширину окна, а не каждый кадр
	private int chipKey = -1;
	private int chipLabel;
	private final int[] chipWs = new int[MenuStyles.COUNT];
	private final int[] chipRel = new int[MenuStyles.COUNT];
	private final int[] chipNameW = new int[MenuStyles.COUNT];

	private void ensureChips() {
		int key = pw();
		if (key == chipKey) return;
		chipKey = key;
		chipLabel = textRenderer.getWidth("Стиль") + 10;
		int total = chipLabel;
		for (int i = 0; i < MenuStyles.COUNT; i++) {
			chipNameW[i] = textRenderer.getWidth(MenuStyles.NAMES[i]);
			total += chipNameW[i] + 12 + 4;
		}
		// на узком экране кнопки становятся компактнее
		int pad = total <= key - 2 * PAD ? 12 : 6;
		int x = chipLabel;
		for (int i = 0; i < MenuStyles.COUNT; i++) {
			chipWs[i] = chipNameW[i] + pad;
			chipRel[i] = x;
			x += chipWs[i] + 4;
		}
	}

	private int styleLabelW() {
		ensureChips();
		return chipLabel;
	}

	private int chipW(int i) {
		ensureChips();
		return chipWs[i];
	}

	private int chipX(int i) {
		ensureChips();
		return left() + PAD + chipRel[i];
	}

	/** Номер стиля под мышкой или -1. */
	private int chipAt(double mx, double my) {
		int y = styleBarY();
		if (my < y || my >= y + CHIP_H) return -1;
		for (int i = 0; i < MenuStyles.COUNT; i++) {
			int x = chipX(i);
			if (mx >= x && mx < x + chipW(i)) return i;
		}
		return -1;
	}

	private float[] chipSt;

	private void drawStyleBar(DrawContext ctx, int mouseX, int mouseY, float dt) {
		int y = styleBarY();
		int cur = MenuStyles.current();
		rect(ctx, left() + PAD, y - 3, right() - PAD, y - 2, MenuStyles.line());
		text(ctx, "Стиль", left() + PAD, y + 2, MenuStyles.textDim());

		// Подсветка выбранного стиля плавно переезжает на новую кнопку
		float hx = animate("style#x", chipX(cur), dt, 14.0f);
		float hw = animate("style#w", chipW(cur), dt, 14.0f);
		int ihx = Math.round(hx);
		int ihw = Math.round(hw);
		rr(ctx, ihx - 1, y - 1, ihw + 2, CHIP_H + 2, 7, mulA(MenuStyles.accent(), 0.22f));
		rr(ctx, ihx, y, ihw, CHIP_H, 6, mulA(MenuStyles.accent(), 0.30f));
		rr(ctx, ihx + ihw / 2 - 6, y + CHIP_H - 2, 12, 2, 1, MenuStyles.accent());

		int hover = chipAt(mouseX, mouseY);
		if (chipSt == null) {
			chipSt = new float[MenuStyles.COUNT];
			java.util.Arrays.fill(chipSt, Float.NaN);
		}
		for (int i = 0; i < MenuStyles.COUNT; i++) {
			int x = chipX(i);
			int cw = chipW(i);
			float hv = an(chipSt, i, i == hover ? 1.0f : 0.0f, dt, 18.0f);
			if (hv > 0.02f && i != cur) {
				rr(ctx, x, y, cw, CHIP_H, 6, mulA(MenuStyles.btnHover(), hv));
			}
			int tc = i == cur ? MenuStyles.text() : lerp(MenuStyles.textDim(), MenuStyles.text(), hv);
			text(ctx, MenuStyles.NAMES[i], x + (cw - chipNameW[i]) / 2, y + 2, tc);
		}
	}

	// ---------- Умный поиск ----------

	private static final int SF_H = 16;
	private static final int SR_H = 22;
	private static final int SR_MAX = 8;

	private static final class Row {
		SearchEngine.Hit hit;
		final String key;
		float a;
		float y;
		int slot;
		boolean alive = true;

		Row(SearchEngine.Hit hit, String key) {
			this.hit = hit;
			this.key = key;
		}
	}

	private String query = "";
	private boolean searchFocus;
	private int sel;
	private List<SearchEngine.Hit> hits = new ArrayList<>();
	private final java.util.Set<Integer> matchMods = new java.util.HashSet<>();
	private List<SearchEngine.Item> index;
	private final List<Row> rows = new ArrayList<>();
	private float sf;
	private float panelH;
	private float panelA;
	private float selY;
	private float noneA;
	private long caretT = System.nanoTime();
	private String flashMod;
	private float flashModT;
	private String flashSetMod;
	private int flashSetIdx = -1;
	private float flashSetT;

	private int sfX() {
		return left() + PAD + textRenderer.getWidth("FlyVisual") + 14;
	}

	private int sfY() {
		return top() + 6;
	}

	private int sfCompactW() {
		return Math.max(60, Math.min(120, cfgX() - 10 - sfX()));
	}

	private int sfExpandW() {
		return Math.max(sfCompactW(), Math.min(290, btnX() - 10 - sfX()));
	}

	private int sfW() {
		return Math.round(sfCompactW() + (sfExpandW() - sfCompactW()) * sf);
	}

	private int spX() {
		return sfX();
	}

	private int spY() {
		return top() + HEAD + 3;
	}

	private int spW() {
		return Math.max(sfExpandW(), Math.min(270, right() - PAD - spX()));
	}

	private boolean inField(double mx, double my) {
		return mx >= sfX() && mx < sfX() + sfW() && my >= sfY() && my < sfY() + SF_H;
	}

	private boolean searchCovers(double mx, double my) {
		return panelA > 0.04f && panelH > 2.0f && mx >= spX() && mx < spX() + spW() && my >= spY() && my < spY() + panelH;
	}

	private static float flerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	private void buildIndex() {
		index = new ArrayList<>();
		List<Module> mods = ModuleManager.all();
		for (int i = 0; i < mods.size(); i++) {
			Module m = mods.get(i);
			String id = m.getName();
			String ru = Lang.module(id);
			index.add(new SearchEngine.Item(SearchEngine.KIND_MODULE, i, 0, ru, "Функция", new String[]{ru, id}, new String[0],
					Lang.description(id, m.getDescription())));
			List<DoubleSetting> ss = m.getSettings();
			for (int k = 0; k < ss.size(); k++) {
				String sn = ss.get(k).getName();
				String sru = Lang.setting(sn);
				index.add(new SearchEngine.Item(SearchEngine.KIND_SETTING, i, k, sru, "Настройка • " + ru,
						new String[]{sru, sn}, new String[]{ru, id}, null));
			}
		}
		for (int i = 0; i < MenuStyles.COUNT; i++) {
			String n = MenuStyles.NAMES[i];
			index.add(new SearchEngine.Item(SearchEngine.KIND_ACTION, 0, i, "Стиль: " + n, "Оформление меню",
					new String[]{"Стиль меню " + n, "Menu style " + n, n}, new String[0], MenuStyles.DESCRIPTIONS[i]));
		}
		index.add(new SearchEngine.Item(SearchEngine.KIND_ACTION, 1, 0, "Редактор HUD", "Открыть", new String[]{"Редактор HUD", "HUD editor", "hud"},
				new String[0], "Перемещение элементов интерфейса"));
		index.add(new SearchEngine.Item(SearchEngine.KIND_ACTION, 1, 1, "Конфиги", "Открыть", new String[]{"Конфиги", "Configs", "config", "конфигурации", "пресеты"},
				new String[0], "Сохранение и загрузка наборов настроек"));
	}

	private void setQuery(String q) {
		query = q;
		caretT = System.nanoTime();
		if (index == null) buildIndex();
		matchMods.clear();
		if (q.trim().isEmpty()) {
			hits = new ArrayList<>();
		} else {
			List<SearchEngine.Hit> all = SearchEngine.search(index, q, 80);
			for (SearchEngine.Hit h : all) {
				matchMods.add(h.item.kind == SearchEngine.KIND_ACTION ? -1 : h.item.a);
			}
			hits = all.size() > SR_MAX ? new ArrayList<>(all.subList(0, SR_MAX)) : all;
		}
		sel = Math.max(0, Math.min(sel, Math.max(0, hits.size() - 1)));
		reconcile();
	}

	private void reconcile() {
		for (Row r : rows) r.alive = false;
		for (int i = 0; i < hits.size(); i++) {
			SearchEngine.Hit h = hits.get(i);
			Row found = null;
			for (Row r : rows) {
				if (r.key.equals(h.item.key) && !r.alive) {
					found = r;
					break;
				}
			}
			if (found == null) {
				found = new Row(h, h.item.key);
				found.y = i * SR_H + 6;
				rows.add(found);
			}
			found.hit = h;
			found.slot = i;
			found.alive = true;
		}
	}

	private void focusSearch() {
		if (!searchFocus) {
			searchFocus = true;
			pickerOpen = false;
			caretT = System.nanoTime();
		}
	}

	private void closeSearch() {
		searchFocus = false;
		sel = 0;
		setQuery("");
	}

	private void updateSearch(float dt) {
		sf += ((searchFocus ? 1.0f : 0.0f) - sf) * (1.0f - (float) Math.exp(-14.0f * dt));
		if (Math.abs(sf - (searchFocus ? 1.0f : 0.0f)) < 0.002f) sf = searchFocus ? 1.0f : 0.0f;
		float targetH = hits.isEmpty() ? (query.trim().isEmpty() ? 0.0f : 30.0f) : hits.size() * SR_H + 6;
		panelH += (targetH - panelH) * (1.0f - (float) Math.exp(-16.0f * dt));
		if (Math.abs(targetH - panelH) < 0.3f) panelH = targetH;
		boolean show = !query.trim().isEmpty();
		panelA += ((show ? 1.0f : 0.0f) - panelA) * (1.0f - (float) Math.exp(-18.0f * dt));
		if (panelA < 0.01f && !show) panelA = 0.0f;
		noneA += ((show && hits.isEmpty() ? 1.0f : 0.0f) - noneA) * (1.0f - (float) Math.exp(-18.0f * dt));
		selY += (sel * SR_H - selY) * (1.0f - (float) Math.exp(-20.0f * dt));
		for (int i = rows.size() - 1; i >= 0; i--) {
			Row r = rows.get(i);
			r.a += ((r.alive ? 1.0f : 0.0f) - r.a) * (1.0f - (float) Math.exp(-(r.alive ? 16.0f : 28.0f) * dt));
			r.y += (r.slot * SR_H - r.y) * (1.0f - (float) Math.exp(-18.0f * dt));
			if (!r.alive && r.a < 0.03f) rows.remove(i);
		}
		flashModT = Math.max(0.0f, flashModT - dt * 0.9f);
		flashSetT = Math.max(0.0f, flashSetT - dt * 0.8f);
	}

	private void drawMagnifier(DrawContext ctx, int x, int y, int argb) {
		rr(ctx, x, y, 8, 8, 4, argb);
		rr(ctx, x + 1, y + 1, 6, 6, 3, MenuStyles.btn());
		for (int i = 0; i < 3; i++) {
			rect(ctx, x + 6 + i, y + 6 + i, x + 8 + i, y + 8 + i, argb);
		}
	}

	private void drawSearch(DrawContext ctx, int mouseX, int mouseY, float dt) {
		beginPass(ctx);
		drawSearchInner(ctx, mouseX, mouseY, dt);
		extra = 1.0f;
		endPass(ctx);
	}

	private void drawSearchInner(DrawContext ctx, int mouseX, int mouseY, float dt) {
		int x = sfX();
		int y = sfY();
		int w = sfW();
		boolean hover = inField(mouseX, mouseY);
		float hv = animate("sf#h", hover ? 1.0f : 0.0f, dt, 18.0f);
		extra = 1.0f;
		if (sf > 0.02f) {
			rr(ctx, x - 2, y - 2, w + 4, SF_H + 4, 9, mulA(MenuStyles.accent(), 0.20f * sf));
		}
		rr(ctx, x, y, w, SF_H, 7, lerp(lerp(MenuStyles.btn(), MenuStyles.btnHover(), hv), MenuStyles.tileHover(), sf * 0.5f));
		if (sf > 0.02f) {
			outline(ctx, x + 1, y, x + w - 1, y + SF_H, mulA(MenuStyles.accent(), 0.55f * sf));
		}
		drawMagnifier(ctx, x + 6, y + 4, lerp(MenuStyles.textDim(), MenuStyles.accent(), sf));
		int tx = x + 20;
		int maxTextW = w - 20 - 16;
		if (query.isEmpty()) {
			String ph = sf > 0.5f ? "Поиск функций и настроек…" : "Поиск";
			text(ctx, fit(ph, w - 24), tx, y + 4, MenuStyles.textDim());
			if (sf > 0.6f && w > 200) {
				textRight(ctx, "Ctrl+F", x + w - 8, y + 4, mulA(MenuStyles.textDim(), 0.6f * sf));
			}
		} else {
			String shown = textRenderer.getWidth(query) > maxTextW ? textRenderer.trimToWidth(query, maxTextW, true) : query;
			text(ctx, shown, tx, y + 4, MenuStyles.text());
			if (searchFocus && ((System.nanoTime() - caretT) / 500_000_000L) % 2 == 0) {
				rect(ctx, tx + textRenderer.getWidth(shown) + 1, y + 3, tx + textRenderer.getWidth(shown) + 2, y + SF_H - 3, MenuStyles.accent());
			}
			boolean hx = mouseX >= x + w - 15 && mouseX < x + w - 3 && mouseY >= y && mouseY < y + SF_H;
			textRight(ctx, "×", x + w - 6, y + 4, hx ? MenuStyles.text() : MenuStyles.textDim());
		}
		if (query.isEmpty() && searchFocus && ((System.nanoTime() - caretT) / 500_000_000L) % 2 == 0) {
			rect(ctx, tx - 2, y + 3, tx - 1, y + SF_H - 3, MenuStyles.accent());
		}

		if (panelA <= 0.01f || panelH < 2.0f) return;
		int px = spX();
		int py = spY();
		int pw = spW();
		int ph = Math.round(panelH);
		extra = panelA;
		rr(ctx, px - 1, py - 1, pw + 2, ph + 2, 9, mulA(MenuStyles.accent(), 0.40f));
		rr(ctx, px, py, pw, ph, 8, 0xFF000000 | (lerp(MenuStyles.panel(), MenuStyles.pane(), 0.5f) & 0xFFFFFF));
		rr(ctx, px, py, pw, ph, 8, mulA(MenuStyles.pane(), 0.45f));
		scissor(ctx, px, py, px + pw, py + ph);
		// выделенная строка плавно переезжает
		if (!hits.isEmpty()) {
			int sy = py + 3 + Math.round(selY);
			rr(ctx, px + 3, sy, pw - 6, SR_H - 2, 6, mulA(MenuStyles.accent(), 0.24f));
			rr(ctx, px + 3, sy + 4, 2, SR_H - 10, 1, MenuStyles.accent());
		}
		for (int pass = 0; pass < 2; pass++) {
			for (Row r : rows) {
				if (r.alive != (pass == 1)) continue;
				if (r.a < 0.03f) continue;
				extra = panelA * r.a;
				int ry = py + 3 + Math.round(r.y);
				drawResultRow(ctx, r.hit, px, ry, pw);
			}
		}
		if (noneA > 0.03f) {
			extra = panelA * noneA;
			String t1 = "Ничего не найдено";
			text(ctx, t1, px + (pw - textRenderer.getWidth(t1)) / 2, py + 6, MenuStyles.text());
			String t2 = "Попробуй другое слово";
			text(ctx, t2, px + (pw - textRenderer.getWidth(t2)) / 2, py + 17, MenuStyles.textDim());
		}
		unscissor(ctx);
		beginPass(ctx);
		extra = 1.0f;
	}

	private void drawResultRow(DrawContext ctx, SearchEngine.Hit h, int px, int ry, int pw) {
		SearchEngine.Item it = h.item;
		int ix = px + 11;
		int cy = ry + (SR_H - 2) / 2;
		if (it.kind == SearchEngine.KIND_MODULE) {
			rr(ctx, ix - 4, cy - 4, 8, 8, 3, MenuStyles.accent());
		} else if (it.kind == SearchEngine.KIND_SETTING) {
			rr(ctx, ix - 2, cy - 2, 5, 5, 2, MenuStyles.textDim());
		} else {
			rr(ctx, ix - 4, cy - 4, 8, 8, 4, MenuStyles.accent2());
		}
		String sub = fit(it.sub, 118);
		int subW = textRenderer.getWidth(sub);
		int maxW = pw - 26 - subW - 18;
		String title = fit(it.title, Math.max(30, maxW));
		int ty = ry + (SR_H - 2 - 8) / 2;
		int tx = px + 24;
		int hs = h.hlStart;
		int he = h.hlStart + h.hlLen;
		if (h.hlLen > 0 && he <= title.length() && !title.endsWith("…")) {
			String a = title.substring(0, hs);
			String b = title.substring(hs, he);
			String c = title.substring(he);
			text(ctx, a, tx, ty, MenuStyles.text());
			int bx = tx + textRenderer.getWidth(a);
			text(ctx, b, bx, ty, MenuStyles.accent());
			text(ctx, c, bx + textRenderer.getWidth(b), ty, MenuStyles.text());
		} else {
			text(ctx, title, tx, ty, MenuStyles.text());
		}
		textRight(ctx, sub, px + pw - 10, ty, MenuStyles.textDim());
	}

	private void revealTile(int i) {
		if (slot(i) < 0) setTab(ModuleCategory.ALL);
		int row = slot(i) / COLS;
		float target = row * (TILE_H + GAP) - (viewH() - TILE_H) / 2.0f;
		scrollTarget = Math.max(0, Math.min(maxScroll(), target));
	}

	private void activate(SearchEngine.Hit h) {
		SearchEngine.Item it = h.item;
		closeSearch();
		List<Module> mods = ModuleManager.all();
		if (it.kind == SearchEngine.KIND_ACTION) {
			if (it.a == 0) {
				MenuStyles.select(it.b);
			} else if (it.b == 0) {
				MinecraftClient.getInstance().setScreen(new HudEditorScreen(parent));
			} else {
				MinecraftClient.getInstance().setScreen(new ConfigsScreen(this));
			}
			return;
		}
		if (it.a < 0 || it.a >= mods.size()) return;
		Module m = mods.get(it.a);
		select(m);
		revealTile(it.a);
		flashMod = m.getName();
		flashModT = 1.0f;
		if (it.kind == SearchEngine.KIND_SETTING) {
			descLineCount();
			int visible = gy2() - settingsTop();
			int visIdx = it.b;
			if (it.b >= 0 && it.b < m.getSettings().size()) {
				DoubleSetting target = m.getSettings().get(it.b);
				m.revealSetting(target);
				visIdx = Math.max(0, m.getVisibleSettings().indexOf(target));
			}
			int want = headerH() + visIdx * ROW_H - (visible - ROW_H) / 2;
			settingsScroll = Math.max(0, Math.min(settingsMaxScroll(), want));
			flashSetMod = m.getName();
			flashSetIdx = visIdx;
			flashSetT = 1.0f;
		}
	}

	private boolean searchClick(double mx, double my, int button) {
		if (searchCovers(mx, my)) {
			int idx = (int) ((my - spY() - 3) / SR_H);
			if (button == 0 && idx >= 0 && idx < hits.size()) activate(hits.get(idx));
			return true;
		}
		if (button == 0 && inField(mx, my)) {
			if (!query.isEmpty() && mx >= sfX() + sfW() - 15) {
				setQuery("");
				focusSearch();
				return true;
			}
			focusSearch();
			return true;
		}
		if (searchFocus || !query.isEmpty()) {
			boolean header = my < top() + HEAD;
			closeSearch();
			if (header) return true;
		}
		return false;
	}

	private boolean searchKey(int keyCode, int modifiers) {
		boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
		if (ctrl && keyCode == GLFW.GLFW_KEY_F) {
			focusSearch();
			return true;
		}
		if (!searchFocus && query.isEmpty()) return false;
		if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
			closeSearch();
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
			if (ctrl) setQuery("");
			else if (!query.isEmpty()) setQuery(query.substring(0, query.length() - 1));
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
			if (!hits.isEmpty()) activate(hits.get(Math.max(0, Math.min(sel, hits.size() - 1))));
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_DOWN && !hits.isEmpty()) {
			sel = (sel + 1) % hits.size();
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_UP && !hits.isEmpty()) {
			sel = (sel + hits.size() - 1) % hits.size();
			return true;
		}
		if (Screen.isPaste(keyCode)) {
			String clip = MinecraftClient.getInstance().keyboard.getClipboard().replaceAll("[\\r\\n]", " ");
			String q = query + clip;
			setQuery(q.length() > 40 ? q.substring(0, 40) : q);
			return true;
		}
		return false;
	}

	@Override
	public void mouseMoved(double mouseX, double mouseY) {
		if (searchCovers(mouseX, mouseY) && !hits.isEmpty()) {
			int idx = (int) ((mouseY - spY() - 3) / SR_H);
			if (idx >= 0 && idx < hits.size()) sel = idx;
		}
		super.mouseMoved(mouseX, mouseY);
	}

	// ---------- Ввод ----------

	private void dragTo(double mouseX) {
		if (dragging == null) return;
		double x1 = px1() + 8;
		double x2 = px2() - 8;
		double t = Math.max(0.0, Math.min(1.0, (mouseX - x1) / (x2 - x1)));
		dragging.set(dragging.getMin() + t * (dragging.getMax() - dragging.getMin()));
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (closing || open < 0.6f) return true;
		if (searchClick(mouseX, mouseY, button)) return true;

		if (pickerOpen && button == 0 && inPicker(mouseX, mouseY)) {
			if (inTintRow(mouseX, mouseY)) {
				FlyConfig.get().menuTint = !FlyConfig.get().menuTint;
				FlyConfig.save();
				return true;
			}
			if (mouseX >= svX() && mouseX < svX() + SV_W && mouseY >= svY() && mouseY < svY() + SV_H) {
				dragSv = true;
			} else if (mouseX >= svX() && mouseX < svX() + SV_W && mouseY >= hueY() - 3 && mouseY < hueY() + HUE_H + 3) {
				dragHue = true;
			}
			dragPicker(mouseX, mouseY);
			return true;
		}

		if (button == 0) {
			int chip = chipAt(mouseX, mouseY);
			if (chip >= 0) {
				MenuStyles.select(chip);
				pickerOpen = false;
				return true;
			}
			// Цвет темы
			for (int i = 0; i <= Theme.PRESETS.length; i++) {
				int sx = swatchX(i);
				int sy = swatchY();
				if (mouseX >= sx && mouseX < sx + SW && mouseY >= sy && mouseY < sy + SW) {
					if (i == Theme.PRESETS.length) {
						if (pickerOpen) {
							pickerOpen = false;
						} else {
							openPicker();
						}
					} else {
						FlyConfig.get().accentColor = Theme.PRESETS[i];
						FlyConfig.get().menuTint = true;
						FlyConfig.save();
						pickerOpen = false;
					}
					return true;
				}
			}
			// Клик мимо окна выбора цвета закрывает его
			pickerOpen = false;

			// HUD-редактор
			int bx = btnX();
			int by = btnY();
			int cx = cfgX();
			if (mouseX >= cx && mouseX < cx + CFG_W && mouseY >= by && mouseY < by + BTN_H) {
				MinecraftClient.getInstance().setScreen(new ConfigsScreen(this));
				return true;
			}
			if (mouseX >= bx && mouseX < bx + BTN_W && mouseY >= by && mouseY < by + BTN_H) {
				MinecraftClient.getInstance().setScreen(new HudEditorScreen(parent));
				return true;
			}
		}

		// Вкладки
		if (button == 0 && tabClick(mouseX, mouseY)) return true;

		// Плитки модулей
		if ((button == 0 || button == 1) && mouseY >= gy1() && mouseY < gy2()) {
			List<Module> mods = ModuleManager.all();
			int tw = tileW();
			for (int i = 0; i < mods.size(); i++) {
				if (slot(i) < 0) continue;
				int tx = tileX(i);
				int ty = tileY(i);
				if (mouseX >= tx && mouseX < tx + tw && mouseY >= ty && mouseY < ty + TILE_H) {
					if (button == 0) {
						mods.get(i).toggle();
					}
					ensureTiles(mods.size());
					tileSt[i][5] = 1.0f;
					select(mods.get(i));
					return true;
				}
			}
		}

		if (selected instanceof MacroModule) {
			if (macroBind >= 0) {
				// любая мышь отменяет ожидание клавиши (боковые кнопки мыши тоже можно назначить)
				if (button >= 2) setMacroKey(macroBind, 1000 + button);
				macroBind = -1;
				return true;
			}
			if (button == 0 && mouseX >= px1() && mouseX < px2()) {
				int[] hit = macroHit(mouseX, mouseY);
				macroFocus = hit[1] == 0 ? hit[0] : -1;
				macroBind = hit[1] == 1 ? hit[0] : -1;
				return true;
			}
		}

		// Настройки выбранного модуля
		if (button == 0 && selected != null && mouseX >= px1() && mouseX < px2()) {
			List<DoubleSetting> settings = selected.getVisibleSettings();
			if (selected instanceof RecordingModule rec) {
				int hy = settingsTop() - settingsScroll;
				boolean inView = mouseY >= settingsTop() - 3 && mouseY < gy2();
				if (inView && mouseY >= hy + 2 && mouseY < hy + 32) {
					rec.toggleRecording();
					return true;
				}
				if (inView && mouseY >= hy + 38 && mouseY < hy + 64) {
					rec.startTune();
					return true;
				}
			}
			for (int k = 0; k < settings.size(); k++) {
				int ry = rowY(k);
				if (ry >= gy2()) break;
				if (ry + ROW_H <= settingsTop()) continue;
				if (mouseY >= ry && mouseY < ry + ROW_H && mouseY >= settingsTop() - 3 && mouseY < gy2()) {
					DoubleSetting s = settings.get(k);
					if (isCard(s)) {
						MinecraftClient.getInstance().setScreen(new CardPickerScreen(this, selected.getName(), s));
						return true;
					} else if (s.isButton()) {
						s.press();
					} else if (!selected.isEnabled()) {
						// Настройки работают только у включённой функции (подсказка внизу)
						return true;
					} else if (s.isToggle()) {
						s.flip();
						FlyConfig.save();
					} else if (s.getName().equals("Quality level")) {
						// Уровни 2 и 3: сначала спрашиваем подтверждение
						double x1 = px1() + 8;
						double x2 = px2() - 8;
						double t = Math.max(0.0, Math.min(1.0, (mouseX - x1) / (x2 - x1)));
						int pick = (int) Math.round(s.getMin() + t * (s.getMax() - s.getMin()));
						if (pick != s.getInt()) {
							if (pick >= 1) {
								MinecraftClient.getInstance().setScreen(new LevelConfirmScreen(this, s, pick));
							} else {
								s.set(pick);
								FlyConfig.save();
							}
						}
					} else {
						dragging = s;
						dragTo(mouseX);
					}
					return true;
				}
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		if (dragSv || dragHue) {
			dragPicker(mouseX, mouseY);
			return true;
		}
		if (dragging != null) {
			dragTo(mouseX);
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (dragSv || dragHue) {
			dragSv = false;
			dragHue = false;
			FlyConfig.save();
			return true;
		}
		if (dragging != null) {
			dragging = null;
			FlyConfig.save();
			return true;
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (searchCovers(mouseX, mouseY)) return true;
		if (selected != null && !(selected instanceof MacroModule) && mouseX >= px1() && mouseX < px2()
				&& mouseY >= settingsTop() && mouseY < gy2() && settingsMaxScroll() > 0) {
			settingsScroll = Math.max(0, Math.min(settingsMaxScroll(), settingsScroll - (int) (amount * 18.0)));
			return true;
		}
		if (mouseX >= gx1() && mouseX < gx2() + 6 && mouseY >= gy1() && mouseY < gy2()) {
			scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget - (float) (amount * 40.0)));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, amount);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (selected instanceof MacroModule) {
			if (macroBind >= 0) {
				if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
					// отмена
				} else if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
					setMacroKey(macroBind, 0);
				} else {
					setMacroKey(macroBind, keyCode);
				}
				macroBind = -1;
				return true;
			}
			if (macroFocus >= 0) {
				String s = macroText(macroFocus);
				if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
					macroFocus = -1;
				} else if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
					if (!s.isEmpty()) setMacroText(macroFocus, s.substring(0, s.length() - 1));
				} else if (Screen.isPaste(keyCode)) {
					String clip = MinecraftClient.getInstance().keyboard.getClipboard().replaceAll("[\\r\\n]", " ");
					setMacroText(macroFocus, (s + clip).substring(0, Math.min(256, s.length() + clip.length())));
				} else if (Screen.isSelectAll(keyCode) || Screen.isCopy(keyCode) || Screen.isCut(keyCode)) {
					if (Screen.isCopy(keyCode) || Screen.isCut(keyCode)) {
						MinecraftClient.getInstance().keyboard.setClipboard(s);
						if (Screen.isCut(keyCode)) setMacroText(macroFocus, "");
					}
				}
				return true;
			}
		}
		if (searchKey(keyCode, modifiers)) return true;
		if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
			close();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	/** Закрытие с анимацией: сам экран закроется, когда меню полностью растворится. */
	@Override
	public void close() {
		FlyConfig.get().lastScroll = scroll;
		FlyConfig.save();
		closing = true;
	}

	private boolean isCard(DoubleSetting s) {
		return s.isChoice() && selected != null && CardArt.has(selected.getName(), s.getName());
	}
}
