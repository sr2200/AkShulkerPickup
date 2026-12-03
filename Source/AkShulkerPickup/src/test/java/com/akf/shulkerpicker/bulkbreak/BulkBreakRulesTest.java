package com.akf.shulkerpicker.bulkbreak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.akf.shulkerpicker.MinecraftTestBootstrap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** クワでの収穫の判定（設計書 4.11.9、決定 #61）。 */
class BulkBreakRulesTest {
	@BeforeAll
	static void bootstrap() {
		MinecraftTestBootstrap.init();
	}

	@Test
	void matureMeansMaxAge() {
		assertTrue(BulkBreakRules.isMature(Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7)));
		assertFalse(BulkBreakRules.isMature(Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 6)));
		assertTrue(BulkBreakRules.isMature(Blocks.BEETROOTS.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3)));
		assertTrue(BulkBreakRules.isMature(Blocks.NETHER_WART.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3)));
		assertTrue(BulkBreakRules.isMature(Blocks.COCOA.defaultBlockState().setValue(BlockStateProperties.AGE_2, 2)));
		// age が無いブロックは作物として扱わない
		assertFalse(BulkBreakRules.isMature(Blocks.STONE.defaultBlockState()));
	}

	@Test
	void replantedResetsAgeOnly() {
		BlockState cocoa = Blocks.COCOA.defaultBlockState().setValue(BlockStateProperties.AGE_2, 2)
				.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
		BlockState young = BulkBreakRules.replanted(cocoa);
		assertEquals(0, young.getValue(BlockStateProperties.AGE_2));
		assertEquals(Direction.EAST, young.getValue(BlockStateProperties.HORIZONTAL_FACING));
		assertEquals(Blocks.WHEAT.defaultBlockState(),
				BulkBreakRules.replanted(Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7)));
		assertNull(BulkBreakRules.replanted(Blocks.STONE.defaultBlockState()));
	}

	@Test
	void otherToolsUseLookDirection() {
		// クワで作物を収穫するときの水平の面はタグを使うので、GameTest（hoeHarvestsAndReplants）で確かめる
		assertEquals(Direction.NORTH, BulkBreakRules.look(ToolKind.PICKAXE, Blocks.STONE.defaultBlockState(), Direction.NORTH));
		assertTrue(ToolKind.HOE.harvests());
		assertFalse(ToolKind.AXE.harvests());
		assertFalse(ToolKind.SHEARS.harvests());
	}

	@Test
	void maxBlocksIsClamped() {
		assertEquals(BulkBreakRules.MIN_MAX_BLOCKS, BulkBreakRules.clampMaxBlocks(0));
		assertEquals(BulkBreakRules.MIN_MAX_BLOCKS, BulkBreakRules.clampMaxBlocks(-5));
		assertEquals(64, BulkBreakRules.clampMaxBlocks(64));
		assertEquals(BulkBreakRules.MAX_MAX_BLOCKS, BulkBreakRules.clampMaxBlocks(Integer.MAX_VALUE));
		// 9×9 のマス目と最大の奥行きを全部壊せる数が上限
		assertEquals(BulkShape.SIZE * BulkShape.SIZE * BulkShape.MAX_DEPTH, BulkBreakRules.MAX_MAX_BLOCKS);
	}

	@Test
	void hardnessMarginIsClamped() {
		assertEquals(BulkBreakRules.MIN_HARDNESS_MARGIN, BulkBreakRules.clampHardnessMargin(-1.0));
		assertEquals(1.5, BulkBreakRules.clampHardnessMargin(1.5));
		assertEquals(BulkBreakRules.MAX_HARDNESS_MARGIN, BulkBreakRules.clampHardnessMargin(1000.0));
		assertEquals(BulkBreakRules.MAX_HARDNESS_MARGIN, BulkBreakRules.clampHardnessMargin(Double.POSITIVE_INFINITY));
		assertEquals(BulkBreakRules.MIN_HARDNESS_MARGIN, BulkBreakRules.clampHardnessMargin(Double.NEGATIVE_INFINITY));
		// NaN は比べるとすべて false になり、硬さの上限が効かなくなるので 0 にする
		assertEquals(BulkBreakRules.MIN_HARDNESS_MARGIN, BulkBreakRules.clampHardnessMargin(Double.NaN));
	}
}
