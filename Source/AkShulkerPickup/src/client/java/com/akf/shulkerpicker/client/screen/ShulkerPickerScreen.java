package com.akf.shulkerpicker.client.screen;

import static com.akf.shulkerpicker.client.screen.ScreenText.HINT_COLOR;
import static com.akf.shulkerpicker.client.screen.ScreenText.TEXT_COLOR;
import static com.akf.shulkerpicker.client.screen.ScreenText.fit;
import static com.akf.shulkerpicker.client.screen.ScreenText.tr;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.config.ModConfig;
import com.akf.shulkerpicker.logic.PickerData;
import com.akf.shulkerpicker.logic.PickerFilter;
import com.akf.shulkerpicker.menu.FilterSlot;
import com.akf.shulkerpicker.menu.ShulkerPickerMenu;
import com.akf.shulkerpicker.network.SetFilterSamplePayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * 設定画面（設計書 4.6）。
 * 画面の右上は他の Mod のボタンが置かれやすいので使わない。ボタンは登録スロットの下の2行にまとめる。
 * 空のカーソルで見本スロットをクリックするとアイテム一覧を開く（設計書 4.6.5）。一覧は別画面か、この画面の左に出す。
 */
public class ShulkerPickerScreen extends AbstractContainerScreen<ShulkerPickerMenu> {
	private static final Identifier TEXTURE = AkShulkerPicker.id("textures/gui/container/shulker_picker.png");

	// 配置（画面の左上からの位置）。ラベルの幅はクライアント GameTest で確かめる（設計書 10章）
	public static final int MARGIN_X = ShulkerPickerMenu.MARGIN_X;
	/** タイトル、フィルター、インベントリのラベルに使える幅。 */
	public static final int LABEL_WIDTH = ShulkerPickerMenu.IMAGE_WIDTH - MARGIN_X * 2;
	/** 登録スロットの右の状態表示。 */
	public static final int STATUS_X = MARGIN_X + 32;
	public static final int STATUS_WIDTH = ShulkerPickerMenu.IMAGE_WIDTH - MARGIN_X - STATUS_X;
	public static final int STATUS_LINE1_Y = 22;
	public static final int STATUS_LINE2_Y = 34;
	/** ボタンの行（登録スロットの下の3行）。画面を GUI の高さの最小 240 に収めるため、高さ 18、行の間 2 にする（設計書 4.6.3）。 */
	public static final int BUTTON_HEIGHT = 18;
	public static final int BUTTON_ROW_GAP = 2;
	public static final int BUTTON_Y = 48;
	public static final int SWAP_BUTTON_Y = BUTTON_Y + BUTTON_HEIGHT + BUTTON_ROW_GAP;
	public static final int MATCH_CONTENTS_BUTTON_Y = SWAP_BUTTON_Y + BUTTON_HEIGHT + BUTTON_ROW_GAP;
	public static final int BUTTON_GAP = 4;
	public static final int CONTENTS_BUTTON_WIDTH = 62;
	public static final int TOGGLE_BUTTON_WIDTH = LABEL_WIDTH - BUTTON_GAP - CONTENTS_BUTTON_WIDTH;
	/** 2行目は「入れ替え」と「除外」を半分ずつ（設計書 4.6.3）。 */
	public static final int SWAP_BUTTON_WIDTH = (LABEL_WIDTH - BUTTON_GAP) / 2;
	public static final int EXCLUDE_BUTTON_WIDTH = LABEL_WIDTH - BUTTON_GAP - SWAP_BUTTON_WIDTH;
	/** 3行目は「中身に合わせる」と「補充」。文字の長い「中身に合わせる」を広くする（設計書 4.6.3、決定 #69・#74）。 */
	public static final int MATCH_CONTENTS_BUTTON_WIDTH = 100;
	public static final int REFILL_BUTTON_WIDTH = LABEL_WIDTH - BUTTON_GAP - MATCH_CONTENTS_BUTTON_WIDTH;
	/** タグの見本に重ねる「#」の色（設計書 4.6.2）。 */
	public static final int TAG_MARK_COLOR = 0xFFFFFF55;
	/** 横に出したアイテム一覧と設定画面のすき間。 */
	public static final int BESIDE_GAP = 2;
	public static final int BESIDE_TOTAL_WIDTH = ItemListPanel.WIDTH + BESIDE_GAP + ShulkerPickerMenu.IMAGE_WIDTH;
	/** 一覧の入れる先を示す枠の色。 */
	private static final int TARGET_COLOR = 0xFFFFD800;

