package com.akf.shulkerpicker.client.screen;

import com.akf.shulkerpicker.AkShulkerPicker;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** 画面の文字の共通処理（設計書 4.6）。 */
public final class ScreenText {
	public static final int TEXT_COLOR = 0xFF404040;
	public static final int HINT_COLOR = 0xFF808080;
	private static final String ELLIPSIS = "…";

	private ScreenText() {
	}

	/** {@code <kind>.ak_shulker_picker.<name>} の翻訳（設計書 7.5）。 */
	public static MutableComponent tr(String kind, String name, Object... args) {
		return Component.translatable(kind + "." + AkShulkerPicker.MOD_ID + "." + name, args);
	}

	/** 幅に収まらなければ、末尾を「…」にして縮める。 */
	public static String fit(Font font, String text, int maxWidth) {
		if (font.width(text) <= maxWidth) {
			return text;
		}
		return font.plainSubstrByWidth(text, maxWidth - font.width(ELLIPSIS)) + ELLIPSIS;
	}
}
