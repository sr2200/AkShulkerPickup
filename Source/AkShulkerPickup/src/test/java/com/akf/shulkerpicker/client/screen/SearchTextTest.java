package com.akf.shulkerpicker.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** アイテム一覧の検索で、名前と入力をそろえる（設計書 4.6.5）。前はクライアント GameTest で確かめていた。 */
class SearchTextTest {
	@Test
	void hiraganaBecomesKatakana() {
		assertEquals("ダイヤモンド", SearchText.normalize("だいやもんど"));
		assertEquals("ヴァ", SearchText.normalize("ゔぁ"));
		assertEquals("ヽヾ", SearchText.normalize("ゝゞ"));
	}

	@Test
	void halfWidthKanaBecomesFullWidth() {
		assertEquals("ダイヤモンド", SearchText.normalize("ﾀﾞｲﾔﾓﾝﾄﾞ"));
	}

	@Test
	void fullWidthLatinBecomesHalfWidthLowerCase() {
		assertEquals("diamond", SearchText.normalize("ＤＩＡＭＯＮＤ"));
		assertEquals("stone", SearchText.normalize("Stone"));
		assertEquals("123", SearchText.normalize("１２３"));
	}

	@Test
	void kanjiAndKatakanaStay() {
		// 名前の側も同じようにそろえるので、ひらがなの「の」もカタカナになる（漢字はそのまま）
		assertEquals("ダイヤモンドノ剣", SearchText.normalize("ダイヤモンドの剣"));
	}

	@Test
	void inputAndNameMatchAfterNormalizing() {
		assertTrue(SearchText.normalize("ダイヤモンドの剣").contains(SearchText.normalize("だいや")));
		assertTrue(SearchText.normalize("ダイヤモンドの剣").contains(SearchText.normalize("ﾀﾞｲﾔ")));
		assertEquals("", SearchText.normalize(""));
	}
}
