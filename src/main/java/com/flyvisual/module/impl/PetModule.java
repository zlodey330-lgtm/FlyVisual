package com.flyvisual.module.impl;

import com.flyvisual.hud.Notifications;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.flyvisual.util.Draw3d;
import com.flyvisual.util.ImagePets;
import com.flyvisual.util.PetRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.LightType;

/**
 * Питомец-компаньон: свой реалистичный питомец (дракончик, призрак, огонёк, пантера и воксельные зверьки),
 * который рисуется только у тебя на экране и плавно ходит или летает рядом. Это не моб из Minecraft:
 * нет сущности, ИИ и сетевых пакетов, поэтому он не лагает и другие игроки его не видят.
 * <p>
 * Два формата: 3D-модель или плоская картинка (PNG, JPG и т.д. из папки flyvisual/pets).
 */
public class PetModule extends Module {
	private final DoubleSetting pet = addChoice("Pet", 0, PetRenderer.NAMES);
	private final DoubleSetting size = addSetting("Size", 1.0, 0.5, 2.0, 0.1);
	private final DoubleSetting distance = addSetting("Pet distance", 1.6, 0.8, 4.0, 0.2);
	private final DoubleSetting side = addChoice("Side", 0, "Справа", "Слева");
	private final DoubleSetting format = addChoice("Формат", 0, "3D модель", "Картинка");
	private final String[] imageLabels = emptyLabels();
	private final DoubleSetting image = addChoice("Картинка", 0, imageLabels);
	@SuppressWarnings("unused")
	private final DoubleSetting openFolderButton = addButton("Открыть папку с картинками", this::openImageFolder);
	@SuppressWarnings("unused")
	private final DoubleSetting rescanButton = addButton("Обновить список картинок", () -> rescanImages(true));

	private final Draw3d solid = new Draw3d(false);
	private final Draw3d glass = new Draw3d(true);

	private boolean placed;
	private ClientWorld lastWorld;
	private double px;
	private double py;
	private double pz;
	private float heading;
	private float walkPhase;
	/** Плавная высота земли под игроком: прыжок не двигает летающего питомца. */
	private double smoothBase;
	private float moving;
	private long lastNanos;
	/** Скорость питомца и «якорь» направления: цель не болтается при повороте камеры. */
	private double vx;
	private double vz;
	private double anchorYaw;
	private double lastPx;
	private double lastPz;
	private float lightFactor = 1.0f;
	private float lightTimer;
	private float lightTarget = 1.0f;
	private boolean hintShown;
	private float fwd;
	private boolean fwdActive;
	private float turnSmooth;
	private float runSmooth;
	private float hopPhase = -1.0f;
	private float jumpT = -1.0f;
	private boolean wasGround = true;

	public PetModule() {
		super("Pet", "A companion that follows you");
		WorldRenderEvents.AFTER_ENTITIES.register(com.flyvisual.util.Guard.afterEntities("PetModule", this::render));
		rescanImages(false);
	}

	private static String[] emptyLabels() {
		String[] labels = new String[12];
		java.util.Arrays.fill(labels, "— положи картинки в папку —");
		return labels;
	}

	/** Ищет картинки в папке; список в настройках обновляется сразу. */
	private void rescanImages(boolean notify) {
		int n = ImagePets.rescan(imageLabels);
		if (!notify) return;
		if (n > 0) {
			Notifications.push("Картинок для питомца: " + n, true);
		} else {
			Notifications.pushWarning("Картинок нет: положи PNG или JPG в папку питомцев (кнопка «Открыть папку»)");
		}
	}

	private void openImageFolder() {
		try {
			java.nio.file.Files.createDirectories(ImagePets.dir());
			Util.getOperatingSystem().open(ImagePets.dir().toFile());
		} catch (Throwable t) {
			Notifications.pushWarning("Не удалось открыть папку: " + ImagePets.dir());
		}
	}

	@Override
	public void onDisable() {
		placed = false;
		hintShown = false;
	}

	private static float wrap(float deg) {
		return ((deg % 360.0f) + 540.0f) % 360.0f - 180.0f;
	}

