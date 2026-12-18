package com.flyvisual.module.impl;

import com.flyvisual.gui.EmoteScreen;
import com.flyvisual.hud.Notifications;
import com.flyvisual.util.EmotePoses;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.flyvisual.util.Draw3d;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Эмоции: клавиша открывает меню, выбранная эмоция проигрывается на твоей модели.
 * Камера сама переходит на вид спереди (видно своё лицо) и после конца эмоции возвращается в первое лицо.
 * Каждая эмоция конечная. Видно только тебе: другие игроки анимацию не получают.
 * Позы накладываются в PlayerEntityModelMixin.
 */
public class EmoteModule extends Module {
	private static final String[] BASE_NAMES = {"Сикс сэвен", "Танец", "Приветствие", "Хлопки", "Раздумье", "Поклон", "Робот",
			"Звезда", "Бокс", "Сердце", "Смех", "Пожать плечами", "Мунвок", "Флосс", "Отжимания", "Танец Пенивайза"};
	/** Первая эксклюзивная эмоция (получается в магазине мини-игр или за квесты). */
	public static final int PREMIUM = 16;
	/** Все эмоции: обычные, затем эксклюзивные из EmotePoses. */
	public static final String[] NAMES = joinNames(BASE_NAMES, EmotePoses.NAMES);
	public static final String[] PREMIUM_IDS = EmotePoses.IDS;
	private static final float[] BASE_DURATIONS = {6.0f, 5.0f, 3.0f, 4.0f, 4.0f, 4.5f, 6.0f, 4.0f, 4.0f, 4.0f, 4.0f, 3.0f, 5.0f, 5.0f, 9.0f, 9.5f};
	/** Длительность каждой эмоции в секундах при скорости 1.0. */
	private static final float[] DURATIONS = joinDur(BASE_DURATIONS, EmotePoses.DURATION);

	private static String[] joinNames(String[] a, String[] b) {
		String[] r = java.util.Arrays.copyOf(a, a.length + b.length);
		System.arraycopy(b, 0, r, a.length, b.length);
		return r;
	}

	private static float[] joinDur(float[] a, float[] b) {
		float[] r = java.util.Arrays.copyOf(a, a.length + b.length);
		System.arraycopy(b, 0, r, a.length, b.length);
		return r;
	}
	private static final int PUSHUP = 14;

