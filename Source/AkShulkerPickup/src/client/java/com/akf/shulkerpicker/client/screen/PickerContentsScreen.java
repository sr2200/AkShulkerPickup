package com.akf.shulkerpicker.client.screen;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.menu.PickerContentsMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** 中身画面（設計書 4.7）。バニラのシュルカーボックスと同じ配置で、タイトル行の右に「戻る」ボタンを置く。 */
public class PickerContentsScreen extends AbstractContainerScreen<PickerContentsMenu> {
	private static final Identifier TEXTURE = AkShulkerPicker.id("textures/gui/container/picker_contents.png");

	public PickerContentsScreen(PickerContentsMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, PickerContentsMenu.IMAGE_WIDTH, PickerContentsMenu.IMAGE_HEIGHT);
		this.inventoryLabelY = PickerContentsMenu.IMAGE_HEIGHT - 94;
	}

	@Override
	protected void init() {
		super.init();
		addRenderableWidget(Button.builder(Component.translatable("button." + AkShulkerPicker.MOD_ID + ".back"), button -> {
			if (minecraft != null && minecraft.gameMode != null) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PickerContentsMenu.BUTTON_BACK);
			}
		}).bounds(leftPos + 130, topPos + 2, 40, 14).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);
	}
}
