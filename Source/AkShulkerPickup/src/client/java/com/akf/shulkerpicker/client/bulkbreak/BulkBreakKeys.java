package com.akf.shulkerpicker.client.bulkbreak;

import static com.akf.shulkerpicker.client.screen.ScreenText.tr;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.bulkbreak.BulkShape;
import com.akf.shulkerpicker.bulkbreak.ToolKind;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * 一括破壊のキー（設計書 4.11.1）。G：オン／オフ、H：今持っている道具の壊し方、J：壊し方の設定画面。
 * どれもバニラの操作設定で変えられる。
 */
public final class BulkBreakKeys {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(AkShulkerPicker.id("main"));

	public static final KeyMapping TOGGLE = new KeyMapping("key." + AkShulkerPicker.MOD_ID + ".bulk_break_toggle",
			InputConstants.Type.KEYBOARD, InputConstants.KEY_G, CATEGORY);
	public static final KeyMapping SHAPE = new KeyMapping("key." + AkShulkerPicker.MOD_ID + ".bulk_break_shape",
			InputConstants.Type.KEYBOARD, InputConstants.KEY_H, CATEGORY);
	public static final KeyMapping SETTINGS = new KeyMapping("key." + AkShulkerPicker.MOD_ID + ".bulk_break_settings",
			InputConstants.Type.KEYBOARD, InputConstants.KEY_J, CATEGORY);

	private BulkBreakKeys() {
	}

	public static void register() {
		KeyMappingHelper.registerKeyMapping(TOGGLE);
		KeyMappingHelper.registerKeyMapping(SHAPE);
		KeyMappingHelper.registerKeyMapping(SETTINGS);
		ClientTickEvents.END_CLIENT_TICK.register(BulkBreakKeys::tick);
	}

	private static void tick(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		while (TOGGLE.consumeClick()) {
			if (player != null) {
				toggle(player);
			}
		}
		while (SHAPE.consumeClick()) {
			if (player != null) {
				cycleShape(player);
			}
		}
		while (SETTINGS.consumeClick()) {
			if (player != null && minecraft.gui.screen() == null) {
				ToolKind kind = ToolKind.of(player.getMainHandItem());
				minecraft.gui.setScreen(new BulkBreakSettingsScreen(null, kind != null ? kind : ToolKind.PICKAXE));
			}
		}
	}

	private static void toggle(LocalPlayer player) {
		boolean on = !ClientBulkBreakState.enabled();
		ClientBulkBreakState.setEnabled(on);
		if (!on) {
			player.sendOverlayMessage(tr("message", "bulk_break_off"));
			return;
		}
		ToolKind kind = ToolKind.of(player.getMainHandItem());
		if (kind == null) {
			player.sendOverlayMessage(tr("message", "bulk_break_on_no_tool"));
		} else {
			player.sendOverlayMessage(tr("message", "bulk_break_on", ClientBulkBreakState.toolName(kind),
					ClientBulkBreakState.shapeLabel(ClientBulkBreakState.current(kind))));
		}
	}

	private static void cycleShape(LocalPlayer player) {
		ToolKind kind = ToolKind.of(player.getMainHandItem());
		if (kind == null) {
			return;
		}
		BulkShape shape = ClientBulkBreakState.cycle(kind);
		player.sendOverlayMessage(tr("message", "bulk_break_shape", ClientBulkBreakState.toolName(kind),
				ClientBulkBreakState.shapeLabel(shape)));
	}
}
