package com.flyvisual.gui.arcade;

import net.minecraft.client.gui.screen.Screen;

/** Магазин открывается в том же интерфейсе, что и квесты: это вкладка «Магазин» единого экрана. */
public class ShopScreen extends QuestScreen {
	public ShopScreen(Screen parent) {
		super(parent, 1);
	}
}
