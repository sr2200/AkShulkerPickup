package com.akf.shulkerpicker.menu;

import com.akf.shulkerpicker.logic.AutoCollector;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

/**
 * 画面を開くときのデータ（設計書 7.1）。使った手と、ピッカーがあるインベントリのスロット番号
 * （ホットバー 0〜8、メイン 9〜35、オフハンド 40）。
 */
public record PickerMenuData(InteractionHand hand, int slot) {
	public static final StreamCodec<RegistryFriendlyByteBuf, PickerMenuData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, data -> data.hand() == InteractionHand.OFF_HAND,
			ByteBufCodecs.VAR_INT, PickerMenuData::slot,
			(offHand, slot) -> new PickerMenuData(offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, slot));

	public static PickerMenuData of(Player player, InteractionHand hand) {
		int slot = hand == InteractionHand.OFF_HAND ? AutoCollector.OFFHAND_SLOT : player.getInventory().getSelectedSlot();
		return new PickerMenuData(hand, slot);
	}

	/** ピッカーが入りうるスロット番号か（メイン 0〜35 とオフハンド）。 */
	public boolean isValidSlot() {
		return (slot >= 0 && slot < 36) || slot == AutoCollector.OFFHAND_SLOT;
	}
}