	private Button toggleButton;
	private Button contentsButton;
	private Button swapButton;
	private Button excludeButton;
	private Button matchContentsButton;
	private Button refillButton;
	/** 横に出しているアイテム一覧。閉じていれば null。 */
	private @Nullable ItemListPanel besidePanel;
	/** 一覧で選んだアイテムを入れる見本スロット（0〜8）。 */
	private int targetSlot;

	public ShulkerPickerScreen(ShulkerPickerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, ShulkerPickerMenu.IMAGE_WIDTH, ShulkerPickerMenu.IMAGE_HEIGHT);
		this.titleLabelX = MARGIN_X;
		this.titleLabelY = 7;
		this.inventoryLabelX = MARGIN_X;
		this.inventoryLabelY = ShulkerPickerMenu.INVENTORY_Y - 11;
	}

	/** アイテム一覧を横に出せる画面の幅か。 */
	public static boolean canFitBeside(int screenWidth) {
		return screenWidth >= BESIDE_TOTAL_WIDTH;
	}

	@Override
	protected void init() {
		super.init();
		if (besidePanel != null && !canFitBeside(width)) {
			// 画面が狭くなったら横の一覧は閉じる
			besidePanel = null;
		}
		if (besidePanel != null) {
			// 一覧と設定画面を合わせて中央に置く（レシピ本と同じ形）
			int left = (width - BESIDE_TOTAL_WIDTH) / 2;
			leftPos = left + ItemListPanel.WIDTH + BESIDE_GAP;
			// 26.4 ではスロットはウィジェットで、super.init() の時の leftPos で作られている。動かした leftPos に合わせ直す
			updateScreenPositions();
			besidePanel.init(left, topPos, this::addRenderableWidget);
		}
		toggleButton = addRenderableWidget(Button.builder(toggleText(), button -> press(ShulkerPickerMenu.BUTTON_TOGGLE))
				.bounds(leftPos + MARGIN_X, topPos + BUTTON_Y, TOGGLE_BUTTON_WIDTH, BUTTON_HEIGHT).build());
		contentsButton = addRenderableWidget(Button.builder(tr("button", "contents"), button -> press(ShulkerPickerMenu.BUTTON_CONTENTS))
				.bounds(leftPos + MARGIN_X + TOGGLE_BUTTON_WIDTH + BUTTON_GAP, topPos + BUTTON_Y, CONTENTS_BUTTON_WIDTH, BUTTON_HEIGHT)
				.build());
		swapButton = addRenderableWidget(Button.builder(swapText(), button -> press(ShulkerPickerMenu.BUTTON_SWAP))
				.tooltip(Tooltip.create(tr("button", "swap.tooltip")))
				.bounds(leftPos + MARGIN_X, topPos + SWAP_BUTTON_Y, SWAP_BUTTON_WIDTH, BUTTON_HEIGHT).build());
		excludeButton = addRenderableWidget(Button.builder(excludeText(), button -> press(ShulkerPickerMenu.BUTTON_EXCLUDE))
				.tooltip(Tooltip.create(tr("button", "exclude.tooltip")))
				.bounds(leftPos + MARGIN_X + SWAP_BUTTON_WIDTH + BUTTON_GAP, topPos + SWAP_BUTTON_Y, EXCLUDE_BUTTON_WIDTH, BUTTON_HEIGHT)
				.build());
		matchContentsButton = addRenderableWidget(Button.builder(matchContentsText(), button -> press(ShulkerPickerMenu.BUTTON_MATCH_CONTENTS))
				.tooltip(Tooltip.create(tr("button", "match_contents.tooltip")))
				.bounds(leftPos + MARGIN_X, topPos + MATCH_CONTENTS_BUTTON_Y, MATCH_CONTENTS_BUTTON_WIDTH, BUTTON_HEIGHT)
				.build());
		refillButton = addRenderableWidget(Button.builder(refillText(), button -> press(ShulkerPickerMenu.BUTTON_REFILL))
				.tooltip(Tooltip.create(tr("button", "refill.tooltip")))
				.bounds(leftPos + MARGIN_X + MATCH_CONTENTS_BUTTON_WIDTH + BUTTON_GAP, topPos + MATCH_CONTENTS_BUTTON_Y,
						REFILL_BUTTON_WIDTH, BUTTON_HEIGHT)
				.build());
		updateButtons();
	}

	@Override
	protected void setInitialFocus() {
		if (besidePanel != null) {
			setInitialFocus(besidePanel.searchBox());
		} else {
			super.setInitialFocus();
		}
	}

	/** 横に出しているアイテム一覧（GameTest で使う）。 */
	public @Nullable ItemListPanel besidePanel() {
		return besidePanel;
	}

	public int targetSlot() {
		return targetSlot;
	}

	// ---- アイテム一覧（設計書 4.6.5） ----

	/** 見本スロット index に入れるアイテム一覧を、設定に従って別画面か横に開く。 */
	public void openItemList(int index) {
		targetSlot = index;
		if (ModConfig.itemListBeside() && canFitBeside(width)) {
			openBeside(index, false);
		} else {
			minecraft.gui.setScreen(new ItemListScreen(this, index));
		}
	}

	/**
	 * 一覧を横に出す。saveLayout が true なら「横に表示」を設定に保存する（一覧のボタンで切り替えたとき）。
	 * 別画面から戻るときは、この後に setScreen(this) すると init() で一覧が作られる。
	 */
	public void openBeside(int index, boolean saveLayout) {
		if (saveLayout) {
			saveLayout(true);
		}
		targetSlot = index;
		if (besidePanel == null) {
			besidePanel = new ItemListPanel(minecraft, new BesideHost());
		}
		if (minecraft.gui.screen() == this) {
			rebuildWidgets();
		}
	}

	private void closeBeside() {
		besidePanel = null;
		rebuildWidgets();
	}

	private static void saveLayout(boolean beside) {
		if (ModConfig.itemListBeside() != beside) {
			ModConfig.setItemListBeside(beside);
			ModConfig.save();
		}
	}

	/** 選んだ見本をサーバーへ送る。結果はメニューの同期で見本スロットに出る。 */
	public void sendSample(int index, ItemStack sample) {
		ClientPlayNetworking.send(SetFilterSamplePayload.of(menu.containerId, index, sample));
	}

	/** index より後ろで（一周して）空いている見本スロット。無ければ index のまま。 */
	private int nextEmptySlot(int index) {
		List<ItemStack> samples = menu.samples();
		for (int i = 1; i < samples.size(); i++) {
			int j = (index + i) % samples.size();
			if (samples.get(j).isEmpty()) {
				return j;
			}
		}
		return index;
	}

	/** 横に出した一覧から使う窓口。 */
	private final class BesideHost implements ItemListPanel.Host {
		@Override
		public List<ItemStack> samples() {
			return menu.samples();
		}

		@Override
		public int targetSlot() {
			return targetSlot;
		}

		@Override
		public void pick(ItemStack sample) {
			sendSample(targetSlot, sample);
			// 一覧は開いたまま、次の空いているスロットへ進む
			targetSlot = nextEmptySlot(targetSlot);
		}

		@Override
		public void close() {
			closeBeside();
		}

		@Override
		public boolean beside() {
			return true;
		}

		@Override
		public boolean canSwitchLayout() {
			return true;
		}

		@Override
		public void switchLayout() {
			saveLayout(false);
			int index = targetSlot;
			besidePanel = null;
			minecraft.gui.setScreen(new ItemListScreen(ShulkerPickerScreen.this, index));
		}
	}

	@Override
	protected void slotClicked(@Nullable SlotWidget widget, int slotId, int buttonNum, ContainerInput input) {
		// 空のカーソルで見本スロットをクリックしたら、サーバーへは送らずにアイテム一覧を開く
		if (widget != null && widget.slot() instanceof FilterSlot slot && input == ContainerInput.PICKUP && menu.getCarried().isEmpty()) {
			openItemList(slot.getContainerSlot());
			return;
		}
		super.slotClicked(widget, slotId, buttonNum, input);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (besidePanel != null && besidePanel.mouseClicked(event.x(), event.y(), event.button())) {
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (besidePanel != null && besidePanel.mouseScrolled(mouseX, mouseY, scrollY)) {
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (besidePanel != null && besidePanel.keyPressed(event)) {
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	protected boolean hasClickedOutside(double mouseX, double mouseY) {
		// 横の一覧の上でのクリックで、持っているアイテムを捨てないようにする
		if (besidePanel != null && besidePanel.contains(mouseX, mouseY)) {
			return false;
		}
		return super.hasClickedOutside(mouseX, mouseY);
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
		if (swapButton != null) {
			swapButton.setMessage(swapText());
		}
		if (excludeButton != null) {
			excludeButton.setMessage(excludeText());
		}
		if (matchContentsButton != null) {
			matchContentsButton.setMessage(matchContentsText());
		}
		if (refillButton != null) {
			refillButton.setMessage(refillText());
		}
	}

	private Component toggleText() {
		return tr("button", "toggle", onOff(!PickerData.isPaused(menu.currentPicker())));
	}

	private Component swapText() {
		return tr("button", "swap", onOff(PickerData.swapsFull(menu.currentPicker())));
	}

	private Component excludeText() {
		return tr("button", "exclude", onOff(PickerData.excludesFilter(menu.currentPicker())));
	}

	private Component matchContentsText() {
		return tr("button", "match_contents", onOff(PickerData.matchesContents(menu.currentPicker())));
	}

	private Component refillText() {
		return tr("button", "refill", onOff(PickerData.refillsHotbar(menu.currentPicker())));
	}

	/** フィルターの見出しの翻訳キー（除外モードと中身に合わせるの組み合わせ。設計書 4.6.3）。 */
	public static String filterHintKey(boolean exclude, boolean matchContents) {
		if (matchContents) {
			return exclude ? "filter_contents_exclude_hint" : "filter_contents_hint";
		}
		return exclude ? "filter_exclude_hint" : "filter_hint";
	}

	private static Component onOff(boolean on) {
		return on ? tr("button", "on").withStyle(ChatFormatting.GREEN) : tr("button", "off").withStyle(ChatFormatting.GRAY);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.blit(GuiPipeline.TEXTURED, TEXTURE, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);
		if (besidePanel != null) {
			besidePanel.extractBackground(graphics);
		}
	}

	@Override
	public void extractContents(GuiGraphicsExtractor graphics) {
		super.extractContents(graphics);
		if (besidePanel != null) {
			besidePanel.extractForeground(graphics, graphics.mouseX(), graphics.mouseY());
			// 入れる先の見本スロットを枠で示す
			Slot target = menu.getSlot(ShulkerPickerMenu.FILTER_START + targetSlot);
			graphics.outline(leftPos + target.x - 1, topPos + target.y - 1, 18, 18, TARGET_COLOR);
		}
	}

	@Override
	protected void extractSlots(GuiGraphicsExtractor graphics) {
		super.extractSlots(graphics);
		// タグの見本に「#」を重ねる。26.4 ではスロットは画面の左上で平行移動されずに描かれるので、leftPos と topPos を足す
		for (Slot slot : menu.slots) {
			if (slot instanceof FilterSlot && slot.isActive() && PickerFilter.tagOf(slot.getItem()) != null) {
				TagSamples.extractMark(graphics, font, leftPos + slot.x, topPos + slot.y);
			}
		}
	}

	/** 26.4 ではスロットのツールチップはスロットのウィジェットが出す。見本スロットだけ自前の説明にする。 */
	@Override
	protected void updateSlotWidgets() {
		SlotWidget.TooltipProvider normal = SlotWidget.defaultTooltip(minecraft);
		SlotWidget.TooltipProvider filter = new FilterTooltip(normal);
		List<SlotWidget> widgets = new ArrayList<>();
		for (Slot slot : menu.slots) {
			widgets.add(new SlotWidget(slot, minecraft, imageWidth, leftPos, topPos, slot instanceof FilterSlot ? filter : normal));
		}
		setSlotWidgets(widgets);
	}

	/** 見本スロット index のツールチップ。出さないときは null（GameTest で使う）。 */
	public @Nullable Tooltip filterTooltip(int index) {
		return new FilterTooltip(SlotWidget.defaultTooltip(minecraft)).forSlot(menu.getSlot(ShulkerPickerMenu.FILTER_START + index));
	}

	/** 見本スロットのツールチップ。カーソルの下にあるあいだ、毎フレーム聞かれる。 */
	private final class FilterTooltip implements SlotWidget.TooltipProvider {
		private final SlotWidget.TooltipProvider normal;

		FilterTooltip(SlotWidget.TooltipProvider normal) {
			this.normal = normal;
		}

		@Override
		public @Nullable Tooltip forFilledSlot(Slot slot, ItemStack stack) {
			TagKey<Item> tag = PickerFilter.tagOf(stack);
			if (tag != null && menu.getCarried().isEmpty()) {
				// タグの見本は、代表のアイテムではなくタグを出す（設計書 4.6.2）
				return Tooltip.createForItem(TagSamples.tooltip(tag), stack);
			}
			return normal.forFilledSlot(slot, stack);
		}

		@Override
		public @Nullable Tooltip forEmptySlot(Slot slot) {
			return menu.getCarried().isEmpty() ? Tooltip.create(tr("button", "open_item_list")) : null;
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics) {
		// タイトルとインベントリのラベルも幅に収めるため、super は呼ばずにここで描く
		graphics.text(font, fit(font, title.getString(), LABEL_WIDTH), titleLabelX, titleLabelY, TEXT_COLOR, false);
		graphics.text(font, fit(font, playerInventoryTitle.getString(), LABEL_WIDTH), inventoryLabelX, inventoryLabelY, TEXT_COLOR, false);

		ItemStack shulker = menu.getSlot(ShulkerPickerMenu.REGISTER_SLOT).getItem();
		if (shulker.isEmpty()) {
			status(graphics, tr("container", "not_registered").getString(), STATUS_LINE1_Y, TEXT_COLOR);
			status(graphics, tr("container", "register_hint").getString(), STATUS_LINE2_Y, HINT_COLOR);
		} else {
			status(graphics, shulker.getHoverName().getString(), STATUS_LINE1_Y, TEXT_COLOR);
			status(graphics, tr("container", "slots_used", PickerData.usedSlots(shulker), PickerData.SHULKER_SIZE).getString(),
					STATUS_LINE2_Y, TEXT_COLOR);
		}

		ItemStack picker = menu.currentPicker();
		graphics.text(font, fit(font, tr("container",
				filterHintKey(PickerData.excludesFilter(picker), PickerData.matchesContents(picker))).getString(), LABEL_WIDTH),
				MARGIN_X, ShulkerPickerMenu.FILTER_Y - 11, TEXT_COLOR, false);
	}

	private void status(GuiGraphicsExtractor graphics, String text, int y, int color) {
		graphics.text(font, fit(font, text, STATUS_WIDTH), STATUS_X, y, color, false);
	}
}
