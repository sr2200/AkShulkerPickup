package com.akf.shulkerpicker.bulkbreak;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.player.Player;

/**
 * サーバーが持つ、プレイヤーごとの一括破壊の状態（設計書 4.11.1）。メモリにだけ持ち、切断したら消す。
 * ピッカーの設定ではないので、ItemStack にもワールドにも保存しない。
 */
public final class BulkBreakState {
	private static final Map<UUID, BulkBreakMode> MODES = new ConcurrentHashMap<>();

	private BulkBreakState() {
	}

	public static BulkBreakMode get(Player player) {
		return MODES.getOrDefault(player.getUUID(), BulkBreakMode.OFF);
	}

	public static void set(Player player, BulkBreakMode mode) {
		MODES.put(player.getUUID(), mode);
	}

	public static void remove(Player player) {
		MODES.remove(player.getUUID());
	}
}
