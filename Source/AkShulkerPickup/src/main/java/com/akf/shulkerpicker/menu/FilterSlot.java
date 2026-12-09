package com.akf.shulkerpicker.menu;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 見本スロット（設計書 4.6.2）。実物は動かさない。クリックの処理は ShulkerPickerMenu#clicked で行い、
 * バニラの取る・置く・ドラッグはすべて通さない。
 */
public class FilterSlot extends Slot {
	public FilterSlot(Container container, int slot, int x, int y) {
		super(container, slot, x, y, Slot.Section.CONTAINER);
	}

	@Override
	public boolean mayPlace(ItemStack stack) {
		return false;
	}

	@Override
	public boolean mayPickup(Player player) {
		return false;
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}
}
