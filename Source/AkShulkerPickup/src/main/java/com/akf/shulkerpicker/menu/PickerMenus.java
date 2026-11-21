package com.akf.shulkerpicker.menu;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.logic.PickerData;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** 設定画面と中身画面を開く（設計書 7.4）。サーバー側で呼ぶ。 */
public final class PickerMenus {
	private PickerMenus() {
	}

	public static void openSettings(ServerPlayer player, PickerMenuData data) {
		player.openMenu(new Provider(data, false,
				Component.translatable("container." + AkShulkerPicker.MOD_ID + ".picker")));
	}

	public static void openContents(ServerPlayer player, PickerMenuData data) {
		ItemStack picker = player.getInventory().getItem(data.slot());
		ItemStack shulker = PickerData.getStored(picker);
		if (shulker.isEmpty()) {
			return;
		}
		player.openMenu(new Provider(data, true, shulker.getHoverName()));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.SHULKER_BOX_OPEN, SoundSource.PLAYERS, 0.5F, 1.0F);
	}

	private record Provider(PickerMenuData data, boolean contents, Component title)
			implements ExtendedMenuProvider<PickerMenuData> {
		@Override
		public PickerMenuData getScreenOpeningData(ServerPlayer player) {
			return data;
		}

		@Override
		public Component getDisplayName() {
			return title;
		}

		@Override
		public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
			return contents ? new PickerContentsMenu(containerId, inventory, data) : new ShulkerPickerMenu(containerId, inventory, data);
		}
	}
}
