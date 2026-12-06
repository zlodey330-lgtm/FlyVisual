package com.flyvisual.module;

import com.flyvisual.config.FlyConfig;

import java.util.Locale;
import java.util.function.BooleanSupplier;

/**
 * Настройка модуля: ползунок, переключатель Вкл/Выкл или выбор из списка.
 * Значение хранится в конфиге.
 */
public class DoubleSetting {
	private final String name;
	private final String key;
	private final double min;
	private final double max;
	private final double step;
	private final boolean toggle;
	private final String[] labels;
	private double value;
	private final double def;
	private Runnable action;
	private BooleanSupplier visible;

	public DoubleSetting(String moduleName, String name, double def, double min, double max, double step) {
		this(moduleName, name, def, min, max, step, false, null);
	}

	private DoubleSetting(String moduleName, String name, double def, double min, double max, double step,
						  boolean toggle, String[] labels) {
		this.name = name;
		this.key = moduleName + "." + name;
		this.min = min;
		this.max = max;
		this.step = step;
		this.toggle = toggle;
		this.labels = labels;
		this.def = def;

		Double saved = FlyConfig.get().settings.get(key);
		this.value = normalize(saved != null ? saved : def);
	}

	/** Переключатель Вкл/Выкл. */
	public static DoubleSetting createToggle(String moduleName, String name, boolean def) {
		return new DoubleSetting(moduleName, name, def ? 1.0 : 0.0, 0.0, 1.0, 1.0, true, null);
	}

	/** Обычная кнопка: по нажатию просто выполняет действие. */
	public static DoubleSetting createButton(String moduleName, String name, Runnable action) {
		DoubleSetting b = new DoubleSetting(moduleName, name, 0.0, 0.0, 1.0, 1.0, false, null);
		b.action = action;
		return b;
	}

	/** Показывать настройку в меню только пока условие выполняется (например, настройки выбранного сезона). */
	public DoubleSetting visibleWhen(BooleanSupplier condition) {
		this.visible = condition;
		return this;
	}

	public boolean isConditional() {
		return visible != null;
	}

	public boolean isVisible() {
		return visible == null || visible.getAsBoolean();
	}

	public boolean isButton() {
		return action != null;
	}

	public void press() {
		if (action != null) action.run();
	}

	/** Выбор из списка (например, тип частиц). */
	public static DoubleSetting createChoice(String moduleName, String name, int defIndex, String... labels) {
		return new DoubleSetting(moduleName, name, defIndex, 0.0, labels.length - 1, 1.0, false, labels);
	}

	private double normalize(double v) {
		double clamped = Math.max(min, Math.min(max, v));
		double stepped = Math.round((clamped - min) / step) * step + min;
		stepped = Math.max(min, Math.min(max, stepped));
		return Math.round(stepped * 10000.0) / 10000.0;
	}

	/** Перечитать значение из конфига (после загрузки сохранённого набора настроек). */
	public void reload() {
		Double saved = FlyConfig.get().settings.get(key);
		this.value = normalize(saved != null ? saved : def);
	}

	public String getName() {
		return name;
	}

	public double getMin() {
		return min;
	}

	public double getMax() {
		return max;
	}

	public String[] getLabels() {
		return labels;
	}

	public boolean isChoice() {
		return labels != null;
	}

	public boolean isToggle() {
		return toggle;
	}

	public double get() {
		return value;
	}

	public int getInt() {
		return (int) Math.round(value);
	}

	public float getFloat() {
		return (float) value;
	}

	public boolean getBool() {
		return value >= 0.5;
	}

	public void set(double v) {
		value = normalize(v);
		FlyConfig.get().settings.put(key, value);
	}

	public void flip() {
		set(getBool() ? 0.0 : 1.0);
	}

	/** Значение для показа в меню. */
	public String format() {
		if (toggle) {
			return getBool() ? "Вкл" : "Выкл";
		}
		if (labels != null) {
			return labels[Math.max(0, Math.min(labels.length - 1, getInt()))];
		}
		int decimals = step >= 1.0 ? 0 : (step >= 0.1 ? 1 : 2);
		return String.format(Locale.ROOT, "%." + decimals + "f", value);
	}
}
