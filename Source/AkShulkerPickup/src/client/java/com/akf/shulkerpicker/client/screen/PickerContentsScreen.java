package com.akf.shulkerpicker.client.screen;

import static com.akf.shulkerpicker.client.screen.ScreenText.TEXT_COLOR;
import static com.akf.shulkerpicker.client.screen.ScreenText.fit;
import static com.akf.shulkerpicker.client.screen.ScreenText.tr;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.menu.PickerContentsMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * 中身画面（設計書 4.7）。「戻る」ボタンはタイトルの左に置く（右上は他の Mod のボタンが置かれやすいため）。
 * タイトルはシュルカーの名前で、長ければ「…」で切る。
 */
public class PickerContentsScreen extends AbstractContainerScreen<PickerContentsMenu> {
	private static final Identifier TEXTURE = AkShulkerPicker.id("textures/gui/container/picker_contents.png");

	// 配置（画面の左上からの位置）。ラベルの幅はクライアント GameTest で確かめる（設計書 10章）
	public static final int MARGIN_X = PickerContentsMenu.MARGIN_X;
	public static final int LABEL_WIDTH = PickerContentsMenu.IMAGE_WIDTH - MARGIN_X * 2;
	public static final int BACK_BUTTON_Y = 5;
	public static final int BACK_BUTTON_WIDTH = 36;
	public static final int BACK_BUTTON_HEIGHT = 16;
	public static final int TITLE_X = MARGIN_X + BACK_BUTTON_WIDTH + 5;
	public static final int TITLE_WIDTH = PickerContentsMenu.IMAGE_WIDTH - MARGIN_X - TITLE_X;

	public PickerContentsScreen(PickerContentsMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, PickerContentsMenu.IMAGE_WIDTH, PickerContentsMenu.IMAGE_HEIGHT);
		this.titleLabelX = TITLE_X;
		this.titleLabelY = BACK_BUTTON_Y + (BACK_BUTTON_HEIGHT - 8) / 2;
		this.inventoryLabelX = MARGIN_X;
		this.inventoryLabelY = PickerContentsMenu.INVENTORY_Y - 11;
	}

	@Override
	protected void init() {
		super.init();
		addRenderableWidget(Button.builder(tr("button", "back"), button -> {
			if (minecraft != null && minecraft.gameMode != null) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PickerContentsMenu.BUTTON_BACK);
			}
		}).bounds(leftPos + MARGIN_X, topPos + BACK_BUTTON_Y, BACK_BUTTON_WIDTH, BACK_BUTTON_HEIGHT).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		// タイトルを幅に収めるため、super は呼ばずにここで描く
		graphics.text(font, fit(font, title.getString(), TITLE_WIDTH), titleLabelX, titleLabelY, TEXT_COLOR, false);
		graphics.text(font, fit(font, playerInventoryTitle.getString(), LABEL_WIDTH), inventoryLabelX, inventoryLabelY, TEXT_COLOR, false);
	}
}
