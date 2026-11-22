package com.akf.shulkerpicker.item;

import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.logic.PickerFeedback;
import com.akf.shulkerpicker.logic.PickerRegistration;
import com.akf.shulkerpicker.menu.PickerMenuData;
import com.akf.shulkerpicker.menu.PickerMenus;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;

/**
 * ShulkerPicker（設計書 4.1）。
 * ツールチップはクライアント側の PickerTooltip で作る（client のコードを参照しないため）。
 */
public class ShulkerPickerItem extends Item {
	/** バンドルの満杯のバーの色（設計書 4.1.2）。 */
	private static final int FULL_BAR_COLOR = ARGB.colorFromFloat(1.0F, 1.0F, 0.33F, 0.33F);
	/** バンドルのバーの色。 */
	private static final int BAR_COLOR = ARGB.colorFromFloat(1.0F, 0.44F, 0.53F, 1.0F);

	public ShulkerPickerItem(Properties properties) {
		super(properties);
	}

	/**
	 * いつも false（設計書 5.3）。26.3 のこのメソッドは ItemStack を受け取らないので、登録状態で変えられない。
	 * 未登録のピッカーをシュルカーとバンドルに入れられるようにするのは、ShulkerBoxSlotMixin と BundleContentsMixin（決定 #42）。
	 */
	@Override
	public boolean canFitInsideContainerItems() {
		return false;
	}

	// ---- 詰まり具合のバー（設計書 4.1.2。バンドルと同じ） ----

	@Override
	public boolean isBarVisible(ItemStack picker) {
		return PickerData.hasAnyContents(picker);
	}

	@Override
	public int getBarWidth(ItemStack picker) {
		if (PickerData.isFull(picker)) {
			return MAX_BAR_WIDTH;
		}
		// 満杯でないときは、丸めで満杯と同じ幅にならないようにする
		int width = 1 + (int) Math.floor(PickerData.fillLevel(picker) * (MAX_BAR_WIDTH - 1));
		return Math.min(width, MAX_BAR_WIDTH - 1);
	}

	@Override
	public int getBarColor(ItemStack picker) {
		return PickerData.isFull(picker) ? FULL_BAR_COLOR : BAR_COLOR;
	}

	// ---- ワールドでの操作（W3・W5。ブロックでの W1・W2・W4 は PickerBlockInteraction） ----

	/**
	 * 空中か、右クリックで何も起きないブロックを右クリックしたとき（useOn は PASS のままにして、ここに来させる）。
	 */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack picker = player.getItemInHand(hand);
		if (player.isSecondaryUseActive()) {
			// W5：解除してインベントリへ（W6：未登録なら何もしない）
			if (!PickerData.isRegistered(picker)) {
				return InteractionResult.PASS;
			}
			if (player instanceof ServerPlayer serverPlayer) {
				ItemStack shulker = PickerRegistration.unregister(picker);
				PickerRegistration.giveOrDrop(serverPlayer, shulker);
				PickerRegistration.playUnregisterSound(serverPlayer);
				PickerFeedback.message(serverPlayer, "unregistered");
			}
			return InteractionResult.SUCCESS;
		}
		// W3：設定画面を開く
		if (player instanceof ServerPlayer serverPlayer) {
			PickerMenus.openSettings(serverPlayer, PickerMenuData.of(player, hand));
		}
		return InteractionResult.SUCCESS;
	}

	// ---- インベントリ画面での操作（バンドル式。設計書 4.2.2） ----

	/** カーソルにピッカーを持ってスロットを右クリックしたとき（B1・B3・B5）。 */
	@Override
	public boolean overrideStackedOnOther(ItemStack picker, Slot slot, ClickAction action, Player player) {
		if (action != ClickAction.SECONDARY || !slot.allowModification(player)) {
			return false;
		}
		ItemStack other = slot.getItem();

		if (PickerData.isRegistered(picker)) {
			if (other.isEmpty()) {
				// B3：登録を解除し、シュルカーをそのスロットに置く（置けるスロットだけ）
				ItemStack shulker = PickerData.getStored(picker);
				if (!slot.mayPlace(shulker)) {
					return false;
				}
				ItemStack rest = slot.safeInsert(shulker);
				if (!rest.isEmpty()) {
					return false;
				}
				PickerData.setStored(picker, ItemStack.EMPTY);
				PickerFeedback.bundleRemove(player);
				return true;
			}
			// B5：登録済みでシュルカーをクリックしても入れ替えない
			return PickerRegistration.isShulker(other);
		}

		// B1：スロットのシュルカーを登録する
		if (!PickerRegistration.isShulker(other) || !slot.mayPickup(player)) {
			return false;
		}
		Optional<PickerRegistration.Reject> reject = PickerRegistration.check(picker, other);
		if (reject.isPresent()) {
			PickerFeedback.message(player, reject.get().messageKey);
			return true;
		}
		ItemStack taken = slot.safeTake(1, 1, player);
		if (taken.isEmpty()) {
			return true;
		}
		PickerRegistration.register(picker, taken);
		PickerFeedback.bundleInsert(player);
		return true;
	}

	/** スロットのピッカーを、カーソルに何かを持って（または空で）右クリックしたとき（B2・B4）。 */
	@Override
	public boolean overrideOtherStackedOnMe(ItemStack picker, ItemStack carried, Slot slot, ClickAction action,
			Player player, SlotAccess carriedAccess) {
		if (action != ClickAction.SECONDARY || !slot.allowModification(player)) {
			return false;
		}

		if (PickerData.isRegistered(picker)) {
			if (carried.isEmpty()) {
				// B4：登録を解除し、シュルカーをカーソルに持たせる
				ItemStack shulker = PickerRegistration.unregister(picker);
				carriedAccess.set(shulker);
				slot.setChanged();
				PickerFeedback.bundleRemove(player);
				return true;
			}
			// 登録済みのピッカーにシュルカーを重ねても入れ替えない
			return PickerRegistration.isShulker(carried);
		}

		// B2：カーソルのシュルカーを登録する
		if (!PickerRegistration.isShulker(carried)) {
			return false;
		}
		// シュルカーの画面や中身画面の未登録のピッカーを、その場で登録済みにしない（設計書 4.2.2、5.3）
		if (!canStayRegistered(picker, carried, slot)) {
			return false;
		}
		Optional<PickerRegistration.Reject> reject = PickerRegistration.check(picker, carried);
		if (reject.isPresent()) {
			PickerFeedback.message(player, reject.get().messageKey);
			return true;
		}
		PickerRegistration.register(picker, carried);
		carried.shrink(1);
		slot.setChanged();
		PickerFeedback.bundleInsert(player);
		return true;
	}

	/** 登録したあとのピッカーを、そのスロットに置いておけるか。登録済みにしたコピーで調べる。 */
	private static boolean canStayRegistered(ItemStack picker, ItemStack shulker, Slot slot) {
		ItemStack registered = picker.copy();
		PickerRegistration.register(registered, shulker);
		return slot.mayPlace(registered);
	}

	// ---- 燃えたとき（設計書 9章） ----

	/** バニラのシュルカーと同じく、登録シュルカーの中身だけをその場に落とす。シュルカーとピッカーは消える。 */
	@Override
	public void onDestroyed(ItemEntity itemEntity) {
		ItemStack picker = itemEntity.getItem();
		ItemStack shulker = PickerRegistration.unregister(picker);
		if (shulker.isEmpty()) {
			return;
		}
		ItemUtils.onContainerDestroyed(itemEntity, PickerData.getContents(shulker).stream().filter(stack -> !stack.isEmpty()));
	}
}
