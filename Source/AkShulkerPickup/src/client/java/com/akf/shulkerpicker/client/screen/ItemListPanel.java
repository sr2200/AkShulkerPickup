package com.akf.shulkerpicker.client.screen;

import static com.akf.shulkerpicker.client.screen.ScreenText.HINT_COLOR;
import static com.akf.shulkerpicker.client.screen.ScreenText.TEXT_COLOR;
import static com.akf.shulkerpicker.client.screen.ScreenText.fit;
import static com.akf.shulkerpicker.client.screen.ScreenText.tr;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.client.ClientServerConfig;
import com.akf.shulkerpicker.logic.PickerFilter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * アイテム一覧（設計書 4.6.5）。検索欄、9 列 × 7 段の一覧、スクロール、表示の切り替えボタンを持つ。
 * 別画面（{@link ItemListScreen}）と、設定画面の横（{@link ShulkerPickerScreen}）の両方で使う。
 * 位置はすべてパネルの左上からの値。右上には何も置かない（設計書 4.6）。
 */
public final class ItemListPanel {
	private static final Identifier TEXTURE = AkShulkerPicker.id("textures/gui/container/item_list.png");

	// 配置（tools/gen_gui_textures.py と合わせる）。文字の幅はクライアント GameTest で確かめる（設計書 10章）
	public static final int WIDTH = 194;
	public static final int HEIGHT = 200;
	public static final int MARGIN_X = 16;
	public static final int BACK_Y = 5;
	public static final int BACK_WIDTH = 36;
	public static final int BACK_HEIGHT = 16;
	public static final int TITLE_X = MARGIN_X + BACK_WIDTH + 5;
	public static final int TITLE_WIDTH = WIDTH - MARGIN_X - TITLE_X;
	public static final int SEARCH_Y = 26;
	public static final int SEARCH_HEIGHT = 14;
	public static final int SEARCH_WIDTH = 9 * 18;
	public static final int GRID_X = MARGIN_X;
	public static final int GRID_Y = 46;
	public static final int COLUMNS = 9;
	public static final int ROWS = 7;
	public static final int FOOTER_Y = 178;
	public static final int FOOTER_HEIGHT = 16;
	public static final int SCROLL_BUTTON_WIDTH = 16;
	public static final int LAYOUT_BUTTON_WIDTH = 60;
	public static final int LAYOUT_BUTTON_X = WIDTH - MARGIN_X - LAYOUT_BUTTON_WIDTH;
	public static final int PAGE_X = MARGIN_X + SCROLL_BUTTON_WIDTH * 2 + 2 + 6;
	public static final int PAGE_WIDTH = LAYOUT_BUTTON_X - 4 - PAGE_X;
	/** 一覧の中の文字（「見つかりません」）に使える幅。 */
	public static final int GRID_TEXT_WIDTH = COLUMNS * 18 - 8;

	private static final int HOVER_COLOR = 0x80FFFFFF;
	private static final int DISABLED_COLOR = 0xB08B8B8B;

	/** 一覧を使う側（別画面か設定画面）。 */
	public interface Host {
		/** 今の見本スロットの中身（重複を灰色にするため）。 */
		List<ItemStack> samples();

		/** 入れる先の見本スロットの番号（0〜8）。 */
		int targetSlot();

		/** アイテムを選んだ。 */
		void pick(ItemStack sample);

		/** 「戻る」または「閉じる」。 */
		void close();

		/** 設定画面の横に出しているか。 */
		boolean beside();

		/** もう一方の表示に切り替えられるか（横に出すには画面の幅が要る）。 */
		boolean canSwitchLayout();

		/** もう一方の表示に切り替える。 */
		void switchLayout();
	}

	/** 一覧の1つ。tag があればタグの見本（設計書 4.6.5、決定 #70）。 */
	private record Entry(ItemStack stack, String name, String id, @Nullable TagKey<Item> tag) {
	}

	/** 検索がこれで始まるときはタグを出す。 */
	private static final String TAG_PREFIX = "#";

	private final Minecraft minecraft;
	private final Font font;
	private final Host host;
	private final List<Entry> all;
	/** タグの見本。はじめて「#」で検索したときに作る。 */
	private @Nullable List<Entry> tags;
	private List<Entry> shown;
	private String query = "";
	private int scrollRow;
	private int x;
	private int y;
	private EditBox searchBox;

	public ItemListPanel(Minecraft minecraft, Host host) {
		this.minecraft = minecraft;
		this.font = minecraft.font;
		this.host = host;
		this.all = buildEntries(minecraft);
		this.shown = all;
	}

