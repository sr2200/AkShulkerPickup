package com.akf.shulkerpicker.logic;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.akf.shulkerpicker.MinecraftTestBootstrap;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 中身の入れ子の検索（設計書 4.3、5.3。登録済みのピッカーを探すときに使う）。 */
class PickerDataNestedTest {
	private static final Predicate<ItemStack> IS_DIAMOND = stack -> stack.is(Items.DIAMOND);

	@BeforeAll
	static void bootstrap() {
		MinecraftTestBootstrap.init();
	}

	private static ItemStack bundleOf(ItemStack... stacks) {
		ItemStack bundle = new ItemStack(Items.BUNDLE);
		List<ItemStackTemplate> items = java.util.Arrays.stream(stacks)
				.map(s -> ItemStackTemplate.fromNonEmptyStack(s, s.getCount())).toList();
		bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(items));
		return bundle;
	}

	private static NonNullList<ItemStack> shulkerWith(ItemStack stack) {
		NonNullList<ItemStack> contents = NonNullList.withSize(PickerData.SHULKER_SIZE, ItemStack.EMPTY);
		contents.set(13, stack);
		return contents;
	}

	@Test
	void emptyContentsDoNotMatch() {
		assertFalse(PickerData.anyNested(NonNullList.withSize(PickerData.SHULKER_SIZE, ItemStack.EMPTY), IS_DIAMOND));
	}

	@Test
	void directItemMatches() {
		assertTrue(PickerData.anyNested(shulkerWith(new ItemStack(Items.DIAMOND)), IS_DIAMOND));
	}

	@Test
	void itemInsideBundleMatches() {
		ItemStack bundle = bundleOf(new ItemStack(Items.DIRT, 3), new ItemStack(Items.DIAMOND));
		assertTrue(PickerData.anyNested(shulkerWith(bundle), IS_DIAMOND));
	}

	@Test
	void itemInsideNestedBundleMatches() {
		ItemStack inner = bundleOf(new ItemStack(Items.DIAMOND));
		assertTrue(PickerData.anyNested(shulkerWith(bundleOf(inner)), IS_DIAMOND));
	}

	@Test
	void bundleWithoutTargetDoesNotMatch() {
		ItemStack bundle = bundleOf(new ItemStack(Items.DIRT, 3), bundleOf(new ItemStack(Items.STONE)));
		assertFalse(PickerData.anyNested(shulkerWith(bundle), IS_DIAMOND));
	}

	@Test
	void vanillaItemsAreNotRegisteredPickers() {
		assertFalse(PickerData.containsRegisteredPicker(shulkerWith(bundleOf(new ItemStack(Items.DIAMOND)))));
	}
}
