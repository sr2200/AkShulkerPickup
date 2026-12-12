package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.logic.PickerRegistration;
import com.akf.shulkerpicker.menu.ShulkerPickerMenu;
import com.akf.shulkerpicker.network.ServerConfigPayload;
import com.akf.shulkerpicker.network.SetFilterSamplePayload;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.LockCode;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import com.akf.shulkerpicker.bulkbreak.BulkBreakMode;
import com.akf.shulkerpicker.bulkbreak.BulkBreakState;
import com.akf.shulkerpicker.bulkbreak.BulkShape;
import com.akf.shulkerpicker.bulkbreak.SneakMode;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.logic.AutoCollector;
import com.akf.shulkerpicker.logic.HotbarRefill;
import com.akf.shulkerpicker.logic.PickerBlockInteraction;
import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.logic.PickerFilter;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import com.akf.shulkerpicker.registry.ModItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import com.akf.shulkerpicker.menu.PickerMenuData;
import com.akf.shulkerpicker.menu.PickerMenus;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * サーバー側の GameTest（設計書 10章）。ワールドでの登録と解除（W1・W4・W5）、自動収納（4.5）、満杯の入れ替え（4.5.2）、
 * 入れ替えの細かい決まり、画面を開いているあいだ（4.9）、バンドル式の操作 B1〜B5（4.2.2）、
 * 一括破壊のドロップがピッカーに入ること（4.11.6）を、実際のワールドで確かめる。{@code ./gradlew runGameTest} で動く。
 */
public class PickerServerGameTests {
	// ---- 登録と解除 ----

	/** W1：設置済みのシュルカーを右クリックすると、中身ごと登録され、ブロックは消え、何も落ちない（4.3.1）。 */
	@GameTest
	public void registerFromBlock(GameTestHelper helper) {
		BlockPos pos = new BlockPos(2, 1, 2);
		helper.setBlock(pos, Blocks.DYED_SHULKER_BOX.red());
		BlockPos abs = helper.absolutePos(pos);
		ShulkerBoxBlockEntity box = (ShulkerBoxBlockEntity) helper.getLevel().getBlockEntity(abs);
		box.setItem(0, new ItemStack(Items.DIAMOND, 7));
		box.setItem(26, new ItemStack(Items.COBBLESTONE, 64));

		ServerPlayer player = player(helper);
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		player.setItemInHand(InteractionHand.MAIN_HAND, picker);
		PickerBlockInteraction.interact(player, helper.getLevel(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));

		helper.assertBlockPresent(Blocks.AIR, pos);
		helper.assertTrue(PickerData.isRegistered(picker), "登録されていない");
		ItemStack stored = PickerData.getStored(picker);
		helper.assertTrue(stored.is(Items.DYED_SHULKER_BOX.red()), "色が違う: " + stored);
		List<ItemStack> contents = PickerData.getContents(stored);
		helper.assertValueEqual(contents.get(0).getCount(), 7, "スロット 0 のダイヤ");
		helper.assertValueEqual(contents.get(26).getCount(), 64, "スロット 26 の丸石");
		helper.assertValueEqual(countItemEntities(helper, abs), 0, "落ちたアイテム（複製）");
		helper.succeed();
	}

	/** W4：Shift+右クリックでブロックの面に設置し、中身がブロックエンティティへ移る（4.4.1）。 */
	@GameTest
	public void placeOnFace(GameTestHelper helper) {
		BlockPos ground = new BlockPos(2, 1, 2);
		helper.setBlock(ground, Blocks.STONE);
		ServerPlayer player = player(helper);
		player.setShiftKeyDown(true);
		ItemStack picker = registeredPicker(Items.DYED_SHULKER_BOX.blue(), new ItemStack(Items.DIAMOND, 3));
		player.setItemInHand(InteractionHand.MAIN_HAND, picker);
		BlockPos abs = helper.absolutePos(ground);
		PickerBlockInteraction.interact(player, helper.getLevel(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));

		helper.assertBlockPresent(Blocks.DYED_SHULKER_BOX.blue(), ground.above());
		ShulkerBoxBlockEntity box = (ShulkerBoxBlockEntity) helper.getLevel().getBlockEntity(abs.above());
		helper.assertValueEqual(box.getItem(0).getCount(), 3, "置いたシュルカーの中身");
		helper.assertTrue(!PickerData.isRegistered(picker), "解除されていない");
		helper.succeed();
	}

	/** W5：空中で Shift+右クリックすると、解除してインベントリへ戻す（4.4.2）。 */
	@GameTest
	public void returnToInventory(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setShiftKeyDown(true);
		ItemStack picker = registeredPicker(Items.SHULKER_BOX, new ItemStack(Items.EMERALD, 5));
		player.setItemInHand(InteractionHand.MAIN_HAND, picker);
		picker.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

		helper.assertTrue(!PickerData.isRegistered(picker), "解除されていない");
		int slot = findSlot(player, Items.SHULKER_BOX);
		helper.assertTrue(slot >= 0, "シュルカーがインベントリに無い");
		helper.assertValueEqual(PickerData.getContents(player.getInventory().getItem(slot)).get(0).getCount(), 5, "戻したシュルカーの中身");
		helper.succeed();
	}

	// ---- 自動収納 ----

