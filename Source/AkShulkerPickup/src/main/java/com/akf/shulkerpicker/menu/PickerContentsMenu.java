package com.akf.shulkerpicker.menu;

import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.registry.ModMenus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 中身画面（設計書 4.7）。登録シュルカーの 27 スロットを出し入れする。 */
public class PickerContentsMenu extends PickerMenuBase {
	public static final int CONTENTS_END = PickerData.SHULKER_SIZE;
	public static final int INVENTORY_START = CONTENTS_END;
	public static final int INVENTORY_END = INVENTORY_START + INVENTORY_SLOT_COUNT;

	public static final int BUTTON_BACK = 0;

	// 画面の配置（設計書 4.7。背景テクスチャ picker_contents.png と tools/gen_gui_textures.py に合わせる）
	public static final int IMAGE_WIDTH = ShulkerPickerMenu.IMAGE_WIDTH;
	public static final int IMAGE_HEIGHT = 179;
	public static final int MARGIN_X = ShulkerPickerMenu.MARGIN_X;
	public static final int CONTENTS_Y = 27;
	public static final int INVENTORY_Y = 97;

	private final ListeningContainer contents = new ListeningContainer(PickerData.SHULKER_SIZE);

	public PickerContentsMenu(int containerId, Inventory inventory, PickerMenuData data) {
		super(ModMenus.PICKER_CONTENTS, containerId, inventory, data);

		NonNullList<ItemStack> items = PickerData.getContents(PickerData.getStored(picker));
		for (int i = 0; i < items.size(); i++) {
			contents.setItem(i, items.get(i));
		}
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				// バニラのシュルカーと同じく、シュルカーに入れられないものは置けない
				addSlot(new ShulkerBoxSlot(contents, col + row * 9, MARGIN_X + col * 18, CONTENTS_Y + row * 18));
			}
		}
		addPlayerInventory(MARGIN_X, INVENTORY_Y);

		contents.setListener(this::writeBack);
	}

	private void writeBack() {
		if (!canWriteBack()) {
			return;
		}
		ItemStack shulker = PickerData.getStored(picker);
		if (shulker.isEmpty()) {
			return;
		}
		List<ItemStack> list = new ArrayList<>(PickerData.SHULKER_SIZE);
		for (int i = 0; i < PickerData.SHULKER_SIZE; i++) {
			list.add(contents.getItem(i));
		}
		PickerData.setContents(shulker, list);
		PickerData.setStored(picker, shulker);
	}

	@Override
	public void broadcastChanges() {
		writeBack();
		super.broadcastChanges();
	}

	@Override
	public boolean stillValid(Player player) {
		return super.stillValid(player) && PickerData.isRegistered(picker);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem() || slot instanceof LockedSlot) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		if (index < CONTENTS_END) {
			if (!moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true)) {
				return ItemStack.EMPTY;
			}
		} else if (!moveItemStackTo(stack, 0, CONTENTS_END, false)) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return copy;
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (id == BUTTON_BACK) {
			if (canWriteBack() && player instanceof ServerPlayer serverPlayer) {
				writeBack();
				PickerMenus.openSettings(serverPlayer, data);
			}
			return true;
		}
		return false;
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		if (!player.level().isClientSide()) {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.SHULKER_BOX_CLOSE, SoundSource.PLAYERS, 0.5F, 1.0F);
		}
	}
}
