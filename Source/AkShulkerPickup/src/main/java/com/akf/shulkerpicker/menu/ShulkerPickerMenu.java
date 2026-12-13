package com.akf.shulkerpicker.menu;

import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.logic.PickerFilter;
import com.akf.shulkerpicker.logic.PickerRegistration;
import com.akf.shulkerpicker.registry.ModMenus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 設定画面（設計書 4.6）。登録スロット、見本スロット ×9、プレイヤーインベントリ。 */
public class ShulkerPickerMenu extends PickerMenuBase {
	public static final int REGISTER_SLOT = 0;
	public static final int FILTER_START = 1;
	public static final int FILTER_END = FILTER_START + PickerData.FILTER_SIZE;
	public static final int INVENTORY_START = FILTER_END;
	public static final int INVENTORY_END = INVENTORY_START + INVENTORY_SLOT_COUNT;

	public static final int BUTTON_TOGGLE = 0;
	public static final int BUTTON_CONTENTS = 1;
	public static final int BUTTON_SWAP = 2;
	public static final int BUTTON_EXCLUDE = 3;
	public static final int BUTTON_MATCH_CONTENTS = 4;
	public static final int BUTTON_REFILL = 5;

	// 画面の配置（設計書 4.6。背景テクスチャ shulker_picker.png と tools/gen_gui_textures.py に合わせる）
	public static final int IMAGE_WIDTH = 194;
	public static final int IMAGE_HEIGHT = 240;
	/** スロットの列とラベルの左端。9 列のスロット（162）を中央に置く。 */
	public static final int MARGIN_X = (IMAGE_WIDTH - 9 * 18) / 2;
	public static final int REGISTER_X = MARGIN_X + 5;
	public static final int REGISTER_Y = 24;
	public static final int FILTER_X = MARGIN_X;
	public static final int FILTER_Y = 124;
	public static final int INVENTORY_X = MARGIN_X;
	public static final int INVENTORY_Y = 158;

	private final ListeningContainer registerContainer = new ListeningContainer(1);
	private final ListeningContainer filterContainer = new ListeningContainer(PickerData.FILTER_SIZE);

	public ShulkerPickerMenu(int containerId, Inventory inventory, PickerMenuData data) {
		super(ModMenus.SHULKER_PICKER, containerId, inventory, data);

		registerContainer.setItem(0, PickerData.getStored(picker));
		NonNullList<ItemStack> filter = PickerData.getFilter(picker);
		for (int i = 0; i < filter.size(); i++) {
			filterContainer.setItem(i, filter.get(i));
		}

		addSlot(new RegisterSlot(registerContainer, 0, REGISTER_X, REGISTER_Y));
		for (int i = 0; i < PickerData.FILTER_SIZE; i++) {
			addSlot(new FilterSlot(filterContainer, i, FILTER_X + i * 18, FILTER_Y));
		}
		addPlayerInventory(INVENTORY_X, INVENTORY_Y);

		// 変わるたびにピッカーへ書き戻す（設計書 4.6.1、4.6.4）
		registerContainer.setListener(this::writeBack);
		filterContainer.setListener(this::writeBack);
	}

	public boolean hasRegistered() {
		return !registerContainer.getItem(0).isEmpty();
	}

	private List<ItemStack> filterItems() {
		List<ItemStack> list = new ArrayList<>(PickerData.FILTER_SIZE);
		for (int i = 0; i < PickerData.FILTER_SIZE; i++) {
			list.add(filterContainer.getItem(i));
		}
		return list;
	}

	private void writeBack() {
		if (canWriteBack()) {
			PickerData.setStored(picker, registerContainer.getItem(0));
			PickerData.setFilter(picker, filterItems());
		}
	}

	@Override
	public void broadcastChanges() {
		// スロットの中で書き換えられて通知が来なかった場合に備えて、同期の前にも書き戻す
		writeBack();
		super.broadcastChanges();
	}

	@Override
	public void clicked(int slotId, int button, ContainerInput input, Player player) {
		if (slotId >= FILTER_START && slotId < FILTER_END) {
			int index = slotId - FILTER_START;
			switch (input) {
				// 持っているアイテムのコピーを置く（左右どちらのクリックも同じ）。
				// 何も持っていないときはクライアントがアイテム一覧を開くので、サーバーでは何もしない（設計書 4.6.5）
				case PICKUP -> {
					if (!getCarried().isEmpty()) {
						setSample(index, PickerFilter.itemSample(getCarried()));
					}
				}
				case QUICK_MOVE -> setSample(index, ItemStack.EMPTY);
				// ドラッグは canDragTo で弾く
				case QUICK_CRAFT -> super.clicked(slotId, button, input, player);
				// 数字キー、捨てる、ダブルクリックなどは無効
				default -> {
				}
			}
			return;
		}
		super.clicked(slotId, button, input, player);
	}

