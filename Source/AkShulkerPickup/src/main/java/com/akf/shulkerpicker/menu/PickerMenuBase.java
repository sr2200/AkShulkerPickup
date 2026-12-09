package com.akf.shulkerpicker.menu;

import com.akf.shulkerpicker.logic.PickerData;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 設定画面と中身画面に共通の処理（設計書 4.6.4）。
 * 開くときに使ったピッカーのスロットをロックし、stillValid は ItemStack の参照で比べる。
 * 閉じたときにメニューのコンテナの中身は返さない（中身はすでにコンポーネントに保存してあるため）。
 */
public abstract class PickerMenuBase extends AbstractContainerMenu {
	public static final int INVENTORY_SLOT_COUNT = 36;

	protected final Player player;
	protected final Inventory inventory;
	protected final PickerMenuData data;
	/** 開いたときにスロットにあったピッカー。同じオブジェクトがスロットにある間だけ書き戻す。 */
	protected final ItemStack picker;

	protected PickerMenuBase(MenuType<?> type, int containerId, Inventory inventory, PickerMenuData data) {
		super(type, containerId);
		this.player = inventory.player;
		this.inventory = inventory;
		this.data = data;
		this.picker = data.isValidSlot() ? inventory.getItem(data.slot()) : ItemStack.EMPTY;
	}

	public PickerMenuData data() {
		return data;
	}

	/** 画面が対象にしているピッカーのスロット番号。 */
	public int pickerSlot() {
		return data.slot();
	}

	/** 表示用の今のピッカー。クライアントでは同期で ItemStack が置き換わるので、インベントリから読む。 */
	public ItemStack currentPicker() {
		return data.isValidSlot() ? inventory.getItem(data.slot()) : ItemStack.EMPTY;
	}

	/** プレイヤーが開いている画面が対象にしているピッカーのスロット。開いていなければ -1（設計書 4.9）。 */
	public static int openPickerSlot(Player player) {
		return player.containerMenu instanceof PickerMenuBase menu ? menu.pickerSlot() : -1;
	}

	/** 開いたときのピッカーが、まだ同じスロットにあるか（参照で比べる）。 */
	protected boolean isPickerPresent() {
		return PickerData.isPicker(picker) && inventory.getItem(data.slot()) == picker;
	}

	/** サーバー側で、ピッカーがまだある間だけ書き戻す。 */
	protected boolean canWriteBack() {
		return !player.level().isClientSide() && isPickerPresent();
	}

	@Override
	public boolean stillValid(Player player) {
		return isPickerPresent();
	}

	/** プレイヤーインベントリ（メイン 3 段とホットバー）のスロットを足す。ピッカーのスロットはロックする。 */
	protected void addPlayerInventory(int left, int top) {
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addInventorySlot(col + row * 9 + 9, left + col * 18, top + row * 18);
			}
		}
		for (int col = 0; col < 9; col++) {
			addInventorySlot(col, left + col * 18, top + 58);
		}
	}

	private void addInventorySlot(int index, int x, int y) {
		Slot.Section section = index < 9 ? Slot.Section.HOTBAR : Slot.Section.INVENTORY;
		addSlot(index == data.slot() ? new LockedSlot(inventory, index, x, y, section) : new Slot(inventory, index, x, y, section));
	}

	@Override
	public void clicked(int slotId, int button, ContainerInput input, Player player) {
		// 数字キーと F キーの入れ替えは、入れ替え先（button = ホットバー 0〜8、オフハンド 40）も調べる
		if (input == ContainerInput.SWAP && button == data.slot()) {
			return;
		}
		if (slotId >= 0 && slotId < slots.size() && slots.get(slotId) instanceof LockedSlot) {
			return;
		}
		super.clicked(slotId, button, input, player);
	}
}
