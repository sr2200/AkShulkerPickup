package com.akf.shulkerpicker.logic;

import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** 登録と解除の共通処理（設計書 4.3、4.4）。 */
public final class PickerRegistration {
	/** 登録できない理由。messageKey は message.ak_shulker_picker.&lt;messageKey&gt; に使う。 */
	public enum Reject {
		NOT_SHULKER("reject_not_shulker"),
		ALREADY_REGISTERED("already_registered"),
		LOOT_TABLE("reject_loot_table"),
		LOCKED("reject_locked"),
		CONTAINS_PICKER("reject_contains_picker");

		public final String messageKey;

		Reject(String messageKey) {
			this.messageKey = messageKey;
		}
	}

	private PickerRegistration() {
	}

	public static boolean isShulker(ItemStack stack) {
		return stack.is(ItemTags.SHULKER_BOXES);
	}

	/** シュルカーそのものの判定（ピッカーの状態は見ない）。登録スロットでも使う。 */
	public static Optional<Reject> checkShulker(ItemStack shulker) {
		if (!isShulker(shulker)) {
			return Optional.of(Reject.NOT_SHULKER);
		}
		if (shulker.has(DataComponents.CONTAINER_LOOT)) {
			return Optional.of(Reject.LOOT_TABLE);
		}
		if (shulker.has(DataComponents.LOCK)) {
			return Optional.of(Reject.LOCKED);
		}
		// ホッパーで入れられた登録済みのピッカーによる入れ子を止める（設計書 5.3）。未登録のピッカーは入っていてよい
		if (PickerData.containsRegisteredPicker(PickerData.getContents(shulker))) {
			return Optional.of(Reject.CONTAINS_PICKER);
		}
		return Optional.empty();
	}

	/** 登録できるか（共通ルール。設計書 4.3）。 */
	public static Optional<Reject> check(ItemStack picker, ItemStack shulker) {
		if (PickerData.isRegistered(picker)) {
			return Optional.of(Reject.ALREADY_REGISTERED);
		}
		return checkShulker(shulker);
	}

	/** 登録する。判定は呼ぶ側で済ませておく。 */
	public static void register(ItemStack picker, ItemStack shulker) {
		PickerData.setStored(picker, shulker.copyWithCount(1));
	}

	/** 解除して、登録していたシュルカーを返す。未登録なら空。 */
	public static ItemStack unregister(ItemStack picker) {
		ItemStack shulker = PickerData.getStored(picker);
		PickerData.setStored(picker, ItemStack.EMPTY);
		return shulker;
	}

	/**
	 * インベントリへ返す。入らなければ足元に落とす（設計書 4.4.2）。
	 * Inventory#add はクリエイティブでは入りきらない分を消してしまう（中身ごと消える）ので使わない。
	 * placeItemBackInInventory は空きスロットを探してから入れ、無ければ落とす。
	 */
	public static void giveOrDrop(Player player, ItemStack stack) {
		player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
	}

	public static void playRegisterSound(Player player) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.SHULKER_BOX_CLOSE, SoundSource.PLAYERS, 0.7F, 1.0F);
	}

	public static void playUnregisterSound(Player player) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.SHULKER_BOX_OPEN, SoundSource.PLAYERS, 0.7F, 1.0F);
	}
}
