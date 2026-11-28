package com.akf.shulkerpicker.bulkbreak;

import java.util.List;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** 一括破壊の対象の道具の種類（設計書 4.11.2）。この順（ツルハシ → シャベル → 斧）に調べる。 */
public enum ToolKind {
	PICKAXE("pickaxe", ItemTags.PICKAXES, BlockTags.MINEABLE_WITH_PICKAXE, List.of(
			BulkShape.rect(3, 3, 1), BulkShape.rect(3, 3, 3), BulkShape.rect(5, 5, 5), BulkShape.connected())),
	SHOVEL("shovel", ItemTags.SHOVELS, BlockTags.MINEABLE_WITH_SHOVEL, List.of(
			BulkShape.rect(3, 3, 1), BulkShape.rect(5, 5, 1), BulkShape.connected())),
	AXE("axe", ItemTags.AXES, BlockTags.MINEABLE_WITH_AXE, List.of(
			BulkShape.connected(), BulkShape.rect(3, 3, 1), BulkShape.rect(5, 5, 1)));

	private final String id;
	private final TagKey<Item> itemTag;
	private final TagKey<Block> mineable;
	private final List<BulkShape> defaultShapes;

	ToolKind(String id, TagKey<Item> itemTag, TagKey<Block> mineable, List<BulkShape> defaultShapes) {
		this.id = id;
		this.itemTag = itemTag;
		this.mineable = mineable;
		this.defaultShapes = defaultShapes;
	}

	public String id() {
		return id;
	}

	public TagKey<Block> mineable() {
		return mineable;
	}

	/** 既定の候補（設計書 4.11.2）。 */
	public List<BulkShape> defaultShapes() {
		return defaultShapes;
	}

	public boolean matches(ItemStack stack) {
		return !stack.isEmpty() && stack.is(itemTag);
	}

	/** 持っているアイテムの道具の種類（H キーと HUD 用）。どれでもなければ null。 */
	public static ToolKind of(ItemStack stack) {
		for (ToolKind kind : values()) {
			if (kind.matches(stack)) {
				return kind;
			}
		}
		return null;
	}

	/** その道具でそのブロックを壊すときの種類。アイテムのタグと、ブロックの「壊せるブロックのタグ」の両方に合う最初のもの。 */
	public static ToolKind forBreak(ItemStack stack, BlockState state) {
		for (ToolKind kind : values()) {
			if (kind.matches(stack) && state.is(kind.mineable)) {
				return kind;
			}
		}
		return null;
	}
}
