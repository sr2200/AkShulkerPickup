package com.akf.shulkerpicker.client.bulkbreak;

/**
 * 一括破壊の HUD の位置（設計書 4.11.1、決定 #65）。ホットバーの上の真ん中、アクションバーの1行上に出す。
 * Minecraft のクラスに頼らない計算だけにして、単体テスト（BulkBreakHudLayoutTest）で確かめる。
 */
public final class BulkBreakHudLayout {
	/** バニラのアクションバーの、画面の下から文字の上端までの高さ。 */
	public static final int ACTION_BAR_FROM_BOTTOM = 72;
	/**
	 * 画面の下から HUD の文字の上端までの高さ。アクションバーの1行上に出し、
	 * アクションバー、アイテム名（下から 59）、体力・防具などのゲージと重ならないようにする。
	 */
	public static final int OFFSET_FROM_BOTTOM = 84;
	/** 文字が画面より広いときに、左の端から空ける幅。 */
	public static final int MIN_X = 2;

	private BulkBreakHudLayout() {
	}

	/** 文字の左端。真ん中に寄せ、画面より広ければ左の端から {@value #MIN_X} に置く。 */
	public static int x(int guiWidth, int textWidth) {
		return Math.max(MIN_X, (guiWidth - textWidth) / 2);
	}

	/** 文字の上端。 */
	public static int y(int guiHeight) {
		return guiHeight - OFFSET_FROM_BOTTOM;
	}
}
