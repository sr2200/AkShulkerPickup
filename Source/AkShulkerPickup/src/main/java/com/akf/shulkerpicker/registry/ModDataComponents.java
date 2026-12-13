package com.akf.shulkerpicker.registry;

import com.akf.shulkerpicker.AkShulkerPicker;
import java.util.function.UnaryOperator;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.ItemContainerContents;

/** ピッカーの設定を持つデータコンポーネント（設計書 5.1）。無いことで「未登録」「フィルターなし」「動作中」「入れ替えあり」「除外モードでない」「中身に合わせない」を表す。 */
public final class ModDataComponents {
	/** 登録シュルカー。ItemStack は書き換えられるので、変更できない ItemStackTemplate で持つ。 */
	public static final DataComponentType<ItemStackTemplate> STORED_SHULKER = register("stored_shulker",
			b -> b.persistent(ItemStackTemplate.CODEC).networkSynchronized(ItemStackTemplate.STREAM_CODEC).cacheEncoding());

	/** フィルター（9スロットの見本）。 */
	public static final DataComponentType<ItemContainerContents> FILTER = register("filter",
			b -> b.persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC).cacheEncoding());

	/** あれば一時停止中。item model の has_component で見た目を切り替えるため Unit にする。 */
	public static final DataComponentType<Unit> PAUSED = register("paused",
			b -> b.persistent(Unit.CODEC).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

	/** あれば満杯のシュルカーを空のシュルカーと入れ替えない（設計書 4.5.2）。既定の「入れ替える」は、無いことで表す。 */
	public static final DataComponentType<Unit> NO_SWAP = register("no_swap",
			b -> b.persistent(Unit.CODEC).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

	/** あればフィルターの除外モード（フィルターに合わないものをしまう。設計書 4.5.1、決定 #59）。 */
	public static final DataComponentType<Unit> FILTER_EXCLUDE = register("filter_exclude",
			b -> b.persistent(Unit.CODEC).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

	/** あれば中身に合わせる（シュルカーに入っているアイテムも見本として扱う。設計書 4.5.1、決定 #69）。 */
	public static final DataComponentType<Unit> MATCH_CONTENTS = register("match_contents",
			b -> b.persistent(Unit.CODEC).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

	/** あればホットバーへの補充をする（使い切ったら同じアイテムを補充する。設計書 4.12、決定 #74）。 */
	public static final DataComponentType<Unit> REFILL_HOTBAR = register("refill_hotbar",
			b -> b.persistent(Unit.CODEC).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

	/**
	 * 見本の ItemStack に付ける。あればタグの見本で、照合はこのタグで行う（設計書 4.6.2、決定 #70）。
	 * ItemStack は代表のアイテムで、見た目のためだけに使う。ピッカーには付けない。
	 */
	public static final DataComponentType<TagKey<Item>> FILTER_TAG = register("filter_tag",
			b -> b.persistent(TagKey.codec(Registries.ITEM)).networkSynchronized(TagKey.streamCodec(Registries.ITEM)));

	private ModDataComponents() {
	}

	private static <T> DataComponentType<T> register(String name, UnaryOperator<DataComponentType.Builder<T>> builder) {
		return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, AkShulkerPicker.id(name),
				builder.apply(DataComponentType.builder()).build());
	}

	public static void init() {
		// クラスを読み込んで static フィールドを登録させる
	}
}
