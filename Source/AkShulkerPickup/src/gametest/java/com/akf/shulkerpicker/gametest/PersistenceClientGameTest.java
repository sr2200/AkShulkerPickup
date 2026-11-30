package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.bulkbreak.BulkBreakState;
import com.akf.shulkerpicker.client.bulkbreak.ClientBulkBreakState;
import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * ワールドを読み込み直しても、ピッカーごとの設定（登録シュルカーと中身、フィルター、一時停止、入れ替え）が残ること（設計書 4.10）。
 * あわせて、一括破壊のオン／オフは保存せず、切断するとサーバーの状態が消え、入り直すとオフから始まること（4.11.1）。
 */
public class PersistenceClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) {
			return; // shots.bat の時は撮影だけ
		}
		List<String> problems = new ArrayList<>();
		TestWorldSave save;
		ServerPlayer leaving;
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			save = singleplayer.getWorldSave();
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.getInventory().setItem(0, configuredPicker());
				player.getInventory().setItem(1, new ItemStack(ModItems.SHULKER_PICKER));
			});
			context.runOnClient(client -> ClientBulkBreakState.setEnabled(true));
			context.waitTicks(5);
			// サーバーにオンが届いていること。プレイヤーを覚えておき、切断したあとに状態が消えたかを見る
			leaving = singleplayer.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst());
			boolean onBeforeLeave = singleplayer.getServer().computeOnServer(server -> BulkBreakState.get(leaving).enabled());
			if (!onBeforeLeave) {
				problems.add("一括破壊のオンがサーバーに届いていない");
			}
		}
		// ワールドを閉じた（切断した）ら、サーバーのプレイヤーごとの一括破壊の状態は消える（設計書 4.11.1。DISCONNECT で remove）
		if (BulkBreakState.get(leaving).enabled()) {
			problems.add("切断したのに、サーバーに一括破壊の状態が残っている");
		}

		try (TestSingleplayerContext singleplayer = save.open()) {
			context.waitTicks(5);
			problems.addAll(singleplayer.getServer().computeOnServer(server -> {
				List<String> found = new ArrayList<>();
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ItemStack picker = player.getInventory().getItem(0);
				ItemStack stored = PickerData.getStored(picker);
				if (!stored.is(Items.DYED_SHULKER_BOX.red())) {
					found.add("登録シュルカーが残っていない: " + stored);
				} else if (PickerData.getContents(stored).get(3).getCount() != 5) {
					found.add("登録シュルカーの中身が残っていない: " + PickerData.getContents(stored));
				}
				if (!PickerData.getFilter(picker).get(0).is(Items.COBBLESTONE)) {
					found.add("フィルターが残っていない: " + PickerData.getFilter(picker));
				}
				if (!PickerData.isPaused(picker)) {
					found.add("一時停止が残っていない");
				}
				if (PickerData.swapsFull(picker)) {
					found.add("入れ替えのオフが残っていない");
				}
				if (PickerData.isRegistered(player.getInventory().getItem(1))) {
					found.add("未登録のピッカーが登録済みになった");
				}
				if (BulkBreakState.get(player).enabled()) {
					found.add("入り直したのに一括破壊がオンのまま（サーバー）");
				}
				return found;
			}));
			if (context.computeOnClient(client -> ClientBulkBreakState.enabled())) {
				problems.add("入り直したのに一括破壊がオンのまま（クライアント）");
			}
		}
		if (!problems.isEmpty()) {
			throw new AssertionError("ワールドを読み込み直したときに問題があります:\n  " + String.join("\n  ", problems));
		}
	}

	private static ItemStack configuredPicker() {
		ItemStack shulker = new ItemStack(Items.DYED_SHULKER_BOX.red());
		List<ItemStack> contents = new ArrayList<>(PickerData.getContents(shulker));
		contents.set(3, new ItemStack(Items.DIAMOND, 5));
		PickerData.setContents(shulker, contents);
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		PickerData.setStored(picker, shulker);
		PickerData.setFilter(picker, List.of(new ItemStack(Items.COBBLESTONE)));
		PickerData.setPaused(picker, true);
		PickerData.setSwapsFull(picker, false);
		return picker;
	}
}
