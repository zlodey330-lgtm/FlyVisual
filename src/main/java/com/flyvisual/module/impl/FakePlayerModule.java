package com.flyvisual.module.impl;

import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import com.flyvisual.util.FakeCombat;
import com.flyvisual.util.Guard;
import com.google.common.collect.Multimap;
import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;

/**
 * FakePlayer: PvP-бот и манекен для тренировок.
 *
 * Бот существует только на твоём клиенте: сервер и другие игроки его не видят. Поэтому его удары
 * не меняют настоящее здоровье. Урон по тебе считается как виртуальное HP (полоска на экране) по
 * ванильным формулам с твоей настоящей бронёй. Отбрасывание, звуки и анимация удара работают по-настоящему.
 */
public class FakePlayerModule extends Module {
	private static final int M_BEASTS = 0;
	private static final int M_CRITS = 1;
	private static final int M_RECRITS = 2;
	private static final int M_CART = 3;
	private static final int M_CRYSTAL = 4;
	private static final int M_DUMMY = 5;

	private static final String[] ARMOR_NAMES = {"Нет", "Кожаная", "Золотая", "Кольчужная", "Железная", "Алмазная", "Незеритовая"};
	private static final String[] PIECE_NAMES = {"Как в комплекте", "Нет", "Кожаная", "Золотая", "Кольчужная", "Железная", "Алмазная", "Незеритовая", "Особая"};
	private static final String[] WEAPON_NAMES = {"Нет", "Деревянный меч", "Каменный меч", "Железный меч", "Алмазный меч", "Незеритовый меч",
			"Деревянный топор", "Каменный топор", "Железный топор", "Алмазный топор", "Незеритовый топор", "Трезубец"};
	private static final Item[] WEAPONS = {null, Items.WOODEN_SWORD, Items.STONE_SWORD, Items.IRON_SWORD, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD,
			Items.WOODEN_AXE, Items.STONE_AXE, Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE, Items.TRIDENT};
	private static final String[] OFF_NAMES = {"Нет", "Тотем", "Щит", "Золотое яблоко", "Кристалл", "Жемчуг"};
	private static final Item[] OFFS = {null, Items.TOTEM_OF_UNDYING, Items.SHIELD, Items.GOLDEN_APPLE, Items.END_CRYSTAL, Items.ENDER_PEARL};
	private static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	private final DoubleSetting difficulty = addChoice("Сложность", 1, "Лёгкий", "Средний", "Сложный", "Эксперт", "Максимум");
	private final DoubleSetting mode = addChoice("Режим PvP", 1, "Бисты", "Криты", "Рекриты", "Карт", "Кристаллы", "Манекен (стоит)");
	private final DoubleSetting attacksMe = addToggle("Атакует меня", true);
	private final DoubleSetting knockMe = addToggle("Отбрасывать меня", true);
	private final DoubleSetting virtHp = addToggle("Моё виртуальное HP (полоска)", true);
	private final DoubleSetting autoKit = addToggle("Снаряжение по режиму при смене", true);

	private final DoubleSetting armor = addChoice("Броня", 6, ARMOR_NAMES);
	private final DoubleSetting head = addChoice("Шлем", 0, PIECE_NAMES);
	private final DoubleSetting chest = addChoice("Нагрудник", 0, PIECE_NAMES);
	private final DoubleSetting legs = addChoice("Поножи", 0, PIECE_NAMES);
	private final DoubleSetting boots = addChoice("Ботинки", 0, PIECE_NAMES);
	private final DoubleSetting enchanted = addToggle("Зачарованная броня (Защита IV)", true);
	private final DoubleSetting sharp = addToggle("Острота V на оружии", true);
	private final DoubleSetting main = addChoice("Основная рука", 5, WEAPON_NAMES);
	private final DoubleSetting second = addChoice("Запасное оружие", 0, WEAPON_NAMES);
	private final DoubleSetting off = addChoice("Левая рука", 1, OFF_NAMES);
	private final DoubleSetting totem = addToggle("Бесконечный тотем", false);
	private final DoubleSetting totems = addSetting("Тотемов", 3.0, 0.0, 10.0, 1.0);
	private final DoubleSetting gapples = addSetting("Золотых яблок", 8.0, 0.0, 64.0, 1.0);
	private final DoubleSetting pearlsSet = addSetting("Жемчугов", 4.0, 0.0, 16.0, 1.0);

	private final DoubleSetting autoRespawn = addToggle("Автовозрождение", true);
	private final DoubleSetting health = addSetting("Здоровье", 20.0, 2.0, 40.0, 2.0);
	private final DoubleSetting distance = addSetting("Дистанция появления", 6.0, 1.5, 16.0, 0.5);
	private final DoubleSetting lookAtMe = addToggle("Манекен смотрит на меня", true);
	private final DoubleSetting knockback = addToggle("Отбрасывание бота", true);
	private final DoubleSetting showDamage = addToggle("Урон в экшн-баре", true);

	@SuppressWarnings("unused")
	private final DoubleSetting presetButton = addButton("Взять снаряжение режима", () -> applyPreset(mode.getInt()));
	@SuppressWarnings("unused")
	private final DoubleSetting respawnButton = addButton("Заспавнить заново", this::respawnPressed);
	@SuppressWarnings("unused")
	private final DoubleSetting killButton = addButton("Убить", this::killPressed);
	@SuppressWarnings("unused")
	private final DoubleSetting scoreButton = addButton("Сбросить счёт", () -> {
		wins = 0;
		losses = 0;
	});

	private final Random rnd = new Random();

	private OtherClientPlayerEntity fake;
	private boolean dead;
	private int respawnTimer = -1;
	private int idCounter;

	// Точка возрождения
	private double ax;
	private double ay;
	private double az;
	private boolean anchorSet;
	private ClientWorld anchorWorld;

	// Урон и неуязвимость бота
	private int invul;
	private float lastDamage;

	// Скорость бота (физика своя: на клиенте у чужих игроков её нет)
	private double vx;
	private double vy;
	private double vz;

	// Применённые настройки
	private int appliedGear = -1;
	private int appliedHands = -1;
	private double appliedHealth = -1.0;
	private int appliedMode = -1;

	// Запасы бота
	private int totemsLeft;
	private int gapplesLeft;
	private int pearlsLeft;
	private int absTimer;
	private int regenTicks;

	// ИИ бота
	private int botCd = 100;
	private int cdMax = 13;
	private int reactTimer;
	private int strafeDir = 1;
	private int jumpCd;
	private int sprintBlock;
	private int eatLeft;
	private int eatCd;
	private int pearlFlight;
	private int pearlCd;
	private int shieldCd;
	private int shieldHold;
	private boolean shieldUp;
	private boolean useSecond;
	private int secondHold;
	private int stuck;
	private double stuckX;
	private double stuckZ;
	private int stuckTimer;
	private int idle;
	private int cartTimer = 60;
	private int crystalTimer = 40;
	private int fleeTimer;
	private double fleeX;
	private double fleeZ;
	private Item holdItem;
	private int holdTimer;

	private final List<Crystal> crystals = new ArrayList<>();
	private final List<Cart> carts = new ArrayList<>();

	// Моё виртуальное состояние
	private float vHp = 20.0f;
	private int meInvul;
	private float meLast;
	private int meRegen;
	private boolean meTotemUsed;
	private String msg = "";
	private int msgTicks;
	private int wins;
	private int losses;

	private static final class Crystal {
		EndCrystalEntity e;
		int delay;
		double x;
		double y;
		double z;
	}

	private static final class Cart {
		TntMinecartEntity e;
		int fuse;
		double x;
		double y;
		double z;
	}

