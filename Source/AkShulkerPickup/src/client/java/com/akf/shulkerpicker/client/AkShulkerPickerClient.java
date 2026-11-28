package com.akf.shulkerpicker.client;

import com.akf.shulkerpicker.client.bulkbreak.BulkBreakHud;
import com.akf.shulkerpicker.client.bulkbreak.BulkBreakKeys;
import com.akf.shulkerpicker.client.bulkbreak.BulkBreakPreview;
import com.akf.shulkerpicker.client.bulkbreak.ClientBulkBreakState;
import com.akf.shulkerpicker.client.model.PickerFullProperty;
import com.akf.shulkerpicker.client.screen.PickerContentsScreen;
import com.akf.shulkerpicker.client.screen.ShulkerPickerScreen;
import com.akf.shulkerpicker.client.tooltip.PickerTooltip;
import com.akf.shulkerpicker.network.ServerConfigPayload;
import com.akf.shulkerpicker.registry.ModMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.MenuScreens;

/** クライアント側の登録（画面、パケットの受信、ツールチップ、item model の条件、一括破壊のキーと表示）。 */
public class AkShulkerPickerClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(ModMenus.SHULKER_PICKER, ShulkerPickerScreen::new);
		MenuScreens.register(ModMenus.PICKER_CONTENTS, PickerContentsScreen::new);

		ClientPlayNetworking.registerGlobalReceiver(ServerConfigPayload.TYPE,
				(payload, context) -> ClientServerConfig.set(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientServerConfig.reset());
		// 一括破壊（設計書 4.11）。ワールドに入るたびにオフから始め、サーバーへ送る
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ClientBulkBreakState.onJoin());
		BulkBreakKeys.register();
		BulkBreakHud.register();
		BulkBreakPreview.register();

		ItemTooltipCallback.EVENT.register(PickerTooltip::append);

		PickerFullProperty.register();
	}
}
