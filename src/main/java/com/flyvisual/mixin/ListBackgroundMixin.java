package com.flyvisual.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Вне мира (главное меню, настройки, выбор мира, серверы) вместо «земляного» фона списков и полос
 * рисуем тёмное стекло, чтобы единый фон меню был виден на всех экранах. В мире всё остаётся ванильным.
 */
@Mixin(EntryListWidget.class)
public class ListBackgroundMixin {
	@Redirect(method = "render", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lnet/minecraft/util/Identifier;IIFFIIII)V"))
	private void flyvisual$glass(DrawContext ctx, Identifier tex, int x, int y, float u, float v, int w, int h, int tw, int th) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc != null && mc.world == null) {
			ctx.fill(x, y, x + w, y + h, com.flyvisual.module.impl.ThemeSwitch.silver() ? 0x70101113 : 0x70070412);
		} else {
			ctx.drawTexture(tex, x, y, u, v, w, h, tw, th);
		}
	}
}
