package com.akf.shulkerpicker.bulkbreak;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * 一括破壊で一緒に壊すブロックの集め方（設計書 4.11.2）。ワールドを直接見ず、「その位置を壊してよいか」の判定を受け取る。
 * サーバーの一括破壊と、クライアントの枠（4.11.4）の両方で使う。
 */
public final class BulkBreakTargets {
	private BulkBreakTargets() {
	}

	/**
	 * 起点以外に一緒に壊す位置を、起点に近い順に最大 {@code limit} 個返す。
	 *
	 * @param look 見ている向き（{@code Direction.orderedByNearest(player)[0]}）
	 * @param horizontal プレイヤーの横向き（下か上を見ているときのマス目の向きに使う）
	 * @param canBreak その位置を壊してよいか。つながりのときは「起点と同じブロックか」も含める
	 */
	public static List<BlockPos> collect(BlockPos origin, BulkShape shape, Direction look, Direction horizontal, int limit,
			Predicate<BlockPos> canBreak) {
		if (limit <= 0) {
			return List.of();
		}
		return switch (shape.type()) {
			case CONNECTED -> connected(origin, null, limit, canBreak);
			case AREA -> area(origin, shape, look, horizontal, limit, canBreak);
			case CONNECTED_AREA -> connected(origin, new HashSet<>(region(origin, shape, look, horizontal)), limit, canBreak);
		};
	}

	/** 範囲（面の形 × 奥行き）に入る位置。起点を含む。 */
	public static List<BlockPos> region(BlockPos origin, BulkShape shape, Direction look, Direction horizontal) {
		Direction right;
		Direction up;
		if (look.getAxis().isHorizontal()) {
			right = look.getClockWise();
			up = Direction.UP;
		} else {
			Direction forward = horizontal.getAxis().isHorizontal() ? horizontal : Direction.NORTH;
			right = forward.getClockWise();
			// 下か上を見ているときは、マス目の上がプレイヤーから遠い側
			up = forward;
		}
		List<BlockPos> list = new ArrayList<>(shape.cellCount() * shape.depth());
		for (int k = 0; k < shape.depth(); k++) {
			for (int r = 0; r < BulkShape.SIZE; r++) {
				for (int c = 0; c < BulkShape.SIZE; c++) {
					if (!shape.cell(c, r)) {
						continue;
					}
					int dx = c - shape.originCol();
					int dy = shape.originRow() - r;
					list.add(origin.relative(right, dx).relative(up, dy).relative(look, k));
				}
			}
		}
		return list;
	}

	private static List<BlockPos> area(BlockPos origin, BulkShape shape, Direction look, Direction horizontal, int limit,
			Predicate<BlockPos> canBreak) {
		List<BlockPos> list = new ArrayList<>();
		for (BlockPos pos : region(origin, shape, look, horizontal)) {
			if (!pos.equals(origin) && canBreak.test(pos)) {
				list.add(pos);
			}
		}
		list.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
		return list.size() > limit ? List.copyOf(list.subList(0, limit)) : list;
	}

	/** 斜めも含めた周り26マスをたどる。{@code within} が null でなければ、その中だけをたどる。 */
	private static List<BlockPos> connected(BlockPos origin, Set<BlockPos> within, int limit, Predicate<BlockPos> canBreak) {
		List<BlockPos> result = new ArrayList<>();
		Set<BlockPos> visited = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		visited.add(origin);
		queue.add(origin);
		while (!queue.isEmpty() && result.size() < limit) {
			BlockPos current = queue.poll();
			// 近い順にたどるため、隣を起点からの距離の順に並べる
			List<BlockPos> neighbors = new ArrayList<>(26);
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -1; dz <= 1; dz++) {
						if (dx == 0 && dy == 0 && dz == 0) {
							continue;
						}
						BlockPos next = current.offset(dx, dy, dz);
						if (visited.add(next) && (within == null || within.contains(next)) && canBreak.test(next)) {
							neighbors.add(next);
						}
					}
				}
			}
			neighbors.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
			for (BlockPos next : neighbors) {
				if (result.size() >= limit) {
					break;
				}
				result.add(next);
				queue.add(next);
			}
		}
		return result;
	}
}
