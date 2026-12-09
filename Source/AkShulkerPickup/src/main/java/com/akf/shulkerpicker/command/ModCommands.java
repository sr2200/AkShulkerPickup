package com.akf.shulkerpicker.command;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.network.ServerConfigPayload;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** /ak_shulker_picker reload（権限レベル 2。設計書 5.4）。 */
public final class ModCommands {
	private ModCommands() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext context,
			Commands.CommandSelection selection) {
		dispatcher.register(Commands.literal(AkShulkerPicker.MOD_ID)
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.literal("reload").executes(ctx -> {
					CommandSourceStack source = ctx.getSource();
					ModConfig.LoadResult result = ModConfig.load();
					ServerConfigPayload.broadcast(source.getServer());
					if (result == ModConfig.LoadResult.INVALID) {
						source.sendFailure(Component.translatable("command." + AkShulkerPicker.MOD_ID + ".reload.invalid"));
						return 0;
					}
					source.sendSuccess(() -> Component.translatable("command." + AkShulkerPicker.MOD_ID + ".reload.success"), true);
					return 1;
				})));
	}
}
