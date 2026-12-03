package com.akf.shulkerpicker.logic;

import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.menu.PickerMenuBase;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** 自動収納（設計書 4.5、7.3）。ItemEntityMixin から呼ぶ。サーバー側だけで動く。 */
public final class AutoCollector {
	public static final int OFFHAND_SLOT = Inventory.SLOT_OFFHAND;
	private static final int MAIN_SIZE = 36;
	private static final int HOTBAR_SIZE = 9;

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

	/**
	 * インベントリのピッカーへ順に入れる。入れた数を返す。stack 自体は変えない。
	 * すべてのピッカーに入れても残った分は、入れ替えがオンのピッカーで空のシュルカーと入れ替えて入れる（設計書 4.5.2）。
	 */
	public static int collect(Player player, ItemStack stack, boolean matchComponents) {
		Inventory inventory = player.getInventory();
		List<Integer> pickerSlots = eligibleSlots(player, stack, matchComponents);
		double[] before = new double[pickerSlots.size()];
		for (int i = 0; i < before.length; i++) {
			before[i] = PickerData.fillLevel(inventory.getItem(pickerSlots.get(i)));
		}
		FillResult result = fill(player, inventory, pickerSlots, stack, stack.getCount());
		if (result.inserted() > 0) {
			if (noRoomLeft(inventory, pickerSlots, stack)) {
				// この拾う処理で入ったぶんで埋まったときだけ知らせる（設計書 4.5.3、決定 #60）
				notifyFull(player, stack);
			} else if (!result.swapped()) {
				// 入れ替えのお知らせを出していなければ、満杯が近いことを知らせる（設計書 4.5.4、決定 #68）
				notifyNearFull(player, inventory, pickerSlots, before, ModConfig.nearFullThreshold());
			}
		}
		return result.inserted();
	}

	/** fill の結果。入れた数と、入れ替えをしたか。 */
	private record FillResult(int inserted, boolean swapped) {
	}

	/** 満杯が近いことを知らせる（設計書 4.5.4）。before は pickerSlots の順に、入れる前の詰まり具合。 */
	private static void notifyNearFull(Player player, Inventory inventory, List<Integer> pickerSlots, double[] before, double threshold) {
		int slot = nearFullSlot(inventory, pickerSlots, before, threshold);
		if (slot >= 0) {
			ItemStack shulker = PickerData.getStored(inventory.getItem(slot));
			PickerFeedback.message(player, "picker_near_full", shulker.getHoverName(),
					nearFullPercent(PickerData.fillLevel(PickerData.getContents(shulker))));
			playSound(player, 1.5F);
		}
	}

	/**
	 * 詰まり具合が threshold をまたいだピッカーのうち、入れ替えの準備が無い最初の1つのスロット。無ければ -1（設計書 4.5.4。GameTest で使う）。
	 * before は pickerSlots の順に、入れる前の詰まり具合。
	 */
	public static int nearFullSlot(Inventory inventory, List<Integer> pickerSlots, double[] before, double threshold) {
		if (threshold <= 0) {
			return -1;
		}
		boolean hasEmptyShulker = findEmptyShulker(inventory::getItem) >= 0;
		for (int i = 0; i < pickerSlots.size(); i++) {
			ItemStack picker = inventory.getItem(pickerSlots.get(i));
			NonNullList<ItemStack> contents = PickerData.getContents(PickerData.getStored(picker));
			if (crossedNearFull(before[i], PickerData.fillLevel(contents), PickerData.isFull(contents), threshold)
					&& !(PickerData.swapsFull(picker) && hasEmptyShulker)) {
				return pickerSlots.get(i);
			}
		}
		return -1;
	}

	/** 詰まり具合が threshold をまたいで、満杯にはなっていないか（設計書 4.5.4）。threshold が 0 以下なら知らせない。 */
	public static boolean crossedNearFull(double before, double after, boolean full, double threshold) {
		return threshold > 0 && before < threshold && after >= threshold && !full;
	}

