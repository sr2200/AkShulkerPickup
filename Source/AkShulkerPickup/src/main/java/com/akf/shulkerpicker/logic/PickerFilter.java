package com.akf.shulkerpicker.logic;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/** フィルターの照合（設計書 4.5.1）と、見本スロットに置けるかの判定（4.6.2）。 */
public final class PickerFilter {
	private PickerFilter() {
	}

	/** フィルターが全部空なら true（すべて収納する）。 */
	public static boolean isEmpty(List<ItemStack> filter) {
		return filter.stream().allMatch(ItemStack::isEmpty);
	}

	/** 拾うアイテムがフィルターに合うか。空のフィルターはすべてに合う。 */
	public static boolean matches(List<ItemStack> filter, ItemStack stack, boolean matchComponents) {
		return matches(filter, stack, matchComponents, false);
	}

	/**
	 * 拾うアイテムをしまうか。除外モード（exclude）なら、見本のどれにも合わないものをしまう。
	 * 空のフィルターは、除外モードでもすべてに合う（設計書 4.5.1、決定 #59）。
	 */
	public static boolean matches(List<ItemStack> filter, ItemStack stack, boolean matchComponents, boolean exclude) {
		if (isEmpty(filter)) {
			return true;
		}
		boolean listed = false;
		for (ItemStack sample : filter) {
			if (!sample.isEmpty() && same(sample, stack, matchComponents)) {
				listed = true;
				break;
			}
		}
		return listed != exclude;
	}

	/** 照合と同じ基準で同じアイテムか。matchComponents が false なら種類だけを比べる。 */
	public static boolean same(ItemStack a, ItemStack b, boolean matchComponents) {
		return matchComponents ? ItemStack.isSameItemSameComponents(a, b) : ItemStack.isSameItem(a, b);
	}

	/** 見本として置けるアイテムか。ピッカーやシュルカーなど、シュルカーに入れられないものは置けない。 */
	public static boolean canBeSample(ItemStack stack) {
		return !stack.isEmpty() && stack.getItem().canFitInsideContainerItems() && !PickerData.isPicker(stack);
	}

	/** ignoreSlot 以外のスロットに同じアイテムがあるか（照合と同じ基準。設計書 4.6.2）。 */
	public static boolean isDuplicate(List<ItemStack> filter, ItemStack stack, int ignoreSlot, boolean matchComponents) {
		for (int i = 0; i < filter.size(); i++) {
			ItemStack sample = filter.get(i);
			if (i != ignoreSlot && !sample.isEmpty() && same(sample, stack, matchComponents)) {
				return true;
			}
		}
		return false;
	}
}
