package com.flyvisual.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Чёткий современный шрифт (Inter) на подписях кнопок экранов вне мира: одиночная игра, серверы, настройки.
 * В мире шрифт остаётся ванильным. Результат кешируется в самой кнопке, чтобы не создавать текст каждый кадр.
 */
@Mixin(ClickableWidget.class)
public abstract class ClickableWidgetFontMixin {
	@Unique
	private static final Style FLY$UI = Style.EMPTY.withFont(new Identifier("flyvisual", "ui"));
	@Unique
	private Text flyvisual$src;
	@Unique
	private Text flyvisual$out;

	@Inject(method = "getMessage", at = @At("RETURN"), cancellable = true, require = 0)
	private void flyvisual$font(CallbackInfoReturnable<Text> cir) {
		if (!((Object) this instanceof PressableWidget)) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc == null || mc.world != null || mc.currentScreen == null) return;
		if (mc.currentScreen.getClass().getName().startsWith("com.flyvisual.gui.")) return;
		Text src = cir.getReturnValue();
		if (src == null) return;
		if (src != flyvisual$src) {
			flyvisual$src = src;
			flyvisual$out = src.copy().fillStyle(FLY$UI);
		}
		cir.setReturnValue(flyvisual$out);
	}
}
