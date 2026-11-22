package com.akf.shulkerpicker.client.compat.yacl;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.network.ServerConfigPayload;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/** YACL で作る設定画面（設計書 6章）。YACL のクラスを参照するのはこのパッケージだけ。 */
public final class YaclConfigScreen {
	private YaclConfigScreen() {
	}

	public static Screen create(Screen parent) {
		return YetAnotherConfigLib.createBuilder()
				.title(tr("title"))
				.category(ConfigCategory.createBuilder()
						.name(tr("category.general"))
						.option(booleanOption("enabled", ModConfig.DEFAULT_ENABLED, ModConfig::enabled, ModConfig::setEnabled))
						.option(booleanOption("matchComponents", ModConfig.DEFAULT_MATCH_COMPONENTS, ModConfig::matchComponents, ModConfig::setMatchComponents))
						.option(booleanOption("swapFullShulker", ModConfig.DEFAULT_SWAP_FULL_SHULKER, ModConfig::swapFullShulker, ModConfig::setSwapFullShulker))
						.option(booleanOption("showTooltipContents", ModConfig.DEFAULT_SHOW_TOOLTIP_CONTENTS, ModConfig::showTooltipContents, ModConfig::setShowTooltipContents))
						.option(booleanOption("itemListBeside", ModConfig.DEFAULT_ITEM_LIST_BESIDE, ModConfig::itemListBeside, ModConfig::setItemListBeside))
						.build())
				.save(YaclConfigScreen::save)
				.build()
				.generateScreen(parent);
	}

	private static Option<Boolean> booleanOption(String key, boolean defaultValue, Supplier<Boolean> getter, Consumer<Boolean> setter) {
		return Option.<Boolean>createBuilder()
				.name(tr(key))
				.description(OptionDescription.of(tr(key + ".description")))
				.binding(defaultValue, getter, setter)
				.controller(TickBoxControllerBuilder::create)
				.build();
	}

	/** ファイルへ書き、シングルプレイなら内部サーバーから全員へ送り直す（設計書 5.4）。 */
	private static void save() {
		ModConfig.save();
		MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
		if (server != null) {
			server.execute(() -> ServerConfigPayload.broadcast(server));
		}
	}

	private static Component tr(String name) {
		return Component.translatable("config." + AkShulkerPicker.MOD_ID + "." + name);
	}
}
