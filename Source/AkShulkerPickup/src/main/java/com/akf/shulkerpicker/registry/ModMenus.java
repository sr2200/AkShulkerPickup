package com.akf.shulkerpicker.registry;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.menu.PickerContentsMenu;
import com.akf.shulkerpicker.menu.PickerMenuData;
import com.akf.shulkerpicker.menu.ShulkerPickerMenu;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** 設定画面と中身画面の MenuType（設計書 7.2）。 */
public final class ModMenus {
	public static final ExtendedMenuType<ShulkerPickerMenu, PickerMenuData> SHULKER_PICKER = Registry.register(
			BuiltInRegistries.MENU, AkShulkerPicker.id("shulker_picker"),
			new ExtendedMenuType<>(ShulkerPickerMenu::new, PickerMenuData.STREAM_CODEC));

	public static final ExtendedMenuType<PickerContentsMenu, PickerMenuData> PICKER_CONTENTS = Registry.register(
			BuiltInRegistries.MENU, AkShulkerPicker.id("picker_contents"),
			new ExtendedMenuType<>(PickerContentsMenu::new, PickerMenuData.STREAM_CODEC));

	private ModMenus() {
	}

	public static void init() {
		// クラスを読み込んで static フィールドを登録させる
	}
}
