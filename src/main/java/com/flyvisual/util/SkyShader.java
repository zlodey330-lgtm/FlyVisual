package com.flyvisual.util;

import com.flyvisual.config.Theme;
import com.flyvisual.fpsboost.FpsBoostInit;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.CameraSubmersionType;
import net.minecraft.client.render.DimensionEffects;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Небо на настоящем шейдере: один проход на видеокарте считает градиент, объёмные облака с освещением,
 * светила, звёзды, туманности, сияние и т. д. для каждого пикселя. Параметры режимов лежат в SkyParams.
 * Если шейдер не загрузился или упал, SkyEngine рисует прежнее небо.
 */
public final class SkyShader {
	private SkyShader() {
	}

	private static volatile ShaderProgram program;
	private static boolean failed;
	private static boolean registered;

	private static final float[] U = new float[SkyParams.UNIFORMS.length * 4];
	private static final float[] HOR = new float[3];
	private static final SkyParams.In IN = new SkyParams.In();
	private static VertexBuffer dome;
	private static final double LOW = -0.26;
	private static int resolution = 2;
	private static net.minecraft.client.gl.SimpleFramebuffer fbo;
	private static int fw, fh;
	private static boolean fboFailed;

	private static int curMode = -1, prevMode = -1;
	private static float blend = 1f;
	private static long lastNs;
	private static double animT;
	private static float windX;

	/** Вызывается при запуске клиента. Файл config/flyvisual_no_sky_shader.txt отключает шейдер (на случай несовместимой видеокарты). */
	public static void register() {
		try {
			Path off = FabricLoader.getInstance().getConfigDir().resolve("flyvisual_no_sky_shader.txt");
			if (Files.exists(off)) {
				failed = true;
				return;
			}
			CoreShaderRegistrationCallback.EVENT.register(ctx -> {
				ctx.register(new Identifier("flyvisual", "sky_shader"), VertexFormats.POSITION_TEXTURE, p -> program = p);
			});
			registered = true;
		} catch (Throwable t) {
			failed = true;
			FpsBoostInit.LOGGER.warn("Sky shader: регистрация не удалась, используется запасное небо", t);
		}
	}

	public static boolean available() {
		return registered && !failed && program != null;
	}

	private static void fail(Throwable t) {
		failed = true;
		FpsBoostInit.LOGGER.warn("Sky shader: ошибка отрисовки, включено запасное небо", t);
	}

	private static void setUniforms(ShaderProgram p) {
		for (int i = 0; i < SkyParams.UNIFORMS.length; i++) {
			net.minecraft.client.gl.GlUniform g = p.getUniform(SkyParams.UNIFORMS[i]);
			if (g != null) g.set(U[i * 4], U[i * 4 + 1], U[i * 4 + 2], U[i * 4 + 3]);
		}
	}

	private static VertexBuffer dome() {
		if (dome != null) return dome;
		// Ниже горизонта всё равно земля: купол начинается чуть под линией горизонта, и видеокарта не считает лишнее
		int az = 40;
		int el = 16;
		float r = 90f;
		BufferBuilder bb = new BufferBuilder(az * el * 4 * 20 + 256);
		bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
		for (int j = 0; j < el; j++) {
			double e0 = LOW + (Math.PI / 2 - LOW) * j / el;
			double e1 = LOW + (Math.PI / 2 - LOW) * (j + 1) / el;
			for (int i = 0; i < az; i++) {
				double a0 = Math.PI * 2 * i / az;
				double a1 = Math.PI * 2 * (i + 1) / az;
				vtx(bb, e0, a0, r);
				vtx(bb, e0, a1, r);
				vtx(bb, e1, a1, r);
				vtx(bb, e1, a0, r);
			}
		}
		BufferBuilder.BuiltBuffer built = bb.end();
		VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
		vb.bind();
		vb.upload(built);
		VertexBuffer.unbind();
		dome = vb;
		return vb;
	}

	private static void vtx(BufferBuilder bb, double e, double a, float r) {
		float ce = (float) Math.cos(e);
		bb.vertex(r * ce * (float) Math.cos(a), r * (float) Math.sin(e), r * ce * (float) Math.sin(a)).texture(0f, 0f).next();
	}

