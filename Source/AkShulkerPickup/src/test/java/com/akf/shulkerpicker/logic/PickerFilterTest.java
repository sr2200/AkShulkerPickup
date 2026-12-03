package com.akf.shulkerpicker.logic;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.akf.shulkerpicker.MinecraftTestBootstrap;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** フィルターの照合（設計書 4.5.1）と重複判定（4.6.2）。 */
class PickerFilterTest {
	@BeforeAll
	static void bootstrap() {
		MinecraftTestBootstrap.init();
	}

	private static NonNullList<ItemStack> filter(ItemStack... samples) {
		NonNullList<ItemStack> list = NonNullList.withSize(9, ItemStack.EMPTY);
		for (int i = 0; i < samples.length; i++) {
			list.set(i, samples[i]);
		}
		return list;
	}

	private static ItemStack named(ItemStack stack, String name) {
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		return stack;
	}

	@Test
	void emptyFilterMatchesEverything() {
		List<ItemStack> empty = filter();
		assertTrue(PickerFilter.isEmpty(empty));
		assertTrue(PickerFilter.matches(empty, new ItemStack(Items.COBBLESTONE, 64), false));
		assertTrue(PickerFilter.matches(empty, new ItemStack(Items.DIAMOND_SWORD), true));
	}

	@Test
	void matchesByItemTypeOnly() {
		List<ItemStack> f = filter(new ItemStack(Items.COBBLESTONE), named(new ItemStack(Items.DIAMOND_SWORD), "Sample"));
		assertFalse(PickerFilter.isEmpty(f));
		assertTrue(PickerFilter.matches(f, new ItemStack(Items.COBBLESTONE, 12), false));
		assertFalse(PickerFilter.matches(f, new ItemStack(Items.DIRT), false));
		// 種類だけで比べるので、名前の違う剣も対象
		assertTrue(PickerFilter.matches(f, named(new ItemStack(Items.DIAMOND_SWORD), "Other"), false));
		assertTrue(PickerFilter.matches(f, new ItemStack(Items.DIAMOND_SWORD), false));
	}

	@Test
	void matchesComponentsWhenEnabled() {
		List<ItemStack> f = filter(named(new ItemStack(Items.DIAMOND_SWORD), "Sample"));
		assertTrue(PickerFilter.matches(f, named(new ItemStack(Items.DIAMOND_SWORD), "Sample"), true));
		assertFalse(PickerFilter.matches(f, named(new ItemStack(Items.DIAMOND_SWORD), "Other"), true));
		assertFalse(PickerFilter.matches(f, new ItemStack(Items.DIAMOND_SWORD), true));
	}

