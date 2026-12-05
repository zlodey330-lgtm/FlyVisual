package com.flyvisual.fpsboost;

import com.mojang.blaze3d.platform.GlDebugInfo;

import java.lang.management.ManagementFactory;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Определяет характеристики ПК и оценивает их по шкале 0..100: процессор, видеокарта, оперативная память
 * и память, доступная игре. Оценка приблизительная (по названиям и числу потоков), но для выбора
 * профиля настроек её хватает. Вызывать из потока отрисовки (нужен OpenGL для имени видеокарты).
 */
public final class HardwareInfo {
	public String cpuName = "Неизвестный процессор";
	public int threads;
	public String gpuName = "Неизвестная видеокарта";
	public String gpuVendor = "";
	public long ramTotalMb;
	public long heapMaxMb;
	public boolean integratedGpu;
	public int cpuScore;
	public int gpuScore;
	public int ramScore;
	public int heapScore;
	public int score;

	private static HardwareInfo cached;

	private HardwareInfo() {
	}

	public static synchronized HardwareInfo get() {
		if (cached == null) cached = detect();
		return cached;
	}

	public int tier() {
		return score < 38 ? 0 : score < 68 ? 1 : 2;
	}

	private static HardwareInfo detect() {
		HardwareInfo h = new HardwareInfo();
		Runtime rt = Runtime.getRuntime();
		h.threads = Math.max(1, rt.availableProcessors());
		h.heapMaxMb = rt.maxMemory() / 1048576L;
		try {
			String cpu = GlDebugInfo.getCpuInfo();
			if (cpu != null && !cpu.isBlank()) h.cpuName = cpu.trim().replaceAll("\\s+", " ");
		} catch (Throwable ignored) {
		}
		try {
			String gpu = GlDebugInfo.getRenderer();
			if (gpu != null && !gpu.isBlank()) h.gpuName = gpu.trim().replaceAll("\\s+", " ");
			String vendor = GlDebugInfo.getVendor();
			if (vendor != null) h.gpuVendor = vendor.trim();
		} catch (Throwable ignored) {
		}
		h.ramTotalMb = totalRamMb(h.heapMaxMb);
		h.cpuScore = scoreCpu(h.cpuName, h.threads);
		h.gpuScore = scoreGpu(h.gpuName, h);
		h.ramScore = scoreRam(h.ramTotalMb);
		h.heapScore = scoreHeap(h.heapMaxMb);
		double total = 0.40 * h.gpuScore + 0.30 * h.cpuScore + 0.12 * h.ramScore + 0.18 * h.heapScore;
		// Слабая видеокарта тянет всё вниз, даже если остальное мощное
		if (h.gpuScore < 30) total = Math.min(total, h.gpuScore + 25.0);
		if (h.heapMaxMb < 1536) total = Math.min(total, 45.0);
		h.score = (int) Math.round(Math.max(0.0, Math.min(100.0, total)));
		return h;
	}

	private static long totalRamMb(long fallbackHeap) {
		try {
			java.lang.management.OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
			if (os instanceof com.sun.management.OperatingSystemMXBean sun) {
				long total = sun.getTotalMemorySize();
				if (total > 0) return total / 1048576L;
			}
		} catch (Throwable ignored) {
		}
		return Math.max(fallbackHeap, fallbackHeap * 2);
	}

	private static int clamp(double v) {
		return (int) Math.round(Math.max(0.0, Math.min(100.0, v)));
	}

