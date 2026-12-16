package com.flyvisual.module.impl;

import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.flyvisual.module.ModuleManager;
import com.flyvisual.util.CharacterDraw;
import com.flyvisual.util.CharacterModel;
import com.flyvisual.util.Characters;
import com.flyvisual.util.CosmeticAnchor;
import com.flyvisual.util.Draw3d;
import com.flyvisual.util.EmotePoses;
import com.flyvisual.util.VoxelHuman;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;

import java.io.InputStream;

/**
 * Свой скин персонажа с настраиваемым размером. Работает только у тебя на экране (F5 и инвентарь),
 * другие игроки видят твой обычный скин. В воксельном режиме персонаж собирается из кубиков.
 */
public class SkinModule extends Module {
	public static SkinModule INSTANCE;

	private static final String[] NAMES = {"Мальчишка в кепке", "Пухляш", "Папа", "Космонавт", "Ниндзя", "Студент", "Байкер"};
	private static final String[] FILES = {"boy", "puffy", "dad", "astro", "ninja", "student", "biker"};
	private static final Identifier[] TEX = new Identifier[FILES.length];

	private final DoubleSetting type = addChoice("Тип скина", 1, "Пиксельные скины", "3D-персонажи");
	private final DoubleSetting character = addChoice("3D-персонаж", 0, Characters.NAMES);
	private final DoubleSetting charSize = addSetting("Размер персонажа", 1.0, 0.5, 1.5, 0.05);
	private final DoubleSetting skin = addChoice("Скин", 0, NAMES);
	private final DoubleSetting size = addSetting("Размер модели", 0.6, 0.3, 1.2, 0.05);
	private final DoubleSetting voxel = addToggle("Воксельная модель", true);

	private final Draw3d solid = new Draw3d(false);
	private VoxelHuman model;
	private int builtSkin = -1;
	private boolean loadFailed;
	private float lightFactor = 1.0f;
	private float lightTimer;

	// Состояние 3D-персонажа (плавные переходы между позами)
	private float skyK = 1.0f;
	private float swimK;
	private float useK;
	private int useKindNow;
	private float airK;
	private float runK;
	private float sneakK;
	private long lastNanos;
	private final long t0 = System.nanoTime();
	private final float[] emoteP = new float[18];
	private final float[] emoteRoot = new float[4];
	private final CharacterDraw.Env env = new CharacterDraw.Env();
	private int charFailedKey = -1;

	public SkinModule() {
		super("Custom Skin", "Changes your skin and size");
		INSTANCE = this;
		WorldRenderEvents.AFTER_ENTITIES.register(com.flyvisual.util.Guard.afterEntities("SkinModule", this::render));
	}

	@Override
	protected boolean enabledByDefault() {
		return false;
	}

	private int skinIndex() {
		return Math.max(0, Math.min(FILES.length - 1, skin.getInt()));
	}

	public Identifier texture() {
		int i = skinIndex();
		if (TEX[i] == null) {
			TEX[i] = new Identifier("flyvisual", "textures/skins/" + FILES[i] + ".png");
		}
		return TEX[i];
	}

	public float scale() {
		return charMode() ? 1.0f : size.getFloat();
	}

	/** Выбраны 3D-персонажи (иначе пиксельные скины). */
	public boolean charMode() {
		return type.getInt() == 1;
	}

	/** Нужна ли подмена текстуры обычного скина (только для пиксельных скинов). */
	public boolean pngMode() {
		return !charMode();
	}

	private int charKey() {
		return character.getInt() * 4 + CharacterDraw.style();
	}

	@Override
	public void onDisable() {
		CosmeticAnchor.backExtra = 0.0f;
		CosmeticAnchor.headExtra = 0.0f;
		CosmeticAnchor.shoulderExtra = 0.0f;
	}

	/** Читает скин в массив ARGB 64x64. */
	private int[] loadPixels(Identifier id) {
		try (InputStream in = MinecraftClient.getInstance().getResourceManager().getResource(id).orElseThrow().getInputStream();
			 NativeImage img = NativeImage.read(in)) {
			if (img.getWidth() != 64 || img.getHeight() != 64) return null;
			int[] px = new int[64 * 64];
			for (int y = 0; y < 64; y++) {
				for (int x = 0; x < 64; x++) {
					int c = img.getColor(x, y); // ABGR
					int a = (c >>> 24) & 0xFF;
					int b = (c >> 16) & 0xFF;
					int g = (c >> 8) & 0xFF;
					int r = c & 0xFF;
					px[y * 64 + x] = (a << 24) | (r << 16) | (g << 8) | b;
				}
			}
			return px;
		} catch (Throwable t) {
			return null;
		}
	}

