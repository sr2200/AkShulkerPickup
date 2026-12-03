package com.akf.shulkerpicker.logic;

import com.akf.shulkerpicker.registry.ModDataComponents;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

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
		return matches(filter, stack, matchComponents, exclude, null);
	}

	/**
	 * 中身に合わせる（設計書 4.5.1、決定 #69）も含めた照合。contents は登録シュルカーの中身で、中身に合わせないときは null。
	 * 中身が空なら、中身に合わせないときと同じ。
	 * 中身があれば、除外モードでないときは「見本に合うか中身にある」、除外モードでは「中身にあって見本に合わない」ものをしまう。
	 */
	public static boolean matches(List<ItemStack> filter, ItemStack stack, boolean matchComponents, boolean exclude,
			@Nullable List<ItemStack> contents) {
		if (contents == null || contents.stream().allMatch(ItemStack::isEmpty)) {
			return isEmpty(filter) || isListed(filter, stack, matchComponents) != exclude;
		}
		boolean inContents = contents.stream().anyMatch(item -> !item.isEmpty() && same(item, stack, matchComponents));
		boolean listed = isListed(filter, stack, matchComponents);
		return exclude ? inContents && !listed : inContents || listed;
	}

	/** 見本のどれかに合うか。 */
	private static boolean isListed(List<ItemStack> filter, ItemStack stack, boolean matchComponents) {
		for (ItemStack sample : filter) {
			if (!sample.isEmpty() && matchesSample(sample, stack, matchComponents)) {
				return true;
			}
		}
		return false;
	}

	/** 1つの見本に合うか。タグの見本ならタグに入っているかだけで決める（matchComponents は見ない。決定 #70）。 */
	public static boolean matchesSample(ItemStack sample, ItemStack stack, boolean matchComponents) {
		TagKey<Item> tag = tagOf(sample);
		return tag != null ? stack.is(tag) : same(sample, stack, matchComponents);
	}

	/** 照合と同じ基準で同じアイテムか。matchComponents が false なら種類だけを比べる。 */
	public static boolean same(ItemStack a, ItemStack b, boolean matchComponents) {
		return matchComponents ? ItemStack.isSameItemSameComponents(a, b) : ItemStack.isSameItem(a, b);
	}

	/** 見本として置けるアイテムか。ピッカーやシュルカーなど、シュルカーに入れられないものは置けない。 */
	public static boolean canBeSample(ItemStack stack) {
		return !stack.isEmpty() && stack.getItem().canFitInsideContainerItems() && !PickerData.isPicker(stack);
	}

	/** ignoreSlot 以外のスロットに同じ見本があるか（照合と同じ基準。タグはタグどうしで比べる。設計書 4.6.2）。 */
	public static boolean isDuplicate(List<ItemStack> filter, ItemStack stack, int ignoreSlot, boolean matchComponents) {
		for (int i = 0; i < filter.size(); i++) {
			ItemStack sample = filter.get(i);
			if (i != ignoreSlot && !sample.isEmpty() && sameSample(sample, stack, matchComponents)) {
				return true;
			}
		}
		return false;
	}

	/** 2つの見本が同じか。どちらかがタグなら、同じタグのときだけ同じ。 */
	static boolean sameSample(ItemStack a, ItemStack b, boolean matchComponents) {
		TagKey<Item> tagA = tagOf(a);
		TagKey<Item> tagB = tagOf(b);
		if (tagA != null || tagB != null) {
			return Objects.equals(tagA, tagB);
		}
		return same(a, b, matchComponents);
	}

	// ---- タグの見本（設計書 4.6.2、決定 #70） ----

	/** タグの見本ならそのタグ。アイテムの見本なら null。 */
	public static @Nullable TagKey<Item> tagOf(ItemStack sample) {
		return sample.get(ModDataComponents.FILTER_TAG);
	}

	/**
	 * タグの見本を作る。タグに入っているアイテムのうち、見本に置けて機能が有効な最初の1つを代表にし、タグを付ける。
	 * そのようなアイテムが無ければ空。
	 */
	public static ItemStack tagSample(TagKey<Item> tag, FeatureFlagSet features) {
		for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
			ItemStack stack = new ItemStack(holder);
			if (canBeSample(stack) && stack.isItemEnabled(features)) {
				stack.set(ModDataComponents.FILTER_TAG, tag);
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	/** カーソルのアイテムなどから作るアイテムの見本（個数1）。タグのコンポーネントは持ち込まない。 */
	public static ItemStack itemSample(ItemStack stack) {
		ItemStack sample = stack.copyWithCount(1);
		sample.remove(ModDataComponents.FILTER_TAG);
		return sample;
	}
}
