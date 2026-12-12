package com.akf.shulkerpicker.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.akf.shulkerpicker.MinecraftTestBootstrap;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** ホットバーへの補充の取り出し方（設計書 4.12、決定 #74）。ピッカーを使う確かめは GameTest（PickerServerGameTests）で行う。 */
class HotbarRefillTest {
	@BeforeAll
	static void bootstrap() {
		MinecraftTestBootstrap.init();
	}

	private static NonNullList<ItemStack> shulker() {
		return NonNullList.withSize(PickerData.SHULKER_SIZE, ItemStack.EMPTY);
	}

	@Test
	void takesFromLastSlotFirst() {
		NonNullList<ItemStack> contents = shulker();
		contents.set(0, new ItemStack(Items.COBBLESTONE, 64));
		contents.set(5, new ItemStack(Items.COBBLESTONE, 10));

		int taken = HotbarRefill.take(contents, new ItemStack(Items.COBBLESTONE), 64);

		assertEquals(64, taken);
		// 後ろの 10 個を先に取り、足りない 54 個を前から取る
		assertTrue(contents.get(5).isEmpty());
		assertEquals(10, contents.get(0).getCount());
	}

	@Test
	void takesOnlyWhatIsThere() {
		NonNullList<ItemStack> contents = shulker();
		contents.set(2, new ItemStack(Items.TORCH, 7));

		assertEquals(7, HotbarRefill.take(contents, new ItemStack(Items.TORCH), 64));
		assertTrue(contents.get(2).isEmpty());
		assertEquals(0, HotbarRefill.take(contents, new ItemStack(Items.TORCH), 64));
	}

	@Test
	void componentsMustMatch() {
		NonNullList<ItemStack> contents = shulker();
		ItemStack named = new ItemStack(Items.COBBLESTONE, 30);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("x"));
		contents.set(0, named);
		contents.set(1, new ItemStack(Items.DIRT, 30));

		assertEquals(0, HotbarRefill.take(contents, new ItemStack(Items.COBBLESTONE), 64));
		assertEquals(30, contents.get(0).getCount());
		assertEquals(30, contents.get(1).getCount());
	}

	@Test
	void templateIsNotChanged() {
		NonNullList<ItemStack> contents = shulker();
		contents.set(0, new ItemStack(Items.BREAD, 5));
		ItemStack template = new ItemStack(Items.BREAD);

		HotbarRefill.take(contents, template, 3);

		assertEquals(1, template.getCount());
		assertEquals(2, contents.get(0).getCount());
	}
}