	private static int firstInt(Pattern p, String s) {
		Matcher m = p.matcher(s);
		if (!m.find()) return -1;
		try {
			return Integer.parseInt(m.group(m.groupCount()));
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	private static int scoreCpu(String name, int threads) {
		String n = name.toLowerCase(Locale.ROOT);
		double score = Math.min(60.0, threads * 4.5);
		if (n.contains("ryzen 9") || n.contains("core i9") || n.contains("core(tm) i9") || n.contains("ultra 9")) score += 20;
		else if (n.contains("ryzen 7") || n.contains("i7") || n.contains("ultra 7") || n.contains("apple m")) score += 15;
		else if (n.contains("ryzen 5") || n.contains("i5") || n.contains("ultra 5")) score += 9;
		else if (n.contains("ryzen 3") || n.contains("i3") || n.contains("celeron") || n.contains("pentium") || n.contains("athlon")
				|| n.contains("atom")) score -= 6;
		int intel = firstInt(Pattern.compile("i[3579]-(\\d{4,5})"), n);
		if (intel > 0) {
			int gen = intel >= 10000 ? intel / 1000 : (intel >= 1000 ? intel / 1000 : 0);
			if (gen >= 12) score += 12;
			else if (gen >= 10) score += 6;
			else if (gen > 0 && gen <= 7) score -= 5;
		}
		int ryzen = firstInt(Pattern.compile("ryzen [3579] (\\d)\\d{3}"), n);
		if (ryzen >= 7) score += 12;
		else if (ryzen >= 5) score += 8;
		else if (ryzen > 0 && ryzen <= 2) score -= 5;
		if (Pattern.compile("\\d{4,5}(u|y)\\b").matcher(n).find()) score -= 8; // экономичные ноутбучные
		return clamp(score);
	}

	private static int scoreGpu(String name, HardwareInfo h) {
		String n = name.toLowerCase(Locale.ROOT);
		boolean laptop = n.contains("laptop") || n.contains("mobile") || n.contains("max-q");
		double score;
		if (n.contains("llvmpipe") || n.contains("software") || n.contains("swrast") || n.contains("basic render")) {
			h.integratedGpu = true;
			return 4;
		}
		if (n.contains("adreno") || n.contains("mali") || n.contains("powervr") || n.contains("videocore")) {
			// Телефон или планшет (лаунчеры Pojav и т.п.)
			h.integratedGpu = true;
			int num = firstInt(Pattern.compile("adreno\\D*(\\d{3})"), n);
			if (n.contains("adreno")) return clamp(num >= 700 ? 55 : num >= 640 ? 42 : num >= 600 ? 32 : 22);
			return n.contains("mali-g7") || n.contains("immortalis") ? 38 : 24;
		}
		Matcher rtx = Pattern.compile("rtx\\s*(\\d)0(\\d)0").matcher(n);
		Matcher gtx = Pattern.compile("gtx\\s*(\\d{3,4})").matcher(n);
		Matcher rx = Pattern.compile("rx\\s*(\\d{3,4})").matcher(n);
		if (rtx.find()) {
			int series = Integer.parseInt(rtx.group(1));
			int tier = Integer.parseInt(rtx.group(2)) * 10;
			double base = series <= 2 ? 52 : series == 3 ? 62 : series == 4 ? 72 : 80;
			score = base + (tier - 50) * 0.5;
			if (tier >= 90) score += 5;
		} else if (gtx.find()) {
			int num = Integer.parseInt(gtx.group(1));
			if (num >= 1600) {
				score = 46 + (num % 100 - 50) * 0.4;
			} else if (num >= 1000) {
				score = 38 + (num % 100 - 50) * 0.5;
			} else {
				score = num >= 900 ? 34 : num >= 700 ? 26 : 18;
			}
		} else if (n.contains("geforce gt ") || n.contains("geforce mx")) {
			score = n.contains("mx") ? 24 : 14;
		} else if (rx.find()) {
			int num = Integer.parseInt(rx.group(1));
			if (num >= 7000) score = 72 + ((num / 100) % 10 - 6) * 6;
			else if (num >= 6000) score = 68 + ((num / 100) % 10 - 6) * 7;
			else if (num >= 5000) score = 52 + ((num / 100) % 10 - 5) * 7;
			else score = 30 + (num % 100 - 40) * 0.4;
		} else if (n.contains("apple m")) {
			score = n.contains("pro") || n.contains("max") || n.contains("ultra") ? 85 : 68;
		} else if (n.contains("arc")) {
			score = n.contains("a7") ? 62 : 46;
		} else if (n.contains("iris xe") || n.contains("xe graphics")) {
			h.integratedGpu = true;
			score = 28;
		} else if (n.contains("uhd") || n.contains("hd graphics") || n.contains("iris")) {
			h.integratedGpu = true;
			score = 14;
		} else if (n.contains("radeon graphics") || n.contains("vega") || n.contains("radeon(tm) graphics") || n.contains("radeon r")) {
			h.integratedGpu = true;
			score = n.contains("780m") || n.contains("680m") ? 40 : 22;
		} else if (n.contains("nvidia") || n.contains("geforce") || n.contains("radeon") || n.contains("amd")) {
			score = 40;
		} else {
			score = 32;
		}
		if (laptop) score -= 8;
		return clamp(score);
	}

	private static int scoreRam(long mb) {
		if (mb >= 30000) return 100;
		if (mb >= 15000) return 80;
		if (mb >= 11000) return 65;
		if (mb >= 7000) return 50;
		if (mb >= 5000) return 35;
		if (mb >= 3500) return 22;
		return 10;
	}

	private static int scoreHeap(long mb) {
		if (mb >= 6000) return 100;
		if (mb >= 4000) return 80;
		if (mb >= 3000) return 65;
		if (mb >= 2000) return 48;
		if (mb >= 1500) return 32;
		if (mb >= 1000) return 20;
		return 12;
	}
}
