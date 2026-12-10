package com.flyvisual.mixin;

import com.flyvisual.config.FlyConfig;
import com.flyvisual.module.ModuleManager;
import com.flyvisual.module.impl.DeathScreenModule;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {

	/** Подмена ванильных экранов смерти и главного меню на свои (если включено). */
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen flyvisual$replaceScreen(Screen screen) {
		if (screen != null && screen.getClass() == DeathScreen.class) {
			DeathScreenModule module = ModuleManager.deathScreen();
			if (module != null && module.isEnabled()) {
				return module.createScreen();
			}
		}
		// Главное меню: ванильное (и «пустой» экран вне мира, который ваниль превращает в ванильное меню)
		// всегда заменяется своим. Так Esc из любого раздела возвращает в меню клиента.
		boolean vanillaTitle = screen != null && screen.getClass() == TitleScreen.class;
		boolean nothingOutside = screen == null && ((MinecraftClient) (Object) this).world == null;
		if (vanillaTitle || nothingOutside) {
			Screen own = com.flyvisual.gui.TitleNav.create();
			if (own != null) return own;
		}
		return screen;
	}
}
