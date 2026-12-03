package com.akf.shulkerpicker.client.bulkbreak;

import static com.akf.shulkerpicker.client.screen.ScreenText.tr;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.bulkbreak.BulkBreakRules;
import com.akf.shulkerpicker.bulkbreak.ToolKind;
import com.akf.shulkerpicker.client.ClientServerConfig;
import com.akf.shulkerpicker.config.ModConfig;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * 一括破壊の HUD（設計書 4.11.1、決定 #63、#65）。オンのあいだはいつも、ホットバーの上の真ん中（アクションバーの1行上）に出す。
 * 対象の道具を持っていれば今の壊し方を、持っていなければ「一括破壊：オン」を出す。
 * 今は一括で壊さない状態（道具を持っていない、スニーク中の動きに合わない、サーバー設定で無効）なら灰色にする。
 */
public final class BulkBreakHud {
	private static final int ACTIVE_COLOR = 0xFFFFFFFF;
	private static final int INACTIVE_COLOR = 0xFF909090;

	private BulkBreakHud() {
	}

	public static void register() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, AkShulkerPicker.id("bulk_break"), BulkBreakHud::extract);
	}

	/** 今出す文字。出さないときは null（GameTest でも使う）。 */
	public static Component text(LocalPlayer player) {
		if (player == null || !ClientBulkBreakState.enabled() || player.isSpectator()) {
			return null;
		}
		if (!ClientServerConfig.bulkBreakEnabled()) {
			return tr("hud", "bulk_break_server_disabled");
		}
		if (!BulkBreakRules.pickerRequirementMet(ClientServerConfig.bulkBreakRequirePicker(), player)) {
			return tr("hud", "bulk_break_no_picker");
		}
		ToolKind kind = ToolKind.of(player.getMainHandItem());
		if (kind == null) {
			return tr("hud", "bulk_break_on");
		}
		return tr("hud", "bulk_break", ClientBulkBreakState.shapeLabel(ClientBulkBreakState.current(kind)));
	}

	/** 今は一括で壊す状態か（白で出すか）。 */
	public static boolean active(LocalPlayer player) {
		return ClientServerConfig.bulkBreakEnabled()
				&& BulkBreakRules.pickerRequirementMet(ClientServerConfig.bulkBreakRequirePicker(), player)
				&& ToolKind.of(player.getMainHandItem()) != null
				&& ModConfig.bulkBreakSneak().active(player.isShiftKeyDown());
	}

	private static void extract(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		// F1 で HUD を隠しているときは、ホットバーと一緒にこの要素も呼ばれない
		Minecraft minecraft = Minecraft.getInstance();
		Component text = text(minecraft.player);
		if (text == null) {
			return;
		}
		Font font = minecraft.font;
		// 位置は BulkBreakHudLayout で決める（単体テストで確かめる）
		int x = BulkBreakHudLayout.x(graphics.guiWidth(), font.width(text));
		int y = BulkBreakHudLayout.y(graphics.guiHeight());
		graphics.text(font, text, x, y, active(minecraft.player) ? ACTIVE_COLOR : INACTIVE_COLOR, true);
	}
}
