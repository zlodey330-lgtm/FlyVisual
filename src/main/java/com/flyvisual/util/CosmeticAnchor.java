package com.flyvisual.util;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.RotationAxis;

/**
 * Общая привязка косметики к модели игрока (рюкзак, крылья, шляпа, маска).
 * Повторяет настоящие числа ванильной модели: масштаб игрока 0.9375, при приседании тело опускается
 * (pivot 3.2 px + смещение рендера 0.125) и наклоняется на 0.5 рад вокруг верха корпуса.
 */
public final class CosmeticAnchor {
	public static final float U = 0.9375f;
	/** Половина высоты и глубины корпуса игрока. */
	public static final float HALF_H = 0.375f * U;
	public static final float HALF_D = 0.125f * U;
	/** Центр головы над землёй: стоя и в приседе. */
	public static final float HEAD_STAND = 1.4063f + 0.2344f;
	public static final float HEAD_SNEAK = (24.0f - 4.2f) * U / 16.0f - 0.125f + 0.2344f;
	/** Старые модели были подогнаны под центр груди 1.125 (на 0.07 выше настоящего): сохраняем их вид. */
	public static final float LEGACY_UP = 0.07f;

	/** Поправки под фигуру 3D-персонажа (блоки): спина назад, голова выше, плечи выше. Ставит SkinModule, в остальных случаях 0. */
	public static volatile float backExtra;
	public static volatile float headExtra;
	public static volatile float shoulderExtra;
	/** Карточки предпросмотра рисуют обычную фигуру: поправки на это время не действуют. */
	public static volatile boolean preview;

	private CosmeticAnchor() {
	}

	public static boolean crouching(PlayerEntity p) {
		return p.isInSneakingPose() && !p.isSwimming() && !p.isCrawling() && !p.isFallFlying();
	}

	/**
	 * Вызывать после translate к ногам игрока и поворота на -bodyYaw. Начало координат: центр спины на поверхности корпуса,
	 * Y вверх, перёд игрока в +Z, спина в -Z. В приседе система наклонена вместе с корпусом.
	 */
	public static void body(MatrixStack ms, boolean sneak) {
		if (sneak) {
			ms.translate(0.0, (24.0f - 3.2f) * U / 16.0f - 0.125f + (preview ? 0.0f : shoulderExtra), 0.0);
			ms.multiply(RotationAxis.POSITIVE_X.rotation(0.5f));
		} else {
			ms.translate(0.0, 24.0f * U / 16.0f + (preview ? 0.0f : shoulderExtra), 0.0);
		}
		ms.translate(0.0, -HALF_H, -HALF_D - (preview ? 0.0f : backExtra));
	}

	/** Высота центра головы над ногами для шляп и масок (старая формула давала +0.02 выше в приседе). */
	public static double headCenter(PlayerEntity p, double eyeFallback) {
		return (crouching(p) ? HEAD_SNEAK : eyeFallback + 0.02) + (preview ? 0.0f : headExtra);
	}
}
