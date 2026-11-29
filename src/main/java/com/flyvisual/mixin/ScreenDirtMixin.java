package com.flyvisual.mixin;

import com.flyvisual.gui.BeamScene;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Экраны вне мира, которые рисуют земляной фон напрямую (загрузка, подключение), тоже получают единый фон. */
@Mixin(Screen.class)
public class ScreenDirtMixin {
	@Inject(method = "renderBackgroundTexture", at = @At("HEAD"), cancellable = true, require = 0)
	private void flyvisual$dirt(DrawContext context, CallbackInfo ci) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc == null || mc.world != null) return;
		if (this.getClass().getName().startsWith("com.flyvisual.gui.")) return;
		int w = mc.getWindow().getScaledWidth();
		int h = mc.getWindow().getScaledHeight();
		int mx = (int) (mc.mouse.getX() * w / Math.max(1, mc.getWindow().getWidth()));
		int my = (int) (mc.mouse.getY() * h / Math.max(1, mc.getWindow().getHeight()));
		BeamScene.drawAuto(context, w, h, mx, my);
		ci.cancel();
	}
}
