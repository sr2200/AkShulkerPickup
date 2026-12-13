package com.akf.shulkerpicker.bulkbreak;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.logic.AutoCollector;
import com.akf.shulkerpicker.logic.PickerData;
import java.util.Collections;
import java.util.Set;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

/** 一括破壊で壊してよいブロックの判定（設計書 4.11.3）。サーバーと、クライアントの枠（4.11.4）の両方で使う。 */
public final class BulkBreakRules {
	/** 一括破壊で壊さないブロック（データパックで足せる）。 */
	public static final TagKey<Block> EXCLUDED = TagKey.create(Registries.BLOCK, AkShulkerPicker.id("bulk_break_excluded"));

	/**
	 * 加工品（板材、ハーフブロック、トラップドアなど。決定 #75）。既定では一括破壊しない。設定
	 * {@code bulkBreakProcessedAllowed} に書いたブロック（アイテム）だけは一括破壊する。データパックで足せる。
	 */
	public static final TagKey<Block> PROCESSED = TagKey.create(Registries.BLOCK, AkShulkerPicker.id("bulk_break_processed"));

	/** クワでまとめて収穫して植え直す作物（4.11.9。データパックで足せる）。 */
	public static final TagKey<Block> HARVEST = TagKey.create(Registries.BLOCK, AkShulkerPicker.id("bulk_harvest"));

	/** クワで普通に一括破壊するブロック（決定 #62、#72。既定は葉と苔。データパックで足せる）。 */
	public static final TagKey<Block> HOE_BREAK = TagKey.create(Registries.BLOCK, AkShulkerPicker.id("bulk_break_hoe"));

	/** ハサミで一括破壊するブロック（決定 #67。既定は葉・羊毛・ツタ・ヒカリゴケ・クモの巣。データパックで足せる）。 */
	public static final TagKey<Block> SHEARS_BREAK = TagKey.create(Registries.BLOCK, AkShulkerPicker.id("bulk_break_shears"));

	/** 一括破壊でハサミとして扱うアイテム（決定 #67。既定は minecraft:shears と #c:tools/shear）。 */
	public static final TagKey<Item> SHEARS_ITEMS = TagKey.create(Registries.ITEM, AkShulkerPicker.id("bulk_break_shears"));

	/** 作物の育ち具合の状態の名前（4.11.9）。 */
	private static final String AGE = "age";

	/** つながりで同じと見なす組のタグのパスの頭（4.11.2）。 */
	public static final String GROUP_PREFIX = "bulk_break_group/";

	public static final int MIN_MAX_BLOCKS = 1;
	public static final int MAX_MAX_BLOCKS = BulkShape.SIZE * BulkShape.SIZE * BulkShape.MAX_DEPTH;
	public static final double MIN_HARDNESS_MARGIN = 0.0;
	public static final double MAX_HARDNESS_MARGIN = 100.0;

	private BulkBreakRules() {
	}

	/**
	 * ピッカーの条件（4.11.3 の 3、決定 #66）。設定でピッカーを求めないか、インベントリにピッカーがあれば true。
	 */
	public static boolean pickerRequirementMet(boolean requirePicker, Player player) {
		return !requirePicker || hasPicker(player.getInventory()::getItem);
	}

	/** メイン、ホットバー、オフハンドにシュルカーピッカーがあるか（登録の有無は問わない）。装備スロットとカーソルは見ない。 */
	public static boolean hasPicker(IntFunction<ItemStack> slots) {
		for (int slot : AutoCollector.swapSearchOrder()) {
			if (PickerData.isPicker(slots.apply(slot))) {
				return true;
			}
		}
		return false;
	}

	/**
	 * 一括破壊しないブロックか（4.11.3 の 5）。除外タグのブロックと、許可リストに無い加工品（決定 #75）。
	 *
	 * @param processedAllowed 一括破壊してよい加工品（ブロックかアイテムの ID。設定 bulkBreakProcessedAllowed）
	 */
	public static boolean excluded(BlockState state, Set<Identifier> processedAllowed) {
		return state.is(EXCLUDED) || (state.is(PROCESSED) && !allowed(state.getBlock(), processedAllowed));
	}

