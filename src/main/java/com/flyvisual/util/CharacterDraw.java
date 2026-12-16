package com.flyvisual.util;

import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Отрисовка 3D-персонажей в трёх стилях.
 * Voxel: блочные кубики, HD: гладкие мелкие клетки (оба рисуются из видеопамяти одним вызовом на часть).
 * Shader: та же гладкая геометрия, но каждый кадр освещается по солнцу или луне, небу, углу к камере (контровой свет,
 * блики), плюс свечение глаз и рун, искры вокруг героя и мягкая тень на земле.
 */
public final class CharacterDraw {
	/** Свет и камера в системе координат модели (для Shader). */
	public static final class Env {
		public float lx = 0.4f;
		public float ly = 0.8f;
		public float lz = 0.45f;
		public float vx;
		public float vy = 0.15f;
		public float vz = 1.0f;
		public float sunR = 1.0f;
		public float sunG = 0.95f;
		public float sunB = 0.85f;
		public float ambR = 0.62f;
		public float ambG = 0.70f;
		public float ambB = 0.88f;
		public float rim = 0.45f;
		public float gloss = 0.22f;
	}

	private static final class PartGpu {
		float[] data;
		GpuMesh mesh;
	}

	private static final CharacterModel[] VOX = new CharacterModel[Characters.COUNT];
	private static final CharacterModel[] HD = new CharacterModel[Characters.COUNT];
	private static final Draw3d SOLID = new Draw3d(false);
	private static final Draw3d ADD = new Draw3d(true, true);
	private static final Draw3d GLASS = new Draw3d(true);
	private static final Matrix4f TMP = new Matrix4f();
	private static final Matrix4f TMPP = new Matrix4f();
	private static final Matrix4f ID = new Matrix4f();
	private static final Vector3f V3 = new Vector3f();

	private CharacterDraw() {
	}

	/** Текущий стиль: 0 Voxel, 1 HD, 2 Shader (по настройке «Стиль косметики» или принудительно для карточек). */
	public static int style() {
		if (CosmeticStyle.shader()) return 2;
		return CosmeticStyle.hd() ? 1 : 0;
	}

	public static CharacterModel model(int id, int style) {
		int i = Math.max(0, Math.min(Characters.COUNT - 1, id));
		CharacterModel[] cache = style >= 1 ? HD : VOX;
		if (cache[i] == null) cache[i] = Characters.build(i, style >= 1);
		return cache[i];
	}

	/** Освобождает собранные модели (например, после смены качества); следующая отрисовка соберёт заново. */
	public static void clear() {
		java.util.Arrays.fill(VOX, null);
		java.util.Arrays.fill(HD, null);
	}

	/**
	 * Рисует персонажа в начале координат текущей матрицы (ноги на земле, перёд в +Z).
	 * scale нужен только для размеров свечений (общий масштаб матрицы).
	 */
	public static void draw(CharacterModel m, int style, MatrixStack ms, float light, Env env, float scale) {
		m.pose();
		m.updateWorld();
		Matrix4f base = ms.peek().getPositionMatrix();
		boolean lit = style >= 2 && env != null;
		if (lit && m.swim < 0.3f && m.air < 0.5f) shadow(base, m);
		for (PetModel.Part p : m.parts) {
			if (p.mesh == null || !p.visible) continue;
			TMPP.set(p.world);
			TMP.set(base).mul(TMPP);
			if (lit && p.glow <= 0.0f) {
				drawLit(m, p, env, light);
			} else {
				drawStatic(m, p, p.glow > 0.0f ? 1.0f : light);
			}
		}
		SOLID.flush();
		if (lit) {
			effects(m, base, scale);
			GLASS.flush();
			ADD.flush();
		}
	}

