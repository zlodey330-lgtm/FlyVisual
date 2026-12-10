package com.flyvisual.mixin;

import com.flyvisual.module.ModuleManager;
import com.flyvisual.module.impl.EmoteModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Emotes: для эмоции «Отжимания» кладём модель твоего игрока горизонтально. */
@Mixin(LivingEntityRenderer.class)
public class EmoteRenderMixin {
	private boolean flyvisual$proned;

	@Inject(method = "render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
			at = @At("HEAD"))
	private void flyvisual$proneStart(LivingEntity entity, float yaw, float tickDelta, MatrixStack matrices,
								  VertexConsumerProvider consumers, int light, CallbackInfo ci) {
		flyvisual$proned = false;
		EmoteModule emotes = ModuleManager.emotes();
		if (emotes != null && emotes.premiumActive() && entity instanceof PlayerEntity pp
				&& entity == MinecraftClient.getInstance().player) {
			matrices.push();
			emotes.applyPremiumRoot(matrices, tickDelta, pp);
			flyvisual$proned = true;
		} else if (emotes != null && emotes.wantsProne() && entity instanceof PlayerEntity player
				&& entity == MinecraftClient.getInstance().player) {
			matrices.push();
			emotes.applyProne(matrices, tickDelta, player);
			flyvisual$proned = true;
		}
	}

	@Inject(method = "render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
			at = @At("RETURN"))
	private void flyvisual$proneEnd(LivingEntity entity, float yaw, float tickDelta, MatrixStack matrices,
								VertexConsumerProvider consumers, int light, CallbackInfo ci) {
		if (flyvisual$proned) {
			matrices.pop();
			flyvisual$proned = false;
		}
	}
}