	/** Рисует небо в мире. Возвращает false, если шейдер недоступен (тогда работает запасное небо). */
	public static boolean render(WorldRenderContext ctx, int mode, float intensity, float speed, float cloudAmount, float cloudSpeed,
								 boolean bodies, boolean fx, int detail) {
		if (!available() || !useShader.getAsBoolean() || VisualGovernor.level() >= 3) return false;
		ClientWorld world = ctx.world();
		if (world == null || ctx.matrixStack() == null) return true;
		if (world.getDimensionEffects().getSkyType() != DimensionEffects.SkyType.NORMAL) return true;
		if (ctx.camera().getSubmersionType() != CameraSubmersionType.NONE) return true;
		try {
			int n = SkyParams.count();
			mode = Math.max(0, Math.min(n - 1, mode));
			long now = System.nanoTime();
			float dt = lastNs == 0 ? 0.016f : Math.min(0.1f, (now - lastNs) / 1.0e9f);
			lastNs = now;
			if (curMode < 0) curMode = mode;
			if (mode != curMode) {
				prevMode = curMode;
				curMode = mode;
				blend = 0f;
			}
			if (blend < 1f) blend = Math.min(1f, blend + dt / 1.8f);
			animT += dt * speed;
			windX += dt * cloudSpeed * 0.03f * (0.4f + speed * 0.3f);

			float td = ctx.tickDelta();
			SkyParams.In in = IN;
			in.t = (float) animT;
			double theta = world.getSkyAngle(td) * Math.PI * 2.0;
			in.sunX = (float) -Math.sin(theta);
			in.sunY = (float) Math.cos(theta);
			in.rain = world.getRainGradient(td);
			in.thunder = world.getThunderGradient(td);
			in.cloudAmt = cloudAmount;
			in.intensity = Math.max(0f, Math.min(1f, intensity));
			in.detail = detail;
			in.accent = Theme.accent();
			in.windX = windX;
			in.windZ = windX * 0.35f;
			in.preview = false;
			in.bodies = bodies;
			in.fx = fx;
			SkyParams.fill(U, curMode, blend < 1f ? prevMode : -1, blend, in, speed);
			SkyParams.horizon(U, HOR);
			SkyEngine.setFog(HOR[0], HOR[1], HOR[2], dt);

			ShaderProgram p = program;
			setUniforms(p);
			Matrix4f mv = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(ctx.matrixStack().peek().getPositionMatrix());
			RenderSystem.setShader(() -> p);
			RenderSystem.disableCull();
			RenderSystem.disableDepthTest();
			RenderSystem.depthMask(false);
			VertexBuffer vb = dome();
			int gov = VisualGovernor.level() >= 1 ? 1 : 0;
			float scale = SCALES[Math.max(0, Math.min(SCALES.length - 1, resolution + gov))];
			boolean done = false;
			if (scale < 0.99f && !fboFailed) done = drawLowRes(vb, mv, p, scale);
			if (!done) {
				RenderSystem.enableBlend();
				RenderSystem.defaultBlendFunc();
				vb.bind();
				vb.draw(mv, RenderSystem.getProjectionMatrix(), p);
				VertexBuffer.unbind();
			}
			RenderSystem.depthMask(true);
			RenderSystem.enableDepthTest();
			RenderSystem.enableCull();
			RenderSystem.disableBlend();
			return true;
		} catch (Throwable t) {
			RenderSystem.depthMask(true);
			RenderSystem.enableDepthTest();
			RenderSystem.enableCull();
			RenderSystem.disableBlend();
			fail(t);
			return false;
		}
	}

	private static final float[] SCALES = {1.0f, 0.75f, 0.5f, 0.35f, 0.25f};

	/** Включён ли шейдер неба (настройка «Шейдер неба»). Если нет, рисуется лёгкое небо без шейдера. */
	public static java.util.function.BooleanSupplier useShader = () -> true;

	/** Разрешение неба: 0 полное, 1 высокое (75%), 2 среднее (50%), 3 низкое (35%). */
	public static void setResolution(int r) {
		resolution = r;
	}