	private static void drawStatic(CharacterModel m, PetModel.Part p, float light) {
		Voxels.Mesh mesh = p.mesh;
		if (mesh.vertices >= 400 && GpuMesh.usable()) {
			PartGpu g = (PartGpu) m.gpu.get(p);
			if (g == null) {
				g = new PartGpu();
				g.data = new float[mesh.vertices * 6];
				for (int i = 0; i < mesh.vertices; i++) {
					int o = i * 3;
					int d = i * 6;
					g.data[d] = mesh.pos[o];
					g.data[d + 1] = mesh.pos[o + 1];
					g.data[d + 2] = mesh.pos[o + 2];
					g.data[d + 3] = mesh.rgb[o];
					g.data[d + 4] = mesh.rgb[o + 1];
					g.data[d + 5] = mesh.rgb[o + 2];
				}
				g.mesh = GpuMesh.create(g.data);
				m.gpu.put(p, g);
			}
			if (g.mesh != null && SOLID.drawMesh(g.mesh, TMP, light, 1.0f)) return;
		}
		float[] pos = mesh.pos;
		float[] rgb = mesh.rgb;
		for (int i = 0; i < mesh.vertices; i++) {
			int o = i * 3;
			SOLID.vertex(TMP, pos[o], pos[o + 1], pos[o + 2], Math.min(1.0f, rgb[o] * light), Math.min(1.0f, rgb[o + 1] * light),
					Math.min(1.0f, rgb[o + 2] * light), 1.0f);
		}
	}

	/** Освещение по кадру: считается на четырёхугольник, цвет вершин остаётся с запечённой окклюзией. */
	private static void drawLit(CharacterModel m, PetModel.Part p, Env e, float light) {
		Voxels.Mesh mesh = p.mesh;
		float[] w = p.world;
		// Векторы света, камеры и «вверх» в системе части (поворот части ортонормирован)
		float lx = w[0] * e.lx + w[1] * e.ly + w[2] * e.lz;
		float ly = w[4] * e.lx + w[5] * e.ly + w[6] * e.lz;
		float lz = w[8] * e.lx + w[9] * e.ly + w[10] * e.lz;
		float vx = w[0] * e.vx + w[1] * e.vy + w[2] * e.vz;
		float vy = w[4] * e.vx + w[5] * e.vy + w[6] * e.vz;
		float vz = w[8] * e.vx + w[9] * e.vy + w[10] * e.vz;
		float ux = w[1];
		float uy = w[5];
		float uz = w[9];
		float hx = lx + vx;
		float hy = ly + vy;
		float hz = lz + vz;
		float hl = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
		if (hl > 1.0e-5f) {
			hx /= hl;
			hy /= hl;
			hz /= hl;
		}
		float[] nrm = m.normalsOf(mesh);
		float[] pos = mesh.pos;
		float[] rgb = mesh.rgb;
		int quads = mesh.vertices / 4;
		float ar = e.ambR * light;
		float ag = e.ambG * light;
		float ab = e.ambB * light;
		float sr = e.sunR * light;
		float sg = e.sunG * light;
		float sb = e.sunB * light;
		for (int q = 0; q < quads; q++) {
			float nx = nrm[q * 3];
			float ny = nrm[q * 3 + 1];
			float nz = nrm[q * 3 + 2];
			float nv = nx * vx + ny * vy + nz * vz;
			if (nv < 0.0f) {
				nx = -nx;
				ny = -ny;
				nz = -nz;
				nv = -nv;
			}
			float nl = nx * lx + ny * ly + nz * lz;
			float diff = nl > 0.0f ? nl : 0.0f;
			float hemi = 0.5f + 0.5f * (nx * ux + ny * uy + nz * uz);
			float nh = nx * hx + ny * hy + nz * hz;
			float spec = 0.0f;
			if (nh > 0.0f) {
				float s2 = nh * nh;
				float s4 = s2 * s2;
				float s8 = s4 * s4;
				spec = s8 * s8 * s8 * e.gloss;
			}
			float edge = 1.0f - nv;
			float rim = edge * edge * edge * e.rim * (0.35f + 0.65f * hemi);
			float kr = ar * (0.55f + 0.45f * hemi) + sr * diff * 0.72f;
			float kg = ag * (0.55f + 0.45f * hemi) + sg * diff * 0.72f;
			float kb = ab * (0.55f + 0.45f * hemi) + sb * diff * 0.72f;
			float addR = spec * sr + rim * (0.35f * sr + 0.5f * ar);
			float addG = spec * sg + rim * (0.35f * sg + 0.5f * ag);
			float addB = spec * sb + rim * (0.35f * sb + 0.5f * ab);
			for (int v = 0; v < 4; v++) {
				int o = (q * 4 + v) * 3;
				SOLID.vertex(TMP, pos[o], pos[o + 1], pos[o + 2],
						Math.min(1.0f, rgb[o] * kr * 1.25f + addR), Math.min(1.0f, rgb[o + 1] * kg * 1.25f + addG),
						Math.min(1.0f, rgb[o + 2] * kb * 1.25f + addB), 1.0f);
			}
		}
	}

