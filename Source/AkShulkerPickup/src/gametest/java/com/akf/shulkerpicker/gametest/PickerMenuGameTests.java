package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.menu.PickerContentsMenu;
import com.akf.shulkerpicker.menu.PickerMenuData;
import com.akf.shulkerpicker.menu.PickerMenus;
import com.akf.shulkerpicker.menu.ShulkerPickerMenu;
import com.akf.shulkerpicker.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/**
 * 設定画面と中身画面の操作（設計書 4.6、4.7）を、サーバー側のメニューで確かめる。
 * 登録スロット、見本スロット、Shift+クリックの振り分け、ボタン、ピッカーのスロットのロック、閉じたときに複製しないこと。
 */
public class PickerMenuGameTests {
	@GameTest
	public void settingsMenuOperations(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		player.getInventory().setItem(0, picker);
		ItemStack shulker = new ItemStack(Items.DYED_SHULKER_BOX.red());
		List<ItemStack> contents = new ArrayList<>(PickerData.getContents(shulker));
		contents.set(0, new ItemStack(Items.DIAMOND, 2));
		PickerData.setContents(shulker, contents);
		player.getInventory().setItem(10, shulker);
		player.getInventory().setItem(11, new ItemStack(Items.COBBLESTONE, 5));

		PickerMenus.openSettings(player, PickerMenuData.of(player, InteractionHand.MAIN_HAND));
		helper.assertTrue(player.containerMenu instanceof ShulkerPickerMenu, "設定画面が開かない");
		ShulkerPickerMenu menu = (ShulkerPickerMenu) player.containerMenu;

		// インベントリのシュルカーを Shift+クリック → 登録スロットへ（登録）
		menu.clicked(menuSlot(menu, player, 10), 0, ContainerInput.QUICK_MOVE, player);
		menu.broadcastChanges();
		helper.assertTrue(PickerData.getStored(held(player)).is(Items.DYED_SHULKER_BOX.red()), "Shift+クリックで登録されない");
		helper.assertTrue(player.getInventory().getItem(10).isEmpty(), "登録したシュルカーがインベントリに残った");

		// シュルカー以外を Shift+クリック → 見本スロットへコピー（実物は減らない）
		menu.clicked(menuSlot(menu, player, 11), 0, ContainerInput.QUICK_MOVE, player);
		menu.broadcastChanges();
		helper.assertTrue(PickerData.getFilter(held(player)).get(0).is(Items.COBBLESTONE), "Shift+クリックで見本に入らない");
		helper.assertValueEqual(player.getInventory().getItem(11).getCount(), 5, "見本にしたアイテムの実物の数");

		// カーソルのアイテムで見本スロットをクリック → コピーを置く。カーソルは減らない
		menu.setCarried(new ItemStack(Items.DIRT, 3));
		menu.clicked(ShulkerPickerMenu.FILTER_START + 3, 0, ContainerInput.PICKUP, player);
		helper.assertValueEqual(menu.getCarried().getCount(), 3, "見本を置いたあとのカーソル");
		// 重複は置けない
		menu.setCarried(new ItemStack(Items.COBBLESTONE));
		menu.clicked(ShulkerPickerMenu.FILTER_START + 4, 0, ContainerInput.PICKUP, player);
		menu.setCarried(ItemStack.EMPTY);
		menu.broadcastChanges();
		List<ItemStack> filter = PickerData.getFilter(held(player));
		helper.assertTrue(filter.get(3).is(Items.DIRT) && filter.get(3).getCount() == 1, "見本スロット 3 が土になっていない: " + filter);
		helper.assertTrue(filter.get(4).isEmpty(), "重複した見本が置けてしまった: " + filter);

		// 見本スロットを Shift+クリック → 空にする
		menu.clicked(ShulkerPickerMenu.FILTER_START + 3, 0, ContainerInput.QUICK_MOVE, player);
		menu.broadcastChanges();
		helper.assertTrue(PickerData.getFilter(held(player)).get(3).isEmpty(), "Shift+クリックで見本が消えない");

		// ボタン：オン／オフ、入れ替え、除外、中身に合わせる、補充
		menu.clickMenuButton(player, ShulkerPickerMenu.BUTTON_TOGGLE);
		helper.assertTrue(PickerData.isPaused(held(player)), "オン／オフのボタンで一時停止にならない");
		menu.clickMenuButton(player, ShulkerPickerMenu.BUTTON_TOGGLE);
		helper.assertTrue(!PickerData.isPaused(held(player)), "もう一度押しても動作中に戻らない");
		menu.clickMenuButton(player, ShulkerPickerMenu.BUTTON_SWAP);
		helper.assertTrue(!PickerData.swapsFull(held(player)), "入れ替えのボタンでオフにならない");
		menu.clickMenuButton(player, ShulkerPickerMenu.BUTTON_EXCLUDE);
		helper.assertTrue(PickerData.excludesFilter(held(player)), "除外のボタンでオンにならない");
		menu.clickMenuButton(player, ShulkerPickerMenu.BUTTON_EXCLUDE);
		helper.assertTrue(!PickerData.excludesFilter(held(player)), "除外のボタンをもう一度押してもオフに戻らない");
		menu.clickMenuButton(player, ShulkerPickerMenu.BUTTON_MATCH_CONTENTS);
		helper.assertTrue(PickerData.matchesContents(held(player)), "中身に合わせるのボタンでオンにならない");
		menu.clickMenuButton(player, ShulkerPickerMenu.BUTTON_MATCH_CONTENTS);
		helper.assertTrue(!PickerData.matchesContents(held(player)), "中身に合わせるのボタンをもう一度押してもオフに戻らない");
		menu.clickMenuButton(player, ShulkerPickerMenu.BUTTON_REFILL);
		helper.assertTrue(PickerData.refillsHotbar(held(player)), "補充のボタンでオンにならない");
		menu.clickMenuButton(player, ShulkerPickerMenu.BUTTON_REFILL);
		helper.assertTrue(!PickerData.refillsHotbar(held(player)), "補充のボタンをもう一度押してもオフに戻らない");

		// ピッカーのスロットはロック：クリックでも数字キーの入れ替えでも動かない
		menu.clicked(menuSlot(menu, player, 0), 0, ContainerInput.PICKUP, player);
		helper.assertTrue(menu.getCarried().isEmpty() && PickerData.isPicker(player.getInventory().getItem(0)), "ロックしたピッカーを持てた");
		menu.clicked(menuSlot(menu, player, 11), 0, ContainerInput.SWAP, player);
		helper.assertTrue(PickerData.isPicker(player.getInventory().getItem(0)), "数字キーでロックしたピッカーが動いた");

		// 登録スロットを Shift+クリック → 解除してインベントリへ
		menu.clicked(ShulkerPickerMenu.REGISTER_SLOT, 0, ContainerInput.QUICK_MOVE, player);
		menu.broadcastChanges();
		helper.assertTrue(!PickerData.isRegistered(held(player)), "Shift+クリックで解除されない");
		helper.assertValueEqual(count(player, Items.DYED_SHULKER_BOX.red()), 1, "インベントリに戻ったシュルカー");

		// 閉じても複製しない
		player.closeContainer();
		helper.assertValueEqual(count(player, Items.DYED_SHULKER_BOX.red()), 1, "閉じたあとのシュルカー（複製）");
		helper.assertValueEqual(count(player, Items.COBBLESTONE), 5, "閉じたあとの丸石");
		helper.succeed();
	}

