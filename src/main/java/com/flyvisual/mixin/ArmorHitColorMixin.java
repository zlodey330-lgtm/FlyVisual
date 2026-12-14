package com.flyvisual.mixin;

import com.flyvisual.fpsboost.FpsHooks;
import com.flyvisual.module.ModuleManager;
import com.flyvisual.module.impl.HitColorModule;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Цвет удара: броня в ваниле не получает вспышку урона, здесь даём ей ту же, если включено «Показывать на броне». */
@Mixin(ArmorFeatureRenderer.class)
public class ArmorHitColorMixin {
	@Redirect(method = {"renderArmorParts", "renderTrim"}, require = 0,
			at = @At(value = "FIELD", target = "Lnet/minecraft/client/render/OverlayTexture;DEFAULT_UV:I"))
	private int flyvisual$armorOverlay() {
		HitColorModule module = ModuleManager.hitColor();
		if (FpsHooks.hurtNow && module != null && module.isEnabled() && module.showOnArmor()) {
			return OverlayTexture.packUv(0, 3);
		}
		return OverlayTexture.DEFAULT_UV;
	}
}
