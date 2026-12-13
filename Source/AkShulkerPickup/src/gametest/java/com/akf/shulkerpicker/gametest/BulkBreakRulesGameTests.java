package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.bulkbreak.BulkBreakRules;
import com.akf.shulkerpicker.bulkbreak.BulkShape;
import com.akf.shulkerpicker.bulkbreak.ToolKind;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * 一括破壊の判定のうち、タグを使うもの（設計書 4.11.2、4.11.3、決定 #55、#62）。単体テストではタグが読み込まれないので、
 * 実際のワールドで確かめる。{@code ./gradlew runGameTest} で動く。
 */
public class BulkBreakRulesGameTests {
	/** 一括破壊してよい加工品の設定が空（既定。決定 #75）。 */
	private static final Set<Identifier> NONE = Set.of();

	/** GameTestHelper#assertValueEqual は null を比べられないので、道具の種類はこれで比べる。 */
	private static void same(GameTestHelper helper, ToolKind actual, ToolKind expected, String message) {
		helper.assertTrue(actual == expected, message + "：" + expected + " のはずが " + actual);
	}

	/** ダイヤモンドのツルハシ。ItemStack はクラスの読み込み時にはまだ作れない（コンポーネントが結び付く前）ので、毎回作る。 */
	private static ItemStack pickaxe() {
		return new ItemStack(Items.DIAMOND_PICKAXE);
	}

	/** 持っている道具の種類（H キーと HUD 用）と、壊すブロックとの組み合わせ（4.11.2）。 */
	@GameTest
	public void toolKindSelection(GameTestHelper helper) {
		same(helper, ToolKind.of(new ItemStack(Items.WOODEN_PICKAXE)), ToolKind.PICKAXE, "木のツルハシ");
		same(helper, ToolKind.of(new ItemStack(Items.NETHERITE_SHOVEL)), ToolKind.SHOVEL, "ネザライトのシャベル");
		same(helper, ToolKind.of(new ItemStack(Items.GOLDEN_AXE)), ToolKind.AXE, "金の斧");
		same(helper, ToolKind.of(new ItemStack(Items.IRON_HOE)), ToolKind.HOE, "鉄のクワ");
		same(helper, ToolKind.of(new ItemStack(Items.STICK)), null, "棒");
		same(helper, ToolKind.of(new ItemStack(Items.SHEARS)), ToolKind.SHEARS, "ハサミ（決定 #67）");
		same(helper, ToolKind.of(ItemStack.EMPTY), null, "素手");

		same(helper, ToolKind.forBreak(pickaxe(), Blocks.STONE.defaultBlockState()), ToolKind.PICKAXE, "ツルハシで石");
		same(helper, ToolKind.forBreak(pickaxe(), Blocks.DIRT.defaultBlockState()), null, "ツルハシで土");
		same(helper, ToolKind.forBreak(new ItemStack(Items.IRON_SHOVEL), Blocks.DIRT.defaultBlockState()), ToolKind.SHOVEL, "シャベルで土");
		same(helper, ToolKind.forBreak(new ItemStack(Items.IRON_AXE), Blocks.OAK_LOG.defaultBlockState()), ToolKind.AXE, "斧で原木");
		ItemStack hoe = new ItemStack(Items.IRON_HOE);
		same(helper, ToolKind.forBreak(hoe, Blocks.OAK_LEAVES.defaultBlockState()), ToolKind.HOE, "クワで葉（決定 #62）");
		same(helper, ToolKind.forBreak(hoe, Blocks.WHEAT.defaultBlockState()), ToolKind.HOE, "クワで小麦");
		same(helper, ToolKind.forBreak(hoe, Blocks.MOSS_BLOCK.defaultBlockState()), ToolKind.HOE, "クワで苔ブロック（決定 #72）");
		same(helper, ToolKind.forBreak(hoe, Blocks.PALE_MOSS_CARPET.defaultBlockState()), ToolKind.HOE, "クワで薄灰色の苔のカーペット");
		same(helper, ToolKind.forBreak(hoe, Blocks.STONE.defaultBlockState()), null, "クワで石");
		// クワは mineable/hoe を使わないので、干し草の俵などは一括破壊しない
		same(helper, ToolKind.forBreak(hoe, Blocks.HAY_BLOCK.defaultBlockState()), null, "クワで干し草の俵");
		// ハサミは葉・羊毛・ツタ・ヒカリゴケ・クモの巣（決定 #67）
		ItemStack shears = new ItemStack(Items.SHEARS);
		same(helper, ToolKind.forBreak(shears, Blocks.OAK_LEAVES.defaultBlockState()), ToolKind.SHEARS, "ハサミで葉");
		same(helper, ToolKind.forBreak(shears, Blocks.WOOL.white().defaultBlockState()), ToolKind.SHEARS, "ハサミで羊毛");
		same(helper, ToolKind.forBreak(shears, Blocks.CARPET.white().defaultBlockState()), null, "ハサミでカーペット");
		same(helper, ToolKind.forBreak(shears, Blocks.VINE.defaultBlockState()), ToolKind.SHEARS, "ハサミでツタ");
		same(helper, ToolKind.forBreak(shears, Blocks.COBWEB.defaultBlockState()), ToolKind.SHEARS, "ハサミでクモの巣");
		same(helper, ToolKind.forBreak(shears, Blocks.STONE.defaultBlockState()), null, "ハサミで石");
		helper.succeed();
	}

