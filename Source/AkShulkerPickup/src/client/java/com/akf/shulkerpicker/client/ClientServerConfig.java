package com.akf.shulkerpicker.client;

import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.network.ServerConfigPayload;
import java.util.Set;
import net.minecraft.resources.Identifier;

/**
 * サーバーから受け取った設定（設計書 8章）。ツールチップ、一括破壊の HUD と枠の表示のためだけに使う。
 * 自動収納、照合、一括破壊の判定は、いつもサーバー側の ModConfig で行う。
 */
public final class ClientServerConfig {
	private static volatile boolean enabled = ModConfig.DEFAULT_ENABLED;
	private static volatile boolean matchComponents = ModConfig.DEFAULT_MATCH_COMPONENTS;
	private static volatile boolean bulkBreakEnabled = ModConfig.DEFAULT_BULK_BREAK_ENABLED;
	private static volatile boolean bulkBreakRequirePicker = ModConfig.DEFAULT_BULK_BREAK_REQUIRE_PICKER;
	private static volatile int bulkBreakMaxBlocks = ModConfig.DEFAULT_BULK_BREAK_MAX_BLOCKS;
	private static volatile double bulkBreakHardnessMargin = ModConfig.DEFAULT_BULK_BREAK_HARDNESS_MARGIN;
	private static volatile Set<Identifier> bulkBreakProcessedAllowed = Set.of();

	private ClientServerConfig() {
	}

	public static boolean enabled() {
		return enabled;
	}

	public static boolean matchComponents() {
		return matchComponents;
	}

	public static boolean bulkBreakEnabled() {
		return bulkBreakEnabled;
	}

	public static boolean bulkBreakRequirePicker() {
		return bulkBreakRequirePicker;
	}

	public static int bulkBreakMaxBlocks() {
		return bulkBreakMaxBlocks;
	}

	public static double bulkBreakHardnessMargin() {
		return bulkBreakHardnessMargin;
	}

	/** 一括破壊してよい加工品（決定 #75）。 */
	public static Set<Identifier> bulkBreakProcessedAllowed() {
		return bulkBreakProcessedAllowed;
	}

	public static void set(boolean enabled, boolean matchComponents) {
		ClientServerConfig.enabled = enabled;
		ClientServerConfig.matchComponents = matchComponents;
	}

	public static void set(ServerConfigPayload payload) {
		set(payload.enabled(), payload.matchComponents());
		bulkBreakEnabled = payload.bulkBreakEnabled();
		bulkBreakRequirePicker = payload.bulkBreakRequirePicker();
		bulkBreakMaxBlocks = payload.bulkBreakMaxBlocks();
		bulkBreakHardnessMargin = payload.bulkBreakHardnessMargin();
		bulkBreakProcessedAllowed = Set.copyOf(payload.bulkBreakProcessedAllowed());
	}

	/** 切断したら既定値に戻す。 */
	public static void reset() {
		set(ModConfig.DEFAULT_ENABLED, ModConfig.DEFAULT_MATCH_COMPONENTS);
		bulkBreakEnabled = ModConfig.DEFAULT_BULK_BREAK_ENABLED;
		bulkBreakRequirePicker = ModConfig.DEFAULT_BULK_BREAK_REQUIRE_PICKER;
		bulkBreakMaxBlocks = ModConfig.DEFAULT_BULK_BREAK_MAX_BLOCKS;
		bulkBreakHardnessMargin = ModConfig.DEFAULT_BULK_BREAK_HARDNESS_MARGIN;
		bulkBreakProcessedAllowed = Set.of();
	}
}
