package com.flyvisual.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Session;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Позволяет подменить сессию (ник) из окна аккаунтов в главном меню. */
@Mixin(MinecraftClient.class)
public interface SessionAccessor {
	@Mutable
	@Accessor("session")
	void flyvisual$setSession(Session session);
}
