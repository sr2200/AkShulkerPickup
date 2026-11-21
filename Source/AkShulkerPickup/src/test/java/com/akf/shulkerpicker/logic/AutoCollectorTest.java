package com.akf.shulkerpicker.logic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.akf.shulkerpicker.MinecraftTestBootstrap;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 自動収納の入れ方（設計書 4.5）。 */
class AutoCollectorTest {
	@BeforeAll
	static void bootstrap() {
		MinecraftTestBootstrap.init();
	}

	private static NonNullList<ItemStack> shulker() {
		return NonNullList.withSize(PickerData.SHULKER_SIZE, ItemStack.EMPTY);
	}

	@Test
	void stacksOntoSameItemBeforeEmptySlots() {
		NonNullList<ItemStack> contents = shulker();
		contents.set(3, new ItemStack(Items.COBBLESTONE, 60));
		ItemStack picked = new ItemStack(Items.COBBLESTONE, 10);

		int inserted = AutoCollector.insert(contents, picked, picked.getCount());

		assertEquals(10, inserted);
		assertEquals(64, contents.get(3).getCount());
		// 重ねきれない分は先頭の空きスロットへ
		assertEquals(Items.COBBLESTONE, contents.get(0).getItem());
		assertEquals(6, contents.get(0).getCount());
		// 拾ったスタック自体は変えない
		assertEquals(10, picked.getCount());
	}

	@Test
	void doesNotStackDifferentComponents() {
		NonNullList<ItemStack> contents = shulker();
		ItemStack named = new ItemStack(Items.COBBLESTONE, 1);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("x"));
		contents.set(0, named);

		AutoCollector.insert(contents, new ItemStack(Items.COBBLESTONE, 5), 5);

		assertEquals(1, contents.get(0).getCount());
		assertEquals(5, contents.get(1).getCount());
	}

	@Test
	void respectsMaxStackSize() {
		NonNullList<ItemStack> contents = shulker();
		ItemStack pearls = new ItemStack(Items.ENDER_PEARL, 16);
		contents.set(0, new ItemStack(Items.ENDER_PEARL, 10));

		int inserted = AutoCollector.insert(contents, pearls, 16);

		assertEquals(16, inserted);
		assertEquals(16, contents.get(0).getCount());
		assertEquals(10, contents.get(1).getCount());
	}

	@Test
	void returnsOnlyWhatFitsWhenNearlyFull() {
		NonNullList<ItemStack> contents = shulker();
		for (int i = 0; i < contents.size(); i++) {
			contents.set(i, new ItemStack(Items.DIRT, 64));
		}
		contents.set(26, new ItemStack(Items.COBBLESTONE, 50));

		int inserted = AutoCollector.insert(contents, new ItemStack(Items.COBBLESTONE, 20), 20);

		assertEquals(14, inserted);
		assertEquals(64, contents.get(26).getCount());
	}

	@Test
	void fullShulkerTakesNothing() {
		NonNullList<ItemStack> contents = shulker();
		for (int i = 0; i < contents.size(); i++) {
			contents.set(i, new ItemStack(Items.DIRT, 64));
		}
		assertEquals(0, AutoCollector.insert(contents, new ItemStack(Items.COBBLESTONE, 1), 1));
	}

	@Test
	void overflowGoesToNextShulker() {
		// 1つ目に入りきらなかった分を2つ目に回す（collect と同じ回し方）
		NonNullList<ItemStack> first = shulker();
		for (int i = 0; i < first.size(); i++) {
			first.set(i, new ItemStack(Items.DIRT, 64));
		}
		first.set(0, new ItemStack(Items.COBBLESTONE, 60));
		NonNullList<ItemStack> second = shulker();
		ItemStack picked = new ItemStack(Items.COBBLESTONE, 30);

		int total = AutoCollector.insert(first, picked, picked.getCount());
		total += AutoCollector.insert(second, picked, picked.getCount() - total);

		assertEquals(30, total);
		assertEquals(64, first.get(0).getCount());
		assertEquals(26, second.get(0).getCount());
	}

	@Test
	void eligibilitySkipsUnregisteredPausedAndOpenPicker() {
		assertTrue(AutoCollector.isEligible(true, false, 3, -1));
		assertFalse(AutoCollector.isEligible(false, false, 3, -1));
		// 一時停止中（設計書 4.8）
		assertFalse(AutoCollector.isEligible(true, true, 3, -1));
		// 画面で開いているピッカー（設計書 4.9）。ほかのスロットのピッカーは動く
		assertFalse(AutoCollector.isEligible(true, false, 3, 3));
		assertTrue(AutoCollector.isEligible(true, false, 4, 3));
		assertFalse(AutoCollector.isEligible(true, false, AutoCollector.OFFHAND_SLOT, AutoCollector.OFFHAND_SLOT));
	}

	@Test
	void slotOrderIsOffhandThenHotbarThenMain() {
		int[] order = AutoCollector.slotOrder();
		assertEquals(37, order.length);
		assertEquals(AutoCollector.OFFHAND_SLOT, order[0]);
		assertArrayEquals(new int[] {0, 1, 2, 3, 4, 5, 6, 7, 8, 9}, java.util.Arrays.copyOfRange(order, 1, 11));
		assertEquals(35, order[36]);
	}
}