	public FakePlayerModule() {
		super("FakePlayer", "PvP bot and test dummy on your client");

		// Регистрируется последним среди модулей, поэтому остальные модули (звуки ударов, частицы,
		// килфид, TargetESP) уже увидели удар. Мы же отменяем настоящий удар, чтобы на сервер
		// не ушёл пакет с несуществующей сущностью.
		AttackEntityCallback.EVENT.register(Guard.attack("FakePlayerModule", (player, world, usedHand, entity, hitResult) -> {
			MinecraftClient mc = MinecraftClient.getInstance();
			if (!world.isClient() || !isEnabled() || player != mc.player) return ActionResult.PASS;
			if (fake != null && entity == fake) {
				onHit(player);
				return ActionResult.SUCCESS;
			}
			for (Crystal c : crystals) {
				if (c.e == entity) {
					c.delay = 0; // удар по кристаллу взрывает его сразу
					return ActionResult.SUCCESS;
				}
			}
			for (Cart c : carts) {
				if (c.e == entity) return ActionResult.SUCCESS;
			}
			return ActionResult.PASS;
		}));

		HudRenderCallback.EVENT.register((ctx, tickDelta) -> {
			try {
				drawHud(ctx);
			} catch (Throwable t) {
				Guard.report("FakePlayerHud", t);
			}
		});
	}

	// ------------------------------------------------------------------ включение

	@Override
	public void onEnable() {
		dead = false;
		respawnTimer = -1;
		resetRound();
		spawn(false);
	}

	@Override
	public void onDisable() {
		clearProjectiles();
		remove();
		dead = false;
		respawnTimer = -1;
	}

	private void respawnPressed() {
		if (!isEnabled()) {
			setEnabled(true);
		} else {
			dead = false;
			respawnTimer = -1;
			resetRound();
			spawn(false);
		}
	}

	private void killPressed() {
		if (isEnabled() && fake != null) {
			fake.setHealth(0.0f);
		}
	}

	/** Новый раунд: и бот, и ты возвращаетесь к полному здоровью, запасы бота обновляются. */
	private void resetRound() {
		MinecraftClient mc = MinecraftClient.getInstance();
		vHp = mc.player != null ? Math.max(1.0f, mc.player.getMaxHealth()) : 20.0f;
		meInvul = 0;
		meLast = 0.0f;
		meTotemUsed = false;
		totemsLeft = totems.getInt();
		gapplesLeft = gapples.getInt();
		pearlsLeft = pearlsSet.getInt();
		absTimer = 0;
		regenTicks = 0;
		eatLeft = 0;
		eatCd = 0;
		pearlFlight = 0;
		pearlCd = 0;
		shieldCd = 0;
		shieldUp = false;
		useSecond = false;
		holdItem = null;
		holdTimer = 0;
		botCd = 100;
		cartTimer = 60;
		crystalTimer = 40;
		fleeTimer = 0;
		clearProjectiles();
	}

	private void clearProjectiles() {
		ClientWorld world = MinecraftClient.getInstance().world;
		for (Crystal c : crystals) removeEntity(world, c.e);
		for (Cart c : carts) removeEntity(world, c.e);
		crystals.clear();
		carts.clear();
	}

	private static void removeEntity(ClientWorld world, Entity e) {
		try {
			if (world != null && e != null && !e.isRemoved()) {
				world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
			}
		} catch (Throwable ignored) {
		}
	}

	// ------------------------------------------------------------------ тик

	@Override
	public void onTick(MinecraftClient client) {
		ClientWorld world = client.world;
		ClientPlayerEntity player = client.player;
		if (world == null || player == null) {
			fake = null;
			crystals.clear();
			carts.clear();
			return;
		}

		tickMe(player);

		if (dead) {
			if (respawnTimer > 0 && --respawnTimer == 0) {
				dead = false;
				respawnTimer = -1;
				resetRound();
				spawn(mode.getInt() == M_DUMMY);
			}
			tickProjectiles(world, player);
			return;
		}

		// Сменился мир, бот пропал или упал в бездну: ставим заново
		boolean lost = fake == null || fake.isRemoved() || fake.getWorld() != world;
		if (!lost && fake.getY() < world.getBottomY() - 10) {
			remove();
			lost = true;
		}
		if (lost) {
			if (fake != null && fake.getWorld() != world) clearProjectiles();
			fake = null;
			spawn(true);
			if (fake == null) return;
		}

		int m = mode.getInt();
		refreshSettings(m);

		if (invul > 0) invul--;

		if (m == M_DUMMY) {
			dummyTick(player);
		} else {
			botTick(world, player, m);
		}

		tickConsumables();
		refreshHands(m);
		tickProjectiles(world, player);

		if (meDead) {
			meDead = false;
			losses++;
			setMsg("Бот победил! Новый раунд, счёт " + wins + " : " + losses);
			resetRound();
			spawn(false);
		}

		if (fake != null && fake.getHealth() <= 0.0f) {
			onKilled(world);
		}
	}

	/** Применяет броню, здоровье и режим, если ты поменял настройки. */
	private void refreshSettings(int m) {
		if (m != appliedMode) {
			if (appliedMode != -1 && autoKit.getBool()) {
				applyPreset(m);
			}
			if (appliedMode != -1) {
				clearProjectiles();
				fleeTimer = 0;
				botCd = 100;
			}
			appliedMode = m;
		}
		int gear = armor.getInt() * 100000 + head.getInt() * 10000 + chest.getInt() * 1000 + legs.getInt() * 100 + boots.getInt() * 10
				+ (enchanted.getBool() ? 1 : 0);
		if (gear != appliedGear) {
			applyGear(fake);
			appliedGear = gear;
		}
		if (Math.abs(health.get() - appliedHealth) > 0.001) {
			applyMaxHealth(fake);
			fake.setHealth(fake.getMaxHealth());
			appliedHealth = health.get();
		}
	}

	/** Снаряжение под выбранный режим. Меняет значения в настройках, их можно потом править руками. */
	private void applyPreset(int m) {
		if (m == M_DUMMY) return;
		armor.set(6.0);
		head.set(0.0);
		chest.set(0.0);
		legs.set(0.0);
		boots.set(0.0);
		enchanted.set(1.0);
		sharp.set(1.0);
		main.set(5.0);
		second.set(m == M_BEASTS ? 10.0 : 0.0);
		off.set(m == M_BEASTS ? 2.0 : 1.0);
		totems.set(3.0);
		gapples.set(8.0);
		pearlsSet.set(4.0);
		if (fake != null) {
			totemsLeft = totems.getInt();
			gapplesLeft = gapples.getInt();
			pearlsLeft = pearlsSet.getInt();
		}
	}

	// ------------------------------------------------------------------ манекен

	private void dummyTick(ClientPlayerEntity player) {
		if (lookAtMe.getBool()) {
			double dx = player.getX() - fake.getX();
			double dz = player.getZ() - fake.getZ();
			double dy = player.getEyeY() - fake.getEyeY();
			float yaw = (float) (MathHelper.atan2(dz, dx) * 57.29577951308232) - 90.0f;
			float pitch = (float) -(MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 57.29577951308232);
			fake.setYaw(yaw);
			fake.setPitch(pitch);
			fake.setHeadYaw(yaw);
			fake.setBodyYaw(yaw);
		}
		physics(0.0, 0.0, false, false, 1.0);
	}

	// ------------------------------------------------------------------ физика бота

