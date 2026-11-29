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
	void hoeAlwaysUsesHorizontalPlane() {
		assertEquals(Direction.DOWN, BulkBreakRules.look(ToolKind.HOE, Direction.NORTH));
		assertEquals(Direction.DOWN, BulkBreakRules.look(ToolKind.HOE, Direction.UP));
		assertEquals(Direction.NORTH, BulkBreakRules.look(ToolKind.PICKAXE, Direction.NORTH));
		assertTrue(ToolKind.HOE.harvests());
		assertFalse(ToolKind.AXE.harvests());
	}
}