	/**
	 * Небо считается в уменьшенный буфер и растягивается с фильтрацией: облака мягкие, поэтому разницы почти не видно,
	 * а число считаемых пикселей падает в 2–8 раз. При любой ошибке сразу возвращаемся к прямой отрисовке.
	 */
	private static boolean drawLowRes(VertexBuffer vb, Matrix4f mv, ShaderProgram p, float scale) {
		net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
		net.minecraft.client.gl.Framebuffer main = mc.getFramebuffer();
		try {
			int w = Math.max(96, Math.round(main.textureWidth * scale));
			int h = Math.max(54, Math.round(main.textureHeight * scale));
			boolean mac = net.minecraft.client.MinecraftClient.IS_SYSTEM_MAC;
			if (fbo == null) {
				fbo = new net.minecraft.client.gl.SimpleFramebuffer(w, h, false, mac);
				fbo.setClearColor(0f, 0f, 0f, 0f);
				fw = w;
				fh = h;
				fbo.setTexFilter(org.lwjgl.opengl.GL11.GL_LINEAR);
			} else if (w != fw || h != fh) {
				fbo.resize(w, h, mac);
				fbo.setClearColor(0f, 0f, 0f, 0f);
				fw = w;
				fh = h;
				fbo.setTexFilter(org.lwjgl.opengl.GL11.GL_LINEAR);
			}
			fbo.clear(mac);
			fbo.beginWrite(true);
			RenderSystem.disableBlend();
			vb.bind();
			vb.draw(mv, RenderSystem.getProjectionMatrix(), p);
			VertexBuffer.unbind();
			main.beginWrite(true);

			Matrix4f savedProj = new Matrix4f(RenderSystem.getProjectionMatrix());
			net.minecraft.client.util.math.MatrixStack mvs = RenderSystem.getModelViewStack();
			var sorter = RenderSystem.getVertexSorting();
			RenderSystem.setProjectionMatrix(new Matrix4f(), sorter);
			mvs.push();
			try {
				mvs.loadIdentity();
				RenderSystem.applyModelViewMatrix();
			RenderSystem.setShader(net.minecraft.client.render.GameRenderer::getPositionTexProgram);
			RenderSystem.setShaderTexture(0, fbo.getColorAttachment());
			RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
			RenderSystem.enableBlend();
			RenderSystem.defaultBlendFunc();
			BufferBuilder bb = Tessellator.getInstance().getBuffer();
			bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
			bb.vertex(-1f, -1f, 0f).texture(0f, 0f).next();
			bb.vertex(1f, -1f, 0f).texture(1f, 0f).next();
			bb.vertex(1f, 1f, 0f).texture(1f, 1f).next();
			bb.vertex(-1f, 1f, 0f).texture(0f, 1f).next();
			BufferRenderer.drawWithGlobalProgram(bb.end());
			} finally {
				mvs.pop();
				RenderSystem.applyModelViewMatrix();
				RenderSystem.setProjectionMatrix(savedProj, sorter);
			}
			return true;
		} catch (Throwable t) {
			fboFailed = true;
			FpsBoostInit.LOGGER.warn("Sky shader: буфер низкого разрешения не работает, рисуем напрямую", t);
			try {
				main.beginWrite(true);
			} catch (Throwable ignored) {
				// ничего
			}
			return false;
		}
	}

	private static final float[] PU = new float[SkyParams.UNIFORMS.length * 4];
	private static final SkyParams.In PIN = new SkyParams.In();

	/** Превью режима в квадрате (x,y,s) на том же шейдере. Возвращает false, если шейдера нет. */
	public static boolean preview(DrawContext d, int mode, int x, int y, int s, float t, float alpha) {
		if (!available() || !useShader.getAsBoolean()) return false;
		try {
			SkyParams.In in = PIN;
			in.t = t * 1.6f + 5f;
			boolean follow = SkyParams.follows(mode);
			float ang = 0.42f + 0.38f * (float) Math.sin(t * 0.55f);
			in.sunX = (float) Math.cos(ang);
			in.sunY = (float) Math.sin(ang);
			in.rain = 0f;
			in.thunder = 0f;
			in.cloudAmt = 50f;
			in.intensity = Math.max(0f, Math.min(1f, alpha));
			in.detail = 1;
			in.accent = Theme.accent();
			in.windX = t * 0.05f;
			in.windZ = t * 0.018f;
			in.bodies = true;
			in.fx = true;
			SkyParams.fillPreview(PU, mode, in, (float) Math.sin(t * 0.4f) * 0.25f);
			ShaderProgram p = program;
			System.arraycopy(PU, 0, U, 0, PU.length);
			setUniforms(p);
			d.draw();
			RenderSystem.setShader(() -> p);
			RenderSystem.enableBlend();
			RenderSystem.defaultBlendFunc();
			Matrix4f m = d.getMatrices().peek().getPositionMatrix();
			BufferBuilder bb = Tessellator.getInstance().getBuffer();
			bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
			bb.vertex(m, x, y + s, 0f).texture(0f, 1f).next();
			bb.vertex(m, x + s, y + s, 0f).texture(1f, 1f).next();
			bb.vertex(m, x + s, y, 0f).texture(1f, 0f).next();
			bb.vertex(m, x, y, 0f).texture(0f, 0f).next();
			BufferRenderer.drawWithGlobalProgram(bb.end());
			RenderSystem.disableBlend();
			return true;
		} catch (Throwable th) {
			fail(th);
			return false;
		}
	}
}
