package com.akf.shulkerpicker.registry;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.item.ShulkerPickerItem;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/** アイテムの登録とクリエイティブタブへの追加（設計書 4.1）。 */
public final class ModItems {
	public static final ResourceKey<Item> SHULKER_PICKER_KEY = ResourceKey.create(Registries.ITEM, AkShulkerPicker.id("shulker_picker"));

	public static final ShulkerPickerItem SHULKER_PICKER = Registry.register(BuiltInRegistries.ITEM, SHULKER_PICKER_KEY,
			new ShulkerPickerItem(new Item.Properties().setId(SHULKER_PICKER_KEY).stacksTo(1)));

	private ModItems() {
	}

	public static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> output.accept(SHULKER_PICKER));
	}
}