	/** wx, wz: куда хочет идти (длина до 1), sprint, jump: прыгнуть, если стоит на земле. */
	private void physics(double wx, double wz, boolean sprint, boolean jump, double speed) {
		boolean ground = fake.isOnGround();
		boolean water = fake.isTouchingWater();
		double len = Math.hypot(wx, wz);
		if (len > 1.0) {
			wx /= len;
			wz /= len;
			len = 1.0;
		}
		if (jump && ground && !water) {
			vy = 0.42;
			if (sprint && len > 0.1) {
				vx += wx / len * 0.2;
				vz += wz / len * 0.2;
			}
		}
		if (len > 1.0e-4) {
			double a;
			if (water) {
				a = 0.02;
			} else if (ground) {
				a = (sprint ? 0.2806 : 0.2158) * speed * (1.0 - 0.546);
			} else {
				a = (sprint ? 0.026 : 0.02) * speed;
			}
			vx += wx * a;
			vz += wz * a;
		}
		if (Math.abs(vx) < 1.0e-5 && Math.abs(vz) < 1.0e-5 && Math.abs(vy) < 0.0785 && ground && len < 1.0e-4) {
			vx = 0.0;
			vz = 0.0;
		}
		fake.move(MovementType.SELF, new Vec3d(vx, vy, vz));
		if (fake.isOnGround() && vy < 0.0) vy = 0.0;
		if (fake.verticalCollision && vy > 0.0) vy = 0.0;
		if (water) {
			vx *= 0.8;
			vz *= 0.8;
			vy = vy * 0.8 - 0.02 + (jump ? 0.06 : 0.0);
		} else {
			double f = ground ? 0.546 : 0.91;
			vx *= f;
			vz *= f;
			vy = (vy - 0.08) * 0.98;
		}
		if (!Double.isFinite(vx) || !Double.isFinite(vy) || !Double.isFinite(vz)) {
			vx = 0.0;
			vy = 0.0;
			vz = 0.0;
		}
	}

	// ------------------------------------------------------------------ ИИ бота

	private void botTick(ClientWorld world, ClientPlayerEntity player, int m) {
		FakeCombat.Profile P = FakeCombat.profile(difficulty.getInt());
		boolean ground = fake.isOnGround();
		boolean falling = !ground && vy < 0.0;

		if (botCd < 1000) botCd++;
		if (jumpCd > 0) jumpCd--;
		if (sprintBlock > 0) sprintBlock--;
		if (eatCd > 0) eatCd--;
		if (pearlCd > 0) pearlCd--;
		if (shieldCd > 0) shieldCd--;
		if (idle > 0) idle--;
		if (holdTimer > 0 && --holdTimer == 0 && eatLeft == 0 && pearlFlight == 0) holdItem = null;

		double dx = player.getX() - fake.getX();
		double dz = player.getZ() - fake.getZ();
		double d = Math.hypot(dx, dz);
		double ux = d > 1.0e-4 ? dx / d : 0.0;
		double uz = d > 1.0e-4 ? dz / d : 0.0;

		// Взгляд с ограничением скорости поворота
		float wantYaw = (float) (MathHelper.atan2(dz, dx) * 57.29577951308232) - 90.0f;
		double dy = player.getEyeY() - fake.getEyeY();
		float wantPitch = (float) -(MathHelper.atan2(dy, Math.max(0.01, d)) * 57.29577951308232);
		float curYaw = fake.getYaw();
		float yawDiff = MathHelper.wrapDegrees(wantYaw - curYaw);
		float yaw = curYaw + MathHelper.clamp(yawDiff, -P.turn, P.turn);
		float pitch = fake.getPitch() + MathHelper.clamp(MathHelper.wrapDegrees(wantPitch - fake.getPitch()), -P.turn, P.turn);
		fake.setYaw(yaw);
		fake.setPitch(MathHelper.clamp(pitch, -85.0f, 85.0f));
		fake.setHeadYaw(yaw);
		fake.setBodyYaw(yaw);
		float yawErr = Math.abs(MathHelper.wrapDegrees(wantYaw - yaw));

		// Расстояние удара до ближайшей точки моего хитбокса
		Vec3d eye = fake.getEyePos();
		Box box = player.getBoundingBox();
		double nx = MathHelper.clamp(eye.x, box.minX, box.maxX);
		double ny = MathHelper.clamp(eye.y, box.minY, box.maxY);
		double nz = MathHelper.clamp(eye.z, box.minZ, box.maxZ);
		double reachDist = eye.distanceTo(new Vec3d(nx, ny, nz));

		boolean canAttack = attacksMe.getBool() && !player.isSpectator();

		// Слишком далеко или застрял: телепорт или жемчуг
		if (d > 70.0) {
			teleportNear(world, player);
			return;
		}
		stuckTimer++;
		if (stuckTimer >= 20) {
			double moved = Math.hypot(fake.getX() - stuckX, fake.getZ() - stuckZ);
			if (moved < 0.6 && d > 8.0 && eatLeft == 0 && pearlFlight == 0 && fleeTimer == 0) {
				stuck++;
			} else {
				stuck = 0;
			}
			stuckX = fake.getX();
			stuckZ = fake.getZ();
			stuckTimer = 0;
			if (stuck >= 4 && !(P.pearls && pearlsLeft > 0)) {
				teleportNear(world, player);
				stuck = 0;
				return;
			}
		}

		// Решения о предметах
		if (eatLeft > 0) {
			tickEat();
		} else if (pearlFlight > 0) {
			tickPearl(world, player);
			if (fake == null) return;
		} else {
			float maxHp = fake.getMaxHealth();
			boolean safeToEat = !P.retreat || d >= 3.2 || fake.getHealth() < maxHp * 0.2f;
			if (gapplesLeft > 0 && eatCd == 0 && fake.getHealth() <= P.eatFrac * maxHp && safeToEat) {
				startEat();
			} else if (P.pearls && pearlsLeft > 0 && pearlCd == 0 && fake.getHealth() > 8.0f && (d > 18.0 || stuck >= 3)) {
				startPearl();
			}
		}

		// Второе оружие против щита (Бисты)
		Item sec = WEAPONS[Math.max(0, Math.min(WEAPONS.length - 1, second.getInt()))];
		if (m == M_BEASTS && player.isBlocking()) secondHold = 25;
		else if (secondHold > 0) secondHold--;
		boolean wantSecond = m == M_BEASTS && sec instanceof AxeItem && secondHold > 0;
		if (wantSecond != useSecond) {
			useSecond = wantSecond;
			botCd = 0;
		}

		// Угрозы: взрывчатка рядом, умные боты убегают
		if (P.retreat) {
			for (Crystal c : crystals) hazard(c.x, c.z, Math.hypot(fake.getX() - c.x, fake.getZ() - c.z), 7.5);
			for (Cart c : carts) hazard(c.x, c.z, Math.hypot(fake.getX() - c.x, fake.getZ() - c.z), 9.0);
		}

		// Движение
		double wx = 0.0;
		double wz = 0.0;
		boolean sprint = false;
		boolean jump = false;
		if (pearlFlight > 0) {
			// стоит и бросает
		} else if (eatLeft > 0) {
			if (P.retreat) {
				wx = -ux;
				wz = -uz;
			}
		} else if (fleeTimer > 0) {
			fleeTimer--;
			double fx = fake.getX() - fleeX;
			double fz = fake.getZ() - fleeZ;
			double fl = Math.hypot(fx, fz);
			if (fl > 1.0e-3) {
				wx = fx / fl;
				wz = fz / fl;
			}
			sprint = true;
		} else if (idle > 0) {
			// зевает (лёгкий уровень)
		} else {
			double desired = switch (m) {
				case M_BEASTS -> 2.0;
				case M_RECRITS -> 2.4;
				case M_CART -> 5.5;
				case M_CRYSTAL -> 4.5;
				default -> 2.7;
			};
			double px = -uz;
			double pz = ux;
			if (d > desired + 0.4) {
				wx = ux;
				wz = uz;
				sprint = d > desired + 1.2 || m == M_BEASTS;
				if (P.strafe >= 0.05f && d < 7.0) {
					wx += px * strafeDir * 0.45;
					wz += pz * strafeDir * 0.45;
				}
			} else if (d < desired - 0.7 && P.retreat) {
				wx = -ux * 0.8;
				wz = -uz * 0.8;
			} else {
				wx = px * strafeDir * 0.7;
				wz = pz * strafeDir * 0.7;
			}
			if (m == M_BEASTS) sprint = true;
			if (rnd.nextFloat() < P.strafe) strafeDir = -strafeDir;
			if (P.strafe < 0.03f && rnd.nextFloat() < 0.004f) idle = 10 + rnd.nextInt(20);
		}

		// Прыжки: препятствие, критический удар, серия критов
		if (fake.horizontalCollision && ground) jump = true;
		if (ground && jumpCd == 0 && eatLeft == 0 && fleeTimer == 0 && idle == 0 && pearlFlight == 0 && canAttack) {
			int remain = (int) (cdMax * 0.95) - botCd;
			switch (m) {
				case M_RECRITS -> {
					if (d <= 4.5) jump = true;
				}
				case M_BEASTS -> {
					if (P.strafe >= 0.05f && d < 4.0 && rnd.nextFloat() < 0.015f) jump = true;
				}
				default -> {
					if (reachDist <= P.reach + 1.4 && remain <= 7) jump = true;
				}
			}
		}
		if (jump) jumpCd = 3;

		// Для критов бот не бежит в воздухе
		if (!ground && m != M_BEASTS) sprint = false;
		if (sprintBlock > 0) sprint = false;
		fake.setSprinting(sprint);

		// Щит
		boolean hasShield = offItem() == Items.SHIELD && shieldCd == 0;
		float cdp = FakeCombat.cdProgress(botCd, cdMax);
		if (hasShield) {
			if (shieldUp && --shieldHold <= 0) shieldUp = false;
			if (!shieldUp && d < 4.2 && player.getAttackCooldownProgress(0.0f) > 0.7f && cdp < 0.8f
					&& rnd.nextFloat() < P.shield * 0.25f) {
				shieldUp = true;
				shieldHold = 8 + rnd.nextInt(10);
			}
		} else {
			shieldUp = false;
		}

		// Атака
		if (canAttack && eatLeft == 0 && pearlFlight == 0) {
			boolean inReach = reachDist <= P.reach && yawErr < 40.0f;
			if (!inReach) {
				reactTimer = P.react;
			} else if (reactTimer > 0) {
				reactTimer--;
			} else {
				boolean want;
				switch (m) {
					case M_BEASTS -> want = cdp >= P.spamCd;
					case M_RECRITS -> want = cdp >= 0.9f && (falling || botCd > cdMax + 6);
					default -> want = P.minCd < 0.9f ? cdp >= P.minCd : (cdp >= 0.9f && (falling || botCd > cdMax + 10));
				}
				if (want) botAttack(player, P, cdp, falling);
			}

			if (fake != null && m == M_CART && cartTimer > 0) cartTimer--;
			else if (fake != null && m == M_CART && d <= 11.0 && carts.size() < 2 && eatLeft == 0) placeCart(world, player, P);
			if (fake != null && m == M_CRYSTAL && crystalTimer > 0) crystalTimer--;
			else if (fake != null && m == M_CRYSTAL && d <= 12.0 && crystals.size() < 2 && eatLeft == 0) placeCrystal(world, player, P);
		}

		if (fake == null) return;

		// Не залезать внутрь игрока
		if (d < 0.75) {
			wx -= ux * 0.6;
			wz -= uz * 0.6;
		}
		physics(wx, wz, sprint, jump, P.speed);
	}

