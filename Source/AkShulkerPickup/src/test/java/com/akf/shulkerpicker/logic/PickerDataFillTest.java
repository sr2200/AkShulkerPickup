package com.akf.shulkerpicker.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.akf.shulkerpicker.MinecraftTestBootstrap;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 詰まり具合と満杯の判定（設計書 4.1.2）。 */
class PickerDataFillTest {
	private static final double DELTA = 1e-9;

	@BeforeAll
	static void bootstrap() {
		MinecraftTestBootstrap.init();
	}

	private static NonNullList<ItemStack> filled(ItemStack stack) {
		NonNullList<ItemStack> contents = NonNullList.withSize(PickerData.SHULKER_SIZE, ItemStack.EMPTY);
		for (int i = 0; i < contents.size(); i++) {
			contents.set(i, stack.copy());
		}
		return contents;
	}

	@Test
	void emptyShulkerIsZeroAndNotFull() {
		NonNullList<ItemStack> contents = NonNullList.withSize(PickerData.SHULKER_SIZE, ItemStack.EMPTY);
		assertEquals(0, PickerData.fillLevel(contents), DELTA);
		assertFalse(PickerData.isFull(contents));
	}

	@Test
	void allSlotsAtMaxStackIsFull() {
		NonNullList<ItemStack> contents = filled(new ItemStack(Items.COBBLESTONE, 64));
		assertEquals(1, PickerData.fillLevel(contents), DELTA);
		assertTrue(PickerData.isFull(contents));
	}

	@Test
	void allSlotsUsedButNotMaxIsNotFull() {
		NonNullList<ItemStack> contents = filled(new ItemStack(Items.COBBLESTONE, 64));
		contents.set(5, new ItemStack(Items.DIRT, 63));
		assertFalse(PickerData.isFull(contents));
		assertTrue(PickerData.fillLevel(contents) < 1);
	}

	@Test
	void oneEmptySlotIsNotFull() {
		NonNullList<ItemStack> contents = filled(new ItemStack(Items.COBBLESTONE, 64));
		contents.set(26, ItemStack.EMPTY);
		assertFalse(PickerData.isFull(contents));
		assertEquals(26.0 / 27, PickerData.fillLevel(contents), DELTA);
	}

	@Test
	void smallMaxStackCountsAsWholeSlot() {
		// エンダーパールは16個で1スロット分
		NonNullList<ItemStack> contents = filled(new ItemStack(Items.ENDER_PEARL, 16));
		assertTrue(PickerData.isFull(contents));
		contents.set(0, new ItemStack(Items.ENDER_PEARL, 8));
		assertEquals(26.5 / 27, PickerData.fillLevel(contents), DELTA);
		assertFalse(PickerData.isFull(contents));
	}

	@Test
	void unstackableItemsFillTheirSlot() {
		assertTrue(PickerData.isFull(filled(new ItemStack(Items.DIAMOND_SWORD))));
	}
}
