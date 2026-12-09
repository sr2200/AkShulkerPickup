package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.bulkbreak.BulkBreakMode;
import com.akf.shulkerpicker.bulkbreak.BulkBreakState;
import com.akf.shulkerpicker.bulkbreak.BulkShape;
import com.akf.shulkerpicker.bulkbreak.SneakMode;
import com.akf.shulkerpicker.bulkbreak.ToolKind;
import com.akf.shulkerpicker.bulkbreak.ToolShapes;
import com.akf.shulkerpicker.client.bulkbreak.BulkBreakHud;
import com.akf.shulkerpicker.client.bulkbreak.BulkBreakKeys;
import com.akf.shulkerpicker.client.bulkbreak.BulkBreakPreview;
import com.akf.shulkerpicker.client.bulkbreak.BulkBreakSettingsScreen;
import com.akf.shulkerpicker.client.bulkbreak.ClientBulkBreakState;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.registry.ModItems;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;

/**
 * 一括破壊（設計書 4.11、10章）。
 * <ul>
 * <li>英語と日本語で壊し方の設定画面を開き、文字が収まること、右上に何も無いこと、マス目のクリックで形が変わることを確かめる
 * <li>キーで切り替えた状態がサーバーへ届くこと、HUD の文字
 * <li>実際のワールドで壊した数、耐久値、壊れる手前で止まること、チェストと黒曜石を巻き込まないこと、深層岩は巻き込むこと、
 * スニーク中は1つだけのこと、つながり（同じ組のブロックも含む。葉は含まない）、ドロップが足元に集まること
 * </ul>
 */
public class BulkBreakClientGameTest implements FabricClientGameTest {
	private static final List<String> LANGUAGES = List.of("en_us", "ja_jp");
	private static final int BUTTON_PADDING = 8;

	/** 一括破壊の条件（決定 #66）のためにピッカーを入れるスロット（メインの最後。ホットバーではない）。 */
	private static final int PICKER_SLOT = 35;

