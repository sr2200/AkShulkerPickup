package com.akf.shulkerpicker.client.tooltip;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.client.ClientServerConfig;
import com.akf.shulkerpicker.client.screen.TagSamples;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.logic.PickerFilter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** ピッカーのツールチップ（設計書 4.1）。ItemTooltipCallback で、アイテム名のすぐ下に足す。 */
public final class PickerTooltip {
	private static final int TOP_ENTRIES = 5;

	private PickerTooltip() {
	}

	public static void append(ItemStack stack, Item.TooltipContext context, TooltipFlag flag, List<Component> lines) {
		if (!PickerData.isPicker(stack)) {
			return;
		}
		boolean showDetails = ModConfig.showTooltipContents();
		List<Component> out = new ArrayList<>();

		// 登録状態
		ItemStack shulker = PickerData.getStored(stack);
		if (shulker.isEmpty()) {
			out.add(tr("not_registered").withStyle(ChatFormatting.GRAY));
		} else {
			out.add(tr("registered", shulker.getHoverName(), PickerData.usedSlots(shulker), PickerData.SHULKER_SIZE)
					.withStyle(ChatFormatting.GRAY));
			if (showDetails) {
				addContents(out, shulker);
			}
		}

		// 状態
		if (!ClientServerConfig.enabled()) {
			out.add(tr("server_disabled").withStyle(ChatFormatting.RED));
		} else if (PickerData.isPaused(stack)) {
			out.add(tr("paused").withStyle(ChatFormatting.GOLD));
		} else {
			out.add(tr("active").withStyle(ChatFormatting.GREEN));
		}
		// 補充は自動収納の一時停止とは別に動くので、別の行で出す（設計書 4.1、4.12）
		if (PickerData.refillsHotbar(stack)) {
			out.add(tr("refill").withStyle(ChatFormatting.GREEN));
		}

		// フィルター
		if (showDetails) {
			List<ItemStack> filter = PickerData.getFilter(stack);
			if (PickerFilter.isEmpty(filter)) {
				// 中身に合わせるときは「すべて収納」ではないので、下の行だけを出す
				if (!PickerData.matchesContents(stack)) {
					out.add(tr("filter_none").withStyle(ChatFormatting.GRAY));
				}
			} else {
				out.add(tr(PickerData.excludesFilter(stack) ? "filter_exclude" : "filter").withStyle(ChatFormatting.GRAY));
				for (ItemStack sample : filter) {
					if (!sample.isEmpty()) {
						// タグの見本はタグの ID で出す（設計書 4.1、4.6.2）
						TagKey<Item> tag = PickerFilter.tagOf(sample);
						Component name = tag != null ? Component.literal(TagSamples.id(tag)) : sample.getHoverName();
						out.add(Component.literal("  ").append(name).withStyle(ChatFormatting.DARK_GRAY));
					}
				}
			}
			if (PickerData.matchesContents(stack)) {
				out.add(tr("match_contents").withStyle(ChatFormatting.GRAY));
			}
		}

		// 注意書き
		out.add(tr("warning").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));

		lines.addAll(Math.min(1, lines.size()), out);
	}

	/** 中身の上位5種類（アイテム名と合計個数）と「…ほか n 種類」（バニラのシュルカーと同じ形）。 */
	private static void addContents(List<Component> out, ItemStack shulker) {
		List<ItemStack> totals = new ArrayList<>();
		for (ItemStack item : PickerData.getContents(shulker)) {
			if (item.isEmpty()) {
				continue;
			}
			ItemStack total = totals.stream().filter(t -> ItemStack.isSameItemSameComponents(t, item)).findFirst().orElse(null);
			if (total == null) {
				totals.add(item.copy());
			} else {
				total.grow(item.getCount());
			}
		}
		totals.sort(Comparator.comparingInt(ItemStack::getCount).reversed());
		for (int i = 0; i < Math.min(TOP_ENTRIES, totals.size()); i++) {
			ItemStack total = totals.get(i);
			out.add(tr("content_entry", total.getHoverName(), total.getCount()).withStyle(ChatFormatting.GRAY));
		}
		if (totals.size() > TOP_ENTRIES) {
			out.add(tr("content_more", totals.size() - TOP_ENTRIES).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
	}

	private static MutableComponent tr(String name, Object... args) {
		return Component.translatable("tooltip." + AkShulkerPicker.MOD_ID + "." + name, args);
	}
}
