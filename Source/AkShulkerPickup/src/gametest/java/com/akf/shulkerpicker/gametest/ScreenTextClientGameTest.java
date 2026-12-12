package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.client.screen.ItemListPanel;
import com.akf.shulkerpicker.client.screen.ItemListScreen;
import com.akf.shulkerpicker.client.screen.PickerContentsScreen;
import com.akf.shulkerpicker.client.screen.ShulkerPickerScreen;
import com.akf.shulkerpicker.client.screen.TagSamples;
import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.logic.PickerFilter;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import com.akf.shulkerpicker.menu.PickerContentsMenu;
import com.akf.shulkerpicker.menu.PickerMenuData;
import com.akf.shulkerpicker.menu.PickerMenus;
import com.akf.shulkerpicker.menu.ShulkerPickerMenu;
import com.akf.shulkerpicker.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.ShulkerBoxBlock;

/**
 * 画面の文字の確認（設計書 10章）。英語と日本語で設定画面と中身画面を開き、
 * ラベルとボタンの文字が決まった幅に収まること、翻訳が抜けていないこと、右上にボタンが無いことを確かめる。
 * アイテム一覧（別画面 / 横に表示 / 検索）も開き、文字が収まることと、選んだアイテムが見本スロットに入ることを確かめる（設計書 4.6.5）。
 * あわせて、目で確かめるためのスクリーンショットを残す（run ディレクトリの screenshots）。
 */
public class ScreenTextClientGameTest implements FabricClientGameTest {
	private static final List<String> LANGUAGES = List.of("en_us", "ja_jp");
	/** ボタンの文字の左右に要る余白（バニラのボタンは両側 2px。少し余裕を見る）。 */
	private static final int BUTTON_PADDING = 8;
	/** タイトル行の高さ。この高さより上の右半分には何も置かない（設計書 4.6）。 */
	private static final int TITLE_ROW_HEIGHT = 18;
	private static final String LONG_NAME = "A very long custom name for my favourite shulker box";