	/** Высота поверхности под точкой (верх ближайшего твёрдого блока ниже y + 1). */
	private static final BlockPos.Mutable GROUND_POS = new BlockPos.Mutable();

	private static double groundY(ClientWorld world, double x, double y, double z) {
		int bx = (int) Math.floor(x);
		int bz = (int) Math.floor(z);
		int top = (int) Math.floor(y) + 1;
		for (int i = 0; i < 10; i++) {
			BlockPos pos = GROUND_POS.set(bx, top - i, bz);
			VoxelShape shape = world.getBlockState(pos).getCollisionShape(world, pos);
			if (!shape.isEmpty()) {
				return pos.getY() + shape.getMax(Direction.Axis.Y);
			}
		}
		return y;
	}

	private void render(WorldRenderContext context) {
		if (!isEnabled()) return;
		try {
			renderPet(context);
		} catch (Throwable t) {
			// Любая ошибка в питомце: дорисовываем буферы и выключаем питомца, чтобы игра не вылетала
			try {
				solid.flush();
				glass.flush();
			} catch (Throwable ignored) {
			}
			setEnabled(false);
		}
	}

	private void renderPet(WorldRenderContext context) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity player = mc.player;
		ClientWorld world = context.world();
		MatrixStack matrices = context.matrixStack();
		if (player == null || world == null || matrices == null) return;

		long now = System.nanoTime();
		float dt = lastNanos == 0 ? 0.016f : Math.min(0.1f, (now - lastNanos) / 1.0e9f);
		lastNanos = now;

		int kind = Math.max(0, Math.min(PetRenderer.NAMES.length - 1, pet.getInt()));
		// Формат «Картинка»: плоский питомец парит рядом; если картинок нет, временно показываем 3D-модель
		boolean wantImage = format.getInt() == 1;
		boolean useImage = wantImage && ImagePets.count() > 0;
		if (wantImage && !useImage && !hintShown) {
			hintShown = true;
			Notifications.pushWarning("Питомец-картинка: положи PNG или JPG в папку питомцев (кнопка «Открыть папку» в настройках)");
		}
		float imageHeight = 1.1f * size.getFloat();
		boolean flying = useImage || PetRenderer.FLYING[kind];
		double hover = useImage ? 0.55 + imageHeight * 0.5 : PetRenderer.hoverFor(kind);

		Vec3d pp = player.getLerpedPos(context.tickDelta());
		// Скорость игрока (по кадрам) и плавный «якорь»: питомец ориентируется на куда идёшь, а не на камеру
		double pvx = dt > 0 ? (pp.x - lastPx) / dt : 0.0;
		double pvz = dt > 0 ? (pp.z - lastPz) / dt : 0.0;
		lastPx = pp.x;
		lastPz = pp.z;
		double playerSpeed = Math.min(30.0, Math.hypot(pvx, pvz));
		double playerYaw = Math.toRadians(player.getYaw());
		if (!placed) anchorYaw = playerYaw;
		if (playerSpeed > 0.5) {
			double diff = Math.atan2(Math.sin(playerYaw - anchorYaw), Math.cos(playerYaw - anchorYaw));
			anchorYaw += diff * (1.0 - Math.exp(-1.6 * dt));
		}
		double sideSign = side.getInt() == 0 ? 1.0 : -1.0;
		double back = distance.get();
		double tx = pp.x + Math.sin(anchorYaw) * back - Math.cos(anchorYaw) * sideSign * 0.9;
		double tz = pp.z - Math.cos(anchorYaw) * back - Math.sin(anchorYaw) * sideSign * 0.9;

		if (!placed || lastWorld != world || Math.hypot(tx - px, tz - pz) > 24.0) {
			px = tx;
			pz = tz;
			vx = 0.0;
			vz = 0.0;
			smoothBase = groundY(world, pp.x, pp.y, pp.z);
			py = flying ? smoothBase + hover : groundY(world, tx, pp.y, tz);
			heading = player.getYaw() * -1.0f;
			fwd = 0.0f;
			hopPhase = -1.0f;
			jumpT = -1.0f;
			lastPx = pp.x;
			lastPz = pp.z;
			placed = true;
			lastWorld = world;
		}

