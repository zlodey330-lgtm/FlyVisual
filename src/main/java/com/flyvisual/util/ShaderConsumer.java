package com.flyvisual.util;

import net.minecraft.client.render.VertexConsumer;

/**
 * Принимает четырёхугольники (как обычный VertexConsumer), разбивает крупные на мелкие ячейки
 * и красит каждую вершину функцией Shader. Так переливание плавно идёт по всей поверхности,
 * а не только между четырьмя углами грани. Если out == null, всё принятое отбрасывается.
 */
public final class ShaderConsumer implements VertexConsumer {
	public interface Shader {
		/** Позиция и нормаль в системе камеры, на выходе: r, g, b, a (0..1). */
		void apply(float x, float y, float z, float nx, float ny, float nz, float[] rgba);
	}

	private static final float CELL = 0.05f;
	private static final int MAX_CELLS = 10;

	private final VertexConsumer out;
	private final Shader shader;
	private final boolean forceUv;
	private final float fu;
	private final float fv;

	private final float[] px = new float[4];
	private final float[] py = new float[4];
	private final float[] pz = new float[4];
	private final float[] tu = new float[4];
	private final float[] tv = new float[4];
	private final float[] nx = new float[4];
	private final float[] ny = new float[4];
	private final float[] nz = new float[4];
	private final int[] ou = new int[4];
	private final int[] ov = new int[4];
	private final float[] rgba = new float[4];
	private int count;

	private float cx, cy, cz, cu, cv, cnx, cny, cnz;
	private int cou, cov;

	public ShaderConsumer(VertexConsumer out, Shader shader, boolean forceUv, float fu, float fv) {
		this.out = out;
		this.shader = shader;
		this.forceUv = forceUv;
		this.fu = fu;
		this.fv = fv;
	}

	@Override
	public VertexConsumer vertex(double x, double y, double z) {
		cx = (float) x;
		cy = (float) y;
		cz = (float) z;
		return this;
	}

	@Override
	public VertexConsumer color(int red, int green, int blue, int alpha) {
		return this;
	}

	@Override
	public VertexConsumer texture(float u, float v) {
		cu = u;
		cv = v;
		return this;
	}

	@Override
	public VertexConsumer overlay(int u, int v) {
		cou = u;
		cov = v;
		return this;
	}

	@Override
	public VertexConsumer light(int u, int v) {
		return this;
	}

	@Override
	public VertexConsumer normal(float x, float y, float z) {
		cnx = x;
		cny = y;
		cnz = z;
		return this;
	}

	@Override
	public void next() {
		if (out == null) return;
		int i = count;
		px[i] = cx;
		py[i] = cy;
		pz[i] = cz;
		tu[i] = cu;
		tv[i] = cv;
		nx[i] = cnx;
		ny[i] = cny;
		nz[i] = cnz;
		ou[i] = cou;
		ov[i] = cov;
		count++;
		if (count == 4) {
			count = 0;
			emit();
		}
	}

	@Override
	public void fixedColor(int red, int green, int blue, int alpha) {
	}

	@Override
	public void unfixColor() {
	}

	private static int cells(float len) {
		int n = (int) Math.ceil(len / CELL);
		return n < 1 ? 1 : Math.min(n, MAX_CELLS);
	}

	private static float dist(float ax, float ay, float az, float bx, float by, float bz) {
		float dx = ax - bx;
		float dy = ay - by;
		float dz = az - bz;
		return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private void emit() {
		int su = cells(dist(px[0], py[0], pz[0], px[1], py[1], pz[1]));
		int sv = cells(dist(px[0], py[0], pz[0], px[3], py[3], pz[3]));
		for (int j = 0; j < sv; j++) {
			float t0 = (float) j / sv;
			float t1 = (float) (j + 1) / sv;
			for (int i = 0; i < su; i++) {
				float s0 = (float) i / su;
				float s1 = (float) (i + 1) / su;
				put(s0, t0);
				put(s1, t0);
				put(s1, t1);
				put(s0, t1);
			}
		}
	}

	private static float bil(float[] a, float s, float t) {
		float lo = a[0] + (a[1] - a[0]) * s;
		float hi = a[3] + (a[2] - a[3]) * s;
		return lo + (hi - lo) * t;
	}

	private void put(float s, float t) {
		float x = bil(px, s, t);
		float y = bil(py, s, t);
		float z = bil(pz, s, t);
		float nnx = bil(nx, s, t);
		float nny = bil(ny, s, t);
		float nnz = bil(nz, s, t);
		shader.apply(x, y, z, nnx, nny, nnz, rgba);
		float u = forceUv ? fu : bil(tu, s, t);
		float v = forceUv ? fv : bil(tv, s, t);
		out.vertex(x, y, z)
				.color(to255(rgba[0]), to255(rgba[1]), to255(rgba[2]), to255(rgba[3]))
				.texture(u, v)
				.overlay(ou[0], ov[0])
				.light(240, 240)
				.normal(nnx, nny, nnz)
				.next();
	}

	private static int to255(float v) {
		int i = Math.round(v * 255.0f);
		return i < 0 ? 0 : Math.min(i, 255);
	}
}
