package com.akf.shulkerpicker.client.bulkbreak;

import static com.akf.shulkerpicker.client.screen.ScreenText.tr;

import com.akf.shulkerpicker.bulkbreak.BulkBreakMode;
import com.akf.shulkerpicker.bulkbreak.BulkShape;
import com.akf.shulkerpicker.bulkbreak.ToolKind;
import com.akf.shulkerpicker.bulkbreak.ToolShapes;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.network.BulkBreakModePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.chat.Component;

/**
 * クライアントの一括破壊の状態（設計書 4.11.1）。オン／オフは保存せず、ワールドに入るたびにオフから始める。
 * 壊し方の候補は ModConfig に持ち、ファイルに保存する。
 */
public final class ClientBulkBreakState {
	private static boolean enabled;

	private ClientBulkBreakState() {
	}

	public static boolean enabled() {
		return enabled;
	}

	public static void setEnabled(boolean value) {
		enabled = value;
		send();
	}

	/** ワールドに入ったとき：オフにしてサーバーへ送る。 */
	public static void onJoin() {
		enabled = false;
		send();
	}

	public static BulkBreakMode mode() {
		return new BulkBreakMode(enabled, ModConfig.bulkBreakSneak(), current(ToolKind.PICKAXE), current(ToolKind.SHOVEL),
				current(ToolKind.AXE), current(ToolKind.HOE), current(ToolKind.SHEARS));
	}

	public static BulkShape current(ToolKind kind) {
		return ModConfig.toolShapes(kind).current();
	}

	/** 次の候補へ進め、ファイルに保存してサーバーへ送る。 */
	public static BulkShape cycle(ToolKind kind) {
		ToolShapes next = ModConfig.toolShapes(kind).next();
		ModConfig.setToolShapes(kind, next);
		ModConfig.save();
		send();
		return next.current();
	}

	/** 今の状態をサーバーへ送る（接続していなければ何もしない）。 */
	public static void send() {
		if (ClientPlayNetworking.canSend(BulkBreakModePayload.TYPE)) {
			ClientPlayNetworking.send(new BulkBreakModePayload(mode()));
		}
	}

	// ---- 表示する名前 ----

	public static Component toolName(ToolKind kind) {
		return tr("bulk_shape", "tool." + kind.id());
	}

	public static Component typeName(BulkShape.Type type) {
		return tr("bulk_shape", "type." + type.id());
	}

	/** 「3×3×1」「21マス×3層」「つながり」「範囲内のつながり 3×3×1」の形（4.11.1）。 */
	public static Component shapeLabel(BulkShape shape) {
		if (shape.type() == BulkShape.Type.CONNECTED) {
			return typeName(shape.type());
		}
		int[] size = shape.rectangleSize();
		Component area = size != null
				? tr("bulk_shape", "area", size[0], size[1], shape.depth())
				: tr("bulk_shape", "area_custom", shape.cellCount(), shape.depth());
		if (shape.type() == BulkShape.Type.CONNECTED_AREA) {
			return tr("bulk_shape", "connected_area", area);
		}
		return area;
	}
}
