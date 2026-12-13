package com.akf.shulkerpicker.network;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.config.ModConfig;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * サーバー設定をクライアントへ送るパケット（設計書 8章）。表示（ツールチップ、一括破壊の HUD と枠）のためだけに使う。
 * 送るのはプレイヤーが参加したときと、サーバー側の設定が変わったとき。
 */
public record ServerConfigPayload(boolean enabled, boolean matchComponents, boolean bulkBreakEnabled, boolean bulkBreakRequirePicker,
		int bulkBreakMaxBlocks,
		double bulkBreakHardnessMargin, List<Identifier> bulkBreakProcessedAllowed) implements CustomPacketPayload {
	/** 許可する加工品の数の上限（受け取るときに大きすぎる一覧を断るため）。 */
	public static final int MAX_PROCESSED_ALLOWED = 4096;

	public static final Type<ServerConfigPayload> TYPE = new Type<>(AkShulkerPicker.id("server_config"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ServerConfigPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, ServerConfigPayload::enabled,
			ByteBufCodecs.BOOL, ServerConfigPayload::matchComponents,
			ByteBufCodecs.BOOL, ServerConfigPayload::bulkBreakEnabled,
			ByteBufCodecs.BOOL, ServerConfigPayload::bulkBreakRequirePicker,
			ByteBufCodecs.VAR_INT, ServerConfigPayload::bulkBreakMaxBlocks,
			ByteBufCodecs.DOUBLE, ServerConfigPayload::bulkBreakHardnessMargin,
			Identifier.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_PROCESSED_ALLOWED)), ServerConfigPayload::bulkBreakProcessedAllowed,
			ServerConfigPayload::new);

	public static ServerConfigPayload current() {
		return new ServerConfigPayload(ModConfig.enabled(), ModConfig.matchComponents(), ModConfig.bulkBreakEnabled(),
				ModConfig.bulkBreakRequirePicker(), ModConfig.bulkBreakMaxBlocks(), ModConfig.bulkBreakHardnessMargin(),
				List.copyOf(ModConfig.bulkBreakProcessedAllowed()));
	}

	/** 接続中の全プレイヤーへ送り直す。サーバーのスレッドで呼ぶ。 */
	public static void broadcast(MinecraftServer server) {
		ServerConfigPayload payload = current();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (ServerPlayNetworking.canSend(player, TYPE)) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
