package com.akf.shulkerpicker.menu;

import com.akf.shulkerpicker.logic.PickerRegistration;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 登録スロット。共通ルールを通るシュルカーを 1 つだけ置ける（設計書 4.6.1）。 */
public class RegisterSlot extends Slot {
	public RegisterSlot(Container container, int slot, int x, int y) {
		super(container, slot, x, y, Slot.Section.CONTAINER);
	}

	/** 空のときだけ置ける（入れ替えはしない。設計書 4.3）。 */
	@Override
	public boolean mayPlace(ItemStack stack) {
		return !hasItem() && PickerRegistration.checkShulker(stack).isEmpty();
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}

	@Override
	public int getMaxStackSize(ItemStack stack) {
		return 1;
	}
}