	private final List<String> problems = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) {
			return; // shots.bat の時は撮影だけ
		}
		String originalLanguage = context.computeOnClient(client -> client.options.languageCode);
		boolean originalBeside = ModConfig.itemListBeside();
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			for (String lang : LANGUAGES) {
				setLanguage(context, lang);
				runScenarios(context, singleplayer, lang);
			}
			closeScreen(context, singleplayer);
		} finally {
			ModConfig.setItemListBeside(originalBeside);
			ModConfig.save();
			setLanguage(context, originalLanguage);
		}
		if (!problems.isEmpty()) {
			throw new AssertionError("画面の文字に問題があります:\n  " + String.join("\n  ", problems));
		}
	}

	private void runScenarios(ClientGameTestContext context, TestSingleplayerContext singleplayer, String lang) {
		// 1. 未登録
		openSettings(context, singleplayer, new ItemStack(ModItems.SHULKER_PICKER));
		checkSettings(context, lang + "/settings_empty");
		context.takeScreenshot(lang + "_1_settings_empty");

		// 2. 登録済み（動作中）
		ItemStack registered = pickerWith(shulker(Items.DYED_SHULKER_BOX.lightGray(), null, 12));
		openSettings(context, singleplayer, registered);
		checkSettings(context, lang + "/settings_registered");
		context.takeScreenshot(lang + "_2_settings_registered");

		// 2b. 「入れ替え」ボタンで、ピッカーの no_swap が付いたり外れたりする（設計書 4.5.2、4.6.3）
		pressSwap(context, singleplayer, lang + "/swap_off", false);
		checkSwapButton(context, lang + "/swap_off_button", false);
		pressSwap(context, singleplayer, lang + "/swap_on", true);

		// 2c. 「除外」ボタンで、ピッカーの filter_exclude が付き、見出しが変わる（設計書 4.5.1、4.6.3）
		pressExclude(context, singleplayer, lang + "/exclude_on", true);
		checkButton(context, lang + "/exclude_on_button", tr("button", "exclude", tr("button", "on")).getString());
		context.takeScreenshot(lang + "_2c_settings_exclude");
		pressExclude(context, singleplayer, lang + "/exclude_off", false);

		// 2d. 「中身に合わせる」ボタンで、ピッカーの match_contents が付いたり外れたりする（設計書 4.5.1、4.6.3）
		pressMatchContents(context, singleplayer, lang + "/match_contents_on", true);
		checkButton(context, lang + "/match_contents_on_button", tr("button", "match_contents", tr("button", "on")).getString());
		context.takeScreenshot(lang + "_2d_settings_match_contents");
		pressMatchContents(context, singleplayer, lang + "/match_contents_off", false);

		// 3. 一時停止中、フィルターあり
		ItemStack paused = pickerWith(shulker(Items.DYED_SHULKER_BOX.lightGray(), null, 27));
		PickerData.setPaused(paused, true);
		PickerData.setSwapsFull(paused, false);
		PickerData.setFilter(paused, List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.DIRT), new ItemStack(Items.OAK_LOG)));
		openSettings(context, singleplayer, paused);
		checkSettings(context, lang + "/settings_paused");
		checkSwapButton(context, lang + "/settings_paused", false);
		context.takeScreenshot(lang + "_3_settings_paused");

		// 4. 長い名前（「…」で切られること）
		ItemStack longName = pickerWith(shulker(Items.DYED_SHULKER_BOX.purple(), LONG_NAME, 3));
		openSettings(context, singleplayer, longName);
		checkSettings(context, lang + "/settings_long_name");
		context.takeScreenshot(lang + "_4_settings_long_name");

		// 5. 中身画面
		openContents(context, singleplayer, pickerWith(shulker(Items.DYED_SHULKER_BOX.lightGray(), null, 12)));
		checkContents(context, lang + "/contents");
		context.takeScreenshot(lang + "_5_contents");

		// 6. 中身画面（長い名前）
		openContents(context, singleplayer, pickerWith(shulker(Items.DYED_SHULKER_BOX.purple(), LONG_NAME, 3)));
		checkContents(context, lang + "/contents_long_name");
		context.takeScreenshot(lang + "_6_contents_long_name");

		// 7. アイテム一覧（別画面）。見本スロット 0 をクリックした状態から開く
		ItemStack withFilter = pickerWith(shulker(Items.DYED_SHULKER_BOX.lightGray(), null, 3));
		PickerData.setFilter(withFilter, List.of(ItemStack.EMPTY, new ItemStack(Items.COBBLESTONE)));
		openSettings(context, singleplayer, withFilter);
		ModConfig.setItemListBeside(false);
		context.runOnClient(client -> ((ShulkerPickerScreen) client.gui.screen()).openItemList(0));
		context.waitForScreen(ItemListScreen.class);
		context.waitTicks(2);
		checkItemList(context, lang + "/item_list", false);
		context.takeScreenshot(lang + "_7_item_list");

		// 8. 検索して選ぶと、見本スロット 0 に入って設定画面に戻る
		search(context, "diamond_sword");
		checkItemList(context, lang + "/item_list_search", false);
		context.takeScreenshot(lang + "_8_item_list_search");
		pickFirst(context, false);
		context.waitForScreen(ShulkerPickerScreen.class);
		context.waitTicks(3);
		checkSample(context, lang + "/item_list_pick", 0, Items.DIAMOND_SWORD);

		// 9. 見つからないとき
		context.runOnClient(client -> ((ShulkerPickerScreen) client.gui.screen()).openItemList(2));
		context.waitForScreen(ItemListScreen.class);
		search(context, "zzzz_no_such_item");
		checkItemList(context, lang + "/item_list_empty", false);
		context.takeScreenshot(lang + "_9_item_list_empty");

		// 9b. 日本語入力：ひらがなと半角カナでも、カタカナの名前が見つかる（設計書 4.6.5）
		if (lang.equals("ja_jp")) {
			search(context, "だいやもんど");
			checkShows(context, lang + "/item_list_hiragana", Items.DIAMOND_SWORD);
			context.takeScreenshot(lang + "_9b_item_list_hiragana");
			search(context, "ﾀﾞｲﾔﾓﾝﾄﾞ");
			checkShows(context, lang + "/item_list_halfwidth_kana", Items.DIAMOND_SWORD);
			search(context, "ＤＩＡＭＯＮＤ_ＳＷＯＲＤ");
			checkShows(context, lang + "/item_list_fullwidth_id", Items.DIAMOND_SWORD);
		}

		// 10. ボタンで「横に表示」に切り替える。選んでも開いたまま、入れる先が次の空きに進む
		context.runOnClient(client -> ((ItemListScreen) client.gui.screen()).switchLayout());
		context.waitForScreen(ShulkerPickerScreen.class);
		context.waitTicks(2);
		if (!ModConfig.itemListBeside()) {
			problems.add(lang + "/item_list_beside: 切り替えても設定 itemListBeside が true にならない");
		}
		checkItemList(context, lang + "/item_list_beside", true);
		search(context, "minecraft:stone");
		pickFirst(context, true);
		context.waitTicks(3);
		checkSample(context, lang + "/item_list_beside_pick", 2, Items.STONE);
		checkTarget(context, lang + "/item_list_beside_target", 3);
		context.takeScreenshot(lang + "_10_item_list_beside");

		// 10b. 「#」で始めるとタグが出て、選ぶとタグの見本が入る（設計書 4.6.2、4.6.5、決定 #70）
		search(context, "#");
		checkTagsShown(context, lang + "/item_list_tags");
		search(context, "#minecraft:logs");
		checkTagsShown(context, lang + "/item_list_tag_logs");
		pickFirst(context, true);
		context.waitTicks(3);
		checkTagSample(context, lang + "/item_list_tag_pick", 3, ItemTags.LOGS);
		// 見本スロットのツールチップ：タグの見本はタグの ID、空のスロットは「アイテム一覧を開く」（設計書 4.6.2、4.6.5）
		checkFilterTooltip(context, lang + "/filter_tooltip_tag", 3, TagSamples.tooltip(ItemTags.LOGS).get(0).getString());
		checkFilterTooltip(context, lang + "/filter_tooltip_empty", 4, tr("button", "open_item_list").getString());
		context.takeScreenshot(lang + "_10b_item_list_tag");
		ModConfig.setItemListBeside(false);
	}

	// ---- 準備 ----

	private static void setLanguage(ClientGameTestContext context, String code) {
		AtomicReference<CompletableFuture<Void>> reload = new AtomicReference<>();
		context.runOnClient(client -> {
			if (code.equals(client.getLanguageManager().getSelected())) {
				reload.set(CompletableFuture.completedFuture(null));
				return;
			}
			client.options.languageCode = code;
			client.getLanguageManager().setSelected(code);
			reload.set(client.reloadResourcePacks());
		});
		context.waitFor(client -> reload.get().isDone() && client.gui.overlay() == null, 60 * 20);
	}

	private static ItemStack shulker(Item item, String customName, int filledSlots) {
		ItemStack shulker = new ItemStack(item);
		if (customName != null) {
			shulker.set(DataComponents.CUSTOM_NAME, Component.literal(customName));
		}
		List<ItemStack> contents = new ArrayList<>();
		for (int i = 0; i < PickerData.SHULKER_SIZE; i++) {
			contents.add(i < filledSlots ? new ItemStack(Items.COBBLESTONE, 64) : ItemStack.EMPTY);
		}
		PickerData.setContents(shulker, contents);
		return shulker;
	}

	private static ItemStack pickerWith(ItemStack shulker) {
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		PickerData.setStored(picker, shulker);
		return picker;
	}

	private static void openSettings(ClientGameTestContext context, TestSingleplayerContext singleplayer, ItemStack picker) {
		// 前の画面が開いたままだと、waitForScreen が古い画面ですぐ戻り、そのあと閉じて screen() が null になる。先に閉じきるのを待つ
		closeScreen(context, singleplayer);
		singleplayer.getServer().runOnServer(server -> PickerMenus.openSettings(givePicker(server, picker), data()));
		context.waitForScreen(ShulkerPickerScreen.class);
		// スロットの同期とボタンの更新（containerTick）を待つ
		context.waitTicks(3);
	}

	private static void openContents(ClientGameTestContext context, TestSingleplayerContext singleplayer, ItemStack picker) {
		// 前の画面が開いたままだと、waitForScreen が古い画面ですぐ戻り、そのあと閉じて screen() が null になる。先に閉じきるのを待つ
		closeScreen(context, singleplayer);
		singleplayer.getServer().runOnServer(server -> PickerMenus.openContents(givePicker(server, picker), data()));
		context.waitForScreen(PickerContentsScreen.class);
		context.waitTicks(3);
	}

	private static void closeScreen(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runOnServer(server -> player(server).closeContainer());
		context.waitForScreen(null);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static ServerPlayer givePicker(MinecraftServer server, ItemStack picker) {
		ServerPlayer player = player(server);
		player.closeContainer();
		player.getInventory().setItem(0, picker.copy());
		player.getInventory().setSelectedSlot(0);
		return player;
	}

	private static PickerMenuData data() {
		return new PickerMenuData(InteractionHand.MAIN_HAND, 0);
	}

	// ---- 確認 ----

	private void checkSettings(ClientGameTestContext context, String where) {
		problems.addAll(context.computeOnClient(client -> {
			List<String> found = new ArrayList<>();
			if (!(client.gui.screen() instanceof ShulkerPickerScreen screen)) {
				found.add(where + ": 設定画面が開いていない");
				return found;
			}
			Font font = client.font;
			Consumer<String> add = found::add;
			int labelWidth = ShulkerPickerScreen.LABEL_WIDTH;
			int statusWidth = ShulkerPickerScreen.STATUS_WIDTH;

			fits(font, add, where, "タイトル", screen.getTitle(), labelWidth);
			fits(font, add, where, "インベントリ", Component.translatable("container.inventory"), labelWidth);
			fits(font, add, where, "フィルターの説明", tr("container", "filter_hint"), labelWidth);
			fits(font, add, where, "除外フィルターの説明", tr("container", "filter_exclude_hint"), labelWidth);
			fits(font, add, where, "中身に合わせるフィルターの説明", tr("container", "filter_contents_hint"), labelWidth);
			fits(font, add, where, "中身に合わせる除外フィルターの説明", tr("container", "filter_contents_exclude_hint"), labelWidth);
			fits(font, add, where, "未登録", tr("container", "not_registered"), statusWidth);
			fits(font, add, where, "登録の案内", tr("container", "register_hint"), statusWidth);
			fits(font, add, where, "使用中スロット数", tr("container", "slots_used", 27, 27), statusWidth);
			// バニラのシュルカーの名前は切らずに出せること
			for (ItemStack box : vanillaShulkers()) {
				fits(font, add, where, "シュルカーの名前", box.getHoverName(), statusWidth);
			}
			// ON と OFF の両方の文字がボタンに収まること
			for (String state : List.of("on", "off")) {
				fits(font, add, where, "オン／オフボタン", tr("button", "toggle", tr("button", state)),
						ShulkerPickerScreen.TOGGLE_BUTTON_WIDTH - BUTTON_PADDING);
				fits(font, add, where, "入れ替えボタン", tr("button", "swap", tr("button", state)),
						ShulkerPickerScreen.SWAP_BUTTON_WIDTH - BUTTON_PADDING);
				fits(font, add, where, "除外ボタン", tr("button", "exclude", tr("button", state)),
						ShulkerPickerScreen.EXCLUDE_BUTTON_WIDTH - BUTTON_PADDING);
				fits(font, add, where, "中身に合わせるボタン", tr("button", "match_contents", tr("button", state)),
						ShulkerPickerScreen.MATCH_CONTENTS_BUTTON_WIDTH - BUTTON_PADDING);
				fits(font, add, where, "補充ボタン", tr("button", "refill", tr("button", state)),
						ShulkerPickerScreen.REFILL_BUTTON_WIDTH - BUTTON_PADDING);
			}
			fits(font, add, where, "入れ替えボタンの説明", tr("button", "swap.tooltip"), Integer.MAX_VALUE);
			fits(font, add, where, "除外ボタンの説明", tr("button", "exclude.tooltip"), Integer.MAX_VALUE);
			fits(font, add, where, "中身に合わせるボタンの説明", tr("button", "match_contents.tooltip"), Integer.MAX_VALUE);
			fits(font, add, where, "補充ボタンの説明", tr("button", "refill.tooltip"), Integer.MAX_VALUE);
			checkWidgets(client, screen, ShulkerPickerMenu.IMAGE_WIDTH, ShulkerPickerMenu.IMAGE_HEIGHT, add, where);
			return found;
		}));
	}

	/** 「満杯で入れ替え」ボタンを押し、サーバー側のピッカーが expected になったことを確かめる。 */
	private void pressSwap(ClientGameTestContext context, TestSingleplayerContext singleplayer, String where, boolean expected) {
		context.runOnClient(client -> client.gameMode.handleInventoryButtonClick(
				((ShulkerPickerScreen) client.gui.screen()).getMenu().containerId, ShulkerPickerMenu.BUTTON_SWAP));
		context.waitTicks(3);
		boolean actual = singleplayer.getServer().computeOnServer(server -> PickerData.swapsFull(player(server).getInventory().getItem(0)));
		if (actual != expected) {
			problems.add(where + ": ボタンを押しても入れ替えが " + (expected ? "ON" : "OFF") + " にならない");
		}
	}

	/** 「除外」ボタンを押し、サーバー側のピッカーが expected になったことを確かめる。 */
	private void pressExclude(ClientGameTestContext context, TestSingleplayerContext singleplayer, String where, boolean expected) {
		context.runOnClient(client -> client.gameMode.handleInventoryButtonClick(
				((ShulkerPickerScreen) client.gui.screen()).getMenu().containerId, ShulkerPickerMenu.BUTTON_EXCLUDE));
		context.waitTicks(3);
		boolean actual = singleplayer.getServer().computeOnServer(server -> PickerData.excludesFilter(player(server).getInventory().getItem(0)));
		if (actual != expected) {
			problems.add(where + ": ボタンを押しても除外が " + (expected ? "ON" : "OFF") + " にならない");
		}
	}

	/** 「中身に合わせる」ボタンを押し、サーバー側のピッカーが expected になったことを確かめる。 */
	private void pressMatchContents(ClientGameTestContext context, TestSingleplayerContext singleplayer, String where, boolean expected) {
		context.runOnClient(client -> client.gameMode.handleInventoryButtonClick(
				((ShulkerPickerScreen) client.gui.screen()).getMenu().containerId, ShulkerPickerMenu.BUTTON_MATCH_CONTENTS));
		context.waitTicks(3);
		boolean actual = singleplayer.getServer().computeOnServer(server -> PickerData.matchesContents(player(server).getInventory().getItem(0)));
		if (actual != expected) {
			problems.add(where + ": ボタンを押しても中身に合わせるが " + (expected ? "ON" : "OFF") + " にならない");
		}
	}

	/** 一覧にタグだけが1つ以上出ていること。 */
	private void checkTagsShown(ClientGameTestContext context, String where) {
		String problem = context.computeOnClient(client -> {
			ItemListPanel panel = panel(client.gui.screen());
			if (panel == null || panel.shownCount() == 0) {
				return "タグが1つも出ない";
			}
			for (int i = 0; i < panel.shownCount(); i++) {
				if (PickerFilter.tagOf(panel.shownItem(i)) == null) {
					return "タグでないものが出ている: " + panel.shownItem(i);
				}
			}
			return null;
		});
		if (problem != null) {
			problems.add(where + ": " + problem);
		}
	}

	private void checkTagSample(ClientGameTestContext context, String where, int index, TagKey<Item> expected) {
		String problem = context.computeOnClient(client -> {
			if (!(client.gui.screen() instanceof ShulkerPickerScreen screen)) {
				return "設定画面が開いていない";
			}
			ItemStack sample = screen.getMenu().samples().get(index);
			return expected.equals(PickerFilter.tagOf(sample)) ? null : "見本スロット " + index + " が " + expected + " ではない（" + sample + "）";
		});
		if (problem != null) {
			problems.add(where + ": " + problem);
		}
	}

	/** 見本スロット index のツールチップの1行目が expected であること。 */
	private void checkFilterTooltip(ClientGameTestContext context, String where, int index, String expected) {
		String problem = context.computeOnClient(client -> {
			if (!(client.gui.screen() instanceof ShulkerPickerScreen screen)) {
				return "設定画面が開いていない";
			}
			Tooltip tooltip = screen.filterTooltip(index);
			if (tooltip == null) {
				return "見本スロット " + index + " にツールチップが無い";
			}
			List<FormattedCharSequence> lines = tooltip.toCharSequence(client);
			StringBuilder first = new StringBuilder();
			if (!lines.isEmpty()) {
				lines.get(0).accept((i, style, codePoint) -> {
					first.appendCodePoint(codePoint);
					return true;
				});
			}
			return first.toString().equals(expected) ? null
					: "見本スロット " + index + " のツールチップが「" + expected + "」ではない（「" + first + "」）";
		});
		if (problem != null) {
			problems.add(where + ": " + problem);
		}
	}

	private void checkSwapButton(ClientGameTestContext context, String where, boolean on) {
		checkButton(context, where, tr("button", "swap", tr("button", on ? "on" : "off")).getString());
	}

	private void checkButton(ClientGameTestContext context, String where, String expected) {
		boolean shown = context.computeOnClient(client -> client.gui.screen().children().stream()
				.anyMatch(child -> child instanceof AbstractWidget w && w.getMessage().getString().equals(expected)));
		if (!shown) {
			problems.add(where + ": ボタン「" + expected + "」が出ていない");
		}
	}

	private void checkContents(ClientGameTestContext context, String where) {
		problems.addAll(context.computeOnClient(client -> {
			List<String> found = new ArrayList<>();
			if (!(client.gui.screen() instanceof PickerContentsScreen screen)) {
				found.add(where + ": 中身画面が開いていない");
				return found;
			}
			Font font = client.font;
			Consumer<String> add = found::add;
			fits(font, add, where, "インベントリ", Component.translatable("container.inventory"), PickerContentsScreen.LABEL_WIDTH);
			for (ItemStack box : vanillaShulkers()) {
				fits(font, add, where, "タイトル（シュルカーの名前）", box.getHoverName(), PickerContentsScreen.TITLE_WIDTH);
			}
			checkWidgets(client, screen, PickerContentsMenu.IMAGE_WIDTH, PickerContentsMenu.IMAGE_HEIGHT, add, where);
			return found;
		}));
	}

	// ---- アイテム一覧 ----

	private static ItemListPanel panel(Screen screen) {
		if (screen instanceof ItemListScreen list) {
			return list.panel();
		}
		return screen instanceof ShulkerPickerScreen settings ? settings.besidePanel() : null;
	}

	private static void search(ClientGameTestContext context, String text) {
		context.runOnClient(client -> panel(client.gui.screen()).searchBox().setValue(text));
		context.waitTicks(1);
	}

	/** 一覧の最初のアイテムを選ぶ（ホストの pick を呼ぶのはパネルのクリックと同じ）。 */
	private void pickFirst(ClientGameTestContext context, boolean beside) {
		context.runOnClient(client -> {
			Screen screen = client.gui.screen();
			ItemListPanel panel = panel(screen);
			if (panel == null || panel.shownCount() == 0) {
				problems.add("選ぶアイテムが一覧に無い");
				return;
			}
			int x = (beside ? (screen.width - ShulkerPickerScreen.BESIDE_TOTAL_WIDTH) / 2 : (screen.width - ItemListPanel.WIDTH) / 2)
					+ ItemListPanel.GRID_X + 8;
			int y = (beside ? (screen.height - ShulkerPickerMenu.IMAGE_HEIGHT) / 2 : (screen.height - ItemListPanel.HEIGHT) / 2)
					+ ItemListPanel.GRID_Y + 8;
			if (!panel.mouseClicked(x, y, 0)) {
				problems.add("一覧の最初のアイテムをクリックできない");
			}
		});
	}

	private void checkShows(ClientGameTestContext context, String where, Item expected) {
		boolean shown = context.computeOnClient(client -> {
			ItemListPanel panel = panel(client.gui.screen());
			if (panel == null) {
				return false;
			}
			for (int i = 0; i < panel.shownCount(); i++) {
				if (panel.shownItem(i).is(expected)) {
					return true;
				}
			}
			return false;
		});
		if (!shown) {
			problems.add(where + ": 検索しても " + expected + " が出ない");
		}
	}

	private void checkSample(ClientGameTestContext context, String where, int index, Item expected) {
		problems.addAll(context.computeOnClient(client -> {
			List<String> found = new ArrayList<>();
			if (!(client.gui.screen() instanceof ShulkerPickerScreen screen)) {
				found.add(where + ": 設定画面に戻っていない");
				return found;
			}
			ItemStack sample = screen.getMenu().samples().get(index);
			if (!sample.is(expected)) {
				found.add(where + ": 見本スロット " + index + " が " + expected + " ではない（" + sample + "）");
			}
			return found;
		}));
	}

	private void checkTarget(ClientGameTestContext context, String where, int expected) {
		int target = context.computeOnClient(client -> ((ShulkerPickerScreen) client.gui.screen()).targetSlot());
		if (target != expected) {
			problems.add(where + ": 入れる先が " + expected + " に進んでいない（" + target + "）");
		}
	}

	private void checkItemList(ClientGameTestContext context, String where, boolean beside) {
		problems.addAll(context.computeOnClient(client -> {
			List<String> found = new ArrayList<>();
			Screen screen = client.gui.screen();
			ItemListPanel panel = panel(screen);
			if (panel == null || (beside != (screen instanceof ShulkerPickerScreen))) {
				found.add(where + ": アイテム一覧が" + (beside ? "横に" : "別画面で") + "開いていない");
				return found;
			}
			Font font = client.font;
			Consumer<String> add = found::add;
			fits(font, add, where, "一覧のタイトル", tr("container", "item_list"), ItemListPanel.TITLE_WIDTH);
			fits(font, add, where, "ページ", tr("container", "page", 999, 999), ItemListPanel.PAGE_WIDTH);
			fits(font, add, where, "見つからない", tr("container", "no_items"), ItemListPanel.GRID_TEXT_WIDTH);
			fits(font, add, where, "検索欄の案内", tr("container", "search_hint"), ItemListPanel.SEARCH_WIDTH - 8);
			for (String key : List.of("back", "close", "layout_beside", "layout_separate", "scroll_up", "scroll_down")) {
				Component text = tr("button", key);
				int width = switch (key) {
					case "back", "close" -> ItemListPanel.BACK_WIDTH;
					case "scroll_up", "scroll_down" -> ItemListPanel.SCROLL_BUTTON_WIDTH;
					default -> ItemListPanel.LAYOUT_BUTTON_WIDTH;
				};
				fits(font, add, where, "一覧のボタン", text, width - BUTTON_PADDING);
			}
			if (!panel.searchBox().isFocused()) {
				add.accept(where + ": 検索欄に入力できる状態になっていない");
			}

			int panelLeft = beside ? (screen.width - ShulkerPickerScreen.BESIDE_TOTAL_WIDTH) / 2 : (screen.width - ItemListPanel.WIDTH) / 2;
			int panelTop = beside ? (screen.height - ShulkerPickerMenu.IMAGE_HEIGHT) / 2 : (screen.height - ItemListPanel.HEIGHT) / 2;
			for (GuiEventListener child : screen.children()) {
				if (!(child instanceof AbstractWidget w) || child instanceof SlotGroup || !panel.contains(w.getX(), w.getY())) {
					continue;
				}
				String name = "一覧の「" + w.getMessage().getString() + "」";
				if (w.getX() < panelLeft || w.getY() < panelTop || w.getX() + w.getWidth() > panelLeft + ItemListPanel.WIDTH
						|| w.getY() + w.getHeight() > panelTop + ItemListPanel.HEIGHT) {
					add.accept(where + ": " + name + " が一覧からはみ出している");
				}
				if (w.getY() < panelTop + TITLE_ROW_HEIGHT && w.getX() + w.getWidth() > panelLeft + ItemListPanel.WIDTH / 2) {
					add.accept(where + ": " + name + " が右上にある（他の Mod のボタンと重なりやすい）");
				}
			}
			if (beside) {
				int settingsLeft = panelLeft + ItemListPanel.WIDTH + ShulkerPickerScreen.BESIDE_GAP;
				if (((ShulkerPickerScreen) screen).getMenu().slots.isEmpty() || settingsLeft + ShulkerPickerMenu.IMAGE_WIDTH > screen.width) {
					add.accept(where + ": 設定画面が画面からはみ出している");
				}
				// 26.4 ではスロットはウィジェット。設定画面を右へずらした後も、スロットが設定画面の上にあること
				for (GuiEventListener child : screen.children()) {
					if (!(child instanceof SlotGroup group)) {
						continue;
					}
					for (SlotWidget w : group.children()) {
						Slot slot = w.slot();
						int x = settingsLeft + slot.x - 1;
						int y = panelTop + slot.y - 1;
						if (w.getX() != x || w.getY() != y) {
							add.accept(where + ": スロット " + slot.index + " の位置がずれている（" + w.getX() + "," + w.getY() + " → " + x + "," + y + "）");
						}
					}
				}
			}
			return found;
		}));
	}

	/** ボタンの文字が収まること、画面の中にあること、右上に無いこと、スロットと重ならないこと。 */
	private static void checkWidgets(Minecraft client, AbstractContainerScreen<?> screen, int imageWidth, int imageHeight,
			Consumer<String> add, String where) {
		int left = (screen.width - imageWidth) / 2;
		int top = (screen.height - imageHeight) / 2;
		// 26.4 からスロットのまとまり（SlotGroup）もウィジェットとして入るので、ボタンだけを見る
		List<AbstractWidget> widgets = screen.children().stream()
				.filter(child -> child instanceof AbstractWidget && !(child instanceof SlotGroup)).map(AbstractWidget.class::cast).toList();
		if (widgets.isEmpty()) {
			add.accept(where + ": ボタンが無い");
		}
		for (AbstractWidget w : widgets) {
			String name = "ボタン「" + w.getMessage().getString() + "」";
			fits(client.font, add, where, "ボタン", w.getMessage(), w.getWidth() - BUTTON_PADDING);
			if (w.getX() < left || w.getY() < top || w.getX() + w.getWidth() > left + imageWidth || w.getY() + w.getHeight() > top + imageHeight) {
				add.accept(where + ": " + name + " が画面からはみ出している");
			}
			if (w.getY() < top + TITLE_ROW_HEIGHT && w.getX() + w.getWidth() > left + imageWidth / 2) {
				add.accept(where + ": " + name + " が右上にある（他の Mod のボタンと重なりやすい）");
			}
			for (Slot slot : screen.getMenu().slots) {
				int sx = left + slot.x - 1;
				int sy = top + slot.y - 1;
				if (w.getX() < sx + 18 && sx < w.getX() + w.getWidth() && w.getY() < sy + 18 && sy < w.getY() + w.getHeight()) {
					add.accept(where + ": " + name + " がスロット " + slot.index + " と重なっている");
					break;
				}
			}
		}
	}

	private static void fits(Font font, Consumer<String> add, String where, String what, Component text, int maxWidth) {
		String s = text.getString();
		if (s.contains(AkShulkerPicker.MOD_ID + ".")) {
			add.accept(where + ": " + what + " の翻訳が無い（" + s + "）");
			return;
		}
		int width = font.width(text);
		if (width > maxWidth) {
			add.accept(where + ": " + what + "「" + s + "」が幅 " + maxWidth + " に収まらない（" + width + "）");
		}
	}

	private static List<ItemStack> vanillaShulkers() {
		return BuiltInRegistries.ITEM.stream()
				.filter(item -> item instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock)
				.map(ItemStack::new)
				.toList();
	}

	private static Component tr(String kind, String name, Object... args) {
		return Component.translatable(kind + "." + AkShulkerPicker.MOD_ID + "." + name, args);
	}
}
