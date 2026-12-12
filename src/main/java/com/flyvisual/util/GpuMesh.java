package com.flyvisual.util;

import com.flyvisual.fpsboost.FpsBoostInit;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;

import java.lang.ref.Cleaner;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Готовая модель в видеопамяти. Вершины загружаются на видеокарту один раз, дальше каждый кадр
 * рисуется одним вызовом без пересчёта вершин на процессоре. Это главный источник скорости косметики.
 * Если что-то пошло не так, один раз пишем в лог и навсегда возвращаемся к обычной отрисовке.
 */
public final class GpuMesh {
	private static volatile boolean broken;

	private static final Cleaner CLEANER = Cleaner.create();
	private static final ConcurrentLinkedQueue<VertexBuffer> DEAD = new ConcurrentLinkedQueue<>();

	/** Массив, из которого собрана модель (чтобы заметить, что исходные данные сменились). */
	final float[] source;
	final VertexBuffer buffer;

	private GpuMesh(float[] source, VertexBuffer buffer) {
		this.source = source;
		this.buffer = buffer;
	}

	public static boolean usable() {
		return !broken && com.flyvisual.module.impl.CosmeticStyleModule.gpuOn();
	}

	public static void disable(Throwable t) {
		if (!broken) {
			broken = true;
			try {
				FpsBoostInit.LOGGER.warn("FlyVisual: GPU-ускорение косметики выключено из-за ошибки, используется обычная отрисовка", t);
			} catch (Throwable ignored) {
			}
		}
	}

	/** Освобождает видеопамять моделей, которые уже никому не нужны. Вызывать только из потока отрисовки. */
	public static void drain() {
		VertexBuffer v;
		while ((v = DEAD.poll()) != null) {
			try {
				v.close();
			} catch (Throwable ignored) {
			}
		}
	}

	/** data: по 6 чисел (x, y, z, r, g, b) на вершину, вершины идут по четыре на четырёхугольник. null, если не вышло. */
	public static GpuMesh create(float[] data) {
		if (!usable() || data.length == 0) return null;
		try {
			drain();
			int vertices = data.length / 6;
			BufferBuilder bb = new BufferBuilder(vertices * 16 + 256);
			bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
			for (int i = 0; i < data.length; i += 6) {
				bb.vertex(data[i], data[i + 1], data[i + 2])
						.color(to255(data[i + 3]), to255(data[i + 4]), to255(data[i + 5]), 255).next();
			}
			BufferBuilder.BuiltBuffer built = bb.end();
			VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
			vb.bind();
			vb.upload(built);
			VertexBuffer.unbind();
			GpuMesh mesh = new GpuMesh(data, vb);
			final VertexBuffer toFree = vb;
			CLEANER.register(mesh, () -> DEAD.add(toFree));
			return mesh;
		} catch (Throwable t) {
			disable(t);
			return null;
		}
	}

	private static int to255(float v) {
		int i = Math.round(v * 255.0f);
		return i < 0 ? 0 : Math.min(i, 255);
	}
}