	private void hazard(double hx, double hz, double dist, double radius) {
		if (dist < radius) {
			fleeX = hx;
			fleeZ = hz;
			fleeTimer = Math.max(fleeTimer, 6);
		}
	}

	private void botAttack(ClientPlayerEntity player, FakeCombat.Profile P, float cdp, boolean falling) {
		fake.swingHand(Hand.MAIN_HAND);
		botCd = 0;
		shieldUp = false;
		boolean sprinting = fake.isSprinting();
		boolean kbSprint = sprinting && cdp > 0.9f;
		boolean crit = cdp > 0.9f && falling && !sprinting && !fake.isTouchingWater();
		ClientWorld world = mc().world;
		if (world == null) return;
		if (rnd.nextFloat() > P.accuracy) {
			world.playSound(fake.getX(), fake.getY(), fake.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_NODAMAGE,
					SoundCategory.PLAYERS, 1.0f, 1.0f, false);
			return;
		}
		float base = weaponDmg * FakeCombat.cdScale(cdp);
		float ench = sharp.getBool() && isWeapon(activeWeapon()) ? 3.0f * cdp : 0.0f;
		if (crit) base *= 1.5f;
		float total = base + ench;
		boolean axe = activeWeapon() instanceof AxeItem;
		double kb = 0.4 + (kbSprint ? 0.5 : 0.0);

		SoundEvent snd = crit ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT
				: kbSprint ? SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK
				: cdp > 0.9f ? SoundEvents.ENTITY_PLAYER_ATTACK_STRONG : SoundEvents.ENTITY_PLAYER_ATTACK_WEAK;
		world.playSound(player.getX(), player.getY(), player.getZ(), snd, SoundCategory.PLAYERS, 1.0f, 1.0f, false);
		if (damageMe(total, false, fake.getX(), fake.getZ(), kb, axe)) {
			if (crit) mc().particleManager.addEmitter(player, ParticleTypes.CRIT);
			if (ench > 0.0f) mc().particleManager.addEmitter(player, ParticleTypes.ENCHANTED_HIT);
			if (P.wtap && kbSprint) sprintBlock = 3;
		}
	}

	// ------------------------------------------------------------------ предметы бота

	private void startEat() {
		eatLeft = 32;
		holdItem = Items.GOLDEN_APPLE;
		holdTimer = 0;
	}

	private void tickEat() {
		ClientWorld world = mc().world;
		eatLeft--;
		if (world != null && eatLeft % 4 == 0 && eatLeft > 0) {
			world.playSound(fake.getX(), fake.getY(), fake.getZ(), SoundEvents.ENTITY_GENERIC_EAT, SoundCategory.PLAYERS, 0.8f, 0.9f + rnd.nextFloat() * 0.2f, false);
		}
		if (eatLeft == 0) {
			gapplesLeft--;
			eatCd = 40;
			holdItem = null;
			fake.setAbsorptionAmount(Math.max(fake.getAbsorptionAmount(), 4.0f));
			absTimer = 2400;
			regenTicks = Math.max(regenTicks, 100);
			if (world != null) {
				world.playSound(fake.getX(), fake.getY(), fake.getZ(), SoundEvents.ENTITY_PLAYER_BURP, SoundCategory.PLAYERS, 0.5f, 1.0f, false);
			}
		}
	}

	private void startPearl() {
		pearlFlight = 12;
		pearlsLeft--;
		pearlCd = 100;
		holdItem = Items.ENDER_PEARL;
		holdTimer = 0;
		ClientWorld world = mc().world;
		if (world != null) {
			world.playSound(fake.getX(), fake.getY(), fake.getZ(), SoundEvents.ENTITY_ENDER_PEARL_THROW, SoundCategory.PLAYERS, 0.5f, 0.4f, false);
		}
	}

	private void tickPearl(ClientWorld world, ClientPlayerEntity player) {
		pearlFlight--;
		if (pearlFlight == 0) {
			holdItem = null;
			teleportNear(world, player);
			if (fake != null && fake.getHealth() > 6.0f) {
				fake.setHealth(fake.getHealth() - 5.0f);
				fake.hurtTime = 10;
				fake.maxHurtTime = 10;
			}
		}
	}

