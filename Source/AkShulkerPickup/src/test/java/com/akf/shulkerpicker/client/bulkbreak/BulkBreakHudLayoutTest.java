package com.akf.shulkerpicker.client.bulkbreak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 一括破壊の HUD の位置（設計書 4.11.1、決定 #65）。 */
class BulkBreakHudLayoutTest {
	/** バニラのフォントの行の高さ。 */
	private static final int FONT_HEIGHT = 9;
	/** バニラのアイテム名（持ち替えたときに出る名前）の、画面の下から文字の上端までの高さ。 */
	private static final int ITEM_NAME_FROM_BOTTOM = 59;
	/** バニラのホットバーの高さ。 */
	private static final int HOTBAR_HEIGHT = 22;

	@Test
	void centeredHorizontally() {
		assertEquals((427 - 60) / 2, BulkBreakHudLayout.x(427, 60));
		assertEquals(200, BulkBreakHudLayout.x(480, 80));
	}

	@Test
	void staysInsideWhenTextIsWiderThanScreen() {
		assertEquals(BulkBreakHudLayout.MIN_X, BulkBreakHudLayout.x(100, 300));
		assertEquals(BulkBreakHudLayout.MIN_X, BulkBreakHudLayout.x(100, 100));
	}

	@Test
	void aboveActionBarItemNameAndHotbar() {
		for (int guiHeight : new int[] {240, 270, 360, 540}) {
			int top = BulkBreakHudLayout.y(guiHeight);
			int bottom = top + FONT_HEIGHT;
			int actionBarTop = guiHeight - BulkBreakHudLayout.ACTION_BAR_FROM_BOTTOM;
			assertTrue(bottom <= actionBarTop, "アクションバーと重なる（高さ " + guiHeight + "）");
			assertTrue(bottom <= guiHeight - ITEM_NAME_FROM_BOTTOM, "アイテム名と重なる");
			assertTrue(bottom <= guiHeight - HOTBAR_HEIGHT, "ホットバーと重なる");
			assertTrue(top >= 0, "画面の上に出る");
		}
	}

	@Test
	void oneLineAboveActionBar() {
		// アクションバーのすぐ上（1行と少しの間）に出す。離れすぎると画面の真ん中に寄って邪魔になる
		int gap = BulkBreakHudLayout.OFFSET_FROM_BOTTOM - BulkBreakHudLayout.ACTION_BAR_FROM_BOTTOM;
		assertTrue(gap >= FONT_HEIGHT && gap <= FONT_HEIGHT * 2, "アクションバーとの間 " + gap);
	}
}
