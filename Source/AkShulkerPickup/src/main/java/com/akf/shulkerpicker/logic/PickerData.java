package com.akf.shulkerpicker.logic;

import com.akf.shulkerpicker.registry.ModDataComponents;
import com.akf.shulkerpicker.registry.ModItems;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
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
}