	@Test
	void excludeModeCollectsEverythingElse() {
		List<ItemStack> f = filter(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.DIRT));
		// 除外モード：フィルターに入れたものはしまわず、それ以外をしまう（設計書 4.5.1、決定 #59）
		assertFalse(PickerFilter.matches(f, new ItemStack(Items.COBBLESTONE, 12), false, true));
		assertFalse(PickerFilter.matches(f, new ItemStack(Items.DIRT), false, true));
		assertTrue(PickerFilter.matches(f, new ItemStack(Items.DIAMOND), false, true));
		// 除外モードでないときは今までどおり
		assertTrue(PickerFilter.matches(f, new ItemStack(Items.COBBLESTONE), false, false));
		assertFalse(PickerFilter.matches(f, new ItemStack(Items.DIAMOND), false, false));
	}

	@Test
	void excludeModeFollowsMatchSetting() {
		List<ItemStack> f = filter(named(new ItemStack(Items.DIAMOND_SWORD), "Keep"));
		// 種類だけで比べるなら、名前の違う剣も除外される
		assertFalse(PickerFilter.matches(f, named(new ItemStack(Items.DIAMOND_SWORD), "Other"), false, true));
		// コンポーネントまで比べるなら、名前の違う剣はしまう
		assertTrue(PickerFilter.matches(f, named(new ItemStack(Items.DIAMOND_SWORD), "Other"), true, true));
		assertFalse(PickerFilter.matches(f, named(new ItemStack(Items.DIAMOND_SWORD), "Keep"), true, true));
	}

	@Test
	void excludeModeWithEmptyFilterCollectsEverything() {
		List<ItemStack> empty = filter();
		assertTrue(PickerFilter.matches(empty, new ItemStack(Items.COBBLESTONE), false, true));
		assertTrue(PickerFilter.matches(empty, new ItemStack(Items.DIAMOND_SWORD), true, true));
	}

	@Test
	void filterWithGapsStillMatches() {
		NonNullList<ItemStack> f = filter();
		f.set(5, new ItemStack(Items.DIRT));
		assertTrue(PickerFilter.matches(f, new ItemStack(Items.DIRT), false));
		assertFalse(PickerFilter.matches(f, new ItemStack(Items.STONE), false));
	}

	@Test
	void duplicateFollowsMatchSetting() {
		List<ItemStack> f = filter(named(new ItemStack(Items.DIAMOND_SWORD), "A"));
		ItemStack other = named(new ItemStack(Items.DIAMOND_SWORD), "B");
		// 種類だけで比べるなら重複、コンポーネントまで比べるなら別物
		assertTrue(PickerFilter.isDuplicate(f, other, -1, false));
		assertFalse(PickerFilter.isDuplicate(f, other, -1, true));
		// 置き換え先のスロット自身は重複に数えない
		assertFalse(PickerFilter.isDuplicate(f, other, 0, false));
	}

	// ---- 中身に合わせる（設計書 4.5.1、決定 #69） ----

	@Test
	void matchContentsWithEmptyFilterCollectsOnlyWhatIsInside() {
		List<ItemStack> empty = filter();
		List<ItemStack> contents = filter(new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.DIRT, 3));
		assertTrue(PickerFilter.matches(empty, new ItemStack(Items.COBBLESTONE), false, false, contents));
		assertTrue(PickerFilter.matches(empty, new ItemStack(Items.DIRT), false, false, contents));
		assertFalse(PickerFilter.matches(empty, new ItemStack(Items.DIAMOND), false, false, contents));
	}

	@Test
	void matchContentsAddsToFilter() {
		List<ItemStack> f = filter(new ItemStack(Items.DIAMOND));
		List<ItemStack> contents = filter(new ItemStack(Items.COBBLESTONE, 64));
		assertTrue(PickerFilter.matches(f, new ItemStack(Items.DIAMOND), false, false, contents));
		assertTrue(PickerFilter.matches(f, new ItemStack(Items.COBBLESTONE), false, false, contents));
		assertFalse(PickerFilter.matches(f, new ItemStack(Items.DIRT), false, false, contents));
	}

	@Test
	void matchContentsWithEmptyShulkerWorksAsIfOff() {
		List<ItemStack> emptyShulker = filter();
		// フィルターが空ならすべて収納
		assertTrue(PickerFilter.matches(filter(), new ItemStack(Items.DIAMOND), false, false, emptyShulker));
		// フィルターがあればフィルターどおり
		List<ItemStack> f = filter(new ItemStack(Items.DIRT));
		assertTrue(PickerFilter.matches(f, new ItemStack(Items.DIRT), false, false, emptyShulker));
		assertFalse(PickerFilter.matches(f, new ItemStack(Items.DIAMOND), false, false, emptyShulker));
		assertFalse(PickerFilter.matches(f, new ItemStack(Items.DIRT), false, true, emptyShulker));
	}

	@Test
	void matchContentsWithExcludeCollectsInsideExceptFilter() {
		List<ItemStack> f = filter(new ItemStack(Items.DIRT));
		List<ItemStack> contents = filter(new ItemStack(Items.COBBLESTONE, 10), new ItemStack(Items.DIRT, 10));
		assertTrue(PickerFilter.matches(f, new ItemStack(Items.COBBLESTONE), false, true, contents));
		assertFalse(PickerFilter.matches(f, new ItemStack(Items.DIRT), false, true, contents));
		assertFalse(PickerFilter.matches(f, new ItemStack(Items.DIAMOND), false, true, contents));
		// 除外モードでフィルターが空なら、中身にあるものだけ
		assertTrue(PickerFilter.matches(filter(), new ItemStack(Items.DIRT), false, true, contents));
		assertFalse(PickerFilter.matches(filter(), new ItemStack(Items.DIAMOND), false, true, contents));
	}

	@Test
	void matchContentsFollowsMatchSetting() {
		List<ItemStack> contents = filter(named(new ItemStack(Items.DIAMOND_SWORD), "A"));
		ItemStack other = named(new ItemStack(Items.DIAMOND_SWORD), "B");
		assertTrue(PickerFilter.matches(filter(), other, false, false, contents));
		assertFalse(PickerFilter.matches(filter(), other, true, false, contents));
	}
}
