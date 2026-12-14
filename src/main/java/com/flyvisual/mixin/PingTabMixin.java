package com.flyvisual.mixin;

import com.flyvisual.module.ModuleManager;
import com.flyvisual.module.impl.PingModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Пинг в TAB числом (в миллисекундах) вместо ванильных палочек. Значение берётся прямо из записи игрока, которую сервер
 * обновляет сам, поэтому цифры точные и меняются без перезапуска: переключатель в настройках «Пинг» действует сразу.
 */
@Mixin(PlayerListHud.class)
public class PingTabMixin {
	/** Запас под самое длинное значение «999ms», чтобы числа не залезали на ники. */
	@ModifyConstant(method = "render", constant = @org.spongepowered.asm.mixin.injection.Constant(intValue = 13), require = 0)
	private int flyvisual$pingColumnWidth(int original) {
		PingModule m = ModuleManager.ping();
		if (m == null || !m.tabNumbers()) return original;
		var tr = MinecraftClient.getInstance().textRenderer;
		return 3 + tr.getWidth(m.tabUnits() ? "9999ms" : "9999");
	}

	@Inject(method = "renderLatencyIcon", at = @At("HEAD"), cancellable = true, require = 0)
	private void flyvisual$numericPing(DrawContext ctx, int width, int x, int y, PlayerListEntry entry, CallbackInfo ci) {
		PingModule m = ModuleManager.ping();
		if (m == null || !m.tabNumbers()) return;
		try {
			var tr = MinecraftClient.getInstance().textRenderer;
			int ping = entry.getLatency();
			String s;
			int color;
			if (ping <= 0) {
				// сервер ещё не прислал значение (только что зашёл): честно «-», а не выдуманное число
				s = "-";
				color = 0xFF8A8A92;
			} else {
				s = m.tabUnits() ? ping + "ms" : String.valueOf(ping);
				if (!m.tabColors()) color = 0xFFFFFFFF;
				else if (ping < 80) color = 0xFF55FF55;
				else if (ping < 150) color = 0xFFFFFF55;
				else if (ping < 300) color = 0xFFFFAA33;
				else color = 0xFFFF5555;
			}
			ctx.drawTextWithShadow(tr, s, x + width - tr.getWidth(s) - 1, y, color);
			ci.cancel();
		} catch (Throwable ignored) {
			// при любой ошибке остаются ванильные палочки
		}
	}
}
