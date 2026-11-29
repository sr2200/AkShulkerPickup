package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.client.model.PickerFullProperty;
import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 満杯のアイコンとバー（設計書 4.1.2）。ホットバーに状態ごとのピッカーを並べ、
 * クライアントに届いた ItemStack で条件 ak_shulker_picker:full とバーの値を確かめ、スクリーンショットを残す。
 */
public class IconClientGameTest implements FabricClientGameTest {
	/** ホットバーに並べる状態。expectFull：アイコンの条件、expectBar：バーを出すか、expectWidth：バーの幅。 */
	private record Case(String name, ItemStack picker, boolean expectFull, boolean expectBar, int expectWidth) {
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) {
			return; // shots.bat の時は撮影だけ
		}
		List<Case> cases = List.of(
				new Case("未登録", new ItemStack(ModItems.SHULKER_PICKER), false, false, 0),
				new Case("空のシュルカー", pickerWith(Items.COBBLESTONE, 0, 64), false, false, 0),
				new Case("半分", pickerWith(Items.COBBLESTONE, 13, 64), false, true, 1 + 13 * 12 / 27),
				new Case("全スロット使用・1個足りない", almostFull(), false, true, 12),
				new Case("満杯", pickerWith(Items.COBBLESTONE, 27, 64), true, true, Item.MAX_BAR_WIDTH),
				new Case("満杯・一時停止", paused(pickerWith(Items.COBBLESTONE, 27, 64)), true, true, Item.MAX_BAR_WIDTH),
				new Case("満杯（エンダーパール16個）", pickerWith(Items.ENDER_PEARL, 27, 16), true, true, Item.MAX_BAR_WIDTH));

		List<String> problems = new ArrayList<>();
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				for (int i = 0; i < cases.size(); i++) {
					player.getInventory().setItem(i, cases.get(i).picker().copy());
				}
				player.getInventory().setSelectedSlot(8);
			});
			context.waitTicks(5);

			problems.addAll(context.computeOnClient(client -> {
				List<String> found = new ArrayList<>();
				PickerFullProperty full = new PickerFullProperty();
				for (int i = 0; i < cases.size(); i++) {
					Case c = cases.get(i);
					ItemStack stack = client.player.getInventory().getItem(i);
					if (full.get(stack, client.level, client.player, 0, ItemDisplayContext.GUI) != c.expectFull()) {
						found.add(c.name() + ": 満杯の条件が " + !c.expectFull() + " になっている");
					}
					if (stack.isBarVisible() != c.expectBar()) {
						found.add(c.name() + ": バーの表示が " + stack.isBarVisible() + " になっている");
					}
					if (c.expectBar() && stack.getBarWidth() != c.expectWidth()) {
						found.add(c.name() + ": バーの幅が " + stack.getBarWidth() + "（期待 " + c.expectWidth() + "）");
					}
				}
				return found;
			}));
			context.takeScreenshot("icons_hotbar");
		}
		if (!problems.isEmpty()) {
			throw new AssertionError("アイコンとバーに問題があります:\n  " + String.join("\n  ", problems));
		}
	}

	private static ItemStack pickerWith(Item item, int filledSlots, int count) {
		ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
		List<ItemStack> contents = new ArrayList<>();
		for (int i = 0; i < PickerData.SHULKER_SIZE; i++) {
			contents.add(i < filledSlots ? new ItemStack(item, count) : ItemStack.EMPTY);
		}
		PickerData.setContents(shulker, contents);
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		PickerData.setStored(picker, shulker);
		return picker;
	}

	private static ItemStack almostFull() {
		ItemStack picker = pickerWith(Items.COBBLESTONE, 27, 64);
		ItemStack shulker = PickerData.getStored(picker);
		List<ItemStack> contents = PickerData.getContents(shulker);
		contents.set(26, new ItemStack(Items.COBBLESTONE, 63));
		PickerData.setContents(shulker, contents);
		PickerData.setStored(picker, shulker);
		return picker;
	}

	private static ItemStack paused(ItemStack picker) {
		PickerData.setPaused(picker, true);
		return picker;
	}
}
