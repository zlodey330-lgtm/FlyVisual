package com.flyvisual.module.impl;

import com.flyvisual.hud.Notifications;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Размытие в движении. Настоящее направленное размытие, как в кино: картинка размывается вдоль движения камеры
 * (поворот), а при движении вперёд ещё и лучами от центра. Никакого наложения прошлого кадра, поэтому нет «призраков»
 * и двоения. Длина размытия считается от скорости поворота за время выдержки, а не от кадра, поэтому на любом FPS
 * выглядит одинаково. Когда камера неподвижна, ничего не рисуется и нагрузки нет.
 * <p>
 * Работает и с шейдерпаками: размывается уже готовая картинка мира, интерфейс остаётся чётким.
 */
public class MotionBlurModule extends Module {
	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("flyvisual");
	private static final String[] MODES = {"Всегда", "При повороте камеры", "При повороте и движении"};

	private static volatile ShaderProgram program;
	private static boolean registered;

	private final DoubleSetting strength = addSetting("Blur strength", 45.0, 5.0, 100.0, 5.0);
	private final DoubleSetting mode = addChoice("Blur mode", 2, MODES);
	private final DoubleSetting sensitivity = addSetting("Blur sensitivity", 50.0, 10.0, 100.0, 10.0);
	private final DoubleSetting response = addSetting("Blur response", 8.0, 2.0, 20.0, 1.0);

	private Framebuffer copy;
	private int width;
	private int height;
	private boolean failed;

	private long lastNanos;
	private float lastYaw = Float.NaN;
	private float lastPitch;
	/** Сглаженная скорость поворота в долях экрана в секунду. */
	private double vx;
	private double vy;
	private double vz;

	public MotionBlurModule() {
		super("Motion Blur", "Cinematic directional motion blur");
	}

	/** Регистрация шейдера при запуске клиента. */
	public static void register() {
		if (registered) return;
		try {
			CoreShaderRegistrationCallback.EVENT.register(ctx ->
					ctx.register(new Identifier("flyvisual", "mblur"), VertexFormats.POSITION_TEXTURE, p -> program = p));
			registered = true;
		} catch (Throwable t) {
			LOGGER.warn("FlyVisual: шейдер размытия не зарегистрирован", t);
		}
	}

	@Override
	public void onEnable() {
		failed = false;
		lastNanos = 0;
		lastYaw = Float.NaN;
		vx = 0.0;
		vy = 0.0;
		vz = 0.0;
	}

	@Override
	public void onDisable() {
		release();
	}

	private void release() {
		if (copy != null) {
			try {
				copy.delete();
			} catch (Throwable ignored) {
			}
		}
		copy = null;
	}

	private static float wrap(float deg) {
		return ((deg % 360.0f) + 540.0f) % 360.0f - 180.0f;
	}

	/** Вызывается из GameRendererMixin каждый кадр после отрисовки мира (до интерфейса). */
	public void process(float tickDelta) {
		if (!isEnabled() || failed || com.flyvisual.util.VisualGovernor.level() >= 2) return;
		ShaderProgram p = program;
		if (p == null) return;
		MinecraftClient mc = mc();
		if (mc.world == null || mc.player == null || mc.currentScreen != null && mc.currentScreen.shouldPause()) {
			lastNanos = 0;
			lastYaw = Float.NaN;
			return;
		}

		long now = System.nanoTime();
		double dt = lastNanos == 0 ? 0.016 : Math.min(0.1, (now - lastNanos) / 1.0e9);
		lastNanos = now;
		if (dt <= 0.0001) return;

		// Угловая скорость камеры берётся из плавного (между тиками) положения, поэтому без ступенек
		float yaw = mc.player.getYaw(tickDelta);
		float pitch = mc.player.getPitch(tickDelta);
		double fov = Math.max(30.0, Math.min(140.0, mc.options.getFov().getValue()));
		double aspect = (double) mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getFramebufferHeight());
		double hfov = Math.toDegrees(2.0 * Math.atan(Math.tan(Math.toRadians(fov) / 2.0) * aspect));
		double tx = 0.0;
		double ty = 0.0;
		if (!Float.isNaN(lastYaw)) {
			tx = wrap(yaw - lastYaw) / hfov / dt;
			ty = -(pitch - lastPitch) / fov / dt;
		}
		lastYaw = yaw;
		lastPitch = pitch;