	@GameTest
	public void contentsMenuOperations(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
		List<ItemStack> contents = new ArrayList<>(PickerData.getContents(shulker));
		contents.set(0, new ItemStack(Items.DIAMOND, 7));
		PickerData.setContents(shulker, contents);
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		PickerData.setStored(picker, shulker);
		player.getInventory().setItem(0, picker);
		player.getInventory().setItem(12, new ItemStack(Items.IRON_INGOT, 9));
		player.getInventory().setItem(13, new ItemStack(Items.DYED_SHULKER_BOX.blue()));

		PickerMenus.openContents(player, PickerMenuData.of(player, InteractionHand.MAIN_HAND));
		helper.assertTrue(player.containerMenu instanceof PickerContentsMenu, "中身画面が開かない");
		PickerContentsMenu menu = (PickerContentsMenu) player.containerMenu;

		// 中身のダイヤを Shift+クリック → インベントリへ
		menu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
		// インベントリの鉄を Shift+クリック → 中身へ
		menu.clicked(menuSlot(menu, player, 12), 0, ContainerInput.QUICK_MOVE, player);
		// シュルカーボックスは中身に入らない
		menu.clicked(menuSlot(menu, player, 13), 0, ContainerInput.QUICK_MOVE, player);
		menu.broadcastChanges();

		List<ItemStack> now = PickerData.getContents(PickerData.getStored(held(player)));
		helper.assertValueEqual(countIn(now, Items.DIAMOND), 0, "中身に残ったダイヤ");
		helper.assertValueEqual(countIn(now, Items.IRON_INGOT), 9, "中身に入った鉄");
		helper.assertValueEqual(countIn(now, Items.DYED_SHULKER_BOX.blue()), 0, "中身に入ったシュルカー");
		helper.assertValueEqual(count(player, Items.DIAMOND), 7, "インベントリのダイヤ");

		// 閉じても中身をプレイヤーに返さない（複製しない）
		player.closeContainer();
		helper.assertValueEqual(count(player, Items.IRON_INGOT), 0, "閉じたあとにインベントリに出た鉄（複製）");
		helper.assertValueEqual(count(player, Items.DIAMOND), 7, "閉じたあとのダイヤ");
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(held(player))), Items.IRON_INGOT), 9, "閉じたあとの中身の鉄");
		helper.succeed();
	}

	/** 開いたあとにピッカーが置き換わったら、画面は無効になる（stillValid。4.6.4）。 */
	@GameTest
	public void replacedPickerInvalidatesMenu(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		PickerData.setStored(picker, new ItemStack(Items.SHULKER_BOX));
		player.getInventory().setItem(0, picker);
		PickerMenus.openContents(player, PickerMenuData.of(player, InteractionHand.MAIN_HAND));
		AbstractContainerMenu menu = player.containerMenu;
		helper.assertTrue(menu.stillValid(player), "開いた直後に無効");
		player.getInventory().setItem(0, picker.copy());
		helper.assertTrue(!menu.stillValid(player), "別の ItemStack に置き換わっても有効のまま");
		helper.succeed();
	}

	/** 未登録のピッカーは置いたシュルカーの画面とバンドルに入り、登録済みは入らない（5.3、決定 #42）。実際のメニューのクリックで確かめる。 */
	@GameTest
	public void pickerIntoShulkerScreenAndBundle(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos pos = new BlockPos(2, 1, 2);
		helper.setBlock(pos, Blocks.SHULKER_BOX);
		ShulkerBoxBlockEntity box = (ShulkerBoxBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
		ItemStack registered = new ItemStack(ModItems.SHULKER_PICKER);
		PickerData.setStored(registered, new ItemStack(Items.SHULKER_BOX));
		player.getInventory().setItem(9, new ItemStack(ModItems.SHULKER_PICKER));
		player.getInventory().setItem(10, registered);
		player.getInventory().setItem(11, new ItemStack(Items.BUNDLE));
		player.getInventory().setItem(12, new ItemStack(ModItems.SHULKER_PICKER));
		player.getInventory().setItem(13, registered.copy());
		player.openMenu(box);
		AbstractContainerMenu menu = player.containerMenu;

		// 未登録：持って箱のスロット 0 に置ける
		menu.clicked(menuSlot(menu, player, 9), 0, ContainerInput.PICKUP, player);
		menu.clicked(0, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(PickerData.isPicker(box.getItem(0)) && menu.getCarried().isEmpty(), "未登録のピッカーが箱に入らない");

		// 登録済み：置こうとしてもカーソルに残る。Shift+クリックでも入らない
		menu.clicked(menuSlot(menu, player, 10), 0, ContainerInput.PICKUP, player);
		menu.clicked(1, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(box.getItem(1).isEmpty() && PickerData.isRegistered(menu.getCarried()), "登録済みのピッカーが箱に入った");
		menu.clicked(menuSlot(menu, player, 10), 0, ContainerInput.PICKUP, player);
		menu.clicked(menuSlot(menu, player, 13), 0, ContainerInput.QUICK_MOVE, player);
		helper.assertTrue(PickerData.isRegistered(player.getInventory().getItem(13)), "Shift+クリックで登録済みのピッカーが箱に入った");

		// バンドルを持って左クリック：未登録は入り、登録済みは入らない
		menu.clicked(menuSlot(menu, player, 11), 0, ContainerInput.PICKUP, player);
		menu.clicked(menuSlot(menu, player, 12), 0, ContainerInput.PICKUP, player);
		helper.assertTrue(player.getInventory().getItem(12).isEmpty(), "未登録のピッカーがバンドルに入らない");
		menu.clicked(menuSlot(menu, player, 10), 0, ContainerInput.PICKUP, player);
		helper.assertTrue(PickerData.isRegistered(player.getInventory().getItem(10)), "登録済みのピッカーがバンドルに入った");
		BundleContents bundle = menu.getCarried().get(DataComponents.BUNDLE_CONTENTS);
		helper.assertValueEqual(bundle == null ? 0 : bundle.size(), 1, "バンドルの中の数");
		player.closeContainer();
		helper.succeed();
	}

	/**
	 * 設定画面のボタン 1 で中身画面へ、中身画面のボタン 0 で設定画面へ戻る（4.6.3、4.7）。
	 * 行き来しても、中身もフィルターも増えたり減ったりしない。未登録のピッカーではボタン 1 を押しても中身画面は開かない。
	 */
	@GameTest
	public void switchBetweenSettingsAndContents(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
		List<ItemStack> contents = new ArrayList<>(PickerData.getContents(shulker));
		contents.set(0, new ItemStack(Items.DIAMOND, 7));
		PickerData.setContents(shulker, contents);
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		PickerData.setStored(picker, shulker);
		player.getInventory().setItem(0, picker);
		player.getInventory().setItem(12, new ItemStack(Items.IRON_INGOT, 9));

		PickerMenus.openSettings(player, PickerMenuData.of(player, InteractionHand.MAIN_HAND));
		ShulkerPickerMenu settings = (ShulkerPickerMenu) player.containerMenu;
		// 見本を1つ置いてから中身画面へ
		settings.clicked(menuSlot(settings, player, 12), 0, ContainerInput.QUICK_MOVE, player);
		settings.broadcastChanges();
		settings.clickMenuButton(player, ShulkerPickerMenu.BUTTON_CONTENTS);
		helper.assertTrue(player.containerMenu instanceof PickerContentsMenu, "ボタン 1 で中身画面が開かない");

		// 中身画面でダイヤを出し、鉄を入れてから設定画面へ戻る
		PickerContentsMenu contentsMenu = (PickerContentsMenu) player.containerMenu;
		contentsMenu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
		contentsMenu.clicked(menuSlot(contentsMenu, player, 12), 0, ContainerInput.QUICK_MOVE, player);
		contentsMenu.broadcastChanges();
		contentsMenu.clickMenuButton(player, PickerContentsMenu.BUTTON_BACK);
		helper.assertTrue(player.containerMenu instanceof ShulkerPickerMenu, "ボタン 0 で設定画面に戻らない");

		// もう2往復して、何もしなければ変わらないこと
		for (int i = 0; i < 2; i++) {
			player.containerMenu.clickMenuButton(player, ShulkerPickerMenu.BUTTON_CONTENTS);
			helper.assertTrue(player.containerMenu instanceof PickerContentsMenu, (i + 2) + " 回目：中身画面が開かない");
			player.containerMenu.clickMenuButton(player, PickerContentsMenu.BUTTON_BACK);
			helper.assertTrue(player.containerMenu instanceof ShulkerPickerMenu, (i + 2) + " 回目：設定画面に戻らない");
		}
		player.closeContainer();

		List<ItemStack> now = PickerData.getContents(PickerData.getStored(held(player)));
		helper.assertValueEqual(countIn(now, Items.DIAMOND), 0, "中身のダイヤ");
		helper.assertValueEqual(countIn(now, Items.IRON_INGOT), 9, "中身の鉄");
		helper.assertValueEqual(count(player, Items.DIAMOND), 7, "インベントリのダイヤ");
		helper.assertValueEqual(count(player, Items.IRON_INGOT), 0, "インベントリの鉄（複製）");
		helper.assertTrue(PickerData.getFilter(held(player)).get(0).is(Items.IRON_INGOT), "見本が消えた: " + PickerData.getFilter(held(player)));

		// 未登録のピッカーでは、ボタン 1 を押しても設定画面のまま
		ServerPlayer other = player(helper);
		other.getInventory().setItem(0, new ItemStack(ModItems.SHULKER_PICKER));
		PickerMenus.openSettings(other, PickerMenuData.of(other, InteractionHand.MAIN_HAND));
		other.containerMenu.clickMenuButton(other, ShulkerPickerMenu.BUTTON_CONTENTS);
		helper.assertTrue(other.containerMenu instanceof ShulkerPickerMenu, "未登録なのに中身画面が開いた");
		other.closeContainer();
		helper.succeed();
	}

	// ---- 補助 ----

	@SuppressWarnings("removal")
	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.getInventory().setSelectedSlot(0);
		return player;
	}

	private static ItemStack held(ServerPlayer player) {
		return player.getInventory().getItem(0);
	}

	/** プレイヤーインベントリの番号から、メニューのスロット番号を探す。 */
	private static int menuSlot(AbstractContainerMenu menu, ServerPlayer player, int inventoryIndex) {
		for (Slot slot : menu.slots) {
			if (slot.container == player.getInventory() && slot.getContainerSlot() == inventoryIndex) {
				return slot.index;
			}
		}
		throw new IllegalArgumentException("no slot for inventory " + inventoryIndex);
	}

	private static int count(ServerPlayer player, Item item) {
		int n = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i).is(item)) {
				n += player.getInventory().getItem(i).getCount();
			}
		}
		return n;
	}

	private static int countIn(List<ItemStack> stacks, Item item) {
		return stacks.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
	}
}
