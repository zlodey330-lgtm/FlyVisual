package com.flyvisual.gui;

import com.flyvisual.config.FlyConfig;
import com.flyvisual.config.Theme;
import com.flyvisual.config.VisualConfigs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Менеджер конфигов: собственный интерфейс в стиле главного меню клиента. */
public class ConfigsScreen extends Screen {
	private static final int W = 580;
	private static final int H = 340;
	private static final int PX = 12, PY = 44, PH = 246;
	private static final int LW = 220;
	private static final int RX = 242, RW = 326;

	private static final int MODAL_NONE = 0, MODAL_NEW = 1, MODAL_RENAME = 2, MODAL_DESC = 3, MODAL_DELETE = 4, MODAL_OVERWRITE = 5;

	private final Screen parent;
	private final List<int[]> hits = new ArrayList<>();
	private final Map<String, Float> hover = new HashMap<>();
	private final SimpleDateFormat dateFmt = new SimpleDateFormat("dd.MM.yy HH:mm", Locale.ROOT);

	private List<String> all = new ArrayList<>();
	private List<String> shown = new ArrayList<>();
	private String sel = null;
	private VisualConfigs.Info info;
	private VisualConfigs.Diff diff;
	private String diffFor = "";

	private String search = "";
	private boolean searchFocus;

	private int modal = MODAL_NONE;
	private String input = "";
	private float modalT;

	private boolean appearance;
	private float appearT;
	private int dragSlider = -1;

	private String toast = "";
	private boolean toastOk = true;
	private float toastT;

	private float age;
	private float closeT = -1f;
	private float scroll, scrollTarget;
	private float selY = -1f;
	private float rightFade = 1f;
	private String lastSel = null;
	private long lastNanos = System.nanoTime();
	private float caret;

	// состояние кадра
	private float ga = 1f;
	private float sc = 1f;
	private float ox, oy;
	private int mxL, myL;

	public ConfigsScreen(Screen parent) {
		super(Text.literal("FlyVisual Configs"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		refresh();
	}

	// ------------------------------------------------------------------ данные

	private FlyConfig cfg() {
		return FlyConfig.get();
	}

	private void refresh() {
		all = new ArrayList<>(VisualConfigs.list());
		if (cfg().cfgSort == 1) {
			final Map<String, Long> t = new HashMap<>();
			for (String n : all) t.put(n, VisualConfigs.info(n).modified);
			all.sort((a, b) -> Long.compare(t.get(b), t.get(a)));
		}
		shown = new ArrayList<>();
		String q = search.trim().toLowerCase(Locale.ROOT);
		for (String n : all) {
			if (q.isEmpty() || n.toLowerCase(Locale.ROOT).contains(q)) shown.add(n);
		}
		if (sel != null && !all.contains(sel)) sel = null;
		if (sel == null && !shown.isEmpty()) sel = shown.get(0);
		info = sel == null ? null : VisualConfigs.info(sel);
		diffFor = "";
	}

	private void select(String n) {
		sel = n;
		info = VisualConfigs.info(n);
		diffFor = "";
	}

	private VisualConfigs.Diff currentDiff() {
		if (sel == null) return null;
		if (!sel.equals(diffFor) || diff == null) {
			try {
				diff = VisualConfigs.diff(sel);
			} catch (Throwable t) {
				diff = new VisualConfigs.Diff();
			}
			diffFor = sel;
		}
		return diff;
	}

	private void say(String s, boolean ok) {
		toast = s;
		toastOk = ok;
		toastT = 3.2f;
	}

	private int accent() {
		int c = cfg().cfgAccent;
		return c >= 0 ? (c | 0xFF000000) : MenuStyles.accent();
	}

	// ------------------------------------------------------------------ вспомогательное рисование

	private int a(int argb) {
		return UiShapes.mulA(argb, ga);
	}

	private int rad() {
		return cfg().cfgRadius;
	}

	private float hv(String key, boolean on, float dt) {
		float v = hover.getOrDefault(key, 0f);
		float k = cfg().cfgAnim ? Math.min(1f, dt * 14f * cfg().cfgAnimSpeed) : 1f;
		v += ((on ? 1f : 0f) - v) * k;
		hover.put(key, v);
		return v;
	}

	private boolean hit(int x, int y, int w, int h, int id) {
		hits.add(new int[]{x, y, w, h, id});
		return mxL >= x && mxL < x + w && myL >= y && myL < y + h;
	}

	private void txt(DrawContext c, String s, int x, int y, int color, float scale) {
		int col = a(color);
		if (((col >>> 24) & 0xFF) < 6) return;
		c.getMatrices().push();
		c.getMatrices().translate(x, y, 0);
		c.getMatrices().scale(scale, scale, 1f);
		c.drawText(textRenderer, s, 0, 0, col, false);
		c.getMatrices().pop();
	}

	private String fit(String s, int maxW) {
		if (textRenderer.getWidth(s) <= maxW) return s;
		String e = "…";
		int w = maxW - textRenderer.getWidth(e);
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < s.length(); i++) {
			if (textRenderer.getWidth(sb.toString() + s.charAt(i)) > w) break;
			sb.append(s.charAt(i));
		}
		return sb + e;
	}

	private List<String> wrap(String s, int maxW, int maxLines) {
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : s.split(" ")) {
			String test = line.length() == 0 ? word : line + " " + word;
			if (textRenderer.getWidth(test) <= maxW) {
				line = new StringBuilder(test);
			} else {
				if (line.length() > 0) out.add(line.toString());
				line = new StringBuilder(word);
				while (textRenderer.getWidth(line.toString()) > maxW && line.length() > 1) {
					int cut = line.length() - 1;
					while (cut > 1 && textRenderer.getWidth(line.substring(0, cut)) > maxW) cut--;
					out.add(line.substring(0, cut));
					line = new StringBuilder(line.substring(cut));
				}
			}
			if (out.size() >= maxLines) break;
		}
		if (line.length() > 0 && out.size() < maxLines) out.add(line.toString());
		if (out.size() >= maxLines) {
			out = new ArrayList<>(out.subList(0, maxLines));
		}
		return out;
	}

