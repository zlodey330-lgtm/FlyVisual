package com.flyvisual.module.impl;

import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.flyvisual.util.Draw3d;
import com.flyvisual.util.CosmeticAnchor;
import com.flyvisual.util.WingModels;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import org.joml.Vector3f;

/**
 * Крылья на спине. У каждого вида свой характер движения: ангельские плавные, драконьи тяжёлые,
 * демонические пружинистые, механические раскрываются по очереди как сервоприводы, огненные трепещут, и так далее.
 * Всё считается от сглаженных состояний (на земле, в воздухе, скорость бега, падение, приседание),
 * поэтому при беге и прыжках ничего не дёргается. Видны только тебе и только в третьем лице.
 */
public class WingsModule extends Module {
	private final DoubleSetting kind = addChoice("Wings", 0, WingModels.NAMES);
	private static final float FLAP_SPEED = 9.0f;

	private final Draw3d solid = new Draw3d(false);
	private final Draw3d glass = new Draw3d(true);
	private final Draw3d addi = new Draw3d(true, true);

	// Сглаженные состояния движения
	private float air;
	private float airT;
	private float runK;
	private float trail;
	private float vyS;
	private float sneakF;
	private float open = 0.8f;
	private float openV;
	private float phase;
	private long lastNanos;
	private float spawnAcc;
	private final java.util.Random rnd = new java.util.Random();
	private boolean wasSneakInit;
	private float gear;
	private float fT;
	private float fLight;
	private WingModels.Wing fWing;
	private Draw3d fDrawer;
	private WorldRenderContext fCtx;
	private Vec3d fCam;
	private boolean fSpawn;
	private int fSpawned;
	private float fCalm;
	private float fAir;
	private float fRun;
	private float fFall;
	private float fWaveK;
	private float fFlap;
	private float fSneak;

	public static WingsModule INSTANCE;

	public WingsModule() {
		super("Wings", "Animated wings on your back");
		INSTANCE = this;
		WorldRenderEvents.AFTER_ENTITIES.register(com.flyvisual.util.Guard.afterEntities("WingsModule", this::render));
	}

	private void render(WorldRenderContext context) {
		if (!isEnabled()) return;
		try {
			draw(context);
		} catch (Throwable t) {
			try {
				solid.flush();
				glass.flush();
				addi.flush();
			} catch (Throwable ignored) {
			}
			setEnabled(false);
		}
	}