	/** フィルターに合うものはシュルカーへ、合わないものはインベントリへ（4.5、4.5.1）。 */
	@GameTest
	public void collectsMatchingItems(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack picker = registeredPicker(Items.SHULKER_BOX);
		PickerData.setFilter(picker, List.of(new ItemStack(Items.COBBLESTONE)));
		player.getInventory().setItem(0, picker);

		ItemEntity cobble = touch(helper, player, new ItemStack(Items.COBBLESTONE, 10));
		ItemEntity dirt = touch(helper, player, new ItemStack(Items.DIRT, 4));

		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(0))), Items.COBBLESTONE), 10, "シュルカーの丸石");
		helper.assertTrue(cobble.isRemoved(), "丸石のエンティティが残っている");
		helper.assertValueEqual(countInInventory(player, Items.COBBLESTONE), 0, "インベントリの丸石");
		helper.assertTrue(dirt.isRemoved(), "土を拾っていない");
		helper.assertValueEqual(countInInventory(player, Items.DIRT), 4, "インベントリの土");
		helper.succeed();
	}

	/** 除外モードでは、フィルターに入れたもの以外をしまう（4.5.1、決定 #59）。 */
	@GameTest
	public void excludeFilterCollectsEverythingElse(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack picker = registeredPicker(Items.SHULKER_BOX);
		PickerData.setFilter(picker, List.of(new ItemStack(Items.COBBLESTONE)));
		PickerData.setExcludesFilter(picker, true);
		player.getInventory().setItem(0, picker);

		touch(helper, player, new ItemStack(Items.COBBLESTONE, 10));
		touch(helper, player, new ItemStack(Items.DIRT, 4));

		List<ItemStack> contents = PickerData.getContents(PickerData.getStored(player.getInventory().getItem(0)));
		helper.assertValueEqual(countIn(contents, Items.COBBLESTONE), 0, "シュルカーの丸石（除外したもの）");
		helper.assertValueEqual(countInInventory(player, Items.COBBLESTONE), 10, "インベントリの丸石");
		helper.assertValueEqual(countIn(contents, Items.DIRT), 4, "シュルカーの土");
		helper.assertValueEqual(countInInventory(player, Items.DIRT), 0, "インベントリの土");
		helper.succeed();
	}

	/** 満杯の知らせ（4.5.3、決定 #60）の条件：拾って埋まったら true。入れ替えできるあいだは false。 */
	@GameTest
	public void fullNoticeOnlyWhenNoRoomAndNoSwap(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack picker = registeredPicker(Items.SHULKER_BOX, fullExcept(26));
		PickerData.setSwapsFull(picker, false);
		player.getInventory().setItem(0, picker);
		ItemStack stone = new ItemStack(Items.STONE);
		helper.assertTrue(!AutoCollector.noRoomLeft(player, stone, false), "空きがあるのに満杯と判定された");

		touch(helper, player, new ItemStack(Items.STONE, 70));
		helper.assertTrue(AutoCollector.noRoomLeft(player, stone, false), "埋まったのに満杯と判定されない");
		helper.assertValueEqual(countInInventory(player, Items.STONE), 6, "インベントリに回った石");

		// 入れ替えがオンで空のシュルカーがあれば、まだ入れられるので知らせない
		PickerData.setSwapsFull(player.getInventory().getItem(0), true);
		player.getInventory().setItem(20, new ItemStack(Items.SHULKER_BOX));
		helper.assertTrue(!AutoCollector.noRoomLeft(player, stone, false), "入れ替えできるのに満杯と判定された");
		// フィルターに合わないアイテムには、しまえるピッカーが無いので知らせない
		PickerData.setFilter(player.getInventory().getItem(0), List.of(new ItemStack(Items.DIRT)));
		player.getInventory().setItem(20, ItemStack.EMPTY);
		helper.assertTrue(!AutoCollector.noRoomLeft(player, stone, false), "しまえるピッカーが無いのに満杯と判定された");
		helper.succeed();
	}

	/** タグの見本：タグに入っているアイテムをしまい、ほかはしまわない。matchComponents がオンでもタグで合う（4.5.1、決定 #70）。 */
	@GameTest
	public void tagSampleCollectsTaggedItems(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack picker = registeredPicker(Items.SHULKER_BOX);
		ItemStack logs = PickerFilter.tagSample(ItemTags.LOGS, helper.getLevel().enabledFeatures());
		helper.assertTrue(!logs.isEmpty() && ItemTags.LOGS.equals(PickerFilter.tagOf(logs)), "原木のタグの見本が作れない: " + logs);
		PickerData.setFilter(picker, List.of(logs));
		player.getInventory().setItem(0, picker);

		touch(helper, player, new ItemStack(Items.BIRCH_LOG, 5));
		touch(helper, player, new ItemStack(Items.STONE, 3));
		List<ItemStack> contents = PickerData.getContents(PickerData.getStored(player.getInventory().getItem(0)));
		helper.assertValueEqual(countIn(contents, Items.BIRCH_LOG), 5, "シュルカーのシラカバの原木");
		helper.assertValueEqual(countInInventory(player, Items.STONE), 3, "インベントリの石");

		// コンポーネントまで比べる設定でも、名前の付いた原木はタグで合う
		ItemStack named = new ItemStack(Items.OAK_LOG, 2);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Named"));
		helper.assertValueEqual(AutoCollector.collect(player, named, true), 2, "コンポーネントまで比べるときのタグの照合");

		// 除外モードでは、タグに入っているものを除く
		PickerData.setExcludesFilter(player.getInventory().getItem(0), true);
		helper.assertValueEqual(AutoCollector.collect(player, new ItemStack(Items.OAK_LOG), false), 0, "除外モードで原木をしまった");
		helper.assertValueEqual(AutoCollector.collect(player, new ItemStack(Items.DIRT), false), 1, "除外モードで土をしまわない");
		helper.succeed();
	}

	/** 中身に合わせる：入っている種類だけをしまう。シュルカーが空ならすべてしまう（4.5.1、決定 #69）。 */
	@GameTest
	public void matchContentsCollectsWhatIsInside(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack picker = registeredPicker(Items.SHULKER_BOX, new ItemStack(Items.COBBLESTONE, 5));
		PickerData.setMatchesContents(picker, true);
		player.getInventory().setItem(0, picker);

		touch(helper, player, new ItemStack(Items.COBBLESTONE, 10));
		touch(helper, player, new ItemStack(Items.DIRT, 4));
		List<ItemStack> contents = PickerData.getContents(PickerData.getStored(player.getInventory().getItem(0)));
		helper.assertValueEqual(countIn(contents, Items.COBBLESTONE), 15, "シュルカーの丸石");
		helper.assertValueEqual(countIn(contents, Items.DIRT), 0, "シュルカーの土（中身に無いもの）");
		helper.assertValueEqual(countInInventory(player, Items.DIRT), 4, "インベントリの土");

		// 見本に置いたものは、中身に無くてもしまう
		PickerData.setFilter(player.getInventory().getItem(0), List.of(new ItemStack(Items.DIRT)));
		helper.assertValueEqual(AutoCollector.collect(player, new ItemStack(Items.DIRT, 2), false), 2, "見本の土");

		// 空のシュルカーなら、オフのときと同じくすべてしまう
		ItemStack empty = registeredPicker(Items.SHULKER_BOX);
		PickerData.setMatchesContents(empty, true);
		player.getInventory().setItem(0, empty);
		helper.assertValueEqual(AutoCollector.collect(player, new ItemStack(Items.DIAMOND, 3), false), 3, "空のシュルカーにダイヤ");
		helper.assertValueEqual(AutoCollector.collect(player, new ItemStack(Items.EMERALD, 1), false), 0, "ダイヤだけになったのにエメラルドをしまった");
		helper.succeed();
	}

	/** 満杯が近いことの知らせ（4.5.4、決定 #68）：割合をまたいだら出す。入れ替えの準備があれば出さない。 */
	@GameTest
	public void nearFullNoticeWhenCrossingThreshold(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack[] stacks = fullExcept(-1);
		for (int i = 24; i < stacks.length; i++) {
			stacks[i] = ItemStack.EMPTY;
		}
		ItemStack picker = registeredPicker(Items.SHULKER_BOX, stacks);
		PickerData.setSwapsFull(picker, false);
		player.getInventory().setItem(0, picker);
		List<Integer> slots = List.of(0);

		double before = PickerData.fillLevel(player.getInventory().getItem(0));
		touch(helper, player, new ItemStack(Items.STONE, 64));
		helper.assertValueEqual(AutoCollector.nearFullSlot(player.getInventory(), slots, new double[] {before}, 0.9), 0,
				"90% をまたいだのに知らせない");
		// 0 なら知らせない。もう超えていたら知らせない
		helper.assertValueEqual(AutoCollector.nearFullSlot(player.getInventory(), slots, new double[] {before}, 0.0), -1, "0 なのに知らせた");
		double after = PickerData.fillLevel(player.getInventory().getItem(0));
		helper.assertValueEqual(AutoCollector.nearFullSlot(player.getInventory(), slots, new double[] {after}, 0.9), -1, "超えたあとにまた知らせた");

		// 入れ替えがオンで空のシュルカーがあれば、満杯になっても困らないので知らせない
		PickerData.setSwapsFull(player.getInventory().getItem(0), true);
		player.getInventory().setItem(20, new ItemStack(Items.SHULKER_BOX));
		helper.assertValueEqual(AutoCollector.nearFullSlot(player.getInventory(), slots, new double[] {before}, 0.9), -1,
				"入れ替えできるのに知らせた");
		helper.succeed();
	}

	/** オフハンド → ホットバー → メインの順に入れ、あふれた分は次のピッカーへ。一時停止中は飛ばす（4.5、4.8）。 */
	@GameTest
	public void slotOrderOffhandFirstAndPausedSkipped(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack paused = registeredPicker(Items.SHULKER_BOX);
		PickerData.setPaused(paused, true);
		ItemStack hotbar = registeredPicker(Items.SHULKER_BOX);
		ItemStack offhand = registeredPicker(Items.SHULKER_BOX, fullExcept(26));
		player.getInventory().setItem(0, paused);
		player.getInventory().setItem(1, hotbar);
		player.setItemInHand(InteractionHand.OFF_HAND, offhand);

		touch(helper, player, new ItemStack(Items.STONE, 100));
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getOffhandItem())), Items.STONE), 26 * 64 + 64, "オフハンド（空き1スロット分）");
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(1))), Items.STONE), 36, "ホットバーのピッカー（あふれた分）");
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(0))), Items.STONE), 0, "一時停止中のピッカー");
		helper.succeed();
	}

	/** 満杯で入りきらないときは、インベントリの空のシュルカーと入れ替えて続きを入れる（4.5.2）。 */
	@GameTest
	public void swapsFullShulker(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack picker = registeredPicker(Items.DYED_SHULKER_BOX.red(), fullExcept(-1));
		player.getInventory().setItem(0, picker);
		player.getInventory().setItem(20, new ItemStack(Items.DYED_SHULKER_BOX.white()));

		touch(helper, player, new ItemStack(Items.COBBLESTONE, 5));
		ItemStack now = PickerData.getStored(player.getInventory().getItem(0));
		helper.assertTrue(now.is(Items.DYED_SHULKER_BOX.white()), "空のシュルカーと入れ替わっていない: " + now);
		helper.assertValueEqual(countIn(PickerData.getContents(now), Items.COBBLESTONE), 5, "新しいシュルカーの丸石");
		ItemStack old = player.getInventory().getItem(20);
		helper.assertTrue(old.is(Items.DYED_SHULKER_BOX.red()) && PickerData.isFull(PickerData.getContents(old)), "満杯のシュルカーが同じスロットに無い: " + old);
		helper.succeed();
	}

	/** 入れ替えがオフなら、入りきらない分はインベントリへ（4.5.2、決定 #41）。 */
	@GameTest
	public void noSwapWhenDisabled(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack picker = registeredPicker(Items.DYED_SHULKER_BOX.red(), fullExcept(-1));
		PickerData.setSwapsFull(picker, false);
		player.getInventory().setItem(0, picker);
		player.getInventory().setItem(20, new ItemStack(Items.DYED_SHULKER_BOX.white()));

		touch(helper, player, new ItemStack(Items.COBBLESTONE, 5));
		helper.assertTrue(PickerData.getStored(player.getInventory().getItem(0)).is(Items.DYED_SHULKER_BOX.red()), "入れ替わってしまった");
		helper.assertValueEqual(countInInventory(player, Items.COBBLESTONE), 5, "インベントリの丸石");
		helper.succeed();
	}

	/** 未登録のピッカーは自動収納に使わず、拾ったピッカーはいつもインベントリへ（決定 #23）。 */
	@GameTest
	public void unregisteredPickerIsIgnored(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getInventory().setItem(0, new ItemStack(ModItems.SHULKER_PICKER));
		player.getInventory().setItem(1, registeredPicker(Items.SHULKER_BOX));
		touch(helper, player, new ItemStack(ModItems.SHULKER_PICKER));
		helper.assertValueEqual(countInInventory(player, ModItems.SHULKER_PICKER), 3, "インベントリのピッカー");
		helper.succeed();
	}

	// ---- 入れ替えの細かい決まり（4.5.2） ----

	/** インベントリが満杯でも、空のシュルカーと同じスロットで入れ替えるので動く。 */
	@GameTest
	public void swapWorksWithFullInventory(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		for (int i = 0; i < 36; i++) {
			player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
		}
		player.getInventory().setItem(0, registeredPicker(Items.DYED_SHULKER_BOX.red(), fullExcept(-1)));
		player.getInventory().setItem(30, new ItemStack(Items.SHULKER_BOX));

		touch(helper, player, new ItemStack(Items.COBBLESTONE, 3));
		ItemStack now = PickerData.getStored(player.getInventory().getItem(0));
		helper.assertTrue(now.is(Items.SHULKER_BOX), "入れ替わっていない: " + now);
		helper.assertValueEqual(countIn(PickerData.getContents(now), Items.COBBLESTONE), 3, "新しいシュルカーの丸石");
		helper.assertTrue(player.getInventory().getItem(30).is(Items.DYED_SHULKER_BOX.red()), "満杯のシュルカーがスロット 30 に無い");
		helper.succeed();
	}

	/** ほかのピッカーに空きがあるうちは入れ替えない。 */
	@GameTest
	public void noSwapWhileAnotherPickerHasSpace(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getInventory().setItem(0, registeredPicker(Items.DYED_SHULKER_BOX.red(), fullExcept(-1)));
		player.getInventory().setItem(1, registeredPicker(Items.DYED_SHULKER_BOX.blue()));
		player.getInventory().setItem(20, new ItemStack(Items.SHULKER_BOX));

		touch(helper, player, new ItemStack(Items.COBBLESTONE, 3));
		helper.assertTrue(PickerData.getStored(player.getInventory().getItem(0)).is(Items.DYED_SHULKER_BOX.red()), "入れ替わってしまった");
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(1))), Items.COBBLESTONE), 3, "2つ目のピッカーの丸石");
		helper.assertTrue(player.getInventory().getItem(20).is(Items.SHULKER_BOX), "空のシュルカーが使われた");
		helper.succeed();
	}

	/** 空のシュルカーは メイン → ホットバー → オフハンド の順に探す。中身のあるシュルカーは使わない。 */
	@GameTest
	public void swapSearchOrderMainFirst(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getInventory().setItem(0, registeredPicker(Items.DYED_SHULKER_BOX.red(), fullExcept(-1)));
		player.getInventory().setItem(5, new ItemStack(Items.DYED_SHULKER_BOX.green()));
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.DYED_SHULKER_BOX.yellow()));
		ItemStack notEmpty = new ItemStack(Items.DYED_SHULKER_BOX.black());
		List<ItemStack> one = new ArrayList<>(PickerData.getContents(notEmpty));
		one.set(0, new ItemStack(Items.DIAMOND));
		PickerData.setContents(notEmpty, one);
		player.getInventory().setItem(9, notEmpty);
		player.getInventory().setItem(30, new ItemStack(Items.DYED_SHULKER_BOX.white()));

		touch(helper, player, new ItemStack(Items.COBBLESTONE, 1));
		helper.assertTrue(PickerData.getStored(player.getInventory().getItem(0)).is(Items.DYED_SHULKER_BOX.white()), "メインの空のシュルカーを使っていない");
		helper.assertTrue(player.getInventory().getItem(5).is(Items.DYED_SHULKER_BOX.green()), "ホットバーのシュルカーが動いた");
		helper.assertTrue(player.getInventory().getItem(9).is(Items.DYED_SHULKER_BOX.black()), "中身のあるシュルカーが使われた");
		helper.succeed();
	}

	/** 自動収納で入りきったら満杯になり、満杯の表示（アイコンとバー）の条件が true になる（4.1.2）。 */
	@GameTest
	public void becomesFullByCollecting(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack picker = registeredPicker(Items.SHULKER_BOX, fullExcept(26));
		PickerData.setSwapsFull(picker, false);
		player.getInventory().setItem(0, picker);
		helper.assertTrue(!PickerData.isFull(player.getInventory().getItem(0)), "最初から満杯");
		touch(helper, player, new ItemStack(Items.STONE, 64));
		helper.assertTrue(PickerData.isFull(player.getInventory().getItem(0)), "64 個入れても満杯にならない");
		helper.assertTrue(((com.akf.shulkerpicker.item.ShulkerPickerItem) ModItems.SHULKER_PICKER).isBarVisible(player.getInventory().getItem(0)), "バーが出ない");
		helper.succeed();
	}

	// ---- 画面を開いているあいだ（4.9） ----

	/** 設定画面や中身画面を開いているピッカーは、そのあいだ自動収納しない。ほかのピッカーは動く。 */
	@GameTest
	public void openScreenPausesThatPicker(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getInventory().setSelectedSlot(0);
		player.getInventory().setItem(0, registeredPicker(Items.SHULKER_BOX));
		player.getInventory().setItem(1, registeredPicker(Items.DYED_SHULKER_BOX.red()));

		PickerMenus.openSettings(player, PickerMenuData.of(player, InteractionHand.MAIN_HAND));
		touch(helper, player, new ItemStack(Items.COBBLESTONE, 4));
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(0))), Items.COBBLESTONE), 0, "設定画面を開いているピッカーの丸石");
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(1))), Items.COBBLESTONE), 4, "ほかのピッカーの丸石");

		PickerMenus.openContents(player, PickerMenuData.of(player, InteractionHand.MAIN_HAND));
		player.getInventory().setItem(1, ItemStack.EMPTY);
		touch(helper, player, new ItemStack(Items.COBBLESTONE, 2));
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(0))), Items.COBBLESTONE), 0, "中身画面を開いているピッカーの丸石");
		helper.assertValueEqual(countInInventory(player, Items.COBBLESTONE), 2, "インベントリの丸石");

		player.closeContainer();
		touch(helper, player, new ItemStack(Items.COBBLESTONE, 1));
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(0))), Items.COBBLESTONE), 1, "閉じたあとのピッカーの丸石");
		helper.succeed();
	}

	// ---- バンドル式（4.2.2） ----

	/** B1〜B5 と、左クリックではバニラのままになること。 */
	@GameTest
	public void bundleStyleOperations(GameTestHelper helper) {
		ServerPlayer player = player(helper);

		// B1：ピッカーを持ってシュルカーを右クリック → 登録、スロットは空
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		Slot slot = slotWith(new ItemStack(Items.DYED_SHULKER_BOX.red()));
		helper.assertTrue(!picker.getItem().overrideStackedOnOther(picker, slot, ClickAction.PRIMARY, player), "左クリックで動いた");
		helper.assertTrue(picker.getItem().overrideStackedOnOther(picker, slot, ClickAction.SECONDARY, player), "B1 が動かない");
		helper.assertTrue(PickerData.isRegistered(picker) && slot.getItem().isEmpty(), "B1 の結果が違う");

		// B5：登録済みのピッカーでシュルカーを右クリック → 何もしない
		Slot other = slotWith(new ItemStack(Items.SHULKER_BOX));
		picker.getItem().overrideStackedOnOther(picker, other, ClickAction.SECONDARY, player);
		helper.assertTrue(PickerData.getStored(picker).is(Items.DYED_SHULKER_BOX.red()) && other.getItem().is(Items.SHULKER_BOX), "B5 で入れ替わった");

		// B3：登録済みのピッカーで空きスロットを右クリック → 解除してそこに置く
		Slot empty = slotWith(ItemStack.EMPTY);
		helper.assertTrue(picker.getItem().overrideStackedOnOther(picker, empty, ClickAction.SECONDARY, player), "B3 が動かない");
		helper.assertTrue(!PickerData.isRegistered(picker) && empty.getItem().is(Items.DYED_SHULKER_BOX.red()), "B3 の結果が違う");

		// B2：シュルカーを持って未登録のピッカーを右クリック → 登録、カーソルは空
		AtomicReference<ItemStack> cursor = new AtomicReference<>(new ItemStack(Items.DYED_SHULKER_BOX.blue()));
		ItemStack onSlot = new ItemStack(ModItems.SHULKER_PICKER);
		Slot pickerSlot = slotWith(onSlot);
		helper.assertTrue(onSlot.getItem().overrideOtherStackedOnMe(onSlot, cursor.get(), pickerSlot, ClickAction.SECONDARY, player,
				SlotAccess.of(cursor::get, cursor::set)), "B2 が動かない");
		ItemStack afterB2 = pickerSlot.getItem();
		helper.assertTrue(PickerData.getStored(afterB2).is(Items.DYED_SHULKER_BOX.blue()) && cursor.get().isEmpty(), "B2 の結果が違う");

		// B4：空のカーソルで登録済みのピッカーを右クリック → 解除してカーソルへ
		helper.assertTrue(afterB2.getItem().overrideOtherStackedOnMe(afterB2, cursor.get(), pickerSlot, ClickAction.SECONDARY, player,
				SlotAccess.of(cursor::get, cursor::set)), "B4 が動かない");
		helper.assertTrue(!PickerData.isRegistered(pickerSlot.getItem()) && cursor.get().is(Items.DYED_SHULKER_BOX.blue()), "B4 の結果が違う");
		helper.succeed();
	}

	/**
	 * コマンドを打ち、コマンドが返した値を返す（打てなかったら -1）。
	 * 26.4 の Commands はディスパッチャーを外に出さないので、結果は CommandSourceStack のコールバックで受け取る。
	 */
	private static int commandResult(MinecraftServer server, String command) {
		int[] result = {-1};
		server.getCommands().performPrefixedCommand(
				server.createCommandSourceStack().withCallback((success, value) -> result[0] = value), command);
		return result[0];
	}

	private static Slot slotWith(ItemStack stack) {
		Slot slot = new Slot(new SimpleContainer(1), 0, 0, 0, Slot.Section.CONTAINER);
		slot.set(stack);
		return slot;
	}

	// ---- ホットバーへの補充（4.12） ----

	/** 最後の1個のブロックを置くと、補充がオンのピッカーから同じブロックが1スタック補充される（4.12、決定 #74）。 */
	@GameTest
	public void refillsWhenLastBlockIsPlaced(GameTestHelper helper) {
		ServerPlayer player = refillPlayer(helper);
		player.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 1));
		player.getInventory().setItem(8, refillPicker(true, new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 36)));

		placeHeldBlock(helper, player);
		HotbarRefill.endTick(helper.getLevel().getServer());

		helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(2, 1, 2));
		helper.assertValueEqual(player.getInventory().getItem(0).getCount(), 64, "補充された丸石");
		helper.assertTrue(player.getInventory().getItem(0).is(Items.COBBLESTONE), "補充されたのが丸石でない");
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(8))), Items.COBBLESTONE), 36, "ピッカーに残った丸石");
		helper.succeed();
	}

	/** 補充がオフ（既定）のピッカーからは補充しない。使い切っていなければ補充しない。 */
	@GameTest
	public void noRefillWhenOffOrNotUsedUp(GameTestHelper helper) {
		ServerPlayer player = refillPlayer(helper);
		player.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 1));
		player.getInventory().setItem(8, refillPicker(false, new ItemStack(Items.COBBLESTONE, 64)));
		placeHeldBlock(helper, player);
		HotbarRefill.endTick(helper.getLevel().getServer());
		helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "補充がオフなのに補充された");

		PickerData.setRefillsHotbar(player.getInventory().getItem(8), true);
		player.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 5));
		helper.getLevel().removeBlock(helper.absolutePos(new BlockPos(2, 1, 2)), false);
		placeHeldBlock(helper, player);
		HotbarRefill.endTick(helper.getLevel().getServer());
		helper.assertValueEqual(player.getInventory().getItem(0).getCount(), 4, "使い切っていないのに補充された");
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(8))), Items.COBBLESTONE), 64, "ピッカーの丸石");
		helper.succeed();
	}

	/** 使わずに空になった（捨てた、動かした）スロットには補充しない。 */
	@GameTest
	public void noRefillWithoutUse(GameTestHelper helper) {
		ServerPlayer player = refillPlayer(helper);
		player.getInventory().setItem(8, refillPicker(true, new ItemStack(Items.COBBLESTONE, 64)));
		player.getInventory().setItem(0, ItemStack.EMPTY);
		HotbarRefill.endTick(helper.getLevel().getServer());
		helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "使っていないのに補充された");
		helper.succeed();
	}

	/** 投げて使い切ったもの（雪玉）も補充する。自動収納を一時停止していても補充し、ほかのアイテムやコンポーネント違いは使わない。 */
	@GameTest
	public void refillsThrownItemFromPausedPicker(GameTestHelper helper) {
		ServerPlayer player = refillPlayer(helper);
		ItemStack named = new ItemStack(Items.SNOWBALL, 16);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("x"));
		ItemStack picker = refillPicker(true, named, new ItemStack(Items.DIRT, 64), new ItemStack(Items.SNOWBALL, 10));
		PickerData.setPaused(picker, true);
		player.getInventory().setItem(8, picker);
		player.getInventory().setItem(0, new ItemStack(Items.SNOWBALL, 1));

		player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		HotbarRefill.endTick(helper.getLevel().getServer());

		ItemStack held = player.getInventory().getItem(0);
		helper.assertTrue(held.is(Items.SNOWBALL) && !held.has(DataComponents.CUSTOM_NAME), "名前の無い雪玉が補充されていない: " + held);
		helper.assertValueEqual(held.getCount(), 10, "補充された雪玉");
		List<ItemStack> contents = PickerData.getContents(PickerData.getStored(player.getInventory().getItem(8)));
		helper.assertValueEqual(countIn(contents, Items.SNOWBALL), 16, "ピッカーに残った名前付きの雪玉");
		helper.assertValueEqual(countIn(contents, Items.DIRT), 64, "ピッカーの土");
		helper.succeed();
	}

	/** オフハンドで置いて使い切っても補充する。画面で開いているピッカーは使わない（4.9）。道具は補充しない。 */
	@GameTest
	public void refillOffhandSkipsOpenPickerAndTools(GameTestHelper helper) {
		ServerPlayer player = refillPlayer(helper);
		player.getInventory().setItem(0, refillPicker(true, new ItemStack(Items.TORCH, 64)));
		player.getInventory().setItem(1, refillPicker(true, new ItemStack(Items.TORCH, 20)));
		player.getInventory().setItem(Inventory.SLOT_OFFHAND, new ItemStack(Items.TORCH, 1));
		PickerMenus.openSettings(player, PickerMenuData.of(player, InteractionHand.MAIN_HAND));

		HotbarRefill.remember(player, InteractionHand.OFF_HAND);
		player.getInventory().setItem(Inventory.SLOT_OFFHAND, ItemStack.EMPTY);
		HotbarRefill.endTick(helper.getLevel().getServer());
		player.closeContainer();

		helper.assertValueEqual(player.getInventory().getItem(Inventory.SLOT_OFFHAND).getCount(), 20, "オフハンドに補充された松明");
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(0))), Items.TORCH), 64, "開いているピッカーの松明");
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(1))), Items.TORCH), 0, "ほかのピッカーの松明");

		helper.assertTrue(!HotbarRefill.isRefillable(new ItemStack(Items.DIAMOND_PICKAXE)), "道具が補充の対象になっている");
		helper.assertTrue(!HotbarRefill.isRefillable(new ItemStack(ModItems.SHULKER_PICKER)), "ピッカーが補充の対象になっている");
		helper.succeed();
	}

	/** 補充の確かめに使うプレイヤー。サバイバルで、ホットバーの 0 番を選び、(2, 1, 1) の上に立つ。 */
	private static ServerPlayer refillPlayer(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setGameMode(GameType.SURVIVAL);
		BlockPos stand = helper.absolutePos(new BlockPos(2, 1, 0));
		player.snapTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0.0F, 0.0F);
		player.getInventory().setSelectedSlot(0);
		return player;
	}

	/** 補充のオン／オフを決めた、登録済みのピッカー。 */
	private static ItemStack refillPicker(boolean refill, ItemStack... contents) {
		ItemStack picker = registeredPicker(Items.SHULKER_BOX, contents);
		PickerData.setRefillsHotbar(picker, refill);
		return picker;
	}

	/** 手に持ったブロックを (2, 0, 2) の上面に置く（(2, 1, 2) に置かれる）。 */
	private static void placeHeldBlock(GameTestHelper helper, ServerPlayer player) {
		BlockPos below = helper.absolutePos(new BlockPos(2, 0, 2));
		helper.getLevel().setBlockAndUpdate(below, Blocks.STONE.defaultBlockState());
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
	}

	// ---- 一括破壊とピッカー ----

	/** 設定 bulkBreakGatherDrops をオンにすると、一括破壊のドロップは足元に集まり、そのままピッカーの自動収納に入る（4.11.6）。 */
	@GameTest
	public void bulkBreakDropsGoIntoPicker(GameTestHelper helper) {
		boolean original = ModConfig.bulkBreakGatherDrops();
		ModConfig.setBulkBreakGatherDrops(true);
		try {
			bulkBreakIntoPicker(helper);
		} finally {
			ModConfig.setBulkBreakGatherDrops(original);
		}
	}

	/** 既定（bulkBreakGatherDrops がオフ）では、一括破壊のドロップはそれぞれのブロックの場所に落ち、足元には集まらない（4.11.6、決定 #58）。 */
	@GameTest
	public void bulkBreakDropsStayWhereBroken(GameTestHelper helper) {
		boolean original = ModConfig.bulkBreakGatherDrops();
		ModConfig.setBulkBreakGatherDrops(ModConfig.DEFAULT_BULK_BREAK_GATHER_DROPS);
		try {
			ServerLevel level = helper.getLevel();
			ServerPlayer player = player(helper);
			player.setGameMode(GameType.SURVIVAL);
			BlockPos stand = helper.absolutePos(new BlockPos(3, 1, 5));
			player.snapTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 180.0F, 0.0F);
			// 向きは頭の向きで決まる。26.4 の仮のプレイヤーは頭の向きがばらばらなので、体と同じにそろえる
			player.setYHeadRot(180.0F);
			// 足元から離れた壁（5 ブロック先）を壊す
			BlockPos origin = stand.north(5).above();
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					level.setBlockAndUpdate(origin.offset(dx, dy, 0), Blocks.STONE.defaultBlockState());
				}
			}
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
			givePicker(player);
			BulkShape plane = BulkShape.rect(3, 3, 1);
			BulkBreakState.set(player, new BulkBreakMode(true, SneakMode.PAUSE, plane, plane, plane, plane, plane));
			player.gameMode.destroyBlock(origin);
			BulkBreakState.remove(player);
			int atFeet = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(1.0)).size();
			int atWall = level.getEntitiesOfClass(ItemEntity.class, new AABB(origin).inflate(1.5)).stream()
					.mapToInt(e -> e.getItem().getCount()).sum();
			helper.assertValueEqual(atFeet, 0, "足元のアイテム");
			helper.assertValueEqual(atWall, 9, "壁の場所に落ちた丸石");
		} finally {
			ModConfig.setBulkBreakGatherDrops(original);
		}
		helper.succeed();
	}

	/**
	 * クワで育ちきった小麦を壊すと、3×3 の育ちきった小麦をまとめて収穫し、age 0 で植え直す。育ち途中の小麦は残る（4.11.9、決定 #61）。
	 * 横を向いていても水平の面になる。
	 */
	@GameTest
	public void hoeHarvestsAndReplants(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = player(helper);
		player.setGameMode(GameType.SURVIVAL);
		BlockPos stand = helper.absolutePos(new BlockPos(3, 1, 5));
		player.snapTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 180.0F, 0.0F);
		// 向きは頭の向きで決まる。26.4 の仮のプレイヤーは頭の向きがばらばらなので、体と同じにそろえる
		player.setYHeadRot(180.0F);
		BlockPos origin = stand.north(3);
		BlockState mature = Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7);
		BlockState growing = Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 3);
		BlockPos young = origin.east().north();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				BlockPos pos = origin.offset(dx, 0, dz);
				level.setBlockAndUpdate(pos.below(), Blocks.FARMLAND.defaultBlockState());
				level.setBlockAndUpdate(pos, pos.equals(young) ? growing : mature);
			}
		}
		ItemStack hoe = new ItemStack(Items.IRON_HOE);
		player.setItemInHand(InteractionHand.MAIN_HAND, hoe);
		// 起点の分の種は、ほかの作物のドロップが少なくても足りるよう、インベントリにも1つ入れておく
		player.getInventory().setItem(20, new ItemStack(Items.WHEAT_SEEDS));
		givePicker(player);
		BulkShape plane = BulkShape.rect(3, 3, 1);
		BulkBreakState.set(player, new BulkBreakMode(true, SneakMode.PAUSE, plane, plane, plane, plane, plane));
		player.gameMode.destroyBlock(origin);
		BulkBreakState.remove(player);

		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				BlockPos pos = origin.offset(dx, 0, dz);
				BlockState state = level.getBlockState(pos);
				BlockState expected = pos.equals(young) ? growing : Blocks.WHEAT.defaultBlockState();
				helper.assertTrue(state.equals(expected), "(" + dx + ", " + dz + ") が " + expected + " でない: " + state);
			}
		}
		// bulkBreakGatherDrops の設定によっては足元に集まるので、プレイヤーの位置まで含めて数える
		int wheat = level.getEntitiesOfClass(ItemEntity.class, new AABB(origin).inflate(5.0)).stream()
				.filter(e -> e.getItem().is(Items.WHEAT)).mapToInt(e -> e.getItem().getCount()).sum();
		helper.assertValueEqual(wheat, 8, "収穫した小麦");
		helper.assertValueEqual(hoe.getDamageValue(), 0, "クワの耐久値の減り（作物の硬さは 0）");
		helper.succeed();
	}

	/**
	 * 幸運 III のツルハシで 5×5 のダイヤモンド鉱石を一括破壊すると、一緒に壊したブロックにも幸運が効く（4.11.5）。
	 * 幸運が無ければ1つに1個なので、起点だけに効いても最大で 4 + 24 = 28 個。それより多ければ、一緒に壊した分にも効いている
	 * （幸運 III で 25 個とも1個ずつになる確率は 0.4^25 で、事実上落ちない）。
	 */
	@GameTest
	public void bulkBreakAppliesFortune(GameTestHelper helper) {
		ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
		pickaxe.enchant(enchantment(helper, Enchantments.FORTUNE), 3);
		int diamonds = bulkBreakWall(helper, pickaxe, Blocks.DIAMOND_ORE.defaultBlockState(), 5).getOrDefault(Items.DIAMOND, 0);
		helper.assertTrue(diamonds > 28, "幸運 III で 25 個壊したダイヤモンドが " + diamonds + " 個（29 個以上のはず）");
		helper.succeed();
	}

	/** シルクタッチのツルハシで 3×3 の石を一括破壊すると、9 個とも丸石ではなく石が落ちる（4.11.5）。 */
	@GameTest
	public void bulkBreakAppliesSilkTouch(GameTestHelper helper) {
		ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
		pickaxe.enchant(enchantment(helper, Enchantments.SILK_TOUCH), 1);
		Map<Item, Integer> drops = bulkBreakWall(helper, pickaxe, Blocks.STONE.defaultBlockState(), 3);
		helper.assertValueEqual(drops.getOrDefault(Items.STONE, 0), 9, "落ちた石");
		helper.assertValueEqual(drops.getOrDefault(Items.COBBLESTONE, 0), 0, "落ちた丸石");
		helper.succeed();
	}

	private static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}

	/**
	 * 北を向いたサバイバルのプレイヤーの前に size×size の壁を作り、その道具で真ん中を一括破壊する。落ちたアイテムを種類ごとに数えて返す。
	 * ドロップは壊した場所に落とす（bulkBreakGatherDrops を既定のオフにする）。
	 */
	private static Map<Item, Integer> bulkBreakWall(GameTestHelper helper, ItemStack tool, BlockState wall, int size) {
		boolean original = ModConfig.bulkBreakGatherDrops();
		ModConfig.setBulkBreakGatherDrops(ModConfig.DEFAULT_BULK_BREAK_GATHER_DROPS);
		try {
			ServerLevel level = helper.getLevel();
			ServerPlayer player = player(helper);
			player.setGameMode(GameType.SURVIVAL);
			BlockPos stand = helper.absolutePos(new BlockPos(3, 1, 5));
			player.snapTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 180.0F, 0.0F);
			// 向きは頭の向きで決まる。26.4 の仮のプレイヤーは頭の向きがばらばらなので、体と同じにそろえる
			player.setYHeadRot(180.0F);
			int half = size / 2;
			BlockPos origin = stand.north(4).above(half);
			for (int dx = -half; dx <= half; dx++) {
				for (int dy = -half; dy <= half; dy++) {
					level.setBlockAndUpdate(origin.offset(dx, dy, 0), wall);
				}
			}
			player.setItemInHand(InteractionHand.MAIN_HAND, tool);
			givePicker(player);
			BulkShape plane = BulkShape.rect(size, size, 1);
			BulkBreakState.set(player, new BulkBreakMode(true, SneakMode.PAUSE, plane, plane, plane, plane, plane));
			player.gameMode.destroyBlock(origin);
			BulkBreakState.remove(player);
			for (int dx = -half; dx <= half; dx++) {
				for (int dy = -half; dy <= half; dy++) {
					BlockPos pos = origin.offset(dx, dy, 0);
					helper.assertTrue(level.getBlockState(pos).isAir(), pos + " が壊れていない: " + level.getBlockState(pos));
				}
			}
			Map<Item, Integer> drops = new HashMap<>();
			for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(origin).inflate(size + 3.0))) {
				drops.merge(entity.getItem().getItem(), entity.getItem().getCount(), Integer::sum);
			}
			return drops;
		} finally {
			ModConfig.setBulkBreakGatherDrops(original);
		}
	}

	/** ハサミのつながりで、つながった白い羊毛をまとめて壊し、羊毛が落ちる。となりの赤い羊毛と石は残る（決定 #67）。 */
	@GameTest
	public void shearsBreakConnectedWool(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = player(helper);
		player.setGameMode(GameType.SURVIVAL);
		BlockPos stand = helper.absolutePos(new BlockPos(3, 1, 5));
		player.snapTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 180.0F, 0.0F);
		// 向きは頭の向きで決まる。26.4 の仮のプレイヤーは頭の向きがばらばらなので、体と同じにそろえる
		player.setYHeadRot(180.0F);
		BlockPos origin = stand.north(2).above();
		List<BlockPos> wool = List.of(origin, origin.above(), origin.east(), origin.west());
		for (BlockPos pos : wool) {
			level.setBlockAndUpdate(pos, Blocks.WOOL.white().defaultBlockState());
		}
		level.setBlockAndUpdate(origin.east(2), Blocks.WOOL.red().defaultBlockState());
		level.setBlockAndUpdate(origin.west(2), Blocks.STONE.defaultBlockState());
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
		givePicker(player);
		BulkShape connected = BulkShape.connected();
		BulkBreakState.set(player, new BulkBreakMode(true, SneakMode.PAUSE, connected, connected, connected, connected, connected));
		player.gameMode.destroyBlock(origin);
		BulkBreakState.remove(player);

		for (BlockPos pos : wool) {
			helper.assertTrue(level.getBlockState(pos).isAir(), pos + " の羊毛が壊れていない: " + level.getBlockState(pos));
		}
		helper.assertTrue(level.getBlockState(origin.east(2)).is(Blocks.WOOL.red()), "赤い羊毛は残る");
		helper.assertTrue(level.getBlockState(origin.west(2)).is(Blocks.STONE), "石は残る");
		int dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(origin).inflate(5.0)).stream()
				.filter(e -> e.getItem().is(Items.WOOL.white())).mapToInt(e -> e.getItem().getCount()).sum();
		helper.assertValueEqual(dropped, wool.size(), "落ちた白い羊毛");
		helper.succeed();
	}

	/** クワのつながりで、つながったオークの葉をまとめて壊す。となりの作物と原木は残る（決定 #62）。 */
	@GameTest
	public void hoeBreaksConnectedLeaves(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = player(helper);
		player.setGameMode(GameType.SURVIVAL);
		BlockPos stand = helper.absolutePos(new BlockPos(3, 1, 5));
		player.snapTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 180.0F, 0.0F);
		// 向きは頭の向きで決まる。26.4 の仮のプレイヤーは頭の向きがばらばらなので、体と同じにそろえる
		player.setYHeadRot(180.0F);
		BlockPos origin = stand.north(2).above();
		BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		List<BlockPos> leafPositions = List.of(origin, origin.above(), origin.east(), origin.east().above(), origin.west());
		for (BlockPos pos : leafPositions) {
			level.setBlockAndUpdate(pos, leaves);
		}
		level.setBlockAndUpdate(origin.west(2), Blocks.OAK_LOG.defaultBlockState());
		BlockPos crop = origin.east(2);
		level.setBlockAndUpdate(crop.below(), Blocks.FARMLAND.defaultBlockState());
		BlockState mature = Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7);
		level.setBlockAndUpdate(crop, mature);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_HOE));
		givePicker(player);
		BulkShape connected = BulkShape.connected();
		BulkBreakState.set(player, new BulkBreakMode(true, SneakMode.PAUSE, connected, connected, connected, connected, connected));
		player.gameMode.destroyBlock(origin);
		BulkBreakState.remove(player);

		for (BlockPos pos : leafPositions) {
			helper.assertTrue(level.getBlockState(pos).isAir(), pos + " の葉が壊れていない: " + level.getBlockState(pos));
		}
		helper.assertTrue(level.getBlockState(origin.west(2)).is(Blocks.OAK_LOG), "原木は残る");
		helper.assertTrue(level.getBlockState(crop).equals(mature), "作物は残る");
		helper.succeed();
	}

	/**
	 * ピッカーの条件（4.11.3 の 3、決定 #66）。既定ではピッカーが無いと1つだけ壊す。未登録のピッカーでもオフハンドのピッカーでも一括で壊す。
	 * bulkBreakRequirePicker をオフにすると、ピッカーが無くても一括で壊す。
	 */
	@GameTest
	public void bulkBreakNeedsPicker(GameTestHelper helper) {
		boolean original = ModConfig.bulkBreakRequirePicker();
		ModConfig.setBulkBreakRequirePicker(ModConfig.DEFAULT_BULK_BREAK_REQUIRE_PICKER);
		try {
			ServerLevel level = helper.getLevel();
			ServerPlayer player = player(helper);
			player.setGameMode(GameType.SURVIVAL);
			BlockPos stand = helper.absolutePos(new BlockPos(3, 1, 5));
			player.snapTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 180.0F, 0.0F);
			// 向きは頭の向きで決まる。26.4 の仮のプレイヤーは頭の向きがばらばらなので、体と同じにそろえる
			player.setYHeadRot(180.0F);
			BlockPos origin = stand.north(2).above();
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
			BulkShape plane = BulkShape.rect(3, 3, 1);
			BulkBreakState.set(player, new BulkBreakMode(true, SneakMode.PAUSE, plane, plane, plane, plane, plane));

			// ピッカーが無い：起点だけ
			helper.assertValueEqual(breakWall(level, player, origin), 8, "ピッカーが無いときに残った数");
			// 未登録のピッカーがインベントリ（メイン）にある：一括
			player.getInventory().setItem(20, new ItemStack(ModItems.SHULKER_PICKER));
			helper.assertValueEqual(breakWall(level, player, origin), 0, "未登録のピッカーがあるときに残った数");
			// オフハンドの登録済みのピッカー：一括
			player.getInventory().setItem(20, ItemStack.EMPTY);
			player.setItemInHand(InteractionHand.OFF_HAND, registeredPicker(Items.SHULKER_BOX));
			helper.assertValueEqual(breakWall(level, player, origin), 0, "オフハンドにピッカーがあるときに残った数");
			// 設定でピッカーを求めない：ピッカーが無くても一括
			player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			ModConfig.setBulkBreakRequirePicker(false);
			helper.assertValueEqual(breakWall(level, player, origin), 0, "設定がオフでピッカーが無いときに残った数");
			BulkBreakState.remove(player);
		} finally {
			ModConfig.setBulkBreakRequirePicker(original);
		}
		helper.succeed();
	}

	/** 3×3 の石の壁を作って起点を壊し、残った石の数を返す。 */
	private static int breakWall(ServerLevel level, ServerPlayer player, BlockPos origin) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				level.setBlockAndUpdate(origin.offset(dx, dy, 0), Blocks.STONE.defaultBlockState());
			}
		}
		player.gameMode.destroyBlock(origin);
		int left = 0;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				if (!level.getBlockState(origin.offset(dx, dy, 0)).isAir()) {
					left++;
				}
			}
		}
		return left;
	}

	/** 一括破壊の条件（決定 #66）を満たすよう、未登録のピッカーをインベントリに入れる。 */
	private static void givePicker(ServerPlayer player) {
		player.getInventory().setItem(35, new ItemStack(ModItems.SHULKER_PICKER));
	}

	private void bulkBreakIntoPicker(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = player(helper);
		player.setGameMode(GameType.SURVIVAL);
		BlockPos stand = helper.absolutePos(new BlockPos(3, 1, 5));
		player.snapTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 180.0F, 0.0F);
		// 向きは頭の向きで決まる。26.4 の仮のプレイヤーは頭の向きがばらばらなので、体と同じにそろえる
		player.setYHeadRot(180.0F);
		BlockPos origin = stand.north(2).above();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				level.setBlockAndUpdate(origin.offset(dx, dy, 0), Blocks.STONE.defaultBlockState());
			}
		}
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
		ItemStack picker = registeredPicker(Items.SHULKER_BOX);
		PickerData.setFilter(picker, List.of(new ItemStack(Items.COBBLESTONE)));
		player.getInventory().setItem(8, picker);
		BulkShape plane = BulkShape.rect(3, 3, 1);
		BulkBreakState.set(player, new BulkBreakMode(true, SneakMode.PAUSE, plane, plane, plane, plane, plane));

		player.gameMode.destroyBlock(origin);
		// 足元に集まったアイテムに触れる（本物のプレイヤーなら次のティックで触れる）
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(1.0))) {
			item.playerTouch(player);
		}
		BulkBreakState.remove(player);
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(8))), Items.COBBLESTONE), 9, "ピッカーの丸石");
		helper.assertValueEqual(countInInventory(player, Items.COBBLESTONE), 0, "インベントリの丸石");
		helper.succeed();
	}

	// ---- 登録できないとき（設計書 4.3.1、5.3、決定 #17・#21・#34・#42） ----

	/** ロック付き・開いている途中・登録済みのピッカー入り（じかに・バンドルの中）のシュルカーは登録せず、ブロックも中身もそのまま残る。 */
	@GameTest
	public void registerFromBlockRefusals(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = player(helper);

		// ロック付き
		ItemStack lockedItem = new ItemStack(Items.SHULKER_BOX);
		lockedItem.set(DataComponents.LOCK, new LockCode(ItemPredicate.Builder.item().of(BuiltInRegistries.ITEM, Items.DIAMOND).build()));
		assertRefused(helper, player, new BlockPos(1, 1, 1), "ロック付き", box -> box.applyComponentsFromItemStack(lockedItem));
		// 開いている途中（開閉アニメーション中）
		assertRefused(helper, player, new BlockPos(3, 1, 1), "開いている途中", box -> box.triggerEvent(1, 1));
		// 登録済みのピッカーがじかに入っている
		assertRefused(helper, player, new BlockPos(5, 1, 1), "登録済みのピッカー入り",
				box -> box.setItem(5, registeredPicker(Items.SHULKER_BOX, new ItemStack(Items.EMERALD))));
		// 登録済みのピッカーがバンドルの中にある
		ItemStack bundle = new ItemStack(Items.BUNDLE);
		bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(
				ItemStackTemplate.fromNonEmptyStack(registeredPicker(Items.SHULKER_BOX), 1))));
		assertRefused(helper, player, new BlockPos(1, 1, 3), "バンドルの中に登録済みのピッカー", box -> box.setItem(5, bundle));

		// ルートテーブル付き（中身を読むと中身が作られるので、ルートテーブルが残っているかを見る）
		BlockPos lootPos = new BlockPos(3, 1, 3);
		helper.setBlock(lootPos, Blocks.SHULKER_BOX);
		BlockPos lootAbs = helper.absolutePos(lootPos);
		ShulkerBoxBlockEntity lootBox = (ShulkerBoxBlockEntity) level.getBlockEntity(lootAbs);
		lootBox.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		player.setItemInHand(InteractionHand.MAIN_HAND, picker);
		PickerBlockInteraction.interact(player, level, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(lootAbs), Direction.UP, lootAbs, false));
		helper.assertBlockPresent(Blocks.SHULKER_BOX, lootPos);
		helper.assertTrue(!PickerData.isRegistered(player.getMainHandItem()), "ルートテーブル付きが登録された");
		helper.assertTrue(lootBox.getLootTable() != null, "ルートテーブルが消えた");

		// 未登録のピッカーが入っているだけなら登録できる（決定 #42）
		BlockPos okPos = new BlockPos(5, 1, 3);
		helper.setBlock(okPos, Blocks.SHULKER_BOX);
		BlockPos okAbs = helper.absolutePos(okPos);
		((ShulkerBoxBlockEntity) level.getBlockEntity(okAbs)).setItem(0, new ItemStack(ModItems.SHULKER_PICKER));
		ItemStack okPicker = new ItemStack(ModItems.SHULKER_PICKER);
		player.setItemInHand(InteractionHand.MAIN_HAND, okPicker);
		PickerBlockInteraction.interact(player, level, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(okAbs), Direction.UP, okAbs, false));
		helper.assertBlockPresent(Blocks.AIR, okPos);
		helper.assertTrue(PickerData.isRegistered(okPicker), "未登録のピッカー入りのシュルカーが登録されない");
		helper.assertTrue(PickerData.getContents(PickerData.getStored(okPicker)).get(0).is(ModItems.SHULKER_PICKER), "中の未登録のピッカーが消えた");

		// 登録済みのピッカーではブロックに触れても何も変わらない
		BlockPos againPos = new BlockPos(1, 1, 5);
		helper.setBlock(againPos, Blocks.SHULKER_BOX);
		BlockPos againAbs = helper.absolutePos(againPos);
		ItemStack registered = registeredPicker(Items.DYED_SHULKER_BOX.red(), new ItemStack(Items.DIAMOND, 2));
		player.setItemInHand(InteractionHand.MAIN_HAND, registered);
		PickerBlockInteraction.interact(player, level, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(againAbs), Direction.UP, againAbs, false));
		helper.assertBlockPresent(Blocks.SHULKER_BOX, againPos);
		helper.assertTrue(PickerData.getStored(registered).is(Items.DYED_SHULKER_BOX.red()), "登録済みのピッカーの登録が変わった");
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(registered)), Items.DIAMOND), 2, "登録済みのピッカーの中身");
		helper.succeed();
	}

	/**
	 * 共通の判定（4.3、5.3）：シュルカーでない・ルートテーブル付き（ロックより先に見る）・ロック付き・登録済みのピッカー・
	 * 登録済みのピッカー入りのシュルカーははじき、色付きや中身（バンドル・未登録のピッカーを含む）のあるシュルカーは通す。
	 * タグを使うので、単体テストではなくここで確かめる。
	 */
	@GameTest
	public void registrationCheckWithPickers(GameTestHelper helper) {
		for (ItemStack other : List.of(ItemStack.EMPTY, new ItemStack(Items.DIAMOND), new ItemStack(Items.CHEST), new ItemStack(Items.BUNDLE))) {
			helper.assertValueEqual(PickerRegistration.checkShulker(other), Optional.of(PickerRegistration.Reject.NOT_SHULKER), "シュルカーでない " + other);
		}
		for (Item color : List.of(Items.DYED_SHULKER_BOX.red(), Items.DYED_SHULKER_BOX.black())) {
			helper.assertValueEqual(PickerRegistration.checkShulker(new ItemStack(color)), Optional.empty(), "色付きのシュルカー " + color);
		}
		LockCode lock = new LockCode(ItemPredicate.Builder.item().of(BuiltInRegistries.ITEM, Items.DIAMOND).build());
		ItemStack looted = new ItemStack(Items.SHULKER_BOX);
		looted.set(DataComponents.CONTAINER_LOOT, new SeededContainerLoot(BuiltInLootTables.SIMPLE_DUNGEON, 1L));
		helper.assertValueEqual(PickerRegistration.checkShulker(looted), Optional.of(PickerRegistration.Reject.LOOT_TABLE), "ルートテーブル付き");
		ItemStack locked = new ItemStack(Items.SHULKER_BOX);
		locked.set(DataComponents.LOCK, lock);
		helper.assertValueEqual(PickerRegistration.checkShulker(locked), Optional.of(PickerRegistration.Reject.LOCKED), "ロック付き");
		looted.set(DataComponents.LOCK, lock);
		helper.assertValueEqual(PickerRegistration.checkShulker(looted), Optional.of(PickerRegistration.Reject.LOOT_TABLE), "ルートテーブルとロックの両方");
		ItemStack bundle = new ItemStack(Items.BUNDLE);
		bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIAMOND), 1))));
		ItemStack withItems = new ItemStack(Items.SHULKER_BOX);
		PickerData.setContents(withItems, slots(new ItemStack(Items.COBBLESTONE, 64), bundle));
		helper.assertValueEqual(PickerRegistration.checkShulker(withItems), Optional.empty(), "中身とバンドルのあるシュルカー");

		ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
		helper.assertValueEqual(PickerRegistration.check(registeredPicker(Items.SHULKER_BOX), shulker),
				Optional.of(PickerRegistration.Reject.ALREADY_REGISTERED), "登録済みのピッカー");
		helper.assertValueEqual(PickerRegistration.check(new ItemStack(ModItems.SHULKER_PICKER), shulker), Optional.empty(), "未登録のピッカーと空のシュルカー");

		ItemStack withRegistered = new ItemStack(Items.SHULKER_BOX);
		PickerData.setContents(withRegistered, slots(registeredPicker(Items.SHULKER_BOX)));
		helper.assertValueEqual(PickerRegistration.checkShulker(withRegistered), Optional.of(PickerRegistration.Reject.CONTAINS_PICKER),
				"登録済みのピッカー入り");
		ItemStack withUnregistered = new ItemStack(Items.SHULKER_BOX);
		PickerData.setContents(withUnregistered, slots(new ItemStack(ModItems.SHULKER_PICKER)));
		helper.assertValueEqual(PickerRegistration.checkShulker(withUnregistered), Optional.empty(), "未登録のピッカー入り");
		helper.succeed();
	}

	// ---- 見本のパケット（設計書 4.6.5、8章） ----

	/** SetFilterSamplePayload は、開いている設定画面の番号が合い、見本スロットの範囲の中の時だけ見本を置く。 */
	@GameTest
	public void filterSamplePayloadIsChecked(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getInventory().setSelectedSlot(0);
		player.getInventory().setItem(0, new ItemStack(ModItems.SHULKER_PICKER));
		Holder<Item> diamond = Items.DIAMOND.builtInRegistryHolder();
		ServerPlayNetworking.Context context = contextOf(player);

		// 画面を開いていない
		SetFilterSamplePayload.handle(new SetFilterSamplePayload(0, 0, diamond), context);
		helper.assertTrue(PickerData.getFilter(player.getInventory().getItem(0)).stream().allMatch(ItemStack::isEmpty), "画面を開いていないのに見本が入った");

		PickerMenus.openSettings(player, PickerMenuData.of(player, InteractionHand.MAIN_HAND));
		helper.assertTrue(player.containerMenu instanceof ShulkerPickerMenu, "設定画面が開かない");
		int id = player.containerMenu.containerId;
		// 番号が違う
		SetFilterSamplePayload.handle(new SetFilterSamplePayload(id + 1, 0, diamond), context);
		// 範囲の外
		SetFilterSamplePayload.handle(new SetFilterSamplePayload(id, -1, diamond), context);
		SetFilterSamplePayload.handle(new SetFilterSamplePayload(id, PickerData.FILTER_SIZE, diamond), context);
		// 空気
		SetFilterSamplePayload.handle(new SetFilterSamplePayload(id, 1, Items.AIR.builtInRegistryHolder()), context);
		player.containerMenu.broadcastChanges();
		helper.assertTrue(PickerData.getFilter(player.getInventory().getItem(0)).stream().allMatch(ItemStack::isEmpty),
				"正しくないパケットで見本が入った: " + PickerData.getFilter(player.getInventory().getItem(0)));

		// 正しいパケット
		SetFilterSamplePayload.handle(new SetFilterSamplePayload(id, 2, diamond), context);
		player.containerMenu.broadcastChanges();
		List<ItemStack> filter = PickerData.getFilter(player.getInventory().getItem(0));
		helper.assertTrue(filter.get(2).is(Items.DIAMOND) && filter.get(2).getCount() == 1, "見本が入らない: " + filter);
		// 同じアイテムを別のスロットへ（重複は置けない）
		SetFilterSamplePayload.handle(new SetFilterSamplePayload(id, 3, diamond), context);
		player.containerMenu.broadcastChanges();
		helper.assertTrue(PickerData.getFilter(player.getInventory().getItem(0)).get(3).isEmpty(), "重複した見本がパケットで置けた");

		// タグの見本：代表のアイテムにタグが付く。同じタグは重複。サーバーに無いタグは置かない。タグとアイテムは別物（決定 #70）
		SetFilterSamplePayload.handle(new SetFilterSamplePayload(id, 4, diamond, Optional.of(ItemTags.LOGS)), context);
		SetFilterSamplePayload.handle(new SetFilterSamplePayload(id, 5, diamond, Optional.of(ItemTags.LOGS)), context);
		SetFilterSamplePayload.handle(new SetFilterSamplePayload(id, 6, diamond,
				Optional.of(TagKey.create(Registries.ITEM, AkShulkerPicker.id("no_such_tag")))), context);
		SetFilterSamplePayload.handle(new SetFilterSamplePayload(id, 7, Items.OAK_LOG.builtInRegistryHolder()), context);
		player.containerMenu.broadcastChanges();
		filter = PickerData.getFilter(player.getInventory().getItem(0));
		helper.assertTrue(ItemTags.LOGS.equals(PickerFilter.tagOf(filter.get(4))) && filter.get(4).is(ItemTags.LOGS),
				"タグの見本が入らない: " + filter);
		helper.assertTrue(filter.get(5).isEmpty(), "同じタグが重複して置けた: " + filter);
		helper.assertTrue(filter.get(6).isEmpty(), "無いタグが置けた: " + filter);
		helper.assertTrue(filter.get(7).is(Items.OAK_LOG) && PickerFilter.tagOf(filter.get(7)) == null, "タグと同じアイテムが置けない: " + filter);

		// 観戦モードの判定は確かめない（GameTest の仮のプレイヤーはゲームモードを変えられず、いつもクリエイティブ）
		player.closeContainer();
		helper.succeed();
	}

	// ---- 燃えたとき（設計書 9章、決定 #15） ----

	/** 登録済みのピッカーが燃えると、中身だけがその場に落ち、ピッカーとシュルカーは残らない。 */
	@GameTest
	public void burningPickerDropsOnlyContents(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos abs = helper.absolutePos(new BlockPos(2, 2, 2));
		ItemStack picker = registeredPicker(Items.SHULKER_BOX, new ItemStack(Items.DIAMOND, 5), ItemStack.EMPTY, new ItemStack(Items.EMERALD, 3));
		ItemEntity entity = new ItemEntity(level, abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, picker);
		entity.setNoPickUpDelay();
		level.addFreshEntity(entity);
		entity.hurtServer(level, level.damageSources().inFire(), 100.0F);

		helper.assertTrue(entity.isRemoved(), "燃えたピッカーが残っている");
		List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(3), e -> !e.isRemoved());
		List<ItemStack> stacks = drops.stream().map(ItemEntity::getItem).toList();
		helper.assertValueEqual(countIn(stacks, Items.DIAMOND), 5, "落ちたダイヤ");
		helper.assertValueEqual(countIn(stacks, Items.EMERALD), 3, "落ちたエメラルド");
		helper.assertValueEqual(countIn(stacks, ModItems.SHULKER_PICKER) + countIn(stacks, Items.SHULKER_BOX), 0, "落ちたピッカーかシュルカー（複製）");
		drops.forEach(ItemEntity::discard);
		helper.succeed();
	}

	// ---- 設定（設計書 5.4、決定 #27・#28） ----

	/** enabled = false なら自動収納しない。設定を戻せばまた入る。 */
	@GameTest
	public void disabledConfigStopsCollecting(GameTestHelper helper) throws IOException {
		Path backup = Files.createTempFile("ak_shulker_picker", ".json");
		Path disabled = Files.createTempFile("ak_shulker_picker_off", ".json");
		ModConfig.save(backup);
		try {
			Files.writeString(disabled, "{\"enabled\": false}");
			helper.assertValueEqual(ModConfig.load(disabled), ModConfig.LoadResult.LOADED, "設定の読み込み");
			helper.assertTrue(!ModConfig.enabled(), "enabled が false にならない");
			helper.assertValueEqual(ServerConfigPayload.current().enabled(), false, "送る設定の enabled");

			ServerPlayer player = player(helper);
			ItemStack picker = registeredPicker(Items.SHULKER_BOX);
			player.getInventory().setItem(0, picker);
			touch(helper, player, new ItemStack(Items.COBBLESTONE, 10));
			helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(0))), Items.COBBLESTONE), 0,
					"止めているのにピッカーに入った");
			helper.assertValueEqual(countInInventory(player, Items.COBBLESTONE), 10, "インベントリの丸石");

			ModConfig.load(backup);
			touch(helper, player, new ItemStack(Items.COBBLESTONE, 4));
			helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(player.getInventory().getItem(0))), Items.COBBLESTONE), 4,
					"設定を戻してもピッカーに入らない");
		} finally {
			ModConfig.load(backup);
			Files.deleteIfExists(backup);
			Files.deleteIfExists(disabled);
		}
		helper.succeed();
	}

	/** /ak_shulker_picker reload：ファイルを読み直す。壊れたファイルなら既定値で動かし、失敗を返し、ファイルは上書きしない。 */
	@GameTest
	public void reloadCommand(GameTestHelper helper) throws IOException {
		MinecraftServer server = helper.getLevel().getServer();
		Path path = ModConfig.path();
		boolean existed = Files.exists(path);
		String original = existed ? Files.readString(path, StandardCharsets.UTF_8) : null;
		try {
			Files.writeString(path, "{\"enabled\": false, \"matchComponents\": true}", StandardCharsets.UTF_8);
			int ok = commandResult(server, AkShulkerPicker.MOD_ID + " reload");
			helper.assertValueEqual(ok, 1, "reload の結果");
			helper.assertTrue(!ModConfig.enabled() && ModConfig.matchComponents(), "reload で読み直されない");

			String broken = "{ this is not json";
			Files.writeString(path, broken, StandardCharsets.UTF_8);
			int failed = commandResult(server, AkShulkerPicker.MOD_ID + " reload");
			helper.assertValueEqual(failed, 0, "壊れたファイルの reload の結果");
			helper.assertTrue(ModConfig.enabled() == ModConfig.DEFAULT_ENABLED && ModConfig.matchComponents() == ModConfig.DEFAULT_MATCH_COMPONENTS,
					"壊れたファイルで既定値に戻らない");
			helper.assertValueEqual(Files.readString(path, StandardCharsets.UTF_8), broken, "壊れたファイルが上書きされた");
		} finally {
			if (existed) {
				Files.writeString(path, original, StandardCharsets.UTF_8);
			} else {
				Files.deleteIfExists(path);
			}
			ModConfig.load();
		}
		helper.succeed();
	}

	/** ブロックを置いて手を加え、未登録のピッカーで右クリックしても登録されず、ブロックと中身がそのまま残ることを確かめる。 */
	private static void assertRefused(GameTestHelper helper, ServerPlayer player, BlockPos pos, String what,
			java.util.function.Consumer<ShulkerBoxBlockEntity> setup) {
		helper.setBlock(pos, Blocks.SHULKER_BOX);
		BlockPos abs = helper.absolutePos(pos);
		ShulkerBoxBlockEntity box = (ShulkerBoxBlockEntity) helper.getLevel().getBlockEntity(abs);
		// 先に手を加える（コンポーネントを当てると中身が入れ替わるので）
		setup.accept(box);
		box.setItem(0, new ItemStack(Items.DIAMOND, 7));
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		player.setItemInHand(InteractionHand.MAIN_HAND, picker);
		PickerBlockInteraction.interact(player, helper.getLevel(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
		helper.assertBlockPresent(Blocks.SHULKER_BOX, pos);
		helper.assertTrue(!PickerData.isRegistered(player.getMainHandItem()), what + "のシュルカーが登録された");
		helper.assertValueEqual(box.getItem(0).getCount(), 7, what + "のシュルカーのダイヤ");
		helper.assertValueEqual(countItemEntities(helper, abs), 0, what + "で落ちたアイテム");
	}

	private static List<ItemStack> slots(ItemStack... contents) {
		List<ItemStack> list = new ArrayList<>();
		for (int i = 0; i < PickerData.SHULKER_SIZE; i++) {
			list.add(i < contents.length ? contents[i] : ItemStack.EMPTY);
		}
		return list;
	}

	private static ServerPlayNetworking.Context contextOf(ServerPlayer player) {
		return new ServerPlayNetworking.Context() {
			@Override
			public MinecraftServer server() {
				return player.level().getServer();
			}

			@Override
			public ServerPlayer player() {
				return player;
			}

			@Override
			public PacketSender responseSender() {
				throw new UnsupportedOperationException("not used in tests");
			}
		};
	}

	// ---- ワールドでの操作の残り（W3・W4・W5・W6。設計書 4.2.1、4.4、9章） ----

	/** W3：空中か、何も起きないブロックを右クリックすると設定画面が開く。未登録でも登録済みでも同じで、登録状態は変わらない。 */
	@GameTest
	public void useOpensSettings(GameTestHelper helper) {
		BlockPos stone = new BlockPos(2, 1, 2);
		helper.setBlock(stone, Blocks.STONE);
		BlockPos abs = helper.absolutePos(stone);
		for (ItemStack picker : List.of(new ItemStack(ModItems.SHULKER_PICKER), registeredPicker(Items.SHULKER_BOX))) {
			boolean registered = PickerData.isRegistered(picker);
			String what = registered ? "登録済み" : "未登録";
			ServerPlayer player = player(helper);
			player.setItemInHand(InteractionHand.MAIN_HAND, picker);
			// 何も起きないブロックでは、ピッカーはブロックの操作をせず（PASS）、バニラが use を呼ぶ
			InteractionResult onBlock = PickerBlockInteraction.interact(player, helper.getLevel(), InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));
			helper.assertValueEqual(onBlock, InteractionResult.PASS, what + "：石への右クリックの結果");
			InteractionResult result = picker.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
			helper.assertTrue(result.consumesAction(), what + "：右クリックが使われない: " + result);
			helper.assertTrue(player.containerMenu instanceof ShulkerPickerMenu, what + "：設定画面が開かない");
			player.closeContainer();
			helper.assertValueEqual(PickerData.isRegistered(player.getMainHandItem()), registered, what + "：開いただけで登録状態が変わった");
		}
		helper.assertBlockPresent(Blocks.STONE, stone);
		helper.succeed();
	}

	/** W6：未登録のピッカーで Shift+右クリックしても、ブロックの面でも空中でも何もしない。 */
	@GameTest
	public void shiftUseWithUnregisteredDoesNothing(GameTestHelper helper) {
		BlockPos ground = new BlockPos(2, 1, 2);
		helper.setBlock(ground, Blocks.STONE);
		BlockPos abs = helper.absolutePos(ground);
		ServerPlayer player = player(helper);
		player.setShiftKeyDown(true);
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		player.setItemInHand(InteractionHand.MAIN_HAND, picker);

		InteractionResult onBlock = PickerBlockInteraction.interact(player, helper.getLevel(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));
		helper.assertValueEqual(onBlock, InteractionResult.PASS, "ブロックの面への Shift+右クリックの結果");
		InteractionResult inAir = picker.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		helper.assertValueEqual(inAir, InteractionResult.PASS, "空中への Shift+右クリックの結果");

		helper.assertBlockPresent(Blocks.AIR, ground.above());
		helper.assertTrue(player.containerMenu == player.inventoryMenu, "画面が開いた");
		helper.assertTrue(player.getMainHandItem().is(ModItems.SHULKER_PICKER) && !PickerData.isRegistered(player.getMainHandItem()),
				"手のピッカーが変わった: " + player.getMainHandItem());
		helper.assertValueEqual(countItemEntities(helper, abs), 0, "落ちたアイテム");
		helper.succeed();
	}

	/** W4：置けない面（上がふさがっている）では、解除してインベントリへ戻す（4.4.1、9章）。 */
	@GameTest
	public void placeBlockedReturnsToInventory(GameTestHelper helper) {
		BlockPos ground = new BlockPos(2, 1, 2);
		helper.setBlock(ground, Blocks.STONE);
		helper.setBlock(ground.above(), Blocks.STONE);
		BlockPos abs = helper.absolutePos(ground);
		ServerPlayer player = player(helper);
		player.setShiftKeyDown(true);
		ItemStack picker = registeredPicker(Items.DYED_SHULKER_BOX.blue(), new ItemStack(Items.DIAMOND, 3));
		player.setItemInHand(InteractionHand.MAIN_HAND, picker);
		PickerBlockInteraction.interact(player, helper.getLevel(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));

		helper.assertBlockPresent(Blocks.STONE, ground.above());
		helper.assertTrue(!PickerData.isRegistered(picker), "解除されていない");
		int slot = findSlot(player, Items.DYED_SHULKER_BOX.blue());
		helper.assertTrue(slot >= 0, "シュルカーがインベントリに無い");
		helper.assertValueEqual(countIn(PickerData.getContents(player.getInventory().getItem(slot)), Items.DIAMOND), 3, "戻したシュルカーの中身");
		helper.assertValueEqual(countItemEntities(helper, abs), 0, "落ちたアイテム");
		helper.succeed();
	}

	/** W4：置けず、インベントリも満杯なら、足元にドロップする。消えない（4.4.1、9章）。 */
	@GameTest
	public void placeBlockedDropsWhenInventoryFull(GameTestHelper helper) {
		BlockPos ground = new BlockPos(2, 1, 2);
		helper.setBlock(ground, Blocks.STONE);
		helper.setBlock(ground.above(), Blocks.STONE);
		BlockPos abs = helper.absolutePos(ground);
		ServerPlayer player = player(helper);
		player.setGameMode(GameType.SURVIVAL);
		player.setShiftKeyDown(true);
		fillInventory(helper, player);
		ItemStack picker = registeredPicker(Items.DYED_SHULKER_BOX.blue(), new ItemStack(Items.DIAMOND, 3));
		player.setItemInHand(InteractionHand.MAIN_HAND, picker);
		PickerBlockInteraction.interact(player, helper.getLevel(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));

		helper.assertTrue(!PickerData.isRegistered(picker), "解除されていない");
		assertDroppedShulker(helper, player, Items.DYED_SHULKER_BOX.blue(), Items.DIAMOND, 3, "W4");
		helper.succeed();
	}

	/** W5：インベントリが満杯なら、足元にドロップする。消えない（4.4.2、9章）。 */
	@GameTest
	public void returnToInventoryDropsWhenFull(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setGameMode(GameType.SURVIVAL);
		player.setShiftKeyDown(true);
		fillInventory(helper, player);
		ItemStack picker = registeredPicker(Items.DYED_SHULKER_BOX.green(), new ItemStack(Items.EMERALD, 5));
		player.setItemInHand(InteractionHand.MAIN_HAND, picker);
		picker.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

		helper.assertTrue(!PickerData.isRegistered(picker), "解除されていない");
		assertDroppedShulker(helper, player, Items.DYED_SHULKER_BOX.green(), Items.EMERALD, 5, "W5");
		helper.succeed();
	}

	/** クリエイティブでも、インベントリが満杯のときに返したシュルカーが消えない（W4・W5。9章）。 */
	@GameTest
	public void creativeFullInventoryKeepsShulker(GameTestHelper helper) {
		BlockPos ground = new BlockPos(2, 1, 2);
		helper.setBlock(ground, Blocks.STONE);
		helper.setBlock(ground.above(), Blocks.STONE);
		BlockPos abs = helper.absolutePos(ground);

		ServerPlayer w5 = player(helper);
		w5.setGameMode(GameType.CREATIVE);
		w5.setShiftKeyDown(true);
		fillInventory(helper, w5);
		ItemStack picker5 = registeredPicker(Items.DYED_SHULKER_BOX.yellow(), new ItemStack(Items.EMERALD, 5));
		w5.setItemInHand(InteractionHand.MAIN_HAND, picker5);
		picker5.getItem().use(helper.getLevel(), w5, InteractionHand.MAIN_HAND);
		assertDroppedShulker(helper, w5, Items.DYED_SHULKER_BOX.yellow(), Items.EMERALD, 5, "クリエイティブの W5");

		ServerPlayer w4 = player(helper);
		w4.setGameMode(GameType.CREATIVE);
		w4.setShiftKeyDown(true);
		fillInventory(helper, w4);
		ItemStack picker4 = registeredPicker(Items.DYED_SHULKER_BOX.orange(), new ItemStack(Items.DIAMOND, 3));
		w4.setItemInHand(InteractionHand.MAIN_HAND, picker4);
		PickerBlockInteraction.interact(w4, helper.getLevel(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));
		assertDroppedShulker(helper, w4, Items.DYED_SHULKER_BOX.orange(), Items.DIAMOND, 3, "クリエイティブの W4");
		helper.succeed();
	}

	// ---- 統計（設計書 4.5） ----

	/** 自動収納で拾った数は、バニラと同じく「拾った数」の統計に入り、アイテムは消える。入りきらない分はバニラが拾い、合計が数えられる。 */
	@GameTest
	public void collectingAwardsPickupStat(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getInventory().setItem(0, registeredPicker(Items.SHULKER_BOX));
		Stat<Item> cobble = Stats.ITEM_PICKED_UP.get(Items.COBBLESTONE);
		int before = player.getStats().getValue(cobble);
		ItemEntity entity = touch(helper, player, new ItemStack(Items.COBBLESTONE, 10));
		helper.assertValueEqual(player.getStats().getValue(cobble) - before, 10, "丸石の拾った数");
		helper.assertTrue(entity.isRemoved(), "全部しまったのにアイテムが残っている");

		// 6個しか入らないピッカー：6個はピッカーへ、4個はインベントリへ。統計は合わせて 10
		ServerPlayer other = player(helper);
		ItemStack[] almost = fullExcept(26);
		almost[26] = new ItemStack(Items.STONE, 58);
		other.getInventory().setItem(0, registeredPicker(Items.SHULKER_BOX, almost));
		Stat<Item> stone = Stats.ITEM_PICKED_UP.get(Items.STONE);
		int stoneBefore = other.getStats().getValue(stone);
		ItemEntity rest = touch(helper, other, new ItemStack(Items.STONE, 10));
		helper.assertValueEqual(countIn(PickerData.getContents(PickerData.getStored(other.getInventory().getItem(0))), Items.STONE), 27 * 64,
				"ピッカーの石");
		helper.assertValueEqual(countInInventory(other, Items.STONE), 4, "インベントリの石");
		helper.assertValueEqual(other.getStats().getValue(stone) - stoneBefore, 10, "石の拾った数");
		helper.assertTrue(rest.isRemoved(), "拾い終わったのにアイテムが残っている");
		helper.succeed();
	}

	// ---- レシピと実績（設計書 4.1） ----

	/** ISI / RHR / ISI でピッカーが1個できる。ホッパーが無ければできない。 */
	@GameTest
	public void recipeCraftsPicker(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ItemStack i = new ItemStack(Items.IRON_INGOT);
		ItemStack s = new ItemStack(Items.SHULKER_SHELL);
		ItemStack r = new ItemStack(Items.REDSTONE_BLOCK);
		ItemStack h = new ItemStack(Items.HOPPER);
		CraftingInput input = CraftingInput.of(3, 3, List.of(i, s, i, r, h, r, i, s, i));
		Optional<RecipeHolder<CraftingRecipe>> found = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
		helper.assertTrue(found.isPresent(), "ISI / RHR / ISI のレシピが見つからない");
		helper.assertValueEqual(found.get().id(), PICKER_RECIPE, "レシピの ID");
		ItemStack result = found.get().value().assemble(input);
		helper.assertTrue(result.is(ModItems.SHULKER_PICKER) && result.getCount() == 1, "できたもの: " + result);
		helper.assertTrue(!PickerData.isRegistered(result), "できたピッカーが登録済み");

		CraftingInput noHopper = CraftingInput.of(3, 3, List.of(i, s, i, r, ItemStack.EMPTY, r, i, s, i));
		Optional<RecipeHolder<CraftingRecipe>> none = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, noHopper, level);
		helper.assertTrue(none.map(holder -> !holder.id().equals(PICKER_RECIPE)).orElse(true), "ホッパーなしでピッカーができる");
		helper.succeed();
	}

	/** シュルカーボックスを手に入れると、レシピ本にピッカーのレシピが出る（実績 recipes/tools/shulker_picker）。 */
	@GameTest
	public void recipeUnlockedByShulkerBox(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.assertTrue(!player.getRecipeBook().contains(PICKER_RECIPE), "シュルカーを持つ前から解放されている");
		player.getInventory().setItem(5, new ItemStack(Items.DYED_SHULKER_BOX.purple()));
		player.inventoryMenu.broadcastChanges();
		helper.succeedWhen(() -> helper.assertTrue(player.getRecipeBook().contains(PICKER_RECIPE), "シュルカーを持ってもレシピが解放されない"));
	}

	private static final ResourceKey<Recipe<?>> PICKER_RECIPE = ResourceKey.create(Registries.RECIPE, AkShulkerPicker.id("shulker_picker"));

	/**
	 * メインのインベントリ36スロットを石で埋める（手に持つスロット 0 はあとで上書きする）。
	 * あわせてプレイヤーをテストの場所に立たせる。仮のプレイヤーは (0, 0, 0) にいて、そこは読み込まれていないので、ドロップが見えない。
	 */
	private static void fillInventory(GameTestHelper helper, ServerPlayer player) {
		player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
		for (int i = 0; i < 36; i++) {
			player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
		}
	}

	/** プレイヤーの近くに、中身を持ったままのシュルカーがドロップしていること。 */
	private static void assertDroppedShulker(GameTestHelper helper, ServerPlayer player, Item shulker, Item content, int count, String what) {
		List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4),
				entity -> entity.getItem().is(shulker));
		helper.assertValueEqual(drops.size(), 1, what + "：ドロップしたシュルカーの数（消えた？）");
		helper.assertValueEqual(countIn(PickerData.getContents(drops.get(0).getItem()), content), count, what + "：ドロップしたシュルカーの中身");
	}

	// ---- 補助 ----

	private static ServerPlayer player(GameTestHelper helper) {
		@SuppressWarnings("removal")
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		return player;
	}

	private static ItemStack registeredPicker(Item shulkerItem, ItemStack... contents) {
		ItemStack shulker = new ItemStack(shulkerItem);
		List<ItemStack> list = new ArrayList<>();
		for (int i = 0; i < PickerData.SHULKER_SIZE; i++) {
			list.add(i < contents.length ? contents[i] : ItemStack.EMPTY);
		}
		PickerData.setContents(shulker, list);
		ItemStack picker = new ItemStack(ModItems.SHULKER_PICKER);
		PickerData.setStored(picker, shulker);
		return picker;
	}

	/** 石 64 個で埋めた27スロット。{@code emptySlot} だけ空にする（-1 なら全部埋める）。 */
	private static ItemStack[] fullExcept(int emptySlot) {
		ItemStack[] stacks = new ItemStack[PickerData.SHULKER_SIZE];
		for (int i = 0; i < stacks.length; i++) {
			stacks[i] = i == emptySlot ? ItemStack.EMPTY : new ItemStack(Items.STONE, 64);
		}
		return stacks;
	}

	/** プレイヤーの位置にアイテムを出して触れさせる。 */
	private static ItemEntity touch(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
		ItemEntity entity = new ItemEntity(helper.getLevel(), player.getX(), player.getY(), player.getZ(), stack);
		entity.setNoPickUpDelay();
		helper.getLevel().addFreshEntity(entity);
		entity.playerTouch(player);
		return entity;
	}

	private static int countIn(List<ItemStack> stacks, Item item) {
		return stacks.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	private static int countInInventory(ServerPlayer player, Item item) {
		int count = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.is(item)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	private static int findSlot(ServerPlayer player, Item item) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i).is(item)) {
				return i;
			}
		}
		return -1;
	}

	private static int countItemEntities(GameTestHelper helper, BlockPos abs) {
		return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(3)).size();
	}
}
