package com.akf.shulkerpicker.bulkbreak;

import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.logic.PickerFeedback;
import com.akf.shulkerpicker.logic.AutoCollector;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * 一括破壊（設計書 4.11.5・4.11.7）。Fabric API の PlayerBlockBreakEvents から呼ぶ。Mixin は使わない。
 * 一緒に壊すブロックは {@code ServerPlayerGameMode#destroyBlock} で1つずつ壊し、耐久値・満腹度・幸運・統計・保護はバニラに任せる。
 *
 * <p>AFTER は、起点のブロックを消した直後、起点のドロップと耐久値の減りより前に呼ばれる。そのため耐久値は起点の分を残して止め、
 * 起点のドロップは DropGatherer があとから見張って集める。
 */
public final class BulkBreakHandler {
	/** 自分にも音を送る数。これより後はパーティクルだけにする（同じティックに大量の音が重なるため）。 */
	private static final int SOUND_LIMIT = 4;

	/** 一括破壊の処理中の印。このあいだの破壊では一括破壊を始めない。 */
	private static boolean breaking;
	private static Pending pending;

	/** BEFORE で覚えた起点の情報。 */
	private record Pending(ServerPlayer player, BlockPos pos, BlockState state, ToolKind kind, BulkShape shape, ItemStack tool,
			float hardness, Direction look, Direction horizontal) {
	}

	private BulkBreakHandler() {
	}

	public static boolean before(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity) {
		if (breaking || level.isClientSide() || !(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
			return true;
		}
		pending = null;
		if (!ModConfig.bulkBreakEnabled()) {
			return true;
		}
		BulkBreakMode mode = BulkBreakState.get(player);
		if (!mode.activeFor(player.isShiftKeyDown())) {
			return true;
		}
		if (!BulkBreakRules.pickerRequirementMet(ModConfig.bulkBreakRequirePicker(), player)) {
			return true;
		}
		ItemStack tool = player.getMainHandItem();
		ToolKind kind = BulkBreakRules.originKind(tool, state, ModConfig.bulkBreakProcessedAllowed());
		if (kind == null) {
			return true;
		}
		BulkShape shape = mode.shape(kind);
		pending = new Pending(serverPlayer, pos.immutable(), state, kind, shape, tool, state.getDestroySpeed(level, pos),
				BulkBreakRules.look(kind, state, Direction.orderedByNearest(player)[0]), player.getDirection());
		DropGatherer.start(serverLevel);
		return true;
	}

	public static void after(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity) {
		Pending p = pending;
		if (p == null || p.player() != player || !p.pos().equals(pos) || !(level instanceof ServerLevel serverLevel)) {
			return;
		}
		pending = null;
		try {
			run(serverLevel, p);
		} finally {
			DropGatherer.finish(p.player(), p.pos(), ModConfig.bulkBreakGatherDrops());
		}
	}

	public static void canceled(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity) {
		if (pending != null && pending.player() == player) {
			pending = null;
			DropGatherer.cancel();
		}
	}

	/** ティックの終わりに、残っているものを捨てる（念のため）。 */
	public static void endTick() {
		if (!breaking) {
			pending = null;
			if (DropGatherer.active()) {
				DropGatherer.cancel();
			}
		}
	}

	private static void run(ServerLevel level, Pending p) {
		ServerPlayer player = p.player();
		int limit = ModConfig.bulkBreakMaxBlocks() - 1;
		double margin = ModConfig.bulkBreakHardnessMargin();
		var allowed = ModConfig.bulkBreakProcessedAllowed();
		List<BlockPos> targets = BulkBreakTargets.collect(p.pos(), p.shape(), p.look(), p.horizontal(), limit,
				pos -> level.isLoaded(pos) && level.getWorldBorder().isWithinBounds(pos) && level.mayInteract(player, pos)
						&& BulkBreakRules.canBreakTogether(level, pos, level.getBlockState(pos), p.state(), p.kind(), p.tool(),
								p.shape().type(), p.hardness(), margin, allowed));
		// クワ：壊した作物の位置と状態（植え直しに使う。起点も含める。4.11.9）
		List<Harvested> harvested = new ArrayList<>();
		boolean harvesting = BulkBreakRules.harvesting(p.kind(), p.state());
		if (harvesting) {
			harvested.add(new Harvested(p.pos(), p.state()));
		}
		int broken = 0;
		breaking = true;
		try {
			for (BlockPos pos : targets) {
				if (player.isRemoved() || !player.isAlive() || player.hasDisconnected()) {
					break;
				}
				ItemStack held = player.getMainHandItem();
				if (held != p.tool() || held.isEmpty()) {
					break;
				}
				// 起点の分の耐久値は、AFTER のあと（バニラの mineBlock）で減る。その1つも残して、道具が壊れないようにする
				if (held.isDamageableItem() && held.getDamageValue() + 2 >= held.getMaxDamage()) {
					PickerFeedback.message(player, "bulk_break_stopped_durability");
					break;
				}
				BlockState state = level.getBlockState(pos);
				if (state.isAir()) {
					continue;
				}
				if (player.gameMode.destroyBlock(pos)) {
					if (harvesting) {
						harvested.add(new Harvested(pos, state));
					}
					// バニラは壊したプレイヤー自身には壊れる見た目を送らないので、送る（4.11.5）
					int event = broken < SOUND_LIMIT ? LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK : LevelEvent.PARTICLES_DESTROY_BLOCK;
					player.connection.send(new ClientboundLevelEventPacket(event, pos, Block.getId(state), false));
					broken++;
				}
			}
		} finally {
			breaking = false;
		}
		if (!harvested.isEmpty()) {
			replant(level, player, harvested);
		}
	}

	private record Harvested(BlockPos pos, BlockState state) {
	}

	/**
	 * 収穫した作物を age 0 で植え直す（4.11.9）。種は、この一括破壊で出たドロップから、無ければインベントリから1つ使う。
	 * 起点のドロップはまだ出ていないので、起点にもほかのドロップかインベントリの種を使う。
	 */
	private static void replant(ServerLevel level, ServerPlayer player, List<Harvested> harvested) {
		for (Harvested h : harvested) {
			BlockState young = BulkBreakRules.replanted(h.state());
			Item seed = h.state().getBlock().asItem();
			if (young == null || seed == Items.AIR || !level.getBlockState(h.pos()).isAir() || !young.canSurvive(level, h.pos())) {
				continue;
			}
			if (!player.hasInfiniteMaterials() && !DropGatherer.takeOne(seed) && !takeFromInventory(player, seed)) {
				continue;
			}
			level.setBlock(h.pos(), young, Block.UPDATE_ALL);
			level.gameEvent(GameEvent.BLOCK_PLACE, h.pos(), GameEvent.Context.of(player, young));
		}
	}

	/** インベントリ（メイン → ホットバー → オフハンドの順）から1つ減らす。減らせたら true。 */
	private static boolean takeFromInventory(ServerPlayer player, Item item) {
		Inventory inventory = player.getInventory();
		for (int slot : AutoCollector.swapSearchOrder()) {
			ItemStack stack = inventory.getItem(slot);
			if (stack.is(item)) {
				stack.shrink(1);
				inventory.setChanged();
				return true;
			}
		}
		return false;
	}
}
