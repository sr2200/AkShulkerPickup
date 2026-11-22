package com.akf.shulkerpicker.mixin;

import com.akf.shulkerpicker.logic.PickerData;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * シュルカーのスロット（置いたシュルカーの画面、中身画面）に、未登録のピッカーだけ置けるようにする（設計書 5.3、決定 #42）。
 * canFitInsideContainerItems() は ItemStack を受け取らないので、ItemStack を受け取るこちらで登録状態を見る。
 */
@Mixin(ShulkerBoxSlot.class)
abstract class ShulkerBoxSlotMixin {
	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void akShulkerPicker$allowUnregisteredPicker(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (PickerData.isPicker(stack)) {
			cir.setReturnValue(PickerData.canBeContained(stack));
		}
	}
}