	/** 知らせに出す百分率（切り捨て）。 */
	public static int nearFullPercent(double fillLevel) {
		return (int) Math.floor(fillLevel * 100 + 1e-9);
	}

	/** stack をしまえるピッカーのスロット（4.5 の条件3・4）を、調べる順に返す。 */
	private static List<Integer> eligibleSlots(Player player, ItemStack stack, boolean matchComponents) {
		Inventory inventory = player.getInventory();
		int openSlot = PickerMenuBase.openPickerSlot(player);
		List<Integer> pickerSlots = new ArrayList<>();
		for (int slot : slotOrder()) {
			ItemStack picker = inventory.getItem(slot);
			if (PickerData.isPicker(picker)
					&& isEligible(PickerData.isRegistered(picker), PickerData.isPaused(picker), slot, openSlot)
					&& PickerFilter.matches(PickerData.getFilter(picker), stack, matchComponents,
							PickerData.excludesFilter(picker), contentsToMatch(picker))) {
				pickerSlots.add(slot);
			}
		}
		return pickerSlots;
	}

	/** 中身に合わせるピッカーなら登録シュルカーの中身、そうでなければ null（設計書 4.5.1、決定 #69）。 */
	private static List<ItemStack> contentsToMatch(ItemStack picker) {
		return PickerData.matchesContents(picker) ? PickerData.getContents(PickerData.getStored(picker)) : null;
	}

	/**
	 * stack をしまえるピッカーがあり、そのどれにももう1個も入らず、入れ替えもできないか（満杯の知らせの条件。GameTest で使う）。
	 */
	public static boolean noRoomLeft(Player player, ItemStack stack, boolean matchComponents) {
		List<Integer> pickerSlots = eligibleSlots(player, stack, matchComponents);
		return !pickerSlots.isEmpty() && noRoomLeft(player.getInventory(), pickerSlots, stack);
	}

	/** pickerSlots のピッカーへ順に入れ、入りきらなければ入れ替えて入れる。入れた数を返す。 */
	private static FillResult fill(Player player, Inventory inventory, List<Integer> pickerSlots, ItemStack stack, int count) {
		int total = 0;
		boolean swapped = false;
		for (int slot : pickerSlots) {
			if (total >= count) {
				return new FillResult(total, false);
			}
			total += insertIntoPicker(inventory.getItem(slot), stack, count - total);
		}
		for (int slot : pickerSlots) {
			if (!PickerData.swapsFull(inventory.getItem(slot))) {
				continue;
			}
			while (total < count) {
				int emptySlot = findEmptyShulker(inventory::getItem);
				if (emptySlot < 0) {
					return new FillResult(total, swapped);
				}
				ItemStack picker = inventory.getItem(slot);
				ItemStack full = PickerData.getStored(picker);
				ItemStack empty = inventory.getItem(emptySlot);
				// 同じスロットで入れ替えるので、インベントリに空きが無くても増えも減りもしない
				inventory.setItem(emptySlot, full);
				PickerRegistration.register(picker, empty);
				PickerFeedback.message(player, "swapped", full.getHoverName(), empty.getHoverName());
				PickerRegistration.playRegisterSound(player);
				swapped = true;
				int inserted = insertIntoPicker(picker, stack, count - total);
				if (inserted == 0) {
					// 空のシュルカーに入らないアイテムは canCollect で除いているので、ここには来ない
					break;
				}
				total += inserted;
			}
		}
		return new FillResult(total, swapped);
	}

