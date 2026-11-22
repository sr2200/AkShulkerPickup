package com.akf.shulkerpicker.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
}