		int m = mode.getInt();
		double tz = 0.0;
		if (m != 1) {
			Vec3d vel = mc.player.getVelocity();
			double fwdSpeed = Math.hypot(vel.x, vel.z) * 20.0;
			tz = Math.min(1.0, fwdSpeed / 14.0);
		}

		// Сглаживание скорости: плавно разгоняется и затухает, без дёрганья
		double rate = response.get();
		double a = 1.0 - Math.exp(-rate * dt * 2.0);
		vx += (tx - vx) * a;
		vy += (ty - vy) * a;
		vz += (tz - vz) * a;

		double str = strength.get() / 100.0;
		double shutter = 0.004 + str * 0.026;
		double sens = 0.4 + sensitivity.get() / 100.0 * 1.6;
		double dx = vx * shutter * sens;
		double dy = vy * shutter * sens;
		double len = Math.hypot(dx, dy);
		double maxLen = 0.05 + 0.10 * str;
		if (len > maxLen) {
			dx *= maxLen / len;
			dy *= maxLen / len;
			len = maxLen;
		}
		double zoom = vz * (0.02 + 0.12 * str) * (0.4 + sensitivity.get() / 100.0 * 0.9);
		// Мёртвая зона: на месте картинка идеально чёткая и ничего не рисуется
		if (len < 0.0012 && zoom < 0.004) return;

		try {
			int fw = mc.getWindow().getFramebufferWidth();
			int fh = mc.getWindow().getFramebufferHeight();
			Framebuffer main = mc.getFramebuffer();
			if (copy == null || fw != width || fh != height) {
				if (copy != null) copy.delete();
				copy = new SimpleFramebuffer(fw, fh, false, MinecraftClient.IS_SYSTEM_MAC);
				copy.setTexFilter(GL11.GL_LINEAR);
				width = fw;
				height = fh;
			}

			// 1. Копируем картинку мира одним блитом (быстрее, чем рисовать квадом)
			GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
			GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.fbo);
			GL30.glBlitFramebuffer(0, 0, fw, fh, 0, 0, fw, fh, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);

			// 2. Рисуем её обратно через шейдер направленного размытия
			main.beginWrite(false);
			RenderSystem.disableDepthTest();
			RenderSystem.disableBlend();
			RenderSystem.setShader(() -> p);
			RenderSystem.setShaderTexture(0, copy.getColorAttachment());
			int samples = (len + zoom * 0.5) > 0.04 ? 20 : 12;
			if (com.flyvisual.util.VisualGovernor.level() >= 1) samples = Math.max(8, samples * 2 / 3);
			GlUniform u = p.getUniform("P");
			if (u != null) u.set((float) dx, (float) dy, (float) zoom, (float) samples);
			BufferBuilder bb = Tessellator.getInstance().getBuffer();
			bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
			bb.vertex(-1.0, -1.0, 0.0).texture(0.0f, 0.0f).next();
			bb.vertex(1.0, -1.0, 0.0).texture(1.0f, 0.0f).next();
			bb.vertex(1.0, 1.0, 0.0).texture(1.0f, 1.0f).next();
			bb.vertex(-1.0, 1.0, 0.0).texture(0.0f, 1.0f).next();
			BufferRenderer.drawWithGlobalProgram(bb.end());
			RenderSystem.enableDepthTest();
			main.beginWrite(true);
		} catch (Throwable t) {
			failed = true;
			release();
			LOGGER.error("FlyVisual: Motion Blur отключён из-за ошибки", t);
			Notifications.push("Размытие: ошибка (" + t.getClass().getSimpleName() + "), подробности в latest.log", false);
		}
	}
}
