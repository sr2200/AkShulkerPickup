package com.akf.shulkerpicker.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.akf.shulkerpicker.bulkbreak.BulkShape;
import com.akf.shulkerpicker.bulkbreak.SneakMode;
import com.akf.shulkerpicker.bulkbreak.ToolKind;
import com.akf.shulkerpicker.bulkbreak.ToolShapes;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 設定ファイルの読み込み（設計書 5.4）。 */
class ModConfigTest {
	@TempDir
	Path dir;

	@Test
	void createsFileWithDefaultsWhenMissing() throws IOException {
		Path file = dir.resolve("sub").resolve(ModConfig.FILE_NAME);
		assertEquals(ModConfig.LoadResult.CREATED, ModConfig.load(file));
		assertTrue(Files.exists(file));
		assertTrue(ModConfig.enabled());
		assertFalse(ModConfig.matchComponents());
		assertTrue(ModConfig.showTooltipContents());
		assertFalse(ModConfig.itemListBeside());
	}

	@Test
	void readsValuesAndDefaultsMissingKeys() throws IOException {
		Path file = dir.resolve(ModConfig.FILE_NAME);
		Files.writeString(file, "{\"enabled\": false, \"matchComponents\": true}", StandardCharsets.UTF_8);
		assertEquals(ModConfig.LoadResult.LOADED, ModConfig.load(file));
		assertFalse(ModConfig.enabled());
		assertTrue(ModConfig.matchComponents());
		assertTrue(ModConfig.showTooltipContents());
	}

	@Test
	void ignoresOldSwapFullShulkerKey() throws IOException {
		// 0.0.6 までの swapFullShulker はピッカーごとの設定に移したので、残っていても読み込めて、保存すると消える
		Path file = dir.resolve(ModConfig.FILE_NAME);
		Files.writeString(file, "{\"enabled\": false, \"swapFullShulker\": false}", StandardCharsets.UTF_8);
		assertEquals(ModConfig.LoadResult.LOADED, ModConfig.load(file));
		assertFalse(ModConfig.enabled());
		ModConfig.save(file);
		assertFalse(Files.readString(file, StandardCharsets.UTF_8).contains("swapFullShulker"));
	}

	@Test
	void wrongTypeFallsBackToDefaultForThatKey() throws IOException {
		Path file = dir.resolve(ModConfig.FILE_NAME);
		Files.writeString(file, "{\"enabled\": \"yes\", \"matchComponents\": true}", StandardCharsets.UTF_8);
		assertEquals(ModConfig.LoadResult.LOADED, ModConfig.load(file));
		assertTrue(ModConfig.enabled());
		assertTrue(ModConfig.matchComponents());
	}

	@Test
	void brokenJsonUsesDefaultsAndKeepsFile() throws IOException {
		Path file = dir.resolve(ModConfig.FILE_NAME);
		String broken = "{\"enabled\": false,,,";
		Files.writeString(file, broken, StandardCharsets.UTF_8);
		ModConfig.setEnabled(false);
		assertEquals(ModConfig.LoadResult.INVALID, ModConfig.load(file));
		assertTrue(ModConfig.enabled());
		// 手で直せるように上書きしない
		assertEquals(broken, Files.readString(file, StandardCharsets.UTF_8));
	}

	@Test
	void saveThenLoadRoundTrips() throws IOException {
		Path file = dir.resolve(ModConfig.FILE_NAME);
		ModConfig.setEnabled(false);
		ModConfig.setMatchComponents(true);
		ModConfig.setShowTooltipContents(false);
		ModConfig.setItemListBeside(true);
		ModConfig.save(file);
		ModConfig.setEnabled(true);
		ModConfig.setMatchComponents(false);
		ModConfig.setShowTooltipContents(true);
		ModConfig.setItemListBeside(false);

		assertEquals(ModConfig.LoadResult.LOADED, ModConfig.load(file));
		assertFalse(ModConfig.enabled());
		assertTrue(ModConfig.matchComponents());
		assertFalse(ModConfig.showTooltipContents());
		assertTrue(ModConfig.itemListBeside());
	}

