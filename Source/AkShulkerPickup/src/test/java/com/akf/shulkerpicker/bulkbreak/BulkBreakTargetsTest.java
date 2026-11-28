package com.akf.shulkerpicker.bulkbreak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** 一緒に壊すブロックの集め方（設計書 4.11.2）。 */
class BulkBreakTargetsTest {
	private static final BlockPos O = new BlockPos(0, 64, 0);

	@Test
	void areaFacingNorthIsVerticalPlane() {
		List<BlockPos> list = BulkBreakTargets.collect(O, BulkShape.rect(3, 3, 1), Direction.NORTH, Direction.NORTH, 100, p -> true);
		assertEquals(8, list.size());
		assertTrue(list.stream().allMatch(p -> p.getZ() == 0));
		assertTrue(list.contains(O.above().east()));
		assertFalse(list.contains(O));
	}

	@Test
	void depthGoesAwayFromPlayer() {
		List<BlockPos> list = BulkBreakTargets.collect(O, BulkShape.rect(1, 1, 3), Direction.NORTH, Direction.NORTH, 100, p -> true);
		assertEquals(List.of(O.north(), O.north(2)), list);
		// 下を見ているときは下へ
		List<BlockPos> down = BulkBreakTargets.collect(O, BulkShape.rect(1, 1, 3), Direction.DOWN, Direction.EAST, 100, p -> true);
		assertEquals(List.of(O.below(), O.below(2)), down);
	}

	@Test
	void lookingDownUsesHorizontalPlaneWithTopAsFarSide() {
		// 起点の上のマス（行 3）は、東を向いているなら東（遠い側）
		BulkShape shape = BulkShape.rect(1, 1, 1).withCell(BulkShape.CENTER, BulkShape.CENTER - 1, true)
				.withCell(BulkShape.CENTER + 1, BulkShape.CENTER, true);
		List<BlockPos> list = BulkBreakTargets.collect(O, shape, Direction.DOWN, Direction.EAST, 100, p -> true);
		assertEquals(Set.of(O.east(), O.south()), new HashSet<>(list));
	}

	@Test
	void originCanBeOffCenter() {
		// 起点を下の段の真ん中にした 1×2：足元を掘ると上も掘れる
		// 起点を (4,5) へ移すと、元の起点 (4,4) は壊すマスのまま残るので、起点とその上の2マスになる
		BulkShape tunnel = BulkShape.rect(1, 1, 1).withOrigin(4, 5);
		assertEquals(2, tunnel.cellCount());
		List<BlockPos> list = BulkBreakTargets.collect(O, tunnel, Direction.WEST, Direction.WEST, 100, p -> true);
		assertEquals(List.of(O.above()), list);
	}

	@Test
	void nearestFirstAndLimit() {
		List<BlockPos> list = BulkBreakTargets.collect(O, BulkShape.rect(5, 5, 1), Direction.SOUTH, Direction.SOUTH, 4, p -> true);
		assertEquals(4, list.size());
		assertTrue(list.stream().allMatch(p -> p.distManhattan(O) == 1));
	}

	@Test
	void predicateFiltersArea() {
		List<BlockPos> list = BulkBreakTargets.collect(O, BulkShape.rect(3, 3, 1), Direction.NORTH, Direction.NORTH, 100,
				p -> p.getY() >= O.getY());
		assertEquals(5, list.size());
	}

	@Test
	void connectedFollowsDiagonals() {
		// 斜めに並んだ3つ
		Set<BlockPos> blocks = Set.of(O.offset(1, 1, 0), O.offset(2, 2, 1), O.offset(5, 5, 5));
		List<BlockPos> list = BulkBreakTargets.collect(O, BulkShape.connected(), Direction.NORTH, Direction.NORTH, 100, blocks::contains);
		assertEquals(List.of(O.offset(1, 1, 0), O.offset(2, 2, 1)), list);
	}

	@Test
	void connectedStopsAtLimit() {
		List<BlockPos> list = BulkBreakTargets.collect(O, BulkShape.connected(), Direction.NORTH, Direction.NORTH, 10, p -> true);
		assertEquals(10, list.size());
		assertTrue(list.stream().allMatch(p -> p.distManhattan(O) <= 3));
	}

	@Test
	void connectedAreaStaysInsideArea() {
		// 3×3×1 の縦の面（北向き）。同じブロックが範囲の外を回ってつながっている
		Set<BlockPos> blocks = new HashSet<>();
		blocks.add(O.east()); // 範囲の中
		blocks.add(O.east(2)); // 範囲の外
		blocks.add(O.east(2).above(2)); // 範囲の外
		blocks.add(O.east().above(2)); // 範囲の外
		blocks.add(O.above()); // 範囲の中（起点とつながっている）
		blocks.add(O.west().below()); // 範囲の中（起点と斜めにつながっている）
		List<BlockPos> list = BulkBreakTargets.collect(O, BulkShape.rect(3, 3, 1).withType(BulkShape.Type.CONNECTED_AREA),
				Direction.NORTH, Direction.NORTH, 100, blocks::contains);
		assertEquals(Set.of(O.east(), O.above(), O.west().below()), new HashSet<>(list));
	}

	@Test
	void connectedAreaDoesNotReachIslandsInsideArea() {
		// 範囲の中でも、起点とつながっていないものは壊さない
		Set<BlockPos> blocks = Set.of(O.east(2), O.west());
		List<BlockPos> list = BulkBreakTargets.collect(O, BulkShape.rect(5, 1, 1).withType(BulkShape.Type.CONNECTED_AREA),
				Direction.NORTH, Direction.NORTH, 100, blocks::contains);
		assertEquals(List.of(O.west()), list);
	}
}
