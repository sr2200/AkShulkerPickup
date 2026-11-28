package com.akf.shulkerpicker.bulkbreak;

import com.akf.shulkerpicker.AkShulkerPicker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** 一括破壊で壊してよいブロックの判定（設計書 4.11.3）。サーバーと、クライアントの枠（4.11.4）の両方で使う。 */
public final class BulkBreakRules {
	/** 一括破壊で壊さないブロック（データパックで足せる）。 */
	public static final TagKey<Block> EXCLUDED = TagKey.create(Registries.BLOCK, AkShulkerPicker.id("bulk_break_excluded"));

	/** つながりで同じと見なす組のタグのパスの頭（4.11.2）。 */
	public static final String GROUP_PREFIX = "bulk_break_group/";

	public static final int MIN_MAX_BLOCKS = 1;
	public static final int MAX_MAX_BLOCKS = BulkShape.SIZE * BulkShape.SIZE * BulkShape.MAX_DEPTH;
	public static final double MIN_HARDNESS_MARGIN = 0.0;
	public static final double MAX_HARDNESS_MARGIN = 100.0;

	private BulkBreakRules() {
	}

	/** 起点ブロックの条件（4.11.3 の 3・4）。合えば道具の種類、合わなければ null。 */
	public static ToolKind originKind(ItemStack tool, BlockState origin) {
		if (origin.isAir() || origin.is(EXCLUDED)) {
			return null;
		}
		ToolKind kind = ToolKind.forBreak(tool, origin);
		if (kind == null || !tool.isCorrectToolForDrops(origin)) {
			return null;
		}
		return kind;
	}

	/**
	 * 起点以外のブロックを一緒に壊してよいか（読み込み、ワールドボーダー、保護は呼ぶ側で調べる）。
	 *
	 * @param originHardness 起点ブロックの硬さ（壊す前に測った値）
	 */
	public static boolean canBreakTogether(BlockGetter level, BlockPos pos, BlockState state, BlockState origin, ToolKind kind,
			ItemStack tool, BulkShape.Type type, float originHardness, double hardnessMargin) {
		if (state.isAir() || state.hasBlockEntity() || state.is(EXCLUDED) || !state.is(kind.mineable())
				|| !tool.isCorrectToolForDrops(state)) {
			return false;
		}
		float hardness = state.getDestroySpeed(level, pos);
		if (hardness < 0) {
			return false;
		}
		if (type.sameBlockOnly()) {
			return sameGroup(state, origin);
		}
		return hardness <= originHardness + hardnessMargin;
	}

	/**
	 * つながりで同じと見なすか（4.11.2、決定 #55）。同じブロックか、同じ組のタグ
	 * {@code #ak_shulker_picker:bulk_break_group/*} に両方が入っていれば同じと見なす（鉄鉱石と深層岩の鉄鉱石など）。
	 */
	public static boolean sameGroup(BlockState state, BlockState origin) {
		if (state.getBlock() == origin.getBlock()) {
			return true;
		}
		return origin.typeHolder().tags().anyMatch(tag -> isGroupTag(tag) && state.is(tag));
	}

	/** 組のタグか（名前空間がこの Mod で、パスが {@value #GROUP_PREFIX} で始まる）。データパックで組を足せる。 */
	public static boolean isGroupTag(TagKey<Block> tag) {
		return tag.location().getNamespace().equals(AkShulkerPicker.MOD_ID) && tag.location().getPath().startsWith(GROUP_PREFIX);
	}

	public static int clampMaxBlocks(int value) {
		return Math.max(MIN_MAX_BLOCKS, Math.min(MAX_MAX_BLOCKS, value));
	}

	public static double clampHardnessMargin(double value) {
		if (Double.isNaN(value)) {
			return MIN_HARDNESS_MARGIN;
		}
		return Math.max(MIN_HARDNESS_MARGIN, Math.min(MAX_HARDNESS_MARGIN, value));
	}
}
