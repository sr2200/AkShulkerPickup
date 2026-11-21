package com.akf.shulkerpicker.mixin;

import com.akf.shulkerpicker.logic.AutoCollector;
import java.util.UUID;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** アイテムを拾う処理に割り込み、自動収納する（設計書 7.2、7.3）。Fabric API に拾うイベントが無いため Mixin を使う。 */
@Mixin(ItemEntity.class)
abstract class ItemEntityMixin {
	@Shadow
	private int pickupDelay;

	@Shadow
	private UUID target;

	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void akShulkerPicker$collect(Player player, CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		if (self.level().isClientSide()) {
			return;
		}
		// バニラと同じ「拾える状態」の判定（設計書 4.5 の条件1）
		if (pickupDelay != 0 || (target != null && !target.equals(player.getUUID()))) {
			return;
		}
		if (AutoCollector.onPlayerTouch(self, player)) {
			ci.cancel();
		}
	}
}