	private void teleportNear(ClientWorld world, ClientPlayerEntity player) {
		if (fake == null) return;
		for (int i = 0; i < 6; i++) {
			double ang = rnd.nextDouble() * Math.PI * 2.0;
			double r = 3.0 + rnd.nextDouble() * 1.5;
			double px = player.getX() + Math.cos(ang) * r;
			double pz = player.getZ() + Math.sin(ang) * r;
			double py = groundY(world, px, player.getY(), pz);
			if (Math.abs(py - player.getY()) > 3.0 && i < 5) continue;
			double ox = fake.getX();
			double oy = fake.getY();
			double oz = fake.getZ();
			for (int k = 0; k < 14; k++) {
				world.addParticle(ParticleTypes.PORTAL, ox, oy + 1.0, oz, (rnd.nextDouble() - 0.5) * 0.6, rnd.nextDouble() * 0.4, (rnd.nextDouble() - 0.5) * 0.6);
				world.addParticle(ParticleTypes.PORTAL, px, py + 1.0, pz, (rnd.nextDouble() - 0.5) * 0.6, rnd.nextDouble() * 0.4, (rnd.nextDouble() - 0.5) * 0.6);
			}
			fake.refreshPositionAndAngles(px, py, pz, fake.getYaw(), fake.getPitch());
			vx = 0.0;
			vy = 0.0;
			vz = 0.0;
			world.playSound(px, py, pz, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.0f, false);
			stuck = 0;
			return;
		}
	}

	private void tickConsumables() {
		if (fake == null) return;
		if (absTimer > 0 && --absTimer == 0) fake.setAbsorptionAmount(0.0f);
		if (regenTicks > 0) {
			regenTicks--;
			if (regenTicks % 25 == 0 && fake.getHealth() > 0.0f && fake.getHealth() < fake.getMaxHealth()) {
				fake.setHealth(Math.min(fake.getMaxHealth(), fake.getHealth() + 1.0f));
			}
		}
	}

	// ------------------------------------------------------------------ кристаллы и вагонетки

	private void placeCrystal(ClientWorld world, ClientPlayerEntity player, FakeCombat.Profile P) {
		crystalTimer = P.crystalEvery + rnd.nextInt(P.crystalEvery / 2 + 1);
		for (int tries = 0; tries < 5; tries++) {
			double ang = rnd.nextDouble() * Math.PI * 2.0;
			double r = 1.1 + rnd.nextDouble() * 1.3;
			double px = player.getX() + player.getVelocity().x * 3.0 + Math.cos(ang) * r;
			double pz = player.getZ() + player.getVelocity().z * 3.0 + Math.sin(ang) * r;
			double py = groundY(world, px, player.getY(), pz);
			if (Math.abs(py - player.getY()) > 2.0) continue;
			if (P.retreat && Math.hypot(fake.getX() - px, fake.getZ() - pz) < 6.0) continue;
			try {
				EndCrystalEntity e = new EndCrystalEntity(world, px, py, pz);
				e.setShowBottom(false);
				e.setId(-20000 - (idCounter++ & 0xFFF));
				world.addEntity(e.getId(), e);
				Crystal c = new Crystal();
				c.e = e;
				c.x = px;
				c.y = py;
				c.z = pz;
				c.delay = Math.max(1, P.crystalDelay + rnd.nextInt(3));
				crystals.add(c);
				world.playSound(px, py, pz, SoundEvents.BLOCK_STONE_PLACE, SoundCategory.BLOCKS, 1.0f, 1.0f, false);
				fake.swingHand(Hand.MAIN_HAND);
				holdItem = Items.END_CRYSTAL;
				holdTimer = 8;
			} catch (Throwable t) {
				Guard.report("FakePlayerCrystal", t);
			}
			return;
		}
	}

	private void placeCart(ClientWorld world, ClientPlayerEntity player, FakeCombat.Profile P) {
		cartTimer = P.cartEvery + rnd.nextInt(P.cartEvery / 2 + 1);
		for (int tries = 0; tries < 5; tries++) {
			double px = player.getX() + player.getVelocity().x * 5.0 + (rnd.nextDouble() - 0.5) * 2.0;
			double pz = player.getZ() + player.getVelocity().z * 5.0 + (rnd.nextDouble() - 0.5) * 2.0;
			double py = groundY(world, px, player.getY(), pz);
			if (Math.abs(py - player.getY()) > 2.0) continue;
			if (P.retreat && Math.hypot(fake.getX() - px, fake.getZ() - pz) < 6.0) continue;
			try {
				TntMinecartEntity e = new TntMinecartEntity(world, px, py, pz);
				e.setId(-30000 - (idCounter++ & 0xFFF));
				world.addEntity(e.getId(), e);
				e.handleStatus((byte) 10); // фитиль и мигание
				Cart c = new Cart();
				c.e = e;
				c.x = px;
				c.y = py;
				c.z = pz;
				c.fuse = P.cartFuse;
				carts.add(c);
				world.playSound(px, py, pz, SoundEvents.ENTITY_TNT_PRIMED, SoundCategory.BLOCKS, 1.0f, 1.0f, false);
				fake.swingHand(Hand.MAIN_HAND);
				holdItem = Items.TNT_MINECART;
				holdTimer = 8;
			} catch (Throwable t) {
				Guard.report("FakePlayerCart", t);
			}
			return;
		}
	}

	private void tickProjectiles(ClientWorld world, ClientPlayerEntity player) {
		for (int i = crystals.size() - 1; i >= 0; i--) {
			Crystal c = crystals.get(i);
			if (c.e == null || c.e.isRemoved()) {
				crystals.remove(i);
				continue;
			}
			if (--c.delay <= 0) {
				if (fake != null && fake.squaredDistanceTo(c.x, c.y, c.z) < 64.0 && mode.getInt() != M_DUMMY) fake.swingHand(Hand.MAIN_HAND);
				removeEntity(world, c.e);
				crystals.remove(i);
				explode(world, player, c.x, c.y, c.z, 6.0);
			}
		}
		for (int i = carts.size() - 1; i >= 0; i--) {
			Cart c = carts.get(i);
			if (c.e == null || c.e.isRemoved()) {
				carts.remove(i);
				continue;
			}
			if (--c.fuse <= 0) {
				removeEntity(world, c.e);
				carts.remove(i);
				explode(world, player, c.x, c.y + 0.3, c.z, 4.0);
			}
		}
	}

	private void explode(ClientWorld world, ClientPlayerEntity player, double x, double y, double z, double power) {
		world.addParticle(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 1.0, 0.0, 0.0);
		world.playSound(x, y, z, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 4.0f,
				(1.0f + (rnd.nextFloat() - rnd.nextFloat()) * 0.2f) * 0.7f, false);
		Vec3d c = new Vec3d(x, y, z);
		double q = power * 2.0;

		if (attacksMe.getBool() && !player.isSpectator()) {
			double dist = player.getPos().distanceTo(c);
			if (dist < q) {
				double exp = exposure(world, c, player);
				float dmg = FakeCombat.explosion(dist, power, exp);
				if (dmg > 0.0f) {
					damageMe(dmg, true, x, z, 0.0, false);
					if (knockMe.getBool()) {
						double imp = FakeCombat.impact(dist, power, exp);
						int blast = 0;
						for (ItemStack s : player.getArmorItems()) blast += EnchantmentHelper.getLevel(Enchantments.BLAST_PROTECTION, s);
						imp *= Math.max(0.0, 1.0 - 0.15 * blast);
						Vec3d dir = new Vec3d(player.getX() - x, player.getEyeY() - y, player.getZ() - z);
						if (dir.lengthSquared() > 1.0e-6) {
							player.setVelocity(player.getVelocity().add(dir.normalize().multiply(imp)));
						}
					}
				}
			}
		}

		if (fake != null && !fake.isRemoved()) {
			double dist = fake.getPos().distanceTo(c);
			if (dist < q) {
				double exp = exposure(world, c, fake);
				float dmg = FakeCombat.explosion(dist, power, exp);
				if (dmg > 0.0f) {
					hurtBot(dmg, true, false, 0.0, x, z);
					double imp = FakeCombat.impact(dist, power, exp);
					Vec3d dir = new Vec3d(fake.getX() - x, fake.getEyeY() - y, fake.getZ() - z);
					if (dir.lengthSquared() > 1.0e-6) {
						Vec3d k = dir.normalize().multiply(imp);
						vx += k.x;
						vy += k.y;
						vz += k.z;
					}
				}
			}
		}
	}