	/** ボタンと検索欄を作る。画面の init() のたびに呼ぶ（入力した文字とスクロールは残す）。 */
	public void init(int x, int y, Consumer<AbstractWidget> addWidget) {
		this.x = x;
		this.y = y;
		addWidget.accept(Button.builder(tr("button", host.beside() ? "close" : "back"), button -> host.close())
				.bounds(x + MARGIN_X, y + BACK_Y, BACK_WIDTH, BACK_HEIGHT).build());

		searchBox = new EditBox(font, x + MARGIN_X, y + SEARCH_Y, SEARCH_WIDTH, SEARCH_HEIGHT, tr("container", "search_hint"));
		searchBox.setMaxLength(50);
		searchBox.setHint(tr("container", "search_hint").withStyle(style -> style.withColor(0xFFA0A0A0)));
		searchBox.setValue(query);
		searchBox.setResponder(this::setQuery);
		addWidget.accept(searchBox);

		addWidget.accept(Button.builder(tr("button", "scroll_up"), button -> scrollBy(-ROWS))
				.bounds(x + MARGIN_X, y + FOOTER_Y, SCROLL_BUTTON_WIDTH, FOOTER_HEIGHT).build());
		addWidget.accept(Button.builder(tr("button", "scroll_down"), button -> scrollBy(ROWS))
				.bounds(x + MARGIN_X + SCROLL_BUTTON_WIDTH + 2, y + FOOTER_Y, SCROLL_BUTTON_WIDTH, FOOTER_HEIGHT).build());

		String layoutKey = host.beside() ? "layout_separate" : "layout_beside";
		Button layout = Button.builder(tr("button", layoutKey), button -> host.switchLayout())
				.bounds(x + LAYOUT_BUTTON_X, y + FOOTER_Y, LAYOUT_BUTTON_WIDTH, FOOTER_HEIGHT)
				.tooltip(Tooltip.create(tr("button", host.canSwitchLayout() ? layoutKey + ".tooltip" : "layout_too_narrow")))
				.build();
		layout.active = host.canSwitchLayout();
		addWidget.accept(layout);
	}

	/** 開いたときに文字を打てるようにする検索欄。 */
	public EditBox searchBox() {
		return searchBox;
	}

	public boolean contains(double mouseX, double mouseY) {
		return mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEIGHT;
	}

	// ---- 一覧の中身 ----

	/** クリエイティブの検索タブの順に、種類ごとに 1 つ。タブに無いアイテムは後ろに付ける。見本に置けないものは除く。 */
	private static List<Entry> buildEntries(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		Set<Item> items = new LinkedHashSet<>();
		FeatureFlagSet features = FeatureFlagSet.of();
		if (player != null) {
			features = player.connection.enabledFeatures();
			if (CreativeModeTabs.searchTab().getDisplayItems().isEmpty()) {
				CreativeModeTabs.tryRebuildTabContents(features, false, player.level().registryAccess());
			}
			for (ItemStack stack : CreativeModeTabs.searchTab().getDisplayItems()) {
				items.add(stack.getItem());
			}
		}
		for (Item item : BuiltInRegistries.ITEM) {
			if (player == null || item.isEnabled(features)) {
				items.add(item);
			}
		}

		List<Entry> entries = new ArrayList<>(items.size());
		for (Item item : items) {
			if (item == Items.AIR) {
				continue;
			}
			ItemStack stack = new ItemStack(item);
			if (PickerFilter.canBeSample(stack)) {
				entries.add(new Entry(stack, SearchText.normalize(stack.getHoverName().getString()),
						BuiltInRegistries.ITEM.getKey(item).toString(), null));
			}
		}
		return Collections.unmodifiableList(entries);
	}

	private void setQuery(String text) {
		String q = SearchText.normalize(text).trim();
		if (q.equals(query)) {
			return;
		}
		query = q;
		if (q.startsWith(TAG_PREFIX)) {
			// 「#」で始まるときはタグを出す。「#」の後ろの文字がタグの ID に含まれるもの（設計書 4.6.5）
			String tagQuery = q.substring(TAG_PREFIX.length());
			shown = tagEntries().stream().filter(e -> e.id().contains(tagQuery)).toList();
		} else {
			shown = q.isEmpty() ? all : all.stream().filter(e -> e.name().contains(q) || e.id().contains(q)).toList();
		}
		scrollRow = 0;
	}

	private List<Entry> tagEntries() {
		if (tags == null) {
			LocalPlayer player = minecraft.player;
			FeatureFlagSet features = player != null ? player.connection.enabledFeatures() : FeatureFlagSet.of();
			List<Entry> entries = new ArrayList<>();
			for (ItemStack sample : TagSamples.allSamples(features)) {
				TagKey<Item> tag = PickerFilter.tagOf(sample);
				entries.add(new Entry(sample, "", tag.location().toString(), tag));
			}
			tags = Collections.unmodifiableList(entries);
		}
		return tags;
	}

	/** 今いちばん上に出している段（GameTest で使う）。 */
	public int scrollRow() {
		return scrollRow;
	}

