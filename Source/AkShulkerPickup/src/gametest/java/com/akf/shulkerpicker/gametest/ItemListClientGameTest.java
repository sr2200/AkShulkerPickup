package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.client.screen.ItemListPanel;
import com.akf.shulkerpicker.client.screen.ItemListScreen;
import com.akf.shulkerpicker.client.screen.ShulkerPickerScreen;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.menu.PickerMenuData;
import com.akf.shulkerpicker.menu.PickerMenus;
import com.akf.shulkerpicker.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * アイテム一覧（設計書 4.6.5）：ホイールと ▲ / ▼ ボタンでのスクロール、狭いウィンドウでは横に表示できず別画面で開くこと。
 */
public class ItemListClientGameTest implements FabricClientGameTest {
	private static final int ROWS = 7;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) {
			return; // shots.bat の時は撮影だけ
		}
		List<String> problems = new ArrayList<>();
		boolean originalBeside = ModConfig.itemListBeside();
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			openSettings(context, singleplayer);

			// スクロール（別画面）
			ModConfig.setItemListBeside(false);
			context.runOnClient(client -> ((ShulkerPickerScreen) client.gui.screen()).openItemList(0));
			context.waitForScreen(ItemListScreen.class);
			context.waitTicks(2);
			problems.addAll(context.computeOnClient(client -> {
				List<String> found = new ArrayList<>();
				ItemListScreen screen = (ItemListScreen) client.gui.screen();
				ItemListPanel panel = screen.panel();
				double x = screen.width / 2.0;
				double y = screen.height / 2.0;
				screen.mouseScrolled(x, y, 0, -1);
				if (panel.scrollRow() != 1) {
					found.add("ホイールを下に1回まわしても1段進まない（" + panel.scrollRow() + "）");
				}
				screen.mouseScrolled(x, y, 0, 1);
				if (panel.scrollRow() != 0) {
					found.add("ホイールを上に1回まわしても戻らない（" + panel.scrollRow() + "）");
				}
				press(screen, "scroll_down");
				if (panel.scrollRow() != ROWS) {
					found.add("▼ ボタンで1ページ（" + ROWS + " 段）進まない（" + panel.scrollRow() + "）");
				}
				press(screen, "scroll_up");
				if (panel.scrollRow() != 0) {
					found.add("▲ ボタンで戻らない（" + panel.scrollRow() + "）");
				}
				screen.mouseScrolled(x, y, 0, 1);
				if (panel.scrollRow() != 0) {
					found.add("いちばん上でさらに上にまわすと動いた（" + panel.scrollRow() + "）");
				}
				return found;
			}));
			context.runOnClient(client -> client.gui.screen().onClose());
			context.waitForScreen(ShulkerPickerScreen.class);

			// 狭いウィンドウでは、横に表示の設定でも別画面で開き、切り替えボタンは押せない。
			// 700×480 なら GUI の大きさの自動は 2 のままで、GUI の幅は 350（横に並べるには足りない）
			context.getInput().resizeWindow(700, 480);
			context.waitTicks(5);
			ModConfig.setItemListBeside(true);
			boolean fits = context.computeOnClient(client -> ShulkerPickerScreen.canFitBeside(client.gui.screen().width));
			if (fits) {
				problems.add("幅 700 のウィンドウ（GUI の幅 350）で横に表示できることになっている");
			}
			context.runOnClient(client -> ((ShulkerPickerScreen) client.gui.screen()).openItemList(0));
			context.waitTicks(3);
			problems.addAll(context.computeOnClient(client -> {
				List<String> found = new ArrayList<>();
				if (!(client.gui.screen() instanceof ItemListScreen screen)) {
					found.add("狭いウィンドウで別画面にならない: " + client.gui.screen());
					return found;
				}
				Button layout = button(screen, "layout_beside");
				if (layout == null || layout.active) {
					found.add("狭いウィンドウで「横に表示」ボタンが押せる");
				}
				return found;
			}));
			context.takeScreenshot("item_list_narrow");
			context.getInput().resizeWindow(854, 480);
			context.waitTicks(5);
		} finally {
			ModConfig.setItemListBeside(originalBeside);
			ModConfig.save();
		}
		if (!problems.isEmpty()) {
			throw new AssertionError("アイテム一覧に問題があります:\n  " + String.join("\n  ", problems));
		}
	}

	private static void openSettings(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
			player.getInventory().setSelectedSlot(0);
			player.getInventory().setItem(0, new ItemStack(ModItems.SHULKER_PICKER));
			PickerMenus.openSettings(player, PickerMenuData.of(player, InteractionHand.MAIN_HAND));
		});
		context.waitForScreen(ShulkerPickerScreen.class);
		context.waitTicks(2);
	}

	private static Button button(Screen screen, String key) {
		String text = Component.translatable("button." + AkShulkerPicker.MOD_ID + "." + key).getString();
		return screen.children().stream()
				.filter(Button.class::isInstance).map(Button.class::cast)
				.filter(b -> b.getMessage().getString().equals(text))
				.findFirst().orElse(null);
	}

	private static void press(Screen screen, String key) {
		AbstractWidget button = button(screen, key);
		if (button instanceof Button b) {
			b.onPress(null);
		} else {
			throw new AssertionError("ボタン " + key + " が無い");
		}
	}
}
