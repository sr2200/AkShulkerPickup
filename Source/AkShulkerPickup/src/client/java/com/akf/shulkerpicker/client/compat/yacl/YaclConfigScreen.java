package com.akf.shulkerpicker.client.compat.yacl;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.bulkbreak.BulkBreakRules;
import com.akf.shulkerpicker.bulkbreak.SneakMode;
import com.akf.shulkerpicker.bulkbreak.ToolKind;
import com.akf.shulkerpicker.client.bulkbreak.BulkBreakSettingsScreen;
import com.akf.shulkerpicker.client.bulkbreak.ClientBulkBreakState;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.network.ServerConfigPayload;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.ListOption;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.DoubleFieldControllerBuilder;
import dev.isxander.yacl3.api.controller.DoubleSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.StringControllerBuilder;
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
						.option(Option.<Double>createBuilder()
								.name(tr("nearFullThreshold"))
								.description(OptionDescription.of(tr("nearFullThreshold.description")))
								.binding(ModConfig.DEFAULT_NEAR_FULL_THRESHOLD, ModConfig::nearFullThreshold, ModConfig::setNearFullThreshold)
								.controller(option -> DoubleSliderControllerBuilder.create(option)
										.range(ModConfig.MIN_NEAR_FULL_THRESHOLD, ModConfig.MAX_NEAR_FULL_THRESHOLD)
										.step(0.05)
										.formatValue(value -> Component.literal(Math.round(value * 100) + "%")))
								.build())
						.option(booleanOption("showTooltipContents", ModConfig.DEFAULT_SHOW_TOOLTIP_CONTENTS, ModConfig::showTooltipContents, ModConfig::setShowTooltipContents))
						.option(booleanOption("itemListBeside", ModConfig.DEFAULT_ITEM_LIST_BESIDE, ModConfig::itemListBeside, ModConfig::setItemListBeside))
						.build())
				.category(bulkBreakCategory())
				.save(YaclConfigScreen::save)
				.build()
				.generateScreen(parent);
	}

	/** 一括破壊（設計書 4.11、5.4）。壊し方の候補はマス目の画面で編集するので、ここにはそれを開くボタンだけを置く。 */
	private static ConfigCategory bulkBreakCategory() {
		return ConfigCategory.createBuilder()
				.name(tr("category.bulk_break"))
				.option(ButtonOption.createBuilder()
						.name(tr("editShapes"))
						.description(OptionDescription.of(tr("editShapes.description")))
						.action(screen -> {
							Minecraft minecraft = Minecraft.getInstance();
							ToolKind kind = minecraft.player != null ? ToolKind.of(minecraft.player.getMainHandItem()) : null;
							minecraft.gui.setScreen(new BulkBreakSettingsScreen(screen, kind != null ? kind : ToolKind.PICKAXE));
						})
						.build())
				.option(Option.<SneakMode>createBuilder()
						.name(tr("bulkBreakSneak"))
						.description(OptionDescription.of(tr("bulkBreakSneak.description")))
						.binding(ModConfig.DEFAULT_BULK_BREAK_SNEAK, ModConfig::bulkBreakSneak, ModConfig::setBulkBreakSneak)
						.controller(option -> EnumControllerBuilder.create(option)
								.enumClass(SneakMode.class)
								.formatValue(mode -> tr("bulkBreakSneak." + mode.id())))
						.build())
				.option(booleanOption("bulkBreakPreview", ModConfig.DEFAULT_BULK_BREAK_PREVIEW, ModConfig::bulkBreakPreview, ModConfig::setBulkBreakPreview))
				.option(booleanOption("bulkBreakEnabled", ModConfig.DEFAULT_BULK_BREAK_ENABLED, ModConfig::bulkBreakEnabled, ModConfig::setBulkBreakEnabled))
				.option(booleanOption("bulkBreakRequirePicker", ModConfig.DEFAULT_BULK_BREAK_REQUIRE_PICKER, ModConfig::bulkBreakRequirePicker, ModConfig::setBulkBreakRequirePicker))
				.option(Option.<Integer>createBuilder()
						.name(tr("bulkBreakMaxBlocks"))
						.description(OptionDescription.of(tr("bulkBreakMaxBlocks.description")))
						.binding(ModConfig.DEFAULT_BULK_BREAK_MAX_BLOCKS, ModConfig::bulkBreakMaxBlocks, ModConfig::setBulkBreakMaxBlocks)
						.controller(option -> IntegerSliderControllerBuilder.create(option)
								.range(BulkBreakRules.MIN_MAX_BLOCKS, BulkBreakRules.MAX_MAX_BLOCKS)
								.step(1))
						.build())
				.option(Option.<Double>createBuilder()
						.name(tr("bulkBreakHardnessMargin"))
						.description(OptionDescription.of(tr("bulkBreakHardnessMargin.description")))
						.binding(ModConfig.DEFAULT_BULK_BREAK_HARDNESS_MARGIN, ModConfig::bulkBreakHardnessMargin, ModConfig::setBulkBreakHardnessMargin)
						.controller(option -> DoubleFieldControllerBuilder.create(option)
								.range(BulkBreakRules.MIN_HARDNESS_MARGIN, BulkBreakRules.MAX_HARDNESS_MARGIN))
						.build())
				.option(booleanOption("bulkBreakGatherDrops", ModConfig.DEFAULT_BULK_BREAK_GATHER_DROPS, ModConfig::bulkBreakGatherDrops, ModConfig::setBulkBreakGatherDrops))
				// 一括破壊してよい加工品（決定 #75）。ID を1行に1つ
				.group(ListOption.<String>createBuilder()
						.name(tr("bulkBreakProcessedAllowed"))
						.description(OptionDescription.of(tr("bulkBreakProcessedAllowed.description")))
						.binding(ModConfig.DEFAULT_BULK_BREAK_PROCESSED_ALLOWED, ModConfig::bulkBreakProcessedAllowedStrings,
								ModConfig::setBulkBreakProcessedAllowed)
						.controller(StringControllerBuilder::create)
						.initial("minecraft:")
						.collapsed(true)
						.build())
				.build();
	}

	private static Option<Boolean> booleanOption(String key, boolean defaultValue, Supplier<Boolean> getter, Consumer<Boolean> setter) {
		return Option.<Boolean>createBuilder()
				.name(tr(key))
				.description(OptionDescription.of(tr(key + ".description")))
				.binding(defaultValue, getter, setter)
				.controller(TickBoxControllerBuilder::create)
				.build();
	}

	/** ファイルへ書き、シングルプレイなら内部サーバーから全員へ送り直す（設計書 5.4）。一括破壊の状態もサーバーへ送り直す。 */
	private static void save() {
		ModConfig.save();
		MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
		if (server != null) {
			server.execute(() -> ServerConfigPayload.broadcast(server));
		}
		ClientBulkBreakState.send();
	}

	private static Component tr(String name) {
		return Component.translatable("config." + AkShulkerPicker.MOD_ID + "." + name);
	}
}