	private double exposure(ClientWorld w, Vec3d c, Entity e) {
		Box b = e.getBoundingBox();
		double[] ys = {b.minY + 0.1, (b.minY + b.maxY) / 2.0, b.maxY - 0.1};
		Vec3d start = new Vec3d(c.x, c.y + 0.2, c.z);
		int clear = 0;
		for (double yy : ys) {
			Vec3d t = new Vec3d(e.getX(), yy, e.getZ());
			if (w.raycast(new RaycastContext(start, t, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, e)).getType() == HitResult.Type.MISS) {
				clear++;
			}
		}
		return clear / 3.0;
	}

	// ------------------------------------------------------------------ урон по мне (виртуальный)

	private boolean meDead;

	/** Возвращает true, если урон прошёл. */
	private boolean damageMe(float raw, boolean explosion, double srcX, double srcZ, double kb, boolean axe) {
		MinecraftClient mc = mc();
		ClientPlayerEntity p = mc.player;
		ClientWorld world = mc.world;
		if (p == null || world == null || p.isSpectator() || meDead) return false;

		// Щит: блокирует удары спереди, топор отключает на 5 секунд
		if (!explosion && p.isBlocking() && !p.getItemCooldownManager().isCoolingDown(Items.SHIELD)) {
			Vec3d look = p.getRotationVec(1.0f);
			double bx = srcX - p.getX();
			double bz = srcZ - p.getZ();
			double bl = Math.hypot(bx, bz);
			if (bl > 1.0e-4 && (bx * look.x + bz * look.z) / bl > 0.0) {
				world.playSound(p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1.0f, 1.0f, false);
				if (axe) {
					p.getItemCooldownManager().set(Items.SHIELD, 100);
					world.playSound(p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_SHIELD_BREAK, SoundCategory.PLAYERS, 1.0f, 1.0f, false);
					setMsg("Бот сломал твой щит топором");
				} else {
					setMsg("Удар заблокирован щитом");
				}
				return false;
			}
		}

		float dealt = FakeCombat.armor(raw, (float) p.getAttributeValue(EntityAttributes.GENERIC_ARMOR),
				(float) p.getAttributeValue(EntityAttributes.GENERIC_ARMOR_TOUGHNESS));
		int epf = 0;
		for (ItemStack s : p.getArmorItems()) {
			epf += EnchantmentHelper.getLevel(Enchantments.PROTECTION, s);
			if (explosion) epf += 2 * EnchantmentHelper.getLevel(Enchantments.BLAST_PROTECTION, s);
		}
		dealt = FakeCombat.epf(dealt, epf);
		if (p.hasStatusEffect(StatusEffects.RESISTANCE)) {
			int amp = p.getStatusEffect(StatusEffects.RESISTANCE).getAmplifier();
			dealt *= Math.max(0.0f, 1.0f - 0.2f * (amp + 1));
		}

		float applied;
		if (meInvul > 10) {
			if (dealt <= meLast) return false;
			applied = dealt - meLast;
			meLast = dealt;
		} else {
			applied = dealt;
			meLast = dealt;
			meInvul = 20;
		}

		vHp -= applied;
		meRegen = 0;
		p.hurtTime = 10;
		p.maxHurtTime = 10;
		world.playSound(p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_PLAYER_HURT, SoundCategory.PLAYERS, 1.0f, 1.0f, false);
		if (!explosion && kb > 0.0 && knockMe.getBool()) {
			p.takeKnockback(kb, srcX - p.getX(), srcZ - p.getZ());
		}

		if (vHp <= 0.0f) {
			boolean hasTotem = p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING) || p.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING);
			if (!meTotemUsed && hasTotem) {
				meTotemUsed = true;
				vHp = 1.0f;
				mc.particleManager.addEmitter(p, ParticleTypes.TOTEM_OF_UNDYING, 30);
				world.playSound(p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 1.0f, 1.0f, false);
				setMsg("Тотем спас тебя (виртуально, предмет не тратится)");
			} else {
				vHp = 0.0f;
				meDead = true;
			}
		}
		if (showDamage.getBool() && !meDead) {
			p.sendMessage(Text.literal("Бот ударил: -" + String.format(Locale.ROOT, "%.1f", applied)
					+ " | ты " + String.format(Locale.ROOT, "%.1f", vHp)), true);
		}
		return true;
	}

	private void setMsg(String s) {
		msg = s;
		msgTicks = 70;
	}

	private void tickMe(ClientPlayerEntity player) {
		if (meInvul > 0) meInvul--;
		if (msgTicks > 0) msgTicks--;
		float max = Math.max(1.0f, player.getMaxHealth());
		if (vHp > max) vHp = max;
		if (vHp < max && meInvul == 0 && ++meRegen >= 80) {
			meRegen = 0;
			vHp = Math.min(max, vHp + 1.0f);
		}
	}

	// ------------------------------------------------------------------ удар по боту

	private void onHit(PlayerEntity player) {
		MinecraftClient mc = mc();
		if (mc.world == null || fake == null) return;

		float cooldown = player.getAttackCooldownProgress(0.5f);
		float damage = (float) player.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE);
		float ench = EnchantmentHelper.getAttackDamage(player.getMainHandStack(), net.minecraft.entity.EntityGroup.DEFAULT) * cooldown;
		damage *= 0.2f + cooldown * cooldown * 0.8f;

		// Условия крита как в ванили
		boolean crit = cooldown > 0.9f
				&& player.fallDistance > 0.0f
				&& !player.isOnGround()
				&& !player.isClimbing()
				&& !player.isTouchingWater()
				&& !player.hasStatusEffect(StatusEffects.BLINDNESS)
				&& !player.hasVehicle()
				&& !player.isSprinting();
		if (crit) {
			damage *= 1.5f;
			mc.particleManager.addEmitter(fake, ParticleTypes.CRIT);
		}
		damage += ench;

		// Настоящий удар отменён, поэтому кулдаун оружия сбрасываем сами
		player.resetLastAttackedTicks();

		// Щит бота: топор отключает его
		if (shieldUp && offItem() == Items.SHIELD && mode.getInt() != M_DUMMY) {
			mc.world.playSound(fake.getX(), fake.getY(), fake.getZ(), SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1.0f, 1.0f, false);
			if (player.getMainHandStack().getItem() instanceof AxeItem) {
				shieldCd = 100;
				shieldUp = false;
				mc.world.playSound(fake.getX(), fake.getY(), fake.getZ(), SoundEvents.ITEM_SHIELD_BREAK, SoundCategory.PLAYERS, 1.0f, 1.0f, false);
				if (showDamage.getBool()) player.sendMessage(Text.literal("Щит бота отключён топором"), true);
			} else if (showDamage.getBool()) {
				player.sendMessage(Text.literal("Бот заблокировал удар щитом"), true);
			}
			return;
		}

		double kb = 0.4 + (player.isSprinting() ? 0.5 : 0.0);
		float before = fake.getHealth() + fake.getAbsorptionAmount();
		String note = hurtBot(damage, false, crit, kb, player.getX(), player.getZ());
		if (note != null && showDamage.getBool() && mc.player != null) {
			float applied = Math.max(0.0f, before - (fake.getHealth() + fake.getAbsorptionAmount()));
			String text = "Урон " + String.format(Locale.ROOT, "%.1f", applied) + (crit ? " (крит)" : "") + note;
			mc.player.sendMessage(Text.literal(text), true);
		}
	}

	/** Общий урон по боту (удар или взрыв). Возвращает пометку для экшн-бара или null, если урон не прошёл. */
	private String hurtBot(float raw, boolean explosion, boolean crit, double kb, double fromX, double fromZ) {
		MinecraftClient mc = mc();
		if (mc.world == null || fake == null) return null;

		// Броня по ванильной формуле
		float armorPoints = 0.0f;
		float toughness = 0.0f;
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			ItemStack stack = fake.getEquippedStack(slot);
			if (stack.getItem() instanceof ArmorItem piece) {
				armorPoints += piece.getProtection();
				toughness += piece.getToughness();
			}
		}
		float dealt = raw;
		if (armorPoints > 0.0f) {
			dealt = FakeCombat.armor(dealt, armorPoints, toughness);
		}
		if (enchanted.getBool() && armorPoints > 0.0f) {
			dealt = FakeCombat.epf(dealt, 16); // Защита IV на четырёх вещах
		}

		// Неуязвимость после удара: в первые 10 тиков проходит только урон сверх прежнего
		float applied;
		if (invul > 10) {
			if (dealt <= lastDamage) return null;
			applied = dealt - lastDamage;
			lastDamage = dealt;
		} else {
			applied = dealt;
			lastDamage = dealt;
			invul = 20;
		}

		fake.hurtTime = 10;
		fake.maxHurtTime = 10;
		mc.world.playSound(fake.getX(), fake.getY(), fake.getZ(), SoundEvents.ENTITY_PLAYER_HURT,
				SoundCategory.PLAYERS, 1.0f, 1.0f, false);

		if (!explosion && knockback.getBool()) {
			double dx = fake.getX() - fromX;
			double dz = fake.getZ() - fromZ;
			double len = Math.sqrt(dx * dx + dz * dz);
			if (len < 1.0e-4) {
				dx = 0.0;
				dz = 1.0;
				len = 1.0;
			}
			vx = vx / 2.0 + dx / len * kb;
			vz = vz / 2.0 + dz / len * kb;
			if (fake.isOnGround()) {
				vy = Math.min(0.4, vy / 2.0 + kb);
			}
		}

		// Золотые сердца поглощают урон первыми
		float abs = fake.getAbsorptionAmount();
		if (abs > 0.0f) {
			float take = Math.min(abs, applied);
			fake.setAbsorptionAmount(abs - take);
			applied -= take;
		}

		float left = fake.getHealth() - applied;
		String note;
		if (left <= 0.0f) {
			if (totem.getBool() || totemsLeft > 0) {
				if (!totem.getBool()) totemsLeft--;
				popTotem(mc);
				fake.setHealth(1.0f);
				fake.setAbsorptionAmount(8.0f);
				absTimer = 100;
				regenTicks = 900;
				note = " | тотем сработал, 1 HP" + (totem.getBool() ? "" : ", осталось " + totemsLeft);
			} else {
				fake.setHealth(0.0f); // смерть обработает onTick
				note = " | убит";
			}
		} else {
			fake.setHealth(left);
			note = " | HP " + String.format(Locale.ROOT, "%.1f", left) + "/" + String.format(Locale.ROOT, "%.0f", fake.getMaxHealth());
		}
		return note;
	}

	private void popTotem(MinecraftClient mc) {
		mc.particleManager.addEmitter(fake, ParticleTypes.TOTEM_OF_UNDYING, 30);
		mc.world.playSound(fake.getX(), fake.getY(), fake.getZ(), SoundEvents.ITEM_TOTEM_USE,
				SoundCategory.PLAYERS, 1.0f, 1.0f, false);
	}

	// ------------------------------------------------------------------ смерть и возрождение

	private void onKilled(ClientWorld world) {
		double x = fake.getX();
		double y = fake.getY();
		double z = fake.getZ();
		world.playSound(x, y, z, SoundEvents.ENTITY_PLAYER_DEATH, SoundCategory.PLAYERS, 1.0f, 1.0f, false);
		for (int i = 0; i < 12; i++) {
			world.addParticle(ParticleTypes.POOF,
					x + (rnd.nextDouble() - 0.5) * 0.6,
					y + 0.2 + rnd.nextDouble() * 1.6,
					z + (rnd.nextDouble() - 0.5) * 0.6,
					0.0, 0.03, 0.0);
		}
		remove();
		int m = mode.getInt();
		if (m != M_DUMMY && attacksMe.getBool()) {
			wins++;
			setMsg("Бот повержен! Счёт " + wins + " : " + losses);
		}
		clearProjectiles();
		dead = true;
		respawnTimer = autoRespawn.getBool() ? (m == M_DUMMY ? 1 : 30) : -1;
	}

	// ------------------------------------------------------------------ создание и удаление

	private int gearSig() {
		return armor.getInt() * 100000 + head.getInt() * 10000 + chest.getInt() * 1000 + legs.getInt() * 100 + boots.getInt() * 10
				+ (enchanted.getBool() ? 1 : 0);
	}

	/** keepAnchor: true = на старой точке возрождения, false = новая точка перед тобой. */
	private void spawn(boolean keepAnchor) {
		MinecraftClient mc = mc();
		ClientWorld world = mc.world;
		ClientPlayerEntity player = mc.player;
		if (world == null || player == null) return;
		remove();

		boolean dummy = mode.getInt() == M_DUMMY;
		if (!dummy) keepAnchor = false; // бот появляется перед тобой каждый раз
		if (!keepAnchor || !anchorSet || anchorWorld != world) {
			float yawRad = player.getYaw() * 0.017453292f;
			double dist = distance.get();
			ax = player.getX() - MathHelper.sin(yawRad) * dist;
			az = player.getZ() + MathHelper.cos(yawRad) * dist;
			ay = groundY(world, ax, player.getY(), az);
			anchorSet = true;
			anchorWorld = world;
		}

		// Одинаковый hashCode у всех UUID бота: внешний вид (скин по умолчанию) не меняется при возрождении
		long bits = rnd.nextLong();
		UUID uuid = new UUID(bits, bits);
		OtherClientPlayerEntity e = new OtherClientPlayerEntity(world, new GameProfile(uuid, "FakePlayer"));
		e.setId(-7000 - (idCounter++ & 0xFFF));

		float yaw = (float) (MathHelper.atan2(player.getZ() - az, player.getX() - ax) * 57.29577951308232) - 90.0f;
		e.refreshPositionAndAngles(ax, ay, az, yaw, 0.0f);
		e.setHeadYaw(yaw);
		e.setBodyYaw(yaw);
		e.prevHeadYaw = yaw;
		e.prevBodyYaw = yaw;

		applyMaxHealth(e);
		e.setHealth(e.getMaxHealth());
		applyGear(e);

		world.addEntity(e.getId(), e);
		fake = e;
		appliedGear = gearSig();
		appliedHealth = health.get();
		appliedHands = -1;
		invul = 0;
		lastDamage = 0.0f;
		vx = 0.0;
		vy = 0.0;
		vz = 0.0;
		reactTimer = FakeCombat.profile(difficulty.getInt()).react;
		botCd = 100;
		stuck = 0;
		stuckTimer = 0;
		stuckX = ax;
		stuckZ = az;
		cachedWeapon = null;
		weaponInit = false;
	}

	private void remove() {
		if (fake != null) {
			removeEntity(mc().world, fake);
			fake = null;
		}
	}

	private void applyMaxHealth(OtherClientPlayerEntity e) {
		EntityAttributeInstance inst = e.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
		if (inst != null) inst.setBaseValue(health.get());
	}

	// ------------------------------------------------------------------ снаряжение

	private boolean weaponInit;
	private Item cachedWeapon;
	private float weaponDmg = 1.0f;

	private Item weaponItem(DoubleSetting s) {
		return WEAPONS[Math.max(0, Math.min(WEAPONS.length - 1, s.getInt()))];
	}

	private Item activeWeapon() {
		return useSecond && weaponItem(second) != null ? weaponItem(second) : weaponItem(main);
	}

	private Item offItem() {
		Item it = OFFS[Math.max(0, Math.min(OFFS.length - 1, off.getInt()))];
		if (it == Items.TOTEM_OF_UNDYING && !totem.getBool() && totemsLeft <= 0) return null;
		return it;
	}

	private static boolean isWeapon(Item i) {
		return i != null && (i == Items.TRIDENT || i instanceof AxeItem || i.getTranslationKey().endsWith("_sword"));
	}

	private static double modSum(ItemStack s, EntityAttribute attr) {
		double sum = 0.0;
		try {
			Multimap<EntityAttribute, EntityAttributeModifier> mm = s.getAttributeModifiers(EquipmentSlot.MAINHAND);
			for (EntityAttributeModifier mod : mm.get(attr)) {
				sum += mod.getValue();
			}
		} catch (Throwable ignored) {
		}
		return sum;
	}

	private ItemStack makeStack(Item item, boolean enchant) {
		if (item == null) return ItemStack.EMPTY;
		ItemStack s = new ItemStack(item);
		if (enchant && isWeapon(item)) s.addEnchantment(Enchantments.SHARPNESS, 5);
		return s;
	}

	/** Руки бота: оружие (или предмет, который он сейчас использует) и левая рука. */
	private void refreshHands(int m) {
		if (fake == null) return;
		Item w = activeWeapon();
		if (!weaponInit || w != cachedWeapon) {
			weaponInit = true;
			cachedWeapon = w;
			if (w == null) {
				cdMax = FakeCombat.cdTicks(4.0);
				weaponDmg = 1.0f;
			} else {
				ItemStack s = new ItemStack(w);
				weaponDmg = (float) (1.0 + modSum(s, EntityAttributes.GENERIC_ATTACK_DAMAGE));
				cdMax = FakeCombat.cdTicks(4.0 + modSum(s, EntityAttributes.GENERIC_ATTACK_SPEED));
			}
		}
		Item mainI = holdItem != null ? holdItem : w;
		boolean wantEnch = holdItem == null && sharp.getBool();
		ItemStack curMain = fake.getEquippedStack(EquipmentSlot.MAINHAND);
		boolean mainOk = mainI == null ? curMain.isEmpty()
				: curMain.isOf(mainI) && (!isWeapon(mainI) || curMain.hasEnchantments() == wantEnch);
		if (!mainOk) fake.equipStack(EquipmentSlot.MAINHAND, makeStack(mainI, wantEnch));

		Item offI = offItem();
		ItemStack curOff = fake.getEquippedStack(EquipmentSlot.OFFHAND);
		boolean offOk = offI == null ? curOff.isEmpty() : curOff.isOf(offI);
		if (!offOk) fake.equipStack(EquipmentSlot.OFFHAND, offI == null ? ItemStack.EMPTY : new ItemStack(offI));
	}

	private void applyGear(OtherClientPlayerEntity e) {
		Item[] set = armorSet(armor.getInt());
		for (int i = 0; i < ARMOR_SLOTS.length; i++) {
			Item it = null;
			int piece = pieceSetting(i).getInt();
			if (piece == 0) {
				if (i < set.length) it = set[i];
			} else if (piece >= 2 && piece <= 7) {
				Item[] ps = armorSet(piece - 1);
				if (i < ps.length) it = ps[i];
			} else if (piece == 8) {
				if (i == 0) it = Items.TURTLE_HELMET;
				else if (i == 1) it = Items.ELYTRA;
			}
			ItemStack stack = ItemStack.EMPTY;
			if (it != null) {
				stack = new ItemStack(it);
				if (enchanted.getBool() && it instanceof ArmorItem) {
					stack.addEnchantment(Enchantments.PROTECTION, 4);
				}
			}
			e.equipStack(ARMOR_SLOTS[i], stack);
		}
	}

	private DoubleSetting pieceSetting(int i) {
		return switch (i) {
			case 0 -> head;
			case 1 -> chest;
			case 2 -> legs;
			default -> boots;
		};
	}

	private static Item[] armorSet(int index) {
		return switch (index) {
			case 1 -> new Item[]{Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
			case 2 -> new Item[]{Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS};
			case 3 -> new Item[]{Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS};
			case 4 -> new Item[]{Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
			case 5 -> new Item[]{Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
			case 6 -> new Item[]{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
			default -> new Item[0];
		};
	}

	/** Высота земли под точкой: бот стоит на блоке, а не висит в воздухе. */
	private static double groundY(ClientWorld w, double x, double y, double z) {
		BlockPos.Mutable p = new BlockPos.Mutable(MathHelper.floor(x), MathHelper.floor(y + 1.5), MathHelper.floor(z));
		for (int i = 0; i < 24 && p.getY() > w.getBottomY(); i++) {
			BlockState state = w.getBlockState(p);
			VoxelShape shape = state.getCollisionShape(w, p);
			if (!shape.isEmpty()) {
				return p.getY() + shape.getMax(Direction.Axis.Y);
			}
			p.move(Direction.DOWN);
		}
		return y;
	}

	// ------------------------------------------------------------------ HUD

	private void drawHud(DrawContext ctx) {
		if (!isEnabled() || mode.getInt() == M_DUMMY || !virtHp.getBool() || !attacksMe.getBool()) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null || mc.world == null || mc.options.hudHidden) return;
		int w = ctx.getScaledWindowWidth();
		int bw = 130;
		int x = w / 2 - bw / 2;
		int y = 16;
		float max = Math.max(1.0f, mc.player.getMaxHealth());
		bar(ctx, x, y, bw, vHp / max, 0xFFE23B3B);
		ctx.drawCenteredTextWithShadow(mc.textRenderer, "Ты " + String.format(Locale.ROOT, "%.1f", Math.max(0.0f, vHp)) + " / "
				+ String.format(Locale.ROOT, "%.0f", max), w / 2, y + 9, 0xFFFFFFFF);
		int y2 = y + 22;
		if (fake != null && !fake.isRemoved()) {
			float bmax = Math.max(1.0f, fake.getMaxHealth());
			bar(ctx, x, y2, bw, fake.getHealth() / bmax, 0xFF4F9BE8);
			ctx.drawCenteredTextWithShadow(mc.textRenderer, "Бот " + String.format(Locale.ROOT, "%.1f", Math.max(0.0f, fake.getHealth()))
					+ " / " + String.format(Locale.ROOT, "%.0f", bmax), w / 2, y2 + 9, 0xFFFFFFFF);
		}
		String info = difficulty.getLabels()[difficulty.getInt()] + " · " + mode.getLabels()[mode.getInt()]
				+ "   Счёт " + wins + " : " + losses;
		ctx.drawCenteredTextWithShadow(mc.textRenderer, info, w / 2, y2 + 21, 0xFFC8C8C8);
		if (msgTicks > 0 && !msg.isEmpty()) {
			ctx.drawCenteredTextWithShadow(mc.textRenderer, msg, w / 2, y2 + 33, 0xFFFFD35A);
		}
	}

	private static void bar(DrawContext ctx, int x, int y, int bw, float frac, int color) {
		ctx.fill(x - 1, y - 1, x + bw + 1, y + 7, 0xAA000000);
		int fw = (int) (bw * MathHelper.clamp(frac, 0.0f, 1.0f));
		if (fw > 0) ctx.fill(x, y, x + fw, y + 6, color);
	}
}