	private final KeyBinding key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
			"key.flyvisual.emotes",
			InputUtil.Type.KEYSYM,
			GLFW.GLFW_KEY_UNKNOWN,
			"category.flyvisual"
	));

	private final DoubleSetting autoThird = addToggle("Auto third person", true);
	private final DoubleSetting cancelOnSneak = addToggle("Cancel on sneak", true);
	private final DoubleSetting speed = addSetting("Emote speed", 1.0, 0.5, 2.0, 0.1);

	private int index = -1;
	private long startNanos;
	private Perspective savedPerspective;
	private long lastApplyNanos;
	private PlayerEntityModel<?> lastModel;

	/** Возвращает позиции и масштаб частей модели к стандартным (эмоции сдвигают шарниры и сжимают руки). */
	private static void resetParts(PlayerEntityModel<?> m) {
		m.head.setPivot(0.0f, 0.0f, 0.0f);
		m.body.setPivot(0.0f, 0.0f, 0.0f);
		m.rightArm.setPivot(-5.0f, 2.0f, 0.0f);
		m.leftArm.setPivot(5.0f, 2.0f, 0.0f);
		m.rightLeg.setPivot(-1.9f, 12.0f, 0.1f);
		m.leftLeg.setPivot(1.9f, 12.0f, 0.1f);
		ModelPart[] all = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg, m.hat, m.jacket, m.rightSleeve,
				m.leftSleeve, m.rightPants, m.leftPants};
		for (ModelPart part : all) {
			part.xScale = 1.0f;
			part.yScale = 1.0f;
			part.zScale = 1.0f;
		}
	}

	private static float sm(float x) {
		x = Math.max(0.0f, Math.min(1.0f, x));
		return x * x * (3.0f - 2.0f * x);
	}

	// ---------- Геометрия отжиманий ----------
	// Тело лежит на носках (точка опоры T на передней плоскости), руки жёсткие, поэтому рука сжимается по длине (локоть).
	private static final float PL = 1.375f;
	private static final float PZ = 0.125f;
	private static final float PARM = 0.75f;

	private static float pushH(float th) {
		return PL * (float) Math.cos(th) + PZ * (float) Math.sin(th);
	}

	private static float pushX(float th) {
		return PL * (float) Math.sin(th) - PZ * (float) Math.cos(th);
	}

	private static float thetaFor(float height) {
		float r = (float) Math.hypot(PL, PZ);
		return (float) (Math.atan2(PZ, PL) + Math.acos(Math.min(1.0f, height / r)));
	}

	/** Наклон тела (радианы от вертикали) в момент времени t без учёта плавного входа. */
	private float pushTheta(float t) {
		float th0 = thetaFor(PARM);
		float th1 = thetaFor(PARM - 0.2f);
		return th0 + (th1 - th0) * pushPhase(t);
	}

	public EmoteModule() {
		super("Emotes", "Emotes menu: Six Seven, dance and more");
		WorldRenderEvents.AFTER_ENTITIES.register(com.flyvisual.util.Guard.afterEntities("EmoteModule", this::renderDigits));
	}

	@Override
	protected boolean enabledByDefault() {
		return true;
	}

	public boolean isPlaying() {
		return index >= 0;
	}

	public int current() {
		return index;
	}

	/** Запускает эмоцию номер i и при необходимости переключает камеру на вид сзади. */
	private static long lastQuestEmote;

	public void start(int i) {
		MinecraftClient client = mc();
		if (client == null || client.player == null || i < 0 || i >= NAMES.length) return;
		if (i >= PREMIUM && !com.flyvisual.arcade.ArcadeStore.owns(PREMIUM_IDS[i - PREMIUM])) {
			Notifications.push("Эта эмоция ещё не получена: её можно купить в магазине мини-игр или взять наградой за квест", true);
			return;
		}

		if (index >= 0) {
			stop();
		}
		index = i;
		startNanos = System.nanoTime();
		Notifications.push("Эмоция: " + NAMES[i], true);
		long nowMs = System.currentTimeMillis();
		if (nowMs - lastQuestEmote > 4000L || nowMs < lastQuestEmote) {
			lastQuestEmote = nowMs;
			try {
				com.flyvisual.arcade.QuestStore.onEmote(NAMES[i]);
			} catch (Throwable ignored) {
			}
		}

		Perspective current = client.options.getPerspective();
		if (autoThird.getBool() && current == Perspective.FIRST_PERSON) {
			savedPerspective = current;
			client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
		} else {
			savedPerspective = null;
		}
	}

	/** Останавливает эмоцию и возвращает прежний вид камеры. */
	public void stop() {
		index = -1;
		if (lastModel != null) resetParts(lastModel);
		MinecraftClient client = mc();
		if (savedPerspective != null && client != null && client.options != null) {
			client.options.setPerspective(savedPerspective);
		}
		savedPerspective = null;
	}

	@Override
	public void onDisable() {
		if (index >= 0) {
			stop();
		}
	}

	@Override
	public void onTick(MinecraftClient client) {
		if (client.player == null) {
			index = -1;
			savedPerspective = null;
			return;
		}

		while (key.wasPressed()) {
			if (client.currentScreen == null) {
				client.setScreen(new EmoteScreen());
			}
		}

		if (index >= 0) {
			float elapsed = (System.nanoTime() - startNanos) / 1.0e9f;
			boolean over = elapsed * speed.getFloat() >= DURATIONS[index];
			boolean cancel = cancelOnSneak.getBool() && client.player.isSneaking();
			if (over || cancel) {
				stop();
			}
		}
	}

	// Цифры 6 и 7 в руках: шрифт 5 x 7, единица = закрашенная клетка
	private static final String[] SIX = {".###.", "#....", "#....", "####.", "#...#", "#...#", ".###."};
	private static final String[] SEVEN = {"#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."};
	private final Draw3d digits = new Draw3d(false);

	/** Тангаж руки в эмоции «Сикс сэвен» (повторяет pose в apply). */
	private float armPitch(boolean right, float t) {
		float a = (float) Math.sin(t * (float) (Math.PI * 2.0) * 1.7f);
		return -1.45f + (right ? 0.55f : -0.55f) * a;
	}

	private static boolean on(String[] g, int row, int col) {
		return row >= 0 && row < g.length && col >= 0 && col < g[0].length() && g[row].charAt(col) == '#';
	}

	private void quad(Matrix4f m, double[] a, double[] b, double[] c, double[] d, float shade, float r, float g, float bl) {
		digits.vertex(m, (float) a[0], (float) a[1], (float) a[2], r * shade, g * shade, bl * shade, 1.0f);
		digits.vertex(m, (float) b[0], (float) b[1], (float) b[2], r * shade, g * shade, bl * shade, 1.0f);
		digits.vertex(m, (float) c[0], (float) c[1], (float) c[2], r * shade, g * shade, bl * shade, 1.0f);
		digits.vertex(m, (float) d[0], (float) d[1], (float) d[2], r * shade, g * shade, bl * shade, 1.0f);
	}

	private static double[] pt(double[] c, double[] u, double[] v, double[] w, double su, double sv, double sw) {
		return new double[]{c[0] + u[0] * su + v[0] * sv + w[0] * sw, c[1] + u[1] * su + v[1] * sv + w[1] * sw,
				c[2] + u[2] * su + v[2] * sv + w[2] * sw};
	}

	/** Рисует цифру: чёрные кубики-основа и белая лицевая сторона с чёрной окантовкой по краю. */
	private void drawGlyph(Matrix4f m, String[] glyph, double[] origin, double[] u, double[] v, double[] w, double px, double depth, float fade) {
		double h = px * 0.5;
		double hd = depth * 0.5;
		double margin = px * 0.2;
		for (int row = 0; row < glyph.length; row++) {
			for (int col = 0; col < glyph[0].length(); col++) {
				if (!on(glyph, row, col)) continue;
				double cu = (col - (glyph[0].length() - 1) * 0.5) * px;
				double cv = ((glyph.length - 1) * 0.5 - row) * px;
				double[] c = pt(origin, u, v, w, cu, cv, 0.0);
				// Чёрный кубик (грани по сторонам и сверху чуть светлее для объёма)
				if (!on(glyph, row, col - 1)) quad(m, pt(c, u, v, w, -h, -h, -hd), pt(c, u, v, w, -h, h, -hd), pt(c, u, v, w, -h, h, hd), pt(c, u, v, w, -h, -h, hd), 0.7f, 0.06f, 0.06f, 0.07f);
				if (!on(glyph, row, col + 1)) quad(m, pt(c, u, v, w, h, -h, -hd), pt(c, u, v, w, h, h, -hd), pt(c, u, v, w, h, h, hd), pt(c, u, v, w, h, -h, hd), 0.9f, 0.06f, 0.06f, 0.07f);
				if (!on(glyph, row - 1, col)) quad(m, pt(c, u, v, w, -h, h, -hd), pt(c, u, v, w, h, h, -hd), pt(c, u, v, w, h, h, hd), pt(c, u, v, w, -h, h, hd), 1.2f, 0.06f, 0.06f, 0.07f);
				if (!on(glyph, row + 1, col)) quad(m, pt(c, u, v, w, -h, -h, -hd), pt(c, u, v, w, h, -h, -hd), pt(c, u, v, w, h, -h, hd), pt(c, u, v, w, -h, -h, hd), 0.5f, 0.06f, 0.06f, 0.07f);
				// Лицевая и задняя стороны: чёрная подложка и белая вставка
				for (int side = -1; side <= 1; side += 2) {
					double z = side * (hd + 0.0004);
					quad(m, pt(c, u, v, w, -h, -h, z), pt(c, u, v, w, h, -h, z), pt(c, u, v, w, h, h, z), pt(c, u, v, w, -h, h, z), 0.9f, 0.06f, 0.06f, 0.07f);
					double l = on(glyph, row, col - 1) ? -h : -h + margin;
					double r = on(glyph, row, col + 1) ? h : h - margin;
					double b = on(glyph, row + 1, col) ? -h : -h + margin;
					double tp = on(glyph, row - 1, col) ? h : h - margin;
					double zz = side * (hd + 0.0012);
					quad(m, pt(c, u, v, w, l, b, zz), pt(c, u, v, w, r, b, zz), pt(c, u, v, w, r, tp, zz), pt(c, u, v, w, l, tp, zz), 1.0f, 1.0f, 1.0f, 1.0f);
				}
			}
		}
	}

	/** Рисует белые цифры с чёрной окантовкой: 6 в правой руке и 7 в левой во время эмоции «Сикс сэвен». */
	private void renderDigits(WorldRenderContext context) {
		if (!isEnabled() || index != 0) return;
		MinecraftClient client = mc();
		PlayerEntity p = client.player;
		if (p == null || context.world() == null) return;
		if (client.options.getPerspective().isFirstPerson()) return;

		MatrixStack matrices = context.matrixStack();
		if (matrices == null) return;
		Matrix4f m = matrices.peek().getPositionMatrix();
		Vec3d cam = context.camera().getPos();
		float td = context.tickDelta();

		float elapsed = (System.nanoTime() - startNanos) / 1.0e9f;
		float t = elapsed * speed.getFloat();
		float dur = DURATIONS[0];
		float fade = Math.max(0.0f, Math.min(1.0f, Math.min(t / 0.35f, (dur - t) / 0.35f)));
		if (fade <= 0.01f) return;
		float scale = 0.55f + 0.45f * fade;

		Vec3d base = p.getLerpedPos(td).subtract(cam);
		double bodyYaw = Math.toRadians(MathHelper.lerpAngleDegrees(td, p.prevBodyYaw, p.bodyYaw));
		double rx = -Math.cos(bodyYaw);
		double rz = -Math.sin(bodyYaw);
		double fx = -Math.sin(bodyYaw);
		double fz = Math.cos(bodyYaw);
		double camYaw = Math.toRadians(context.camera().getYaw());
		double[] u = {-Math.cos(camYaw), 0.0, -Math.sin(camYaw)};
		double[] v = {0.0, 1.0, 0.0};
		double[] w = {-Math.sin(camYaw), 0.0, Math.cos(camYaw)};

		double shoulderY = p.getHeight() * 0.78;
		double armLen = 0.62;
		double px = 0.04 * scale;
		for (int side = 0; side < 2; side++) {
			boolean right = side == 0;
			float pitch = armPitch(right, t);
			double forward = -Math.sin(pitch) * armLen;
			double down = Math.cos(pitch) * armLen;
			double sideOff = right ? 0.32 : -0.32;
			double[] origin = {base.x + rx * sideOff + fx * (forward + 0.08), base.y + shoulderY - down + 0.3 * scale,
					base.z + rz * sideOff + fz * (forward + 0.08)};
			drawGlyph(m, right ? SIX : SEVEN, origin, u, v, w, px, px * 1.5, fade);
		}
		digits.flush();
	}

	/** Фаза отжимания: 0 руки выпрямлены, 1 нижняя точка. */
	private float pushPhase(float t) {
		return 0.5f - 0.5f * (float) Math.cos(Math.max(0.0f, t - 0.5f) * (float) (Math.PI * 2.0) * 0.55f);
	}

	/** Сила «лежачей» позы 0..1 (плавно ложится и встаёт). */
	private float proneFactor() {
		if (index != PUSHUP) return 0.0f;
		float t = (System.nanoTime() - startNanos) / 1.0e9f * speed.getFloat();
		float f = Math.max(0.0f, Math.min(1.0f, Math.min(t / 0.7f, (DURATIONS[PUSHUP] - t) / 0.7f)));
		return f * f * (3.0f - 2.0f * f);
	}

	/** Нужна ли сейчас поза лёжа: тогда рендер игрока поворачивает всю модель. */
	public boolean wantsProne() {
		return index == PUSHUP;
	}

	/**
	 * Кладёт модель игрока горизонтально: корпус над землёй, носки на земле, руки упираются.
	 * Вызывается в начале рендера игрока; в конце нужно сделать pop().
	 */
	public void applyProne(MatrixStack ms, float tickDelta, PlayerEntity p) {
		float k = proneFactor();
		if (k <= 0.001f) return;
		float t = (System.nanoTime() - startNanos) / 1.0e9f * speed.getFloat();
		float theta = pushTheta(t) * k;
		float a = 180.0f - MathHelper.lerpAngleDegrees(tickDelta, p.prevBodyYaw, p.bodyYaw);
		ms.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(a));
		// Вращение вокруг носков: перед корпуса лежит на плоскости, проходящей через них
		ms.translate(0.0f, 0.0f, -PZ);
		ms.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotation(-theta));
		ms.translate(0.0f, 0.0f, PZ);
		ms.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(-a));
	}

	/** Идёт ли сейчас эксклюзивная эмоция. */
	public boolean premiumActive() {
		return index >= PREMIUM;
	}

	/** Время текущей эмоции с учётом скорости. */
	public float premiumTime() {
		return (System.nanoTime() - startNanos) / 1.0e9f * speed.getFloat();
	}

	/** Сила эмоции 0..1 (плавный вход и выход). */
	public float premiumStrength() {
		if (index < PREMIUM) return 0.0f;
		float t = premiumTime();
		float f = Math.max(0.0f, Math.min(1.0f, Math.min(t / 0.35f, (DURATIONS[index] - t) / 0.35f)));
		return f * f * (3.0f - 2.0f * f);
	}

	/**
	 * Движение всего тела в системе «ноги игрока, перёд в +Z»: подъём, вращение, наклон вокруг бёдер, крен.
	 * Один код для мира и для карточек.
	 */
	public static void rootTransform(MatrixStack ms, int k, float t, float f) {
		float[] p = new float[18];
		float[] root = new float[4];
		com.flyvisual.util.EmotePoses.sample(k, t, p, root);
		ms.translate(0.0f, root[1] * f, 0.0f);
		ms.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotation(root[0] * f));
		ms.translate(0.0f, 0.75f, 0.0f);
		ms.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotation(root[2] * f));
		ms.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotation(root[3] * f));
		ms.translate(0.0f, -0.75f, 0.0f);
	}

	/** Вызывается из рендера игрока для эксклюзивных эмоций (после push, до рендера модели). */
	public void applyPremiumRoot(MatrixStack ms, float tickDelta, PlayerEntity p) {
		float f = premiumStrength();
		if (f <= 0.001f) return;
		float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, p.prevBodyYaw, p.bodyYaw);
		ms.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
		rootTransform(ms, index - PREMIUM, premiumTime(), f);
		ms.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(bodyYaw));
	}

	/** Прятать ли предметы в руках: пока идёт любая эмоция. */
	public boolean hidesItems() {
		return index >= 0;
	}

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	/** Плавно ведёт часть модели от ванильного положения к нужному (f = сила эмоции 0..1). */
	private static void set(ModelPart part, float pitch, float yaw, float roll, float f) {
		part.pitch = lerp(part.pitch, pitch, f);
		part.yaw = lerp(part.yaw, yaw, f);
		part.roll = lerp(part.roll, roll, f);
	}

	/** Накладывает позу текущей эмоции на модель игрока. Вызывается из PlayerEntityModelMixin. */
	public void apply(PlayerEntityModel<?> m) {
		if (index < 0) return;
		// Позу могут вызвать два миксина подряд в одном кадре: второй раз пропускаем
		long nowN = System.nanoTime();
		if (nowN - lastApplyNanos < 300_000L) return;
		lastApplyNanos = nowN;

		float elapsed = (System.nanoTime() - startNanos) / 1.0e9f;
		float t = elapsed * speed.getFloat();
		float dur = DURATIONS[index];
		// Плавный вход и выход (0.35 с), чтобы поза не дёргалась
		float f = Math.max(0.0f, Math.min(1.0f, Math.min(t / 0.35f, (dur - t) / 0.35f)));
		f = f * f * (3.0f - 2.0f * f);
		float tau = (float) (Math.PI * 2.0);
		if (index == PUSHUP) f = proneFactor();
		lastModel = m;
		resetParts(m);
		m.body.yaw = 0.0f;
		m.body.roll = 0.0f;

		if (index >= PREMIUM) {
			float[] p = new float[18];
			float[] root = new float[4];
			com.flyvisual.util.EmotePoses.sample(index - PREMIUM, t, p, root);
			set(m.head, p[0], p[1], p[2], f);
			set(m.body, 0.0f, 0.0f, 0.0f, f);
			set(m.rightArm, p[6], p[7], p[8], f);
			set(m.leftArm, p[9], p[10], p[11], f);
			set(m.rightLeg, p[12], p[13], p[14], f);
			set(m.leftLeg, p[15], p[16], p[17], f);
			return;
		}

		switch (index) {
			case 0 -> {
				// Сикс сэвен: руки вперёд, ладони вверх, попеременно вверх-вниз
				float w = t * tau * 1.7f;
				float a = (float) Math.sin(w);
				set(m.rightArm, -1.45f + 0.55f * a, 0.0f, 0.12f, f);
				set(m.leftArm, -1.45f - 0.55f * a, 0.0f, -0.12f, f);
				m.head.pitch += 0.07f * (float) Math.sin(w * 2.0f) * f;
			}
			case 1 -> {
				// Танец: руки вверх по очереди, покачивание корпуса и ног
				float w = t * tau * 0.9f;
				float s = (float) Math.sin(w);
				set(m.rightArm, -2.4f + 0.7f * s, 0.0f, 0.3f, f);
				set(m.leftArm, -2.4f - 0.7f * s, 0.0f, -0.3f, f);
				set(m.body, 0.0f, 0.35f * s, 0.0f, f);
				m.head.yaw += 0.25f * s * f;
				set(m.rightLeg, 0.45f * s, 0.0f, 0.05f, f);
				set(m.leftLeg, -0.45f * s, 0.0f, -0.05f, f);
			}
			case 2 -> {
				// Приветствие: правая рука поднята и машет
				float w = t * tau * 1.6f;
				set(m.rightArm, -2.75f, 0.0f, 0.35f * (float) Math.sin(w) + 0.2f, f);
				m.head.yaw += 0.12f * (float) Math.sin(w * 0.5f) * f;
			}
			case 3 -> {
				// Хлопки: руки перед собой сходятся и расходятся
				float c = 0.2f + 0.4f * (float) Math.sin(t * tau * 2.2f);
				set(m.rightArm, -1.5f, -c, 0.0f, f);
				set(m.leftArm, -1.5f, c, 0.0f, f);
			}
			case 4 -> {
				// Раздумье: рука у подбородка, голова чуть наклонена
				set(m.rightArm, -2.05f, -0.55f, 0.0f, f);
				m.head.pitch += 0.15f * f;
				m.head.yaw += 0.25f * (float) Math.sin(t * 1.2f) * f;
			}
			case 5 -> {
				// Поклон: правая рука делает жест, левая за спиной; корпус гнётся в бёдрах, голова и руки сидят на корпусе
				float down = sm((t - 0.9f) / 1.3f);
				float rise = sm((t - 3.0f) / 1.3f);
				float b = down * (1.0f - rise);
				float prep = sm(t / 0.8f) * (1.0f - sm((t - 3.6f) / 0.8f));
				float th = 1.05f * b;
				float c = (float) Math.cos(th);
				float sn = (float) Math.sin(th);
				// Шарниры повёрнуты вокруг бёдер (высота 12 px): 12 - up * cos, -up * sin
				m.body.setPivot(0.0f, 12.0f - 12.0f * c, -12.0f * sn);
				m.head.setPivot(0.0f, 12.0f - 12.0f * c, -12.0f * sn);
				m.rightArm.setPivot(-5.0f, 12.0f - 10.0f * c, -10.0f * sn);
				m.leftArm.setPivot(5.0f, 12.0f - 10.0f * c, -10.0f * sn);
				m.body.pitch = th;
				set(m.head, th + 0.12f * b, 0.0f, 0.0f, f);
				set(m.rightArm, -0.35f * prep - 0.6f * b, -0.1f * b, 0.1f + 0.45f * b, f);
				set(m.leftArm, 0.85f * prep + 0.25f * b, 0.15f * prep, -0.12f * prep, f);
				set(m.rightLeg, 0.1f * prep, 0.0f, 0.03f, f);
				set(m.leftLeg, -0.06f * prep, 0.0f, -0.03f, f);
			}
			case 6 -> {
				// Робот: чёткие позы под прямым углом, переходы быстрые, но плавные
				float[][] key = {
						{0.0f, 0.05f, 0.0f, -0.05f, 0.0f, 0.0f, 0.0f},
						{-1.57f, 0.0f, 0.0f, -0.05f, 0.35f, 0.7f, 1.0f},
						{-1.57f, 0.0f, -1.57f, 0.0f, 0.0f, 0.0f, -1.0f},
						{0.0f, 1.57f, 0.0f, -1.57f, 0.0f, 0.0f, 1.0f},
						{-3.1f, 0.0f, 0.0f, -1.57f, -0.35f, -0.7f, -1.0f},
						{-3.1f, 0.0f, -3.1f, 0.0f, 0.0f, 0.0f, 1.0f},
						{0.0f, 1.57f, -1.57f, 0.0f, 0.35f, 0.7f, -1.0f},
						{-1.57f, 0.0f, 0.0f, -1.57f, -0.35f, -0.7f, 1.0f}};
				float ph = Math.max(0.0f, t) / 0.6f;
				int bi = (int) ph;
				float e = sm(((ph - bi) - 0.5f) / 0.5f);
				float[] ka = key[bi % 8];
				float[] kb = key[(bi + 1) % 8];
				float[] kk = new float[7];
				for (int q = 0; q < 7; q++) kk[q] = ka[q] + (kb[q] - ka[q]) * e;
				float by = kk[4];
				float cy = (float) Math.cos(by);
				float sy = (float) Math.sin(by);
				m.rightArm.setPivot(-5.0f * cy, 2.0f, 5.0f * sy);
				m.leftArm.setPivot(5.0f * cy, 2.0f, -5.0f * sy);
				set(m.rightArm, kk[0], by, kk[1], f);
				set(m.leftArm, kk[2], by, kk[3], f);
				set(m.body, 0.0f, by, 0.0f, f);
				set(m.head, 0.0f, kk[5], 0.0f, f);
				set(m.rightLeg, 0.22f * kk[6], 0.0f, 0.03f, f);
				set(m.leftLeg, -0.22f * kk[6], 0.0f, -0.03f, f);
			}
			case 7 -> {
				// Звезда: руки и ноги раскрываются и закрываются
				float ph = 0.5f + 0.5f * (float) Math.sin(t * tau * 1.2f);
				set(m.rightArm, 0.0f, 0.0f, 0.2f + 2.7f * ph, f);
				set(m.leftArm, 0.0f, 0.0f, -0.2f - 2.7f * ph, f);
				set(m.rightLeg, 0.0f, 0.0f, 0.05f + 0.4f * ph, f);
				set(m.leftLeg, 0.0f, 0.0f, -0.05f - 0.4f * ph, f);
			}
			case 8 -> {
				// Бокс: удары по очереди
				float w = t * tau * 1.8f;
				float a = Math.max(0.0f, (float) Math.sin(w));
				float b = Math.max(0.0f, -(float) Math.sin(w));
				set(m.rightArm, -1.1f - 0.7f * a, -0.25f, 0.0f, f);
				set(m.leftArm, -1.1f - 0.7f * b, 0.25f, 0.0f, f);
				set(m.body, 0.1f, 0.3f * (b - a), 0.0f, f);
				m.head.yaw += 0.1f * (a - b) * f;
			}
			case 9 -> {
				// Сердце: руки над головой образуют сердечко
				float pulse = 0.08f * (float) Math.sin(t * tau * 2.0f);
				set(m.rightArm, -2.9f + pulse, 0.0f, -0.6f, f);
				set(m.leftArm, -2.9f + pulse, 0.0f, 0.6f, f);
				m.head.pitch += 0.1f * f;
			}
			case 10 -> {
				// Смех: держится за живот, трясётся
				float sh = (float) Math.sin(t * tau * 5.0f);
				set(m.rightArm, -0.9f, -0.55f, 0.0f, f);
				set(m.leftArm, -0.9f, 0.55f, 0.0f, f);
				set(m.body, 0.15f + 0.06f * sh, 0.0f, 0.0f, f);
				m.head.pitch += (-0.5f + 0.12f * sh) * f;
			}
			case 11 -> {
				// Пожать плечами: руки в стороны ладонями вверх, голова вниз
				float up = (float) Math.pow(Math.sin(Math.PI * Math.max(0.0f, Math.min(1.0f, t / dur * 2.0f % 1.0f))), 2.0);
				set(m.rightArm, -0.5f, 0.0f, 0.7f + 0.3f * up, f);
				set(m.leftArm, -0.5f, 0.0f, -0.7f - 0.3f * up, f);
				m.head.pitch += 0.12f * up * f;
			}
			case 12 -> {
				// Мунвок: ноги скользят, корпус отклонён назад
				float w = t * tau * 0.9f;
				float s = (float) Math.sin(w);
				set(m.rightLeg, 0.45f * s, 0.0f, 0.03f, f);
				set(m.leftLeg, -0.45f * s, 0.0f, -0.03f, f);
				set(m.body, -0.15f, 0.0f, 0.0f, f);
				set(m.rightArm, -1.3f, 0.0f, 0.2f, f);
				set(m.leftArm, 0.5f * s, 0.0f, -0.1f, f);
			}
			case 13 -> {
				// Флосс: руки машут поперёк корпуса, корпус в обратную сторону
				float s = (float) Math.sin(t * tau * 1.8f);
				set(m.rightArm, 0.2f, 0.0f, -0.5f + 1.0f * s, f);
				set(m.leftArm, 0.2f, 0.0f, -0.5f + 1.0f * s, f);
				set(m.body, 0.0f, -0.4f * s, 0.0f, f);
				set(m.rightLeg, 0.0f, 0.0f, 0.2f * s, f);
				set(m.leftLeg, 0.0f, 0.0f, 0.2f * s, f);
			}
			case PUSHUP -> {
				// Отжимания: тело лежит на носках (см. applyProne), кисти неподвижно стоят на земле, рука сгибается (сжимается)
				float k = proneFactor();
				float theta = pushTheta(t) * k;
				float hh = pushH(theta);
				float armScale = 1.0f;
				float df = 0.0f;
				float du = -1.0f;
				if (hh < PARM) {
					float dx = pushX(thetaFor(PARM)) - pushX(theta);
					float len = (float) Math.hypot(dx, hh);
					armScale = len / PARM;
					df = dx / len;
					du = -hh / len;
				}
				float aUp = df * (float) Math.sin(theta) + du * (float) Math.cos(theta);
				float aFwd = df * (float) Math.cos(theta) - du * (float) Math.sin(theta);
				float armP = (float) Math.atan2(-aFwd, -aUp);
				set(m.rightArm, armP, 0.0f, 0.08f, f);
				set(m.leftArm, armP, 0.0f, -0.08f, f);
				m.rightArm.yScale = lerp(1.0f, armScale, f);
				m.leftArm.yScale = lerp(1.0f, armScale, f);
				set(m.body, 0.0f, 0.0f, 0.0f, f);
				set(m.rightLeg, 0.0f, 0.0f, 0.03f, f);
				set(m.leftLeg, 0.0f, 0.0f, -0.03f, f);
				set(m.head, Math.max(-1.2f, Math.min(0.5f, 0.35f - theta)), 0.0f, 0.0f, f);
			}
			default -> {
				// Пеннивайз (канализация, «Оно»): стоит спокойно, опускает руки к поясу, левая нога влево, правая вправо,
				// затем характерный танец: бёдра и корпус качаются, колени поочерёдно подтягиваются, голова наклонена
				float eBelt = sm((t - 1.0f) / 1.0f);
				float eLegs = sm((t - 2.2f) / 0.9f);
				float eDance = sm((t - 3.1f) / 0.6f);
				float w = Math.max(0.0f, t - 3.1f) * tau / 1.1f;
				float sw = (float) Math.sin(w) * eDance;
				float lift = (float) Math.cos(w) * eDance;
				float bodyYaw = 0.25f * sw;
				set(m.rightArm, -0.4f * eBelt, -0.2f * eBelt + bodyYaw, 0.1f * eBelt + 0.1f * sw, f);
				set(m.leftArm, -0.4f * eBelt, 0.2f * eBelt + bodyYaw, -0.1f * eBelt + 0.1f * sw, f);
				set(m.rightLeg, -0.16f * Math.max(0.0f, lift), 0.0f, 0.03f + 0.3f * eLegs + 0.1f * Math.max(0.0f, sw), f);
				set(m.leftLeg, -0.16f * Math.max(0.0f, -lift), 0.0f, -0.03f - 0.3f * eLegs + 0.1f * Math.min(0.0f, sw), f);
				set(m.body, 0.05f * eDance, bodyYaw, 0.1f * sw, f);
				m.head.pitch += 0.1f * eDance * f;
				m.head.yaw += (0.3f * (float) Math.sin(w * 0.5f) * eDance + bodyYaw * 0.5f) * f;
				m.head.roll = lerp(m.head.roll, -0.22f * sw - 0.1f * eDance, f);
			}
		}

		// Одежда и шляпа повторяют основные части
		m.leftSleeve.copyTransform(m.leftArm);
		m.rightSleeve.copyTransform(m.rightArm);
		m.leftPants.copyTransform(m.leftLeg);
		m.rightPants.copyTransform(m.rightLeg);
		m.jacket.copyTransform(m.body);
		m.hat.copyTransform(m.head);
		m.leftSleeve.yScale = m.leftArm.yScale;
		m.rightSleeve.yScale = m.rightArm.yScale;
	}
}
