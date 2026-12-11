package com.flyvisual.util;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.util.ActionResult;

import java.util.HashSet;
import java.util.Set;

/**
 * Защита от вылетов: ошибка внутри нашего обработчика (отрисовка, тик, удар) пишется в лог один раз и не доходит до игры.
 * Если ошибка случилась посреди рисования, общий буфер Draw3d аккуратно закрывается, чтобы не сломать отрисовку ванили.
 */
public final class Guard {
	private static final Set<String> LOGGED = new HashSet<>();

	private Guard() {
	}

	public static void report(String name, Throwable t) {
		try {
			Draw3d.flushActive();
		} catch (Throwable ignored) {
		}
		try {
			synchronized (LOGGED) {
				if (LOGGED.add(name)) {
					com.flyvisual.fpsboost.FpsBoostInit.LOGGER.warn("FlyVisual: ошибка в «" + name + "» перехвачена, игра продолжает работу", t);
				}
			}
		} catch (Throwable ignored) {
		}
	}

	public static WorldRenderEvents.AfterEntities afterEntities(String name, WorldRenderEvents.AfterEntities c) {
		return ctx -> {
			try {
				c.afterEntities(ctx);
			} catch (Throwable t) {
				report(name, t);
			}
		};
	}

	public static WorldRenderEvents.AfterTranslucent afterTranslucent(String name, WorldRenderEvents.AfterTranslucent c) {
		return ctx -> {
			try {
				c.afterTranslucent(ctx);
			} catch (Throwable t) {
				report(name, t);
			}
		};
	}

	public static WorldRenderEvents.AfterSetup afterSetup(String name, WorldRenderEvents.AfterSetup c) {
		return ctx -> {
			try {
				c.afterSetup(ctx);
			} catch (Throwable t) {
				report(name, t);
			}
		};
	}

	public static AttackEntityCallback attack(String name, AttackEntityCallback c) {
		return (p, w, h, e, hit) -> {
			try {
				return c.interact(p, w, h, e, hit);
			} catch (Throwable t) {
				report(name, t);
				return ActionResult.PASS;
			}
		};
	}
}
