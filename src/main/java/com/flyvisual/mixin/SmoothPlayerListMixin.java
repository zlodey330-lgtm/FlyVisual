package com.flyvisual.mixin;

import com.flyvisual.util.SmoothUi;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Smooth Animations: плавное появление и исчезновение списка игроков (TAB). */
@Mixin(PlayerListHud.class)
public class SmoothPlayerListMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void flyvisual$tabBegin(DrawContext context, int width, Scoreboard scoreboard, ScoreboardObjective objective, CallbackInfo ci) {
		SmoothUi.tabBegin(context);
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void flyvisual$tabEnd(DrawContext context, int width, Scoreboard scoreboard, ScoreboardObjective objective, CallbackInfo ci) {
		SmoothUi.tabEnd(context);
	}
}
