package com.flyvisual.mixin;

import com.flyvisual.util.SmoothUi;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.EntryListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Smooth Animations: плавная прокрутка списков (миры, серверы, настройки). */
@Mixin(EntryListWidget.class)
public abstract class SmoothEntryListMixin {
	@Shadow
	private double scrollAmount;

	@Unique
	private double flyvisual$shown = Double.NaN;
	@Unique
	private double flyvisual$real;
	@Unique
	private boolean flyvisual$swapped;
	@Unique
	private long flyvisual$ns;

	@Inject(method = "render", at = @At("HEAD"))
	private void flyvisual$scrollBegin(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		flyvisual$swapped = false;
		float rate = SmoothUi.scrollRate();
		long now = System.nanoTime();
		float dt = flyvisual$ns == 0 ? 0.016f : Math.min(0.1f, (now - flyvisual$ns) / 1.0e9f);
		flyvisual$ns = now;
		double real = this.scrollAmount;
		if (rate <= 0f || Double.isNaN(flyvisual$shown)) {
			flyvisual$shown = real;
			return;
		}
		flyvisual$shown += (real - flyvisual$shown) * (1.0 - Math.exp(-rate * dt));
		if (Math.abs(real - flyvisual$shown) < 0.2) flyvisual$shown = real;
		flyvisual$real = real;
		this.scrollAmount = flyvisual$shown;
		flyvisual$swapped = true;
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void flyvisual$scrollEnd(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (flyvisual$swapped) {
			this.scrollAmount = flyvisual$real;
			flyvisual$swapped = false;
		}
	}
}
