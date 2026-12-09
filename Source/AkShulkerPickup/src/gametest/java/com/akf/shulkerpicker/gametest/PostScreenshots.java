package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.bulkbreak.BulkShape;
import com.akf.shulkerpicker.bulkbreak.ToolKind;
import com.akf.shulkerpicker.bulkbreak.ToolShapes;
import com.akf.shulkerpicker.client.bulkbreak.BulkBreakPreview;
import com.akf.shulkerpicker.client.bulkbreak.BulkBreakSettingsScreen;
import com.akf.shulkerpicker.client.bulkbreak.ClientBulkBreakState;
import com.akf.shulkerpicker.client.screen.ShulkerPickerScreen;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.menu.PickerMenuData;
import com.akf.shulkerpicker.menu.PickerMenus;
import com.akf.shulkerpicker.registry.ModItems;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 投稿ページ（Docs/release/post-draft.md）のスクリーンショット。shots.bat（runClientGameTestShots、システムプロパティ
 * {@code ak.autotest.shots}）の時だけ動き、ほかのクライアント GameTest はその時は何もしない（{@link #ENABLED}）。
 * 平らな世界の空中に坑道を、地面に麦畑を作り、日本語・1920×1080 で撮って {@code ak.shots.dir} に置く。
 * <ul>
 * <li>bulk_break.png：坑道の奥の壁を見て、ツルハシの一括破壊（5×5×1）の枠と HUD
 * <li>settings.png：ピッカーの設定画面（登録したシュルカーとフィルター）
 * <li>tooltip.png：インベントリでピッカーのツールチップ（中身とフィルターの一覧）
 * <li>bulk_settings.png：壊し方の設定画面（十字の形を奥行き 3 で）
 * <li>harvest.png：麦畑を見て、クワの一括収穫（5×5）の枠
 * </ul>
 */
public class PostScreenshots implements FabricClientGameTest {
	/** shots.bat の時だけ true。ほかのクライアント GameTest はこの時は何もしない。 */
	public static final boolean ENABLED = Boolean.getBoolean("ak.autotest.shots");

	private static final int WIDTH = 1920;
	private static final int HEIGHT = 1080;
	/** 坑道の高さ（プレイヤーの足元からの上げ幅）。空中に作るので地形にじゃまされない。 */
	private static final int MINE_LIFT = 40;
	/** 坑道の奥の壁（足元から北へ）。 */
	private static final int WALL_Z = -10;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!ENABLED) {
			return;
		}
		Path dir = Path.of(System.getProperty("ak.shots.dir", "build/run/clientGameTestShots/post-screenshots"));
		List<String> failed = new ArrayList<>();
		String originalLanguage = context.computeOnClient(client -> client.options.languageCode);
		Map<ToolKind, ToolShapes> originalShapes = new EnumMap<>(ToolKind.class);
		for (ToolKind kind : ToolKind.values()) {
			originalShapes.put(kind, ModConfig.toolShapes(kind));
		}
		setLanguage(context, "ja_jp");
		context.runOnClient(client -> {
			client.options.renderDistance().set(8);
			client.options.bobView().set(false);
			client.options.gamma().set(1.0);
		});
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			context.getInput().resizeWindow(WIDTH, HEIGHT);
			context.runOnClient(client -> {
				client.options.guiScale().set(0);
				client.resizeGui();
			});
			world.getServer().runCommand("gamemode survival @a");
			world.getServer().runCommand("time set 6000");
			world.getServer().runCommand("weather clear");
			// 少し離れた所から撮るので、ブロックに届く距離を伸ばす（枠は見ているブロックに出る）
			world.getServer().runCommand("attribute @a minecraft:block_interaction_range base set 16");
			BlockPos feet = world.getServer().computeOnServer(server -> {
				ServerPlayer player = player(server);
				BlockPos base = player.blockPosition();
				buildMine(player.level(), base.above(MINE_LIFT));
				buildField(player.level(), base);
				fillInventory(player);
				return base;
			});
			waitForChunks(world);

			shot(failed, "bulk_break", () -> bulkBreakShot(context, world, feet.above(MINE_LIFT), dir));
			shot(failed, "settings", () -> settingsShot(context, world, dir));
			shot(failed, "tooltip", () -> tooltipShot(context, dir));
			shot(failed, "bulk_settings", () -> bulkSettingsShot(context, dir));
			shot(failed, "harvest", () -> harvestShot(context, world, feet, dir));
			context.setScreen(() -> null);
			context.runOnClient(client -> ClientBulkBreakState.setEnabled(false));
		} finally {
			for (ToolKind kind : ToolKind.values()) {
				ModConfig.setToolShapes(kind, originalShapes.get(kind));
			}
			ModConfig.save();
			context.getInput().resizeWindow(854, 480);
			context.runOnClient(client -> {
				client.options.gamma().set(0.5);
				client.options.renderDistance().set(5);
				client.resizeGui();
			});
			setLanguage(context, originalLanguage);
		}
		if (!failed.isEmpty()) {
			throw new AssertionError("撮れなかったスクリーンショット: " + failed + "（ログを見てください）");
		}
	}

	private interface Shot {
		void take() throws Exception;
	}

	private static void shot(List<String> failed, String name, Shot shot) {
		try {
			shot.take();
		} catch (Throwable t) {
			System.err.println("[PostScreenshots] " + name + " failed");
			t.printStackTrace();
			failed.add(name);
		}
	}

	// ---- 場面を作る（サーバー側）

	/**
	 * 空中の石の塊に、幅 7・高さ 5 の坑道を北へ掘る。足元（{@code base}）が坑道の床で、奥の壁は z = {@link #WALL_Z}。
	 * 石に安山岩・閃緑岩・花崗岩・深層岩と鉱石を混ぜ、両側の壁に松明を付ける。
	 */
	private static void buildMine(ServerLevel level, BlockPos base) {
		Random random = new Random(20261129);
		Block[] rocks = {Blocks.ANDESITE, Blocks.DIORITE, Blocks.GRANITE, Blocks.TUFF, Blocks.DEEPSLATE};
		Block[] ores = {Blocks.COAL_ORE, Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.GOLD_ORE,
				Blocks.REDSTONE_ORE, Blocks.LAPIS_ORE, Blocks.DIAMOND_ORE};
		for (int x = -6; x <= 6; x++) {
			for (int y = -2; y <= 7; y++) {
				for (int z = WALL_Z - 2; z <= 3; z++) {
					double r = random.nextDouble();
					Block block = r < 0.06 ? ores[random.nextInt(ores.length)] : r < 0.22 ? rocks[random.nextInt(rocks.length)] : Blocks.STONE;
					level.setBlock(base.offset(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		}
		for (int x = -3; x <= 3; x++) {
			for (int y = 0; y <= 4; y++) {
				for (int z = WALL_Z + 1; z <= 2; z++) {
					level.setBlock(base.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		}
		// 奥の壁：枠の中に見栄えのよい鉱石を置く（起点の真ん中は石のまま）
		int[][] wallOres = {{-2, 3}, {-1, 1}, {1, 0}, {2, 3}, {1, 4}, {-2, 0}, {3, 2}, {-3, 4}};
		Block[] wallOreBlocks = {Blocks.IRON_ORE, Blocks.DIAMOND_ORE, Blocks.COAL_ORE, Blocks.REDSTONE_ORE, Blocks.COPPER_ORE,
				Blocks.COAL_ORE, Blocks.GOLD_ORE, Blocks.LAPIS_ORE};
		for (int i = 0; i < wallOres.length; i++) {
			level.setBlock(base.offset(wallOres[i][0], wallOres[i][1], WALL_Z), wallOreBlocks[i].defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		level.setBlock(base.offset(0, 2, WALL_Z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
		// 見えない光源（明るさ 15）を坑道の天井近くに並べる。松明だけでは暗すぎる
		for (int z = WALL_Z + 1; z <= 2; z += 3) {
			for (int x : new int[] {-2, 2}) {
				level.setBlock(base.offset(x, 4, z), Blocks.LIGHT.defaultBlockState(), Block.UPDATE_ALL);
			}
		}
		for (int z : new int[] {-1, -5, -8}) {
			level.setBlock(base.offset(-3, 3, z), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
			level.setBlock(base.offset(3, 3, z), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
		}
	}

	/** 足元の北に 11×11 の畑（真ん中に水、まわりは育ちきった小麦）を作り、柵で囲む。 */
	private static void buildField(ServerLevel level, BlockPos base) {
		BlockPos center = base.north(8);
		BlockState wheat = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				BlockPos ground = center.offset(dx, -1, dz);
				boolean edge = Math.abs(dx) == 6 || Math.abs(dz) == 6;
				if (edge) {
					level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
					boolean gate = dx == 0 && dz == 6;
					level.setBlockAndUpdate(ground.above(), gate ? Blocks.AIR.defaultBlockState() : Blocks.OAK_FENCE.defaultBlockState());
				} else if (dx == 0 && dz == 0) {
					level.setBlockAndUpdate(ground, Blocks.WATER.defaultBlockState());
					level.setBlockAndUpdate(ground.above(), Blocks.AIR.defaultBlockState());
				} else {
					level.setBlockAndUpdate(ground, Blocks.FARMLAND.defaultBlockState());
					level.setBlockAndUpdate(ground.above(), wheat);
				}
			}
		}
		// 柵の角に灯り、手前に作業台とコンポスター
		for (int[] c : new int[][] {{-6, -6}, {6, -6}, {-6, 6}, {6, 6}}) {
			level.setBlockAndUpdate(center.offset(c[0], 1, c[1]), Blocks.LANTERN.defaultBlockState());
		}
		level.setBlockAndUpdate(center.offset(-3, 0, 7), Blocks.COMPOSTER.defaultBlockState());
		level.setBlockAndUpdate(center.offset(3, 0, 7), Blocks.BARREL.defaultBlockState());
	}

	private static void fillInventory(ServerPlayer player) {
		Inventory inventory = player.getInventory();
		inventory.clearContent();
		inventory.setItem(0, samplePicker());
		inventory.setItem(1, new ItemStack(Items.DIAMOND_PICKAXE));
		inventory.setItem(2, new ItemStack(Items.DIAMOND_SHOVEL));
		inventory.setItem(3, new ItemStack(Items.DIAMOND_AXE));
		inventory.setItem(4, new ItemStack(Items.DIAMOND_HOE));
		inventory.setItem(5, new ItemStack(Items.TORCH, 64));
		inventory.setItem(6, new ItemStack(Items.BREAD, 24));
		inventory.setItem(9, new ItemStack(Items.DYED_SHULKER_BOX.lightGray()));
		inventory.setItem(10, new ItemStack(Items.DYED_SHULKER_BOX.lightGray()));
		inventory.setItem(11, new ItemStack(Items.WHEAT_SEEDS, 12));
		inventory.setSelectedSlot(1);
	}

	/** 鉱石用のシュルカー（中身 16 スロット）を登録し、フィルターに石と鉱石の 9 種類を入れたピッカー。 */
	private static ItemStack samplePicker() {
		ItemStack shulker = new ItemStack(Items.DYED_SHULKER_BOX.purple());
		shulker.set(DataComponents.CUSTOM_NAME, Component.literal("鉱石用"));
		Item[] filter = {Items.COBBLESTONE, Items.COBBLED_DEEPSLATE, Items.COAL, Items.RAW_IRON, Items.RAW_COPPER, Items.RAW_GOLD,
				Items.REDSTONE, Items.LAPIS_LAZULI, Items.DIAMOND};
		int[] counts = {64, 64, 64, 64, 64, 37, 41, 64, 28, 33, 12, 64, 64, 23, 5, 64};
		List<ItemStack> contents = new ArrayList<>();
		for (int i = 0; i < PickerData.SHULKER_SIZE; i++) {
			contents.add(i < counts.length ? new ItemStack(filter[i % filter.length], counts[i]) : ItemStack.EMPTY);
		}
		PickerData.setContents(shulker, contents);
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		PickerData.setStored(picker, shulker);
		List<ItemStack> filterStacks = new ArrayList<>();
		for (Item item : filter) {
			filterStacks.add(new ItemStack(item));
		}
		PickerData.setFilter(picker, filterStacks);
		return picker;
	}

	// ---- 撮る

	private static void bulkBreakShot(ClientGameTestContext context, TestSingleplayerContext world, BlockPos mine, Path dir) {
		ModConfig.setToolShapes(ToolKind.PICKAXE, new ToolShapes(1, List.of(BulkShape.rect(3, 3, 1), BulkShape.rect(5, 5, 1),
				BulkShape.rect(3, 3, 3), BulkShape.connected())));
		selectSlot(context, world, 1);
		// 奥の壁から 4 ブロック手前に立ち（届く距離の内側）、壁の真ん中（起点）を見る
		Vec3 eye = new Vec3(mine.getX() + 0.5, mine.getY() + 1.62, mine.getZ() + WALL_Z + 4.5);
		Vec3 target = new Vec3(mine.getX() + 0.5, mine.getY() + 2.5, mine.getZ() + WALL_Z + 1.0);
		look(context, world, eye, target);
		context.runOnClient(client -> ClientBulkBreakState.setEnabled(true));
		waitForFrames(context, "bulk_break");
		save(context, dir, "bulk_break");
	}

	private static void settingsShot(ClientGameTestContext context, TestSingleplayerContext world, Path dir) {
		selectSlot(context, world, 0);
		world.getServer().runOnServer(server -> PickerMenus.openSettings(player(server), new PickerMenuData(InteractionHand.MAIN_HAND, 0)));
		context.waitForScreen(ShulkerPickerScreen.class);
		context.waitTicks(5);
		mouseAway(context);
		save(context, dir, "settings");
		world.getServer().runOnServer(server -> player(server).closeContainer());
		context.waitForScreen(null);
		selectSlot(context, world, 1);
	}

	/** インベントリを開き、ホットバーの先頭（ピッカー）にマウスを乗せてツールチップを出す。 */
	private static void tooltipShot(ClientGameTestContext context, Path dir) {
		context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		context.waitForScreen(InventoryScreen.class);
		context.waitTicks(3);
		double[] at = context.computeOnClient(client -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) client.gui.screen();
			int left = intField(screen, "leftPos");
			int top = intField(screen, "topPos");
			for (Slot slot : screen.getMenu().slots) {
				if (slot.container instanceof Inventory && slot.getContainerSlot() == 0) {
					return new double[] {left + slot.x + 8, top + slot.y + 8};
				}
			}
			throw new AssertionError("ホットバーの先頭の枠が見つからない");
		});
		hoverAt(context, at[0], at[1]);
		context.waitTicks(5);
		save(context, dir, "tooltip");
		mouseAway(context);
		context.setScreen(() -> null);
	}

	/** 壊し方の設定画面：ツルハシの候補に十字（奥行き 3）を足して選んだところ。 */
	private static void bulkSettingsShot(ClientGameTestContext context, Path dir) {
		int[] rows = new int[BulkShape.SIZE];
		rows[2] = 1 << 4;
		rows[3] = 1 << 4;
		rows[4] = 0b1111100;
		rows[5] = 1 << 4;
		rows[6] = 1 << 4;
		BulkShape cross = BulkShape.of(BulkShape.Type.AREA, rows, 4, 4, 3);
		ToolShapes before = ModConfig.toolShapes(ToolKind.PICKAXE);
		ModConfig.setToolShapes(ToolKind.PICKAXE, new ToolShapes(2, List.of(BulkShape.rect(3, 3, 1), BulkShape.rect(5, 5, 1), cross,
				BulkShape.connected())));
		context.setScreen(() -> new BulkBreakSettingsScreen(null, ToolKind.PICKAXE));
		context.waitForScreen(BulkBreakSettingsScreen.class);
		context.waitTicks(3);
		mouseAway(context);
		save(context, dir, "bulk_settings");
		context.setScreen(() -> null);
		ModConfig.setToolShapes(ToolKind.PICKAXE, before);
	}

	/** 畑の手前の柵の切れ目に立ち、クワを持って小麦を見下ろす。 */
	private static void harvestShot(ClientGameTestContext context, TestSingleplayerContext world, BlockPos feet, Path dir) {
		ModConfig.setToolShapes(ToolKind.HOE, new ToolShapes(1, List.of(BulkShape.rect(3, 3, 1), BulkShape.rect(5, 5, 1),
				BulkShape.rect(9, 9, 1), BulkShape.connected())));
		selectSlot(context, world, 4);
		BlockPos center = feet.north(8);
		Vec3 eye = new Vec3(center.getX() + 0.5, center.getY() + 1.62, center.getZ() + 6.5);
		Vec3 target = new Vec3(center.getX() + 0.5, center.getY() + 0.3, center.getZ() + 3.5);
		look(context, world, eye, target);
		waitForFrames(context, "harvest");
		save(context, dir, "harvest");
	}

	// ---- 道具

	private static void selectSlot(ClientGameTestContext context, TestSingleplayerContext world, int slot) {
		world.getServer().runOnServer(server -> player(server).getInventory().setSelectedSlot(slot));
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(slot));
		context.waitTicks(3);
	}

	/** {@code eye} に立って {@code target} を見る（tp の向きでクライアントの視線も変わる）。チャンクの描画を待つ。 */
	private static void look(ClientGameTestContext context, TestSingleplayerContext world, Vec3 eye, Vec3 target) {
		Vec3 d = target.subtract(eye);
		float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
		float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
		world.getServer().runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.2f %.2f", eye.x, eye.y - 1.62, eye.z, yaw, pitch));
		context.waitTicks(10);
		waitForChunks(world);
		context.waitTicks(30);
	}

	/** 一括破壊の枠が出るのを待つ。出なくても絵は撮り、何を見ているかをログに出す（失敗にはしない）。 */
	private static void waitForFrames(ClientGameTestContext context, String name) {
		try {
			context.waitFor(client -> BulkBreakPreview.targets().size() >= 20, 100);
		} catch (AssertionError e) {
			String state = context.computeOnClient(client -> "frames " + BulkBreakPreview.targets().size() + ", enabled "
					+ ClientBulkBreakState.enabled() + ", hit " + client.hitResult + ", hand " + client.player.getMainHandItem()
					+ ", at " + client.player.position() + " yaw " + client.player.getYRot() + " pitch " + client.player.getXRot());
			System.err.println("[PostScreenshots] " + name + ": no bulk break frames: " + state);
		}
		context.waitTicks(5);
	}

	/** チャンクの描画を待つ（作った場面の描き直しや遠くのチャンクで時間がかかる時は、描けた分で撮る）。 */
	private static void waitForChunks(TestSingleplayerContext world) {
		try {
			world.getConnection().waitForChunksRender(600);
		} catch (AssertionError e) {
			System.err.println("[PostScreenshots] chunks not all drawn: " + e.getMessage());
		}
	}

	/**
	 * マウスを GUI の座標に動かし、ゲームが読み直した位置で合わせ直す（1920×1080 では窓の座標と GUI の倍率がちょうど合わないことがある）。
	 */
	private static void hoverAt(ClientGameTestContext context, double guiX, double guiY) {
		double scale = context.computeOnClient(client -> (double) client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth());
		// 26.4 には MouseHandler.xpos() が無いので、窓の座標は自分で覚えておいて合わせ直す
		double[] raw = {guiX * scale, guiY * scale};
		context.getInput().setCursorPos(raw[0], raw[1]);
		context.waitTicks(1);
		for (int i = 0; i < 3; i++) {
			double[] now = context.computeOnClient(client -> new double[] {
					client.mouseHandler.getScaledXPos(client.getWindow()), client.mouseHandler.getScaledYPos(client.getWindow()),
					(double) client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth(),
					(double) client.getWindow().getScreenHeight() / client.getWindow().getGuiScaledHeight()});
			double dx = guiX - now[0];
			double dy = guiY - now[1];
			if (Math.abs(dx) < 1 && Math.abs(dy) < 1) {
				return;
			}
			raw[0] += dx * now[2];
			raw[1] += dy * now[3];
			context.getInput().setCursorPos(raw[0], raw[1]);
			context.waitTicks(1);
		}
	}

	/** マウスを左上の隅へ（画面の上でツールチップが出ないように）。 */
	private static void mouseAway(ClientGameTestContext context) {
		context.getInput().setCursorPos(1, 1);
		context.waitTicks(1);
	}

	private static int intField(AbstractContainerScreen<?> screen, String name) {
		try {
			var field = AbstractContainerScreen.class.getDeclaredField(name);
			field.setAccessible(true);
			return field.getInt(screen);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** スクリーンショットを撮り、{@code dir/<name>.png} に写す。会話の欄とトーストは消してから撮る。 */
	private static void save(ClientGameTestContext context, Path dir, String name) {
		context.runOnClient(client -> {
			client.gui.toastManager().clear();
			client.gui.hud.getChat().clearMessages(false);
		});
		context.waitTicks(1);
		Path taken = context.takeScreenshot("post_" + name);
		try {
			Files.createDirectories(dir);
			Files.copy(taken, dir.resolve(name + ".png"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new RuntimeException("スクリーンショットを写せなかった: " + taken, e);
		}
		System.out.println("[PostScreenshots] saved " + dir.resolve(name + ".png"));
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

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
}
