package com.akf.shulkerpicker.logic;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;

/** ブロックへの右クリック（W1・W2・W4。設計書 4.2.1、4.3.1、4.4.1）。UseBlockCallback から呼ぶ。 */
public final class PickerBlockInteraction {
	private PickerBlockInteraction() {
	}

	public static InteractionResult interact(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		// 渡された手のアイテムだけを見る（設計書 4.2.1）
		ItemStack picker = player.getItemInHand(hand);
		if (!PickerData.isPicker(picker) || player.isSpectator()) {
			return InteractionResult.PASS;
		}

		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);

		if (!player.isSecondaryUseActive()) {
			// W1・W2：シュルカーだけはブロックを開くよりピッカーを優先する。それ以外はバニラに任せる
			if (!(state.getBlock() instanceof ShulkerBoxBlock)) {
				return InteractionResult.PASS;
			}
			if (player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel) {
				if (PickerData.isRegistered(picker)) {
					PickerFeedback.message(player, "already_registered");
				} else {
					registerFromBlock(serverPlayer, serverLevel, pos, state, picker);
				}
			}
			return InteractionResult.SUCCESS;
		}

		// W4：Shift を押しているときはブロックの操作をしない。登録済みならその面に設置する（未登録の W6 は何もしない）
		if (!PickerData.isRegistered(picker)) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer serverPlayer) {
			placeFromPicker(serverPlayer, hand, hit, picker);
		}
		return InteractionResult.SUCCESS;
	}

	/** 設置済みのシュルカーをブロックごと登録する（設計書 4.3.1）。 */
	private static void registerFromBlock(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state, ItemStack picker) {
		if (!(level.getBlockEntity(pos) instanceof ShulkerBoxBlockEntity blockEntity)) {
			return;
		}
		if (!player.mayInteract(level, pos) || player.blockActionRestricted(level, pos, player.gameMode())) {
			PickerFeedback.message(player, "reject_no_permission");
			return;
		}
		if (blockEntity.getAnimationStatus() != ShulkerBoxBlockEntity.AnimationStatus.CLOSED) {
			PickerFeedback.message(player, "reject_open");
			return;
		}

		ItemStack shulker = new ItemStack(state.getBlock().asItem());
		shulker.applyComponents(blockEntity.collectComponents());

		Optional<PickerRegistration.Reject> reject = PickerRegistration.check(picker, shulker);
		if (reject.isPresent()) {
			PickerFeedback.message(player, reject.get().messageKey);
			return;
		}

		// 先に中身を空にしてからブロックを消す（ドロップによる複製を防ぐ）。
		// removeBlock で、隣とコンパレーターは壊したときと同じように更新される。ドロップとパーティクルは出ない
		blockEntity.clearContent();
		level.removeBlock(pos, false);
		level.gameEvent(player, GameEvent.BLOCK_DESTROY, pos);

		PickerRegistration.register(picker, shulker);
		PickerRegistration.playRegisterSound(player);
		PickerFeedback.message(player, "registered", shulker.getHoverName());
	}

	/** 登録シュルカーをクリックした面に設置する。置けなければインベントリへ戻す（設計書 4.4.1）。 */
	private static void placeFromPicker(ServerPlayer player, InteractionHand hand, BlockHitResult hit, ItemStack picker) {
		ItemStack shulker = PickerData.getStored(picker);
		if (!(shulker.getItem() instanceof BlockItem blockItem)) {
			return;
		}
		InteractionResult result = blockItem.place(new BlockPlaceContext(player, hand, shulker.copy(), hit));

		PickerData.setStored(picker, ItemStack.EMPTY);
		if (!result.consumesAction()) {
			PickerRegistration.giveOrDrop(player, shulker);
		}
		PickerRegistration.playUnregisterSound(player);
		PickerFeedback.message(player, "unregistered");
	}
}
