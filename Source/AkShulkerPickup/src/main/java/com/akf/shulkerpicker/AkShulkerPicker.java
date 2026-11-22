package com.akf.shulkerpicker;

import com.akf.shulkerpicker.command.ModCommands;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.logic.PickerBlockInteraction;
import com.akf.shulkerpicker.network.ServerConfigPayload;
import com.akf.shulkerpicker.network.SetFilterSamplePayload;
import com.akf.shulkerpicker.registry.ModDataComponents;
import com.akf.shulkerpicker.registry.ModItems;
import com.akf.shulkerpicker.registry.ModMenus;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Mod 全体の登録を行う（設計書 7.1）。 */
public class AkShulkerPicker implements ModInitializer {
	public static final String MOD_ID = "ak_shulker_picker";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModConfig.load();

		ModDataComponents.init();
		ModItems.init();
		ModMenus.init();

		PayloadTypeRegistry.clientboundPlay().register(ServerConfigPayload.TYPE, ServerConfigPayload.STREAM_CODEC);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sender.sendPacket(ServerConfigPayload.current()));
		PayloadTypeRegistry.serverboundPlay().register(SetFilterSamplePayload.TYPE, SetFilterSamplePayload.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SetFilterSamplePayload.TYPE, SetFilterSamplePayload::handle);

		UseBlockCallback.EVENT.register(PickerBlockInteraction::interact);
		CommandRegistrationCallback.EVENT.register(ModCommands::register);
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