	private boolean ensureModel() {
		int i = skinIndex();
		if (model != null && builtSkin == i) return true;
		if (loadFailed && builtSkin == i) return false;
		builtSkin = i;
		int[] px = loadPixels(texture());
		if (px == null) {
			loadFailed = true;
			model = null;
			return false;
		}
		loadFailed = false;
		model = new VoxelHuman(px);
		return true;
	}

	/** Рисуем ли мы твоего персонажа сами (вместо обычной модели). */
	public boolean voxelActive(net.minecraft.entity.Entity entity) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!isEnabled() || entity != mc.player || mc.player == null) return false;
		if (mc.currentScreen instanceof InventoryScreen) return false;
		// Обычные эмоции управляют ванильной моделью: на их время показываем её. Эксклюзивные эмоции мы проигрываем сами.
		com.flyvisual.module.impl.EmoteModule em = ModuleManager.emotes();
		if (em != null && em.isPlaying() && !em.premiumActive()) return false;
		EntityPose pose = entity.getPose();
		if (charMode()) {
			if (charFailedKey == charKey()) return false;
			if (pose != EntityPose.STANDING && pose != EntityPose.CROUCHING && pose != EntityPose.SWIMMING) return false;
			return !mc.player.hasVehicle();
		}
		if (!voxel.getBool()) return false;
		if (pose != EntityPose.STANDING && pose != EntityPose.CROUCHING) return false;
		return ensureModel();
	}

	/** Поправки привязок косметики под фигуру выбранного персонажа (или нули, если рисуется обычная модель). */
	private void updateAnchors(MinecraftClient mc) {
		float b = 0.0f;
		float h = 0.0f;
		float sh = 0.0f;
		try {
			if (isEnabled() && charMode() && mc.player != null && voxelActive(mc.player)) {
				CharacterModel cm = CharacterDraw.model(character.getInt(), CharacterDraw.style());
				float k = cm.fit * charSize.getFloat();
				b = cm.backExtra * k;
				h = cm.headExtra * k;
				sh = cm.shoulderExtra * k;
			}
		} catch (Throwable ignored) {
		}
		CosmeticAnchor.backExtra = b;
		CosmeticAnchor.headExtra = h;
		CosmeticAnchor.shoulderExtra = sh;
	}

	private static float smoothTo(float v, float target, float rate, float dt) {
		return v + (target - v) * Math.min(1.0f, dt * rate);
	}

	private static float[] rotY(float x, float y, float z, float deg) {
		double a = Math.toRadians(deg);
		float c = (float) Math.cos(a);
		float sn = (float) Math.sin(a);
		return new float[]{x * c + z * sn, y, -x * sn + z * c};
	}

	/** Свет для стиля Shader в системе модели: солнце или луна по времени мира, небо, камера. */
	private void fillEnv(ClientWorld world, float td, Vec3d pos, Vec3d cam, float bodyYaw) {
		double ang = world.getSkyAngle(td) * Math.PI * 2.0;
		float sx = (float) -Math.sin(ang);
		float sy = (float) Math.cos(ang);
		float sz = 0.18f;
		boolean day = sy > -0.12f;
		if (!day) {
			sx = -sx;
			sy = -sy;
		}
		float h = Math.abs(sy);
		float low = 1.0f - Voxels_smooth(0.05f, 0.45f, h);
		float rain = world.isRaining() ? 0.55f : 1.0f;
		float lenS = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
		float[] L = rotY(sx / lenS, sy / lenS, sz / lenS, bodyYaw);
		env.lx = L[0];
		env.ly = L[1];
		env.lz = L[2];
		float strength;
		if (day) {
			env.sunR = 1.0f;
			env.sunG = 0.96f - 0.4f * low;
			env.sunB = 0.88f - 0.58f * low;
			strength = (0.55f + 0.45f * (1.0f - low)) * Voxels_smooth(-0.12f, 0.12f, sy);
			env.ambR = 0.60f + 0.2f * low;
			env.ambG = 0.70f - 0.08f * low;
			env.ambB = 0.88f - 0.28f * low;
		} else {
			env.sunR = 0.42f;
			env.sunG = 0.56f;
			env.sunB = 0.95f;
			strength = 0.42f;
			env.ambR = 0.30f;
			env.ambG = 0.38f;
			env.ambB = 0.62f;
		}
		float k = strength * rain * skyK;
		env.sunR *= k;
		env.sunG *= k;
		env.sunB *= k;
		float vx = (float) (cam.x - pos.x);
		float vy = (float) (cam.y - (pos.y + 1.0));
		float vz = (float) (cam.z - pos.z);
		float vl = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
		if (vl < 1.0e-4f) {
			vl = 1.0f;
			vz = 1.0f;
		}
		float[] V = rotY(vx / vl, vy / vl, vz / vl, bodyYaw);
		env.vx = V[0];
		env.vy = V[1];
		env.vz = V[2];
	}

	private static float Voxels_smooth(float e0, float e1, float x) {
		float t = Math.max(0.0f, Math.min(1.0f, (x - e0) / (e1 - e0)));
		return t * t * (3.0f - 2.0f * t);
	}

	/** Рисует 3D-персонажа: общая система поз и три стиля (Voxel, HD, Shader). */
	private void renderCharacter(WorldRenderContext context, MinecraftClient mc, ClientPlayerEntity player, ClientWorld world, MatrixStack matrices) {
		int id = character.getInt();
		int style = CharacterDraw.style();
		int key = charKey();
		try {
			CharacterModel cm = CharacterDraw.model(id, style);
			long now = System.nanoTime();
			float dt = lastNanos == 0 ? 0.016f : Math.max(0.0f, Math.min(0.1f, (now - lastNanos) / 1.0e9f));
			lastNanos = now;
			float td = context.tickDelta();
			Vec3d pos = player.getLerpedPos(td);
			Vec3d cam = context.camera().getPos();
			float bodyYaw = MathHelper.lerpAngleDegrees(td, player.prevBodyYaw, player.bodyYaw);
			float headYaw = MathHelper.lerpAngleDegrees(td, player.prevHeadYaw, player.headYaw);
			float pitch = MathHelper.lerp(td, player.prevPitch, player.getPitch());

			boolean swimming = player.getPose() == EntityPose.SWIMMING;
			swimK = smoothTo(swimK, swimming ? 1.0f : 0.0f, 9.0f, dt);
			boolean grounded = player.isOnGround() || swimming || player.isClimbing() || player.isTouchingWater();
			airK = smoothTo(airK, grounded ? 0.0f : 1.0f, 10.0f, dt);
			runK = smoothTo(runK, player.isSprinting() ? 1.0f : 0.0f, 6.0f, dt);
			sneakK = smoothTo(sneakK, player.isInSneakingPose() && !swimming ? 1.0f : 0.0f, 14.0f, dt);
			boolean using = player.isUsingItem();
			useK = smoothTo(useK, using ? 1.0f : 0.0f, 14.0f, dt);
			boolean mainRight = player.getMainArm() == Arm.RIGHT;
			if (using) {
				useKindNow = useKindOf(player);
				if (player.getActiveHand() == Hand.OFF_HAND) mainRight = !mainRight;
			}

			cm.time = (now - t0) / 1.0e9f;
			cm.headYaw = MathHelper.wrapDegrees(headYaw - bodyYaw);
			cm.headPitch = pitch;
			cm.limbPos = player.limbAnimator.getPos(td);
			cm.limbSpeed = player.limbAnimator.getSpeed(td);
			cm.swing = player.getHandSwingProgress(td);
			cm.sneak = sneakK;
			cm.swim = swimK;
			cm.use = useK > 0.02f ? useK : 0.0f;
			cm.useKind = useKindNow;
			cm.air = airK;
			cm.vy = (float) player.getVelocity().y;
			cm.run = runK;
			cm.mainRight = mainRight;

			com.flyvisual.module.impl.EmoteModule em = ModuleManager.emotes();
			boolean prem = em != null && em.premiumActive();
			int emoteK = 0;
			float emoteT = 0.0f;
			float emoteF = 0.0f;
			if (prem) {
				emoteK = em.current() - com.flyvisual.module.impl.EmoteModule.PREMIUM;
				emoteT = em.premiumTime();
				emoteF = em.premiumStrength();
				EmotePoses.sample(emoteK, emoteT, emoteP, emoteRoot);
				for (int i = 0; i < 18; i++) emoteP[i] *= emoteF;
				cm.custom = emoteP;
			} else {
				cm.custom = null;
			}

			lightTimer -= dt;
			if (lightTimer <= 0.0f) {
				lightTimer = 0.25f;
				BlockPos bp = BlockPos.ofFloored(pos.x, pos.y + 1.0, pos.z);
				int sky = world.getLightLevel(LightType.SKY, bp);
				int blk = world.getLightLevel(LightType.BLOCK, bp);
				float level = Math.max(blk, sky * world.getSkyBrightness(1.0f)) / 15.0f;
				float target = 0.5f + 0.5f * Math.max(0.0f, Math.min(1.0f, level));
				lightFactor += (target - lightFactor) * 0.5f;
				skyK += ((sky / 15.0f) - skyK) * 0.5f;
			}
			if (style >= 2) fillEnv(world, td, pos, cam, bodyYaw);

			matrices.push();
			matrices.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
			if (prem) com.flyvisual.module.impl.EmoteModule.rootTransform(matrices, emoteK, emoteT, emoteF);
			float s = CosmeticAnchor.U * charSize.getFloat() * cm.fit;
			matrices.scale(s, s, s);
			CharacterDraw.draw(cm, style, matrices, lightFactor, env, s);
			matrices.pop();
		} catch (Throwable t) {
			// Если что-то пошло не так, возвращаем обычную модель для этого персонажа и стиля
			charFailedKey = key;
			try {
				com.flyvisual.fpsboost.FpsBoostInit.LOGGER.warn("FlyVisual: 3D-персонаж отключён из-за ошибки", t);
			} catch (Throwable ignored) {
			}
		}
	}

	private static int useKindOf(ClientPlayerEntity player) {
		try {
			String n = player.getActiveItem().getUseAction().name();
			return switch (n) {
				case "EAT", "DRINK" -> 1;
				case "BOW", "CROSSBOW" -> 2;
				case "BLOCK" -> 3;
				case "SPYGLASS", "TOOT_HORN" -> 4;
				default -> 5;
			};
		} catch (Throwable t) {
			return 5;
		}
	}

	private void render(WorldRenderContext context) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity player = mc.player;
		ClientWorld world = context.world();
		MatrixStack matrices = context.matrixStack();
		if (player == null || world == null || matrices == null) return;
		updateAnchors(mc);
		if (mc.options.getPerspective().isFirstPerson()) return;
		if (!voxelActive(player)) return;
		if (charMode()) {
			renderCharacter(context, mc, player, world, matrices);
			return;
		}
		try {
			float td = context.tickDelta();
			Vec3d pos = player.getLerpedPos(td);
			Vec3d cam = context.camera().getPos();
			float bodyYaw = MathHelper.lerpAngleDegrees(td, player.prevBodyYaw, player.bodyYaw);
			float headYaw = MathHelper.lerpAngleDegrees(td, player.prevHeadYaw, player.headYaw);
			float pitch = MathHelper.lerp(td, player.prevPitch, player.getPitch());

			model.headYaw = MathHelper.wrapDegrees(headYaw - bodyYaw);
			model.headPitch = pitch;
			model.limbPos = player.limbAnimator.getPos(td);
			model.limbSpeed = player.limbAnimator.getSpeed(td);
			model.swing = player.getHandSwingProgress(td);
			model.sneak = player.isInSneakingPose() ? 1.0f : 0.0f;

			lightTimer -= 0.016f;
			if (lightTimer <= 0.0f) {
				lightTimer = 0.25f;
				BlockPos bp = BlockPos.ofFloored(pos.x, pos.y + 1.0, pos.z);
				int sky = world.getLightLevel(LightType.SKY, bp);
				int blk = world.getLightLevel(LightType.BLOCK, bp);
				float level = Math.max(blk, sky * world.getSkyBrightness(1.0f)) / 15.0f;
				float target = 0.5f + 0.5f * Math.max(0.0f, Math.min(1.0f, level));
				lightFactor += (target - lightFactor) * 0.5f;
			}

			matrices.push();
			matrices.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
			float s = scale();
			matrices.scale(s, s, s);
			model.draw(matrices, solid, lightFactor);
			matrices.pop();
			solid.flush();
		} catch (Throwable t) {
			try {
				solid.flush();
			} catch (Throwable ignored) {
			}
			// Если что-то пошло не так, возвращаем обычную модель
			voxel.set(0.0);
		}
	}
}
