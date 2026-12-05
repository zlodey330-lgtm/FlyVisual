package com.flyvisual.util;

/**
 * Мультяшный воксельный питомец (в стиле «воксельного арта»): большая голова, чёткие кубики с пиксельной текстурой.
 * Один класс для всех: ходят на четырёх лапах, прыгают, летают с крыльями, парят (призрак), прыгают как слайм
 * или висят в воздухе с винтами (дрон). Какие части есть, решает фабрика ChibiFactoryFx. Без зависимостей от Minecraft.
 */
public final class ChibiPetFx extends PetModel {
	public static final int WALK = 0;
	public static final int HOP = 1;
	public static final int WINGS = 2;
	public static final int GHOST = 3;
	public static final int SLIME = 4;
	public static final int DRONE = 5;

	public int mode;
	public Part body;
	public Part head;
	public Part earL;
	public Part earR;
	public Part legFL;
	public Part legFR;
	public Part legBL;
	public Part legBR;
	public Part tail;
	public Part wingL;
	public Part wingR;
	public Part armL;
	public Part armR;
	public Part hat;
	public Part[] props = new Part[0];
	/** Амплитуда шага и покачивание тела. */
	public float swing = 30.0f;
	public float bob = 0.012f;
	/** Хвост: 0 нет, 1 кошачий (вверх), 2 пушистый (волочится), 3 помпон. */
	public int tailStyle;

	private static float sstep(float x) {
		x = Math.max(0.0f, Math.min(1.0f, x));
		return x * x * (3.0f - 2.0f * x);
	}

	private static float sin(float v) {
		return (float) Math.sin(v);
	}

