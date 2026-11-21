package com.akf.shulkerpicker.client;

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

/** クライアント側の登録（画面、パケットの受信、ツールチップ、item model の条件）。 */
public class AkShulkerPickerClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(ModMenus.SHULKER_PICKER, ShulkerPickerScreen::new);
		MenuScreens.register(ModMenus.PICKER_CONTENTS, PickerContentsScreen::new);

		ClientPlayNetworking.registerGlobalReceiver(ServerConfigPayload.TYPE,
				(payload, context) -> ClientServerConfig.set(payload.enabled(), payload.matchComponents()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientServerConfig.reset());

		ItemTooltipCallback.EVENT.register(PickerTooltip::append);

		PickerFullProperty.register();
	}
}