	/**
	 * 見本を置く。置けないアイテムや重複は無視する。空を渡すとスロットを空にする（設計書 4.6.2）。
	 * sample はアイテムの見本（PickerFilter#itemSample）かタグの見本（PickerFilter#tagSample）。
	 */
	private void setSample(int index, ItemStack sample) {
		if (sample.isEmpty()) {
			filterContainer.setItem(index, ItemStack.EMPTY);
			return;
		}
		if (PickerFilter.canBeSample(sample)
				&& !PickerFilter.isDuplicate(filterItems(), sample, index, ModConfig.matchComponents())) {
			filterContainer.setItem(index, sample.copyWithCount(1));
		}
	}

	/** アイテム一覧で選んだ見本を置く（設計書 4.6.5）。index は見本スロットの番号（0〜8）。sample はタグの見本でもよい。 */
	public void setSampleFromList(int index, ItemStack sample) {
		if (index >= 0 && index < PickerData.FILTER_SIZE && !sample.isEmpty()) {
			setSample(index, sample);
		}
	}

	/** 見本スロットの今の中身（表示と重複の判定に使う）。 */
	public List<ItemStack> samples() {
		return filterItems();
	}

	@Override
	public boolean canDragTo(Slot slot) {
		return !(slot instanceof FilterSlot);
	}

	@Override
	public boolean canTakeItemForPickAll(ItemStack carried, Slot slot) {
		return !(slot instanceof FilterSlot) && !(slot instanceof RegisterSlot) && super.canTakeItemForPickAll(carried, slot);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();

		// 登録スロット → インベントリ（解除）
		if (index == REGISTER_SLOT) {
			ItemStack copy = stack.copy();
			if (!moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true)) {
				return ItemStack.EMPTY;
			}
			if (stack.isEmpty()) {
				slot.setByPlayer(ItemStack.EMPTY);
			} else {
				slot.setChanged();
			}
			return copy;
		}

		if (index < INVENTORY_START || slot instanceof LockedSlot) {
			return ItemStack.EMPTY;
		}

		// インベントリのシュルカー → 登録スロット（空なら登録）
		if (PickerRegistration.isShulker(stack)) {
			Slot register = slots.get(REGISTER_SLOT);
			if (!register.hasItem() && register.mayPlace(stack)) {
				register.setByPlayer(stack.split(1));
				if (stack.isEmpty()) {
					slot.setByPlayer(ItemStack.EMPTY);
				} else {
					slot.setChanged();
				}
			}
			return ItemStack.EMPTY;
		}

		// それ以外 → 空いている見本スロットにコピーを置く（実物は動かさない）
		if (PickerFilter.canBeSample(stack)
				&& !PickerFilter.isDuplicate(filterItems(), stack, -1, ModConfig.matchComponents())) {
			for (int i = 0; i < PickerData.FILTER_SIZE; i++) {
				if (filterContainer.getItem(i).isEmpty()) {
					filterContainer.setItem(i, PickerFilter.itemSample(stack));
					break;
				}
			}
		}
		return ItemStack.EMPTY;
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		switch (id) {
			case BUTTON_TOGGLE -> {
				if (canWriteBack()) {
					PickerData.setPaused(picker, !PickerData.isPaused(picker));
				}
				return true;
			}
			case BUTTON_SWAP -> {
				if (canWriteBack()) {
					PickerData.setSwapsFull(picker, !PickerData.swapsFull(picker));
				}
				return true;
			}
			case BUTTON_EXCLUDE -> {
				if (canWriteBack()) {
					PickerData.setExcludesFilter(picker, !PickerData.excludesFilter(picker));
				}
				return true;
			}
			case BUTTON_MATCH_CONTENTS -> {
				if (canWriteBack()) {
					PickerData.setMatchesContents(picker, !PickerData.matchesContents(picker));
				}
				return true;
			}
			case BUTTON_REFILL -> {
				if (canWriteBack()) {
					PickerData.setRefillsHotbar(picker, !PickerData.refillsHotbar(picker));
				}
				return true;
			}
			case BUTTON_CONTENTS -> {
				if (hasRegistered() && canWriteBack() && player instanceof ServerPlayer serverPlayer) {
					writeBack();
					PickerMenus.openContents(serverPlayer, data);
				}
				return true;
			}
			default -> {
				return false;
			}
		}
	}
}