	@Override
	public void animate(float time, float walk, float moving) {
		for (Part p : parts) {
			p.reset();
		}
		float breathe = sin(time * 2.0f);
		float j = jump >= 0.0f ? sin((float) Math.PI * jump) : 0.0f;
		float sw = swing * (1.0f + 0.45f * run);
		switch (mode) {
			case WALK -> {
				body.ty = bob * Math.abs(sin(walk)) * moving * (1.0f + 1.2f * run) + 0.03f * j;
				body.sy = 1.0f + 0.015f * breathe;
				body.rx = -4.0f * run - 6.0f * j;
				body.rz = -turn * 6.0f + 2.5f * sin(walk) * moving * run;
				float gl = sw * sin(walk) * moving;
				legFL.rx = gl - 45.0f * j;
				legBR.rx = gl + 40.0f * j;
				legFR.rx = -gl - 45.0f * j;
				legBL.rx = -gl + 40.0f * j;
				float glance = (float) Math.pow(Math.max(0.0, Math.sin(time * 0.37 + 1.0)), 12.0);
				head.rx = -2.5f * sin(2.0f * walk) * moving + 2.0f * sin(time * 1.3f) + 6.0f * run + 10.0f * j;
				head.ry = 10.0f * sin(time * 0.6f) * (1.0f - 0.7f * moving) + 34.0f * glance * (1.0f - moving) * (sin(time * 0.9f) > 0 ? 1 : -1);
				head.rz = 3.0f * sin(time * 0.8f + 1.0f) * (1.0f - moving) + 14.0f * glance * (1.0f - moving);
				ears(time, moving);
				tailAnim(time, moving);
			}
			case HOP -> {
				float h = Math.abs(sin(walk * 0.8f)) * moving * (1.0f + 0.8f * run);
				body.ty = 0.07f * h + 0.04f * j;
				body.rz = -turn * 5.0f;
				body.rx = -8.0f * sin(walk * 0.8f) * moving;
				legFL.rx = -28.0f * sin(walk * 0.8f) * moving;
				legFR.rx = -28.0f * sin(walk * 0.8f) * moving;
				legBL.rx = 34.0f * sin(walk * 0.8f) * moving;
				legBR.rx = 34.0f * sin(walk * 0.8f) * moving;
				body.sy = 1.0f + 0.02f * breathe;
				head.rx = 4.0f * sin(time * 1.5f) - 5.0f * h;
				head.ry = 12.0f * sin(time * 0.5f) * (1.0f - 0.6f * moving);
				ears(time, moving);
				tailAnim(time, moving);
			}
			case WINGS -> {
				// Стоит: крылья сложены и неподвижны. Идёт: мягкие небольшие взмахи
				float flap = sin(time * (8.0f + 6.0f * run + 10.0f * j));
				float fa = 24.0f * moving + 22.0f * run + 30.0f * j;
				body.ty = 0.03f * sin(time * 1.9f) + 0.03f * j;
				body.rx = 7.0f * moving + 10.0f * run - 8.0f * j;
				body.rz = -turn * 20.0f + 2.0f * sin(time * 1.3f);
				if (wingL != null) {
					wingL.rz = 14.0f + fa * flap;
					wingR.rz = -14.0f - fa * flap;
				}
				head.ry = 12.0f * sin(time * 0.7f) * (1.0f - 0.5f * moving);
				head.rz = 4.0f * sin(time * 1.1f);
				if (earL != null) {
					earL.rz = 2.0f * sin(time * 1.2f);
					earR.rz = -2.0f * sin(time * 1.2f + 1.0f);
				}
				if (tail != null) tail.rx = 10.0f * sin(time * 2.2f);
				if (legFL != null) {
					legFL.rx = -18.0f;
					legFR.rx = -18.0f;
				}
			}
			case GHOST -> {
				body.ty = 0.04f * sin(time * 2.0f);
				body.rx = 8.0f * moving + 8.0f * run;
				body.rz = 3.0f * sin(time * 1.4f) - turn * 16.0f;
				if (armL != null) {
					armL.rz = 25.0f + 14.0f * moving * sin(time * 4.0f) + 60.0f * j;
					armR.rz = -25.0f - 14.0f * moving * sin(time * 4.0f + 1.2f) - 60.0f * j;
				}
				if (hat != null) {
					hat.rz = 5.0f * sin(time * 1.6f);
					hat.rx = -6.0f * moving;
				}
				head.ry = 8.0f * sin(time * 0.9f);
			}
			case SLIME -> {
				float y;
				float lean = 0.0f;
				if (phase < 0.0f) {
					// Ожидание: дышит и чуть желейно покачивается
					y = 1.0f + 0.05f * breathe + 0.02f * sin(time * 5.3f);
				} else if (phase < 0.2f) {
					// Присел перед прыжком
					y = 1.0f - 0.3f * sstep(phase / 0.2f);
					lean = 6.0f * sstep(phase / 0.2f);
				} else if (phase < 0.7f) {
					float u = (phase - 0.2f) / 0.5f;
					float stretch = 0.7f + 0.55f * sstep(u / 0.15f);
					y = stretch + (0.97f - 1.25f) * sstep((u - 0.15f) / 0.85f) * (u > 0.15f ? 1.0f : 0.0f);
					lean = -10.0f * (float) Math.cos(Math.PI * u);
				} else {
					float w = (phase - 0.7f) / 0.3f;
					float land = 1.0f - 0.3f * (float) Math.exp(-4.0 * w) * (float) Math.cos(w * 12.0f);
					y = 0.97f + (land - 0.97f) * sstep(w / 0.06f);
				}
				body.sy = y;
				float xz = 1.0f / (float) Math.sqrt(y);
				body.sx = xz;
				body.sz = xz;
				body.rx = lean;
				body.rz = -turn * 6.0f;
				body.ty = -0.04f * (1.0f - y) ;
				if (head != null) {
					head.ry = 6.0f * sin(time * 0.8f) * (1.0f - moving);
					head.rx = 6.0f * (1.0f - y);
				}
			}
			default -> {
				// Дрон: висит, чуть наклоняется вперёд на ходу, винты вращаются
				body.ty = 0.03f * sin(time * 2.2f) + 0.04f * j;
				body.rx = 12.0f * moving + 2.0f * sin(time * 1.7f) + 10.0f * run;
				body.rz = 3.0f * sin(time * 1.3f) - turn * 18.0f;
				for (int i = 0; i < props.length; i++) {
					props[i].ry = (i % 2 == 0 ? 1 : -1) * time * (2200.0f + 800.0f * run);
				}
			}
		}
	}

	private void ears(float time, float moving) {
		if (earL == null) return;
		float twL = (float) Math.pow(Math.max(0.0, Math.sin(time * 1.1)), 14.0);
		float twR = (float) Math.pow(Math.max(0.0, Math.sin(time * 0.83 + 2.0)), 14.0);
		earL.rz = -14.0f * twL;
		earR.rz = 14.0f * twR;
		earL.rx = 4.0f * moving - 5.0f * twL;
		earR.rx = 4.0f * moving - 5.0f * twR;
	}

	private void tailAnim(float time, float moving) {
		if (tail == null) return;
		float wave = sin(time * 2.4f);
		switch (tailStyle) {
			case 1 -> {
				tail.rx = 20.0f - 10.0f * moving;
				tail.ry = wave * (14.0f + 6.0f * moving);
			}
			case 2 -> {
				tail.rx = 8.0f + 10.0f * moving;
				tail.ry = wave * (10.0f + 6.0f * moving);
			}
			default -> {
				tail.ry = wave * 8.0f;
				tail.rx = 3.0f * sin(time * 3.0f);
			}
		}
	}
}
