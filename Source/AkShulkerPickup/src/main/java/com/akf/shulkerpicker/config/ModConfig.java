package com.akf.shulkerpicker.config;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Mod 設定（設計書 5.4）。Gson だけで読み書きし、YACL には依存しない。
 * シングルプレイでは内部サーバーとクライアントが同じ値を見る。
 */
public final class ModConfig {
	public static final String FILE_NAME = AkShulkerPicker.MOD_ID + ".json";

	public static final boolean DEFAULT_ENABLED = true;
	public static final boolean DEFAULT_MATCH_COMPONENTS = false;
	public static final boolean DEFAULT_SHOW_TOOLTIP_CONTENTS = true;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static volatile boolean enabled = DEFAULT_ENABLED;
	private static volatile boolean matchComponents = DEFAULT_MATCH_COMPONENTS;
	private static volatile boolean showTooltipContents = DEFAULT_SHOW_TOOLTIP_CONTENTS;

	/** 読み込みの結果。 */
	public enum LoadResult {
		/** 読み込めた（足りないキーや型の違うキーは既定値を使う）。 */
		LOADED,
		/** ファイルが無かったので既定値で作った。 */
		CREATED,
		/** 壊れていたので既定値で動かしている。ファイルは上書きしない。 */
		INVALID
	}

	private ModConfig() {
	}

	public static boolean enabled() {
		return enabled;
	}

	public static boolean matchComponents() {
		return matchComponents;
	}

	public static boolean showTooltipContents() {
		return showTooltipContents;
	}

	public static void setEnabled(boolean value) {
		enabled = value;
	}

	public static void setMatchComponents(boolean value) {
		matchComponents = value;
	}

	public static void setShowTooltipContents(boolean value) {
		showTooltipContents = value;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	/** ファイルを読む。無ければ既定値で作る。壊れていたら既定値で動かし、ログに警告を出す。 */
	public static LoadResult load() {
		return load(path());
	}

	public static LoadResult load(Path path) {
		if (!Files.exists(path)) {
			resetToDefaults();
			save(path);
			return LoadResult.CREATED;
		}
		try {
			String text = Files.readString(path, StandardCharsets.UTF_8);
			JsonElement root = JsonParser.parseString(text);
			if (!root.isJsonObject()) {
				throw new IllegalStateException("root is not a JSON object");
			}
			JsonObject json = root.getAsJsonObject();
			enabled = readBoolean(json, "enabled", DEFAULT_ENABLED);
			matchComponents = readBoolean(json, "matchComponents", DEFAULT_MATCH_COMPONENTS);
			showTooltipContents = readBoolean(json, "showTooltipContents", DEFAULT_SHOW_TOOLTIP_CONTENTS);
			return LoadResult.LOADED;
		} catch (IOException | RuntimeException e) {
			AkShulkerPicker.LOGGER.warn("Failed to read config {}; using default values. The file is left unchanged.", path, e);
			resetToDefaults();
			return LoadResult.INVALID;
		}
	}

	/** キーが無ければ既定値。型が違えば警告を出して既定値。 */
	private static boolean readBoolean(JsonObject json, String key, boolean fallback) {
		JsonElement element = json.get(key);
		if (element == null) {
			return fallback;
		}
		if (element instanceof JsonPrimitive primitive && primitive.isBoolean()) {
			return primitive.getAsBoolean();
		}
		AkShulkerPicker.LOGGER.warn("Config key '{}' is not a boolean; using default value {}.", key, fallback);
		return fallback;
	}

	private static void resetToDefaults() {
		enabled = DEFAULT_ENABLED;
		matchComponents = DEFAULT_MATCH_COMPONENTS;
		showTooltipContents = DEFAULT_SHOW_TOOLTIP_CONTENTS;
	}

	/** 今の値をファイルに書く（YACL の設定画面で保存したとき）。 */
	public static void save() {
		save(path());
	}

	public static void save(Path path) {
		JsonObject json = new JsonObject();
		json.addProperty("enabled", enabled);
		json.addProperty("matchComponents", matchComponents);
		json.addProperty("showTooltipContents", showTooltipContents);
		try {
			Files.createDirectories(path.getParent());
			Files.writeString(path, GSON.toJson(json), StandardCharsets.UTF_8);
		} catch (IOException e) {
			AkShulkerPicker.LOGGER.error("Failed to write config {}", path, e);
		}
	}
}
