package com.flyvisual.util;

/**
 * Питомец с собственной анимацией: части собирает NewPets, а как они двигаются, описывает лямбда anim.
 * Читает походку из полей PetModel (run, turn, jump, speed). Без зависимостей от Minecraft.
 */
public final class ScriptedPet extends PetModel {
	public interface Anim {
		void run(ScriptedPet m, float time, float walk, float moving);
	}

	public Anim anim;

	@Override
	public void animate(float time, float walk, float moving) {
		for (Part p : parts) {
			p.reset();
		}
		if (anim != null) anim.run(this, time, walk, moving);
	}

	public Part part(String name, Part parent, float px, float py, float pz, Voxels v) {
		return addBlocky(name, parent, px, py, pz, v);
	}

	static float sin(float v) {
		return (float) Math.sin(v);
	}

	static float cos(float v) {
		return (float) Math.cos(v);
	}

	/** Короткий импульс: 0 почти всё время, на мгновение до 1 (для взглядов, зевков, ушек). period в секундах. */
	static float pulse(float time, float period, float offset, float sharp) {
		float s = sin(time * 6.2831853f / period + offset);
		return (float) Math.pow(Math.max(0.0f, s), sharp);
	}

	static float sstep(float a, float b, float x) {
		float t = Math.max(0.0f, Math.min(1.0f, (x - a) / (b - a)));
		return t * t * (3.0f - 2.0f * t);
	}
}
