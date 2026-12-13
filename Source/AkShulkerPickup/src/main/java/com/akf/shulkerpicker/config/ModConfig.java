package com.akf.shulkerpicker.config;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.bulkbreak.BulkBreakRules;
import com.akf.shulkerpicker.bulkbreak.SneakMode;
import com.akf.shulkerpicker.bulkbreak.ToolKind;
import com.akf.shulkerpicker.bulkbreak.ToolShapes;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

/**
 * Mod 設定（設計書 5.4）。Gson だけで読み書きし、YACL には依存しない。
 * シングルプレイでは内部サーバーとクライアントが同じ値を見る。
 */
public final class ModConfig {
	public static final String FILE_NAME = AkShulkerPicker.MOD_ID + ".json";

	public static final boolean DEFAULT_ENABLED = true;
	public static final boolean DEFAULT_MATCH_COMPONENTS = false;
	public static final boolean DEFAULT_SHOW_TOOLTIP_CONTENTS = true;
	public static final boolean DEFAULT_ITEM_LIST_BESIDE = false;
	public static final double DEFAULT_NEAR_FULL_THRESHOLD = 0.9;
	public static final double MIN_NEAR_FULL_THRESHOLD = 0.0;
	public static final double MAX_NEAR_FULL_THRESHOLD = 1.0;
	public static final boolean DEFAULT_BULK_BREAK_ENABLED = true;
	public static final boolean DEFAULT_BULK_BREAK_REQUIRE_PICKER = true;
	public static final int DEFAULT_BULK_BREAK_MAX_BLOCKS = 125;
	public static final boolean DEFAULT_BULK_BREAK_GATHER_DROPS = false;
	public static final double DEFAULT_BULK_BREAK_HARDNESS_MARGIN = 3.0;
	public static final SneakMode DEFAULT_BULK_BREAK_SNEAK = SneakMode.PAUSE;
	public static final boolean DEFAULT_BULK_BREAK_PREVIEW = true;
	/** 一括破壊してよい加工品（決定 #75）。既定は空（加工品はすべて一括破壊しない）。 */
	public static final List<String> DEFAULT_BULK_BREAK_PROCESSED_ALLOWED = List.of();

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static volatile boolean enabled = DEFAULT_ENABLED;
	private static volatile boolean matchComponents = DEFAULT_MATCH_COMPONENTS;
	private static volatile boolean showTooltipContents = DEFAULT_SHOW_TOOLTIP_CONTENTS;
	private static volatile boolean itemListBeside = DEFAULT_ITEM_LIST_BESIDE;
	/** 満杯が近いことを知らせる詰まり具合（設計書 4.5.4）。0 なら知らせない。サーバー側の値。 */
	private static volatile double nearFullThreshold = DEFAULT_NEAR_FULL_THRESHOLD;
	// 一括破壊（設計書 4.11、5.4）。サーバー側の値
	private static volatile boolean bulkBreakEnabled = DEFAULT_BULK_BREAK_ENABLED;
	private static volatile boolean bulkBreakRequirePicker = DEFAULT_BULK_BREAK_REQUIRE_PICKER;
	private static volatile int bulkBreakMaxBlocks = DEFAULT_BULK_BREAK_MAX_BLOCKS;
	private static volatile boolean bulkBreakGatherDrops = DEFAULT_BULK_BREAK_GATHER_DROPS;
	private static volatile double bulkBreakHardnessMargin = DEFAULT_BULK_BREAK_HARDNESS_MARGIN;
	private static volatile Set<Identifier> bulkBreakProcessedAllowed = Set.of();
	// 一括破壊のクライアント側の値
	private static volatile SneakMode bulkBreakSneak = DEFAULT_BULK_BREAK_SNEAK;
	private static volatile boolean bulkBreakPreview = DEFAULT_BULK_BREAK_PREVIEW;
	private static final Map<ToolKind, ToolShapes> TOOL_SHAPES = new EnumMap<>(ToolKind.class);

	static {
		resetToolShapes();
	}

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

	/** 満杯が近いことを知らせる詰まり具合（0〜1。0 なら知らせない。設計書 4.5.4、決定 #68）。 */
	public static double nearFullThreshold() {
		return nearFullThreshold;
	}

	public static void setNearFullThreshold(double value) {
		nearFullThreshold = clampNearFullThreshold(value);
	}

	/** 0〜1 に収める。数でない値は既定値にする。 */
	public static double clampNearFullThreshold(double value) {
		if (Double.isNaN(value)) {
			return DEFAULT_NEAR_FULL_THRESHOLD;
		}
		return Math.max(MIN_NEAR_FULL_THRESHOLD, Math.min(MAX_NEAR_FULL_THRESHOLD, value));
	}

	/** アイテム一覧を設定画面の横に出すか。false なら別画面（設計書 4.6.5）。クライアント側で使う。 */
	public static boolean itemListBeside() {
		return itemListBeside;
	}

	public static void setItemListBeside(boolean value) {
		itemListBeside = value;
	}

	public static boolean bulkBreakEnabled() {
		return bulkBreakEnabled;
	}

