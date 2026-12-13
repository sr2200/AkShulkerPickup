package com.akf.shulkerpicker.client.bulkbreak;

import com.akf.shulkerpicker.bulkbreak.BulkBreakRules;
import com.akf.shulkerpicker.bulkbreak.BulkBreakTargets;
import com.akf.shulkerpicker.bulkbreak.BulkShape;
import com.akf.shulkerpicker.bulkbreak.ToolKind;
import com.akf.shulkerpicker.client.ClientServerConfig;
import com.akf.shulkerpicker.config.ModConfig;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * 一緒に壊すブロックの枠（設計書 4.11.4）。サーバーと同じ BulkBreakRules と BulkBreakTargets で求め、
 * バニラの1ティックごとの Gizmo として白い半透明の枠を描く。スポーン保護などクライアントで分からない判定は調べない（目安）。
 */
public final class BulkBreakPreview {
	private static final GizmoStyle STYLE = GizmoStyle.stroke(0x99FFFFFF, 1.5F);
	private static final double INFLATE = 0.002;

	/** 前に求めたときの条件と結果。条件が同じなら求め直さない。 */
	private record Key(BlockPos pos, BlockState state, Direction look, Direction horizontal, Item tool, BulkShape shape,
			int limit, double margin) {
	}

	private static Key lastKey;
	private static List<BlockPos> lastTargets = List.of();

	private BulkBreakPreview() {
	}

	public static void register() {
		// tick の中で集めた Gizmo は、そのティックのうちに描画へ渡される
		ClientTickEvents.START_CLIENT_TICK.register(BulkBreakPreview::tick);
	}

	/** 今の枠の位置（GameTest で使う）。 */
	public static List<BlockPos> targets() {
		return lastTargets;
	}

	private static void tick(Minecraft minecraft) {
		List<BlockPos> targets = compute(minecraft);
		lastTargets = targets;
		if (targets.isEmpty()) {
			return;
		}
		try (var collection = minecraft.collectPerTickGizmos()) {
			for (BlockPos pos : targets) {
				Gizmos.cuboid(new AABB(pos).inflate(INFLATE), STYLE);
			}
		}
	}

	private static List<BlockPos> compute(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		ClientLevel level = minecraft.level;
		if (player == null || level == null || !ModConfig.bulkBreakPreview() || !ClientBulkBreakState.enabled()
				|| !ClientServerConfig.bulkBreakEnabled() || !ModConfig.bulkBreakSneak().active(player.isShiftKeyDown())
				|| player.isSpectator()
				|| !BulkBreakRules.pickerRequirementMet(ClientServerConfig.bulkBreakRequirePicker(), player)) {
			lastKey = null;
			return List.of();
		}
		if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			lastKey = null;
			return List.of();
		}
		BlockPos origin = hit.getBlockPos();
		BlockState originState = level.getBlockState(origin);
		var tool = player.getMainHandItem();
		ToolKind kind = BulkBreakRules.originKind(tool, originState, ClientServerConfig.bulkBreakProcessedAllowed());
		if (kind == null) {
			lastKey = null;
			return List.of();
		}
		BulkShape shape = ClientBulkBreakState.current(kind);
		Direction look = BulkBreakRules.look(kind, originState, Direction.orderedByNearest(player)[0]);
		Direction horizontal = player.getDirection();
		int limit = ClientServerConfig.bulkBreakMaxBlocks() - 1;
		double margin = ClientServerConfig.bulkBreakHardnessMargin();
		Key key = new Key(origin, originState, look, horizontal, tool.getItem(), shape, limit, margin);
		// ブロックが壊れたり置かれたりしても分かるよう、20ティックに1回は求め直す
		if (key.equals(lastKey) && level.getGameTime() % 20 != 0) {
			return lastTargets;
		}
		lastKey = key;
		float hardness = originState.getDestroySpeed(level, origin);
		var allowed = ClientServerConfig.bulkBreakProcessedAllowed();
		return BulkBreakTargets.collect(origin, shape, look, horizontal, limit,
				pos -> level.isLoaded(pos) && level.getWorldBorder().isWithinBounds(pos)
						&& BulkBreakRules.canBreakTogether(level, pos, level.getBlockState(pos), originState, kind, tool, shape.type(),
								hardness, margin, allowed));
	}
}