	/**
	 * 満杯の知らせ（設計書 4.5.3）を出す状態か。どのピッカーにも同じアイテムをもう1個も入れられず、
	 * 入れ替え（入れ替えがオンのピッカーと、空のシュルカー）もできない。
	 */
	static boolean noRoomLeft(Inventory inventory, List<Integer> pickerSlots, ItemStack stack) {
		boolean canSwap = false;
		for (int slot : pickerSlots) {
			ItemStack picker = inventory.getItem(slot);
			if (insert(PickerData.getContents(PickerData.getStored(picker)), stack, 1) > 0) {
				return false;
			}
			canSwap |= PickerData.swapsFull(picker);
		}
		return !canSwap || findEmptyShulker(inventory::getItem) < 0;
	}

	/** アクションバーと音で、ピッカーが満杯になったことを知らせる。音はそのプレイヤーにだけ届ける。 */
	private static void notifyFull(Player player, ItemStack stack) {
		PickerFeedback.message(player, "picker_full", stack.getHoverName());
		playSound(player, 1.0F);
	}

	/** バンドルに入らないときの音を、そのプレイヤーにだけ鳴らす。満杯が近い知らせは高めの音程で聞き分ける。 */
	private static void playSound(Player player, float pitch) {
		if (player instanceof ServerPlayer serverPlayer) {
			serverPlayer.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.BUNDLE_INSERT_FAIL),
					SoundSource.PLAYERS, player.getX(), player.getY(), player.getZ(), 1.0F, pitch, player.getRandom().nextLong()));
		}
	}

	/** ピッカーの登録シュルカーに amount 個まで入れ、書き戻す。入れた数を返す。 */
	private static int insertIntoPicker(ItemStack picker, ItemStack stack, int amount) {
		ItemStack shulker = PickerData.getStored(picker);
		NonNullList<ItemStack> contents = PickerData.getContents(shulker);
		int inserted = insert(contents, stack, amount);
		if (inserted > 0) {
			PickerData.setContents(shulker, contents);
			PickerData.setStored(picker, shulker);
		}
		return inserted;
	}

	/** 入れ替えに使う空のシュルカーを探す順（メイン → ホットバー → オフハンド。設計書 4.5.2）。 */
	public static int[] swapSearchOrder() {
		int[] order = new int[MAIN_SIZE + 1];
		int i = 0;
		for (int slot = HOTBAR_SIZE; slot < MAIN_SIZE; slot++) {
			order[i++] = slot;
		}
		for (int slot = 0; slot < HOTBAR_SIZE; slot++) {
			order[i++] = slot;
		}
		order[i] = OFFHAND_SLOT;
		return order;
	}

	/** 入れ替えに使える空のシュルカーがあるスロット。無ければ -1。 */
	public static int findEmptyShulker(IntFunction<ItemStack> slots) {
		return findEmptyShulker(slots, AutoCollector::isEmptyShulker);
	}

	/** isEmptyShulker の代わりに判定を渡せる版（タグを読み込まない単体テストで使う）。 */
	static int findEmptyShulker(IntFunction<ItemStack> slots, Predicate<ItemStack> isEmptyShulker) {
		for (int slot : swapSearchOrder()) {
			if (isEmptyShulker.test(slots.apply(slot))) {
				return slot;
			}
		}
		return -1;
	}

	/** 入れ替えに使える空のシュルカーか。個数が1で、中身が1つも無く、登録できるもの（設計書 4.5.2）。 */
	public static boolean isEmptyShulker(ItemStack stack) {
		return PickerRegistration.isShulker(stack) && isUnusedContainer(stack);
	}

	/**
	 * シュルカーかどうか（タグ）以外の条件。個数が1で、ルートテーブルとロックが無く、中身が1つも無い。
	 * 中身が空なのでピッカーも入っておらず、登録の共通ルール（設計書 4.3）を満たす。
	 */
	static boolean isUnusedContainer(ItemStack stack) {
		return stack.getCount() == 1
				&& !stack.has(DataComponents.CONTAINER_LOOT)
				&& !stack.has(DataComponents.LOCK)
				&& PickerData.getContents(stack).stream().allMatch(ItemStack::isEmpty);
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
