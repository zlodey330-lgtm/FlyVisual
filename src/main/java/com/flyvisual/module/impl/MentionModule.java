package com.flyvisual.module.impl;

import com.flyvisual.config.FlyConfig;
import com.flyvisual.module.DoubleSetting;
import com.flyvisual.module.Module;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Упоминание ника: когда в чате появляется один из твоих ников или слов, играет выбранный звук.
 * Слова редактируются в отдельном окне (кнопка в настройках). Совпадение без учёта регистра, «ё» и «е» равны.
 */
public class MentionModule extends Module {
	private static final String[] NAMES = {"Перезвон", "Колокол", "Арфа", "Капля", "Пинг", "Стекло"};
	private static final String[] IDS = {"mention.chime", "mention.bell", "mention.harp", "mention.drop", "mention.ping", "mention.glass"};
	private static final SoundEvent[] EVENTS = new SoundEvent[IDS.length];

	private final DoubleSetting sound = addChoice("Mention sound", 0, NAMES);
	private final DoubleSetting volume = addSetting("Mention volume", 70.0, 0.0, 100.0, 5.0);
	private final DoubleSetting pitch = addSetting("Mention pitch", 100.0, 50.0, 200.0, 10.0);
	private final DoubleSetting wholeWord = addToggle("Whole words only", false);
	private final DoubleSetting ignoreOwn = addToggle("Ignore own messages", true);
	@SuppressWarnings("unused")
	private final DoubleSetting editButton = addButton("Edit mention words", this::openEditor);
	@SuppressWarnings("unused")
	private final DoubleSetting testButton = addButton("Test mention sound", this::playSound);

	private long lastPlayNs;
	/** Кэш подготовленных слов: пересобирается, когда список изменился. */
	private List<String> cachedSrc;
	private int cachedHash;
	private List<String> cached = List.of();

	public MentionModule() {
		super("Mention", "Plays a sound when your nick is mentioned in chat");
		try {
			ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
				if (!overlay) onMessage(message, null);
			});
			ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, ts) ->
					onMessage(message, sender == null ? null : sender.getName()));
		} catch (Throwable t) {
			org.slf4j.LoggerFactory.getLogger("flyvisual").warn("FlyVisual: Mention не смог подписаться на чат", t);
		}
	}

	private void openEditor() {
		MinecraftClient mc = mc();
		mc.setScreen(new com.flyvisual.gui.arcade.MentionScreen(mc.currentScreen));
	}

	/** Приводит текст к виду для сравнения: нижний регистр, ё как е, без цветовых кодов. */
	public static String norm(String s) {
		if (s == null) return "";
		StringBuilder b = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '§') {
				i++;
				continue;
			}
			b.append(c == 'ё' || c == 'Ё' ? 'е' : c);
		}
		return b.toString().toLowerCase(Locale.ROOT).trim();
	}

	private List<String> words() {
		List<String> src = FlyConfig.get().mentionWords;
		if (src == null) return List.of();
		int h = src.hashCode();
		if (src != cachedSrc || h != cachedHash) {
			List<String> out = new ArrayList<>();
			for (String w : src) {
				String n = norm(w);
				if (!n.isEmpty() && !out.contains(n)) out.add(n);
			}
			cached = out;
			cachedSrc = src;
			cachedHash = h;
		}
		return cached;
	}

	private static boolean wordChar(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}

	/** Есть ли в тексте слово из списка (при включённой настройке только как отдельное слово). */
	boolean matches(String text, boolean whole) {
		for (String w : words()) {
			int from = 0;
			while (true) {
				int i = text.indexOf(w, from);
				if (i < 0) break;
				if (!whole) return true;
				boolean left = i == 0 || !wordChar(text.charAt(i - 1));
				int e = i + w.length();
				boolean right = e >= text.length() || !wordChar(text.charAt(e));
				if (left && right) return true;
				from = i + 1;
			}
		}
		return false;
	}

	/** Сообщение написал ты сам: по профилю отправителя или по началу строки вида «Ник: ...» / «<Ник> ...». */
	private boolean isOwn(String lower, String senderName) {
		MinecraftClient mc = mc();
		if (mc.player == null) return false;
		String me = norm(mc.player.getName().getString());
		if (senderName != null) return norm(senderName).equals(me);
		int i = lower.indexOf(me);
		if (i < 0 || i > 32) return false;
		for (int k = i + me.length(); k < Math.min(lower.length(), i + me.length() + 4); k++) {
			char c = lower.charAt(k);
			if (c == ':' || c == '»' || c == '>' || c == '›') return true;
			if (c != ' ' && c != ']') return false;
		}
		return false;
	}

	private void onMessage(Text message, String senderName) {
		if (!isEnabled() || volume.get() <= 0.0) return;
		try {
			String lower = norm(message.getString());
			if (lower.isEmpty() || words().isEmpty()) return;
			if (!matches(lower, wholeWord.getBool())) return;
			if (ignoreOwn.getBool() && isOwn(lower, senderName)) return;
			long now = System.nanoTime();
			// Не чаще раза в 0,4 с: спам одного слова не превращается в трель
			if (now - lastPlayNs < 400_000_000L) return;
			lastPlayNs = now;
			MinecraftClient.getInstance().execute(this::playSound);
		} catch (Throwable ignored) {
		}
	}

	private static SoundEvent event(int i) {
		if (i < 0 || i >= IDS.length) return null;
		if (EVENTS[i] == null) EVENTS[i] = SoundEvent.of(new Identifier("flyvisual", IDS[i]));
		return EVENTS[i];
	}

	/** Играет выбранный звук (используется и для проверки в настройках). */
	public void playSound() {
		float vol = (float) (volume.get() / 100.0);
		if (vol <= 0f) return;
		SoundEvent ev = event(sound.getInt());
		if (ev == null) return;
		MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(ev, (float) (pitch.get() / 100.0), vol));
	}
}