	private void scissor(DrawContext c, int x1, int y1, int x2, int y2) {
		Matrix4f m = c.getMatrices().peek().getPositionMatrix();
		Vector4f p1 = new Vector4f(x1, y1, 0, 1).mul(m);
		Vector4f p2 = new Vector4f(x2, y2, 0, 1).mul(m);
		int sx1 = Math.round(Math.min(p1.x, p2.x));
		int sy1 = Math.round(Math.min(p1.y, p2.y));
		int sx2 = Math.round(Math.max(p1.x, p2.x));
		int sy2 = Math.round(Math.max(p1.y, p2.y));
		c.enableScissor(sx1, sy1, Math.max(sx1 + 1, sx2), Math.max(sy1 + 1, sy2));
	}

	private boolean button(DrawContext c, int x, int y, int w, int h, String label, int id, boolean primary, boolean enabled, float dt) {
		boolean over = enabled && hit(x, y, w, h, id);
		float t = hv("b" + id, over, dt);
		int acc = accent();
		int base = primary ? UiShapes.lerp(MenuStyles.tile(), acc, 0.32f) : MenuStyles.tile();
		int hov = primary ? UiShapes.lerp(MenuStyles.tileHover(), acc, 0.55f) : MenuStyles.tileHover();
		int bg = UiShapes.lerp(base, hov, t);
		if (!enabled) bg = UiShapes.mulA(bg, 0.55f);
		UiShapes.roundRect(c, x, y, w, h, Math.min(rad(), h / 2), a(bg));
		int tc = enabled ? MenuStyles.text() : MenuStyles.textOff();
		txt(c, label, x + (w - textRenderer.getWidth(label)) / 2, y + (h - 8) / 2, tc, 1f);
		return over;
	}

	private void toggleRow(DrawContext c, int x, int y, int w, String label, boolean on, int id, float dt) {
		boolean over = hit(x, y, w, 20, id);
		float t = hv("t" + id, over, dt);
		float k = hv("tk" + id, on, dt);
		UiShapes.roundRect(c, x, y, w, 20, Math.min(rad(), 10), a(UiShapes.lerp(MenuStyles.tile(), MenuStyles.tileHover(), t)));
		txt(c, label, x + 8, y + 6, MenuStyles.text(), 1f);
		int sw = 28;
		UiShapes.roundRect(c, x + w - sw - 8, y + 4, sw, 12, 6, a(UiShapes.lerp(MenuStyles.off(), accent(), k)));
		int kx = (int) (x + w - sw - 7 + k * 16);
		UiShapes.roundRect(c, kx, y + 5, 10, 10, 5, a(0xFFFFFFFF));
	}

	// ------------------------------------------------------------------ кадр

