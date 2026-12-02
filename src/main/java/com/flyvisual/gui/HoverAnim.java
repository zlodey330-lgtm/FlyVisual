package com.flyvisual.gui;

import java.util.Map;
import java.util.WeakHashMap;

/** Плавное наведение для виджетов без собственного состояния (серые кнопки темы «Серебро»): значение 0..1 по реальному времени. */
public final class HoverAnim {
	private static final Map<Object, float[]> STATE = new WeakHashMap<>();

	private HoverAnim() {
	}

	/** Двигает значение к цели и возвращает его. Состояние живёт, пока жив виджет (слабая ссылка, утечек нет). */
	public static float step(Object widget, boolean hovered) {
		long now = System.nanoTime();
		float[] st = STATE.get(widget);
		if (st == null) {
			st = new float[] {0.0f, now};
			STATE.put(widget, st);
		}
		float dt = Math.min(0.05f, (now - (long) st[1]) / 1.0e9f);
		st[1] = now;
		st[0] += ((hovered ? 1.0f : 0.0f) - st[0]) * (1.0f - (float) Math.exp(-dt * 14.0f));
		return st[0];
	}
}
