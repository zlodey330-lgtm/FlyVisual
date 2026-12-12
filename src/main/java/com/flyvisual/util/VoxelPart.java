package com.flyvisual.util;

import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

/**
 * Часть модели, собранная из мелких кубиков (вокселей) по форме (SDF) и раскраске (Paint).
 * Хранятся только видимые грани, у каждой вершины своё затенение (как мягкое затенение углов в Minecraft),
 * поэтому даже из кубиков получается объём и «шерсть». Сборка один раз, потом рисование почти бесплатное.
 */
public final class VoxelPart {
	// Яркость граней: верх, низ, +X, -X, +Z, -Z
	private static final float[] SHADE = {1.0f, 0.55f, 0.80f, 0.80f, 0.90f, 0.72f};
	/** Сетка текселей HD-фактуры на единицу длины модели. */
	private static final float TEXEL = 64.0f;
	/** Дальше этого расстояния (блоков) вместо HD рисуется лёгкая блочная версия: деталей всё равно не видно. */
	private static final float HD_RANGE = 24.0f;
	/** Модели короче этого (в числах, 6 на вершину) рисуем обычным способом: загрузка в видеопамять не окупится. */
	private static final int GPU_MIN = 6 * 4 * 48;
	private GpuMesh gpuVoxel;
	private GpuMesh gpuHd;
	private static final int[][] DIR = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};

	/** По 24 числа на квад: 4 вершины × (x, y, z, r, g, b). */
	private final float[] data;
	private final int quads;

	private VoxelPart(float[] data, int quads) {
		this.data = data;
		this.quads = quads;
	}

	// ---------- HD: те же формы, но гладкая поверхность и мелкая детализация ----------

	private static final java.util.concurrent.ExecutorService HD_POOL = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "flyvisual-hd-build");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	});

	/** Как собрать HD-версию (исходная форма сохраняется). null = HD для этой части нет, остаётся Voxel. */
	private java.util.function.Supplier<float[]> hdSource;
	private volatile float[] hdData;
	private volatile boolean hdStarted;

	private VoxelPart withHd(java.util.function.Supplier<float[]> src) {
		this.hdSource = src;
		return this;
	}

	private void startHd() {
		if (hdStarted || hdSource == null) return;
		hdStarted = true;
		java.util.function.Supplier<float[]> src = hdSource;
		HD_POOL.execute(() -> {
			try {
				hdData = src.get();
			} catch (Throwable t) {
				hdData = null;
			}
		});
	}

	/** Сглаженная сетка SmoothMesher в формат части: по четыре вершины (x, y, z, r, g, b) на квад. */
	private static float[] fromSmooth(SmoothMesher.Result r) {
		float[] out = new float[r.quads * 24];
		int vc = r.quads * 4;
		for (int i = 0; i < vc; i++) {
			out[i * 6] = r.pos[i * 3];
			out[i * 6 + 1] = r.pos[i * 3 + 1];
			out[i * 6 + 2] = r.pos[i * 3 + 2];
			out[i * 6 + 3] = r.rgb[i * 3];
			out[i * 6 + 4] = r.rgb[i * 3 + 1];
			out[i * 6 + 5] = r.rgb[i * 3 + 2];
		}
		return out;
	}

	/** Часть из воксельной сетки Voxels: Voxel = кубики, HD = гладкая сетка SmoothMesher. */
	public static VoxelPart fromVoxels(Voxels v, float px, float py, float pz) {
		VoxelPart p = fromMesh(v.bakeBlocky(px, py, pz));
		return p.withHd(() -> {
			Voxels.Mesh m = v.bake(px, py, pz);
			float[] out = new float[m.vertices * 6];
			for (int i = 0; i < m.vertices; i++) {
				out[i * 6] = m.pos[i * 3];
				out[i * 6 + 1] = m.pos[i * 3 + 1];
				out[i * 6 + 2] = m.pos[i * 3 + 2];
				out[i * 6 + 3] = m.rgb[i * 3];
				out[i * 6 + 4] = m.rgb[i * 3 + 1];
				out[i * 6 + 5] = m.rgb[i * 3 + 2];
			}
			return out;
		});
	}

	private static float[] buildHd(float cell, float minX, float minY, float minZ, float maxX, float maxY, float maxZ,
								   Sdf sdf, Sdf.Paint paint, float px, float py, float pz, float aoStrength) {
		// Не даём сетке разрастись: при слишком большом числе ячеек клетка укрупняется
		float c = cell;
		long cells;
		do {
			long nx = Math.max(1, (long) Math.ceil((maxX - minX) / c));
			long ny = Math.max(1, (long) Math.ceil((maxY - minY) / c));
			long nz = Math.max(1, (long) Math.ceil((maxZ - minZ) / c));
			cells = nx * ny * nz;
			if (cells > 3_500_000L) c *= 1.12f;
		} while (cells > 3_500_000L);
		final float v = c;
		final int nx = Math.max(1, (int) Math.ceil((maxX - minX) / v));
		final int ny = Math.max(1, (int) Math.ceil((maxY - minY) / v));
		final int nz = Math.max(1, (int) Math.ceil((maxZ - minZ) / v));
		final boolean[] solid = new boolean[nx * ny * nz];
		final int[] color = new int[nx * ny * nz];
		for (int k = 0; k < nz; k++) {
			float z = minZ + (k + 0.5f) * v;
			for (int j = 0; j < ny; j++) {
				float y = minY + (j + 0.5f) * v;
				for (int i = 0; i < nx; i++) {
					float x = minX + (i + 0.5f) * v;
					if (sdf.d(x, y, z) < 0.0f) {
						int idx = (k * ny + j) * nx + i;
						solid[idx] = true;
						// Чёткая мелкая фактура: резкое зерно на ячейку и средние пятна, а не размытый шум.
						// Цвет берётся по сетке текселей, поэтому края узора остаются чёткими.
						float qx = (float) Math.floor(x * TEXEL) / TEXEL + 0.5f / TEXEL;
						float qy = (float) Math.floor(y * TEXEL) / TEXEL + 0.5f / TEXEL;
						float qz = (float) Math.floor(z * TEXEL) / TEXEL + 0.5f / TEXEL;
						float fine = Voxels.grain(x, y, z, 1.0f / TEXEL);
						float patch = Voxels.grain(x, y, z, 4.0f / TEXEL);
						float grain = 0.94f + 0.08f * fine + 0.05f * patch;
						color[idx] = Voxels.lum(paint.rgb(qx, qy, qz), grain);
					}
				}
			}
		}
		SmoothMesher.Result r = SmoothMesher.build(new SmoothMesher.Grid() {
			@Override
			public boolean solid(int i, int j, int k) {
				return i >= 0 && j >= 0 && k >= 0 && i < nx && j < ny && k < nz && solid[(k * ny + j) * nx + i];
			}

			@Override
			public int color(int i, int j, int k) {
				return color[(k * ny + j) * nx + i] & 0xFFFFFF;
			}
		}, nx, ny, nz, v, minX, minY, minZ, px, py, pz, aoStrength);
		return fromSmooth(r);
	}

	/** Часть из готовой блочной сетки Voxels (так же собраны питомцы). */
	public static VoxelPart fromMesh(Voxels.Mesh m) {
		int quads = m.vertices / 4;
		float[] out = new float[m.vertices * 6];
		for (int i = 0; i < m.vertices; i++) {
			out[i * 6] = m.pos[i * 3];
			out[i * 6 + 1] = m.pos[i * 3 + 1];
			out[i * 6 + 2] = m.pos[i * 3 + 2];
			out[i * 6 + 3] = m.rgb[i * 3];
			out[i * 6 + 4] = m.rgb[i * 3 + 1];
			out[i * 6 + 5] = m.rgb[i * 3 + 2];
		}
		return new VoxelPart(out, quads);
	}

	/** Вершины для проверки/превью: по 6 чисел (x, y, z, r, g, b) на вершину. */
	public float[] rawData() {
		return data;
	}

	public int quadCount() {
		return quads;
	}

	/**
	 * Собирает часть. Координаты формы и раскраски задаются в общей системе модели,
	 * pivot (px, py, pz) становится началом координат самой части (вокруг него она будет поворачиваться).
	 * Область min..max должна охватывать всю форму.
	 */
	public static VoxelPart build(float v, float minX, float minY, float minZ, float maxX, float maxY, float maxZ,
								  Sdf sdf, Sdf.Paint paint, float px, float py, float pz) {
		return build(v, minX, minY, minZ, maxX, maxY, maxZ, sdf, paint, px, py, pz, 1.0f);
	}

	public static VoxelPart build(float v0, float minX, float minY, float minZ, float maxX, float maxY, float maxZ,
								  Sdf sdf, Sdf.Paint paint, float px, float py, float pz, float aoStrength) {
		// Блочная сетка (воксельный арт): клетка чуть крупнее исходной, чтобы кубики читались
		float v = Math.max(v0 * 1.35f, 0.028f);
		VoxelPart p = buildCell(v, minX, minY, minZ, maxX, maxY, maxZ, sdf, paint, px, py, pz, aoStrength);
		float hc = Math.max(0.0135f, v0 * 0.7f);
		return p.withHd(() -> buildHd(hc, minX, minY, minZ, maxX, maxY, maxZ, sdf, paint, px, py, pz, aoStrength));
	}

	/** То же, но размер клетки задаётся точно (для мелкой детализации, например масок). */
	public static VoxelPart buildCell(float v, float minX, float minY, float minZ, float maxX, float maxY, float maxZ,
									  Sdf sdf, Sdf.Paint paint, float px, float py, float pz, float aoStrength) {
		int nx = Math.max(1, (int) Math.ceil((maxX - minX) / v));
		int ny = Math.max(1, (int) Math.ceil((maxY - minY) / v));
		int nz = Math.max(1, (int) Math.ceil((maxZ - minZ) / v));

		boolean[] solid = new boolean[nx * ny * nz];
		int[] color = new int[nx * ny * nz];
		for (int i = 0; i < nx; i++) {
			float x = minX + (i + 0.5f) * v;
			for (int j = 0; j < ny; j++) {
				float y = minY + (j + 0.5f) * v;
				for (int k = 0; k < nz; k++) {
					float z = minZ + (k + 0.5f) * v;
					if (sdf.d(x, y, z) < 0.0f) {
						int idx = (i * ny + j) * nz + k;
						solid[idx] = true;
						// Лёгкая «зернистость» каждого кубика, как пиксельная текстура
						int h = (i * 73856093) ^ (j * 19349663) ^ (k * 83492791);
						float grain = 0.94f + 0.12f * (((h >> 8) & 0xFF) / 255.0f);
						color[idx] = Voxels.lum(paint.rgb(x, y, z), grain);
					}
				}
			}
		}

		float[] out = new float[4096];
		int count = 0;
		for (int i = 0; i < nx; i++) {
			for (int j = 0; j < ny; j++) {
				for (int k = 0; k < nz; k++) {
					int idx = (i * ny + j) * nz + k;
					if (!solid[idx]) continue;
					int c = color[idx];
					float cr = ((c >> 16) & 0xFF) / 255.0f;
					float cg = ((c >> 8) & 0xFF) / 255.0f;
					float cb = (c & 0xFF) / 255.0f;
					for (int f = 0; f < 6; f++) {
						if (is(solid, nx, ny, nz, i + DIR[f][0], j + DIR[f][1], k + DIR[f][2])) continue;
						if ((count + 1) * 24 > out.length) out = java.util.Arrays.copyOf(out, out.length * 2);
						count = emit(out, count, f, i, j, k, v, minX, minY, minZ, px, py, pz, cr, cg, cb, solid, nx, ny, nz, aoStrength);
					}
				}
			}
		}
		VoxelPart part = new VoxelPart(java.util.Arrays.copyOf(out, count * 24), count);
		float hc = Math.max(0.0105f, v * 0.7f);
		return part.withHd(() -> buildHd(hc, minX, minY, minZ, maxX, maxY, maxZ, sdf, paint, px, py, pz, aoStrength));
	}

	private static boolean is(boolean[] solid, int nx, int ny, int nz, int i, int j, int k) {
		if (i < 0 || j < 0 || k < 0 || i >= nx || j >= ny || k >= nz) return false;
		return solid[(i * ny + j) * nz + k];
	}

	/** Вершины граней: для каждой грани четыре угла в обходе, плюс две оси для расчёта затенения углов. */
	private static int emit(float[] out, int count, int face, int i, int j, int k, float v, float minX, float minY, float minZ,
							float px, float py, float pz, float cr, float cg, float cb,
							boolean[] solid, int nx, int ny, int nz, float aoStrength) {
		int[] n = DIR[face];
		// Оси грани (u, w) перпендикулярны нормали
		int[] u;
		int[] w;
		if (n[1] != 0) {
			u = new int[]{1, 0, 0};
			w = new int[]{0, 0, 1};
		} else if (n[0] != 0) {
			u = new int[]{0, 0, 1};
			w = new int[]{0, 1, 0};
		} else {
			u = new int[]{1, 0, 0};
			w = new int[]{0, 1, 0};
		}

		// Центр грани
		float cx = minX + (i + 0.5f + n[0] * 0.5f) * v - px;
		float cy = minY + (j + 0.5f + n[1] * 0.5f) * v - py;
		float cz = minZ + (k + 0.5f + n[2] * 0.5f) * v - pz;
		float h = v * 0.5f;

		int[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
		int base = count * 24;
		for (int c = 0; c < 4; c++) {
			int su = corners[c][0];
			int sw = corners[c][1];

			// Затенение угла по трём соседям перед гранью
			int bi = i + n[0];
			int bj = j + n[1];
			int bk = k + n[2];
			boolean s1 = is(solid, nx, ny, nz, bi + su * u[0], bj + su * u[1], bk + su * u[2]);
			boolean s2 = is(solid, nx, ny, nz, bi + sw * w[0], bj + sw * w[1], bk + sw * w[2]);
			boolean s3 = is(solid, nx, ny, nz, bi + su * u[0] + sw * w[0], bj + su * u[1] + sw * w[1], bk + su * u[2] + sw * w[2]);
			int ao = (s1 && s2) ? 0 : 3 - ((s1 ? 1 : 0) + (s2 ? 1 : 0) + (s3 ? 1 : 0));
			float aoMul = 1.0f - (3 - ao) * 0.14f * aoStrength;

			float shade = SHADE[face] * aoMul;
			out[base] = cx + (u[0] * su + w[0] * sw) * h;
			out[base + 1] = cy + (u[1] * su + w[1] * sw) * h;
			out[base + 2] = cz + (u[2] * su + w[2] * sw) * h;
			out[base + 3] = cr * shade;
			out[base + 4] = cg * shade;
			out[base + 5] = cb * shade;
			base += 6;
		}
		return count + 1;
	}

	/** Рисует часть в текущей позиции стека матриц. light = освещённость, alpha = прозрачность. */
	public void draw(MatrixStack ms, Draw3d d, float light, float alpha) {
		Matrix4f m = ms.peek().getPositionMatrix();
		float[] a = data;
		boolean isHd = false;
		if (CosmeticStyle.hd() && hdSource != null) {
			// Расстояние до части (позиции камерно-относительные): вдали деталей HD не видно, рисуем лёгкую версию
			float dx = m.m30();
			float dy = m.m31();
			float dz = m.m32();
			if (dx * dx + dy * dy + dz * dz < HD_RANGE * HD_RANGE) {
				float[] h = hdData;
				if (h != null) {
					a = h;
					isHd = true;
				} else {
					startHd();
				}
			}
		}
		// Крупные модели лежат в видеопамяти: процессор их больше не пересчитывает каждый кадр
		if (a.length >= GPU_MIN && GpuMesh.usable()) {
			GpuMesh g = isHd ? gpuHd : gpuVoxel;
			if (g == null || g.source != a) {
				g = GpuMesh.create(a);
				if (isHd) gpuHd = g;
				else gpuVoxel = g;
			}
			if (g != null && d.drawMesh(g, m, light, alpha)) return;
		}
		d.quads(m, a, light, alpha);
	}
}