	@Test
	void bulkBreakDefaults() throws IOException {
		Path file = dir.resolve(ModConfig.FILE_NAME);
		Files.writeString(file, "{}", StandardCharsets.UTF_8);
		assertEquals(ModConfig.LoadResult.LOADED, ModConfig.load(file));
		assertTrue(ModConfig.bulkBreakEnabled());
		// 一括破壊にはピッカーが要る（決定 #66）
		assertTrue(ModConfig.bulkBreakRequirePicker());
		assertEquals(125, ModConfig.bulkBreakMaxBlocks());
		assertFalse(ModConfig.bulkBreakGatherDrops());
		assertEquals(3.0, ModConfig.bulkBreakHardnessMargin());
		assertEquals(SneakMode.PAUSE, ModConfig.bulkBreakSneak());
		assertTrue(ModConfig.bulkBreakPreview());
		// 加工品はどれも一括破壊しない（決定 #75）
		assertTrue(ModConfig.bulkBreakProcessedAllowed().isEmpty());
		assertEquals(ToolShapes.defaults(ToolKind.PICKAXE), ModConfig.toolShapes(ToolKind.PICKAXE));
		// ツルハシの既定は 3×3×1 → 3×3×3 → 5×5×5 → つながり、シャベルは1層（決定 #52）
		assertEquals(List.of(BulkShape.rect(3, 3, 1), BulkShape.rect(3, 3, 3), BulkShape.rect(5, 5, 5), BulkShape.connected()),
				ModConfig.toolShapes(ToolKind.PICKAXE).shapes());
		assertEquals(BulkShape.Type.CONNECTED, ModConfig.toolShapes(ToolKind.AXE).current().type());
		assertTrue(ModConfig.toolShapes(ToolKind.SHOVEL).shapes().stream().allMatch(s -> s.depth() == 1));
		// クワは 3×3×1 → 5×5×1 → 9×9×1 → つながり（決定 #61）
		assertEquals(List.of(BulkShape.rect(3, 3, 1), BulkShape.rect(5, 5, 1), BulkShape.rect(9, 9, 1), BulkShape.connected()),
				ModConfig.toolShapes(ToolKind.HOE).shapes());
		// ハサミは つながり → 3×3×1 → 5×5×5（決定 #67）
		assertEquals(List.of(BulkShape.connected(), BulkShape.rect(3, 3, 1), BulkShape.rect(5, 5, 5)),
				ModConfig.toolShapes(ToolKind.SHEARS).shapes());
		assertEquals("bulkBreakShears", ModConfig.toolKey(ToolKind.SHEARS));
	}

	/** 一括破壊してよい加工品（決定 #75）。名前空間を省くと minecraft、大文字は小文字にし、空と ID でないものと重なりは捨てる。 */
	@Test
	void bulkBreakProcessedAllowed() throws IOException {
		Path file = dir.resolve(ModConfig.FILE_NAME);
		Files.writeString(file, "{\"bulkBreakProcessedAllowed\": [\"oak_planks\", \"Minecraft:Stone_Bricks\", \"\", \"bad id!\", 3, "
				+ "\"minecraft:oak_planks\", \"other_mod:board\"]}", StandardCharsets.UTF_8);
		assertEquals(ModConfig.LoadResult.LOADED, ModConfig.load(file));
		assertEquals(List.of("minecraft:oak_planks", "minecraft:stone_bricks", "other_mod:board"), ModConfig.bulkBreakProcessedAllowedStrings());
		assertTrue(ModConfig.bulkBreakProcessedAllowed().contains(Identifier.parse("minecraft:stone_bricks")));

		ModConfig.save(file);
		ModConfig.setBulkBreakProcessedAllowed(List.of());
		assertEquals(ModConfig.LoadResult.LOADED, ModConfig.load(file));
		assertEquals(List.of("minecraft:oak_planks", "minecraft:stone_bricks", "other_mod:board"), ModConfig.bulkBreakProcessedAllowedStrings());

		// 配列でなければ空
		Files.writeString(file, "{\"bulkBreakProcessedAllowed\": \"minecraft:oak_planks\"}", StandardCharsets.UTF_8);
		assertEquals(ModConfig.LoadResult.LOADED, ModConfig.load(file));
		assertTrue(ModConfig.bulkBreakProcessedAllowed().isEmpty());
	}

