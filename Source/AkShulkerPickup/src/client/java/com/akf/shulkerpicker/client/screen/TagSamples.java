package com.akf.shulkerpicker.client.screen;

import static com.akf.shulkerpicker.client.screen.ScreenText.tr;

import com.akf.shulkerpicker.logic.PickerFilter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** タグの見本の見た目と一覧（設計書 4.6.2、4.6.5、決定 #70）。 */
public final class TagSamples {
	private static final String MARK = "#";

	private TagSamples() {
	}

	/** タグの ID を「#minecraft:logs」の形で。 */
	public static String id(TagKey<Item> tag) {
		return MARK + tag.location();
	}

	/** 見本のアイテム（左上が x, y）の右上に「#」を重ねる。 */
	public static void extractMark(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		graphics.text(font, MARK, x + 17 - font.width(MARK), y - 1, ShulkerPickerScreen.TAG_MARK_COLOR, true);
	}

	/** タグに入っているアイテムの数。 */
	public static int size(TagKey<Item> tag) {
		return BuiltInRegistries.ITEM.get(tag).map(HolderSet.Named::size).orElse(0);
	}

	/** タグの見本のツールチップ：タグの ID と、入っているアイテムの数。 */
	public static List<Component> tooltip(TagKey<Item> tag) {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.literal(id(tag)).withStyle(ChatFormatting.YELLOW));
		lines.add(tr("container", "tag_items", size(tag)).withStyle(ChatFormatting.GRAY));
		return lines;
	}

	/** 見本に置けるアイテムを含むタグの見本を、タグの ID の順に（クライアントが持っているタグから作る）。 */
	public static List<ItemStack> allSamples(FeatureFlagSet features) {
		List<ItemStack> samples = new ArrayList<>();
		BuiltInRegistries.ITEM.getTags()
				.map(HolderSet.Named::key)
				.sorted(Comparator.comparing(tag -> tag.location().toString()))
				.forEach(tag -> {
					ItemStack sample = PickerFilter.tagSample(tag, features);
					if (!sample.isEmpty()) {
						samples.add(sample);
					}
				});
		return samples;
	}
}
