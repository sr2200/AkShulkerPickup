package com.akf.shulkerpicker.logic;

import com.akf.shulkerpicker.registry.ModDataComponents;
import com.akf.shulkerpicker.registry.ModItems;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * ピッカーのコンポーネントの読み書き（設計書 5.1）。
 * 取り出した ItemStack はいつもコピーなので、書き換えたら set し直す。
 */
public final class PickerData {
	public static final int FILTER_SIZE = 9;
	public static final int SHULKER_SIZE = 27;

	private PickerData() {
	}

	public static boolean isPicker(ItemStack stack) {
		return stack.is(ModItems.SHULKER_PICKER);
	}

	// ---- 登録シュルカー ----

	public static boolean isRegistered(ItemStack picker) {
		return picker.has(ModDataComponents.STORED_SHULKER);
	}

	/** シュルカーやバンドルに入れてよいピッカーか。未登録なら入れてよい（設計書 5.3、決定 #42）。 */
	public static boolean canBeContained(ItemStack picker) {
		return !isRegistered(picker);
	}

	/** 中身（バンドルの中も含む）に登録済みのピッカーがあるか（設計書 4.3、5.3）。 */
	public static boolean containsRegisteredPicker(List<ItemStack> contents) {
		return anyNested(contents, stack -> isPicker(stack) && isRegistered(stack));
	}

	/** 中身のどれか（バンドルの中も、入れ子をたどって調べる）が条件に合うか。 */
	public static boolean anyNested(List<ItemStack> contents, Predicate<ItemStack> predicate) {
		for (ItemStack stack : contents) {
			if (stack.isEmpty()) {
				continue;
			}
			if (predicate.test(stack)) {
				return true;
			}
			BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
			if (bundle != null && anyNested(bundle.itemCopies().toList(), predicate)) {
				return true;
			}
		}
		return false;
	}

	/** 登録シュルカーのコピー。未登録なら空。 */
	public static ItemStack getStored(ItemStack picker) {
		ItemStackTemplate template = picker.get(ModDataComponents.STORED_SHULKER);
		return template == null ? ItemStack.EMPTY : template.create();
	}

	/** 登録シュルカーを保存する。空なら登録を消す。 */
	public static void setStored(ItemStack picker, ItemStack shulker) {
		if (shulker.isEmpty()) {
			picker.remove(ModDataComponents.STORED_SHULKER);
		} else {
			picker.set(ModDataComponents.STORED_SHULKER, ItemStackTemplate.fromNonEmptyStack(shulker, 1));
		}
	}

	// ---- フィルター ----

	/** 9スロットのフィルター（コピー）。 */
	public static NonNullList<ItemStack> getFilter(ItemStack picker) {
		NonNullList<ItemStack> list = NonNullList.withSize(FILTER_SIZE, ItemStack.EMPTY);
		ItemContainerContents contents = picker.get(ModDataComponents.FILTER);
		if (contents != null) {
			contents.copyInto(list);
		}
		return list;
	}

	/** フィルターを保存する。全部空ならコンポーネントを消す。 */
	public static void setFilter(ItemStack picker, List<ItemStack> filter) {
		if (filter.stream().allMatch(ItemStack::isEmpty)) {
			picker.remove(ModDataComponents.FILTER);
		} else {
			picker.set(ModDataComponents.FILTER, ItemContainerContents.fromItems(filter));
		}
	}

	/** フィルターの除外モードか（設計書 4.5.1）。 */
	public static boolean excludesFilter(ItemStack picker) {
		return picker.has(ModDataComponents.FILTER_EXCLUDE);
	}

	public static void setExcludesFilter(ItemStack picker, boolean exclude) {
		if (exclude) {
			picker.set(ModDataComponents.FILTER_EXCLUDE, Unit.INSTANCE);
		} else {
			picker.remove(ModDataComponents.FILTER_EXCLUDE);
		}
	}

	/** 中身に合わせるか（設計書 4.5.1、決定 #69）。 */
	public static boolean matchesContents(ItemStack picker) {
		return picker.has(ModDataComponents.MATCH_CONTENTS);
	}

