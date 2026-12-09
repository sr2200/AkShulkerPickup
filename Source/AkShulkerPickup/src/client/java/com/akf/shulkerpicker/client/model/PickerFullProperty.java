package com.akf.shulkerpicker.client.model;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.logic.PickerData;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * item model の条件 {@code ak_shulker_picker:full}：登録シュルカーが満杯か（設計書 4.1.2、5.2）。
 * 表示のたびに stored_shulker の中身から計算する。
 */
public record PickerFullProperty() implements ConditionalItemModelProperty {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(AkShulkerPicker.MOD_ID, "full");
	public static final MapCodec<PickerFullProperty> MAP_CODEC = MapCodec.unit(new PickerFullProperty());

	/** 条件を登録する（26.4 からクライアントのレジストリ。Fabric API が初期化の終わりまで開けている）。 */
	public static void register() {
		Registry.register(BuiltInClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE, ID, MAP_CODEC);
	}

	@Override
	public boolean get(ItemStack stack, ClientLevel level, LivingEntity owner, int seed, ItemDisplayContext displayContext) {
		return PickerData.isFull(stack);
	}

	@Override
	public MapCodec<PickerFullProperty> type() {
		return MAP_CODEC;
	}
}
