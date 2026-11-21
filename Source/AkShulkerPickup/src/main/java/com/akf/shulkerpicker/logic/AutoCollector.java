package com.akf.shulkerpicker.logic;

import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.menu.PickerMenuBase;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** 自動収納（設計書 4.5、7.3）。ItemEntityMixin から呼ぶ。サーバー側だけで動く。 */
public final class AutoCollector {
	public static final int OFFHAND_SLOT = Inventory.SLOT_OFFHAND;
	private static final int MAIN_SIZE = 36;

	private AutoCollector() {
	}

	/**
	 * ItemEntity#playerTouch の先頭で呼ぶ。全部入れたら true を返し、呼んだ側はバニラ処理を止める。
	 * 一部だけ入れたときは残りをエンティティに戻して false を返す（残りはバニラ処理でインベントリへ）。
	 */
	public static boolean onPlayerTouch(ItemEntity entity, Player player) {
		if (!(player instanceof ServerPlayer serverPlayer) || !ModConfig.enabled()) {
			return false;
		}
		ItemStack stack = entity.getItem();
		if (!canCollect(stack)) {
			return false;
		}

		int count = stack.getCount();
		int inserted = collect(serverPlayer, stack, ModConfig.matchComponents());
		if (inserted == 0) {
			return false;
		}

		serverPlayer.take(entity, inserted);
		serverPlayer.awardStat(Stats.ITEM_PICKED_UP.get(stack.getItem()), inserted);
		serverPlayer.onItemPickup(entity);

		int remaining = count - inserted;
		if (remaining <= 0) {
			entity.discard();
			return true;
		}
		// 同じオブジェクトを setItem しても変更と見なされないので、コピーを入れてクライアントへ届ける
		entity.setItem(stack.copyWithCount(remaining));
		return false;
	}

	/** 自動収納の対象になるアイテムか（設計書 4.5 の条件5・6）。 */
	public static boolean canCollect(ItemStack stack) {
		return !stack.isEmpty() && stack.getItem().canFitInsideContainerItems() && !PickerData.isPicker(stack);
	}

	/** インベントリのピッカーへ順に入れる。入れた数を返す。stack 自体は変えない。 */
	public static int collect(Player player, ItemStack stack, boolean matchComponents) {
		Inventory inventory = player.getInventory();
		int openSlot = PickerMenuBase.openPickerSlot(player);
		int total = 0;
		for (int slot : slotOrder()) {
			ItemStack picker = inventory.getItem(slot);
			if (!PickerData.isPicker(picker)
					|| !isEligible(PickerData.isRegistered(picker), PickerData.isPaused(picker), slot, openSlot)
					|| !PickerFilter.matches(PickerData.getFilter(picker), stack, matchComponents)) {
				continue;
			}
			ItemStack shulker = PickerData.getStored(picker);
			NonNullList<ItemStack> contents = PickerData.getContents(shulker);
			int inserted = insert(contents, stack, stack.getCount() - total);
			if (inserted > 0) {
				PickerData.setContents(shulker, contents);
				PickerData.setStored(picker, shulker);
				total += inserted;
			}
			if (total >= stack.getCount()) {
				break;
			}
		}
		return total;
	}

	/** 調べるスロットの順（オフハンド → ホットバー → メイン。設計書 4.5）。 */
	public static int[] slotOrder() {
		int[] order = new int[MAIN_SIZE + 1];
		order[0] = OFFHAND_SLOT;
		for (int i = 0; i < MAIN_SIZE; i++) {
			order[i + 1] = i;
		}
		return order;
	}

	/** 自動収納に使えるピッカーか。登録済みで、一時停止中でなく、画面で開いていないもの（設計書 4.5、4.8、4.9）。 */
	public static boolean isEligible(boolean registered, boolean paused, int slot, int openSlot) {
		return registered && !paused && slot != openSlot;
	}

	/**
	 * contents に stack を amount 個まで入れる。同じアイテムのスロットに重ねてから、空きスロットに入れる。
	 * 入れた数を返す。contents は書き換える。stack は変えない。
	 */
	public static int insert(List<ItemStack> contents, ItemStack stack, int amount) {
		int remaining = amount;
		int max = stack.getMaxStackSize();
		for (ItemStack slotStack : contents) {
			if (remaining <= 0) {
				break;
			}
			if (!slotStack.isEmpty() && ItemStack.isSameItemSameComponents(slotStack, stack) && slotStack.getCount() < max) {
				int add = Math.min(max - slotStack.getCount(), remaining);
				slotStack.grow(add);
				remaining -= add;
			}
		}
		for (int i = 0; i < contents.size() && remaining > 0; i++) {
			if (contents.get(i).isEmpty()) {
				int add = Math.min(max, remaining);
				contents.set(i, stack.copyWithCount(add));
				remaining -= add;
			}
		}
		return amount - remaining;
	}
}
