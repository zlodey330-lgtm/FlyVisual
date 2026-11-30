package com.flyvisual.mixin;

import com.flyvisual.module.ModuleManager;
import com.flyvisual.module.impl.HandsFx;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public class PlayerArmShaderMixin {
	/** Hand Shader: после обычной отрисовки руки от первого лица рисуем поверх неё слои шейдера. */
	@Inject(method = "renderArm", at = @At("TAIL"), require = 0)
	private void flyvisual$armShader(MatrixStack matrices, VertexConsumerProvider consumers, int light,
									 AbstractClientPlayerEntity player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		HandsFx hands = ModuleManager.hands();
		if (hands != null) {
			boolean right = arm == ((PlayerEntityRenderer) (Object) this).getModel().rightArm;
			hands.renderArm(matrices, consumers, player, arm, sleeve, right);
		}
	}
}
