package com.flyvisual.util;

import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;

/**
 * Накладка на модель по высоте над землёй: ниже линии front прозрачность полная, выше нулевая, между ними плавный переход
 * шириной band. Так камень или обугливание поднимается по фигуре снизу вверх. Высоту вершины находим обратным
 * преобразованием из координат камеры в мир.
 */
public final class SweepConsumer implements VertexConsumer {
	/** Пустой приёмник: слои с другим форматом вершин (блеск, предметы) в этой накладке не рисуются. */
	public static final VertexConsumer NOOP = new VertexConsumer() {
		public VertexConsumer vertex(double x, double y, double z) {
			return this;
		}

		public VertexConsumer color(int r, int g, int b, int a) {
			return this;
		}

		public VertexConsumer texture(float u, float v) {
			return this;
		}

		public VertexConsumer overlay(int u, int v) {
			return this;
		}

		public VertexConsumer light(int u, int v) {
			return this;
		}

		public VertexConsumer normal(float x, float y, float z) {
			return this;
		}

		public void next() {
		}

		public void fixedColor(int r, int g, int b, int a) {
		}

		public void unfixColor() {
		}
	};

	private final VertexConsumer out;
	private final float m01, m11, m21, m31;
	private final float ground;
	private final float front;
	private final float invBand;
	private final float r, g, b, a;
	private float wy;

	public SweepConsumer(VertexConsumer out, Matrix4f inverseView, float ground, float front, float band,
						 float r, float g, float b, float a) {
		this.out = out;
		this.m01 = inverseView.m01();
		this.m11 = inverseView.m11();
		this.m21 = inverseView.m21();
		this.m31 = inverseView.m31();
		this.ground = ground;
		this.front = front;
		this.invBand = 1.0f / Math.max(0.001f, band);
		this.r = r;
		this.g = g;
		this.b = b;
		this.a = a;
	}

	@Override
	public VertexConsumer vertex(double x, double y, double z) {
		wy = (float) (m01 * x + m11 * y + m21 * z + m31);
		out.vertex(x, y, z);
		return this;
	}

	@Override
	public VertexConsumer color(int red, int green, int blue, int alpha) {
		float k = (front - (wy - ground)) * invBand;
		k = k < 0.0f ? 0.0f : (k > 1.0f ? 1.0f : k);
		k = k * k * (3.0f - 2.0f * k);
		out.color(Math.round(red * r), Math.round(green * g), Math.round(blue * b), Math.round(alpha * a * k));
		return this;
	}

	@Override
	public VertexConsumer texture(float u, float v) {
		out.texture(u, v);
		return this;
	}

	@Override
	public VertexConsumer overlay(int u, int v) {
		out.overlay(u, v);
		return this;
	}

	@Override
	public VertexConsumer light(int u, int v) {
		out.light(u, v);
		return this;
	}

	@Override
	public VertexConsumer normal(float x, float y, float z) {
		out.normal(x, y, z);
		return this;
	}

	@Override
	public void next() {
		out.next();
	}

	@Override
	public void fixedColor(int red, int green, int blue, int alpha) {
		out.fixedColor(red, green, blue, alpha);
	}

	@Override
	public void unfixColor() {
		out.unfixColor();
	}
}
