package com.flyvisual.mixin;

import com.flyvisual.gui.BeamScene;
import com.flyvisual.gui.TitleNav;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ванильное главное меню нигде не должно показываться. Часть экранов (настройки, список миров, серверы) при Esc
 * закрываются без родителя, и ваниль сама создаёт TitleScreen уже после нашей подмены. Здесь такой экран в тот же кадр,
 * до отрисовки, заменяется своим меню. Если свои меню отключились из-за ошибки, остаётся ванильное с нашим фоном.
 */
@Mixin(TitleScreen.class)
public class TitleScreenBgMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void flyvisual$titleBackground(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc == null) return;
		Object self = this;
		if (self.getClass() == TitleScreen.class && mc.currentScreen == self) {
			Screen own = TitleNav.create();
			if (own != null) {
				mc.setScreen(own);
				ci.cancel();
				return;
			}
		}
		int w = mc.getWindow().getScaledWidth();
		int h = mc.getWindow().getScaledHeight();
		BeamScene.drawAuto(context, w, h, mouseX, mouseY);
	}
}