	private final List<String> problems = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) {
			return; // shots.bat の時は撮影だけ
		}
		String originalLanguage = context.computeOnClient(client -> client.options.languageCode);
		Map<ToolKind, ToolShapes> originalShapes = new EnumMap<>(ToolKind.class);
		boolean originalGatherDrops = ModConfig.bulkBreakGatherDrops();
		for (ToolKind kind : ToolKind.values()) {
			originalShapes.put(kind, ModConfig.toolShapes(kind));
		}
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			for (String lang : LANGUAGES) {
				setLanguage(context, lang);
				checkScreens(context, lang);
			}
			checkGridClicks(context);
			checkKeyConflicts(context);
			checkModeReachesServer(context, singleplayer);
			// 壊した数をドロップでも数えるため、足元に集める設定をオンにする（既定はオフ。決定 #58）
			ModConfig.setBulkBreakGatherDrops(true);
			problems.addAll(singleplayer.getServer().computeOnServer(server -> checkBreaking(server.getPlayerList().getPlayers().getFirst())));
		} finally {
			ModConfig.setBulkBreakGatherDrops(originalGatherDrops);
			for (ToolKind kind : ToolKind.values()) {
				ModConfig.setToolShapes(kind, originalShapes.get(kind));
			}
			ModConfig.save();
			setLanguage(context, originalLanguage);
		}
		if (!problems.isEmpty()) {
			throw new AssertionError("一括破壊に問題があります:\n  " + String.join("\n  ", problems));
		}
	}

	// ---- 設定画面 ----

	private void checkScreens(ClientGameTestContext context, String lang) {
		for (ToolKind kind : ToolKind.values()) {
			for (BulkShape.Type type : BulkShape.Type.values()) {
				String where = lang + "/" + kind.id() + "/" + type.id();
				ToolShapes original = ModConfig.toolShapes(kind);
				ModConfig.setToolShapes(kind, original.replace(original.selected(), BulkShape.rect(9, 9, 9).withType(type)));
				context.runOnClient(client -> client.gui.setScreen(new BulkBreakSettingsScreen(null, kind)));
				context.waitForScreen(BulkBreakSettingsScreen.class);
				context.waitTicks(2);
				checkScreen(context, where);
				if (kind == ToolKind.PICKAXE) {
					context.takeScreenshot(lang + "_bulk_break_" + type.id());
				}
				context.runOnClient(client -> client.gui.setScreen(null));
				ModConfig.setToolShapes(kind, original);
			}
		}
	}

	private void checkScreen(ClientGameTestContext context, String where) {
		problems.addAll(context.computeOnClient(client -> {
			List<String> found = new ArrayList<>();
			Consumer<String> add = found::add;
			BulkBreakSettingsScreen screen = (BulkBreakSettingsScreen) client.gui.screen();
			Font font = client.font;
			int side = BulkBreakSettingsScreen.SIDE_WIDTH;
			fits(font, add, where, "タイトル", screen.getTitle(), BulkBreakSettingsScreen.WIDTH - BulkBreakSettingsScreen.MARGIN * 2);
			fits(font, add, where, "候補", tr("screen", "bulk_break_candidates"), BulkBreakSettingsScreen.CANDIDATE_LABEL_WIDTH - 2);
			fits(font, add, where, "壊し方", tr("screen", "bulk_break_shape"), side);
			fits(font, add, where, "奥行き", tr("screen", "bulk_break_depth", 9), side);
			fits(font, add, where, "壊す数", tr("screen", "bulk_break_count", 729), side);
			fits(font, add, where, "壊す数（つながり）", tr("screen", "bulk_break_count_connected"), side);
			fits(font, add, where, "上限", tr("screen", "bulk_break_limit", 729), side);
			fits(font, add, where, "左クリックの説明", tr("screen", "bulk_break_hint_left"), side);
			fits(font, add, where, "右クリックの説明", tr("screen", "bulk_break_hint_right"), side);
			fits(font, add, where, "上限を超えたときの説明", tr("screen", "bulk_break_over_limit", 125), Integer.MAX_VALUE);
			for (String key : List.of("bulk_add", "bulk_remove")) {
				fits(font, add, where, "ボタンの説明", tr("button", key), Integer.MAX_VALUE);
			}
			int left = screen.left();
			int top = screen.top();
			if (left < 0 || top < 0 || left + BulkBreakSettingsScreen.WIDTH > screen.width || top + BulkBreakSettingsScreen.HEIGHT > screen.height) {
				add.accept(where + ": 画面がウィンドウ（" + screen.width + "×" + screen.height + "）からはみ出している");
			}
			List<AbstractWidget> widgets = screen.children().stream()
					.filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).toList();
			if (widgets.isEmpty()) {
				add.accept(where + ": ボタンが無い");
			}
			for (AbstractWidget w : widgets) {
				String name = "ボタン「" + w.getMessage().getString() + "」";
				fits(font, add, where, "ボタン", w.getMessage(), w.getWidth() - BUTTON_PADDING);
				if (w.getX() < left || w.getY() < top || w.getX() + w.getWidth() > left + BulkBreakSettingsScreen.WIDTH
						|| w.getY() + w.getHeight() > top + BulkBreakSettingsScreen.HEIGHT) {
					add.accept(where + ": " + name + " が画面からはみ出している");
				}
				if (w.getY() < top + BulkBreakSettingsScreen.TITLE_ROW_HEIGHT && w.getX() + w.getWidth() > left + BulkBreakSettingsScreen.WIDTH / 2) {
					add.accept(where + ": " + name + " が右上にある（他の Mod のボタンと重なりやすい）");
				}
				int gridRight = left + BulkBreakSettingsScreen.GRID_X + BulkBreakSettingsScreen.CELL * BulkShape.SIZE;
				int gridBottom = top + BulkBreakSettingsScreen.GRID_Y + BulkBreakSettingsScreen.CELL * BulkShape.SIZE;
				if (w.getX() < gridRight && w.getX() + w.getWidth() > left + BulkBreakSettingsScreen.GRID_X
						&& w.getY() < gridBottom && w.getY() + w.getHeight() > top + BulkBreakSettingsScreen.GRID_Y) {
					add.accept(where + ": " + name + " がマス目と重なっている");
				}
			}
			// 道具と壊し方の名前、HUD、アクションバーの翻訳
			for (ToolKind kind : ToolKind.values()) {
				fits(font, add, where, "道具の名前", ClientBulkBreakState.toolName(kind), Integer.MAX_VALUE);
			}
			BulkShape cross = BulkShape.rect(1, 1, 1).withCell(3, 4, true).withCell(5, 4, true);
			for (BulkShape shape : List.of(BulkShape.connected(), BulkShape.rect(5, 5, 5), cross,
					BulkShape.rect(3, 3, 1).withType(BulkShape.Type.CONNECTED_AREA))) {
				fits(font, add, where, "壊し方の名前", ClientBulkBreakState.shapeLabel(shape), Integer.MAX_VALUE);
				fits(font, add, where, "HUD", tr("hud", "bulk_break", ClientBulkBreakState.shapeLabel(shape)), Integer.MAX_VALUE);
			}
			fits(font, add, where, "HUD（無効）", tr("hud", "bulk_break_server_disabled"), Integer.MAX_VALUE);
			fits(font, add, where, "HUD（ピッカーが必要）", tr("hud", "bulk_break_no_picker"), Integer.MAX_VALUE);
			for (String key : List.of("bulk_break_on_no_tool", "bulk_break_off", "bulk_break_stopped_durability")) {
				fits(font, add, where, "メッセージ", tr("message", key), Integer.MAX_VALUE);
			}
			for (String key : List.of("bulk_break_toggle", "bulk_break_shape", "bulk_break_settings")) {
				fits(font, add, where, "キー", Component.translatable("key." + AkShulkerPicker.MOD_ID + "." + key), Integer.MAX_VALUE);
			}
			fits(font, add, where, "キーのカテゴリ", Component.translatable("key.category." + AkShulkerPicker.MOD_ID + ".main"), Integer.MAX_VALUE);
			return found;
		}));
	}

	/** マス目の左クリックで選ぶ／外す、右クリックで起点を移す、ゲージで奥行き（設計書 4.11.8）。 */
	private void checkGridClicks(ClientGameTestContext context) {
		ToolShapes original = ModConfig.toolShapes(ToolKind.SHOVEL);
		ModConfig.setToolShapes(ToolKind.SHOVEL, new ToolShapes(0, List.of(BulkShape.rect(1, 1, 1))));
		context.runOnClient(client -> client.gui.setScreen(new BulkBreakSettingsScreen(null, ToolKind.SHOVEL)));
		context.waitForScreen(BulkBreakSettingsScreen.class);
		context.runOnClient(client -> {
			BulkBreakSettingsScreen screen = (BulkBreakSettingsScreen) client.gui.screen();
			click(screen, cellX(screen, 4), cellY(screen, 3), 0); // 起点の上を選ぶ
			click(screen, cellX(screen, 0), cellY(screen, 8), 1); // 左下に起点を移す
			click(screen, depthX(screen, 3), screen.top() + BulkBreakSettingsScreen.DEPTH_Y + 2, 0); // 奥行き 3
		});
		BulkShape shape = ModConfig.toolShapes(ToolKind.SHOVEL).current();
		if (!shape.cell(4, 3) || !shape.isOrigin(0, 8) || !shape.cell(4, 4) || shape.cellCount() != 3 || shape.depth() != 3) {
			problems.add("マス目のクリックの結果が違う: " + shape);
		}
		context.runOnClient(client -> {
			BulkBreakSettingsScreen screen = (BulkBreakSettingsScreen) client.gui.screen();
			click(screen, cellX(screen, 4), cellY(screen, 3), 0); // もう一度押すと外れる
			click(screen, cellX(screen, 0), cellY(screen, 8), 0); // 起点は外せない
		});
		shape = ModConfig.toolShapes(ToolKind.SHOVEL).current();
		if (shape.cell(4, 3) || !shape.cell(0, 8) || shape.cellCount() != 2) {
			problems.add("マス目のクリックで外した結果が違う: " + shape);
		}
		context.runOnClient(client -> client.gui.setScreen(null));
		ModConfig.setToolShapes(ToolKind.SHOVEL, original);
	}

	private static int cellX(BulkBreakSettingsScreen screen, int col) {
		return screen.left() + BulkBreakSettingsScreen.GRID_X + col * BulkBreakSettingsScreen.CELL + 5;
	}

	private static int cellY(BulkBreakSettingsScreen screen, int row) {
		return screen.top() + BulkBreakSettingsScreen.GRID_Y + row * BulkBreakSettingsScreen.CELL + 5;
	}

	private static int depthX(BulkBreakSettingsScreen screen, int depth) {
		return screen.left() + BulkBreakSettingsScreen.SIDE_X + (depth - 1) * BulkBreakSettingsScreen.DEPTH_SEGMENT + 3;
	}

	private static void click(BulkBreakSettingsScreen screen, double x, double y, int button) {
		MouseButtonEvent event = new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0));
		screen.mouseClicked(event, false);
		screen.mouseReleased(event);
	}

	/**
	 * 既定のキー V / H / J が、バニラ（とほかの Mod）の既定のキーとぶつからないこと（11.2 #45）。
	 * F3 と一緒に押すデバッグのキー（key.debug.*）は F3 を押しているときしか動かないので数えない。
	 */
	private void checkKeyConflicts(ClientGameTestContext context) {
		problems.addAll(context.computeOnClient(client -> {
			List<String> found = new ArrayList<>();
			List<KeyMapping> ours = List.of(BulkBreakKeys.TOGGLE, BulkBreakKeys.SHAPE, BulkBreakKeys.SETTINGS);
			for (KeyMapping other : client.options.keyMappings) {
				if (ours.contains(other) || other.getName().startsWith("key.debug.")) {
					continue;
				}
				for (KeyMapping mine : ours) {
					if (mine.getDefaultKey().equals(other.getDefaultKey())) {
						found.add("既定のキー " + mine.getDefaultKey().getName() + " が " + other.getName() + " とぶつかる");
					}
				}
			}
			return found;
		}));
	}

	/** キーで切り替えた状態が BulkBreakModePayload でサーバーへ届き、HUD に出ること（4.11.1）。 */
	private void checkModeReachesServer(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
			// 一括破壊にはピッカーが要る（決定 #66）
			player.getInventory().setItem(PICKER_SLOT, new ItemStack(ModItems.SHULKER_PICKER));
		});
		context.waitFor(client -> client.player.getMainHandItem().is(Items.IRON_PICKAXE)
				&& client.player.getInventory().getItem(PICKER_SLOT).is(ModItems.SHULKER_PICKER), 100);
		// 本物の V キーを押す。一括破壊が切り替わり、画面は開かないこと
		context.getInput().pressKey(InputConstants.KEY_V);
		context.waitTicks(5);
		if (!context.computeOnClient(client -> ClientBulkBreakState.enabled())) {
			problems.add("V キーを押してもオンにならない");
		}
		if (context.computeOnClient(client -> client.gui.screen() != null)) {
			problems.add("V キーを押したら画面が開いた");
			context.runOnClient(client -> client.gui.setScreen(null));
		}
		// H キーでツルハシの候補が次へ進む
		int before = ModConfig.toolShapes(ToolKind.PICKAXE).selected();
		context.getInput().pressKey(InputConstants.KEY_H);
		context.waitTicks(2);
		int after = ModConfig.toolShapes(ToolKind.PICKAXE).selected();
		if (after != (before + 1) % ModConfig.toolShapes(ToolKind.PICKAXE).shapes().size()) {
			problems.add("H キーで壊し方が次へ進まない（" + before + " → " + after + "）");
		}
		boolean enabled = singleplayer.getServer().computeOnServer(server ->
				BulkBreakState.get(server.getPlayerList().getPlayers().getFirst()).enabled());
		if (!enabled) {
			problems.add("オンにした状態がサーバーへ届いていない");
		}
		Component hud = context.computeOnClient(client -> BulkBreakHud.text(client.player));
		if (hud == null) {
			problems.add("オンでツルハシを持っているのに HUD が出ない");
		}
		context.takeScreenshot("bulk_break_hud");
		checkHudWithoutTool(context);
		checkHudWithoutPicker(context, singleplayer);
		checkPreview(context, singleplayer);
		context.getInput().pressKey(InputConstants.KEY_V);
		context.waitTicks(5);
		enabled = singleplayer.getServer().computeOnServer(server ->
				BulkBreakState.get(server.getPlayerList().getPlayers().getFirst()).enabled());
		if (enabled) {
			problems.add("オフにした状態がサーバーへ届いていない");
		}
	}

	/** オンのあいだは道具を持っていなくても「一括破壊：オン」が灰色で出ること（決定 #63）。 */
	private void checkHudWithoutTool(ClientGameTestContext context) {
		int slot = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
		int empty = context.computeOnClient(client -> {
			for (int i = 0; i < 9; i++) {
				if (ToolKind.of(client.player.getInventory().getItem(i)) == null) {
					return i;
				}
			}
			return -1;
		});
		if (empty < 0) {
			problems.add("道具でないホットバーの枠が見つからない");
			return;
		}
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(empty));
		context.waitTicks(2);
		Component hud = context.computeOnClient(client -> BulkBreakHud.text(client.player));
		if (hud == null || !hud.getString().equals(Component.translatable("hud.ak_shulker_picker.bulk_break_on").getString())) {
			problems.add("オンで道具を持っていないのに「一括破壊：オン」が出ない（" + (hud == null ? "null" : hud.getString()) + "）");
		}
		if (context.computeOnClient(client -> BulkBreakHud.active(client.player))) {
			problems.add("道具を持っていないのに HUD が白い");
		}
		context.takeScreenshot("bulk_break_hud_no_tool");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(slot));
		context.waitTicks(2);
	}

	/** ピッカーが無いあいだは「一括破壊：ピッカーが必要」が灰色で出ること（決定 #66）。 */
	private void checkHudWithoutPicker(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst()
				.getInventory().setItem(PICKER_SLOT, ItemStack.EMPTY));
		context.waitFor(client -> client.player.getInventory().getItem(PICKER_SLOT).isEmpty(), 100);
		Component hud = context.computeOnClient(client -> BulkBreakHud.text(client.player));
		String expected = Component.translatable("hud.ak_shulker_picker.bulk_break_no_picker").getString();
		if (hud == null || !hud.getString().equals(expected)) {
			problems.add("ピッカーが無いのに「一括破壊：ピッカーが必要」が出ない（" + (hud == null ? "null" : hud.getString()) + "）");
		}
		if (context.computeOnClient(client -> BulkBreakHud.active(client.player))) {
			problems.add("ピッカーが無いのに HUD が白い");
		}
		context.takeScreenshot("bulk_break_hud_no_picker");
		singleplayer.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst()
				.getInventory().setItem(PICKER_SLOT, new ItemStack(ModItems.SHULKER_PICKER)));
		context.waitFor(client -> client.player.getInventory().getItem(PICKER_SLOT).is(ModItems.SHULKER_PICKER), 100);
	}

	/** 見ている石の壁に、一緒に壊すブロックの枠が出ること（4.11.4）。 */
	private void checkPreview(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		ToolShapes original = ModConfig.toolShapes(ToolKind.PICKAXE);
		ModConfig.setToolShapes(ToolKind.PICKAXE, new ToolShapes(0, List.of(BulkShape.rect(3, 3, 1))));
		BlockPos wall = context.computeOnClient(client -> client.player.blockPosition().above().north(2));
		singleplayer.getServer().runOnServer(server -> {
			ServerLevel level = server.getPlayerList().getPlayers().getFirst().level();
			fill(level, wall, Blocks.STONE);
			level.setBlockAndUpdate(wall.west(), Blocks.CHEST.defaultBlockState());
		});
		context.runOnClient(client -> {
			client.player.setYRot(180.0F);
			client.player.setXRot(0.0F);
		});
		context.waitTicks(10);
		int count = context.computeOnClient(client -> BulkBreakPreview.targets().size());
		// 3×3 から起点とチェストを除いた 7
		if (count != 7) {
			problems.add("枠の数が " + count + "（期待 7）");
		}
		context.takeScreenshot("bulk_break_preview");
		singleplayer.getServer().runOnServer(server -> fill(server.getPlayerList().getPlayers().getFirst().level(), wall, Blocks.AIR));
		ModConfig.setToolShapes(ToolKind.PICKAXE, original);
	}

	// ---- 実際に壊す（サーバー側） ----

	private static List<String> checkBreaking(ServerPlayer player) {
		List<String> found = new ArrayList<>();
		player.getInventory().setItem(PICKER_SLOT, new ItemStack(ModItems.SHULKER_PICKER));
		ServerLevel level = player.level();
		player.setGameMode(GameType.SURVIVAL);
		BlockPos base = player.blockPosition().above(60);
		// 北を向いて立つ（yRot 180 = 北）
		player.snapTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 180.0F, 0.0F);
		// 向きは頭の向きで決まる。26.4 の仮のプレイヤーは頭の向きがばらばらなので、体と同じにそろえる
		player.setYHeadRot(180.0F);
		BlockPos origin = base.north(2);
		BulkShape plane = BulkShape.rect(3, 3, 1);

		// 1. 3×3×1：石の壁。チェストと黒曜石は残し、深層岩は壊す。耐久値は壊した数だけ減る
		fill(level, origin, Blocks.STONE);
		level.setBlockAndUpdate(origin.east(), Blocks.CHEST.defaultBlockState());
		level.setBlockAndUpdate(origin.west(), Blocks.OBSIDIAN.defaultBlockState());
		level.setBlockAndUpdate(origin.above(), Blocks.DEEPSLATE.defaultBlockState());
		ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
		player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
		setMode(player, true, SneakMode.PAUSE, plane);
		clearItems(level, base);
		player.gameMode.destroyBlock(origin);
		expect(found, "3×3×1 で残ったブロックの数", countSolid(level, origin), 2);
		expect(found, "チェストが残る", level.getBlockState(origin.east()).is(Blocks.CHEST), true);
		expect(found, "黒曜石が残る", level.getBlockState(origin.west()).is(Blocks.OBSIDIAN), true);
		expect(found, "深層岩は壊れる", level.getBlockState(origin.above()).isAir(), true);
		// 起点と、一緒に壊した 6 つ（石 5、深層岩 1）
		expect(found, "3×3×1 の耐久値の減り", pickaxe.getDamageValue(), 7);
		expect(found, "足元に集まった丸石", countItems(level, player, Items.COBBLESTONE), 6);
		expect(found, "足元に集まった丸石深層岩", countItems(level, player, Items.COBBLED_DEEPSLATE), 1);

		// 2. 壊れる手前で止める
		fill(level, origin, Blocks.STONE);
		ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
		worn.setDamageValue(worn.getMaxDamage() - 5);
		player.setItemInHand(InteractionHand.MAIN_HAND, worn);
		clearItems(level, base);
		player.gameMode.destroyBlock(origin);
		// 起点で 1 減って残り 4。あと 3 つ壊すと、次で壊れるので止まる
		expect(found, "壊れる手前で止めたときに残った数", countSolid(level, origin), 9 - 4);
		expect(found, "壊れる手前で止めた道具", worn.isEmpty(), false);
		expect(found, "壊れる手前で止めた耐久値", worn.getMaxDamage() - worn.getDamageValue(), 1);

		// 3. スニーク中は1つだけ（pause）。only ならスニーク中だけ一括
		fill(level, origin, Blocks.STONE);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
		player.setShiftKeyDown(true);
		player.gameMode.destroyBlock(origin);
		expect(found, "スニーク中（pause）に残った数", countSolid(level, origin), 8);
		fill(level, origin, Blocks.STONE);
		setMode(player, true, SneakMode.ONLY, plane);
		player.gameMode.destroyBlock(origin);
		expect(found, "スニーク中（only）に残った数", countSolid(level, origin), 0);
		player.setShiftKeyDown(false);
		fill(level, origin, Blocks.STONE);
		player.gameMode.destroyBlock(origin);
		expect(found, "スニークしていない（only）ときに残った数", countSolid(level, origin), 8);

		// 4. オフなら1つだけ
		fill(level, origin, Blocks.STONE);
		setMode(player, false, SneakMode.PAUSE, plane);
		player.gameMode.destroyBlock(origin);
		expect(found, "オフのときに残った数", countSolid(level, origin), 8);

		// 4'. ピッカーが無ければ1つだけ（決定 #66）
		fill(level, origin, Blocks.STONE);
		setMode(player, true, SneakMode.PAUSE, plane);
		player.getInventory().setItem(PICKER_SLOT, ItemStack.EMPTY);
		player.gameMode.destroyBlock(origin);
		expect(found, "ピッカーが無いときに残った数", countSolid(level, origin), 8);
		player.getInventory().setItem(PICKER_SLOT, new ItemStack(ModItems.SHULKER_PICKER));
		clearPlane(level, origin);

		// 5. 斧でつながり：斜めにつながった原木
		ItemStack axe = new ItemStack(Items.DIAMOND_AXE);
		player.setItemInHand(InteractionHand.MAIN_HAND, axe);
		setMode(player, true, SneakMode.PAUSE, BulkShape.connected());
		List<BlockPos> logs = List.of(origin, origin.above(), origin.above(2).east(), origin.above(3).east(2));
		for (BlockPos pos : logs) {
			level.setBlockAndUpdate(pos, Blocks.OAK_LOG.defaultBlockState());
		}
		level.setBlockAndUpdate(origin.below(3), Blocks.OAK_LOG.defaultBlockState()); // 離れている
		clearItems(level, base);
		player.gameMode.destroyBlock(origin);
		expect(found, "つながった原木が壊れる", logs.stream().allMatch(pos -> level.getBlockState(pos).isAir()), true);
		expect(found, "離れた原木は残る", level.getBlockState(origin.below(3)).is(Blocks.OAK_LOG), true);
		expect(found, "足元に集まった原木", countItems(level, player, Items.OAK_LOG), 4);
		level.setBlockAndUpdate(origin.below(3), Blocks.AIR.defaultBlockState());

		// 6. 範囲内のつながり：同じブロック（石）だけ壊し、安山岩は残す
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
		setMode(player, true, SneakMode.PAUSE, plane.withType(BulkShape.Type.CONNECTED_AREA));
		fill(level, origin, Blocks.STONE);
		level.setBlockAndUpdate(origin.east(), Blocks.ANDESITE.defaultBlockState());
		player.gameMode.destroyBlock(origin);
		expect(found, "範囲内のつながりで残った安山岩", level.getBlockState(origin.east()).is(Blocks.ANDESITE), true);
		expect(found, "範囲内のつながりで残った数", countSolid(level, origin), 1);
		clearPlane(level, origin);
		clearItems(level, base);

		// 7. つながりの組（決定 #55）：原木と樹皮をはいだ原木と木は同じ組。葉と別の木の原木は壊さない（11.3 #49）
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_AXE));
		setMode(player, true, SneakMode.PAUSE, BulkShape.connected());
		level.setBlockAndUpdate(origin, Blocks.OAK_LOG.defaultBlockState());
		level.setBlockAndUpdate(origin.above(), Blocks.STRIPPED_OAK_LOG.defaultBlockState());
		level.setBlockAndUpdate(origin.below(), Blocks.OAK_WOOD.defaultBlockState());
		level.setBlockAndUpdate(origin.east(), Blocks.BIRCH_LOG.defaultBlockState());
		level.setBlockAndUpdate(origin.west(), Blocks.OAK_LEAVES.defaultBlockState()
				.setValue(LeavesBlock.PERSISTENT, true));
		clearItems(level, base);
		player.gameMode.destroyBlock(origin);
		expect(found, "樹皮をはいだ原木も壊れる", level.getBlockState(origin.above()).isAir(), true);
		expect(found, "樹皮のついた木も壊れる", level.getBlockState(origin.below()).isAir(), true);
		expect(found, "別の木の原木は残る", level.getBlockState(origin.east()).is(Blocks.BIRCH_LOG), true);
		expect(found, "葉は残る", level.getBlockState(origin.west()).is(Blocks.OAK_LEAVES), true);
		clearPlane(level, origin);

		// ツルハシのつながり：鉄鉱石と深層岩の鉄鉱石は同じ組。金鉱石は別の組
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
		level.setBlockAndUpdate(origin, Blocks.IRON_ORE.defaultBlockState());
		level.setBlockAndUpdate(origin.above(), Blocks.DEEPSLATE_IRON_ORE.defaultBlockState());
		level.setBlockAndUpdate(origin.east(), Blocks.GOLD_ORE.defaultBlockState());
		clearItems(level, base);
		player.gameMode.destroyBlock(origin);
		expect(found, "深層岩の鉄鉱石も壊れる", level.getBlockState(origin.above()).isAir(), true);
		expect(found, "金鉱石は残る", level.getBlockState(origin.east()).is(Blocks.GOLD_ORE), true);
		clearPlane(level, origin);
		clearItems(level, base);

		BulkBreakState.set(player, BulkBreakMode.OFF);
		player.setGameMode(GameType.CREATIVE);
		return found;
	}

	private static void setMode(ServerPlayer player, boolean enabled, SneakMode sneak, BulkShape shape) {
		BulkBreakState.set(player, new BulkBreakMode(enabled, sneak, shape, shape, shape, shape, shape));
	}

	/** 起点を中心にした北向きの 3×3 の面を埋める。 */
	private static void fill(ServerLevel level, BlockPos origin, Block block) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				level.setBlockAndUpdate(origin.offset(dx, dy, 0), block.defaultBlockState());
			}
		}
	}

	private static void clearPlane(ServerLevel level, BlockPos origin) {
		fill(level, origin, Blocks.AIR);
		for (int dy = 0; dy <= 3; dy++) {
			for (int dx = -1; dx <= 2; dx++) {
				level.setBlockAndUpdate(origin.offset(dx, dy, 0), Blocks.AIR.defaultBlockState());
			}
		}
	}

	private static int countSolid(ServerLevel level, BlockPos origin) {
		int count = 0;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				if (!level.getBlockState(origin.offset(dx, dy, 0)).isAir()) {
					count++;
				}
			}
		}
		return count;
	}

	private static void clearItems(ServerLevel level, BlockPos base) {
		level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(10)).forEach(Entity::discard);
	}

	/** プレイヤーの足元（1 ブロック以内）にあるアイテムの数。 */
	private static int countItems(ServerLevel level, ServerPlayer player, Item item) {
		return level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(1.0)).stream()
				.filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
	}

	private static void expect(List<String> found, String name, Object actual, Object expected) {
		if (!expected.equals(actual)) {
			found.add(name + ": " + actual + "（期待 " + expected + "）");
		}
	}

	// ---- 共通 ----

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

	private static Component tr(String kind, String name, Object... args) {
		return Component.translatable(kind + "." + AkShulkerPicker.MOD_ID + "." + name, args);
	}
}
