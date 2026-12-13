package com.flyvisual.mixin;

import com.flyvisual.util.SmoothUi;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Smooth Animations: закрытие инвентаря и меню паузы откладывается на время анимации. */
@Mixin(MinecraftClient.class)
public class SmoothSetScreenMixin {
	@Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
	private void flyvisual$smoothClose(Screen screen, CallbackInfo ci) {
		if (SmoothUi.interceptSetScreen((MinecraftClient) (Object) this, screen)) {
			ci.cancel();
		}
	}
}
