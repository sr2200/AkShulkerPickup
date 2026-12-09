package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.logic.PickerRegistration;
import com.akf.shulkerpicker.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;

/**
 * 未登録のピッカーだけをシュルカーとバンドルに入れられること（設計書 5.3、決定 #42）。
 * Mixin（ShulkerBoxSlotMixin、BundleContentsMixin）が効いているかは、ゲームを起動しないと確かめられないので、ここで調べる。
 */
public class ContainmentClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) {
			return; // shots.bat の時は撮影だけ
		}
		List<String> problems = new ArrayList<>();
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			problems.addAll(singleplayer.getServer().computeOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				return check(player);
			}));
		}
		if (!problems.isEmpty()) {
			throw new AssertionError("シュルカーとバンドルへの出し入れに問題があります:\n  " + String.join("\n  ", problems));
		}
	}

	private static List<String> check(ServerPlayer player) {
		List<String> found = new ArrayList<>();
		ItemStack unregistered = new ItemStack(ModItems.SHULKER_PICKER);
		ItemStack registered = registeredPicker();

		// シュルカーのスロット（ShulkerBoxSlotMixin）
		Slot shulkerSlot = new ShulkerBoxSlot(new SimpleContainer(PickerData.SHULKER_SIZE), 0, 0, 0);
		expect(found, "シュルカーのスロットに未登録のピッカー", shulkerSlot.mayPlace(unregistered), true);
		expect(found, "シュルカーのスロットに登録済みのピッカー", shulkerSlot.mayPlace(registered), false);
		expect(found, "シュルカーのスロットにダイヤ（バニラのまま）", shulkerSlot.mayPlace(new ItemStack(Items.DIAMOND)), true);
		expect(found, "シュルカーのスロットにシュルカー（バニラのまま）", shulkerSlot.mayPlace(new ItemStack(Items.SHULKER_BOX)), false);

		// バンドル（BundleContentsMixin）
		expect(found, "バンドルの判定で未登録のピッカー", BundleContents.canItemBeInBundle(unregistered), true);
		expect(found, "バンドルの判定で登録済みのピッカー", BundleContents.canItemBeInBundle(registered), false);
		expect(found, "バンドルに未登録のピッカーを入れた数", new BundleContents.Mutable().tryInsert(unregistered.copy()), 1);
		expect(found, "バンドルに登録済みのピッカーを入れた数", new BundleContents.Mutable().tryInsert(registered.copy()), 0);

		// 登録の可否（PickerRegistration.checkShulker）
		ItemStack withUnregistered = shulkerWith(unregistered.copy());
		expect(found, "未登録のピッカー入りのシュルカーの登録", PickerRegistration.checkShulker(withUnregistered), Optional.empty());
		ItemStack withRegistered = shulkerWith(registered.copy());
		expect(found, "登録済みのピッカー入りのシュルカーの登録", PickerRegistration.checkShulker(withRegistered),
				Optional.of(PickerRegistration.Reject.CONTAINS_PICKER));
		ItemStack bundle = new ItemStack(Items.BUNDLE);
		bundle.set(DataComponents.BUNDLE_CONTENTS,
				new BundleContents(List.of(ItemStackTemplate.fromNonEmptyStack(registered, 1))));
		expect(found, "バンドルの中に登録済みのピッカーがあるシュルカーの登録", PickerRegistration.checkShulker(shulkerWith(bundle)),
				Optional.of(PickerRegistration.Reject.CONTAINS_PICKER));

		// B2：シュルカーのスロットの未登録のピッカーは、その場で登録済みにしない
		ItemStack pickerInShulker = unregistered.copy();
		shulkerSlot.set(pickerInShulker);
		ItemStack carried = new ItemStack(Items.SHULKER_BOX);
		boolean handled = pickerInShulker.getItem().overrideOtherStackedOnMe(pickerInShulker, carried, shulkerSlot,
				ClickAction.SECONDARY, player, SlotAccess.of(() -> carried, s -> { }));
		expect(found, "シュルカーのスロットでの B2 の処理", handled, false);
		expect(found, "シュルカーのスロットでの B2 のあとの登録", PickerData.isRegistered(pickerInShulker), false);
		expect(found, "シュルカーのスロットでの B2 のあとのカーソル", carried.getCount(), 1);

		// B2：普通のスロットではこれまでどおり登録する
		ItemStack pickerInChest = unregistered.copy();
		Slot chestSlot = new Slot(new SimpleContainer(27), 0, 0, 0, Slot.Section.CONTAINER);
		chestSlot.set(pickerInChest);
		ItemStack carried2 = new ItemStack(Items.SHULKER_BOX);
		pickerInChest.getItem().overrideOtherStackedOnMe(pickerInChest, carried2, chestSlot,
				ClickAction.SECONDARY, player, SlotAccess.of(() -> carried2, s -> { }));
		expect(found, "普通のスロットでの B2 のあとの登録", PickerData.isRegistered(pickerInChest), true);
		expect(found, "普通のスロットでの B2 のあとのカーソル", carried2.getCount(), 0);
		return found;
	}

	private static ItemStack registeredPicker() {
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		PickerData.setStored(picker, new ItemStack(Items.SHULKER_BOX));
		return picker;
	}

	private static ItemStack shulkerWith(ItemStack stack) {
		ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
		List<ItemStack> contents = new ArrayList<>(PickerData.getContents(shulker));
		contents.set(0, stack);
		PickerData.setContents(shulker, contents);
		return shulker;
	}

	private static void expect(List<String> found, String name, Object actual, Object expected) {
		if (!expected.equals(actual)) {
			found.add(name + ": " + actual + "（期待 " + expected + "）");
		}
	}
}
