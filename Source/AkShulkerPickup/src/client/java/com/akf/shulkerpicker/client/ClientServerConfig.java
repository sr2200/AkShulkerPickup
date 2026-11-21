package com.akf.shulkerpicker.client;

import com.akf.shulkerpicker.config.ModConfig;

/**
 * サーバーから受け取った設定（設計書 8章）。ツールチップの表示のためだけに使う。
 * 自動収納や照合の判定は、いつもサーバー側の ModConfig で行う。
 */
public final class ClientServerConfig {
	private static volatile boolean enabled = ModConfig.DEFAULT_ENABLED;
	private static volatile boolean matchComponents = ModConfig.DEFAULT_MATCH_COMPONENTS;

	private ClientServerConfig() {
	}

	public static boolean enabled() {
		return enabled;
	}

	public static boolean matchComponents() {
		return matchComponents;
	}

	public static void set(boolean enabled, boolean matchComponents) {
		ClientServerConfig.enabled = enabled;
		ClientServerConfig.matchComponents = matchComponents;
	}

	/** 切断したら既定値に戻す。 */
	public static void reset() {
		set(ModConfig.DEFAULT_ENABLED, ModConfig.DEFAULT_MATCH_COMPONENTS);
	}
}
