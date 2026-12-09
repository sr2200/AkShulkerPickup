package com.akf.shulkerpicker.menu;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 画面を開くときに使ったピッカーのスロット。動かす、捨てる、入れ替える操作をすべて止める（設計書 4.6.4）。 */
public class LockedSlot extends Slot {
	public LockedSlot(Container container, int slot, int x, int y, Slot.Section section) {
		super(container, slot, x, y, section);
	}

	@Override
	public boolean mayPickup(Player player) {
		return false;
	}

	@Override
	public boolean mayPlace(ItemStack stack) {
		return false;
	}

	@Override
	public boolean allowModification(Player player) {
		return false;
	}
}
