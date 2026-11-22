package com.akf.shulkerpicker.client.screen;

import static com.akf.shulkerpicker.client.screen.ScreenText.tr;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.item.ItemStack;

/**
 * アイテム一覧の別画面（設計書 4.6.5）。クライアントだけの画面で、サーバー側の設定画面のメニューは開いたまま。
 * アイテムを選ぶか「戻る」か Esc で設定画面に戻る。
 */
public class ItemListScreen extends Screen implements ItemListPanel.Host {
	private final ShulkerPickerScreen parent;
	private final int targetSlot;
	private ItemListPanel panel;

	public ItemListScreen(ShulkerPickerScreen parent, int targetSlot) {
		super(tr("container", "item_list"));
		this.parent = parent;
		this.targetSlot = targetSlot;
	}

	public ItemListPanel panel() {
		return panel;
	}

	@Override
	protected void init() {
		if (panel == null) {
			panel = new ItemListPanel(minecraft, this);
		}
		panel.init((width - ItemListPanel.WIDTH) / 2, (height - ItemListPanel.HEIGHT) / 2, this::addRenderableWidget);
	}

	@Override
	protected void setInitialFocus() {
		setInitialFocus(panel.searchBox());
	}

	@Override
	public void tick() {
		// サーバーが設定画面を閉じた、または別の画面に変わったときは、戻らずに閉じる
		if (minecraft.player == null || minecraft.player.containerMenu != parent.getMenu()) {
			minecraft.gui.setScreen(null);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean isInGameUi() {
		return true;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return super.mouseClicked(event, doubleClick) || panel.mouseClicked(event.x(), event.y(), event.button());
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		return panel.mouseScrolled(mouseX, mouseY, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return panel.keyPressed(event) || super.keyPressed(event);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		panel.extractBackground(graphics);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		panel.extractForeground(graphics, mouseX, mouseY);
	}

	// ---- ItemListPanel.Host ----

	@Override
	public List<ItemStack> samples() {
		return parent.getMenu().samples();
	}

	@Override
	public int targetSlot() {
		return targetSlot;
	}

	@Override
	public void pick(ItemStack sample) {
		parent.sendSample(targetSlot, sample);
		onClose();
	}

	@Override
	public void close() {
		onClose();
	}

	@Override
	public boolean beside() {
		return false;
	}

	@Override
	public boolean canSwitchLayout() {
		return ShulkerPickerScreen.canFitBeside(width);
	}

	@Override
	public void switchLayout() {
		parent.openBeside(targetSlot, true);
		minecraft.gui.setScreen(parent);
	}
}
