package com.akf.shulkerpicker.network;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.menu.ShulkerPickerMenu;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * アイテム一覧で選んだ見本をサーバーへ送るパケット（設計書 4.6.5、8章）。
 * サーバーは開いている設定画面のメニューに対して、見本スロットと同じ判定をしてから置く。
 */
public record SetFilterSamplePayload(int containerId, int slot, Holder<Item> item) implements CustomPacketPayload {
	public static final Type<SetFilterSamplePayload> TYPE = new Type<>(AkShulkerPicker.id("set_filter_sample"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SetFilterSamplePayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SetFilterSamplePayload::containerId,
			ByteBufCodecs.VAR_INT, SetFilterSamplePayload::slot,
			Item.STREAM_CODEC, SetFilterSamplePayload::item,
			SetFilterSamplePayload::new);

	/** サーバーのスレッドで呼ばれる。 */
	public static void handle(SetFilterSamplePayload payload, ServerPlayNetworking.Context context) {
		ServerPlayer player = context.player();
		if (player.isSpectator()
				|| !(player.containerMenu instanceof ShulkerPickerMenu menu)
				|| menu.containerId != payload.containerId()
				|| !menu.stillValid(player)) {
			return;
		}
		ItemStack sample = new ItemStack(payload.item());
		if (!sample.isItemEnabled(player.level().enabledFeatures())) {
			return;
		}
		menu.setSampleFromList(payload.slot(), sample);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