		double ox = px;
		double oz = pz;
		double dx = tx - px;
		double dz = tz - pz;
		double dist = Math.hypot(dx, dz);
		boolean hopper = !useImage && PetRenderer.isHopper(kind);

		// --- Руление: питомец поворачивается с ограниченной скоростью и ходит только вперёд (никогда задом) ---
		boolean chasing = dist > (fwdActive ? 0.3 : 0.5);
		float wantHeading = chasing ? (float) Math.toDegrees(Math.atan2(dx, dz))
				: (float) Math.toDegrees(Math.atan2(pp.x - px, pp.z - pz));
		float diff = wrap(wantHeading - heading);
		float maxTurn = chasing ? (flying ? 330.0f : 440.0f) : 200.0f;
		float step = Math.max(-maxTurn * dt, Math.min(maxTurn * dt, diff * 9.0f * dt));
		if (!chasing && Math.hypot(pp.x - px, pp.z - pz) < 0.4) step = 0.0f;
		heading += step;
		float turnNow = dt > 0 ? step / dt : 0.0f;
		turnSmooth += (Math.max(-1.0f, Math.min(1.0f, turnNow / 300.0f)) - turnSmooth) * Math.min(1.0f, 10.0f * dt);
		// Насколько питомец смотрит в сторону цели: когда цель сбоку или сзади, он сначала разворачивается
		double align = Math.max(0.0, Math.cos(Math.toRadians(wrap(wantHeading - heading))));
		if (!chasing) align = 0.0;
		double maxSpeed = Math.max(3.5, playerSpeed * 1.25 + 1.0);
		double wantSpeed = dist < 0.25 ? 0.0 : Math.min(maxSpeed, (dist - 0.15) * 2.6);
		fwdActive = chasing;

		float airFrac = -1.0f;
		float hopPhaseOut = -1.0f;
		if (hopper) {
			// Прыжковая машина состояний: цикл приседание, прыжок, приземление; цикл всегда доигрывается до конца
			boolean want = chasing && align > 0.55;
			float rate = 1.9f + 0.9f * runSmooth;
			if (hopPhase < 0.0f && want) hopPhase = 0.0f;
			double v = 0.0;
			if (hopPhase >= 0.0f) {
				hopPhase += rate * dt;
				if (hopPhase >= 1.0f) {
					hopPhase -= 1.0f;
					if (!want) hopPhase = -1.0f;
				}
			}
			if (hopPhase >= 0.0f) {
				hopPhaseOut = hopPhase;
				float f = hopPhase;
				if (f > 0.2f && f < 0.7f) {
					float u = (f - 0.2f) / 0.5f;
					airFrac = u;
					double hv = Math.max(2.5, Math.min(20.0, dist * 4.5));
					v = hv * Math.sin(Math.PI * u) * Math.max(0.3, align);
				}
			}
			fwd = (float) v;
		} else {
			float kv = 1.0f - (float) Math.exp(-5.0 * dt);
			fwd += ((float) (wantSpeed * align) - fwd) * kv;
			if (fwd < 0.0f) fwd = 0.0f;
		}
		double hr = Math.toRadians(heading);
		px += Math.sin(hr) * fwd * dt;
		pz += Math.cos(hr) * fwd * dt;
		vx = Math.sin(hr) * fwd;
		vz = Math.cos(hr) * fwd;

		// Прыжок игрока: питомец тоже подпрыгивает
		boolean onGround = player.isOnGround();
		if (wasGround && !onGround && player.getVelocity().y > 0.1) jumpT = 0.0f;
		wasGround = onGround;
		float jumpOut = -1.0f;
		if (jumpT >= 0.0f) {
			jumpT += dt / 0.55f;
			if (jumpT >= 1.0f) jumpT = -1.0f;
			else jumpOut = jumpT;
		}
		float jumpLift = jumpOut >= 0.0f ? (float) Math.sin(Math.PI * jumpOut) : 0.0f;

