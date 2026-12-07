package com.flyvisual.module.impl;

import com.flyvisual.util.Bold;
import com.flyvisual.config.Theme;
import com.flyvisual.gui.HudEditorScreen;
import com.flyvisual.gui.UiShapes;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.HudModule;
import com.flyvisual.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.util.math.MatrixStack;

import java.util.Locale;

/**
 * Здоровье, броня и расстояние до существа, на которое ты смотришь.
 * Скруглённая панель, плавное появление и исчезновение, полоска здоровья плавно едет,
 * а за ней тянется светлый "след" потерянного здоровья.
 */
public class TargetHudModule extends HudModule {
	private static final int W = 150;
	private static final int BASE_H = 38;
	private static final int CELL = 22;
	private static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	private final DoubleSetting style = addChoice("HUD style", 0, TargetHudStyles.NAMES);
	private final DoubleSetting playersOnly = addToggle("Players only", false);
	private final DoubleSetting showArmor = addToggle("Show armor", true);
	private final DoubleSetting showBar = addToggle("Show durability bar", true);
	private final DoubleSetting showPercent = addToggle("Show durability %", true);

	private LivingEntity target;
	private long lastNanos = System.nanoTime();

	// Последние показанные данные (чтобы панель красиво гасла после потери цели)
	private String shownName = "";
	private float shownHp;
	private final ItemStack[] shownStacks = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
	private float shownFrac = 1.0f;
	private float trailFrac = 1.0f;
	private float alpha;
	private LivingEntity lastTarget;

	public static TargetHudModule INSTANCE;

	public TargetHudModule() {
		super("TargetHUD", "Health and info of the entity you look at", 200, 120);
		INSTANCE = this;
		accentBar = addToggle("Accent bar", true);
	}

	@Override
	public void render(DrawContext ctx, float tickDelta) {
		MinecraftClient mc = mc();
		if (mc.player == null) return;
		TextRenderer tr = mc.textRenderer;

		long nowNanos = System.nanoTime();
		float dt = Math.min((nowNanos - lastNanos) / 1.0e9f, 0.05f);
		lastNanos = nowNanos;

		Entity looked = mc.targetedEntity;
		// Показываем только пока смотришь на моба/игрока. Отвёл прицел: худ плавно скрывается.
		if (looked instanceof LivingEntity living && living != mc.player && !living.isRemoved()
				&& (!playersOnly.getBool() || living instanceof PlayerEntity)
				&& !(living.isInvisible() && !hasArmor(living))) {
			target = living;
		} else {
			target = null;
		}

		boxW = W;

		boolean preview = mc.currentScreen instanceof HudEditorScreen;
		boolean visible = target != null || preview;

		if (target != null) {
			float max = Math.max(1.0f, target.getMaxHealth());
			shownName = target.getName().getString();
			shownHp = target.getHealth();
			for (int i = 0; i < 4; i++) {
				shownStacks[i] = target.getEquippedStack(ARMOR_SLOTS[i]);
			}
			float frac = UiShapes.clamp01(shownHp / max);
			if (target != lastTarget || alpha < 0.05f) {
				shownFrac = frac;
				trailFrac = frac;
			}
			lastTarget = target;
			// Полоска плавно догоняет значение, след отстаёт и тает медленнее
			shownFrac += (frac - shownFrac) * (1.0f - (float) Math.exp(-10.0f * dt));
			if (trailFrac < shownFrac) {
				trailFrac = shownFrac;
			} else {
				trailFrac += (shownFrac - trailFrac) * (1.0f - (float) Math.exp(-2.5f * dt));
			}
		} else if (preview) {
			shownName = "Цель (пример)";
			shownHp = 14.0f;
			shownStacks[0] = damaged(Items.NETHERITE_HELMET, 0.12);
			shownStacks[1] = damaged(Items.DIAMOND_CHESTPLATE, 0.45);
			shownStacks[2] = ItemStack.EMPTY;
			shownStacks[3] = damaged(Items.IRON_BOOTS, 0.8);
			shownFrac = 0.7f;
			trailFrac = 0.85f;
			lastTarget = null;
		}

		alpha += ((visible ? 1.0f : 0.0f) - alpha) * (1.0f - (float) Math.exp(-12.0f * dt));
		if (alpha < 0.02f) {
			alpha = 0.0f;
			return;
		}

		int st = style.getInt();
		TargetHudStyles.Opts o = opts();
		int h = TargetHudStyles.height(st, o);
		boxW = TargetHudStyles.width(st);
		boxH = h;

		// Лёгкий подъём при появлении
		int oy = Math.round((1.0f - alpha) * 5.0f);
		data.name = shownName;
		data.hp = shownHp;
		data.frac = shownFrac;
		data.trail = trailFrac;
		for (int i = 0; i < 4; i++) data.stacks[i] = shownStacks[i];
		data.skin = target instanceof net.minecraft.client.network.AbstractClientPlayerEntity ap ? ap.getSkinTexture()
				: (preview && mc.player != null ? mc.player.getSkinTexture() : null);
		TargetHudStyles.draw(ctx, tr, st, x, y + oy, alpha, data, o);
	}

	private final TargetHudStyles.Data data = new TargetHudStyles.Data();
	private final TargetHudStyles.Opts opts = new TargetHudStyles.Opts();

	private TargetHudStyles.Opts opts() {
		opts.armor = showArmor.getBool();
		opts.bar = showBar.getBool();
		opts.percent = showPercent.getBool();
		opts.accentBar = showAccentBar();
		opts.bg = bg();
		return opts;
	}

	private static ItemStack damaged(net.minecraft.item.Item item, double fraction) {
		ItemStack stack = new ItemStack(item);
		stack.setDamage((int) (stack.getMaxDamage() * fraction));
		return stack;
	}

	private static boolean hasArmor(LivingEntity entity) {
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			if (!entity.getEquippedStack(slot).isEmpty()) return true;
		}
		return false;
	}

	/** Превью для карточки: тот же рисунок и те же настройки (броня, полоска, проценты), что в игре. */
	public static void drawPreview(DrawContext ctx, TextRenderer tr, int style, int px, int py, float frac) {
		TargetHudModule me = INSTANCE;
		MinecraftClient mc = MinecraftClient.getInstance();
		TargetHudStyles.Data d = new TargetHudStyles.Data();
		d.name = mc.player != null ? mc.player.getName().getString() : "Player";
		d.hp = frac * 20.0f;
		d.frac = frac;
		d.trail = Math.min(1.0f, frac + 0.1f);
		d.stacks[0] = damaged(Items.NETHERITE_HELMET, 0.12);
		d.stacks[1] = damaged(Items.DIAMOND_CHESTPLATE, 0.45);
		d.stacks[3] = damaged(Items.IRON_BOOTS, 0.8);
		d.skin = mc.player != null ? mc.player.getSkinTexture() : null;
		TargetHudStyles.Opts o = me != null ? me.opts() : new TargetHudStyles.Opts();
		TargetHudStyles.draw(ctx, tr, style, px, py, 1.0f, d, o);
	}
}
