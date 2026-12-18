package com.flyvisual.module;

import com.flyvisual.config.FlyConfig;
import com.flyvisual.module.impl.ArmorHudModule;
import com.flyvisual.module.impl.AspectRatioModule;
import com.flyvisual.module.impl.HealthIndicatorModule;
import com.flyvisual.module.impl.MacroModule;
import com.flyvisual.module.impl.MouseFixModule;
import com.flyvisual.module.impl.SaturationModule;
import com.flyvisual.module.impl.TargetEspModule;
import com.flyvisual.module.impl.AuraModule;
import com.flyvisual.module.impl.BlockOutlineModule;
import com.flyvisual.module.impl.CapesModule;
import com.flyvisual.module.impl.CrosshairModule;
import com.flyvisual.module.impl.CustomChatModule;
import com.flyvisual.module.impl.DeathScreenModule;
import com.flyvisual.module.impl.EmoteModule;
import com.flyvisual.module.impl.ItemHighlightModule;
import com.flyvisual.module.impl.PetModule;
import com.flyvisual.module.impl.DurabilityWarningModule;
import com.flyvisual.module.impl.ServerIpModule;
import com.flyvisual.module.impl.CoordinatesModule;
import com.flyvisual.module.impl.DamageParticlesModule;
import com.flyvisual.module.impl.OptimizationModule;
import com.flyvisual.module.impl.SmoothChatModule;
import com.flyvisual.module.impl.SmoothAnimationsModule;
import com.flyvisual.module.impl.HatModule;
import com.flyvisual.module.impl.BackpackModule;
import com.flyvisual.module.impl.MaskModule;
import com.flyvisual.module.impl.WingsModule;
import com.flyvisual.module.impl.NotificationsModule;
import com.flyvisual.module.impl.MenuThemeModule;
import com.flyvisual.module.impl.PauseScreenModule;
import com.flyvisual.module.impl.MenuCursorModule;
import com.flyvisual.module.impl.MotionBlurModule;
import com.flyvisual.module.impl.TotemCounterModule;
import com.flyvisual.module.impl.HitSoundsModule;
import com.flyvisual.module.impl.FpsModule;
import com.flyvisual.module.impl.FogModule;
import com.flyvisual.module.impl.FreeLookModule;
import com.flyvisual.module.impl.FullbrightModule;
import com.flyvisual.module.impl.HandOffsetModule;
import com.flyvisual.module.impl.HitColorModule;
import com.flyvisual.module.impl.HitboxModule;
import com.flyvisual.module.impl.KeybindHudModule;
import com.flyvisual.module.impl.LowerFireModule;
import com.flyvisual.module.impl.NoHurtCamModule;
import com.flyvisual.module.impl.MentionModule;
import com.flyvisual.module.impl.PingModule;
import com.flyvisual.module.impl.PotionHudModule;
import com.flyvisual.module.impl.SkyModule;
import com.flyvisual.module.impl.TargetHudModule;
import com.flyvisual.module.impl.TimeChangerModule;
import com.flyvisual.module.impl.TotemAnimationModule;
import com.flyvisual.module.impl.TrailModule;
import com.flyvisual.module.impl.WatermarkModule;
import com.flyvisual.module.impl.WeatherModule;
import com.flyvisual.module.impl.ZoomModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ModuleManager {
	private static final List<Module> MODULES = new ArrayList<>();

	private static FullbrightModule fullbright;
	private static NoHurtCamModule noHurtCam;
	private static LowerFireModule lowerFire;
	private static ZoomModule zoom;
	private static FreeLookModule freeLook;
	private static HandOffsetModule handOffset;
	private static FogModule fog;
	private static MentionModule mention;
	private static PingModule ping;
	private static TimeChangerModule timeChanger;
	private static TotemAnimationModule totem;
	private static HitColorModule hitColor;
	private static CrosshairModule crosshair;
	private static CapesModule capes;
	private static SkyModule sky;
	private static WeatherModule weather;
	private static DamageParticlesModule damageParticles;
	private static OptimizationModule optimization;
	private static SmoothChatModule smoothChat;
	private static SmoothAnimationsModule smoothAnims;
	private static NotificationsModule notifications;
	private static MenuThemeModule menuTheme;
	private static PauseScreenModule pauseScreen;
	private static MotionBlurModule motionBlur;
	private static MenuCursorModule menuCursor;
	private static CustomChatModule customChat;
	private static PetModule pet;
	private static HitboxModule hitbox;
	private static AspectRatioModule aspectRatio;
	private static EmoteModule emotes;
	private static MouseFixModule mouseFix;
	private static com.flyvisual.module.impl.HandsFx hands;
	private static com.flyvisual.module.impl.KillEffectModule killEffect;
	private static com.flyvisual.module.impl.JumpEffectModule jumpEffect;
	private static SaturationModule saturation;
	private static PotionHudModule potionHud;
	private static DeathScreenModule deathScreen;

	private ModuleManager() {
	}

	public static void init() {
		fullbright = new FullbrightModule();
		noHurtCam = new NoHurtCamModule();
		lowerFire = new LowerFireModule();
		zoom = new ZoomModule();
		freeLook = new FreeLookModule();
		handOffset = new HandOffsetModule();
		fog = new FogModule();
		mention = new MentionModule();
		timeChanger = new TimeChangerModule();
		totem = new TotemAnimationModule();
		crosshair = new CrosshairModule();
		capes = new CapesModule();
		sky = new SkyModule();
		weather = new WeatherModule();
		damageParticles = new DamageParticlesModule();
		optimization = new OptimizationModule();
		smoothChat = new SmoothChatModule();
		smoothAnims = new SmoothAnimationsModule();
		notifications = new NotificationsModule();
		motionBlur = new MotionBlurModule();
		menuCursor = new MenuCursorModule();
		customChat = new CustomChatModule();
		pet = new PetModule();
		hitbox = new HitboxModule();
		aspectRatio = new AspectRatioModule();
		emotes = new EmoteModule();
		mouseFix = new MouseFixModule();
		hands = new com.flyvisual.module.impl.HandsFx();
		killEffect = new com.flyvisual.module.impl.KillEffectModule();
		jumpEffect = new com.flyvisual.module.impl.JumpEffectModule();
		saturation = new SaturationModule();
		potionHud = new PotionHudModule();
		deathScreen = new DeathScreenModule();

		// Чтобы добавить новую функцию, создай класс и добавь его сюда.
		// Порядок = порядок в меню.
		MODULES.add(new WatermarkModule());
		MODULES.add(new FpsModule());
		ping = new PingModule();
		MODULES.add(ping);
		MODULES.add(new CoordinatesModule());
		MODULES.add(new KeybindHudModule());
		MODULES.add(new ArmorHudModule());
		MODULES.add(potionHud);
		MODULES.add(new TargetHudModule());
		MODULES.add(new com.flyvisual.module.impl.KillFeedModule());
		MODULES.add(fullbright);
		MODULES.add(noHurtCam);
		MODULES.add(lowerFire);
		MODULES.add(zoom);
		MODULES.add(freeLook);
		MODULES.add(handOffset);
		MODULES.add(hitbox);
		MODULES.add(damageParticles);
		MODULES.add(optimization);
		MODULES.add(notifications);
		MODULES.add(new HitSoundsModule());
		MODULES.add(smoothChat);
		MODULES.add(smoothAnims);
		MODULES.add(new TotemCounterModule());
		MODULES.add(new HatModule());
		MODULES.add(new com.flyvisual.module.impl.EnchantGlintModule());
		MODULES.add(new com.flyvisual.module.impl.CosmeticStyleModule());
		MODULES.add(new BackpackModule());
		com.flyvisual.arcade.ShopRender.init();
		com.flyvisual.arcade.KillTracker.init();
		com.flyvisual.arcade.QuestTracker.init();
		MODULES.add(new MaskModule());
		MODULES.add(new WingsModule());
		hitColor = new HitColorModule();
		MODULES.add(hitColor);
		MODULES.add(fog);
		MODULES.add(mention);
		MODULES.add(timeChanger);
		MODULES.add(new BlockOutlineModule());
		MODULES.add(totem);
		MODULES.add(crosshair);
		MODULES.add(capes);
		MODULES.add(new AuraModule());
		MODULES.add(new com.flyvisual.module.impl.OwnNametagModule());
		MODULES.add(new TrailModule());
		MODULES.add(sky);
		MODULES.add(weather);
		MODULES.add(customChat);
		MODULES.add(new DurabilityWarningModule());
		MODULES.add(new ServerIpModule());
		MODULES.add(new ItemHighlightModule());
		MODULES.add(deathScreen);
		MODULES.add(pet);
		MODULES.add(aspectRatio);
		MODULES.add(saturation);
		MODULES.add(motionBlur);
		MODULES.add(menuCursor);
		MODULES.add(new HealthIndicatorModule());
		MODULES.add(new MacroModule());
		MODULES.add(emotes);
		MODULES.add(mouseFix);
		MODULES.add(hands);
		MODULES.add(killEffect);
		MODULES.add(jumpEffect);
		MODULES.add(new TargetEspModule());
		MODULES.add(new com.flyvisual.module.impl.FakePlayerModule());
		MODULES.add(new com.flyvisual.module.impl.RecordingModule());

		com.flyvisual.gui.HudOverlay.init();
		FlyConfig cfg = FlyConfig.get();
		for (Module m : MODULES) {
			boolean on = cfg.modules.getOrDefault(m.getName(), m.enabledByDefault());
			m.loadState(on);

			if (m instanceof HudModule hud) {
				int[] pos = cfg.positions.get(m.getName());
				if (pos != null && pos.length == 2) {
					hud.setPosition(pos[0], pos[1]);
				}
			}
		}
	}

	/** Применяет заново всё из FlyConfig: включение, настройки, позиции HUD. */
	public static void reloadAll() {
		FlyConfig cfg = FlyConfig.get();
		for (Module m : MODULES) {
			m.applyState(cfg.modules.getOrDefault(m.getName(), m.enabledByDefault()));
			for (DoubleSetting st : m.getSettings()) st.reload();
			if (m instanceof HudModule hud) {
				int[] pos = cfg.positions.get(m.getName());
				if (pos != null && pos.length == 2) hud.setPosition(pos[0], pos[1]);
			}
		}
	}

	// Геттеры для миксинов (могут вернуть null, если мод ещё не загрузился)
	public static NoHurtCamModule noHurtCam() {
		return noHurtCam;
	}

	public static LowerFireModule lowerFire() {
		return lowerFire;
	}

	public static ZoomModule zoom() {
		return zoom;
	}

	public static FreeLookModule freeLook() {
		return freeLook;
	}

	public static HandOffsetModule handOffset() {
		return handOffset;
	}

	public static PingModule ping() {
		return ping;
	}

	public static MentionModule mention() {
		return mention;
	}

	public static FogModule fog() {
		return fog;
	}

	public static TimeChangerModule timeChanger() {
		return timeChanger;
	}

	public static HitColorModule hitColor() {
		return hitColor;
	}

	public static TotemAnimationModule totem() {
		return totem;
	}

	public static CrosshairModule crosshair() {
		return crosshair;
	}

	public static CapesModule capes() {
		return capes;
	}

	public static SmoothChatModule smoothChat() {
		return smoothChat;
	}

	public static PauseScreenModule pauseScreen() {
		return pauseScreen;
	}

	public static MenuThemeModule menuTheme() {
		return menuTheme;
	}

	public static NotificationsModule notifications() {
		return notifications;
	}

	public static SmoothAnimationsModule smoothAnims() {
		return smoothAnims;
	}

	public static void clearCaches() {
		if (optimization != null) optimization.clearCaches();
	}

	public static OptimizationModule optimization() {
		return optimization;
	}

	public static DamageParticlesModule damageParticles() {
		return damageParticles;
	}

	public static PotionHudModule potionHud() {
		return potionHud;
	}

	public static com.flyvisual.module.impl.HandsFx hands() {
		return hands;
	}

	public static MouseFixModule mouseFix() {
		return mouseFix;
	}

	public static EmoteModule emotes() {
		return emotes;
	}

	public static AspectRatioModule aspectRatio() {
		return aspectRatio;
	}

	public static MenuCursorModule menuCursor() {
		return menuCursor;
	}

	public static MotionBlurModule motionBlur() {
		return motionBlur;
	}

	public static SaturationModule saturation() {
		return saturation;
	}

	public static HitboxModule hitbox() {
		return hitbox;
	}

	public static PetModule pet() {
		return pet;
	}

	public static DeathScreenModule deathScreen() {
		return deathScreen;
	}

	public static SkyModule sky() {
		return sky;
	}

	public static WeatherModule weather() {
		return weather;
	}

	public static List<Module> all() {
		return Collections.unmodifiableList(MODULES);
	}

	public static void tick(MinecraftClient client) {
		for (Module m : MODULES) {
			if (m.isEnabled()) {
				try {
					m.onTick(client);
				} catch (Throwable t) {
					com.flyvisual.util.Guard.report("tick:" + m.getName(), t);
				}
			}
		}
	}

	public static void renderHud(DrawContext ctx, float tickDelta) {
		for (Module m : MODULES) {
			if (m.isEnabled() && m instanceof HudModule hud) {
				hud.preLayout();
				// Масштаб считаем вокруг левого верхнего угла модуля
				float s = hud.getScale();
				MatrixStack ms = ctx.getMatrices();
				ms.push();
				if (s != 1.0f) {
					ms.translate((float) hud.getX(), (float) hud.getY(), 0.0f);
					ms.scale(s, s, 1.0f);
					ms.translate((float) -hud.getX(), (float) -hud.getY(), 0.0f);
				}
				com.flyvisual.util.Bold.smooth = s != 1.0f;
				try {
					hud.render(ctx, tickDelta);
				} finally {
					com.flyvisual.util.Bold.smooth = false;
				}
				ms.pop();
			} else if (m.isEnabled()) {
				m.renderOverlay(ctx, tickDelta);
			}
		}
	}

	/** Вызывается при закрытии игры: возвращаем яркость, чтобы она не сохранилась в options.txt. */
	public static void shutdown() {
		com.flyvisual.module.impl.RecordingModule.shutdown();
		if (fullbright != null) {
			fullbright.restore();
		}
		if (customChat != null) {
			customChat.restore();
		}
	}
}
