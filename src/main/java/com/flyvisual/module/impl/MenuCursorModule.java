package com.flyvisual.module.impl;

import com.flyvisual.config.Theme;
import com.flyvisual.hud.Notifications;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.flyvisual.util.ColorUtil;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

/**
 * Свой курсор мыши в меню: форма, размер, свой цвет и след за курсором.
 * Рисуется поверх всего (в том числе над предметами и подсказками) одним вызовом отрисовки на кадр:
 * след это одна гладкая лента, стрелка векторная. Видно только тебе.
 */
public class MenuCursorModule extends Module {
	private static final String[] STYLES = {"Стрелка", "Круг", "Точка", "Прицел", "Системный"};
	private static final String[] TRAILS = {"Нет", "Хвост", "Радужный хвост", "Искры"};

	private final DoubleSetting style = addChoice("Cursor style", 0, STYLES);
	private final DoubleSetting size = addSetting("Cursor size", 18.0, 8.0, 40.0, 1.0);
	private final DoubleSetting useAccent = addToggle("Cursor accent color", true);
	private final DoubleSetting hue = addSetting("Cursor color (hue)", 200.0, 0.0, 355.0, 5.0);
	private final DoubleSetting rainbow = addToggle("Cursor rainbow", false);
	private final DoubleSetting trail = addChoice("Cursor trail", 1, TRAILS);
	private final DoubleSetting trailLen = addSetting("Trail length", 18.0, 4.0, 40.0, 1.0);
	private final DoubleSetting trailSize = addSetting("Trail size", 6.0, 2.0, 12.0, 1.0);
	private final DoubleSetting ripple = addToggle("Cursor click ripple", true);

	/** Точки следа: x, y, возраст в секундах. */
	private final List<float[]> points = new ArrayList<>();
	/** Искры: x, y, vx, vy, возраст, жизнь, оттенок. */
	private final List<float[]> sparks = new ArrayList<>();
	/** Волны от кликов: x, y, возраст. */
	private final List<float[]> waves = new ArrayList<>();
	private final Random random = new Random();

	private long lastNs;
	private float lastX = Float.NaN;
	private float lastY;
	private boolean wasDown;
	private Screen hiddenFor;
	private boolean failed;

	/** Буфер вершин кадра: x, y, цвет. Один вызов отрисовки на всё. */
	private BufferBuilder bb;
	private Matrix4f mat;
	private int vcount;

	/** Контур стрелки (единичный размер, остриё в 0,0). */
	private static final float[][] ARROW = {
			{0.00f, 0.00f}, {0.00f, 1.00f}, {0.25f, 0.78f}, {0.42f, 1.16f}, {0.58f, 1.09f}, {0.42f, 0.72f}, {0.74f, 0.72f}
	};
	private static final int[][] ARROW_TRIS = {{0, 1, 2}, {0, 2, 5}, {0, 5, 6}, {2, 3, 4}, {2, 4, 5}};

	public MenuCursorModule() {
		super("Menu Cursor", "Custom mouse cursor in menus with color and trail");
		ScreenEvents.AFTER_INIT.register((client, screen, w, h) ->
				ScreenEvents.afterRender(screen).register(this::onRender));
	}

	@Override
	public void onEnable() {
		failed = false;
		reset();
	}

	@Override
	public void onDisable() {
		restoreSystemCursor();
		reset();
	}

	private void reset() {
		points.clear();
		sparks.clear();
		waves.clear();
		lastX = Float.NaN;
		lastNs = 0;
		wasDown = false;
	}

