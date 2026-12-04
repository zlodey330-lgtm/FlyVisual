package com.flyvisual.module.impl;

import com.flyvisual.util.Draw3d;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Собственные погодные эффекты FlyVisual. Все частицы рисуются спрайтами из программного атласа
 * (см. WeatherSprites): снежинки разных форм, листья пяти-восьми видов, лепестки, капли, лужи с кругами,
 * лучи солнца, светлячки. Считается и рисуется только на клиенте и не зависит от шейдеров.
 */
final class WeatherFx {
	static final int SNOW = 0;
	static final int LEAF = 1;
	static final int PETAL = 2;
	static final int RAIN = 3;
	static final int MOTE = 4;
	static final int RING = 5;
	static final int SEED = 6;
	static final int FIREFLY = 7;
	static final int DROP = 8;
	static final int GLINT = 9;
	static final int MAX = 6500;

	static final int[][] AUTUMN_PALETTES = {
			{0xE3B72F, 0xD9822B, 0xC5502A, 0xA83232, 0xB59B3A},
			{0xE8C43A, 0xD9B22A, 0xEED15A},
			{0xD9822B, 0xE08A30, 0xC96F1E},
			{0xB5382A, 0xA83232, 0xC9442E}
	};
	static final int[][] SPRING_PALETTES = {
			{0xF6B6D0, 0xF2A0C0, 0xFAD0E0},
			{0xFFFFFF, 0xFDF2F8, 0xF4F4F4},
			{0xF7C0D6, 0xFBE7EF, 0xA6D96F, 0xFFFFFF}
	};

	/** Настройки на этот тик: заполняет WeatherModule. Количества уже умножены на вес сезона. */
	static final class Cfg {
		float density = 1.0f;
		int cap = 3500;
		float windX;
		float windZ;
		float soundVol = 1.0f;
		// веса сезонов (плавно меняются при смене сезона)
		float wSnow;
		float wLeaf;
		float wPetal;
		float wSummer;
		float wRain;
		// количества
		float snow;
		float leaves;
		float petals;
		float motes;
		float rain;
		// зима
		float snowSpeed = 1.0f;
		float snowSize = 1.0f;
		float snowRange = 32.0f;
		float snowInt = 1.0f;
		boolean sparkle = true;
		float blizzard;
		float groundSnow;
		// осень
		float leafSpeed = 1.0f;
		float leafSize = 1.0f;
		float leafSpin = 1.0f;
		float leafRange = 32.0f;
		float leafInt = 1.0f;
		boolean leafLitter = true;
		boolean leafSwirls = true;
		int leafPalette;
		// весна
		float petalSpeed = 1.0f;
		float petalSize = 1.0f;
		float petalSpin = 1.0f;
		float petalRange = 32.0f;
		float petalInt = 1.0f;
		boolean pollen = true;
		int petalPalette;
		// лето
		float moteSize = 1.0f;
		float summerSpeed = 1.0f;
		float summerRange = 32.0f;
		float summerInt = 1.0f;
		boolean rays = true;
		float rayStrength = 1.0f;
		boolean seeds = true;
		boolean fireflies = true;
		// дождь
		float rainSpeed = 1.0f;
		float rainSize = 1.0f;
		float rainRange = 32.0f;
		float rainInt = 1.0f;
		float rainSlant = 1.0f;
		float wetness;
		float puddleSize = 1.0f;
		boolean splashes = true;
		boolean puddles = true;
		boolean stepSplash = true;
		boolean reflections = true;
		// земля
		float groundRange = 20.0f;
		boolean ground = true;
	}

	private static final class P {
		boolean alive;
		boolean resting;
		int kind;
		int sprite;
		int group;
		int rgb;
		int age;
		int life;
		int cx;
		int cz;
		float x;
		float y;
		float z;
		float px;
		float py;
		float pz;
		float vx;
		float vy;
		float vz;
		float size;
		float rot;
		float rotV;
		float tumble;
		float tumbleV;
		float roll;
		float rollV;
		float fall;
		float seed;
		float floor;
		float amp;
	}

	private static final class Vortex {
		float x;
		float z;
		float radius;
		float strength;
		int age;
		int life;
	}

	private static final class Puddle {
		float x;
		float z;
		float y;
		float rx;
		float rz;
		float rot;
		int variant;
		float thresh;
		float grow;
		boolean valid;
		float light = 1.0f;
		float acc;
	}

	private static final int RAYS = 8;

	private final P[] pool = new P[MAX];
	private final List<Vortex> vortices = new ArrayList<>();
	private final HashMap<Long, Puddle> puddleMap = new HashMap<>();
	private final Random rnd = new Random();
	private final TexBatch batch = new TexBatch();
	private int alive;
	private int cursor;
	private long tick;
	private float accSnow;
	private float accLeaf;
	private float accPetal;
	private float accRain;
	private float accMote;
	private float accPollen;
	private float accSeed;
	private float accFly;
	private float accGlint;
	private float accAir;
	private boolean wasOnGround = true;
	private float airFall;
	private float airVel;
	private int stepTimer;
	private float dayK = 1.0f;
	private float sunK;
	private float sunDx;
	private float sunDy = 1.0f;
	private float sunDz;
	private float sunSkyAngle;
	private float nightK;

	// лучи солнца
	private final float[] rayX = new float[RAYS];
	private final float[] rayZ = new float[RAYS];
	private final float[] rayY = new float[RAYS];
	private final float[] rayW = new float[RAYS];
	private final float[] rayL = new float[RAYS];
	private final int[] rayAge = new int[RAYS];
	private final int[] rayLife = new int[RAYS];

	// атлас
	private Identifier atlasId;
	private NativeImageBackedTexture atlasTex;

	// Кэш поверхности вокруг игрока
	private int gOx;
	private int gOz;
	private int gSize;
	private float[] gY = new float[0];
	private byte[] gType = new byte[0];
	private byte[] gLight = new byte[0];
	private long gBuilt = -1000L;
	private int gPx = Integer.MIN_VALUE;
	private int gPz = Integer.MIN_VALUE;
	private int puddleSeed = 1;
	private float puddleCfgSize = -1.0f;
	private boolean wasWet;

	// Векторы камеры для billboard-частиц
	private float rx;
	private float ry;
	private float rz;
	private float ux;
	private float uy;
	private float uz;

	private static final float TWO_PI = 6.2831853f;

	WeatherFx() {
		for (int i = 0; i < MAX; i++) {
			pool[i] = new P();
		}
	}

	void clear() {
		for (int i = 0; i < MAX; i++) {
			pool[i].alive = false;
		}
		alive = 0;
		vortices.clear();
		puddleMap.clear();
		gSize = 0;
		gPx = Integer.MIN_VALUE;
		accSnow = accLeaf = accPetal = accRain = accMote = accPollen = accSeed = accFly = accGlint = accAir = 0.0f;
		for (int i = 0; i < RAYS; i++) {
			rayLife[i] = 0;
		}
	}

	/** Освобождает текстуру атласа (при выключении погоды). */
	void release() {
		clear();
		if (atlasId != null) {
			try {
				MinecraftClient.getInstance().getTextureManager().destroyTexture(atlasId);
			} catch (Throwable ignored) {
			}
			atlasId = null;
			atlasTex = null;
		}
	}

	// ---------- вспомогательные функции ----------

