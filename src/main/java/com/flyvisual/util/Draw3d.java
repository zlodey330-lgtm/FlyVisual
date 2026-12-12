package com.flyvisual.util;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

/**
 * Простое рисование закрашенных кубов, лучей и произвольных четырёхугольников в мире
 * (без текстур и освещения). Использование: new Draw3d(true), несколько вызовов, затем flush().
 * Если ничего не нарисовано, flush() ничего не делает.
 */
public final class Draw3d {
	private final boolean translucent;
	/** Аддитивное смешивание: свечения складываются со сценой, а не перекрывают её. */
	private final boolean additive;
	private BufferBuilder buf;
	/** Кто сейчас пишет в общий буфер Tessellator: двум Draw3d одновременно нельзя. */
	private static Draw3d active;

	/** Дорисовывает и закрывает общий буфер, если им сейчас пользуется какой-то Draw3d. */
	public static void flushActive() {
		if (active != null) active.flush();
	}

	public Draw3d(boolean translucent) {
		this(translucent, false);
	}

	public Draw3d(boolean translucent, boolean additive) {
		this.translucent = translucent;
		this.additive = additive;
	}

	private BufferBuilder buffer() {
		if (active != null && active != this) {
			// Общий буфер занят другим Draw3d: сначала дорисовываем его, иначе будет «Already building»
			active.flush();
		}
		if (buf == null) {
			active = this;
			RenderSystem.setShader(GameRenderer::getPositionColorProgram);
			RenderSystem.enableBlend();
			if (additive) {
				RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
			} else {
				RenderSystem.defaultBlendFunc();
			}
			RenderSystem.disableCull();
			RenderSystem.enableDepthTest();
			if (translucent) {
				RenderSystem.depthMask(false);
			}
			buf = Tessellator.getInstance().getBuffer();
			buf.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
		}
		return buf;
	}

	/** Отправляет нарисованное на экран. */
	public void flush() {
		if (buf == null) return;
		Tessellator.getInstance().draw();
		if (translucent) {
			RenderSystem.depthMask(true);
		}
		RenderSystem.enableCull();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
		buf = null;
		if (active == this) {
			active = null;
		}
	}

	private void v(Matrix4f m, float x, float y, float z, float r, float g, float b, float a) {
		// Преобразуем вершину сами: ванильный vertex(Matrix4f, ...) создаёт новый Vector4f на каждую вершину (тысячи объектов в кадр)
		float wx = m.m00() * x + m.m10() * y + m.m20() * z + m.m30();
		float wy = m.m01() * x + m.m11() * y + m.m21() * z + m.m31();
		float wz = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
		buffer().vertex(wx, wy, wz).color(r, g, b, a).next();
	}

	/** Одна вершина с готовым цветом (для заранее собранных моделей). */
	public void vertex(Matrix4f m, float x, float y, float z, float r, float g, float b, float a) {
		v(m, x, y, z, r, g, b, a);
	}

	/**
	 * Рисует готовую модель из видеопамяти одним вызовом. light и alpha применяются как множитель цвета.
	 * Возвращает false, если не получилось (тогда вызывающий рисует обычным способом).
	 */
	public boolean drawMesh(GpuMesh mesh, Matrix4f m, float light, float alpha) {
		if (mesh == null || !GpuMesh.usable()) return false;
		try {
			// Порядок рисования сохраняем: сначала всё, что накопилось в буферах
			flush();
			flushActive();
			GpuMesh.drain();
			Matrix4f mv = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(m);
			RenderSystem.setShader(GameRenderer::getPositionColorProgram);
			RenderSystem.enableBlend();
			if (additive) {
				RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
			} else {
				RenderSystem.defaultBlendFunc();
			}
			RenderSystem.disableCull();
			RenderSystem.enableDepthTest();
			if (translucent) {
				RenderSystem.depthMask(false);
			}
			RenderSystem.setShaderColor(light, light, light, alpha);
			mesh.buffer.bind();
			mesh.buffer.draw(mv, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
			VertexBuffer.unbind();
			RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
			if (translucent) {
				RenderSystem.depthMask(true);
			}
			RenderSystem.enableCull();
			RenderSystem.defaultBlendFunc();
			RenderSystem.disableBlend();
			return true;
		} catch (Throwable t) {
			GpuMesh.disable(t);
			RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
			RenderSystem.depthMask(true);
			RenderSystem.enableCull();
			RenderSystem.defaultBlendFunc();
			RenderSystem.disableBlend();
			return false;
		}
	}

	/**
	 * Много вершин сразу: по 6 чисел (x, y, z, r, g, b) на вершину. Матрица и буфер берутся один раз,
	 * цвет собирается целыми числами, поэтому это заметно быстрее, чем вызывать vertex() на каждую вершину.
	 */
	public void quads(Matrix4f m, float[] a, float light, float alpha) {
		if (a.length == 0) return;
		BufferBuilder b = buffer();
		final float m00 = m.m00();
		final float m01 = m.m01();
		final float m02 = m.m02();
		final float m10 = m.m10();
		final float m11 = m.m11();
		final float m12 = m.m12();
		final float m20 = m.m20();
		final float m21 = m.m21();
		final float m22 = m.m22();
		final float m30 = m.m30();
		final float m31 = m.m31();
		final float m32 = m.m32();
		final float k = light * 255.0f;
		final int ai = Math.max(0, Math.min(255, Math.round(alpha * 255.0f)));
		for (int i = 0; i < a.length; i += 6) {
			float x = a[i];
			float y = a[i + 1];
			float z = a[i + 2];
			int r = (int) (a[i + 3] * k);
			int g = (int) (a[i + 4] * k);
			int bl = (int) (a[i + 5] * k);
			b.vertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31, m02 * x + m12 * y + m22 * z + m32)
					.color(r > 255 ? 255 : r, g > 255 ? 255 : g, bl > 255 ? 255 : bl, ai).next();
		}
	}

