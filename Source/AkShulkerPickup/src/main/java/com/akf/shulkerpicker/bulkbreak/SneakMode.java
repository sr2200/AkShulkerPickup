package com.akf.shulkerpicker.bulkbreak;

import java.util.Locale;

/** スニーク中の動き（設計書 4.11.1、Mod 設定 bulkBreakSneak）。 */
public enum SneakMode {
	/** スニーク中は1つだけ壊す（既定）。 */
	PAUSE,
	/** スニークに関係なく一括で壊す。 */
	IGNORE,
	/** スニークしているときだけ一括で壊す。 */
	ONLY;

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** 今の姿勢で一括破壊するか。 */
	public boolean active(boolean sneaking) {
		return switch (this) {
			case PAUSE -> !sneaking;
			case IGNORE -> true;
			case ONLY -> sneaking;
		};
	}

	public static SneakMode byId(String id) {
		for (SneakMode mode : values()) {
			if (mode.id().equals(id)) {
				return mode;
			}
		}
		return null;
	}
}
