package com.akf.shulkerpicker.logic;

import com.akf.shulkerpicker.AkShulkerPicker;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

/** アクションバーのメッセージと、バンドル式の操作の効果音（設計書 4.2）。 */
public final class PickerFeedback {
	private PickerFeedback() {
	}

	/** サーバー側でアクションバーにメッセージを出す。キーは message.ak_shulker_picker.&lt;name&gt;。 */
	public static void message(Player player, String name, Object... args) {
		if (!player.level().isClientSide()) {
			player.sendOverlayMessage(Component.translatable("message." + AkShulkerPicker.MOD_ID + "." + name, args));
		}
	}

	/** バンドルと同じく、両側で鳴らす。 */
	public static void bundleInsert(Player player) {
		sound(player, SoundEvents.BUNDLE_INSERT);
	}

	public static void bundleRemove(Player player) {
		sound(player, SoundEvents.BUNDLE_REMOVE_ONE);
	}

	private static void sound(Player player, SoundEvent event) {
		player.playSound(event, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
	}
}
