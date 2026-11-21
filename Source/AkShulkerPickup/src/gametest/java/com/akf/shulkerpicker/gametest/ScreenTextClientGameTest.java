package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.client.screen.PickerContentsScreen;
import com.akf.shulkerpicker.client.screen.ShulkerPickerScreen;
import com.akf.shulkerpicker.logic.PickerData;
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
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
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
		String originalLanguage = context.computeOnClient(client -> client.options.languageCode);
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			for (String lang : LANGUAGES) {
				setLanguage(context, lang);
				runScenarios(context, singleplayer, lang);
			}
			closeScreen(context, singleplayer);
		} finally {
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

		// 3. 一時停止中、フィルターあり
		ItemStack paused = pickerWith(shulker(Items.DYED_SHULKER_BOX.lightGray(), null, 27));
		PickerData.setPaused(paused, true);
		PickerData.setFilter(paused, List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.DIRT), new ItemStack(Items.OAK_LOG)));
		openSettings(context, singleplayer, paused);
		checkSettings(context, lang + "/settings_paused");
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
		singleplayer.getServer().runOnServer(server -> PickerMenus.openSettings(givePicker(server, picker), data()));
		context.waitForScreen(ShulkerPickerScreen.class);
		// スロットの同期とボタンの更新（containerTick）を待つ
		context.waitTicks(3);
	}

	private static void openContents(ClientGameTestContext context, TestSingleplayerContext singleplayer, ItemStack picker) {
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
			}
			checkWidgets(client, screen, ShulkerPickerMenu.IMAGE_WIDTH, ShulkerPickerMenu.IMAGE_HEIGHT, add, where);
			return found;
		}));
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

	/** ボタンの文字が収まること、画面の中にあること、右上に無いこと、スロットと重ならないこと。 */
	private static void checkWidgets(Minecraft client, AbstractContainerScreen<?> screen, int imageWidth, int imageHeight,
			Consumer<String> add, String where) {
		int left = (screen.width - imageWidth) / 2;
		int top = (screen.height - imageHeight) / 2;
		List<AbstractWidget> widgets = screen.children().stream()
				.filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).toList();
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
