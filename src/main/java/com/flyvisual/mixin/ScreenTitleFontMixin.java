package com.flyvisual.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Заголовки экранов вне мира («Выбор мира», «Сетевая игра», «Настройки») тоже получают шрифт FlyVisual. */
@Mixin(Screen.class)
public abstract class ScreenTitleFontMixin {
	@Shadow
	@Mutable
	@org.spongepowered.asm.mixin.Final
	protected Text title;

	@Inject(method = "<init>(Lnet/minecraft/text/Text;)V", at = @At("RETURN"), require = 0)
	private void flyvisual$titleFont(Text t, CallbackInfo ci) {
		if (!com.flyvisual.util.UiFont.custom()) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc == null || mc.world != null || title == null) return;
		if (this.getClass().getName().startsWith("com.flyvisual.gui.")) return;
		title = title.copy().fillStyle(com.flyvisual.util.UiFont.style());
	}
}