	private static float clamp01(float v) {
		return v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);
	}

	private static float smooth(float t) {
		t = clamp01(t);
		return t * t * (3.0f - 2.0f * t);
	}

	private static float chase(float cur, float target, float rate, float dt) {
		return cur + (target - cur) * (1.0f - (float) Math.exp(-rate * dt));
	}

	private static float hash(int a, int b) {
		int h = a * 374761393 + b * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFFFF) / (float) 0x1000000;
	}

	private void draw(WorldRenderContext context) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity player = mc.player;
		MatrixStack ms = context.matrixStack();
		if (player == null || context.world() == null || ms == null) return;

		long now = System.nanoTime();
		float dt = lastNanos == 0 ? 0.016f : Math.min(0.05f, (now - lastNanos) / 1.0e9f);
		lastNanos = now;
		float t = (float) ((now / 1.0e9) % 4096.0);

		WingModels.Wing wing = WingModels.get(kind.getInt());

		// ---------- Состояния движения (всегда, чтобы при смене вида ничего не прыгало) ----------
		Vec3d vel = player.getVelocity();
		boolean grounded = player.isOnGround() || player.isClimbing() || player.isTouchingWater();
		airT = grounded ? 0.0f : airT + dt;
		float airTarget = airT > 0.12f ? 1.0f : 0.0f;
		air = chase(air, airTarget, airTarget > air ? 9.0f : 6.0f, dt);

		float horiz = (float) Math.hypot(vel.x, vel.z);
		float runTarget = smooth((horiz - 0.04f) / 0.22f);
		runK = chase(runK, runTarget, 6.0f, dt);
		trail = chase(trail, runTarget, 2.2f, dt);
		vyS = chase(vyS, (float) vel.y, 9.0f, dt);
		float rise = clamp01(vyS / 0.4f) * air;
		float fall = clamp01((-vyS - 0.1f) / 0.5f) * air;
		boolean sneak = player.isInSneakingPose();
		sneakF = chase(sneakF, sneak ? 1.0f : 0.0f, 12.0f, dt);
		if (!wasSneakInit) {
			sneakF = sneak ? 1.0f : 0.0f;
			wasSneakInit = true;
		}

		// Раскрытие: на земле по-разному в покое и при беге, в воздухе полностью
		float groundOpen = wing.openIdle + (wing.openRun - wing.openIdle) * runK;
		float openTarget = groundOpen + (1.0f - groundOpen) * air - 0.15f * sneakF;
		if (wing.springy) {
			// Пружина с небольшим «перелётом»: резко распахиваются и чуть качнутся
			openV += ((openTarget - open) * 70.0f - openV * 7.5f) * dt;
			open += openV * dt;
			open = Math.max(0.0f, Math.min(1.15f, open));
		} else {
			open = chase(open, openTarget, 6.0f, dt);
		}

		phase += dt * FLAP_SPEED * wing.flapRate * (0.3f + 0.7f * air) * (1.0f + 0.6f * rise);
		gear += dt * (30.0f + 220.0f * air + 140.0f * runK);
		if (gear > 36000.0f) gear -= 36000.0f;

		if (mc.options.getPerspective().isFirstPerson() || player.isSpectator()) return;
		if (player.isFallFlying() || player.isSwimming() || player.isCrawling() || player.isSleeping()) return;
		if (player.isInvisible()) return;

		float td = context.tickDelta();
		Vec3d pp = player.getLerpedPos(td);
		float bodyYaw = MathHelper.lerpAngleDegrees(td, player.prevBodyYaw, player.bodyYaw);
		float limb = player.limbAnimator.getPos(td);

		float light;
		if (wing.glow) {
			light = 1.0f;
		} else {
			BlockPos bp = BlockPos.ofFloored(pp.x, pp.y + 1.1, pp.z);
			int sky = context.world().getLightLevel(LightType.SKY, bp);
			int blk = context.world().getLightLevel(LightType.BLOCK, bp);
			float level = Math.max(blk, sky * context.world().getSkyBrightness(1.0f)) / 15.0f;
			light = 0.5f + 0.5f * clamp01(level);
		}

		// ---------- Общая поза крыла (градусы) ----------
		float calm = 1.0f - air;
		float idle = (float) Math.sin(t * wing.idleFreq) * wing.idleAmp * calm * (1.0f - 0.6f * runK);
		float flapS = (float) Math.sin(phase) + wing.flapSkew * (float) Math.sin(2.0f * phase - 1.0f);
		float flap = flapS * wing.flapAmp * air * (1.0f - 0.45f * fall);
		float extraUp = 0.0f;
		float extraSweep = 0.0f;

		switch (wing.anim) {
			case WingModels.MECH -> {
				// Раз в несколько секунд сервоприводы «сбрасывают пар»: короткий рывок раскрытия
				float c = (t % 3.8f) - 3.2f;
				float vent = c > 0.0f ? (float) Math.pow(Math.sin(Math.PI * clamp01(c / 0.6f)), 2.0) : 0.0f;
				extraUp += 9.0f * vent * calm * (1.0f - runK);
				extraSweep -= 10.0f * vent * calm * (1.0f - runK);
				extraSweep -= 8.0f * fall;
			}
			case WingModels.DEMON -> {
				// Редкое дёрганье крыльев в покое, как у настороженного существа
				float c = (t % 5.5f) - 5.0f;
				float tw = c > 0.0f ? (float) Math.pow(Math.sin(Math.PI * clamp01(c / 0.5f)), 2.0) : 0.0f;
				extraUp += 7.0f * tw * calm * (1.0f - runK);
			}
			case WingModels.SHADOW -> extraSweep += 10.0f * trail * calm;
			case WingModels.EAGLE -> {
				// Орёл время от времени встряхивает перья
				float c = (t % 6.5f) - 6.0f;
				float ruffle = c > 0.0f ? (float) Math.pow(Math.sin(Math.PI * clamp01(c / 0.45f)), 2.0) : 0.0f;
				extraUp += 6.0f * ruffle * calm * (1.0f - runK);
			}
			default -> {
			}
		}

		float up = wing.restUp + idle + flap + extraUp + wing.glide * fall + wing.liftJump * rise
				+ wing.upRun * runK * calm - 14.0f * sneakF;
		float sweepBase = wing.restSweep + wing.sweepRun * runK * calm + 12.0f * sneakF + extraSweep - 6.0f * fall;
		float sway = (float) Math.sin(limb * 0.6662f) * wing.stepSway * runK * calm;

		WingDraw d = new WingDraw();
		d.drawer = wing.additive ? addi : (wing.translucent ? glass : solid);

		Vec3d cam = context.camera().getPos();
		ms.push();
		ms.translate(pp.x - cam.x, pp.y - cam.y, pp.z - cam.z);
		ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
		// Привязка к корпусу по настоящим числам модели (в приседе тело опускается и наклоняется вокруг плеч)
		CosmeticAnchor.body(ms, CosmeticAnchor.crouching(player));
		// Старый вид подогнан под чуть более высокий центр груди; отступ от спины, чтобы крылья не проходили сквозь тело
		ms.translate(0.0, CosmeticAnchor.LEGACY_UP, -0.05 - wing.back);

		fT = t;
		fWing = wing;
		fDrawer = d.drawer;
		fCtx = context;
		fCam = cam;
		fLight = light;
		fCalm = calm;
		fAir = air;
		fRun = runK;
		fFall = fall;
		fFlap = flap;
		fSneak = sneakF;
		fSpawn = spawnAcc >= 1.0f;
		spawnAcc = Math.min(3.0f, spawnAcc + dt * particleRate(wing.anim, runK, air));
		fSpawned = 0;
		fOpenNow = open;
		fPhaseNow = phase;

		// Пластина на спине: из неё растут крылья
		if (wing.mount != null) {
			ms.push();
			ms.translate(0.0, wing.mountY, wing.mountZ);
			ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-4.0f * sneakF));
			wing.mount.draw(ms, d.drawer, light, wing.alpha);
			ms.pop();
		}

		for (int side = 0; side < 2; side++) {
			ms.push();
			ms.scale(side == 0 ? 1.0f : -1.0f, 1.0f, 1.0f);
			ms.translate(wing.rootX, wing.rootY, wing.rootZ);
			float sw = sweepBase + (side == 0 ? sway : -sway) + flap * 0.12f;
			ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sw));
			ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(up));
			for (int r : wing.roots) {
				drawPart(wing.parts.get(r), ms);
			}
			ms.pop();
		}
		ms.pop();
		d.drawer.flush();
	}

	private float fOpenNow;
	private float fPhaseNow;

	/** Рисует часть и все её дочерние (рука -> предплечье -> пальцы -> перепонки). */
	private void drawPart(WingModels.Part p, MatrixStack ms) {
		WingModels.Wing wing = fWing;
		float t = fT;
		float open = fOpenNow;
		float phase = fPhaseNow;
		float rank = p.rank >= 0 ? p.rank : Math.min(7, p.idx);
		float pe;
		if (wing.stagger > 0.0f) {
			float den = Math.max(0.2f, 1.0f - rank * wing.stagger);
			pe = smooth((open - rank * wing.stagger) / den);
		} else {
			pe = Math.min(1.15f, open);
		}
		float base;
		if (!Float.isNaN(p.foldAng)) {
			base = p.foldAng + (p.spread - p.foldAng) * pe;
		} else {
			base = p.folds ? p.spread * (wing.foldK + (1.0f - wing.foldK) * pe) : p.spread;
		}

		// Волна по крылу: части с большим lag отстают
		float wave = 0.0f;
		if (p.weight > 0.0f) {
			wave = (float) Math.sin(phase - 0.6f - p.lag * 1.3f) * wing.flapAmp * wing.flexAmp * fAir
					+ (float) Math.sin(t * wing.idleFreq - p.lag * 1.5f) * wing.idleAmp * 0.8f * fCalm;
			wave *= p.weight;
		}
		float rot = base + wave;
		float sc = 1.0f;
		float alpha = wing.alpha * p.alpha;
		float bobY = 0.0f;
		float swingY = 0.0f;

		if (p.flicker > 0.0f) {
			float ph = p.idx * 1.7f;
			float n = (float) (0.6 * Math.sin(t * 7.1f + ph) + 0.4 * Math.sin(t * 12.3f + ph * 1.7f));
			if (wing.anim == WingModels.FIRE) {
				rot += n * 3.2f * p.flicker * (1.0f + 0.8f * fRun + 0.4f * fAir);
				sc = 1.0f + 0.05f * p.flicker * (float) Math.sin(t * 9.0f + ph * 1.3f) + 0.05f * fRun;
			} else if (wing.anim == WingModels.ENERGY) {
				float pulse = 0.65f + 0.35f * (0.5f + 0.5f * (float) Math.sin(t * 3.2f - p.idx * 0.9f));
				float g = hash((int) Math.floor(t * 14.0f), p.idx);
				alpha *= pulse * (g > 0.94f ? 0.35f : 1.0f);
				rot += n * 0.6f;
			} else if (wing.anim == WingModels.MECH) {
				// Сопло: разгорается на бегу и в воздухе
				sc = 0.55f + 0.5f * Math.min(1.0f, fRun * 0.7f + fAir) + 0.08f * (float) Math.sin(t * 40.0f + ph);
			} else {
				alpha *= 0.75f + 0.25f * (0.5f + 0.5f * (float) Math.sin(t * 5.0f + p.idx));
			}
		}
		if (wing.anim == WingModels.CRYSTAL && p.bob == 0.0f) {
			rot += 1.2f * (float) Math.sin(t * 5.0f + p.idx * 1.3f);
		}
		if (wing.anim == WingModels.BONE && p.weight > 0.0f) {
			// Костяные слегка подрагивают и поскрипывают при движении
			rot += 1.1f * (float) Math.sin(t * 31.0f + p.idx * 2.3f) * (0.25f + 0.75f * Math.max(fAir, fRun));
		}
		if (p.bob > 0.0f) {
			bobY = p.bob * (float) Math.sin(t * 1.3f + p.lag) * (1.0f + 0.8f * fRun);
			swingY = p.swing * (float) Math.sin(t * 1.1f + p.lag * 0.7f);
		}

		ms.push();
		ms.translate(p.ox, p.oy + bobY, p.oz);
		ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rot));
		if (swingY != 0.0f) ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(swingY));
		if (p.spin != 0.0f) ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(gear * p.spin));
		ms.push();
		if (sc != 1.0f) ms.scale(sc, sc, 1.0f);
		if (p.squash) ms.scale(1.0f, 0.1f + 0.9f * clamp01(pe), 1.0f);
		p.mesh.draw(ms, fDrawer, p.emissive ? 1.0f : fLight, alpha);
		ms.pop();

		if (fSpawn && fSpawned < 2 && p.tipX > 0.0f && rnd.nextInt(5) == 0) {
			Vector3f v = new Vector3f(p.tipX * (0.7f + 0.3f * rnd.nextFloat()), p.tipY * 0.5f, 0.0f)
					.mulPosition(ms.peek().getPositionMatrix());
			spawnParticle(fCtx, wing.anim, v.x + fCam.x, v.y + fCam.y, v.z + fCam.z);
			fSpawned++;
			spawnAcc -= 1.0f;
			fSpawn = spawnAcc >= 1.0f;
		}
		int[] kids = wing.children[p.idx];
		for (int k : kids) {
			drawPart(wing.parts.get(k), ms);
		}
		ms.pop();
	}

	/** Обёртка, чтобы не плодить локальные переменные в лямбдах. */
	private static final class WingDraw {
		Draw3d drawer;
	}

	/** Частиц в секунду для вида крыльев. */
	private static float particleRate(int anim, float run, float air) {
		return switch (anim) {
			case WingModels.FIRE -> 16.0f + 14.0f * run + 8.0f * air;
			case WingModels.SHADOW -> 6.0f + 6.0f * run;
			case WingModels.ENERGY -> 6.0f + 6.0f * air;
			case WingModels.MAGIC -> 7.0f;
			case WingModels.MYSTIC -> 4.0f + 4.0f * air;
			case WingModels.CRYSTAL -> 3.5f;
			case WingModels.MECH -> 1.5f;
			case WingModels.DRAGONFLY -> 3.0f;
			case WingModels.BONE -> 2.5f;
			default -> 0.0f;
		};
	}

	private void spawnParticle(WorldRenderContext context, int anim, double x, double y, double z) {
		ParticleEffect type;
		double vy = 0.0;
		switch (anim) {
			case WingModels.FIRE -> {
				type = rnd.nextInt(3) == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME;
				vy = 0.012;
			}
			case WingModels.SHADOW -> {
				type = ParticleTypes.PORTAL;
				vy = 0.0;
			}
			case WingModels.ENERGY, WingModels.MYSTIC -> {
				type = ParticleTypes.END_ROD;
				vy = 0.004;
			}
			case WingModels.MAGIC -> type = ParticleTypes.WITCH;
			case WingModels.CRYSTAL -> {
				type = ParticleTypes.SNOWFLAKE;
				vy = -0.01;
			}
			case WingModels.MECH -> type = ParticleTypes.ELECTRIC_SPARK;
			case WingModels.DRAGONFLY -> {
				type = ParticleTypes.END_ROD;
				vy = -0.004;
			}
			case WingModels.BONE -> {
				type = ParticleTypes.SOUL;
				vy = 0.006;
			}
			default -> {
				return;
			}
		}
		context.world().addParticle(type, x, y, z, (rnd.nextDouble() - 0.5) * 0.01, vy, (rnd.nextDouble() - 0.5) * 0.01);
	}

	/** Превью для карточки: те же крылья, поза и анимация, что в игре. airK 0 = покой, 1 = полёт (взмахи). */
	public static void previewDraw(MatrixStack ms, int index, float t, float airK) {
		WingsModule me = INSTANCE;
		if (me != null) me.previewImpl(ms, index, t, airK);
	}

	private void previewImpl(MatrixStack ms, int index, float tt, float airK) {
		WingModels.Wing wing = WingModels.get(index);
		float openTarget = wing.openIdle + (1.0f - wing.openIdle) * airK;
		float ph = tt * FLAP_SPEED * wing.flapRate * (0.3f + 0.7f * airK);
		float calm = 1.0f - airK;
		float idle = (float) Math.sin(tt * wing.idleFreq) * wing.idleAmp * calm;
		float flapS = (float) Math.sin(ph) + wing.flapSkew * (float) Math.sin(2.0f * ph - 1.0f);
		float flapV = flapS * wing.flapAmp * airK;
		Draw3d drawer = wing.additive ? addi : (wing.translucent ? glass : solid);
		fT = tt;
		fWing = wing;
		fDrawer = drawer;
		fCtx = null;
		fCam = null;
		fLight = 1.0f;
		fCalm = calm;
		fAir = airK;
		fRun = 0.0f;
		fFall = 0.0f;
		fFlap = flapV;
		fSneak = 0.0f;
		fSpawn = false;
		fSpawned = 0;
		fOpenNow = openTarget;
		fPhaseNow = ph;
		gear = (tt * (30.0f + 220.0f * airK)) % 36000.0f;
		float up = wing.restUp + idle + flapV;
		float sweepBase = wing.restSweep;

		ms.push();
		CosmeticAnchor.body(ms, false);
		ms.translate(0.0, CosmeticAnchor.LEGACY_UP, -0.05 - wing.back);
		if (wing.mount != null) {
			ms.push();
			ms.translate(0.0, wing.mountY, wing.mountZ);
			wing.mount.draw(ms, drawer, 1.0f, wing.alpha);
			ms.pop();
		}
		for (int side = 0; side < 2; side++) {
			ms.push();
			ms.scale(side == 0 ? 1.0f : -1.0f, 1.0f, 1.0f);
			ms.translate(wing.rootX, wing.rootY, wing.rootZ);
			ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sweepBase + flapV * 0.12f));
			ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(up));
			for (int r : wing.roots) {
				drawPart(wing.parts.get(r), ms);
			}
			ms.pop();
		}
		ms.pop();
		drawer.flush();
	}
}