	@Test
	void bulkBreakValuesAreClamped() throws IOException {
		Path file = dir.resolve(ModConfig.FILE_NAME);
		Files.writeString(file, "{\"bulkBreakMaxBlocks\": 5000, \"bulkBreakHardnessMargin\": -2, \"bulkBreakSneak\": \"sometimes\"}",
				StandardCharsets.UTF_8);
		assertEquals(ModConfig.LoadResult.LOADED, ModConfig.load(file));
		assertEquals(729, ModConfig.bulkBreakMaxBlocks());
		assertEquals(0.0, ModConfig.bulkBreakHardnessMargin());
		assertEquals(SneakMode.PAUSE, ModConfig.bulkBreakSneak());
	}

	@Test
	void bulkBreakRoundTrip() throws IOException {
		Path file = dir.resolve(ModConfig.FILE_NAME);
		ToolShapes shapes = new ToolShapes(1, List.of(BulkShape.connected(),
				BulkShape.rect(5, 3, 9).withOrigin(4, 5).withType(BulkShape.Type.CONNECTED_AREA)));
		ModConfig.setToolShapes(ToolKind.SHOVEL, shapes);
		ModConfig.setBulkBreakSneak(SneakMode.ONLY);
		ModConfig.setBulkBreakMaxBlocks(200);
		ModConfig.setBulkBreakPreview(false);
		ModConfig.setBulkBreakRequirePicker(false);
		ModConfig.save(file);
		ModConfig.setBulkBreakRequirePicker(true);
		ModConfig.setToolShapes(ToolKind.SHOVEL, ToolShapes.defaults(ToolKind.SHOVEL));
		ModConfig.setBulkBreakSneak(SneakMode.PAUSE);

		assertEquals(ModConfig.LoadResult.LOADED, ModConfig.load(file));
		assertEquals(shapes, ModConfig.toolShapes(ToolKind.SHOVEL));
		assertEquals(SneakMode.ONLY, ModConfig.bulkBreakSneak());
		assertEquals(200, ModConfig.bulkBreakMaxBlocks());
		assertFalse(ModConfig.bulkBreakPreview());
		assertFalse(ModConfig.bulkBreakRequirePicker());
		assertTrue(Files.readString(file, StandardCharsets.UTF_8).contains("\"bulkBreakShovel\""));
	}

	// ---- 満杯が近いことの知らせ（設計書 4.5.4、5.4） ----

	@Test
	void nearFullThresholdDefaultsClampsAndRoundTrips() throws IOException {
		Path file = dir.resolve(ModConfig.FILE_NAME);
		Files.writeString(file, "{}", StandardCharsets.UTF_8);
		ModConfig.load(file);
		assertEquals(0.9, ModConfig.nearFullThreshold());

		Files.writeString(file, "{\"nearFullThreshold\": 1.5}", StandardCharsets.UTF_8);
		ModConfig.load(file);
		assertEquals(1.0, ModConfig.nearFullThreshold());
		Files.writeString(file, "{\"nearFullThreshold\": -1}", StandardCharsets.UTF_8);
		ModConfig.load(file);
		assertEquals(0.0, ModConfig.nearFullThreshold());
		Files.writeString(file, "{\"nearFullThreshold\": \"high\"}", StandardCharsets.UTF_8);
		ModConfig.load(file);
		assertEquals(0.9, ModConfig.nearFullThreshold());

		ModConfig.setNearFullThreshold(0.75);
		ModConfig.save(file);
		ModConfig.setNearFullThreshold(0.1);
		ModConfig.load(file);
		assertEquals(0.75, ModConfig.nearFullThreshold());
		ModConfig.setNearFullThreshold(ModConfig.DEFAULT_NEAR_FULL_THRESHOLD);
	}
}
