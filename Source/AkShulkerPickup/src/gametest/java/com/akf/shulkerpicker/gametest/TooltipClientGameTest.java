package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.logic.PickerFilter;
import net.minecraft.tags.ItemTags;
import com.akf.shulkerpicker.network.ServerConfigPayload;
import com.akf.shulkerpicker.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

/**
 * ピッカーのツールチップ（設計書 4.1）。実際に getTooltipLines で作った行を調べる。
 * <ul>
 * <li>未登録：「登録なし」「動作中」「フィルターなし」と注意書き
 * <li>登録済み：シュルカーの名前と使用中スロット数、中身の多い順の上位5種類と「…ほか n 種類」
 * <li>一時停止と除外フィルター：「一時停止」「除外フィルター」と見本の名前
 * <li>設定 showTooltipContents がオフ：中身とフィルターを出さない
 * <li>サーバーの設定 enabled がオフ：「サーバー設定で無効」（ServerConfigPayload で届いたとき）
 * </ul>
 */
public class TooltipClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) {
			return; // shots.bat の時は撮影だけ
		}
		List<String> problems = new ArrayList<>();
		boolean showBefore = ModConfig.showTooltipContents();
		boolean enabledBefore = ModConfig.enabled();
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitTicks(5);

			// 1. 未登録
			ItemStack empty = new ItemStack(ModItems.SHULKER_PICKER);
			problems.addAll(check(context, "未登録", empty,
					List.of(tr("not_registered"), tr("active"), tr("filter_none"), tr("warning")),
					List.of(tr("paused"), tr("server_disabled"))));

			// 2. 登録済み：7種類 8スロット。多い順に 丸石128・土50・鉄40・金30・エメラルド20 が出て、ダイヤ10・石炭5 は「ほか2種類」
			ItemStack shulker = new ItemStack(Items.DYED_SHULKER_BOX.red());
			List<ItemStack> contents = new ArrayList<>(PickerData.getContents(shulker));
			contents.set(0, new ItemStack(Items.DIAMOND, 10));
			contents.set(1, new ItemStack(Items.COBBLESTONE, 64));
			contents.set(2, new ItemStack(Items.COBBLESTONE, 64));
			contents.set(3, new ItemStack(Items.DIRT, 50));
			contents.set(4, new ItemStack(Items.IRON_INGOT, 40));
			contents.set(5, new ItemStack(Items.GOLD_INGOT, 30));
			contents.set(6, new ItemStack(Items.EMERALD, 20));
			contents.set(7, new ItemStack(Items.COAL, 5));
			PickerData.setContents(shulker, contents);
			ItemStack registered = new ItemStack(ModItems.SHULKER_PICKER);
			PickerData.setStored(registered, shulker);
			List<Component> top = List.of(
					entry(Items.COBBLESTONE, 128), entry(Items.DIRT, 50), entry(Items.IRON_INGOT, 40),
					entry(Items.GOLD_INGOT, 30), entry(Items.EMERALD, 20));
			List<Component> mustRegistered = new ArrayList<>(List.of(
					tr("registered", shulker.getHoverName(), 8, PickerData.SHULKER_SIZE), tr("content_more", 2), tr("active")));
			mustRegistered.addAll(top);
			problems.addAll(check(context, "登録済み", registered, mustRegistered,
					List.of(entry(Items.DIAMOND, 10), entry(Items.COAL, 5), tr("not_registered"))));
			problems.addAll(checkOrder(context, "登録済み（多い順）", registered, top));

			// 3. 一時停止・除外フィルター
			ItemStack paused = registered.copy();
			PickerData.setPaused(paused, true);
			PickerData.setFilter(paused, List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.DIRT)));
			PickerData.setExcludesFilter(paused, true);
			problems.addAll(check(context, "一時停止・除外", paused,
					List.of(tr("paused"), tr("filter_exclude"), sample(Items.COBBLESTONE), sample(Items.DIRT)),
					List.of(tr("active"), tr("filter"), tr("filter_none"))));

			// 3b. タグの見本はタグの ID で出す。中身に合わせるなら行を足し、フィルターが空でも「すべて収納」は出さない（決定 #69、#70）
			ItemStack tagged = registered.copy();
			ItemStack logs = context.computeOnClient(client -> PickerFilter.tagSample(ItemTags.LOGS, client.player.connection.enabledFeatures()));
			PickerData.setFilter(tagged, List.of(logs));
			PickerData.setMatchesContents(tagged, true);
			problems.addAll(check(context, "タグの見本・中身に合わせる", tagged,
					List.of(tr("filter"), Component.literal("  #minecraft:logs"), tr("match_contents")),
					List.of(sample(logs.getItem()), tr("filter_none"))));
			ItemStack contentsOnly = registered.copy();
			PickerData.setMatchesContents(contentsOnly, true);
			problems.addAll(check(context, "中身に合わせる・フィルターなし", contentsOnly,
					List.of(tr("match_contents")), List.of(tr("filter_none"))));

			// 4. showTooltipContents がオフ：登録状態と動作状態は出すが、中身とフィルターは出さない
			ModConfig.setShowTooltipContents(false);
			problems.addAll(check(context, "中身を出さない設定", paused,
					List.of(tr("registered", shulker.getHoverName(), 8, PickerData.SHULKER_SIZE), tr("paused"), tr("warning")),
					List.of(entry(Items.COBBLESTONE, 128), tr("content_more", 2), tr("filter_exclude"), sample(Items.DIRT))));
			ModConfig.setShowTooltipContents(showBefore);

			// 5. サーバーの設定で無効（サーバーから ServerConfigPayload が届いたとき）
			singleplayer.getServer().runOnServer(server -> {
				ModConfig.setEnabled(false);
				ServerConfigPayload.broadcast(server);
			});
			context.waitTicks(5);
			problems.addAll(check(context, "サーバー設定で無効", registered,
					List.of(tr("server_disabled")), List.of(tr("active"))));
			singleplayer.getServer().runOnServer(server -> {
				ModConfig.setEnabled(enabledBefore);
				ServerConfigPayload.broadcast(server);
			});
			context.waitTicks(5);
			problems.addAll(check(context, "サーバー設定を戻したあと", registered,
					List.of(tr("active")), List.of(tr("server_disabled"))));
		} finally {
			ModConfig.setShowTooltipContents(showBefore);
			ModConfig.setEnabled(enabledBefore);
		}
		if (!problems.isEmpty()) {
			throw new AssertionError("ツールチップに問題があります:\n  " + String.join("\n  ", problems));
		}
	}

	/** must の行がすべてあり、mustNot の行が1つも無いこと。 */
	private static List<String> check(ClientGameTestContext context, String where, ItemStack stack, List<Component> must, List<Component> mustNot) {
		return context.computeOnClient(client -> {
			List<String> lines = lines(client, stack);
			List<String> found = new ArrayList<>();
			for (Component line : must) {
				if (!lines.contains(line.getString())) {
					found.add(where + ": 「" + line.getString() + "」が無い " + lines);
				}
			}
			for (Component line : mustNot) {
				if (lines.contains(line.getString())) {
					found.add(where + ": 「" + line.getString() + "」が出ている");
				}
			}
			return found;
		});
	}

	/** ordered の行がこの順に並んでいること。 */
	private static List<String> checkOrder(ClientGameTestContext context, String where, ItemStack stack, List<Component> ordered) {
		return context.computeOnClient(client -> {
			List<String> lines = lines(client, stack);
			int last = -1;
			for (Component line : ordered) {
				int index = lines.indexOf(line.getString());
				if (index <= last) {
					return List.of(where + ": 並び順が違う " + lines);
				}
				last = index;
			}
			return List.of();
		});
	}

	private static List<String> lines(net.minecraft.client.Minecraft client, ItemStack stack) {
		return stack.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL).stream()
				.map(Component::getString)
				.toList();
	}

	private static Component tr(String name, Object... args) {
		return Component.translatable("tooltip." + AkShulkerPicker.MOD_ID + "." + name, args);
	}

	private static Component entry(Item item, int count) {
		return tr("content_entry", new ItemStack(item).getHoverName(), count);
	}

	private static Component sample(Item item) {
		return Component.literal("  ").append(new ItemStack(item).getHoverName());
	}
}
