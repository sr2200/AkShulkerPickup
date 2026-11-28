package com.akf.shulkerpicker.network;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.bulkbreak.BulkBreakMode;
import com.akf.shulkerpicker.bulkbreak.BulkBreakState;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 一括破壊のオン／オフと設定を送るパケット（クライアント → サーバー。設計書 8章）。
 * キーで切り替えたとき、設定を保存したとき、ワールドに入ったときに送る。サーバーは {@link BulkBreakState} に入れるだけ。
 */
public record BulkBreakModePayload(BulkBreakMode mode) implements CustomPacketPayload {
	public static final Type<BulkBreakModePayload> TYPE = new Type<>(AkShulkerPicker.id("bulk_break_mode"));

	public static final StreamCodec<RegistryFriendlyByteBuf, BulkBreakModePayload> STREAM_CODEC =
			BulkBreakMode.STREAM_CODEC.map(BulkBreakModePayload::new, BulkBreakModePayload::mode).cast();

	public static void handle(BulkBreakModePayload payload, ServerPlayNetworking.Context context) {
		BulkBreakState.set(context.player(), payload.mode());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
