package com.akf.shulkerpicker.logic;

import com.akf.shulkerpicker.menu.PickerMenuBase;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * ホットバーへの補充（設計書 4.12、決定 #74）。手に持ったアイテムを使って（置く、食べる、投げる、ブロックや生き物に使う）
 * 使い切ったら、補充がオンのピッカーから同じアイテムをそのスロットへ補充する。サーバー側だけで動く。
 *
 * <p>Fabric API の「使う」イベントはバニラの処理より前に呼ばれるので、そこでは手に持っていたものを覚えるだけにする。
 * サーバーのティックの終わりにスロットを見て、空になっていたら補充する。食べている・飲んでいるあいだは、使い終わるまで待つ。
 * 捨てた時や画面で動かした時は「使う」イベントが無いので補充しない。
 */
public final class HotbarRefill {
	/** 使い続けているアイテム（望遠鏡など）を待つのは、このティック数まで。 */
	static final int MAX_WAIT_TICKS = 20 * 60;

	/** 使ったときに手に持っていたもの。slot はインベントリのスロット（選んでいるホットバーのスロットか、オフハンド）。 */
	public record Pending(InteractionHand hand, int slot, ItemStack template, int ticks) {
		Pending tick() {
			return new Pending(hand, slot, template, ticks + 1);
		}
	}

	private static final Map<UUID, Pending[]> PENDING = new HashMap<>();

	private HotbarRefill() {
	}

	// ---- Fabric API のイベント ----

	/** UseBlockCallback・UseItemCallback・UseEntityCallback から呼ぶ。手を覚えるだけで、使う処理はそのまま続ける。 */
	public static InteractionResult onUse(Player player, Level level, InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			remember(serverPlayer, hand);
		}
		return InteractionResult.PASS;
	}

	/** 手に持っているものが補充できるアイテムなら覚える。クリエイティブでは減らないので覚えない。 */
	public static void remember(ServerPlayer player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!isRefillable(stack) || player.getAbilities().instabuild) {
			return;
		}
		int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
		PENDING.computeIfAbsent(player.getUUID(), id -> new Pending[InteractionHand.values().length])[hand.ordinal()] =
				new Pending(hand, slot, stack.copyWithCount(1), 0);
	}

	/** ServerTickEvents.END_SERVER_TICK から呼ぶ。 */
	public static void endTick(MinecraftServer server) {
		if (PENDING.isEmpty()) {
			return;
		}
		PENDING.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null) {
				return true;
			}
			Pending[] hands = entry.getValue();
			boolean waiting = false;
			for (int i = 0; i < hands.length; i++) {
				Pending pending = hands[i];
				if (pending == null) {
					continue;
				}
				if (stillUsing(player, pending)) {
					hands[i] = pending.tick();
					waiting = true;
					continue;
				}
				hands[i] = null;
				refill(player, pending);
			}
			return !waiting;
		});
	}

	/** ログアウトしたプレイヤーを忘れる（ServerPlayConnectionEvents.DISCONNECT）。 */
	public static void remove(ServerPlayer player) {
		PENDING.remove(player.getUUID());
	}

	private static boolean stillUsing(ServerPlayer player, Pending pending) {
		return pending.ticks() < MAX_WAIT_TICKS && player.isUsingItem() && player.getUsedItemHand() == pending.hand()
				&& ItemStack.isSameItemSameComponents(player.getUseItem(), pending.template());
	}

	/**
	 * スロットが空なら補充する。移した数を返す（GameTest で使う）。
	 * ここでスロットをもう一度見るので、使い切っていないものや、別のものに変わったもの（スープを飲んだ後のボウルなど）はそのままにする。
	 */
	public static int refill(ServerPlayer player, Pending pending) {
		Inventory inventory = player.getInventory();
		if (!inventory.getItem(pending.slot()).isEmpty() || player.isSpectator() || player.isDeadOrDying()) {
			return 0;
		}
		ItemStack taken = takeFromPickers(player, pending.template());
		if (taken.isEmpty()) {
			return 0;
		}
		inventory.setItem(pending.slot(), taken);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUNDLE_REMOVE_ONE,
				SoundSource.PLAYERS, 0.5F, 0.8F + player.getRandom().nextFloat() * 0.4F);
		return taken.getCount();
	}

	/**
	 * インベントリのピッカーから template を最大1スタック取り出す。調べる順は自動収納と同じ（オフハンド → ホットバー → メイン）。
	 * 使えるのは、登録済みで補充がオンの、画面で開いていないピッカー（4.9）。自動収納の一時停止は補充を止めない。
	 */
	public static ItemStack takeFromPickers(Player player, ItemStack template) {
		Inventory inventory = player.getInventory();
		int openSlot = PickerMenuBase.openPickerSlot(player);
		int max = template.getMaxStackSize();
		int total = 0;
		for (int slot : AutoCollector.slotOrder()) {
			ItemStack picker = inventory.getItem(slot);
			if (!isSource(picker, slot, openSlot)) {
				continue;
			}
			ItemStack shulker = PickerData.getStored(picker);
			NonNullList<ItemStack> contents = PickerData.getContents(shulker);
			int got = take(contents, template, max - total);
			if (got == 0) {
				continue;
			}
			PickerData.setContents(shulker, contents);
			PickerData.setStored(picker, shulker);
			total += got;
			if (total >= max) {
				break;
			}
		}
		return total == 0 ? ItemStack.EMPTY : template.copyWithCount(total);
	}

	/** 補充に使えるピッカーか。 */
	static boolean isSource(ItemStack picker, int slot, int openSlot) {
		return PickerData.isPicker(picker) && PickerData.isRegistered(picker) && PickerData.refillsHotbar(picker) && slot != openSlot;
	}

	/** 補充するアイテムか。積み重ねられて、シュルカーに入れられるもの（決定 #74。道具は補充しない）。 */
	public static boolean isRefillable(ItemStack stack) {
		return !stack.isEmpty() && stack.isStackable() && AutoCollector.canCollect(stack);
	}

	/**
	 * contents から template と同じアイテム（コンポーネントまで同じ）を amount 個まで取り除き、取り除いた数を返す。
	 * 前のスロットが埋まったままになるよう、後ろのスロットから取る。contents は書き換える。template は変えない。
	 */
	public static int take(List<ItemStack> contents, ItemStack template, int amount) {
		int remaining = amount;
		for (int i = contents.size() - 1; i >= 0 && remaining > 0; i--) {
			ItemStack stack = contents.get(i);
			if (stack.isEmpty() || !ItemStack.isSameItemSameComponents(stack, template)) {
				continue;
			}
			int got = Math.min(stack.getCount(), remaining);
			stack.shrink(got);
			if (stack.isEmpty()) {
				contents.set(i, ItemStack.EMPTY);
			}
			remaining -= got;
		}
		return amount - remaining;
	}
}
