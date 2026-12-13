package com.flyvisual.mixin;

import com.flyvisual.util.SmoothUi;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Smooth Animations: полёт предметов между слотами, плавный предмет за курсором и подсветка слота. */
@Mixin(HandledScreen.class)
public abstract class SmoothHandledScreenMixin<T extends ScreenHandler> {
	@Shadow
	protected int x;
	@Shadow
	protected int y;
	@Shadow
	@Final
	protected T handler;

	@Inject(method = "render", at = @At("HEAD"))
	private void flyvisual$itemsHead(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		SmoothUi.handledHead(this.handler, this.x, this.y);
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void flyvisual$itemsTail(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		SmoothUi.handledTail(context, MinecraftClient.getInstance().textRenderer);
	}

	@Inject(method = "drawSlot", at = @At("HEAD"), cancellable = true)
	private void flyvisual$hideArriving(DrawContext context, Slot slot, CallbackInfo ci) {
		if (SmoothUi.slotHidden(slot)) {
			ci.cancel();
		}
	}

	@ModifyArgs(method = "render", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;drawItem(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/item/ItemStack;IILjava/lang/String;)V",
			ordinal = 0))
	private void flyvisual$smoothCursor(Args args) {
		int[] p = SmoothUi.cursorPos((int) args.get(2), (int) args.get(3));
		args.set(2, p[0]);
		args.set(3, p[1]);
	}

	@Inject(method = "drawSlotHighlight", at = @At("HEAD"), cancellable = true)
	private static void flyvisual$smoothHighlight(DrawContext context, int x, int y, int z, CallbackInfo ci) {
		if (SmoothUi.highlight(context, x, y, z)) {
			ci.cancel();
		}
	}
}