	/** 起点ブロックの条件（4.11.3 の 3・4）。 */
	@GameTest
	public void originKindConditions(GameTestHelper helper) {
		same(helper, BulkBreakRules.originKind(pickaxe(), Blocks.STONE.defaultBlockState(), NONE), ToolKind.PICKAXE, "石");
		same(helper, BulkBreakRules.originKind(pickaxe(), Blocks.AIR.defaultBlockState(), NONE), null, "空気");
		// 除外のタグ（bulk_break_excluded）
		same(helper, BulkBreakRules.originKind(pickaxe(), Blocks.SPAWNER.defaultBlockState(), NONE), null, "スポナー");
		same(helper, BulkBreakRules.originKind(pickaxe(), Blocks.BUDDING_AMETHYST.defaultBlockState(), NONE), null, "芽生えたアメジスト");
		// 適正な道具でなければ（ドロップしないなら）一括破壊しない
		same(helper, BulkBreakRules.originKind(new ItemStack(Items.WOODEN_PICKAXE), Blocks.DIAMOND_ORE.defaultBlockState(), NONE), null,
				"木のツルハシでダイヤモンド鉱石");
		same(helper, BulkBreakRules.originKind(new ItemStack(Items.IRON_PICKAXE), Blocks.DIAMOND_ORE.defaultBlockState(), NONE),
				ToolKind.PICKAXE, "鉄のツルハシでダイヤモンド鉱石");
		// クワの収穫は育ちきった作物だけ（4.11.9）
		ItemStack hoe = new ItemStack(Items.IRON_HOE);
		BlockState young = Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 6);
		BlockState mature = Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7);
		same(helper, BulkBreakRules.originKind(hoe, young, NONE), null, "育ち途中の小麦");
		same(helper, BulkBreakRules.originKind(hoe, mature, NONE), ToolKind.HOE, "育ちきった小麦");
		helper.assertTrue(BulkBreakRules.harvesting(ToolKind.HOE, mature), "クワで作物は収穫");
		helper.assertFalse(BulkBreakRules.harvesting(ToolKind.HOE, Blocks.OAK_LEAVES.defaultBlockState()), "クワで葉は普通の一括破壊");
		// ハサミは isCorrectToolForDrops が false でも、適正な道具を求めないブロックなら一括で壊す（決定 #67）
		ItemStack shears = new ItemStack(Items.SHEARS);
		same(helper, BulkBreakRules.originKind(shears, Blocks.OAK_LEAVES.defaultBlockState(), NONE), ToolKind.SHEARS, "ハサミで葉");
		same(helper, BulkBreakRules.originKind(shears, Blocks.WOOL.white().defaultBlockState(), NONE), ToolKind.SHEARS, "ハサミで羊毛");
		same(helper, BulkBreakRules.originKind(shears, Blocks.COBWEB.defaultBlockState(), NONE), ToolKind.SHEARS, "ハサミでクモの巣");
		helper.succeed();
	}

	/** 一緒に壊すのは、硬さが「起点の硬さ＋差（bulkBreakHardnessMargin）」までのブロック（4.11.3）。境界ちょうどは壊す。 */
	@GameTest
	public void hardnessMarginBoundary(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Map<String, BlockPos> at = new LinkedHashMap<>();
		BlockState[] states = {Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(),
				Blocks.DEEPSLATE.defaultBlockState(), Blocks.OBSIDIAN.defaultBlockState(), Blocks.FURNACE.defaultBlockState(),
				Blocks.BUDDING_AMETHYST.defaultBlockState(), Blocks.BEDROCK.defaultBlockState(), Blocks.DIRT.defaultBlockState()};
		for (int i = 0; i < states.length; i++) {
			BlockPos pos = helper.absolutePos(new BlockPos(i, 1, 2));
			level.setBlockAndUpdate(pos, states[i]);
			at.put(BuiltInRegistries.BLOCK.getKey(states[i].getBlock()).getPath(), pos);
		}
		BlockState origin = Blocks.STONE.defaultBlockState();
		float originHardness = origin.getDestroySpeed(level, at.get("stone")); // 1.5

		List<String> problems = new ArrayList<>();
		// 差が 0：同じ硬さ（石 1.5）だけ。丸石（2.0）は壊さない
		expect(problems, level, at, origin, originHardness, 0.0, "stone", true);
		expect(problems, level, at, origin, originHardness, 0.0, "cobblestone", false);
		// 差が 0.5：丸石（2.0）は境界ちょうどなので壊す。深層岩（3.0）は壊さない
		expect(problems, level, at, origin, originHardness, 0.5, "cobblestone", true);
		expect(problems, level, at, origin, originHardness, 0.5, "deepslate", false);
		// 差が 1.5：深層岩（3.0）まで
		expect(problems, level, at, origin, originHardness, 1.5, "deepslate", true);
		expect(problems, level, at, origin, originHardness, 1.5, "obsidian", false);
		// 差が最大でも、ブロックエンティティ・除外のタグ・壊せないブロック・道具に合わないブロックは壊さない
		double max = BulkBreakRules.MAX_HARDNESS_MARGIN;
		expect(problems, level, at, origin, originHardness, max, "obsidian", true);
		expect(problems, level, at, origin, originHardness, max, "furnace", false);
		expect(problems, level, at, origin, originHardness, max, "budding_amethyst", false);
		expect(problems, level, at, origin, originHardness, max, "bedrock", false);
		expect(problems, level, at, origin, originHardness, max, "dirt", false);
		helper.assertTrue(problems.isEmpty(), String.join(" / ", problems));
		helper.succeed();
	}

	private static void expect(List<String> problems, ServerLevel level, Map<String, BlockPos> at, BlockState origin, float originHardness,
			double margin, String name, boolean expected) {
		BlockPos pos = at.get(name);
		boolean actual = BulkBreakRules.canBreakTogether(level, pos, level.getBlockState(pos), origin, ToolKind.PICKAXE, pickaxe(),
				BulkShape.Type.AREA, originHardness, margin, NONE);
		if (actual != expected) {
			problems.add("差 " + margin + " で " + name + " が " + (expected ? "壊れない" : "壊れる"));
		}
	}

	/** つながりで同じと見なす組（決定 #55）。同じ組なら一緒に壊し、違う組や組に無いブロックは壊さない。 */
	@GameTest
	public void connectedUsesGroups(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockState origin = Blocks.IRON_ORE.defaultBlockState();
		BlockState[] states = {Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(), Blocks.GOLD_ORE.defaultBlockState(),
				Blocks.STONE.defaultBlockState()};
		boolean[] expected = {true, false, false};
		ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
		for (int i = 0; i < states.length; i++) {
			BlockPos pos = helper.absolutePos(new BlockPos(i, 1, 2));
			level.setBlockAndUpdate(pos, states[i]);
			for (BulkShape.Type type : List.of(BulkShape.Type.CONNECTED, BulkShape.Type.CONNECTED_AREA)) {
				// 差を最大にしても、つながりは組で決まる
				boolean actual = BulkBreakRules.canBreakTogether(level, pos, states[i], origin, ToolKind.PICKAXE, pickaxe, type, 3.0f,
						BulkBreakRules.MAX_HARDNESS_MARGIN, NONE);
				helper.assertValueEqual(actual, expected[i], type.id() + " で鉄鉱石から " + states[i].getBlock().getName().getString());
			}
		}
		helper.assertTrue(BulkBreakRules.sameGroup(Blocks.STRIPPED_OAK_WOOD.defaultBlockState(), Blocks.OAK_LOG.defaultBlockState()),
				"オークの原木と樹皮を剥いだオークの木");
		helper.assertFalse(BulkBreakRules.sameGroup(Blocks.BIRCH_LOG.defaultBlockState(), Blocks.OAK_LOG.defaultBlockState()),
				"オークとシラカバの原木");
		helper.assertTrue(BulkBreakRules.sameGroup(Blocks.DEEPSLATE_COPPER_ORE.defaultBlockState(), Blocks.COPPER_ORE.defaultBlockState()),
				"銅鉱石と深層岩の銅鉱石");
		helper.assertTrue(BulkBreakRules.sameGroup(Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState()), "同じブロック");
		helper.assertFalse(BulkBreakRules.sameGroup(Blocks.ANDESITE.defaultBlockState(), Blocks.STONE.defaultBlockState()),
				"組に無いブロックどうし");
		helper.succeed();
	}

	/** クワで苔をまとめて壊す（決定 #72）。苔ブロックと苔のカーペットは同じ組。作物や下の石は巻き込まない。 */
	@GameTest
	public void hoeBreaksMoss(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ItemStack hoe = new ItemStack(Items.IRON_HOE);
		BlockState origin = Blocks.MOSS_BLOCK.defaultBlockState();
		same(helper, BulkBreakRules.originKind(hoe, origin, NONE), ToolKind.HOE, "苔ブロックが起点");
		helper.assertFalse(BulkBreakRules.harvesting(ToolKind.HOE, origin), "苔は収穫でなく普通の一括破壊");
		BlockState mature = Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7);
		BlockState[] states = {Blocks.MOSS_BLOCK.defaultBlockState(), Blocks.MOSS_CARPET.defaultBlockState(),
				Blocks.PALE_MOSS_BLOCK.defaultBlockState(), Blocks.STONE.defaultBlockState(), mature};
		boolean[] connected = {true, true, false, false, false};
		float originHardness = origin.getDestroySpeed(level, helper.absolutePos(BlockPos.ZERO));
		for (int i = 0; i < states.length; i++) {
			// カーペットや作物は支えが無いと消えるので、置かずに状態だけで判定する
			BlockPos pos = helper.absolutePos(new BlockPos(i, 1, 2));
			BlockState state = states[i];
			boolean actual = BulkBreakRules.canBreakTogether(level, pos, state, origin, ToolKind.HOE, hoe, BulkShape.Type.CONNECTED,
					originHardness, BulkBreakRules.MAX_HARDNESS_MARGIN, NONE);
			helper.assertValueEqual(actual, connected[i], "つながりで苔ブロックから " + state.getBlock().getName().getString());
		}
		helper.assertTrue(BulkBreakRules.sameGroup(Blocks.PALE_MOSS_CARPET.defaultBlockState(), Blocks.PALE_MOSS_BLOCK.defaultBlockState()),
				"薄灰色の苔ブロックとカーペット");
		helper.succeed();
	}

	/**
	 * 加工品（bulk_break_processed）は一括破壊しない。起点にしても、一緒にも壊さない。設定 bulkBreakProcessedAllowed に
	 * ブロックかアイテムの ID を書いたものだけは一括破壊する（決定 #75）。
	 */
	@GameTest
	public void processedBlocksAreSkipped(GameTestHelper helper) {
		ItemStack axe = new ItemStack(Items.IRON_AXE);
		same(helper, BulkBreakRules.originKind(axe, Blocks.OAK_LOG.defaultBlockState(), NONE), ToolKind.AXE, "斧で原木");
		same(helper, BulkBreakRules.originKind(axe, Blocks.OAK_PLANKS.defaultBlockState(), NONE), null, "斧で板材");
		same(helper, BulkBreakRules.originKind(axe, Blocks.OAK_TRAPDOOR.defaultBlockState(), NONE), null, "斧でトラップドア");
		same(helper, BulkBreakRules.originKind(pickaxe(), Blocks.STONE_BRICKS.defaultBlockState(), NONE), null, "ツルハシで石レンガ");
		same(helper, BulkBreakRules.originKind(pickaxe(), Blocks.COBBLESTONE_SLAB.defaultBlockState(), NONE), null, "ツルハシで丸石のハーフ");
		// 許可リストに書いたものだけ一括破壊する（ほかの加工品はそのまま）
		Set<Identifier> planks = Set.of(Identifier.parse("minecraft:oak_planks"));
		same(helper, BulkBreakRules.originKind(axe, Blocks.OAK_PLANKS.defaultBlockState(), planks), ToolKind.AXE, "許可したオークの板材");
		same(helper, BulkBreakRules.originKind(axe, Blocks.SPRUCE_PLANKS.defaultBlockState(), planks), null, "許可していないトウヒの板材");
		// 除外のタグは許可リストに書いても一括破壊しない
		same(helper, BulkBreakRules.originKind(pickaxe(), Blocks.SPAWNER.defaultBlockState(), Set.of(Identifier.parse("minecraft:spawner"))),
				null, "許可リストのスポナー");

		ServerLevel level = helper.getLevel();
		BlockState origin = Blocks.STONE.defaultBlockState();
		BlockPos pos = helper.absolutePos(new BlockPos(0, 1, 2));
		level.setBlockAndUpdate(pos, Blocks.STONE_BRICKS.defaultBlockState());
		float originHardness = origin.getDestroySpeed(level, pos);
		helper.assertFalse(BulkBreakRules.canBreakTogether(level, pos, level.getBlockState(pos), origin, ToolKind.PICKAXE, pickaxe(),
				BulkShape.Type.AREA, originHardness, BulkBreakRules.MAX_HARDNESS_MARGIN, NONE), "石の範囲で石レンガを壊した");
		helper.assertTrue(BulkBreakRules.canBreakTogether(level, pos, level.getBlockState(pos), origin, ToolKind.PICKAXE, pickaxe(),
				BulkShape.Type.AREA, originHardness, BulkBreakRules.MAX_HARDNESS_MARGIN, Set.of(Identifier.parse("minecraft:stone_bricks"))),
				"許可した石レンガを壊さなかった");
		helper.succeed();
	}

	/** つながりの組のタグ（bulk_break_group/*）：23組あり、どれも2つ以上のブロックを持ち、1つのブロックが2つの組に入らない。 */
	@GameTest
	public void bulkBreakGroupTags(GameTestHelper helper) {
		Map<String, List<String>> members = new TreeMap<>();
		List<String> overlaps = new ArrayList<>();
		for (Block block : BuiltInRegistries.BLOCK) {
			List<String> groups = block.defaultBlockState().typeHolder().tags()
					.filter(BulkBreakRules::isGroupTag)
					.map(TagKey::location)
					.map(Object::toString)
					.toList();
			String name = BuiltInRegistries.BLOCK.getKey(block).toString();
			for (String group : groups) {
				members.computeIfAbsent(group, g -> new ArrayList<>()).add(name);
			}
			if (groups.size() > 1) {
				overlaps.add(name + " → " + groups);
			}
		}
		helper.assertValueEqual(members.size(), 23, "つながりの組の数（中身のある組）");
		List<String> small = members.entrySet().stream().filter(e -> e.getValue().size() < 2).map(Map.Entry::getKey).toList();
		helper.assertTrue(small.isEmpty(), "ブロックが1つしかない組: " + small);
		helper.assertTrue(overlaps.isEmpty(), "2つの組に入っているブロック: " + overlaps);
		// 葉は組に入れない（斧で葉は壊さない。決定 #57）
		helper.assertFalse(Blocks.OAK_LEAVES.defaultBlockState().typeHolder().tags().anyMatch(BulkBreakRules::isGroupTag), "葉が組に入っている");
		helper.succeed();
	}
}