		double ty;
		if (flying) {
			smoothBase += (groundY(world, pp.x, pp.y, pp.z) - smoothBase) * (1.0 - Math.exp(-1.2 * dt));
			ty = smoothBase + hover + Math.sin(now / 1.0e9 * 1.8) * 0.1;
		} else {
			ty = groundY(world, px, Math.max(py, pp.y) + 0.5, pz);
		}
		py += (ty - py) * (1.0 - Math.exp(-(flying ? 3.0 : 12.0) * dt));

		double moved = Math.hypot(px - ox, pz - oz);
		float speed = Math.min(20.0f, fwd);
		float wantMove = hopper ? (hopPhase >= 0.0f ? 1.0f : 0.0f) : Math.min(1.0f, speed / 1.2f);
		if (!hopper && speed < 0.15f) wantMove = 0.0f;
		moving += (wantMove - moving) * Math.min(1.0f, 7.0f * dt);
		walkPhase += (float) moved * 7.5f;
		float runWant = hopper ? Math.min(1.0f, Math.max(0.0f, (float) (dist - 1.5) / 4.0f))
				: Math.max(0.0f, Math.min(1.0f, (speed - 3.0f) / 3.0f));
		runSmooth += (runWant - runSmooth) * Math.min(1.0f, 5.0f * dt);
		float lookYaw = Math.max(-60.0f, Math.min(60.0f, wrap((float) Math.toDegrees(Math.atan2(pp.x - px, pp.z - pz)) - heading)));

		PetRenderer.Gait gait = PetRenderer.GAIT;
		gait.phase = hopPhaseOut;
		gait.air = airFrac;
		gait.speed = speed;
		gait.run = runSmooth;
		gait.turn = turnSmooth;
		gait.jump = jumpOut;
		double renderLift = (airFrac >= 0.0f ? 0.4 * Math.sin(Math.PI * airFrac) * (0.8 + 0.4 * runSmooth) : 0.0)
				+ jumpLift * (flying ? 0.25 : 0.75);

		// От первого лица питомца не рисуем (он двигается и дальше, чтобы не телепортировался при смене вида)
		if (mc.options.getPerspective().isFirstPerson()) return;

		// Освещение считаем не каждый кадр, а 4 раза в секунду, и плавно меняем
		lightTimer -= dt;
		if (lightTimer <= 0.0f) {
			lightTimer = 0.25f;
			BlockPos bp = BlockPos.ofFloored(px, py + 0.5, pz);
			int sky = world.getLightLevel(LightType.SKY, bp);
			int blk = world.getLightLevel(LightType.BLOCK, bp);
			float level = Math.max(blk, sky * world.getSkyBrightness(1.0f)) / 15.0f;
			lightTarget = 0.72f + 0.28f * Math.max(0.0f, Math.min(1.0f, level));
		}
		lightFactor += (lightTarget - lightFactor) * Math.min(1.0f, 6.0f * dt);

		Vec3d cam = context.camera().getPos();
		if (useImage) {
			// Наклон картинки по ходу движения (относительно камеры)
			double camYaw = Math.toRadians(context.camera().getYaw());
			double sideSpeed = vx * -Math.cos(camYaw) + vz * -Math.sin(camYaw);
			float lean = (float) Math.max(-12.0, Math.min(12.0, -sideSpeed * 3.0));
			double ground = groundY(world, px, py, pz);
			boolean ok = ImagePets.draw(matrices, cam, context.camera().getRotation(), px, py + renderLift, pz, ground,
					imageHeight, image.getInt(), lightFactor, (float) (now / 1.0e9), lean);
			if (ok) return;
		}
		matrices.push();
		matrices.translate(px - cam.x, py + renderLift - cam.y, pz - cam.z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(heading));
		float s = size.getFloat();
		matrices.scale(s, s, s);
		PetRenderer.draw(kind, matrices, solid, glass, lightFactor, (float) (now / 1.0e9), walkPhase, moving, lookYaw, 0.0f);
		matrices.pop();
		solid.flush();
		glass.flush();
	}
}