	public static void setBulkBreakEnabled(boolean value) {
		bulkBreakEnabled = value;
	}

	/** 一括破壊にシュルカーピッカーを持っていることを求めるか（設計書 4.11.3、決定 #66）。 */
	public static boolean bulkBreakRequirePicker() {
		return bulkBreakRequirePicker;
	}

	public static void setBulkBreakRequirePicker(boolean value) {
		bulkBreakRequirePicker = value;
	}

	/** 1回の一括破壊で壊す数の上限（起点を含む）。 */
	public static int bulkBreakMaxBlocks() {
		return bulkBreakMaxBlocks;
	}

	public static void setBulkBreakMaxBlocks(int value) {
		bulkBreakMaxBlocks = BulkBreakRules.clampMaxBlocks(value);
	}

	public static boolean bulkBreakGatherDrops() {
		return bulkBreakGatherDrops;
	}

	public static void setBulkBreakGatherDrops(boolean value) {
		bulkBreakGatherDrops = value;
	}

	public static double bulkBreakHardnessMargin() {
		return bulkBreakHardnessMargin;
	}

	public static void setBulkBreakHardnessMargin(double value) {
		bulkBreakHardnessMargin = BulkBreakRules.clampHardnessMargin(value);
	}

	/** 一括破壊してよい加工品（ブロックかアイテムの ID。設計書 4.11.3、決定 #75）。変更できない集合。 */
	public static Set<Identifier> bulkBreakProcessedAllowed() {
		return bulkBreakProcessedAllowed;
	}

	/** YACL の一覧で編集するための文字列（ID の順）。 */
	public static List<String> bulkBreakProcessedAllowedStrings() {
		return bulkBreakProcessedAllowed.stream().map(Identifier::toString).toList();
	}

	/** 文字列から ID にする。名前空間が無ければ minecraft。空の行や ID にできない文字列は捨てる（ログに警告）。 */
	public static void setBulkBreakProcessedAllowed(Collection<String> values) {
		bulkBreakProcessedAllowed = parseIds(values);
	}

	static Set<Identifier> parseIds(Collection<String> values) {
		Set<Identifier> ids = new LinkedHashSet<>();
		for (String value : values) {
			if (value == null || value.isBlank()) {
				continue;
			}
			Identifier id = Identifier.tryParse(value.trim().toLowerCase(Locale.ROOT));
			if (id == null) {
				AkShulkerPicker.LOGGER.warn("Config bulkBreakProcessedAllowed: '{}' is not a valid ID; ignored.", value);
				continue;
			}
			ids.add(id);
		}
		return Collections.unmodifiableSet(ids);
	}

	public static SneakMode bulkBreakSneak() {
		return bulkBreakSneak;
	}

	public static void setBulkBreakSneak(SneakMode value) {
		bulkBreakSneak = value;
	}

	public static boolean bulkBreakPreview() {
		return bulkBreakPreview;
	}

	public static void setBulkBreakPreview(boolean value) {
		bulkBreakPreview = value;
	}

	/** 道具の種類ごとの壊し方の候補（クライアント側）。 */
	public static synchronized ToolShapes toolShapes(ToolKind kind) {
		return TOOL_SHAPES.get(kind);
	}

	public static synchronized void setToolShapes(ToolKind kind, ToolShapes shapes) {
		TOOL_SHAPES.put(kind, shapes);
	}

	private static synchronized void resetToolShapes() {
		for (ToolKind kind : ToolKind.values()) {
			TOOL_SHAPES.put(kind, ToolShapes.defaults(kind));
		}
	}

