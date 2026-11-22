package com.akf.shulkerpicker.mixin;

import com.akf.shulkerpicker.logic.PickerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * バンドルに、未登録のピッカーだけ入れられるようにする（設計書 5.3、決定 #42）。
 * canFitInsideContainerItems() は ItemStack を受け取らないので、ItemStack を受け取るこちらで登録状態を見る。
 */
@Mixin(BundleContents.class)
abstract class BundleContentsMixin {
	@Inject(method = "canItemBeInBundle", at = @At("HEAD"), cancellable = true)
	private static void akShulkerPicker$allowUnregisteredPicker(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (PickerData.isPicker(stack)) {
			cir.setReturnValue(PickerData.canBeContained(stack));
		}
	}
}
