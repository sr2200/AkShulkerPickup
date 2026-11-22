package com.akf.shulkerpicker.client.screen;

import java.text.Normalizer;
import java.util.Locale;

/**
 * アイテム一覧の検索で、名前と入力をそろえる（設計書 4.6.5）。
 * 日本語のアイテム名はほとんどがカタカナなので、ひらがなで入力しても、半角カナで入力しても見つかるようにする。
 */
public final class SearchText {
	private static final int HIRAGANA_START = 0x3041; // ぁ
	private static final int HIRAGANA_END = 0x3096; // ゖ
	private static final int ITERATION_MARK_START = 0x309D; // ゝ
	private static final int ITERATION_MARK_END = 0x309E; // ゞ
	private static final int KATAKANA_OFFSET = 0x60; // ぁ → ァ

	private SearchText() {
	}

	/** NFKC（全角英数字を半角、半角カナを全角に）→ ひらがなをカタカナに → 小文字。 */
	public static String normalize(String text) {
		String nfkc = Normalizer.normalize(text, Normalizer.Form.NFKC);
		StringBuilder sb = new StringBuilder(nfkc.length());
		nfkc.codePoints().forEach(cp -> sb.appendCodePoint(isHiragana(cp) ? cp + KATAKANA_OFFSET : cp));
		return sb.toString().toLowerCase(Locale.ROOT);
	}

	private static boolean isHiragana(int cp) {
		return (cp >= HIRAGANA_START && cp <= HIRAGANA_END) || (cp >= ITERATION_MARK_START && cp <= ITERATION_MARK_END);
	}
}