	@Override
	public void render(DrawContext c, int mx, int my, float delta) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - lastNanos) / 1.0e9f);
		lastNanos = now;
		FlyConfig cf = cfg();
		float spd = cf.cfgAnim ? cf.cfgAnimSpeed : 100f;
		age += dt * spd;
		caret += dt;
		if (toastT > 0) toastT -= dt;

		float open = Math.min(1f, age / 0.35f);
		float e = ease(open);
		if (closeT >= 0f) {
			closeT += dt * spd / 0.22f;
			if (closeT >= 1f) {
				MinecraftClient.getInstance().setScreen(parent);
				return;
			}
			e *= 1f - ease(closeT);
		}
		ga = e;

		float fitS = Math.min((width - 16f) / W, (height - 16f) / H);
		sc = Math.max(0.4f, Math.min(cf.cfgScale, fitS));
		ox = (width - W * sc) / 2f;
		oy = (height - H * sc) / 2f;
		mxL = Math.round((mx - ox) / sc);
		myL = Math.round((my - oy) / sc);
		hits.clear();

		appearT += ((appearance ? 1f : 0f) - appearT) * Math.min(1f, dt * 12f * (cf.cfgAnim ? cf.cfgAnimSpeed : 100f));
		modalT += ((modal != MODAL_NONE ? 1f : 0f) - modalT) * Math.min(1f, dt * 14f * (cf.cfgAnim ? cf.cfgAnimSpeed : 100f));

		// фон выбранного стиля меню (тот же, что в главном меню), поверх него мягкое затемнение
		MenuStyles.update(dt);
		MenuStyles.drawBackground(c, width, height, ga);
		c.fill(0, 0, width, height, UiShapes.mulA(0xFF05070B, cf.cfgDim * 0.5f * ga));

		float pop = cf.cfgAnim ? (0.94f + 0.06f * e) : 1f;
		popS = sc * pop;
		popDy = cf.cfgAnim ? (1f - e) * 10f : 0f;
		c.getMatrices().push();
		c.getMatrices().translate(width / 2f, height / 2f + (cf.cfgAnim ? (1f - e) * 10f : 0f), 0);
		c.getMatrices().scale(sc * pop, sc * pop, 1f);
		c.getMatrices().translate(-W / 2f, -H / 2f, 0);

		drawFrame(c, dt);
		drawHeader(c, dt);
		drawList(c, dt);
		drawRight(c, dt);
		drawFooter(c, dt);
		if (appearT > 0.01f) drawAppearance(c, dt);
		if (modalT > 0.01f) drawModal(c, dt);

		c.getMatrices().pop();
	}

	private static float ease(float v) {
		v = Math.max(0f, Math.min(1f, v));
		return 1f - (1f - v) * (1f - v) * (1f - v);
	}

	private static float smooth(float v) {
		v = Math.max(0f, Math.min(1f, v));
		return v * v * (3f - 2f * v);
	}

	private float popS = 1f;
	private float popDy = 0f;

	private int scrX(float x) {
		return Math.round(width / 2f + (x - W / 2f) * popS);
	}

	private int scrY(float y) {
		return Math.round(height / 2f + popDy + (y - H / 2f) * popS);
	}

	private void drawFrame(DrawContext c, float dt) {
		int acc = accent();
		float op = cfg().cfgOpacity;
		int r = Math.min(rad() + 4, 16);
		UiShapes.roundRect(c, -1, -1, W + 2, H + 2, r + 1, a(UiShapes.mulA(acc, 0.28f)));
		UiShapes.roundRect(c, 0, 0, W, H, r, a(UiShapes.mulA(MenuStyles.panel() | 0xFF000000, op)));
		// оформление выбранного стиля: узор панели и рамка (у каждого стиля свои)
		c.enableScissor(scrX(5), scrY(5), scrX(W - 5), scrY(H - 5));
		MenuStyles.drawPanelDecor(c, 0, 0, W, H, ga);
		c.disableScissor();
		MenuStyles.drawBorder(c, 0, 0, W, H, ga);
		// тонкая линия-акцент под шапкой
		c.fill(12, 36, W - 12, 37, a(UiShapes.mulA(acc, 0.35f)));
		float sweep = (age * 0.35f) % 1f;
		int sx = (int) (12 + sweep * (W - 24 - 80));
		if (cfg().cfgAnim) c.fill(sx, 36, sx + 80, 37, a(UiShapes.mulA(acc, 0.9f)));
	}

	private void drawHeader(DrawContext c, float dt) {
		int acc = accent();
		UiShapes.roundRect(c, 14, 11, 4, 16, 2, a(acc));
		txt(c, "Конфиги", 24, 9, MenuStyles.text(), 1.35f);
		txt(c, all.size() + " сохранено", 24 + (int) (textRenderer.getWidth("Конфиги") * 1.35f) + 8, 14, MenuStyles.textDim(), 1f);

		int x = W - 14 - 24;
		boolean ov = hit(x, 8, 24, 22, 1);
		float t = hv("close", ov, dt);
		UiShapes.roundRect(c, x, 8, 24, 22, Math.min(rad(), 11), a(UiShapes.lerp(MenuStyles.tile(), 0xFFB5424A, t)));
		txt(c, "×", x + 9, 15, MenuStyles.text(), 1.2f);
		x -= 70;
		button(c, x, 8, 66, 22, "Папка", 3, false, true, dt);
		x -= 70;
		button(c, x, 8, 66, 22, appearance ? "Назад" : "Вид", 2, appearance, true, dt);
	}

	private void drawList(DrawContext c, float dt) {
		int acc = accent();
		// строка поиска и сортировка
		int sw = 146;
		boolean ov = hit(PX, PY, sw, 20, 7);
		float ht = hv("search", ov || searchFocus, dt);
		UiShapes.roundRect(c, PX, PY, sw, 20, Math.min(rad(), 10), a(UiShapes.lerp(MenuStyles.tile(), MenuStyles.tileHover(), ht)));
		if (searchFocus) UiShapes.roundRect(c, PX, PY + 18, sw, 2, 1, a(acc));
		String sh = search.isEmpty() && !searchFocus ? "Поиск…" : search;
		boolean blink = searchFocus && ((int) (caret * 2) % 2 == 0);
		txt(c, fit(sh, sw - 14) + (blink ? "|" : ""), PX + 7, PY + 6, search.isEmpty() && !searchFocus ? MenuStyles.textDim() : MenuStyles.text(), 1f);
		button(c, PX + sw + 4, PY, LW - sw - 4, 20, cfg().cfgSort == 1 ? "Новые" : "A–Я", 6, false, true, dt);

		int top = PY + 26;
		int bottom = PY + PH;
		UiShapes.roundRect(c, PX, top, LW, bottom - top, Math.min(rad(), 12), a(UiShapes.mulA(MenuStyles.pane(), 0.85f)));

		int rh = cfg().cfgCompact ? 22 : 34;
		int gap = 3;
		int content = shown.size() * (rh + gap);
		float maxScroll = Math.max(0, content - (bottom - top - 8));
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
		scroll += (scrollTarget - scroll) * Math.min(1f, dt * (cfg().cfgAnim ? 14f * cfg().cfgAnimSpeed : 100f));
		if (Math.abs(scroll - scrollTarget) < 0.05f) scroll = scrollTarget;

		if (shown.isEmpty()) {
			String m = all.isEmpty() ? "Нет конфигов" : "Ничего не найдено";
			txt(c, m, PX + (LW - textRenderer.getWidth(m)) / 2, top + 40, MenuStyles.textDim(), 1f);
			if (all.isEmpty()) {
				String m2 = "Нажми «Новый конфиг»";
				txt(c, m2, PX + (LW - textRenderer.getWidth(m2)) / 2, top + 54, MenuStyles.textOff(), 1f);
			}
			return;
		}

		scissor(c, PX, top + 1, PX + LW, bottom - 1);
		int selIndex = sel == null ? -1 : shown.indexOf(sel);
		if (selIndex >= 0) {
			float target = top + 4 + selIndex * (rh + gap) - scroll;
			selY = selY < 0 ? target : selY + (target - selY) * Math.min(1f, dt * (cfg().cfgAnim ? 16f * cfg().cfgAnimSpeed : 100f));
			UiShapes.roundRect(c, PX + 4, Math.round(selY) - 1, LW - 8, rh + 2, Math.min(rad(), rh / 2), a(UiShapes.mulA(acc, 0.55f)));
		}
		for (int i = 0; i < shown.size(); i++) {
			int y = Math.round(top + 4 + i * (rh + gap) - scroll);
			if (y + rh < top || y > bottom) continue;
			String n = shown.get(i);
			float ra = cfg().cfgAnim ? smooth((age - 0.08f - i * 0.035f) / 0.3f) : 1f;
			int xo = Math.round((1f - ra) * 12f);
			boolean visible = y >= top - rh / 2 && y + rh <= bottom + rh / 2;
			boolean over = visible && hit(PX + 6, y, LW - 12, rh, 100 + i) && myL > top && myL < bottom;
			float h = hv("row" + n, over, dt);
			boolean isSel = n.equals(sel);
			int bg = UiShapes.lerp(MenuStyles.tile(), MenuStyles.tileHover(), h);
			float oldGa = ga;
			ga = oldGa * ra;
			UiShapes.roundRect(c, PX + 6 + xo, y, LW - 12, rh, Math.min(rad(), rh / 2), a(isSel ? UiShapes.lerp(bg, acc, 0.25f) : bg));
			VisualConfigs.Info inf = VisualConfigs.info(n);
			int dot = inf.corrupted ? 0xFFE0524A : (inf.accent | 0xFF000000);
			UiShapes.roundRect(c, PX + 14 + xo, y + rh / 2 - 4, 8, 8, 4, a(dot));
			int tx = PX + 28 + xo;
			if (cfg().cfgCompact) {
				txt(c, fit(n, LW - 100), tx, y + 7, isSel ? 0xFFFFFFFF : MenuStyles.text(), 1f);
				String r = inf.corrupted ? "ошибка" : inf.modulesOn + " вкл";
				txt(c, r, PX + LW - 14 - textRenderer.getWidth(r) + xo, y + 7, MenuStyles.textDim(), 1f);
			} else {
				txt(c, fit(n, LW - 52), tx, y + 6, isSel ? 0xFFFFFFFF : MenuStyles.text(), 1f);
				String sub = inf.corrupted ? "файл повреждён" : inf.modulesOn + " вкл · " + dateFmt.format(new Date(inf.modified));
				txt(c, fit(sub, LW - 52), tx, y + 19, inf.corrupted ? 0xFFE0524A : MenuStyles.textDim(), 1f);
			}
			ga = oldGa;
		}
		c.disableScissor();

		// индикатор прокрутки
		if (maxScroll > 0) {
			int th = Math.max(16, (int) ((bottom - top - 8) * (bottom - top - 8) / (float) content));
			int ty = top + 4 + (int) ((bottom - top - 8 - th) * (scroll / maxScroll));
			UiShapes.roundRect(c, PX + LW - 4, ty, 2, th, 1, a(UiShapes.mulA(acc, 0.6f)));
		}
	}

	private String fmtSize(long b) {
		return b < 1024 ? b + " Б" : String.format(Locale.ROOT, "%.1f КБ", b / 1024.0);
	}

	private void drawRight(DrawContext c, float dt) {
		int acc = accent();
		int top = PY;
		int h = PH;
		UiShapes.roundRect(c, RX, top, RW, h, Math.min(rad(), 12), a(UiShapes.mulA(MenuStyles.pane(), 0.85f)));

		if (sel == null || info == null) {
			String m = "Выбери конфиг слева";
			txt(c, m, RX + (RW - textRenderer.getWidth(m)) / 2, top + h / 2 - 8, MenuStyles.textDim(), 1f);
			return;
		}
		if (!sel.equals(lastSel)) {
			lastSel = sel;
			rightFade = cfg().cfgAnim ? 0f : 1f;
		}
		rightFade = Math.min(1f, rightFade + dt * 5f * (cfg().cfgAnim ? cfg().cfgAnimSpeed : 100f));
		float oldGa = ga;
		ga = oldGa * smooth(rightFade);
		int slide = Math.round((1f - smooth(rightFade)) * 10f);
		int x0 = RX + 12 + slide;
		int cw = RW - 24;
		int y = top + 10;

		int dot = info.corrupted ? 0xFFE0524A : (info.accent | 0xFF000000);
		UiShapes.roundRect(c, x0, y + 3, 10, 10, 5, a(dot));
		txt(c, fit(sel, cw - 22), x0 + 16, y, 0xFFFFFFFF, 1.3f);
		y += 18;
		if (info.corrupted) {
			txt(c, "Файл не читается. Его можно удалить или перезаписать.", x0, y, 0xFFE0524A, 1f);
		} else {
			txt(c, "Изменён " + dateFmt.format(new Date(info.modified)) + "  ·  создан " + dateFmt.format(new Date(info.created)), x0, y, MenuStyles.textDim(), 1f);
		}
		y += 16;

		// описание
		boolean dOver = hit(RX + 8, y, RW - 16, 44, 15);
		float dh = hv("desc", dOver, dt);
		UiShapes.roundRect(c, RX + 8, y, RW - 16, 44, Math.min(rad(), 10), a(UiShapes.lerp(MenuStyles.tile(), MenuStyles.tileHover(), dh)));
		if (info.description.isEmpty()) {
			txt(c, "Описания нет. Нажми, чтобы добавить.", x0 + 4, y + 8, MenuStyles.textOff(), 1f);
		} else {
			List<String> ls = wrap(info.description, cw - 12, 3);
			for (int i = 0; i < ls.size(); i++) txt(c, ls.get(i), x0 + 4, y + 6 + i * 11, MenuStyles.text(), 1f);
		}
		y += 50;

		// чипы
		if (!info.corrupted) {
			int cx = x0;
			cx += chip(c, cx, y, info.modulesOn + " из " + info.modulesTotal + " модулей", acc) + 4;
			cx += chip(c, cx, y, info.settingsCount + " настроек", 0) + 4;
			chip(c, cx, y, fmtSize(info.size), 0);
		}
		y += 22;

		int btnY = top + h - 30;
		// отличия и список
		int free = btnY - y - 4;
		if (!info.corrupted) {
			VisualConfigs.Diff d = cfg().cfgDiff ? currentDiff() : null;
			int lines = 0;
			if (d != null) {
				String hd = d.lines.isEmpty() ? "Совпадает с текущими настройками" : "При загрузке изменится: модулей " + d.modules + ", настроек " + d.settings;
				txt(c, fit(hd, cw), x0, y, MenuStyles.textDim(), 1f);
				y += 12;
				free -= 12;
				int maxL = Math.max(0, Math.min(d.lines.size(), (free - 4) / 10 - (free > 40 ? 3 : 0)));
				for (int i = 0; i < maxL; i++) {
					String ln = d.lines.get(i);
					int col = ln.startsWith("+") ? 0xFF6FD18A : 0xFFE08A7A;
					txt(c, fit(ln, cw), x0 + 4, y, col, 1f);
					y += 10;
				}
				if (d.lines.size() > maxL) {
					txt(c, "…и ещё " + (d.lines.size() - maxL), x0 + 4, y, MenuStyles.textOff(), 1f);
					y += 10;
				}
				y += 4;
			}
			int room = (btnY - y - 2) / 10;
			if (room >= 2 && !info.enabled.isEmpty()) {
				txt(c, "Включены:", x0, y, MenuStyles.textDim(), 1f);
				y += 11;
				String joined = String.join(", ", info.enabled);
				List<String> ls = wrap(joined, cw, Math.max(1, room - 1));
				for (String s : ls) {
					txt(c, s, x0 + 4, y, MenuStyles.textOff(), 1f);
					y += 10;
				}
			}
		}

		// кнопки
		int bx = RX + 8;
		int[] bw = {80, 64, 52, 54, 50};
		String[] bl = {"Загрузить", "Обновить", "Имя", "Копия", "Удалить"};
		int[] bid = {10, 11, 12, 13, 14};
		for (int i = 0; i < 5; i++) {
			boolean en = !(i == 0 && info.corrupted);
			button(c, bx, btnY, bw[i], 22, bl[i], bid[i], i == 0, en, dt);
			bx += bw[i] + 2;
		}
		ga = oldGa;
	}

	private int chip(DrawContext c, int x, int y, String s, int tint) {
		int w = textRenderer.getWidth(s) + 14;
		int bg = tint != 0 ? UiShapes.mulA(tint | 0xFF000000, 0.3f) : MenuStyles.tile();
		UiShapes.roundRect(c, x, y, w, 16, 8, a(bg));
		txt(c, s, x + 7, y + 4, MenuStyles.text(), 1f);
		return w;
	}

	private void drawFooter(DrawContext c, float dt) {
		int y = PY + PH + 10;
		button(c, PX, y, 130, 24, "+ Новый конфиг", 4, true, true, dt);
		if (VisualConfigs.hasUndo()) {
			String u = "↶ Отменить загрузку";
			button(c, PX + 136, y, 130, 24, u, 5, false, true, dt);
			txt(c, fit("«" + VisualConfigs.undoName() + "»", 120), PX + 136, y + 28 - 2 + 0, MenuStyles.textOff(), 1f);
		}
		if (toastT > 0) {
			float k = Math.min(1f, toastT / 0.4f);
			float oldGa = ga;
			ga = oldGa * smooth(k);
			int w = Math.min(280, textRenderer.getWidth(toast) + 24);
			int x = W - 14 - w;
			int col = toastOk ? 0xFF3C8D5A : 0xFFB5424A;
			UiShapes.roundRect(c, x, y, w, 24, Math.min(rad(), 12), a(UiShapes.mulA(col, 0.85f)));
			txt(c, fit(toast, w - 16), x + 8, y + 8, 0xFFFFFFFF, 1f);
			ga = oldGa;
		}
	}

	private void drawAppearance(DrawContext c, float dt) {
		float oldGa = ga;
		ga = oldGa * smooth(appearT);
		int x = RX + Math.round((1f - smooth(appearT)) * 24f);
		int y = PY;
		UiShapes.roundRect(c, x, y, RW, PH, Math.min(rad(), 12), a(UiShapes.mulA(MenuStyles.panel() | 0xFF000000, 0.98f)));
		hit(x, y, RW, PH, -1);
		FlyConfig cf = cfg();
		txt(c, "Внешний вид окна", x + 12, y + 9, MenuStyles.text(), 1.15f);
		int cy = y + 28;
		slider(c, x + 12, cy, RW - 24, "Прозрачность панели", String.format(Locale.ROOT, "%d%%", Math.round(cf.cfgOpacity * 100)), (cf.cfgOpacity - 0.4f) / 0.6f, 60);
		cy += 26;
		slider(c, x + 12, cy, RW - 24, "Затемнение фона", String.format(Locale.ROOT, "%d%%", Math.round(cf.cfgDim * 100)), cf.cfgDim, 61);
		cy += 26;
		slider(c, x + 12, cy, RW - 24, "Скорость анимаций", String.format(Locale.ROOT, "×%.1f", cf.cfgAnimSpeed), (cf.cfgAnimSpeed - 0.3f) / 2.2f, 62);
		cy += 26;
		slider(c, x + 12, cy, RW - 24, "Размер окна", String.format(Locale.ROOT, "%d%%", Math.round(cf.cfgScale * 100)), (cf.cfgScale - 0.7f) / 0.6f, 63);
		cy += 26;
		slider(c, x + 12, cy, RW - 24, "Скругление углов", cf.cfgRadius + " px", cf.cfgRadius / 14f, 64);
		cy += 28;

		int half = (RW - 24 - 6) / 2;
		toggleRow(c, x + 12, cy, half, "Анимации", cf.cfgAnim, 41, dt);
		toggleRow(c, x + 12 + half + 6, cy, half, "Компактный список", cf.cfgCompact, 42, dt);
		cy += 24;
		toggleRow(c, x + 12, cy, half, "Показывать отличия", cf.cfgDiff, 43, dt);
		cy += 28;

		txt(c, "Цвет акцента", x + 12, cy, MenuStyles.textDim(), 1f);
		cy += 12;
		int sx = x + 12;
		for (int i = 0; i <= Theme.PRESETS.length; i++) {
			int col = i == 0 ? MenuStyles.accent() : (Theme.PRESETS[i - 1] | 0xFF000000);
			boolean selc = i == 0 ? cf.cfgAccent < 0 : (cf.cfgAccent == (Theme.PRESETS[i - 1] & 0xFFFFFF));
			boolean ov = hit(sx, cy, 20, 20, 50 + i);
			float t = hv("sw" + i, ov, dt);
			if (selc) UiShapes.roundRect(c, sx - 2, cy - 2, 24, 24, 12, a(0xFFFFFFFF));
			UiShapes.roundRect(c, sx - (int) (t * 1.5f), cy - (int) (t * 1.5f), 20 + (int) (t * 3), 20 + (int) (t * 3), 10, a(col));
			if (i == 0) txt(c, "т", sx + 7, cy + 6, 0xFF101216, 1f);
			sx += 28;
		}
		txt(c, "«т» — цвет темы меню", sx + 4, cy + 6, MenuStyles.textOff(), 1f);
		button(c, x + RW - 12 - 90, y + PH - 30, 90, 22, "Сбросить", 40, false, true, dt);
		ga = oldGa;
	}

	private void slider(DrawContext c, int x, int y, int w, String label, String val, float frac, int id) {
		txt(c, label, x, y, MenuStyles.text(), 1f);
		txt(c, val, x + w - textRenderer.getWidth(val), y, MenuStyles.textDim(), 1f);
		int ty = y + 13;
		frac = Math.max(0f, Math.min(1f, frac));
		hit(x, ty - 4, w, 14, id);
		UiShapes.roundRect(c, x, ty, w, 4, 2, a(MenuStyles.off()));
		int fw = Math.max(4, (int) (w * frac));
		UiShapes.roundRect(c, x, ty, fw, 4, 2, a(accent()));
		UiShapes.roundRect(c, x + fw - 4, ty - 3, 10, 10, 5, a(0xFFFFFFFF));
	}

	private void setSlider(int id, double mouseX) {
		int x = RX + 12;
		int w = RW - 24;
		float f = (float) Math.max(0, Math.min(1, (mouseX - x) / w));
		FlyConfig cf = cfg();
		switch (id) {
			case 60 -> cf.cfgOpacity = Math.round((0.4f + 0.6f * f) * 100f) / 100f;
			case 61 -> cf.cfgDim = Math.round(f * 100f) / 100f;
			case 62 -> cf.cfgAnimSpeed = Math.round((0.3f + 2.2f * f) * 10f) / 10f;
			case 63 -> cf.cfgScale = Math.round((0.7f + 0.6f * f) * 20f) / 20f;
			case 64 -> cf.cfgRadius = Math.round(f * 14f);
			default -> {
			}
		}
	}

	private void drawModal(DrawContext c, float dt) {
		float oldGa = ga;
		ga = oldGa * smooth(modalT);
		UiShapes.roundRect(c, 0, 0, W, H, Math.min(rad() + 4, 16), a(0xA0000000));
		hit(0, 0, W, H, -1);
		int mw = 320;
		int mh = (modal == MODAL_DELETE || modal == MODAL_OVERWRITE) ? 108 : 118;
		int x = (W - mw) / 2;
		int y = (H - mh) / 2 + Math.round((1f - smooth(modalT)) * 10f);
		UiShapes.roundRect(c, x - 1, y - 1, mw + 2, mh + 2, 12, a(UiShapes.mulA(accent(), 0.5f)));
		UiShapes.roundRect(c, x, y, mw, mh, 11, a(MenuStyles.panel() | 0xFF000000));
		hit(x, y, mw, mh, -1);
		String title = switch (modal) {
			case MODAL_NEW -> "Новый конфиг";
			case MODAL_RENAME -> "Переименовать";
			case MODAL_DESC -> "Описание";
			case MODAL_DELETE -> "Удалить конфиг?";
			case MODAL_OVERWRITE -> "Перезаписать конфиг?";
			default -> "";
		};
		txt(c, title, x + 14, y + 12, MenuStyles.text(), 1.2f);
		if (modal == MODAL_DELETE || modal == MODAL_OVERWRITE) {
			String m = modal == MODAL_DELETE
					? "«" + sel + "» будет удалён без возможности вернуть."
					: "Текущие настройки заменят содержимое «" + sel + "».";
			int ly = y + 36;
			for (String s : wrap(m, mw - 28, 2)) {
				txt(c, s, x + 14, ly, MenuStyles.textDim(), 1f);
				ly += 11;
			}
		} else {
			String hint = modal == MODAL_DESC ? "Коротко: для чего этот конфиг" : "Название (до " + VisualConfigs.MAX_NAME + " символов)";
			txt(c, hint, x + 14, y + 34, MenuStyles.textDim(), 1f);
			UiShapes.roundRect(c, x + 14, y + 46, mw - 28, 22, 8, a(MenuStyles.tile()));
			UiShapes.roundRect(c, x + 14, y + 66, mw - 28, 2, 1, a(accent()));
			boolean blink = ((int) (caret * 2) % 2 == 0);
			txt(c, fitTail(input, mw - 48) + (blink ? "|" : ""), x + 22, y + 53, MenuStyles.text(), 1f);
		}
		int by = y + mh - 32;
		int bw = (mw - 28 - 8) / 2;
		boolean danger = modal == MODAL_DELETE;
		boolean ov = hit(x + 14, by, bw, 24, 30);
		float t = hv("mok", ov, dt);
		int okc = danger ? UiShapes.lerp(0xFF8A3038, 0xFFB5424A, t) : UiShapes.lerp(UiShapes.lerp(MenuStyles.tile(), accent(), 0.4f), accent(), t * 0.6f);
		UiShapes.roundRect(c, x + 14, by, bw, 24, Math.min(rad(), 12), a(okc));
		String okl = danger ? "Удалить" : (modal == MODAL_OVERWRITE ? "Перезаписать" : "Готово");
		txt(c, okl, x + 14 + (bw - textRenderer.getWidth(okl)) / 2, by + 8, 0xFFFFFFFF, 1f);
		button(c, x + 14 + bw + 8, by, bw, 24, "Отмена", 31, false, true, dt);
		ga = oldGa;
	}

	private String fitTail(String s, int maxW) {
		if (textRenderer.getWidth(s) <= maxW) return s;
		int i = 0;
		while (i < s.length() && textRenderer.getWidth(s.substring(i)) > maxW) i++;
		return s.substring(i);
	}

	// ------------------------------------------------------------------ действия

	private void openModal(int kind, String initial) {
		modal = kind;
		input = initial == null ? "" : initial;
		caret = 0f;
		searchFocus = false;
	}

	private void confirmModal() {
		int kind = modal;
		modal = MODAL_NONE;
		try {
			switch (kind) {
				case MODAL_NEW -> {
					String n = VisualConfigs.clean(input);
					if (n.isEmpty()) {
						say("Введи название", false);
					} else if (VisualConfigs.exists(n)) {
						sel = n;
						refresh();
						openModal(MODAL_OVERWRITE, "");
					} else if (VisualConfigs.save(n)) {
						search = "";
						refresh();
						select(n);
						say("Сохранён: " + n, true);
					} else {
						say("Не удалось сохранить: " + VisualConfigs.lastError, false);
					}
				}
				case MODAL_RENAME -> {
					String err = VisualConfigs.rename(sel, input);
					if (err == null) {
						String n = VisualConfigs.clean(input);
						refresh();
						select(n);
						say("Переименован: " + n, true);
					} else {
						say(err, false);
					}
				}
				case MODAL_DESC -> {
					if (VisualConfigs.setDescription(sel, input.trim())) {
						refresh();
						say("Описание сохранено", true);
					} else {
						say("Не удалось сохранить описание", false);
					}
				}
				case MODAL_DELETE -> {
					String n = sel;
					VisualConfigs.delete(n);
					sel = null;
					refresh();
					say("Удалён: " + n, true);
				}
				case MODAL_OVERWRITE -> {
					if (VisualConfigs.save(sel)) {
						refresh();
						say("Обновлён: " + sel, true);
					} else {
						say("Не удалось сохранить: " + VisualConfigs.lastError, false);
					}
				}
				default -> {
				}
			}
		} catch (Throwable t) {
			say("Ошибка: " + t.getClass().getSimpleName(), false);
		}
	}

	private void onHit(int id) {
		if (id == -1) return;
		FlyConfig cf = cfg();
		if (modal != MODAL_NONE) {
			if (id == 30) confirmModal();
			else if (id == 31) modal = MODAL_NONE;
			return;
		}
		if (id >= 100) {
			int i = id - 100;
			if (i >= 0 && i < shown.size()) {
				searchFocus = false;
				select(shown.get(i));
			}
			return;
		}
		if (id >= 50 && id <= 58) {
			int i = id - 50;
			cf.cfgAccent = i == 0 ? -1 : (Theme.PRESETS[i - 1] & 0xFFFFFF);
			FlyConfig.save();
			return;
		}
		if (id >= 60 && id <= 64) return;
		switch (id) {
			case 1 -> startClose();
			case 2 -> appearance = !appearance;
			case 3 -> {
				try {
					VisualConfigs.openFolder();
				} catch (Throwable t) {
					say("Не удалось открыть папку", false);
				}
			}
			case 4 -> openModal(MODAL_NEW, "");
			case 5 -> {
				String n = VisualConfigs.undoName();
				if (VisualConfigs.undoLoad()) say("Возвращено то, что было до «" + n + "»", true);
				else say("Не удалось отменить", false);
				refresh();
			}
			case 6 -> {
				cf.cfgSort = cf.cfgSort == 0 ? 1 : 0;
				FlyConfig.save();
				refresh();
			}
			case 7 -> searchFocus = true;
			case 10 -> {
				if (sel != null) {
					if (VisualConfigs.load(sel)) say("Загружен: " + sel, true);
					else say("Не удалось загрузить: " + VisualConfigs.lastError, false);
					refresh();
				}
			}
			case 11 -> {
				if (sel != null) openModal(MODAL_OVERWRITE, "");
			}
			case 12 -> {
				if (sel != null) openModal(MODAL_RENAME, sel);
			}
			case 13 -> {
				if (sel != null) {
					String n = VisualConfigs.duplicate(sel);
					if (n != null) {
						refresh();
						select(n);
						say("Копия: " + n, true);
					} else {
						say("Не удалось создать копию", false);
					}
				}
			}
			case 14 -> {
				if (sel != null) openModal(MODAL_DELETE, "");
			}
			case 15 -> {
				if (sel != null && info != null && !info.corrupted) openModal(MODAL_DESC, info.description);
			}
			case 40 -> {
				cf.cfgOpacity = 0.96f;
				cf.cfgDim = 0.72f;
				cf.cfgAnimSpeed = 1.0f;
				cf.cfgScale = 1.0f;
				cf.cfgRadius = 8;
				cf.cfgAnim = true;
				cf.cfgCompact = false;
				cf.cfgDiff = true;
				cf.cfgAccent = -1;
				FlyConfig.save();
			}
			case 41 -> {
				cf.cfgAnim = !cf.cfgAnim;
				FlyConfig.save();
			}
			case 42 -> {
				cf.cfgCompact = !cf.cfgCompact;
				scroll = scrollTarget = 0;
				selY = -1f;
				FlyConfig.save();
			}
			case 43 -> {
				cf.cfgDiff = !cf.cfgDiff;
				FlyConfig.save();
			}
			default -> {
			}
		}
	}

	private void startClose() {
		if (closeT < 0f) {
			closeT = 0f;
			FlyConfig.save();
		}
	}

	// ------------------------------------------------------------------ ввод

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (closeT >= 0f) return true;
		if (button == 0) {
			double lx = (mx - ox) / sc;
			double ly = (my - oy) / sc;
			boolean searchHit = false;
			for (int i = hits.size() - 1; i >= 0; i--) {
				int[] h = hits.get(i);
				if (lx >= h[0] && lx < h[0] + h[2] && ly >= h[1] && ly < h[1] + h[3]) {
					if (h[4] >= 60 && h[4] <= 64) {
						dragSlider = h[4];
						setSlider(dragSlider, lx);
						return true;
					}
					if (h[4] == 7) searchHit = true;
					if (h[4] >= 100 && (ly < PY + 26 || ly > PY + PH)) continue;
					onHit(h[4]);
					if (!searchHit && h[4] != 7 && modal == MODAL_NONE) searchFocus = h[4] == 7;
					return true;
				}
			}
			if (modal == MODAL_NONE) searchFocus = false;
			return true;
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (dragSlider >= 0) {
			setSlider(dragSlider, (mx - ox) / sc);
			return true;
		}
		return super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		if (dragSlider >= 0) {
			dragSlider = -1;
			FlyConfig.save();
			return true;
		}
		return super.mouseReleased(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		if (modal == MODAL_NONE && !appearance) {
			scrollTarget -= (float) amount * (cfg().cfgCompact ? 25 : 37);
			return true;
		}
		return super.mouseScrolled(mx, my, amount);
	}

	@Override
	public boolean charTyped(char chr, int modifiers) {
		if (chr < 32 || chr == 127) return false;
		if (modal == MODAL_NEW || modal == MODAL_RENAME || modal == MODAL_DESC) {
			int max = modal == MODAL_DESC ? 140 : VisualConfigs.MAX_NAME;
			if (input.length() < max) input += chr;
			caret = 0f;
			return true;
		}
		if (modal == MODAL_NONE && searchFocus) {
			if (search.length() < 24) {
				search += chr;
				refresh();
				scrollTarget = 0;
			}
			caret = 0f;
			return true;
		}
		return false;
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (closeT >= 0f) return true;
		boolean ctrl = (mods & 2) != 0;
		boolean textModal = modal == MODAL_NEW || modal == MODAL_RENAME || modal == MODAL_DESC;
		if (modal != MODAL_NONE) {
			if (key == 256) {
				modal = MODAL_NONE;
				return true;
			}
			if (key == 257 || key == 335) {
				confirmModal();
				return true;
			}
			if (textModal) {
				if (key == 259 && !input.isEmpty()) {
					input = input.substring(0, input.length() - 1);
					return true;
				}
				if (ctrl && key == 86) {
					String clip = MinecraftClient.getInstance().keyboard.getClipboard().replaceAll("[\\r\\n]", " ");
					int max = modal == MODAL_DESC ? 140 : VisualConfigs.MAX_NAME;
					input = (input + clip);
					if (input.length() > max) input = input.substring(0, max);
					return true;
				}
			}
			return true;
		}
		if (key == 256) {
			if (searchFocus || !search.isEmpty()) {
				searchFocus = false;
				search = "";
				refresh();
			} else if (appearance) {
				appearance = false;
			} else {
				startClose();
			}
			return true;
		}
		if (searchFocus && key == 259 && !search.isEmpty()) {
			search = search.substring(0, search.length() - 1);
			refresh();
			return true;
		}
		if (key == 264 || key == 265) {
			int i = sel == null ? -1 : shown.indexOf(sel);
			if (!shown.isEmpty()) {
				i = Math.max(0, Math.min(shown.size() - 1, i + (key == 264 ? 1 : -1)));
				select(shown.get(i));
				int rh = (cfg().cfgCompact ? 22 : 34) + 3;
				int viewH = PH - 26 - 8;
				if (i * rh < scrollTarget) scrollTarget = i * rh;
				else if ((i + 1) * rh > scrollTarget + viewH) scrollTarget = (i + 1) * rh - viewH;
			}
			return true;
		}
		if (key == 257 && sel != null && !searchFocus) {
			onHit(10);
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}

	@Override
	public void close() {
		startClose();
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void renderBackground(DrawContext c) {
		// фон рисуется в render()
	}
}