	/** Куб от (x0,y0,z0) до (x1,y1,z1). Грани слегка затемнены по сторонам, чтобы был виден объём. */
	public void cube(Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1,
					 float r, float g, float b, float a) {
		float top = 1.0f;
		float side1 = 0.84f;
		float side2 = 0.72f;
		float bottom = 0.58f;

		v(m, x0, y1, z0, r * top, g * top, b * top, a);
		v(m, x0, y1, z1, r * top, g * top, b * top, a);
		v(m, x1, y1, z1, r * top, g * top, b * top, a);
		v(m, x1, y1, z0, r * top, g * top, b * top, a);

		v(m, x0, y0, z0, r * bottom, g * bottom, b * bottom, a);
		v(m, x1, y0, z0, r * bottom, g * bottom, b * bottom, a);
		v(m, x1, y0, z1, r * bottom, g * bottom, b * bottom, a);
		v(m, x0, y0, z1, r * bottom, g * bottom, b * bottom, a);

		v(m, x0, y0, z1, r * side1, g * side1, b * side1, a);
		v(m, x1, y0, z1, r * side1, g * side1, b * side1, a);
		v(m, x1, y1, z1, r * side1, g * side1, b * side1, a);
		v(m, x0, y1, z1, r * side1, g * side1, b * side1, a);

		v(m, x1, y0, z0, r * side1, g * side1, b * side1, a);
		v(m, x0, y0, z0, r * side1, g * side1, b * side1, a);
		v(m, x0, y1, z0, r * side1, g * side1, b * side1, a);
		v(m, x1, y1, z0, r * side1, g * side1, b * side1, a);

		v(m, x1, y0, z1, r * side2, g * side2, b * side2, a);
		v(m, x1, y0, z0, r * side2, g * side2, b * side2, a);
		v(m, x1, y1, z0, r * side2, g * side2, b * side2, a);
		v(m, x1, y1, z1, r * side2, g * side2, b * side2, a);

		v(m, x0, y0, z0, r * side2, g * side2, b * side2, a);
		v(m, x0, y0, z1, r * side2, g * side2, b * side2, a);
		v(m, x0, y1, z1, r * side2, g * side2, b * side2, a);
		v(m, x0, y1, z0, r * side2, g * side2, b * side2, a);
	}

	/** Вертикальный луч: четыре боковые грани, внизу яркий, вверху прозрачный. */
	public void beam(Matrix4f m, float cx, float y0, float cz, float halfWidth, float height,
					 float r, float g, float b, float aBottom, float aTop) {
		float x0 = cx - halfWidth;
		float x1 = cx + halfWidth;
		float z0 = cz - halfWidth;
		float z1 = cz + halfWidth;
		float y1 = y0 + height;

		v(m, x0, y0, z1, r, g, b, aBottom);
		v(m, x1, y0, z1, r, g, b, aBottom);
		v(m, x1, y1, z1, r, g, b, aTop);
		v(m, x0, y1, z1, r, g, b, aTop);

		v(m, x1, y0, z0, r, g, b, aBottom);
		v(m, x0, y0, z0, r, g, b, aBottom);
		v(m, x0, y1, z0, r, g, b, aTop);
		v(m, x1, y1, z0, r, g, b, aTop);

		v(m, x1, y0, z1, r, g, b, aBottom);
		v(m, x1, y0, z0, r, g, b, aBottom);
		v(m, x1, y1, z0, r, g, b, aTop);
		v(m, x1, y1, z1, r, g, b, aTop);

		v(m, x0, y0, z0, r, g, b, aBottom);
		v(m, x0, y0, z1, r, g, b, aBottom);
		v(m, x0, y1, z1, r, g, b, aTop);
		v(m, x0, y1, z0, r, g, b, aTop);
	}

	/** Короткое имя для vertex (его используют модели питомцев). */
	public void vert(Matrix4f m, float x, float y, float z, float r, float g, float b, float a) {
		vertex(m, x, y, z, r, g, b, a);
	}
}
