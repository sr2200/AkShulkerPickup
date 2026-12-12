package com.akf.shulkerpicker;

import com.akf.shulkerpicker.bulkbreak.BulkBreakHandler;
import com.akf.shulkerpicker.bulkbreak.BulkBreakState;
import com.akf.shulkerpicker.bulkbreak.DropGatherer;
import com.akf.shulkerpicker.command.ModCommands;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.logic.HotbarRefill;
import com.akf.shulkerpicker.logic.PickerBlockInteraction;
import com.akf.shulkerpicker.network.BulkBreakModePayload;
import com.akf.shulkerpicker.network.ServerConfigPayload;
import com.akf.shulkerpicker.network.SetFilterSamplePayload;
import com.akf.shulkerpicker.registry.ModDataComponents;
import com.akf.shulkerpicker.registry.ModItems;
import com.akf.shulkerpicker.registry.ModMenus;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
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
		PayloadTypeRegistry.serverboundPlay().register(BulkBreakModePayload.TYPE, BulkBreakModePayload.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(BulkBreakModePayload.TYPE, BulkBreakModePayload::handle);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			BulkBreakState.remove(handler.getPlayer());
			HotbarRefill.remove(handler.getPlayer());
		});

		// 一括破壊（設計書 4.11）
		PlayerBlockBreakEvents.BEFORE.register(BulkBreakHandler::before);
		PlayerBlockBreakEvents.AFTER.register(BulkBreakHandler::after);
		PlayerBlockBreakEvents.CANCELED.register(BulkBreakHandler::canceled);
		ServerEntityEvents.ENTITY_LOAD.register(DropGatherer::onEntityLoad);
		ServerTickEvents.END_SERVER_TICK.register(server -> BulkBreakHandler.endTick());

		// ホットバーへの補充（設計書 4.12）。手に持っていたものを覚えるだけなので、ほかの処理より先に登録する
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> HotbarRefill.onUse(player, level, hand));
		UseItemCallback.EVENT.register(HotbarRefill::onUse);
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> HotbarRefill.onUse(player, level, hand));
		ServerTickEvents.END_SERVER_TICK.register(HotbarRefill::endTick);

		UseBlockCallback.EVENT.register(PickerBlockInteraction::interact);
		CommandRegistrationCallback.EVENT.register(ModCommands::register);
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
