package com.akf.shulkerpicker.bulkbreak;

import java.util.List;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** 一括破壊の対象の道具の種類（設計書 4.11.2）。この順（ツルハシ → シャベル → 斧 → クワ → ハサミ）に調べる。 */
public enum ToolKind {
	PICKAXE("pickaxe", ItemTags.PICKAXES, BlockTags.MINEABLE_WITH_PICKAXE, List.of(
			BulkShape.rect(3, 3, 1), BulkShape.rect(3, 3, 3), BulkShape.rect(5, 5, 5), BulkShape.connected())),
	SHOVEL("shovel", ItemTags.SHOVELS, BlockTags.MINEABLE_WITH_SHOVEL, List.of(
			BulkShape.rect(3, 3, 1), BulkShape.rect(5, 5, 1), BulkShape.connected())),
	AXE("axe", ItemTags.AXES, BlockTags.MINEABLE_WITH_AXE, List.of(
			BulkShape.connected(), BulkShape.rect(3, 3, 1), BulkShape.rect(5, 5, 1))),
	/** 育ちきった作物の収穫と植え直し（4.11.9、決定 #61）と、葉と苔の一括破壊（決定 #62、#72）。mineable/hoe は使わない。 */
	HOE("hoe", ItemTags.HOES, BulkBreakRules.HARVEST, List.of(
			BulkShape.rect(3, 3, 1), BulkShape.rect(5, 5, 1), BulkShape.rect(9, 9, 1), BulkShape.connected())),
	/** 葉・羊毛・ツタ・クモの巣など（決定 #67）。バニラにハサミのアイテムタグは無いので、この Mod のタグで決める。 */
	SHEARS("shears", BulkBreakRules.SHEARS_ITEMS, BulkBreakRules.SHEARS_BREAK, List.of(
			BulkShape.connected(), BulkShape.rect(3, 3, 1), BulkShape.rect(5, 5, 5)));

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

	/** その道具の「壊せるブロックのタグ」に入っているか（クワは作物と {@link BulkBreakRules#HOE_BREAK}。決定 #62）。 */
	public boolean canMine(BlockState state) {
		return state.is(mineable) || (this == HOE && state.is(BulkBreakRules.HOE_BREAK));
	}

	/** 作物を収穫して植え直す種類か（クワ。4.11.9）。起点が作物かどうかは {@link BulkBreakRules#harvesting} で見る。 */
	public boolean harvests() {
		return this == HOE;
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
			if (kind.matches(stack) && kind.canMine(state)) {
				return kind;
			}
		}
		return null;
	}
}