	private void restoreSystemCursor() {
		try {
			MinecraftClient mc = mc();
			if (hiddenFor != null && mc.currentScreen != null) {
				GLFW.glfwSetInputMode(mc.getWindow().getHandle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
			}
		} catch (Throwable ignored) {
		}
		hiddenFor = null;
	}

	@Override
	public void onTick(MinecraftClient client) {
		if (client.currentScreen == null) {
			hiddenFor = null;
			if (!points.isEmpty() || !sparks.isEmpty()) reset();
			return;
		}
		// стиль «Системный» возвращает обычный курсор
		if (style.getInt() == 4 && hiddenFor != null) {
			restoreSystemCursor();
		}
	}

	private int color(float t) {
		if (rainbow.getBool()) {
			return 0xFF000000 | ColorUtil.hsv((System.nanoTime() / 8_000_000L) % 360L + t, 0.8f, 1.0f);
		}
		if (useAccent.getBool()) {
			return 0xFF000000 | (Theme.accent() & 0xFFFFFF);
		}
		return 0xFF000000 | ColorUtil.hsv(hue.getFloat(), 0.85f, 1.0f);
	}

	private static int alpha(int argb, float a) {
		int al = Math.max(0, Math.min(255, (int) (a * 255.0f)));
		return (al << 24) | (argb & 0xFFFFFF);
	}

	private void onRender(Screen screen, DrawContext ctx, int mx, int my, float delta) {
		if (!isEnabled() || failed) return;
		try {
			draw(screen, ctx);
		} catch (Throwable t) {
			failed = true;
			restoreSystemCursor();
			Notifications.push("Курсор: ошибка, модуль выключен", false);
		}
	}

	// ------------------------------------------------------------------ примитивы (одна общая лента вершин)

	private void v(float x, float y, int argb) {
		bb.vertex(mat, x, y, 0.0f).color(argb).next();
		vcount++;
	}

	private void tri(float x1, float y1, float x2, float y2, float x3, float y3, int argb) {
		v(x1, y1, argb);
		v(x2, y2, argb);
		v(x3, y3, argb);
	}

	private void quad(float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int c1, int c2, int c3, int c4) {
		v(x1, y1, c1);
		v(x2, y2, c2);
		v(x3, y3, c3);
		v(x1, y1, c1);
		v(x3, y3, c3);
		v(x4, y4, c4);
	}

	private void rect(float x1, float y1, float x2, float y2, int argb) {
		quad(x1, y1, x2, y1, x2, y2, x1, y2, argb, argb, argb, argb);
	}

	private static int segs(float r) {
		return Math.max(8, Math.min(40, (int) (r * 1.8f) + 8));
	}

	/** Круг с мягким краем: центр непрозрачный, по краю прозрачность падает на долю пикселя. */
	private void disc(float cx, float cy, float r, int argb) {
		int n = segs(r);
		float step = 6.2831855f / n;
		float px = cx + r;
		float py = cy;
		for (int i = 1; i <= n; i++) {
			float a = i * step;
			float nx = cx + (float) Math.cos(a) * r;
			float ny = cy + (float) Math.sin(a) * r;
			tri(cx, cy, px, py, nx, ny, argb);
			px = nx;
			py = ny;
		}
	}

	private void ring(float cx, float cy, float r, float thick, int argb) {
		int n = segs(r) + 8;
		float step = 6.2831855f / n;
		float ro = r;
		float ri = Math.max(0.0f, r - thick);
		float ox = cx + ro;
		float oy = cy;
		float ix = cx + ri;
		float iy = cy;
		for (int i = 1; i <= n; i++) {
			float a = i * step;
			float c = (float) Math.cos(a);
			float s = (float) Math.sin(a);
			float nox = cx + c * ro;
			float noy = cy + s * ro;
			float nix = cx + c * ri;
			float niy = cy + s * ri;
			quad(ox, oy, nox, noy, nix, niy, ix, iy, argb, argb, argb, argb);
			ox = nox;
			oy = noy;
			ix = nix;
			iy = niy;
		}
	}

	private void arrow(float x, float y, float size, int argb) {
		for (int[] t : ARROW_TRIS) {
			float[] a = ARROW[t[0]];
			float[] b = ARROW[t[1]];
			float[] c = ARROW[t[2]];
			tri(x + a[0] * size, y + a[1] * size, x + b[0] * size, y + b[1] * size, x + c[0] * size, y + c[1] * size, argb);
		}
	}

	/** Плавная лента следа: ширина и прозрачность падают к хвосту, цвет идёт градиентом. */
	private void ribbon(float ts, float life, int mode) {
		int n = points.size();
		if (n < 2) return;
		float[] nx = new float[n];
		float[] ny = new float[n];
		for (int i = 0; i < n; i++) {
			float[] p0 = points.get(Math.max(0, i - 1));
			float[] p1 = points.get(Math.min(n - 1, i + 1));
			float dx = p1[0] - p0[0];
			float dy = p1[1] - p0[1];
			float l = (float) Math.sqrt(dx * dx + dy * dy);
			if (l < 1.0e-4f) {
				nx[i] = 0.0f;
				ny[i] = 1.0f;
			} else {
				nx[i] = -dy / l;
				ny[i] = dx / l;
			}
		}
		long t0 = (System.nanoTime() / 8_000_000L) % 360L;
		float prevLx = 0, prevLy = 0, prevRx = 0, prevRy = 0;
		int prevC = 0;
		for (int i = 0; i < n; i++) {
			float[] p = points.get(i);
			float k = Math.max(0.0f, 1.0f - p[2] / life);
			k = k * k * (3.0f - 2.0f * k);
			float w = Math.max(0.2f, ts * 0.5f * k);
			int col = mode == 2 ? 0xFF000000 | ColorUtil.hsv(p[2] / life * 300.0f + t0, 0.8f, 1.0f) : color(p[2] * 100.0f);
			col = alpha(col, 0.6f * k);
			float lx = p[0] + nx[i] * w;
			float ly = p[1] + ny[i] * w;
			float rx = p[0] - nx[i] * w;
			float ry = p[1] - ny[i] * w;
			if (i > 0) {
				quad(prevLx, prevLy, lx, ly, rx, ry, prevRx, prevRy, prevC, col, col, prevC);
			}
			prevLx = lx;
			prevLy = ly;
			prevRx = rx;
			prevRy = ry;
			prevC = col;
		}
	}

	private void draw(Screen screen, DrawContext ctx) {
		MinecraftClient mc = mc();
		int styleIdx = style.getInt();
		if (styleIdx != 4 && hiddenFor != screen) {
			GLFW.glfwSetInputMode(mc.getWindow().getHandle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
			hiddenFor = screen;
		}

		double sw = mc.getWindow().getScaledWidth();
		double sh = mc.getWindow().getScaledHeight();
		float x = (float) (mc.mouse.getX() * sw / mc.getWindow().getWidth());
		float y = (float) (mc.mouse.getY() * sh / mc.getWindow().getHeight());

		long now = System.nanoTime();
		float dt = lastNs == 0 ? 0.016f : Math.min(0.1f, (now - lastNs) / 1.0e9f);
		lastNs = now;

		int trailMode = trail.getInt();
		float ts = trailSize.getFloat();
		float life = Math.max(0.1f, trailLen.getFloat() * 0.02f);

		// новые точки следа: одна на кадр, лента сама соединяет их
		if (!Float.isNaN(lastX)) {
			float dx = x - lastX;
			float dy = y - lastY;
			float dist = (float) Math.sqrt(dx * dx + dy * dy);
			if ((trailMode == 1 || trailMode == 2) && dist > 0.3f) {
				points.add(new float[]{x, y, 0.0f});
			} else if (trailMode == 3 && dist > 1.0f) {
				int n = Math.min(4, 1 + (int) (dist / 8.0f));
				for (int i = 0; i < n; i++) {
					float f = random.nextFloat();
					float ang = random.nextFloat() * 6.2831855f;
					float sp = 10.0f + random.nextFloat() * 30.0f;
					sparks.add(new float[]{lastX + dx * f, lastY + dy * f,
							(float) Math.cos(ang) * sp, (float) Math.sin(ang) * sp - 8.0f,
							0.0f, life * (0.6f + random.nextFloat() * 0.8f),
							random.nextFloat() * 60.0f});
				}
			}
		}
		lastX = x;
		lastY = y;
		if (sparks.size() > 120) sparks.subList(0, sparks.size() - 120).clear();
		if (points.size() > 90) points.subList(0, points.size() - 90).clear();

		// клик: волна
		boolean down = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
		if (down && !wasDown && ripple.getBool()) {
			waves.add(new float[]{x, y, 0.0f});
		}
		wasDown = down;

		for (int i = points.size() - 1; i >= 0; i--) {
			float[] p = points.get(i);
			p[2] += dt;
			if (p[2] >= life) points.remove(i);
		}
		for (int i = sparks.size() - 1; i >= 0; i--) {
			float[] s = sparks.get(i);
			s[4] += dt;
			if (s[4] >= s[5]) {
				sparks.remove(i);
				continue;
			}
			s[0] += s[2] * dt;
			s[1] += s[3] * dt;
			s[3] += 40.0f * dt;
		}
		for (int i = waves.size() - 1; i >= 0; i--) {
			float[] w = waves.get(i);
			w[2] += dt;
			if (w[2] >= 0.45f) waves.remove(i);
		}

		// всё одним проходом: ни один fill() не вызывается, предметы и подсказки остаются под курсором
		Tessellator tess = Tessellator.getInstance();
		bb = tess.getBuffer();
		mat = ctx.getMatrices().peek().getPositionMatrix();
		vcount = 0;
		bb.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

		if (trailMode == 1 || trailMode == 2) ribbon(ts, life, trailMode);
		for (float[] s : sparks) {
			float k = 1.0f - s[4] / s[5];
			int col = rainbow.getBool() ? 0xFF000000 | ColorUtil.hsv(s[6] * 6.0f, 0.8f, 1.0f) : color(s[6]);
			disc(s[0], s[1], Math.max(0.5f, ts * 0.35f * k), alpha(col, 0.9f * k));
		}
		for (float[] w : waves) {
			float k = w[2] / 0.45f;
			float e = 1.0f - (1.0f - k) * (1.0f - k);
			ring(w[0], w[1], 3.0f + e * size.getFloat() * 1.1f, 1.5f, alpha(color(0.0f), 1.0f - k));
		}
		drawCursor(x, y, styleIdx);

		if (vcount > 0) {
			RenderSystem.disableDepthTest();
			RenderSystem.enableBlend();
			RenderSystem.defaultBlendFunc();
			RenderSystem.setShader(GameRenderer::getPositionColorProgram);
			BufferRenderer.drawWithGlobalProgram(bb.end());
			RenderSystem.enableDepthTest();
		} else {
			bb.end();
		}
	}

	private void drawCursor(float x, float y, int styleIdx) {
		if (styleIdx == 4) return;
		float sz = size.getFloat();
		int col = color(0.0f);
		int outline = 0xE0101018;
		int shadow = 0x40000000;
		if (styleIdx == 0) {
			float sc = sz * 0.9f;
			// мягкая тень, контур из восьми смещённых копий и цветная заливка
			arrow(x + 1.5f, y + 2.0f, sc, shadow);
			float o = Math.max(0.8f, sz * 0.055f);
			for (int i = 0; i < 8; i++) {
				float a = i * 0.7853982f;
				arrow(x + (float) Math.cos(a) * o, y + (float) Math.sin(a) * o, sc, outline);
			}
			arrow(x, y, sc, col);
		} else if (styleIdx == 1) {
			float r = sz * 0.5f;
			ring(x, y, r + 1.0f, 1.0f, outline);
			ring(x, y, r, 2.0f, col);
			disc(x, y, Math.max(1.5f, sz * 0.12f), col);
		} else if (styleIdx == 2) {
			float r = Math.max(2.0f, sz * 0.3f);
			disc(x, y, r + 1.5f, outline);
			disc(x, y, r, col);
		} else {
			float arm = sz * 0.5f;
			float gap = Math.max(2.0f, sz * 0.15f);
			float t = 1.0f;
			rect(x - arm - 1, y - t - 1, x - gap + 1, y + t + 1, outline);
			rect(x + gap - 1, y - t - 1, x + arm + 1, y + t + 1, outline);
			rect(x - t - 1, y - arm - 1, x + t + 1, y - gap + 1, outline);
			rect(x - t - 1, y + gap - 1, x + t + 1, y + arm + 1, outline);
			rect(x - arm, y - t, x - gap, y + t, col);
			rect(x + gap, y - t, x + arm, y + t, col);
			rect(x - t, y - arm, x + t, y - gap, col);
			rect(x - t, y + gap, x + t, y + arm, col);
			rect(x - t, y - t, x + t, y + t, col);
		}
	}
}