	public static void setMatchesContents(ItemStack picker, boolean match) {
		if (match) {
			picker.set(ModDataComponents.MATCH_CONTENTS, Unit.INSTANCE);
		} else {
			picker.remove(ModDataComponents.MATCH_CONTENTS);
		}
	}

	/** ホットバーへの補充をするか（設計書 4.12、決定 #74）。 */
	public static boolean refillsHotbar(ItemStack picker) {
		return picker.has(ModDataComponents.REFILL_HOTBAR);
	}

	public static void setRefillsHotbar(ItemStack picker, boolean refill) {
		if (refill) {
			picker.set(ModDataComponents.REFILL_HOTBAR, Unit.INSTANCE);
		} else {
			picker.remove(ModDataComponents.REFILL_HOTBAR);
		}
	}

	// ---- 一時停止 ----

	public static boolean isPaused(ItemStack picker) {
		return picker.has(ModDataComponents.PAUSED);
	}

	public static void setPaused(ItemStack picker, boolean paused) {
		if (paused) {
			picker.set(ModDataComponents.PAUSED, Unit.INSTANCE);
		} else {
			picker.remove(ModDataComponents.PAUSED);
		}
	}

	// ---- 満杯のシュルカーの入れ替え（設計書 4.5.2） ----

	public static boolean swapsFull(ItemStack picker) {
		return !picker.has(ModDataComponents.NO_SWAP);
	}

	public static void setSwapsFull(ItemStack picker, boolean swap) {
		if (swap) {
			picker.remove(ModDataComponents.NO_SWAP);
		} else {
			picker.set(ModDataComponents.NO_SWAP, Unit.INSTANCE);
		}
	}

	// ---- シュルカーの中身 ----

	/** シュルカーの 27 スロット（コピー）。 */
	public static NonNullList<ItemStack> getContents(ItemStack shulker) {
		NonNullList<ItemStack> list = NonNullList.withSize(SHULKER_SIZE, ItemStack.EMPTY);
		shulker.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(list);
		return list;
	}

	public static void setContents(ItemStack shulker, List<ItemStack> contents) {
		shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
	}

	/** 使用中のスロット数。 */
	public static int usedSlots(ItemStack shulker) {
		return (int) getContents(shulker).stream().filter(s -> !s.isEmpty()).count();
	}

	// ---- 詰まり具合（設計書 4.1.2） ----

	/** 登録シュルカーの詰まり具合（0〜1）。未登録なら 0。 */
	public static double fillLevel(ItemStack picker) {
		return isRegistered(picker) ? fillLevel(getContents(getStored(picker))) : 0;
	}

	/** 登録シュルカーの中身が1個以上あるか。未登録なら false。 */
	public static boolean hasAnyContents(ItemStack picker) {
		return isRegistered(picker) && getContents(getStored(picker)).stream().anyMatch(s -> !s.isEmpty());
	}

	/** 登録シュルカーが満杯か。未登録なら false。 */
	public static boolean isFull(ItemStack picker) {
		return isRegistered(picker) && isFull(getContents(getStored(picker)));
	}

	/**
	 * 中身の詰まり具合（0〜1）。各スロットの「個数 / 最大スタック数」の合計を 27 で割る（バンドルの重さと同じ考え方）。
	 * 丸めがあるので、満杯の判定には isFull を使う。
	 */
	public static double fillLevel(List<ItemStack> contents) {
		double total = 0;
		for (ItemStack stack : contents) {
			if (!stack.isEmpty()) {
				total += Math.min(1.0, (double) stack.getCount() / stack.getMaxStackSize());
			}
		}
		return total / SHULKER_SIZE;
	}

	/** 満杯か。27スロットすべてに最大スタック数まで入っていて、どのアイテムももう入らない。 */
	public static boolean isFull(List<ItemStack> contents) {
		return contents.size() >= SHULKER_SIZE
				&& contents.stream().allMatch(s -> !s.isEmpty() && s.getCount() >= s.getMaxStackSize());
	}
}