	/** 今出しているアイテムの数（GameTest で使う）。 */
	public int shownCount() {
		return shown.size();
	}

	/** 今出している index 番目のアイテム（GameTest で使う）。 */
	public ItemStack shownItem(int index) {
		return shown.get(index).stack();
	}

	private int totalRows() {
		return Mth.positiveCeilDiv(shown.size(), COLUMNS);
	}

	private int maxScroll() {
		return Math.max(0, totalRows() - ROWS);
	}

	private void scrollBy(int rows) {
		scrollRow = Mth.clamp(scrollRow + rows, 0, maxScroll());
	}

	private boolean isDisabled(ItemStack stack) {
		return PickerFilter.isDuplicate(host.samples(), stack, host.targetSlot(), ClientServerConfig.matchComponents());
	}

	/** マウスの下のアイテムの番号。無ければ -1。 */
	private int entryAt(double mouseX, double mouseY) {
		int col = Mth.floor((mouseX - (x + GRID_X - 1)) / 18);
		int row = Mth.floor((mouseY - (y + GRID_Y - 1)) / 18);
		if (col < 0 || col >= COLUMNS || row < 0 || row >= ROWS) {
			return -1;
		}
		int index = (scrollRow + row) * COLUMNS + col;
		return index < shown.size() ? index : -1;
	}

	// ---- 入力 ----

	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		int index = entryAt(mouseX, mouseY);
		if (index < 0 || (button != 0 && button != 1)) {
			return false;
		}
		ItemStack stack = shown.get(index).stack();
		if (!isDisabled(stack)) {
			AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
			host.pick(stack.copy());
		}
		return true;
	}

	public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
		if (!contains(mouseX, mouseY) || scrollY == 0) {
			return false;
		}
		scrollBy(scrollY > 0 ? -1 : 1);
		return true;
	}

	/**
	 * 検索欄に入力しているあいだのキー。E キーや数字キーで画面が閉じたり動いたりしないよう、Esc 以外は検索欄で止める。
	 * 処理したら true。
	 */
	public boolean keyPressed(KeyEvent event) {
		if (searchBox == null || !searchBox.isFocused()) {
			return false;
		}
		if (searchBox.keyPressed(event)) {
			return true;
		}
		return searchBox.capturesInput() && !event.isEscape();
	}

	// ---- 描画 ----

	public void extractBackground(GuiGraphicsExtractor graphics) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0.0F, 0.0F, WIDTH, HEIGHT, 256, 256);
	}

	/** 文字と一覧のアイテム。ボタンと検索欄は画面がウィジェットとして描く。 */
	public void extractForeground(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		graphics.text(font, fit(font, tr("container", "item_list").getString(), TITLE_WIDTH), x + TITLE_X,
				y + BACK_Y + (BACK_HEIGHT - 8) / 2, TEXT_COLOR, false);

		int pages = Math.max(1, Mth.positiveCeilDiv(totalRows(), ROWS));
		int page = scrollRow >= maxScroll() ? pages : Math.min(pages, scrollRow / ROWS + 1);
		graphics.text(font, fit(font, tr("container", "page", page, pages).getString(), PAGE_WIDTH), x + PAGE_X,
				y + FOOTER_Y + (FOOTER_HEIGHT - 8) / 2, TEXT_COLOR, false);

		if (shown.isEmpty()) {
			graphics.text(font, fit(font, tr("container", "no_items").getString(), GRID_TEXT_WIDTH), x + GRID_X + 4,
					y + GRID_Y + 4, HINT_COLOR, false);
			return;
		}

		int hovered = entryAt(mouseX, mouseY);
		for (int row = 0; row < ROWS; row++) {
			for (int col = 0; col < COLUMNS; col++) {
				int index = (scrollRow + row) * COLUMNS + col;
				if (index >= shown.size()) {
					return;
				}
				ItemStack stack = shown.get(index).stack();
				int ix = x + GRID_X + col * 18;
				int iy = y + GRID_Y + row * 18;
				graphics.fakeItem(stack, ix, iy);
				TagKey<Item> tag = shown.get(index).tag();
				if (tag != null) {
					TagSamples.extractMark(graphics, font, ix, iy);
				}
				if (isDisabled(stack)) {
					graphics.fill(ix, iy, ix + 16, iy + 16, DISABLED_COLOR);
				}
				if (index == hovered) {
					graphics.fill(ix, iy, ix + 16, iy + 16, HOVER_COLOR);
					List<Component> lines = new ArrayList<>(tag != null ? TagSamples.tooltip(tag) : Screen.getTooltipFromItem(minecraft, stack));
					if (isDisabled(stack)) {
						lines.add(tr("button", "already_in_filter").withStyle(style -> style.withColor(0xFFFF5555)));
					}
					graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
				}
			}
		}
	}
}
