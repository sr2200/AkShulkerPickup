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
import com.akf.shulkerpicker.menu.PickerContentsMenu;
import com.akf.shulkerpicker.menu.ShulkerPickerMenu;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** クライアント側の登録（画面、パケットの受信、ツールチップ、item model の条件、一括破壊のキーと表示）。 */
public class AkShulkerPickerClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// 26.4 から画面はクライアントのレジストリに入れる（Fabric API が初期化の終わりまで開けている）
		Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(ModMenus.SHULKER_PICKER),
				(MenuScreens.ScreenConstructor<ShulkerPickerMenu, ShulkerPickerScreen>) ShulkerPickerScreen::new);
		Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(ModMenus.PICKER_CONTENTS),
				(MenuScreens.ScreenConstructor<PickerContentsMenu, PickerContentsScreen>) PickerContentsScreen::new);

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
