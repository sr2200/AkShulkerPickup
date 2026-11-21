package com.akf.shulkerpicker;

import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;

/**
 * 単体テストで ItemStack を使うための初期化。
 * 26.x ではアイテムの既定コンポーネントがデータパックの読み込み時に結び付けられるので、ここで結び付ける。
 */
public final class MinecraftTestBootstrap {
	private static boolean done;

	private MinecraftTestBootstrap() {
	}

	public static synchronized void init() {
		if (done) {
			return;
		}
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		HolderLookup.Provider lookup = VanillaRegistries.createWorldLookup();
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(lookup).forEach(DataComponentInitializers.PendingComponents::apply);
		done = true;
	}
}
