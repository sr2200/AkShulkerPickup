package com.akf.shulkerpicker.bulkbreak;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * プレイヤーごとの一括破壊の状態（設計書 4.11.1）：オン／オフ、スニーク中の動き、道具の種類ごとに今選んでいる壊し方。
 * クライアントから送られ、サーバーはメモリにだけ持つ。
 */
public record BulkBreakMode(boolean enabled, SneakMode sneak, BulkShape pickaxe, BulkShape shovel, BulkShape axe) {
	/** パケットが来るまでのサーバー側の値。オフ。 */
	public static final BulkBreakMode OFF = new BulkBreakMode(false, SneakMode.PAUSE,
			ToolKind.PICKAXE.defaultShapes().getFirst(), ToolKind.SHOVEL.defaultShapes().getFirst(), ToolKind.AXE.defaultShapes().getFirst());

	private static final StreamCodec<ByteBuf, SneakMode> SNEAK_CODEC = ByteBufCodecs.VAR_INT.map(
			i -> i >= 0 && i < SneakMode.values().length ? SneakMode.values()[i] : SneakMode.PAUSE, SneakMode::ordinal);

	public static final StreamCodec<ByteBuf, BulkBreakMode> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, BulkBreakMode::enabled,
			SNEAK_CODEC, BulkBreakMode::sneak,
			BulkShape.STREAM_CODEC, BulkBreakMode::pickaxe,
			BulkShape.STREAM_CODEC, BulkBreakMode::shovel,
			BulkShape.STREAM_CODEC, BulkBreakMode::axe,
			BulkBreakMode::new);

	public BulkShape shape(ToolKind kind) {
		return switch (kind) {
			case PICKAXE -> pickaxe;
			case SHOVEL -> shovel;
			case AXE -> axe;
		};
	}

	/** 今の姿勢で一括破壊するか（オンで、スニーク中の動きに合う）。 */
	public boolean activeFor(boolean sneaking) {
		return enabled && sneak.active(sneaking);
	}
}