	static float hash(int x, int z) {
		int h = x * 374761393 + z * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFFFF) / 16777216.0f;
	}

	static float hash3(int x, int y, int z) {
		int h = x * 374761393 + y * 1103515245 + z * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFFFF) / 16777216.0f;
	}

	private static float clamp01(float v) {
		return v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);
	}

	private static float sstep(float a, float b, float v) {
		float t = clamp01((v - a) / (b - a));
		return t * t * (3.0f - 2.0f * t);
	}

	private P alloc() {
		for (int k = 0; k < MAX; k++) {
			cursor++;
			if (cursor >= MAX) cursor = 0;
			P p = pool[cursor];
			if (!p.alive) {
				p.alive = true;
				p.resting = false;
				p.age = 0;
				p.vx = 0.0f;
				p.vy = 0.0f;
				p.vz = 0.0f;
				p.rot = 0.0f;
				p.rotV = 0.0f;
				p.tumble = 0.0f;
				p.tumbleV = 0.0f;
				p.roll = 0.0f;
				p.rollV = 0.0f;
				p.group = 0;
				p.sprite = 0;
				p.amp = 1.0f;
				p.cx = Integer.MIN_VALUE;
				p.cz = Integer.MIN_VALUE;
				p.seed = rnd.nextFloat() * TWO_PI;
				alive++;
				return p;
			}
		}
		return null;
	}

	private void kill(P p) {
		if (p.alive) {
			p.alive = false;
			alive--;
		}
	}

	private static boolean loaded(ClientWorld w, int bx, int bz) {
		return w.getChunkManager().isChunkLoaded(bx >> 4, bz >> 4);
	}

	/** Высота, на которую падает осадок. NaN, если чанк не загружен. */
	private static float heightFloor(ClientWorld w, float x, float z) {
		int bx = (int) Math.floor(x);
		int bz = (int) Math.floor(z);
		if (!loaded(w, bx, bz)) return Float.NaN;
		return w.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
	}

	/** Земля под точкой, листва пропускается (для опадающих листьев). */
	private static float groundBelow(ClientWorld w, int bx, int y, int bz) {
		if (!loaded(w, bx, bz)) return Float.NaN;
		BlockPos.Mutable mp = new BlockPos.Mutable();
		int bottom = w.getBottomY();
		for (int yy = y; yy > bottom && yy > y - 90; yy--) {
			mp.set(bx, yy, bz);
			BlockState s = w.getBlockState(mp);
			if (s.isAir() || s.isIn(BlockTags.LEAVES)) continue;
			if (!s.getFluidState().isEmpty()) return yy + 0.9f;
			if (!s.getCollisionShape(w, mp).isEmpty()) return yy + 1.0f;
		}
		return Float.NaN;
	}

	private int pickColor(int kind, Cfg c) {
		if (kind == LEAF) {
			int[] pal = AUTUMN_PALETTES[Math.max(0, Math.min(AUTUMN_PALETTES.length - 1, c.leafPalette))];
			return pal[rnd.nextInt(pal.length)];
		}
		int[] pal = SPRING_PALETTES[Math.max(0, Math.min(SPRING_PALETTES.length - 1, c.petalPalette))];
		return pal[rnd.nextInt(pal.length)];
	}

	private static float rangeOf(P p, Cfg c) {
		switch (p.kind) {
			case SNOW:
			case GLINT:
				return c.snowRange;
			case LEAF:
				return c.leafRange;
			case PETAL:
				return p.group == 1 ? c.petalRange : c.petalRange;
			case RAIN:
				return c.rainRange;
			case MOTE:
				return p.group == 1 ? c.petalRange : c.summerRange;
			case SEED:
			case FIREFLY:
				return c.summerRange;
			default:
				return 40.0f;
		}
	}

	private static float fadeOf(P p, Cfg c) {
		float w;
		switch (p.kind) {
			case SNOW:
			case GLINT:
				w = c.wSnow;
				break;
			case LEAF:
				w = c.wLeaf;
				break;
			case PETAL:
				w = c.wPetal;
				break;
			case RAIN:
				w = c.wRain;
				break;
			case MOTE:
				w = p.group == 1 ? c.wPetal : c.wSummer;
				break;
			case SEED:
			case FIREFLY:
				w = c.wSummer;
				break;
			default:
				return 1.0f;
		}
		return clamp01(w * 1.8f);
	}

	// ---------- тик ----------

	void tick(MinecraftClient mc, Cfg c) {
		ClientWorld w = mc.world;
		ClientPlayerEntity pl = mc.player;
		if (w == null || pl == null) {
			clear();
			return;
		}
		tick++;
		float plx = (float) pl.getX();
		float ply = (float) pl.getY();
		float plz = (float) pl.getZ();

		updateLight(w);

		// 1. движение частиц
		for (int i = 0; i < MAX; i++) {
			P p = pool[i];
			if (p.alive) step(w, p, c, plx, plz);
		}
		for (int i = vortices.size() - 1; i >= 0; i--) {
			Vortex v = vortices.get(i);
			v.age++;
			if (v.age >= v.life) vortices.remove(i);
		}

		// 2. появление новых частиц
		float dens = c.density;
		accSnow += c.snow * dens * area(c.snowRange) * 11.3f;
		accRain += c.rain * dens * area(c.rainRange) * 150.0f;
		accLeaf += c.leaves * dens * area(c.leafRange) * 30.0f;
		accPetal += c.petals * dens * area(c.petalRange) * 28.0f;
		accMote += c.motes * dens * area(c.summerRange) * 0.9f;
		accPollen += c.pollen ? c.wPetal * c.petalInt * dens * area(c.petalRange) * 0.5f : 0.0f;
		accSeed += c.seeds ? c.wSummer * c.summerInt * dens * area(c.summerRange) * 0.035f * sunK : 0.0f;
		accFly += c.fireflies ? c.wSummer * nightK * dens * area(c.summerRange) * 0.07f : 0.0f;
		accGlint += c.sparkle ? c.wSnow * c.snowInt * dens * area(c.snowRange) * 0.35f : 0.0f;
		accAir += c.sparkle ? c.wSnow * c.snowInt * dens * area(c.snowRange) * 0.18f : 0.0f;
		int nSnow = Math.min(500, (int) accSnow);
		accSnow -= nSnow;
		int nRain = Math.min(700, (int) accRain);
		accRain -= nRain;
		int nLeaf = Math.min(200, (int) accLeaf);
		accLeaf -= nLeaf;
		int nPetal = Math.min(200, (int) accPetal);
		accPetal -= nPetal;
		int nMote = Math.min(20, (int) accMote);
		accMote -= nMote;
		int nPollen = Math.min(12, (int) accPollen);
		accPollen -= nPollen;
		int nSeed = Math.min(4, (int) accSeed);
		accSeed -= nSeed;
		int nFly = Math.min(4, (int) accFly);
		accFly -= nFly;
		int nGlint = Math.min(10, (int) accGlint);
		accGlint -= nGlint;
		int nAir = Math.min(6, (int) accAir);
		accAir -= nAir;
		if (c.snow <= 0.001f) accSnow = 0.0f;
		if (c.rain <= 0.001f) accRain = 0.0f;
		if (c.leaves <= 0.001f) accLeaf = 0.0f;
		if (c.petals <= 0.001f) accPetal = 0.0f;
		if (c.motes <= 0.001f) accMote = 0.0f;
		if (c.wPetal <= 0.001f) accPollen = 0.0f;
		if (c.wSummer <= 0.001f) accSeed = accFly = 0.0f;
		if (c.wSnow <= 0.001f) accGlint = accAir = 0.0f;

		if (nSnow > 0) spawnPrecip(w, c, SNOW, nSnow, plx, ply, plz);
		if (nRain > 0) spawnPrecip(w, c, RAIN, nRain, plx, ply, plz);
		if (nLeaf > 0) spawnFoliage(w, c, LEAF, nLeaf, plx, ply, plz);
		if (nPetal > 0) spawnFoliage(w, c, PETAL, nPetal, plx, ply, plz);
		if (nMote > 0 && w.isDay()) spawnMotes(w, c, nMote, 0, plx, ply, plz);
		if (nPollen > 0) spawnMotes(w, c, nPollen, 1, plx, ply, plz);
		if (nSeed > 0) spawnSeeds(w, c, nSeed, plx, ply, plz);
		if (nFly > 0) spawnFireflies(w, c, nFly, plx, ply, plz);
		if (nGlint > 0) spawnGlints(c, nGlint, false, plx, ply, plz);
		if (nAir > 0) spawnGlints(c, nAir, true, plx, ply, plz);

		// 3. поверхность вокруг игрока и лужи
		boolean needGround = c.ground && (c.groundSnow > 0.01f || c.wetness > 0.02f || puddleMap.size() > 0
				|| c.sparkle && c.wSnow > 0.05f);
		if (needGround) {
			int pbx = (int) Math.floor(plx);
			int pbz = (int) Math.floor(plz);
			int dx = pbx - gPx;
			int dz = pbz - gPz;
			if (gSize == 0 || tick - gBuilt >= 15 || dx * dx + dz * dz >= 16) {
				rebuildGround(w, c, pbx, pbz);
				gBuilt = tick;
				gPx = pbx;
				gPz = pbz;
				refreshPuddles(c, pbx, pbz);
			}
		}
		updatePuddles(c, plx, plz);

		// 4. лучи, звуки, всплески
		updateRays(w, c, plx, ply, plz);
		if (c.rain > 0.03f) soundTick(w, pl, c);
		playerSplashes(w, pl, c);
	}

	private static float area(float range) {
		float k = range / 32.0f;
		return k * k;
	}

	private void updateLight(ClientWorld w) {
		float sb = w.getSkyBrightness(1.0f);
		float day = clamp01((sb - 0.2f) / 0.8f);
		dayK = 0.34f + 0.66f * day;
		float a = w.getSkyAngle(1.0f) * TWO_PI;
		sunSkyAngle = a;
		float sx = -(float) Math.sin(a);
		float sy = (float) Math.cos(a);
		sunK = clamp01((sy - 0.08f) * 3.0f) * (1.0f - clamp01(w.getRainGradient(1.0f) * 1.4f));
		float dy = Math.max(sy, 0.5f);
		float l = (float) Math.sqrt(sx * sx + dy * dy);
		sunDx = sx / l;
		sunDy = dy / l;
		sunDz = 0.0f;
		nightK = clamp01(1.0f - day * 1.6f);
	}

	private void step(ClientWorld w, P p, Cfg c, float plx, float plz) {
		p.px = p.x;
		p.py = p.y;
		p.pz = p.z;
		p.age++;
		if (p.age >= p.life) {
			kill(p);
			return;
		}
		if (p.kind == RING || p.kind == GLINT) return;
		float dx = p.x - plx;
		float dz = p.z - plz;
		float lim = rangeOf(p, c) * 1.3f + 4.0f;
		if (dx * dx + dz * dz > lim * lim) {
			kill(p);
			return;
		}
		if (p.resting) return;

		float gust = 1.0f + 0.45f * (float) Math.sin(p.x * 0.11f + p.z * 0.07f + tick * 0.045f + p.seed);
		float wx = c.windX * gust;
		float wz = c.windZ * gust;

		switch (p.kind) {
			case SNOW -> {
				p.vx += (wx * 1.1f - p.vx) * 0.06f + (float) Math.sin(p.age * 0.09f + p.seed) * 0.0025f;
				p.vz += (wz * 1.1f - p.vz) * 0.06f + (float) Math.cos(p.age * 0.08f + p.seed * 1.3f) * 0.0025f;
				p.vy = -p.fall * (1.0f + c.blizzard * 0.25f);
				p.rot += p.rotV;
				p.tumble += p.tumbleV;
			}
			case LEAF, PETAL -> {
				float spin = p.kind == LEAF ? c.leafSpin : c.petalSpin;
				float swing = (float) Math.sin(p.tumble);
				float tilt = 1.0f * swing;
				float flat = (float) Math.cos(tilt);
				float glide = (p.kind == LEAF ? 0.0048f : 0.0042f) * spin;
				p.vx += (wx * 1.4f - p.vx) * 0.05f + (float) Math.cos(p.rot) * swing * glide;
				p.vz += (wz * 1.4f - p.vz) * 0.05f + (float) Math.sin(p.rot) * swing * glide;
				p.vy = -p.fall * (0.45f + 0.55f * flat * flat) + 0.0035f * (float) Math.cos(p.tumble * 2.0f);
				p.tumble += p.tumbleV * (0.6f + 0.4f * spin);
				p.rot += p.rotV * spin * (1.0f + 0.5f * (float) Math.cos(p.tumble));
				p.roll += p.rollV * spin;
				applyVortices(p);
			}
			case RAIN -> {
				p.vx = wx * 0.6f * c.rainSlant;
				p.vz = wz * 0.6f * c.rainSlant;
				p.vy = -p.fall;
			}
			case MOTE -> {
				float sp = c.summerSpeed;
				p.vx = (p.vx + (rnd.nextFloat() - 0.5f) * 0.0025f * sp + wx * 0.01f) * 0.96f;
				p.vz = (p.vz + (rnd.nextFloat() - 0.5f) * 0.0025f * sp + wz * 0.01f) * 0.96f;
				p.vy = (float) Math.sin(p.age * 0.04f + p.seed) * 0.004f * sp + 0.0015f;
			}
			case SEED -> {
				p.vx += (wx * 1.0f - p.vx) * 0.03f + (float) Math.sin(p.age * 0.05f + p.seed) * 0.0012f;
				p.vz += (wz * 1.0f - p.vz) * 0.03f + (float) Math.cos(p.age * 0.045f + p.seed) * 0.0012f;
				p.vy = (float) Math.sin(p.age * 0.03f + p.seed) * 0.005f * c.summerSpeed - 0.004f;
				p.rot = 0.5f * (float) Math.sin(p.age * 0.04f + p.seed);
			}
			case FIREFLY -> {
				p.vx = (p.vx + (rnd.nextFloat() - 0.5f) * 0.006f) * 0.94f;
				p.vz = (p.vz + (rnd.nextFloat() - 0.5f) * 0.006f) * 0.94f;
				float target = p.floor + 1.2f + 0.9f * (float) Math.sin(p.age * 0.02f + p.seed);
				p.vy = (p.vy + (target - p.y) * 0.0025f + (rnd.nextFloat() - 0.5f) * 0.004f) * 0.92f;
			}
			case DROP -> {
				p.vy -= 0.045f;
				p.vx *= 0.985f;
				p.vz *= 0.985f;
			}
			default -> {
			}
		}

		p.x += p.vx;
		p.y += p.vy;
		p.z += p.vz;
		if (p.kind == MOTE || p.kind == FIREFLY) return;

		if (p.kind == DROP) {
			if (p.y <= p.floor) kill(p);
			return;
		}

		boolean foliage = p.kind == LEAF || p.kind == PETAL || p.kind == SEED;
		int bx = (int) Math.floor(p.x);
		int bz = (int) Math.floor(p.z);
		if (foliage) {
			// пересчитываем землю, только когда частица перешла в другую колонку или раз в 10 тиков
			if (bx != p.cx || bz != p.cz || (p.age + (int) (p.seed * 3.0f)) % 10 == 0) {
				float f = groundBelow(w, bx, (int) Math.floor(p.y), bz);
				if (Float.isNaN(f)) {
					kill(p);
					return;
				}
				p.floor = f;
				p.cx = bx;
				p.cz = bz;
			}
		} else if ((p.age + (int) (p.seed * 3.0f)) % 5 == 0) {
			float f = heightFloor(w, p.x, p.z);
			if (Float.isNaN(f)) {
				kill(p);
				return;
			}
			p.floor = f;
		}
		if (p.y <= p.floor) land(w, p, c, plx, plz);
	}

	private void applyVortices(P p) {
		for (int i = 0; i < vortices.size(); i++) {
			Vortex v = vortices.get(i);
			float dx = p.x - v.x;
			float dz = p.z - v.z;
			float d2 = dx * dx + dz * dz;
			if (d2 >= v.radius * v.radius) continue;
			float d = (float) Math.sqrt(d2) + 0.001f;
			float fade = Math.min(1.0f, Math.min(v.age / 30.0f, (v.life - v.age) / 30.0f));
			float f = (1.0f - d / v.radius) * fade * v.strength;
			p.vx += (-dz / d) * f - (dx / d) * f * 0.12f;
			p.vz += (dx / d) * f - (dz / d) * f * 0.12f;
			p.vy += f * 1.6f;
		}
	}

	private void land(ClientWorld w, P p, Cfg c, float plx, float plz) {
		switch (p.kind) {
			case RAIN -> {
				// ряби от капель рисуются в лужах и на воде; случайных брызг на сухой земле нет
				float dx = p.x - plx;
				float dz = p.z - plz;
				float d2 = dx * dx + dz * dz;
				if (d2 < 20.0f * 20.0f) {
					int bx = (int) Math.floor(p.x);
					int bz = (int) Math.floor(p.z);
					int type = typeAt(bx, bz);
					if (type == 4 && c.splashes && c.ground && rnd.nextFloat() < 0.12f) {
						spawnRing(p.x, p.floor + 0.02f, p.z, 0.2f + rnd.nextFloat() * 0.18f, 14 + rnd.nextInt(8), 0.7f);
					}
					if (c.soundVol > 0.01f && rnd.nextFloat() < 0.012f) {
						float vol = c.soundVol * Math.min(1.0f, c.rain);
						float pitch;
						float loud = 0.07f;
						switch (type) {
							case 4 -> pitch = 1.15f;
							case 3 -> {
								pitch = 0.7f;
								loud = 0.05f;
							}
							case 2 -> pitch = 1.4f;
							case 1 -> pitch = 1.0f;
							default -> pitch = 0.9f;
						}
						pitch += (rnd.nextFloat() - 0.5f) * 0.15f;
						w.playSound(p.x, p.floor, p.z, SoundEvents.WEATHER_RAIN, SoundCategory.WEATHER, loud * vol, pitch, false);
					}
				}
				kill(p);
			}
			case LEAF, PETAL -> {
				boolean litter = p.kind == PETAL || (p.kind == LEAF && c.leafLitter);
				if (!litter) {
					kill(p);
					return;
				}
				p.y = p.floor + 0.02f;
				p.vx = 0.0f;
				p.vy = 0.0f;
				p.vz = 0.0f;
				p.resting = true;
				p.life = p.age + 60 + rnd.nextInt(110);
			}
			default -> kill(p);
		}
	}

	private void spawnRing(float x, float y, float z, float size, int life, float alpha) {
		P p = alloc();
		if (p == null) return;
		p.kind = RING;
		p.x = x;
		p.y = y;
		p.z = z;
		p.px = x;
		p.py = y;
		p.pz = z;
		p.life = life;
		p.size = size;
		p.amp = alpha;
	}

	private void spawnDrop(float x, float y, float z, float vx, float vy, float vz, float floor, float size) {
		P p = alloc();
		if (p == null) return;
		p.kind = DROP;
		p.x = x;
		p.y = y;
		p.z = z;
		p.px = x;
		p.py = y;
		p.pz = z;
		p.vx = vx;
		p.vy = vy;
		p.vz = vz;
		p.floor = floor;
		p.size = size;
		p.life = 40;
	}

	private void spawnPrecip(ClientWorld w, Cfg c, int kind, int n, float plx, float ply, float plz) {
		float range = kind == RAIN ? c.rainRange : c.snowRange;
		for (int i = 0; i < n; i++) {
			if (alive >= c.cap) return;
			float ang = rnd.nextFloat() * TWO_PI;
			float r = range * (float) Math.sqrt(rnd.nextFloat());
			float x = plx + (float) Math.cos(ang) * r;
			float z = plz + (float) Math.sin(ang) * r;
			float f = heightFloor(w, x, z);
			if (Float.isNaN(f)) continue;
			float top = Math.min(f + 18.0f, ply + 16.0f);
			if (top < f + 2.0f) continue;
			P p = alloc();
			if (p == null) return;
			p.kind = kind;
			p.x = x;
			p.z = z;
			p.y = top - rnd.nextFloat() * 1.5f;
			p.px = p.x;
			p.py = p.y;
			p.pz = p.z;
			p.floor = f;
			if (kind == RAIN) {
				p.fall = (0.85f + rnd.nextFloat() * 0.4f) * c.rainSpeed;
				p.size = (0.011f + rnd.nextFloat() * 0.006f) * c.rainSize;
				p.life = (int) ((top - f) / p.fall) + 6;
				p.rgb = 0xC4D8F5;
			} else {
				p.fall = (0.04f + rnd.nextFloat() * 0.055f) * c.snowSpeed;
				float roll = rnd.nextFloat();
				p.sprite = roll < 0.22f ? 0 : roll < 0.34f ? 1 : roll < 0.52f ? 2 : roll < 0.62f ? 3 : roll < 0.76f ? 4
						: roll < 0.82f ? 5 : roll < 0.92f ? 6 : 7;
				p.size = (0.032f + rnd.nextFloat() * 0.04f) * c.snowSize;
				if (p.sprite == 7) p.size *= 0.8f;
				p.life = (int) ((top - f) / p.fall) + 20;
				p.rgb = 0xFFFFFF;
				p.rot = rnd.nextFloat() * TWO_PI;
				p.rotV = (rnd.nextFloat() - 0.5f) * 0.05f;
				p.tumble = rnd.nextFloat() * TWO_PI;
				p.tumbleV = 0.04f + rnd.nextFloat() * 0.08f;
			}
		}
	}

	private void spawnFoliage(ClientWorld w, Cfg c, int kind, int attempts, float plx, float ply, float plz) {
		BlockPos.Mutable mp = new BlockPos.Mutable();
		float range = kind == LEAF ? c.leafRange : c.petalRange;
		for (int i = 0; i < attempts; i++) {
			if (alive >= c.cap) return;
			float ang = rnd.nextFloat() * TWO_PI;
			float r = range * 0.75f * (float) Math.sqrt(rnd.nextFloat());
			float x = plx + (float) Math.cos(ang) * r;
			float z = plz + (float) Math.sin(ang) * r;
			int bx = (int) Math.floor(x);
			int bz = (int) Math.floor(z);
			if (!loaded(w, bx, bz)) continue;
			float sy;
			float fl;
			if (rnd.nextFloat() < 0.18f) {
				// «ветром принесло»: лист или лепесток из воздуха над игроком
				float f = heightFloor(w, x, z);
				if (Float.isNaN(f)) continue;
				sy = Math.min(f + 14.0f, ply + 12.0f);
				if (sy < f + 2.0f) continue;
				fl = f;
			} else {
				int top = w.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz) - 1;
				mp.set(bx, top, bz);
				if (!w.getBlockState(mp).isIn(BlockTags.LEAVES)) continue;
				int y = top;
				int guard = 0;
				while (guard++ < 14) {
					mp.set(bx, y - 1, bz);
					if (w.getBlockState(mp).isIn(BlockTags.LEAVES)) y--;
					else break;
				}
				sy = y - 0.1f;
				fl = groundBelow(w, bx, y - 1, bz);
				if (Float.isNaN(fl) || sy < fl + 1.0f) continue;
			}
			P p = alloc();
			if (p == null) return;
			initFoliage(p, kind, c, x, sy, z, fl);
		}
	}

	private void initFoliage(P p, int kind, Cfg c, float x, float y, float z, float floor) {
		p.kind = kind;
		p.x = x;
		p.y = y;
		p.z = z;
		p.px = x;
		p.py = y;
		p.pz = z;
		p.floor = floor;
		p.rot = rnd.nextFloat() * TWO_PI;
		p.tumble = rnd.nextFloat() * TWO_PI;
		p.roll = rnd.nextFloat() * TWO_PI;
		p.rollV = (rnd.nextBoolean() ? 1.0f : -1.0f) * (0.01f + rnd.nextFloat() * 0.03f);
		p.rgb = pickColor(kind, c);
		p.amp = 0.82f + rnd.nextFloat() * 0.3f;
		if (kind == LEAF) {
			p.rotV = (rnd.nextBoolean() ? 1.0f : -1.0f) * (0.015f + rnd.nextFloat() * 0.05f);
			p.tumbleV = 0.06f + rnd.nextFloat() * 0.07f;
			p.sprite = rnd.nextInt(WeatherSprites.LEAF_KINDS);
			p.size = (0.10f + rnd.nextFloat() * 0.07f) * c.leafSize;
			p.fall = (0.026f + rnd.nextFloat() * 0.02f) * c.leafSpeed;
		} else {
			p.rotV = (rnd.nextBoolean() ? 1.0f : -1.0f) * (0.03f + rnd.nextFloat() * 0.07f);
			p.tumbleV = 0.09f + rnd.nextFloat() * 0.1f;
			float roll = rnd.nextFloat();
			p.sprite = roll < 0.34f ? 0 : roll < 0.58f ? 1 : roll < 0.72f ? 2 : roll < 0.82f ? 3 : roll < 0.92f ? 4 : 5;
			p.size = (0.06f + rnd.nextFloat() * 0.045f) * c.petalSize;
			p.fall = (0.018f + rnd.nextFloat() * 0.014f) * c.petalSpeed;
		}
		p.life = (int) (Math.max(1.0f, y - floor) / Math.max(0.005f, p.fall * 0.7f)) + 140;
	}

	private void spawnMotes(ClientWorld w, Cfg c, int n, int group, float plx, float ply, float plz) {
		float rr = Math.min(20.0f, (group == 1 ? c.petalRange : c.summerRange) * 0.6f);
		for (int i = 0; i < n; i++) {
			if (alive >= c.cap) return;
			float ang = rnd.nextFloat() * TWO_PI;
			float r = rr * (float) Math.sqrt(rnd.nextFloat());
			float x = plx + (float) Math.cos(ang) * r;
			float z = plz + (float) Math.sin(ang) * r;
			float f = heightFloor(w, x, z);
			if (Float.isNaN(f)) continue;
			if (Math.abs(f - ply) > 6.0f) continue;
			P p = alloc();
			if (p == null) return;
			p.kind = MOTE;
			p.group = group;
			p.x = x;
			p.y = f + 0.4f + rnd.nextFloat() * 2.6f;
			p.z = z;
			p.px = p.x;
			p.py = p.y;
			p.pz = p.z;
			p.floor = f;
			if (group == 1) {
				p.size = (0.02f + rnd.nextFloat() * 0.02f) * c.petalSize;
				p.rgb = 0xF2E8A0;
			} else {
				p.size = (0.025f + rnd.nextFloat() * 0.03f) * c.moteSize;
				p.rgb = rnd.nextFloat() < 0.8f ? 0xFFE9A8 : 0xFFFFFF;
			}
			p.life = 140 + rnd.nextInt(160);
		}
	}

	private void spawnSeeds(ClientWorld w, Cfg c, int n, float plx, float ply, float plz) {
		for (int i = 0; i < n; i++) {
			if (alive >= c.cap) return;
			float ang = rnd.nextFloat() * TWO_PI;
			float r = c.summerRange * 0.7f * (float) Math.sqrt(rnd.nextFloat());
			float x = plx + (float) Math.cos(ang) * r;
			float z = plz + (float) Math.sin(ang) * r;
			float f = heightFloor(w, x, z);
			if (Float.isNaN(f) || Math.abs(f - ply) > 8.0f) continue;
			P p = alloc();
			if (p == null) return;
			p.kind = SEED;
			p.x = x;
			p.y = f + 1.2f + rnd.nextFloat() * 3.0f;
			p.z = z;
			p.px = x;
			p.py = p.y;
			p.pz = z;
			p.floor = f;
			p.size = (0.085f + rnd.nextFloat() * 0.05f) * c.moteSize;
			p.life = 260 + rnd.nextInt(240);
			p.rgb = 0xFFFFFF;
		}
	}

	private void spawnFireflies(ClientWorld w, Cfg c, int n, float plx, float ply, float plz) {
		for (int i = 0; i < n; i++) {
			if (alive >= c.cap) return;
			float ang = rnd.nextFloat() * TWO_PI;
			float r = Math.min(18.0f, c.summerRange * 0.55f) * (float) Math.sqrt(rnd.nextFloat());
			float x = plx + (float) Math.cos(ang) * r;
			float z = plz + (float) Math.sin(ang) * r;
			float f = heightFloor(w, x, z);
			if (Float.isNaN(f) || Math.abs(f - ply) > 5.0f) continue;
			P p = alloc();
			if (p == null) return;
			p.kind = FIREFLY;
			p.x = x;
			p.y = f + 0.6f + rnd.nextFloat() * 1.8f;
			p.z = z;
			p.px = x;
			p.py = p.y;
			p.pz = z;
			p.floor = f;
			p.size = 0.05f + rnd.nextFloat() * 0.03f;
			p.life = 220 + rnd.nextInt(260);
			p.rgb = 0xC8FF70;
		}
	}

	private void spawnGlints(Cfg c, int n, boolean air, float plx, float ply, float plz) {
		for (int i = 0; i < n; i++) {
			if (alive >= c.cap) return;
			float ang = rnd.nextFloat() * TWO_PI;
			float r = Math.min(16.0f, c.snowRange * 0.5f) * (float) Math.sqrt(rnd.nextFloat());
			float x = plx + (float) Math.cos(ang) * r;
			float z = plz + (float) Math.sin(ang) * r;
			float y;
			if (air) {
				y = ply + (rnd.nextFloat() - 0.2f) * 4.0f;
			} else {
				int bx = (int) Math.floor(x);
				int bz = (int) Math.floor(z);
				int t = typeAt(bx, bz);
				if ((t != 1 && t != 2) || c.groundSnow < 0.3f) continue;
				int i2 = (bx - gOx) * gSize + (bz - gOz);
				if (i2 < 0 || i2 >= gY.length) continue;
				y = gY[i2] + 0.05f;
			}
			P p = alloc();
			if (p == null) return;
			p.kind = GLINT;
			p.group = air ? 1 : 0;
			p.x = x;
			p.y = y;
			p.z = z;
			p.px = x;
			p.py = y;
			p.pz = z;
			p.size = air ? 0.035f + rnd.nextFloat() * 0.03f : 0.05f + rnd.nextFloat() * 0.06f;
			p.life = air ? 18 + rnd.nextInt(22) : 10 + rnd.nextInt(12);
			p.rot = rnd.nextFloat() * 0.8f;
			p.rgb = air ? 0xE8F4FF : 0xFFFFFF;
		}
	}

	/** Сильный порыв ветра: вихрь из листьев (осень) или лепестков (весна). */
	void startVortex(MinecraftClient mc, Cfg c) {
		ClientWorld w = mc.world;
		ClientPlayerEntity pl = mc.player;
		if (w == null || pl == null) return;
		int kind = c.leaves >= c.petals ? LEAF : PETAL;
		if (Math.max(c.leaves, c.petals) < 0.05f) return;
		if (vortices.size() >= 2) return;
		float ang = rnd.nextFloat() * TWO_PI;
		float dist = 6.0f + rnd.nextFloat() * 12.0f;
		Vortex v = new Vortex();
		v.x = (float) pl.getX() + (float) Math.cos(ang) * dist;
		v.z = (float) pl.getZ() + (float) Math.sin(ang) * dist;
		v.radius = 4.5f + rnd.nextFloat() * 3.5f;
		v.strength = 0.045f;
		v.life = 140 + rnd.nextInt(100);
		vortices.add(v);
		float f = heightFloor(w, v.x, v.z);
		if (Float.isNaN(f)) return;
		int burst = 25 + rnd.nextInt(35);
		for (int i = 0; i < burst; i++) {
			if (alive >= c.cap) return;
			P p = alloc();
			if (p == null) return;
			float a = rnd.nextFloat() * TWO_PI;
			float r = v.radius * 0.8f * (float) Math.sqrt(rnd.nextFloat());
			initFoliage(p, kind, c, v.x + (float) Math.cos(a) * r, f + 0.3f + rnd.nextFloat() * 1.8f,
					v.z + (float) Math.sin(a) * r, f);
		}
	}

	// ---------- поверхность и лужи ----------

	private void rebuildGround(ClientWorld w, Cfg c, int pbx, int pbz) {
		int g = Math.max(4, Math.round(c.groundRange));
		int size = g * 2 + 1;
		if (gY.length != size * size) {
			gY = new float[size * size];
			gType = new byte[size * size];
			gLight = new byte[size * size];
		}
		gOx = pbx - g;
		gOz = pbz - g;
		gSize = size;
		BlockPos.Mutable mp = new BlockPos.Mutable();
		for (int i = 0; i < size; i++) {
			for (int j = 0; j < size; j++) {
				int idx = i * size + j;
				gType[idx] = 0;
				int ddx = i - g;
				int ddz = j - g;
				if (ddx * ddx + ddz * ddz > g * g) continue;
				int bx = gOx + i;
				int bz = gOz + j;
				if (!loaded(w, bx, bz)) continue;
				int top = w.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
				mp.set(bx, top - 1, bz);
				BlockState st = w.getBlockState(mp);
				byte t;
				if (!st.getFluidState().isEmpty()) {
					t = 4;
				} else if (st.isIn(BlockTags.LEAVES)) {
					t = 3;
				} else if (st.isSideSolidFullSquare(w, mp, Direction.UP)) {
					t = (st.isOf(Blocks.GRASS_BLOCK) || st.isOf(Blocks.DIRT) || st.isOf(Blocks.PODZOL)
							|| st.isOf(Blocks.MYCELIUM) || st.isOf(Blocks.COARSE_DIRT)) ? (byte) 1 : (byte) 2;
				} else {
					t = 0;
				}
				gType[idx] = t;
				gY[idx] = t == 4 ? top - 0.1f : top;
				if (t != 0) {
					mp.set(bx, top, bz);
					int bl = w.getLightLevel(LightType.BLOCK, mp);
					int sl = w.getLightLevel(LightType.SKY, mp);
					float lit = Math.max(dayK * sl / 15.0f, 0.12f + 0.88f * bl / 15.0f);
					gLight[idx] = (byte) Math.round(clamp01(lit) * 100.0f);
				}
			}
		}
	}

	private int typeAt(int bx, int bz) {
		int i = bx - gOx;
		int j = bz - gOz;
		if (gSize == 0 || i < 0 || j < 0 || i >= gSize || j >= gSize) return 0;
		return gType[i * gSize + j];
	}

	private float lightAt(int bx, int bz) {
		int i = bx - gOx;
		int j = bz - gOz;
		if (gSize == 0 || i < 0 || j < 0 || i >= gSize || j >= gSize) return dayK;
		return gLight[i * gSize + j] / 100.0f;
	}

	private static long cellKey(int cx, int cz) {
		return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
	}

	/** Создаёт и проверяет лужи в зоне вокруг игрока. Лужи редкие, не пересекаются и лежат только на ровной земле. */
	private void refreshPuddles(Cfg c, int pbx, int pbz) {
		if (!c.puddles) return;
		if (Math.abs(puddleCfgSize - c.puddleSize) > 0.001f) {
			puddleMap.clear();
			puddleCfgSize = c.puddleSize;
		}
		float cell = 8.0f + 4.0f * c.puddleSize;
		float rmax = 2.4f * c.puddleSize;
		float lo = rmax + 0.6f;
		float hi = cell - rmax - 0.6f;
		if (hi < lo) {
			lo = cell * 0.5f;
			hi = lo;
		}
		int c0x = (int) Math.floor(gOx / cell) - 1;
		int c1x = (int) Math.floor((gOx + gSize) / cell) + 1;
		int c0z = (int) Math.floor(gOz / cell) - 1;
		int c1z = (int) Math.floor((gOz + gSize) / cell) + 1;
		for (int cx = c0x; cx <= c1x; cx++) {
			for (int cz = c0z; cz <= c1z; cz++) {
				long key = cellKey(cx, cz);
				float h0 = hash(cx * 31 + puddleSeed * 7, cz * 17 + puddleSeed * 3);
				if (h0 > 0.5f) {
					puddleMap.remove(key);
					continue;
				}
				Puddle p = puddleMap.get(key);
				if (p == null) {
					p = new Puddle();
					float h1 = hash(cx * 13 + puddleSeed, cz * 29 + 5);
					float h2 = hash(cx * 7 + 3, cz * 11 + puddleSeed * 5);
					float h3 = hash(cx * 19 + puddleSeed * 11, cz * 5 + 9);
					float h4 = hash(cx * 23 + 1, cz * 3 + puddleSeed * 13);
					float h5 = hash(cx * 3 + puddleSeed * 17, cz * 37 + 2);
					p.x = cx * cell + lo + h1 * (hi - lo);
					p.z = cz * cell + lo + h2 * (hi - lo);
					float base = Math.min(rmax, (1.1f + 1.3f * h3) * c.puddleSize);
					p.rx = base;
					p.rz = base * (0.55f + 0.45f * h4);
					p.rot = h5 * 3.14159f;
					p.variant = h0 < 0.25f ? 0 : 1;
					p.thresh = 0.05f + 0.85f * hash(cx * 41 + puddleSeed, cz * 43 + 7);
					puddleMap.put(key, p);
				}
				validatePuddle(p);
			}
		}
		// убираем далёкие
		Iterator<Puddle> it = puddleMap.values().iterator();
		float far = gSize * 0.5f + 24.0f;
		while (it.hasNext()) {
			Puddle p = it.next();
			if (Math.abs(p.x - pbx) > far || Math.abs(p.z - pbz) > far) it.remove();
		}
	}

	private void validatePuddle(Puddle p) {
		int ci = (int) Math.floor(p.x) - gOx;
		int cj = (int) Math.floor(p.z) - gOz;
		p.valid = false;
		if (ci < 0 || cj < 0 || ci >= gSize || cj >= gSize) return;
		int t0 = gType[ci * gSize + cj];
		if (t0 != 1 && t0 != 2) return;
		float y0 = gY[ci * gSize + cj];
		float cr = (float) Math.cos(p.rot);
		float sr = (float) Math.sin(p.rot);
		for (int k = 0; k < 16; k++) {
			float ang = k * TWO_PI / 8.0f;
			float rad = k < 8 ? 1.0f : 0.5f;
			float u = (float) Math.cos(ang) * p.rx * rad * 1.1f;
			float v = (float) Math.sin(ang) * p.rz * rad * 1.1f;
			float wx = p.x + u * cr - v * sr;
			float wz = p.z + u * sr + v * cr;
			int i = (int) Math.floor(wx) - gOx;
			int j = (int) Math.floor(wz) - gOz;
			if (i < 0 || j < 0 || i >= gSize || j >= gSize) return;
			int t = gType[i * gSize + j];
			if (t != 1 && t != 2) return;
			if (Math.abs(gY[i * gSize + j] - y0) > 0.01f) return;
		}
		p.valid = true;
		p.y = y0;
		p.light = lightAt((int) Math.floor(p.x), (int) Math.floor(p.z));
	}

	private void updatePuddles(Cfg c, float plx, float plz) {
		boolean wet = c.puddles && c.wetness > 0.02f;
		if (wet && !wasWet) {
			// начался новый дождь: лужи другие, чем в прошлый раз
			puddleSeed = rnd.nextInt(100000) + 1;
			puddleMap.clear();
			gPx = Integer.MIN_VALUE;
		}
		wasWet = wet;
		if (puddleMap.isEmpty()) return;
		float rate = c.rain > 0.03f && c.splashes ? c.rain * 0.012f : 0.0f;
		for (Puddle p : puddleMap.values()) {
			float target = 0.0f;
			if (wet && p.valid) target = clamp01((c.wetness - p.thresh * 0.8f) / 0.2f);
			float d = target - p.grow;
			p.grow += d > 0 ? Math.min(d, 0.011f) : Math.max(d, -0.0025f);
			if (p.grow < 0.0005f && target <= 0.0f) p.grow = 0.0f;
			// ряби от капель дождя внутри лужи
			if (rate > 0.0f && p.grow > 0.5f && p.valid) {
				float dx = p.x - plx;
				float dz = p.z - plz;
				if (dx * dx + dz * dz < 26.0f * 26.0f) {
					p.acc += rate * p.rx * p.rz * 3.14159f * p.grow * 0.5f;
					int n = 0;
					while (p.acc >= 1.0f && n < 3) {
						p.acc -= 1.0f;
						n++;
						float ang = rnd.nextFloat() * TWO_PI;
						float rr = (float) Math.sqrt(rnd.nextFloat()) * 0.85f;
						float u = (float) Math.cos(ang) * p.rx * rr;
						float v = (float) Math.sin(ang) * p.rz * rr;
						float cr = (float) Math.cos(p.rot);
						float sr = (float) Math.sin(p.rot);
						spawnRing(p.x + u * cr - v * sr, p.y + 0.015f, p.z + u * sr + v * cr,
								0.14f + rnd.nextFloat() * 0.16f, 14 + rnd.nextInt(9), 0.65f);
					}
					if (p.acc > 3.0f) p.acc = 0.0f;
				}
			}
		}
	}

	private Puddle puddleAt(float x, float z, float y) {
		for (Puddle p : puddleMap.values()) {
			if (!p.valid || p.grow < 0.45f) continue;
			if (Math.abs(y - p.y) > 0.4f) continue;
			float dx = x - p.x;
			float dz = z - p.z;
			float cr = (float) Math.cos(p.rot);
			float sr = (float) Math.sin(p.rot);
			float u = (dx * cr + dz * sr) / (p.rx * (0.4f + 0.6f * p.grow));
			float v = (-dx * sr + dz * cr) / (p.rz * (0.4f + 0.6f * p.grow));
			if (u * u + v * v < 0.8f) return p;
		}
		return null;
	}

	// ---------- лучи солнца ----------

	private void updateRays(ClientWorld w, Cfg c, float plx, float ply, float plz) {
		int want = 0;
		if (c.rays && c.wSummer > 0.02f && sunK > 0.05f) {
			want = Math.round(RAYS * clamp01(c.rayStrength * 0.6f * c.wSummer * Math.min(1.0f, sunK * 1.3f) + 0.2f));
		}
		int active = 0;
		for (int i = 0; i < RAYS; i++) {
			if (rayLife[i] > 0) {
				rayAge[i]++;
				rayX[i] += c.windX * 0.15f;
				rayZ[i] += c.windZ * 0.15f;
				if (rayAge[i] >= rayLife[i]) rayLife[i] = 0;
				else active++;
			}
		}
		if (active >= want || tick % 5 != 0) return;
		for (int i = 0; i < RAYS; i++) {
			if (rayLife[i] > 0) continue;
			float ang = rnd.nextFloat() * TWO_PI;
			float r = 8.0f + rnd.nextFloat() * Math.min(20.0f, c.summerRange * 0.6f);
			float x = plx + (float) Math.cos(ang) * r;
			float z = plz + (float) Math.sin(ang) * r;
			float f = heightFloor(w, x, z);
			if (Float.isNaN(f) || Math.abs(f - ply) > 10.0f) return;
			rayX[i] = x;
			rayZ[i] = z;
			rayY[i] = f;
			rayW[i] = 1.2f + rnd.nextFloat() * 2.2f;
			rayL[i] = 14.0f + rnd.nextFloat() * 10.0f;
			rayAge[i] = 0;
			rayLife[i] = 360 + rnd.nextInt(360);
			return;
		}
	}

	// ---------- звуки и всплески игрока ----------

	private void soundTick(ClientWorld w, ClientPlayerEntity pl, Cfg c) {
		if (c.soundVol <= 0.01f) return;
		float vol = c.soundVol * Math.min(1.0f, c.rain);
		int bx = (int) Math.floor(pl.getX());
		int bz = (int) Math.floor(pl.getZ());
		if (!loaded(w, bx, bz)) return;
		boolean exposed = w.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz) <= (int) Math.ceil(pl.getEyeY());
		if (rnd.nextFloat() < 0.35f * Math.min(1.0f, c.rain)) {
			if (exposed) {
				w.playSound(pl.getX(), pl.getEyeY(), pl.getZ(), SoundEvents.WEATHER_RAIN_ABOVE, SoundCategory.WEATHER,
						0.2f * vol, 0.95f + rnd.nextFloat() * 0.1f, false);
			} else {
				w.playSound(pl.getX(), pl.getEyeY(), pl.getZ(), SoundEvents.WEATHER_RAIN, SoundCategory.WEATHER,
						0.1f * vol, 0.6f + rnd.nextFloat() * 0.1f, false);
			}
		}
	}

	/**
	 * Брызги только от игрока в луже: приземление, прыжок и бег по воде. Капли разлетаются дугой,
	 * по воде расходятся круги. Вне лужи ничего не происходит.
	 */
	private void playerSplashes(ClientWorld w, ClientPlayerEntity pl, Cfg c) {
		boolean on = pl.isOnGround();
		Vec3d vel = pl.getVelocity();
		if (!on) {
			airFall = Math.max(airFall, pl.fallDistance);
			airVel = (float) Math.min(airVel, vel.y);
		}
		boolean landed = on && !wasOnGround;
		boolean jumped = !on && wasOnGround && vel.y > 0.1;
		wasOnGround = on;
		float impact = Math.max(airFall, Math.max(0.0f, -airVel * 3.0f));
		if (on) {
			if (!landed) {
				airFall = 0.0f;
				airVel = 0.0f;
			}
		}
		if (!c.ground || !c.puddles || !c.stepSplash || puddleMap.isEmpty()) {
			if (landed) {
				airFall = 0.0f;
				airVel = 0.0f;
			}
			return;
		}
		Puddle pd = puddleAt((float) pl.getX(), (float) pl.getZ(), (float) pl.getY());
		double speed = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
		if (stepTimer > 0) stepTimer--;
		int drops = 0;
		float ringSize = 0.0f;
		float power = 1.0f;
		if (pd != null) {
			if (landed) {
				power = 0.8f + Math.min(3.0f, impact) * 0.7f;
				drops = Math.round(8.0f + 5.0f * Math.min(3.0f, impact));
				ringSize = 0.7f + 0.25f * Math.min(3.0f, impact);
			} else if (jumped) {
				power = 0.9f;
				drops = 7;
				ringSize = 0.6f;
			} else if (on && speed > 0.06 && stepTimer == 0) {
				boolean run = pl.isSprinting();
				stepTimer = run ? 3 : 5;
				power = run ? 0.75f : 0.5f;
				drops = run ? 4 : 2;
				ringSize = run ? 0.55f : 0.4f;
			}
		}
		if (landed) {
			airFall = 0.0f;
			airVel = 0.0f;
		}
		if (drops == 0) return;
		float px = (float) pl.getX();
		float pz = (float) pl.getZ();
		float fy = pd.y + 0.04f;
		for (int i = 0; i < drops; i++) {
			float ang = rnd.nextFloat() * TWO_PI;
			float sp = (0.04f + rnd.nextFloat() * 0.07f) * power;
			float up = (0.14f + rnd.nextFloat() * 0.16f) * (0.7f + 0.5f * power);
			float ox = (float) Math.cos(ang) * 0.18f;
			float oz = (float) Math.sin(ang) * 0.18f;
			spawnDrop(px + ox, fy, pz + oz, (float) Math.cos(ang) * sp, up, (float) Math.sin(ang) * sp,
					pd.y + 0.02f, 0.03f + rnd.nextFloat() * 0.03f);
		}
		spawnRing(px, pd.y + 0.016f, pz, ringSize, 20 + rnd.nextInt(8), 0.8f);
		if (landed || jumped) {
			spawnRing(px, pd.y + 0.016f, pz, ringSize * 0.6f, 14 + rnd.nextInt(6), 0.7f);
		}
		if ((landed || jumped) && c.soundVol > 0.01f) {
			w.playSound(pl.getX(), pl.getY(), pl.getZ(), SoundEvents.ENTITY_GENERIC_SPLASH, SoundCategory.PLAYERS,
					(landed ? 0.2f : 0.1f) * c.soundVol * Math.min(1.5f, power), 1.15f + rnd.nextFloat() * 0.2f, false);
		} else if (c.soundVol > 0.01f && rnd.nextFloat() < 0.6f) {
			w.playSound(pl.getX(), pl.getY(), pl.getZ(), SoundEvents.ENTITY_PLAYER_SWIM, SoundCategory.PLAYERS,
					0.05f * c.soundVol, 1.6f + rnd.nextFloat() * 0.3f, false);
		}
	}

	// ---------- рисование ----------

	void render(WorldRenderContext ctx, Cfg c) {
		if (alive == 0 && gSize == 0 && puddleMap.isEmpty()) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!ensureAtlas(mc)) return;
		MatrixStack ms = ctx.matrixStack();
		if (ms == null) return;
		Vec3d cam = ctx.camera().getPos();
		Matrix4f m = ms.peek().getPositionMatrix();
		float td = ctx.tickDelta();

		float yaw = (float) Math.toRadians(ctx.camera().getYaw());
		float pitch = (float) Math.toRadians(ctx.camera().getPitch());
		float cy = (float) Math.cos(yaw);
		float sy = (float) Math.sin(yaw);
		float cp = (float) Math.cos(pitch);
		float sp = (float) Math.sin(pitch);
		float fx = -sy * cp;
		float fy = -sp;
		float fz = cy * cp;
		rx = -cy;
		ry = 0.0f;
		rz = -sy;
		ux = -sy * sp;
		uy = cp;
		uz = cy * sp;

		Vec3d sky = mc.world != null ? mc.world.getSkyColor(cam, td) : new Vec3d(0.5, 0.65, 0.9);
		try {
			// обычное смешивание: земля, листья, снег, капли
			batch.begin(atlasId, false);
			if (c.ground) drawGround(m, c, cam, sky);
			drawParticles(m, c, cam, td, fx, fy, fz, false);
			batch.end();
			// светящиеся: пылинки, лучи, блики, светлячки
			batch.begin(atlasId, true);
			if (c.ground) drawPuddleSheen(m, c, cam);
			drawRays(m, c, cam, fx, fy, fz);
			drawParticles(m, c, cam, td, fx, fy, fz, true);
			batch.end();
		} finally {
			batch.end();
		}
	}

	private boolean ensureAtlas(MinecraftClient mc) {
		if (atlasId != null) return true;
		int[] px = WeatherSprites.ready();
		if (px == null) {
			WeatherSprites.start();
			return false;
		}
		try {
			NativeImage img = new NativeImage(NativeImage.Format.RGBA, WeatherSprites.SIZE, WeatherSprites.SIZE, false);
			for (int y = 0; y < WeatherSprites.SIZE; y++) {
				for (int x = 0; x < WeatherSprites.SIZE; x++) {
					img.setColor(x, y, px[y * WeatherSprites.SIZE + x]);
				}
			}
			NativeImageBackedTexture tex = new NativeImageBackedTexture(img);
			atlasId = mc.getTextureManager().registerDynamicTexture("flyvisual_weather", tex);
			atlasTex = tex;
			try {
				tex.setFilter(true, false);
			} catch (Throwable ignored) {
			}
			return true;
		} catch (Throwable error) {
			throw new IllegalStateException("weather atlas", error);
		}
	}

	private void drawGround(Matrix4f m, Cfg c, Vec3d cam, Vec3d sky) {
		boolean snow = c.groundSnow > 0.01f && gSize > 0;
		if (snow) drawSnowCover(m, c, cam);
		if (c.puddles && !puddleMap.isEmpty()) drawPuddles(m, c, cam, sky);
	}

	private void drawSnowCover(Matrix4f m, Cfg c, Vec3d cam) {
		int g = (gSize - 1) / 2;
		float gf = Math.max(1.0f, g);
		int spr = WeatherSprites.PATCH;
		float u0 = WeatherSprites.u0(spr);
		float u1 = WeatherSprites.u1(spr);
		float v0 = WeatherSprites.v0(spr);
		float v1 = WeatherSprites.v1(spr);
		for (int i = 0; i < gSize; i++) {
			for (int j = 0; j < gSize; j++) {
				int t = gType[i * gSize + j];
				if (t == 0 || t == 4) continue;
				int bx = gOx + i;
				int bz = gOz + j;
				float cx = bx + 0.5f - (float) cam.x;
				float cz = bz + 0.5f - (float) cam.z;
				float dist = (float) Math.sqrt(cx * cx + cz * cz);
				float fade = clamp01(1.0f - (dist / gf - 0.65f) / 0.35f);
				if (fade <= 0.0f) continue;
				float h = hash(bx, bz);
				float cover = t == 3 ? c.groundSnow * 0.85f : c.groundSnow;
				float local = clamp01((cover - h * 0.9f) / 0.25f);
				if (local <= 0.0f) continue;
				float y = gY[i * gSize + j] - (float) cam.y + 0.02f + dist * 0.0007f;
				float lit = gLight[i * gSize + j] / 100.0f;
				float shade = (0.93f + 0.07f * hash(bz, bx)) * (0.2f + 0.8f * lit);
				float a = 0.92f * local * fade;
				// мягкое неровное пятно снега, соседние пятна перекрываются
				float half = 0.62f * (0.7f + 0.3f * local) + 0.2f * hash(bx + 7, bz - 3);
				float ang = hash(bx * 3, bz * 5) * TWO_PI;
				float ca = (float) Math.cos(ang) * half;
				float sa = (float) Math.sin(ang) * half;
				quadFlat(m, cx, y, cz, ca, sa, u0, v0, u1, v1, 0.95f * shade, 0.98f * shade, 1.0f * shade, a);
			}
		}
	}

	private void drawPuddles(Matrix4f m, Cfg c, Vec3d cam, Vec3d sky) {
		float lim = Math.max(1.0f, c.groundRange) * 1.1f;
		for (Puddle p : puddleMap.values()) {
			if (!p.valid || p.grow < 0.01f) continue;
			float cx = p.x - (float) cam.x;
			float cz = p.z - (float) cam.z;
			float dist = (float) Math.sqrt(cx * cx + cz * cz);
			float fade = clamp01((lim - dist) / (lim * 0.3f));
			if (fade <= 0.0f) continue;
			float ease = sstep(0.0f, 1.0f, p.grow);
			float y = p.y - (float) cam.y + 0.012f + dist * 0.0006f;
			int spr = WeatherSprites.PUDDLE0 + p.variant;
			float cr = (float) Math.cos(p.rot);
			float sr = (float) Math.sin(p.rot);
			float k = 0.45f + 0.55f * ease;
			float ex = p.rx / 0.72f * k;
			float ez = p.rz / 0.72f * k;
			// оси лужи: u вдоль повёрнутой оси x, v вдоль z
			float ax = cr * ex;
			float az = sr * ex;
			float bx = -sr * ez;
			float bz = cr * ez;
			float lr;
			float lg;
			float lb;
			if (c.reflections) {
				// отражение неба: цвет неба, чуть светлее и холоднее
				lr = (float) (sky.x * 0.75 + 0.2);
				lg = (float) (sky.y * 0.78 + 0.22);
				lb = (float) (sky.z * 0.8 + 0.25);
			} else {
				lr = 0.30f;
				lg = 0.36f;
				lb = 0.44f;
			}
			float lit = 0.35f + 0.65f * p.light;
			float a = 0.9f * ease * fade;
			float u0 = WeatherSprites.u0(spr);
			float u1 = WeatherSprites.u1(spr);
			float v0 = WeatherSprites.v0(spr);
			float v1 = WeatherSprites.v1(spr);
			batch.vert(m, cx - ax - bx, y, cz - az - bz, u0, v1, lr * lit, lg * lit, lb * lit, a);
			batch.vert(m, cx + ax - bx, y, cz + az - bz, u1, v1, lr * lit, lg * lit, lb * lit, a);
			batch.vert(m, cx + ax + bx, y, cz + az + bz, u1, v0, lr * lit, lg * lit, lb * lit, a);
			batch.vert(m, cx - ax + bx, y, cz - az + bz, u0, v0, lr * lit, lg * lit, lb * lit, a);
		}
	}

	/** Блик солнца на лужах: виден, когда смотришь в сторону солнца. */
	private void drawPuddleSheen(Matrix4f m, Cfg c, Vec3d cam) {
		if (!c.reflections || sunK < 0.08f || puddleMap.isEmpty() || c.rain > 0.9f) return;
		int spr = WeatherSprites.GLOW;
		float u0 = WeatherSprites.u0(spr);
		float u1 = WeatherSprites.u1(spr);
		float v0 = WeatherSprites.v0(spr);
		float v1 = WeatherSprites.v1(spr);
		float sl = (float) Math.sqrt(sunDx * sunDx + sunDz * sunDz);
		if (sl < 0.05f) return;
		float shx = sunDx / sl;
		float shz = sunDz / sl;
		for (Puddle p : puddleMap.values()) {
			if (!p.valid || p.grow < 0.3f) continue;
			float cx = p.x - (float) cam.x;
			float cz = p.z - (float) cam.z;
			float dist = (float) Math.sqrt(cx * cx + cz * cz);
			if (dist < 2.0f || dist > 40.0f) continue;
			float cosA = (cx * shx + cz * shz) / dist;
			if (cosA < 0.6f) continue;
			float inten = (float) Math.pow((cosA - 0.6f) / 0.4f, 2.0) * sunK * 0.55f * sstep(0.3f, 1.0f, p.grow);
			if (inten < 0.01f) continue;
			float y = p.y - (float) cam.y + 0.02f + dist * 0.0007f;
			float hx = p.rx * 0.8f;
			float hz = p.rz * 0.8f;
			batch.vert(m, cx - hx, y, cz - hz, u0, v1, inten, inten * 0.95f, inten * 0.8f, 1.0f);
			batch.vert(m, cx + hx, y, cz - hz, u1, v1, inten, inten * 0.95f, inten * 0.8f, 1.0f);
			batch.vert(m, cx + hx, y, cz + hz, u1, v0, inten, inten * 0.95f, inten * 0.8f, 1.0f);
			batch.vert(m, cx - hx, y, cz + hz, u0, v0, inten, inten * 0.95f, inten * 0.8f, 1.0f);
		}
	}

	private void drawRays(Matrix4f m, Cfg c, Vec3d cam, float fx, float fy, float fz) {
		if (!c.rays || sunK < 0.05f) return;
		int spr = WeatherSprites.RAY;
		float u0 = WeatherSprites.u0(spr);
		float u1 = WeatherSprites.u1(spr);
		float v0 = WeatherSprites.v0(spr);
		float v1 = WeatherSprites.v1(spr);
		for (int i = 0; i < RAYS; i++) {
			if (rayLife[i] <= 0) continue;
			float t = rayAge[i] / (float) rayLife[i];
			float env = (float) Math.pow(Math.sin(Math.PI * t), 1.5);
			float bx = rayX[i] - (float) cam.x;
			float by = rayY[i] - (float) cam.y;
			float bz = rayZ[i] - (float) cam.z;
			float dist = (float) Math.sqrt(bx * bx + bz * bz);
			if (dist < 2.0f) continue;
			float nearFade = sstep(4.0f, 12.0f, dist) * (1.0f - sstep(0.75f * c.summerRange, c.summerRange, dist));
			if (nearFade <= 0.01f) continue;
			if (bx * fx + bz * fz < -2.0f) continue;
			float len = rayL[i];
			float tx = bx + sunDx * len;
			float ty = by + sunDy * len;
			float tz = bz + sunDz * len;
			// ширина перпендикулярно направлению на камеру и лучу
			float dx = sunDx;
			float dy = sunDy;
			float dz = sunDz;
			float vx = bx;
			float vy = by + len * 0.5f * sunDy;
			float vz = bz;
			float px = dy * vz - dz * vy;
			float py = dz * vx - dx * vz;
			float pz = dx * vy - dy * vx;
			float pl = (float) Math.sqrt(px * px + py * py + pz * pz);
			if (pl < 1.0e-4f) continue;
			float k = rayW[i] / pl;
			px *= k;
			py *= k;
			pz *= k;
			float inten = 0.16f * c.rayStrength * env * nearFade * sunK * c.summerInt * clamp01(c.wSummer * 1.5f);
			if (inten < 0.004f) continue;
			float r = inten;
			float g = inten * 0.93f;
			float b = inten * 0.72f;
			batch.vert(m, bx - px, by - py, bz - pz, u0, v1, r, g, b, 1.0f);
			batch.vert(m, bx + px, by + py, bz + pz, u1, v1, r, g, b, 1.0f);
			batch.vert(m, tx + px, ty + py, tz + pz, u1, v0, r, g, b, 1.0f);
			batch.vert(m, tx - px, ty - py, tz - pz, u0, v0, r, g, b, 1.0f);
		}
	}

	private void drawParticles(Matrix4f m, Cfg c, Vec3d cam, float td, float fx, float fy, float fz, boolean additive) {
		for (int i = 0; i < MAX; i++) {
			P p = pool[i];
			if (!p.alive) continue;
			boolean add = p.kind == MOTE || p.kind == FIREFLY || p.kind == GLINT;
			if (add != additive) continue;
			float x = p.px + (p.x - p.px) * td - (float) cam.x;
			float y = p.py + (p.y - p.py) * td - (float) cam.y;
			float z = p.pz + (p.z - p.pz) * td - (float) cam.z;
			if (x * fx + y * fy + z * fz < -0.5f) continue;
			float dist = (float) Math.sqrt(x * x + y * y + z * z);
			float lim = rangeOf(p, c) * 1.15f;
			float fadeStart = lim * 0.7f;
			float a = clamp01((lim - dist) / (lim - fadeStart));
			float near = p.kind == RAIN ? 1.2f : 2.0f;
			if (dist < near) a *= dist / near;
			a *= fadeOf(p, c);
			if (a <= 0.01f) continue;
			float fadeIn = Math.min(1.0f, p.age / 8.0f);
			float r = ((p.rgb >> 16) & 255) / 255.0f;
			float g = ((p.rgb >> 8) & 255) / 255.0f;
			float b = (p.rgb & 255) / 255.0f;

			switch (p.kind) {
				case SNOW -> {
					float eff = Math.max(p.size, dist * 0.0033f);
					float al = 0.95f * a * fadeIn * c.snowInt * (float) Math.sqrt(p.size / eff);
					float k = 0.6f + 0.4f * Math.abs((float) Math.cos(p.tumble));
					float lk = dayK;
					sprite(m, WeatherSprites.SNOW0 + p.sprite, x, y, z, eff * k, eff, p.rot,
							0.94f * lk, 0.97f * lk, 1.0f * lk, Math.min(1.0f, al));
				}
				case RAIN -> {
					float len = (0.55f + p.fall * 0.55f) * c.rainSize;
					float eff = Math.max(p.size, dist * 0.0014f);
					float al = 0.5f * a * fadeIn * c.rainInt * (float) Math.sqrt(p.size / eff);
					streak(m, x, y, z, p.vx, p.vy, p.vz, len, eff, r * dayK, g * dayK, b * dayK, Math.min(1.0f, al));
				}
				case LEAF, PETAL -> drawFoliage(m, p, c, x, y, z, dist, a * fadeIn);
				case SEED -> {
					float eff = Math.max(p.size, dist * 0.003f);
					float al = 0.9f * a * fadeIn * c.summerInt;
					float env = (float) Math.sin(Math.PI * Math.min(1.0f, p.age / (float) p.life));
					sprite(m, WeatherSprites.SEED, x, y, z, eff, eff, p.rot, dayK, dayK, dayK, Math.min(1.0f, al * Math.min(1.0f, env * 3.0f)));
				}
				case DROP -> {
					float eff = Math.max(p.size, dist * 0.0022f);
					float al = clamp01(1.0f - p.age / 36.0f) * a;
					sprite(m, WeatherSprites.SPLASH, x, y, z, eff, eff * 1.2f, 0.0f, 0.9f * dayK + 0.1f, 0.95f * dayK + 0.05f, 1.0f,
							Math.min(1.0f, al * 0.9f));
				}
				case RING -> {
					float t = clamp01(p.age / (float) p.life);
					float rad = 0.05f + t * p.size;
					float half = rad / 0.84f;
					float alpha = p.amp * (1.0f - t) * (1.0f - t) * a;
					float yy = y + 0.016f;
					int spr = WeatherSprites.RING;
					float u0 = WeatherSprites.u0(spr);
					float u1 = WeatherSprites.u1(spr);
					float v0 = WeatherSprites.v0(spr);
					float v1 = WeatherSprites.v1(spr);
					float lk = 0.55f + 0.45f * dayK;
					batch.vert(m, x - half, yy, z - half, u0, v1, 0.85f * lk, 0.93f * lk, lk, alpha);
					batch.vert(m, x + half, yy, z - half, u1, v1, 0.85f * lk, 0.93f * lk, lk, alpha);
					batch.vert(m, x + half, yy, z + half, u1, v0, 0.85f * lk, 0.93f * lk, lk, alpha);
					batch.vert(m, x - half, yy, z + half, u0, v0, 0.85f * lk, 0.93f * lk, lk, alpha);
				}
				case MOTE -> {
					float life = p.age / (float) p.life;
					float pulse = (float) (0.5 + 0.5 * Math.sin(p.age * 0.1f + p.seed));
					float env = (float) Math.sin(Math.PI * Math.min(1.0f, life));
					float eff = Math.max(p.size * (0.8f + 0.5f * pulse), dist * 0.0022f);
					float inten = 0.8f * a * env * (0.35f + 0.65f * pulse) * (p.group == 1 ? c.petalInt : c.summerInt)
							* (p.group == 1 ? 1.0f : (0.4f + 0.6f * sunK + 0.2f));
					inten = Math.min(1.0f, inten) * (0.6f + 0.4f * dayK);
					sprite(m, WeatherSprites.GLOW, x, y, z, eff * 2.2f, eff * 2.2f, 0.0f, r * inten, g * inten, b * inten, 1.0f);
				}
				case FIREFLY -> {
					float blink = (float) Math.max(0.0, Math.sin(p.age * 0.09f + p.seed * 2.0f) * 0.8f + 0.25f);
					float env = (float) Math.sin(Math.PI * Math.min(1.0f, p.age / (float) p.life));
					float inten = Math.min(1.0f, blink) * a * env * nightK;
					if (inten > 0.01f) {
						float eff = Math.max(p.size * 2.4f, dist * 0.003f);
						sprite(m, WeatherSprites.FIREFLY, x, y, z, eff, eff, 0.0f, r * inten, g * inten, b * inten, 1.0f);
					}
				}
				case GLINT -> {
					float t = p.age / (float) p.life;
					float tw = (float) Math.sin(Math.PI * t);
					float eff = Math.max(p.size, dist * 0.003f);
					float inten = tw * tw * a * c.snowInt * (0.35f + 0.65f * dayK) * (p.group == 1 ? 0.55f : 0.85f);
					sprite(m, WeatherSprites.SPARKLE, x, y + (p.group == 0 ? 0.04f : 0.0f), z, eff * 2.0f, eff * 2.0f,
							p.rot + t * 0.6f, r * inten, g * inten, b * inten, 1.0f);
				}
				default -> {
				}
			}
		}
	}

	private void drawFoliage(Matrix4f m, P p, Cfg c, float x, float y, float z, float dist, float a) {
		int base = p.kind == LEAF ? WeatherSprites.LEAF0 : WeatherSprites.PETAL0;
		int spr = base + p.sprite;
		float inten = p.kind == LEAF ? c.leafInt : c.petalInt;
		float r = ((p.rgb >> 16) & 255) / 255.0f;
		float g = ((p.rgb >> 8) & 255) / 255.0f;
		float b = (p.rgb & 255) / 255.0f;
		float size = Math.max(p.size, dist * 0.003f);
		float u0 = WeatherSprites.u0(spr);
		float u1 = WeatherSprites.u1(spr);
		float v0 = WeatherSprites.v0(spr);
		float v1 = WeatherSprites.v1(spr);
		float lk = dayK * p.amp;
		if (p.resting) {
			float restFade = clamp01((p.life - p.age) / 40.0f);
			float alpha = Math.min(1.0f, 0.95f * a * restFade * inten);
			float ca = (float) Math.cos(p.rot) * size;
			float sa = (float) Math.sin(p.rot) * size;
			float yy = y + 0.012f;
			float lit = (0.2f + 0.8f * lightAt((int) Math.floor(p.x), (int) Math.floor(p.z)));
			float kr = r * lit * p.amp;
			float kg = g * lit * p.amp;
			float kb = b * lit * p.amp;
			// длина вдоль (ca, sa), ширина вдоль (-sa, ca); верх спрайта = длина
			batch.vert(m, x - sa - ca, yy, z + ca - sa, u0, v1, kr, kg, kb, alpha);
			batch.vert(m, x + sa - ca, yy, z - ca - sa, u1, v1, kr, kg, kb, alpha);
			batch.vert(m, x + sa + ca, yy, z - ca + sa, u1, v0, kr, kg, kb, alpha);
			batch.vert(m, x - sa + ca, yy, z + ca + sa, u0, v0, kr, kg, kb, alpha);
			return;
		}
		float alpha = Math.min(1.0f, 0.97f * a * inten);
		float tilt = (float) Math.sin(p.tumble);
		float ct = (float) Math.cos(tilt);
		float st = (float) Math.sin(tilt);
		float pitch = 0.5f * (float) Math.sin(p.roll);
		float cpz = (float) Math.cos(pitch);
		float spz = (float) Math.sin(pitch);
		float hc = (float) Math.cos(p.rot);
		float hs = (float) Math.sin(p.rot);
		// ось длины A и ось ширины B
		float ax = hc * cpz * size;
		float ay = spz * size;
		float az = hs * cpz * size;
		float bx = -hs * ct * size;
		float by = st * size;
		float bz = hc * ct * size;
		float face = 0.7f + 0.3f * Math.abs(ct * cpz);
		float kr = r * lk * face;
		float kg = g * lk * face;
		float kb = b * lk * face;
		batch.vert(m, x - bx - ax, y - by - ay, z - bz - az, u0, v1, kr, kg, kb, alpha);
		batch.vert(m, x + bx - ax, y + by - ay, z + bz - az, u1, v1, kr, kg, kb, alpha);
		batch.vert(m, x + bx + ax, y + by + ay, z + bz + az, u1, v0, kr, kg, kb, alpha);
		batch.vert(m, x - bx + ax, y - by + ay, z - bz + az, u0, v0, kr, kg, kb, alpha);
	}

	/** Спрайт, повёрнутый лицом к камере; ang поворачивает его в плоскости экрана. */
	private void sprite(Matrix4f m, int id, float cx, float cy, float cz, float hx, float hy, float ang,
						float r, float g, float b, float a) {
		float ca = 1.0f;
		float sa = 0.0f;
		if (ang != 0.0f) {
			ca = (float) Math.cos(ang);
			sa = (float) Math.sin(ang);
		}
		float r1x = rx * ca + ux * sa;
		float r1y = ry * ca + uy * sa;
		float r1z = rz * ca + uz * sa;
		float r2x = -rx * sa + ux * ca;
		float r2y = -ry * sa + uy * ca;
		float r2z = -rz * sa + uz * ca;
		float ax = r1x * hx;
		float ay = r1y * hx;
		float az = r1z * hx;
		float bx = r2x * hy;
		float by = r2y * hy;
		float bz = r2z * hy;
		float u0 = WeatherSprites.u0(id);
		float u1 = WeatherSprites.u1(id);
		float v0 = WeatherSprites.v0(id);
		float v1 = WeatherSprites.v1(id);
		batch.vert(m, cx - ax - bx, cy - ay - by, cz - az - bz, u0, v1, r, g, b, a);
		batch.vert(m, cx + ax - bx, cy + ay - by, cz + az - bz, u1, v1, r, g, b, a);
		batch.vert(m, cx + ax + bx, cy + ay + by, cz + az + bz, u1, v0, r, g, b, a);
		batch.vert(m, cx - ax + bx, cy - ay + by, cz - az + bz, u0, v0, r, g, b, a);
	}

	/** Плоский квадрат на земле, повёрнутый на угол (ca, sa — уже умноженные на половину стороны). */
	private void quadFlat(Matrix4f m, float cx, float y, float cz, float ca, float sa,
						  float u0, float v0, float u1, float v1, float r, float g, float b, float a) {
		batch.vert(m, cx - ca + sa, y, cz - sa - ca, u0, v1, r, g, b, a);
		batch.vert(m, cx + ca + sa, y, cz + sa - ca, u1, v1, r, g, b, a);
		batch.vert(m, cx + ca - sa, y, cz + sa + ca, u1, v0, r, g, b, a);
		batch.vert(m, cx - ca - sa, y, cz - sa + ca, u0, v0, r, g, b, a);
	}

	/** Капля дождя: вытянутая полоска вдоль направления падения, голова внизу. */
	private void streak(Matrix4f m, float cx, float cy, float cz, float vx, float vy, float vz, float len,
						float halfW, float r, float g, float b, float a) {
		float l = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
		if (l < 1.0e-4f) return;
		float dx = vx / l;
		float dy = vy / l;
		float dz = vz / l;
		float px = dy * cz - dz * cy;
		float py = dz * cx - dx * cz;
		float pz = dx * cy - dy * cx;
		float pl = (float) Math.sqrt(px * px + py * py + pz * pz);
		if (pl < 1.0e-4f) return;
		float k = halfW / pl;
		px *= k;
		py *= k;
		pz *= k;
		float tx = cx - dx * len;
		float ty = cy - dy * len;
		float tz = cz - dz * len;
		int id = WeatherSprites.DROP;
		float u0 = WeatherSprites.u0(id);
		float u1 = WeatherSprites.u1(id);
		float v0 = WeatherSprites.v0(id);
		float v1 = WeatherSprites.v1(id);
		batch.vert(m, cx + px, cy + py, cz + pz, u1, v1, r, g, b, a);
		batch.vert(m, cx - px, cy - py, cz - pz, u0, v1, r, g, b, a);
		batch.vert(m, tx - px, ty - py, tz - pz, u0, v0, r, g, b, a);
		batch.vert(m, tx + px, ty + py, tz + pz, u1, v0, r, g, b, a);
	}

	/** Пакет текстурированных четырёхугольников: запускается лениво, при первой вершине. */
	private static final class TexBatch {
		private BufferBuilder buf;
		private Identifier tex;
		private boolean additive;
		private boolean armed;

		void begin(Identifier texture, boolean add) {
			end();
			tex = texture;
			additive = add;
			armed = true;
		}

		private void start() {
			Draw3d.flushActive();
			RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
			RenderSystem.setShaderTexture(0, tex);
			RenderSystem.enableBlend();
			if (additive) {
				RenderSystem.blendFunc(GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE);
			} else {
				RenderSystem.defaultBlendFunc();
			}
			RenderSystem.disableCull();
			RenderSystem.enableDepthTest();
			RenderSystem.depthMask(false);
			buf = Tessellator.getInstance().getBuffer();
			buf.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
		}

		void vert(Matrix4f m, float x, float y, float z, float u, float v, float r, float g, float b, float a) {
			if (buf == null) {
				if (!armed) return;
				start();
			}
			buf.vertex(m, x, y, z).texture(u, v).color(r, g, b, a).next();
		}

		void end() {
			armed = false;
			if (buf == null) return;
			Tessellator.getInstance().draw();
			RenderSystem.depthMask(true);
			RenderSystem.enableCull();
			RenderSystem.defaultBlendFunc();
			RenderSystem.disableBlend();
			buf = null;
		}
	}
}