	/** 設定ファイルのキー（bulkBreakPickaxe など）。 */
	public static String toolKey(ToolKind kind) {
		return "bulkBreak" + Character.toUpperCase(kind.id().charAt(0)) + kind.id().substring(1);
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
			// 0.0.6 までの swapFullShulker はピッカーごとの設定に移したので読まない（設計書 5.4）
			nearFullThreshold = clampNearFullThreshold(readNumber(json, "nearFullThreshold", DEFAULT_NEAR_FULL_THRESHOLD));
			itemListBeside = readBoolean(json, "itemListBeside", DEFAULT_ITEM_LIST_BESIDE);
			bulkBreakEnabled = readBoolean(json, "bulkBreakEnabled", DEFAULT_BULK_BREAK_ENABLED);
			bulkBreakRequirePicker = readBoolean(json, "bulkBreakRequirePicker", DEFAULT_BULK_BREAK_REQUIRE_PICKER);
			bulkBreakMaxBlocks = BulkBreakRules.clampMaxBlocks((int) readNumber(json, "bulkBreakMaxBlocks", DEFAULT_BULK_BREAK_MAX_BLOCKS));
			bulkBreakGatherDrops = readBoolean(json, "bulkBreakGatherDrops", DEFAULT_BULK_BREAK_GATHER_DROPS);
			bulkBreakHardnessMargin = BulkBreakRules.clampHardnessMargin(
					readNumber(json, "bulkBreakHardnessMargin", DEFAULT_BULK_BREAK_HARDNESS_MARGIN));
			bulkBreakProcessedAllowed = parseIds(readStrings(json, "bulkBreakProcessedAllowed"));
			bulkBreakSneak = readSneak(json);
			bulkBreakPreview = readBoolean(json, "bulkBreakPreview", DEFAULT_BULK_BREAK_PREVIEW);
			List<String> warnings = new ArrayList<>();
			for (ToolKind kind : ToolKind.values()) {
				setToolShapes(kind, ToolShapes.fromJson(json.get(toolKey(kind)), kind, warnings));
			}
			for (String warning : warnings) {
				AkShulkerPicker.LOGGER.warn("Config bulk break shapes: {}; using default values for it.", warning);
			}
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

	private static double readNumber(JsonObject json, String key, double fallback) {
		JsonElement element = json.get(key);
		if (element == null) {
			return fallback;
		}
		if (element instanceof JsonPrimitive primitive && primitive.isNumber()) {
			return primitive.getAsDouble();
		}
		AkShulkerPicker.LOGGER.warn("Config key '{}' is not a number; using default value {}.", key, fallback);
		return fallback;
	}

	/** 文字列の配列。キーが無ければ空。配列でなければ警告を出して空。文字列でない要素は捨てる。 */
	private static List<String> readStrings(JsonObject json, String key) {
		JsonElement element = json.get(key);
		if (element == null) {
			return List.of();
		}
		if (!(element instanceof JsonArray array)) {
			AkShulkerPicker.LOGGER.warn("Config key '{}' is not an array of strings; using an empty list.", key);
			return List.of();
		}
		List<String> values = new ArrayList<>();
		for (JsonElement item : array) {
			if (item instanceof JsonPrimitive primitive && primitive.isString()) {
				values.add(primitive.getAsString());
			} else {
				AkShulkerPicker.LOGGER.warn("Config key '{}': {} is not a string; ignored.", key, item);
			}
		}
		return values;
	}

	private static SneakMode readSneak(JsonObject json) {
		JsonElement element = json.get("bulkBreakSneak");
		if (element == null) {
			return DEFAULT_BULK_BREAK_SNEAK;
		}
		if (element instanceof JsonPrimitive primitive && primitive.isString()) {
			SneakMode mode = SneakMode.byId(primitive.getAsString().toLowerCase(Locale.ROOT));
			if (mode != null) {
				return mode;
			}
		}
		AkShulkerPicker.LOGGER.warn("Config key 'bulkBreakSneak' is not one of pause / ignore / only; using default value.");
		return DEFAULT_BULK_BREAK_SNEAK;
	}

	private static void resetToDefaults() {
		enabled = DEFAULT_ENABLED;
		matchComponents = DEFAULT_MATCH_COMPONENTS;
		showTooltipContents = DEFAULT_SHOW_TOOLTIP_CONTENTS;
		nearFullThreshold = DEFAULT_NEAR_FULL_THRESHOLD;
		itemListBeside = DEFAULT_ITEM_LIST_BESIDE;
		bulkBreakEnabled = DEFAULT_BULK_BREAK_ENABLED;
		bulkBreakRequirePicker = DEFAULT_BULK_BREAK_REQUIRE_PICKER;
		bulkBreakMaxBlocks = DEFAULT_BULK_BREAK_MAX_BLOCKS;
		bulkBreakGatherDrops = DEFAULT_BULK_BREAK_GATHER_DROPS;
		bulkBreakHardnessMargin = DEFAULT_BULK_BREAK_HARDNESS_MARGIN;
		bulkBreakProcessedAllowed = Set.of();
		bulkBreakSneak = DEFAULT_BULK_BREAK_SNEAK;
		bulkBreakPreview = DEFAULT_BULK_BREAK_PREVIEW;
		resetToolShapes();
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
		json.addProperty("nearFullThreshold", nearFullThreshold);
		json.addProperty("itemListBeside", itemListBeside);
		json.addProperty("bulkBreakEnabled", bulkBreakEnabled);
		json.addProperty("bulkBreakRequirePicker", bulkBreakRequirePicker);
		json.addProperty("bulkBreakMaxBlocks", bulkBreakMaxBlocks);
		json.addProperty("bulkBreakGatherDrops", bulkBreakGatherDrops);
		json.addProperty("bulkBreakHardnessMargin", bulkBreakHardnessMargin);
		JsonArray allowed = new JsonArray();
		bulkBreakProcessedAllowedStrings().forEach(allowed::add);
		json.add("bulkBreakProcessedAllowed", allowed);
		json.addProperty("bulkBreakSneak", bulkBreakSneak.id());
		json.addProperty("bulkBreakPreview", bulkBreakPreview);
		for (ToolKind kind : ToolKind.values()) {
			json.add(toolKey(kind), toolShapes(kind).toJson());
		}
		try {
			Files.createDirectories(path.getParent());
			Files.writeString(path, GSON.toJson(json), StandardCharsets.UTF_8);
		} catch (IOException e) {
			AkShulkerPicker.LOGGER.error("Failed to write config {}", path, e);
		}
	}
}