	/** 許可リストにブロックの ID か、そのアイテムの ID があるか。 */
	private static boolean allowed(Block block, Set<Identifier> processedAllowed) {
		if (processedAllowed.isEmpty()) {
			return false;
		}
		return processedAllowed.contains(BuiltInRegistries.BLOCK.getKey(block))
				|| processedAllowed.contains(BuiltInRegistries.ITEM.getKey(block.asItem()));
	}

	/** 起点ブロックの条件（4.11.3 の 4・5）。合えば道具の種類、合わなければ null。 */
	public static ToolKind originKind(ItemStack tool, BlockState origin, Set<Identifier> processedAllowed) {
		if (origin.isAir() || excluded(origin, processedAllowed)) {
			return null;
		}
		ToolKind kind = ToolKind.forBreak(tool, origin);
		if (kind == null) {
			return null;
		}
		// 作物は道具を選ばずにドロップするので、クワの収穫は育ちきっていることを条件にする（4.11.3）
		boolean ok = harvesting(kind, origin) ? isMature(origin) : correctTool(kind, tool, origin);
		return ok ? kind : null;
	}

	/**
	 * ドロップが出る道具で壊すか（4.11.3 の 4）。ハサミは葉や羊毛で isCorrectToolForDrops が false になるので、
	 * プレイヤーの hasCorrectToolForDrops と同じく、適正な道具を求めないブロックも認める（決定 #67）。
	 */
	public static boolean correctTool(ToolKind kind, ItemStack tool, BlockState state) {
		if (kind == ToolKind.SHEARS && !state.requiresCorrectToolForDrops()) {
			return true;
		}
		return tool.isCorrectToolForDrops(state);
	}

	/** 作物を収穫して植え直す一括破壊か（クワで、起点が作物。4.11.9）。クワでも起点が葉なら普通の一括破壊（決定 #62）。 */
	public static boolean harvesting(ToolKind kind, BlockState origin) {
		return kind.harvests() && origin.is(HARVEST);
	}

	/** 範囲の向きに使う見ている向き。クワの収穫はいつも水平の面にするので、下を見ているものとして扱う（4.11.2）。 */
	public static Direction look(ToolKind kind, BlockState origin, Direction nearest) {
		return harvesting(kind, origin) ? Direction.DOWN : nearest;
	}

	/** 整数の age が最大の作物か（4.11.9）。age が無ければ false。 */
	public static boolean isMature(BlockState state) {
		IntegerProperty age = age(state);
		return age != null && state.getValue(age) == Collections.max(age.getPossibleValues());
	}

	/** 植え直した状態（age を最小にし、ほかの状態はそのまま）。age が無ければ null。 */
	public static BlockState replanted(BlockState state) {
		IntegerProperty age = age(state);
		return age == null ? null : state.setValue(age, Collections.min(age.getPossibleValues()));
	}

	private static IntegerProperty age(BlockState state) {
		for (Property<?> property : state.getProperties()) {
			if (property instanceof IntegerProperty integer && property.getName().equals(AGE)) {
				return integer;
			}
		}
		return null;
	}

	/**
	 * 起点以外のブロックを一緒に壊してよいか（読み込み、ワールドボーダー、保護は呼ぶ側で調べる）。
	 *
	 * @param originHardness 起点ブロックの硬さ（壊す前に測った値）
	 * @param processedAllowed 一括破壊してよい加工品（{@link #excluded}）
	 */
	public static boolean canBreakTogether(BlockGetter level, BlockPos pos, BlockState state, BlockState origin, ToolKind kind,
			ItemStack tool, BulkShape.Type type, float originHardness, double hardnessMargin, Set<Identifier> processedAllowed) {
		if (state.isAir() || state.hasBlockEntity() || excluded(state, processedAllowed) || !kind.canMine(state)) {
			return false;
		}
		if (harvesting(kind, origin)) {
			// 育ちきった作物だけ。硬さは調べない（作物の硬さは 0。4.11.9）
			return state.is(HARVEST) && isMature(state) && (!type.sameBlockOnly() || sameGroup(state, origin));
		}
		if (kind.harvests() && !state.is(HOE_BREAK)) {
			// クワで葉を壊すときは、作物を巻き込まない（植え直さずに壊さないため。決定 #62）
			return false;
		}
		if (!correctTool(kind, tool, state)) {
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
