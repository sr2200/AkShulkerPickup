package com.akf.shulkerpicker.client.screen;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.menu.ShulkerPickerMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** 設定画面（設計書 4.6）。 */
public class ShulkerPickerScreen extends AbstractContainerScreen<ShulkerPickerMenu> {
	private static final Identifier TEXTURE = AkShulkerPicker.id("textures/gui/container/shulker_picker.png");
	private static final int TEXT_COLOR = 0xFF404040;
	private static final int STATUS_X = 52;
	private static final int STATUS_WIDTH = 74;

	private Button toggleButton;
	private Button contentsButton;

	public ShulkerPickerScreen(ShulkerPickerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, ShulkerPickerMenu.IMAGE_WIDTH, ShulkerPickerMenu.IMAGE_HEIGHT);
		this.inventoryLabelY = ShulkerPickerMenu.INVENTORY_Y - 11;
	}

	@Override
	protected void init() {
		super.init();
		toggleButton = addRenderableWidget(Button.builder(toggleText(), button -> press(ShulkerPickerMenu.BUTTON_TOGGLE))
				.bounds(leftPos + 136, topPos + 3, 34, 14).build());
		contentsButton = addRenderableWidget(Button.builder(tr("button", "contents"), button -> press(ShulkerPickerMenu.BUTTON_CONTENTS))
				.bounds(leftPos + 128, topPos + 18, 42, 20).build());
		updateButtons();
	}

	private void press(int id) {
		if (minecraft != null && minecraft.gameMode != null) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
		}
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		updateButtons();
	}

	private void updateButtons() {
		if (toggleButton != null) {
			toggleButton.setMessage(toggleText());
		}
		if (contentsButton != null) {
			contentsButton.active = menu.hasRegistered();
		}
	}

	private Component toggleText() {
		boolean paused = PickerData.isPaused(menu.currentPicker());
		return paused
				? tr("button", "off").withStyle(ChatFormatting.GRAY)
				: tr("button", "on").withStyle(ChatFormatting.GREEN);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		super.extractLabels(graphics, mouseX, mouseY);

		graphics.text(font, tr("container", "register"), 8, ShulkerPickerMenu.REGISTER_Y + 4, TEXT_COLOR, false);

		ItemStack shulker = menu.getSlot(ShulkerPickerMenu.REGISTER_SLOT).getItem();
		if (shulker.isEmpty()) {
			graphics.text(font, fit(tr("container", "not_registered").getString()), STATUS_X, ShulkerPickerMenu.REGISTER_Y + 4, 0xFF808080, false);
		} else {
			graphics.text(font, fit(shulker.getHoverName().getString()), STATUS_X, ShulkerPickerMenu.REGISTER_Y - 1, TEXT_COLOR, false);
			graphics.text(font, PickerData.usedSlots(shulker) + " / " + PickerData.SHULKER_SIZE, STATUS_X, ShulkerPickerMenu.REGISTER_Y + 9, TEXT_COLOR, false);
		}

		graphics.text(font, tr("container", "filter_hint"), 8, ShulkerPickerMenu.FILTER_Y - 11, TEXT_COLOR, false);
	}

	private String fit(String text) {
		if (font.width(text) <= STATUS_WIDTH) {
			return text;
		}
		return font.plainSubstrByWidth(text, STATUS_WIDTH - font.width("…")) + "…";
	}

	private static net.minecraft.network.chat.MutableComponent tr(String kind, String name) {
		return Component.translatable(kind + "." + AkShulkerPicker.MOD_ID + "." + name);
	}
}