	/** Мягкая круглая тень под ногами. */
	private static void shadow(Matrix4f base, CharacterModel m) {
		float r = 0.62f * Math.max(0.8f, m.fit);
		int seg = 14;
		for (int i = 0; i < seg; i++) {
			double a0 = i * Math.PI * 2.0 / seg;
			double a1 = (i + 1) * Math.PI * 2.0 / seg;
			float c0 = (float) Math.cos(a0) * r;
			float s0 = (float) Math.sin(a0) * r;
			float c1 = (float) Math.cos(a1) * r;
			float s1 = (float) Math.sin(a1) * r;
			GLASS.vertex(base, 0.0f, 0.02f, 0.0f, 0.0f, 0.0f, 0.0f, 0.34f);
			GLASS.vertex(base, 0.0f, 0.02f, 0.0f, 0.0f, 0.0f, 0.0f, 0.34f);
			GLASS.vertex(base, c1, 0.02f, s1, 0.0f, 0.0f, 0.0f, 0.0f);
			GLASS.vertex(base, c0, 0.02f, s0, 0.0f, 0.0f, 0.0f, 0.0f);
		}
	}

	private static float hash(int i, int salt) {
		int h = i * 374761393 + salt * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFF) / 65535.0f;
	}

	/** Свечения глаз и рун и летающие искры: рисуются плоскими светящимися пятнами лицом к камере. */
	private static void effects(CharacterModel m, Matrix4f base, float scale) {
		float t = m.time;
		for (CharacterModel.Halo h : m.halos) {
			if (h.part.mesh == null && h.part.parent == null) continue;
			TMPP.set(h.part.world);
			TMP.set(base).mul(TMPP);
			TMP.transformPosition(h.x, h.y, h.z, V3);
			float pulse = h.speed > 0.0f ? 0.72f + 0.28f * (float) Math.sin(t * h.speed * 2.0f + h.phase) : 1.0f;
			glow(V3.x, V3.y, V3.z, h.r * scale * (0.9f + 0.2f * pulse), h.cr, h.cg, h.cb, 0.55f * pulse);
		}
		for (CharacterModel.Emitter e : m.emitters) {
			TMPP.set(e.part.world);
			TMP.set(base).mul(TMPP);
			for (int i = 0; i < e.count; i++) {
				float ph = (t * 0.3f + i / (float) e.count + hash(i, 7) * 0.4f) % 1.0f;
				float ang = hash(i, 3) * 6.2831855f + t * 0.4f * (hash(i, 11) - 0.5f);
				float rad = e.spread * (0.3f + 0.7f * hash(i, 5));
				float fade = (float) Math.sin(ph * Math.PI);
				TMP.transformPosition(e.x + (float) Math.cos(ang) * rad, e.y + e.rise * ph, e.z + (float) Math.sin(ang) * rad, V3);
				float sz = e.size * scale * (1.1f - 0.5f * ph);
				float cr = ((e.rgb >> 16) & 0xFF) / 255.0f;
				float cg = ((e.rgb >> 8) & 0xFF) / 255.0f;
				float cb = (e.rgb & 0xFF) / 255.0f;
				glow(V3.x, V3.y, V3.z, sz * 1.8f, cr, cg, cb, 0.8f * fade);
			}
		}
	}

	/** Круглое пятно света (веер из секторов, к краю прозрачность падает до нуля). */
	private static void glow(float cx, float cy, float cz, float r, float cr, float cg, float cb, float a) {
		int seg = 10;
		for (int i = 0; i < seg; i++) {
			double a0 = i * Math.PI * 2.0 / seg;
			double a1 = (i + 1) * Math.PI * 2.0 / seg;
			ADD.vertex(ID, cx, cy, cz, cr, cg, cb, a);
			ADD.vertex(ID, cx, cy, cz, cr, cg, cb, a);
			ADD.vertex(ID, cx + (float) Math.cos(a1) * r, cy + (float) Math.sin(a1) * r, cz, cr, cg, cb, 0.0f);
			ADD.vertex(ID, cx + (float) Math.cos(a0) * r, cy + (float) Math.sin(a0) * r, cz, cr, cg, cb, 0.0f);
		}
	}
}
