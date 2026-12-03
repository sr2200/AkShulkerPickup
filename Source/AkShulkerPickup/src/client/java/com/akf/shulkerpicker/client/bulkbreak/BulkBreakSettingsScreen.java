package com.akf.shulkerpicker.client.bulkbreak;

import static com.akf.shulkerpicker.client.screen.ScreenText.HINT_COLOR;
import static com.akf.shulkerpicker.client.screen.ScreenText.TEXT_COLOR;
import static com.akf.shulkerpicker.client.screen.ScreenText.fit;
import static com.akf.shulkerpicker.client.screen.ScreenText.tr;

import com.akf.shulkerpicker.bulkbreak.BulkShape;
import com.akf.shulkerpicker.bulkbreak.ToolKind;
import com.akf.shulkerpicker.bulkbreak.ToolShapes;
import com.akf.shulkerpicker.client.ClientServerConfig;
import com.akf.shulkerpicker.config.ModConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * 壊し方の設定画面（設計書 4.11.8）。クライアントだけの画面で、サーバーのメニューは使わない。
 * 道具の種類ごとに、壊し方の候補（1〜5個）を 9×9 のマス目と奥行きのゲージで決める。
 * 変えるたびに ModConfig に入れ、閉じたときにファイルへ保存してサーバーへ送る。
 */
public class BulkBreakSettingsScreen extends Screen {
	public static final int WIDTH = 276;
	public static final int MARGIN = 8;
	public static final int TITLE_ROW_HEIGHT = 18;
	private static final int TITLE_Y = 7;
	private static final int TAB_Y = 18;
	private static final int TAB_GAP = 4;
	/** 道具のタブ（ツルハシ・シャベル・斧・クワ・ハサミ）を1行に並べる幅。 */
	private static final int TAB_WIDTH = (WIDTH - MARGIN * 2 - TAB_GAP * (ToolKind.values().length - 1)) / ToolKind.values().length;
	private static final int ROW_HEIGHT = 20;
	private static final int CANDIDATE_Y = 41;
	public static final int CANDIDATE_LABEL_WIDTH = 50;
	private static final int SMALL_BUTTON = 20;
	public static final int GRID_X = MARGIN;
	public static final int GRID_Y = 65;
	public static final int CELL = 14;
	private static final int GRID_SIZE = CELL * BulkShape.SIZE;
	public static final int SIDE_X = GRID_X + GRID_SIZE + 10;
	public static final int SIDE_WIDTH = WIDTH - SIDE_X - MARGIN;
	private static final int SHAPE_LABEL_Y = GRID_Y;
	private static final int SHAPE_BUTTON_Y = GRID_Y + 10;
	private static final int DEPTH_LABEL_Y = GRID_Y + 38;
	public static final int DEPTH_Y = GRID_Y + 48;
	public static final int DEPTH_SEGMENT = 13;
	private static final int DEPTH_HEIGHT = 10;
	private static final int COUNT_Y = GRID_Y + 66;
	private static final int HINT_Y = GRID_Y + 96;
	private static final int FOOTER_Y = GRID_Y + GRID_SIZE + 6;
	/** 小さいウィンドウ（GUI の高さ 240）にも収まる高さ。 */
	public static final int HEIGHT = FOOTER_Y + ROW_HEIGHT + 6;
	private static final int FOOTER_BUTTON_WIDTH = 84;

	private static final int PANEL_COLOR = 0xFFC6C6C6;
	private static final int PANEL_BORDER = 0xFF555555;
	private static final int CELL_COLOR = 0xFF8B8B8B;
	private static final int CELL_SHADE = 0xFF5A5A5A;
	private static final int CELL_HOVER = 0x60FFFFFF;
	private static final int MARK_COLOR = 0xFFFFFFFF;
	private static final int ORIGIN_COLOR = 0xFF33DD33;
	private static final int DISABLED_COVER = 0xA0C6C6C6;
	private static final int DEPTH_ON = 0xFF33DD33;
	private static final int DEPTH_OFF = 0xFF8B8B8B;
	private static final int OVER_LIMIT_COLOR = 0xFFB05000;

	private final Screen parent;
	private ToolKind kind;
	private int left;
	private int top;
	/** マス目をドラッグで塗っているとき、塗る値。塗っていなければ null。 */
	private Boolean paint;

	public BulkBreakSettingsScreen(Screen parent, ToolKind kind) {
		super(tr("screen", "bulk_break_settings"));
		this.parent = parent;
		this.kind = kind;
	}

	public ToolKind kind() {
		return kind;
	}

	public int left() {
		return left;
	}

	public int top() {
		return top;
	}

	private ToolShapes shapes() {
		return ModConfig.toolShapes(kind);
	}

	private BulkShape shape() {
		return shapes().current();
	}

	private void setShape(BulkShape shape) {
		ToolShapes current = shapes();
		ModConfig.setToolShapes(kind, current.replace(current.selected(), shape));
	}

	private void setShapes(ToolShapes shapes) {
		ModConfig.setToolShapes(kind, shapes);
		rebuildWidgets();
	}

	@Override
	protected void init() {
		left = (width - WIDTH) / 2;
		top = Math.max(0, (height - HEIGHT) / 2);

		// 道具のタブ。今の道具は押せなくして示す
		ToolKind[] kinds = ToolKind.values();
		for (int i = 0; i < kinds.length; i++) {
			ToolKind k = kinds[i];
			Button tab = Button.builder(ClientBulkBreakState.toolName(k), b -> {
				kind = k;
				rebuildWidgets();
			}).bounds(left + MARGIN + i * (TAB_WIDTH + TAB_GAP), top + TAB_Y, TAB_WIDTH, ROW_HEIGHT).build();
			tab.active = k != kind;
			addRenderableWidget(tab);
		}

		// 候補。今の候補は押せなくして示す。H で切り替わる順はこの番号の順
		ToolShapes shapes = shapes();
		int x = left + MARGIN + CANDIDATE_LABEL_WIDTH;
		for (int i = 0; i < shapes.shapes().size(); i++) {
			int index = i;
			Button candidate = Button.builder(Component.literal(Integer.toString(i + 1)), b -> setShapes(shapes().select(index)))
					.bounds(x, top + CANDIDATE_Y, SMALL_BUTTON, ROW_HEIGHT)
					.tooltip(Tooltip.create(ClientBulkBreakState.shapeLabel(shapes.shapes().get(i))))
					.build();
			candidate.active = i != shapes.selected();
			addRenderableWidget(candidate);
			x += SMALL_BUTTON + 2;
		}
		x += 6;
		Button add = Button.builder(Component.literal("+"), b -> setShapes(shapes().addCopy()))
				.bounds(x, top + CANDIDATE_Y, SMALL_BUTTON, ROW_HEIGHT)
				.tooltip(Tooltip.create(tr("button", "bulk_add"))).build();
		add.active = shapes.shapes().size() < BulkShape.MAX_CANDIDATES;
		addRenderableWidget(add);
		Button remove = Button.builder(Component.literal("-"), b -> setShapes(shapes().removeCurrent()))
				.bounds(x + SMALL_BUTTON + 2, top + CANDIDATE_Y, SMALL_BUTTON, ROW_HEIGHT)
				.tooltip(Tooltip.create(tr("button", "bulk_remove"))).build();
		remove.active = shapes.shapes().size() > 1;
		addRenderableWidget(remove);

		// 壊し方：つながり → 範囲 → 範囲内のつながり
		addRenderableWidget(Button.builder(ClientBulkBreakState.typeName(shape().type()), b -> {
			setShape(shape().withType(shape().type().next()));
			rebuildWidgets();
		}).bounds(left + SIDE_X, top + SHAPE_BUTTON_Y, SIDE_WIDTH, ROW_HEIGHT).build());

		boolean area = shape().type().usesArea();
		Button clear = Button.builder(tr("button", "bulk_clear"), b -> setShape(shape().cleared()))
				.bounds(left + MARGIN, top + FOOTER_Y, FOOTER_BUTTON_WIDTH, ROW_HEIGHT).build();
		clear.active = area;
		addRenderableWidget(clear);
		Button center = Button.builder(tr("button", "bulk_center_origin"), b -> setShape(shape().withOrigin(BulkShape.CENTER, BulkShape.CENTER)))
				.bounds(left + MARGIN + FOOTER_BUTTON_WIDTH + 4, top + FOOTER_Y, FOOTER_BUTTON_WIDTH, ROW_HEIGHT).build();
		center.active = area;
		addRenderableWidget(center);
		addRenderableWidget(Button.builder(tr("button", "done"), b -> onClose())
				.bounds(left + WIDTH - MARGIN - FOOTER_BUTTON_WIDTH + 20, top + FOOTER_Y, FOOTER_BUTTON_WIDTH - 20, ROW_HEIGHT).build());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	/** 閉じたときにファイルへ保存し、サーバーへ送る。 */
	@Override
	public void removed() {
		ModConfig.save();
		ClientBulkBreakState.send();
		super.removed();
	}

	// ---- 入力 ----

	/** マウスの下のマス {列, 行}。無ければ null。 */
	private int[] cellAt(double mouseX, double mouseY) {
		int col = Mth.floor((mouseX - (left + GRID_X)) / CELL);
		int row = Mth.floor((mouseY - (top + GRID_Y)) / CELL);
		if (col < 0 || col >= BulkShape.SIZE || row < 0 || row >= BulkShape.SIZE) {
			return null;
		}
		return new int[] {col, row};
	}

	/** マウスの下の奥行きのます（1〜9）。無ければ 0。 */
	private int depthAt(double mouseX, double mouseY) {
		int dx = Mth.floor(mouseX - (left + SIDE_X));
		int dy = Mth.floor(mouseY - (top + DEPTH_Y));
		if (dx < 0 || dx >= DEPTH_SEGMENT * BulkShape.MAX_DEPTH || dy < 0 || dy >= DEPTH_HEIGHT) {
			return 0;
		}
		return dx / DEPTH_SEGMENT + 1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		if (!shape().type().usesArea()) {
			return false;
		}
		int[] cell = cellAt(event.x(), event.y());
		if (cell != null) {
			if (event.button() == 0) {
				paint = !shape().cell(cell[0], cell[1]);
				setShape(shape().withCell(cell[0], cell[1], paint));
			} else if (event.button() == 1) {
				setShape(shape().withOrigin(cell[0], cell[1]));
			}
			AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
			return true;
		}
		int depth = depthAt(event.x(), event.y());
		if (depth > 0) {
			setShape(shape().withDepth(depth));
			AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (paint != null && event.button() == 0) {
			int[] cell = cellAt(event.x(), event.y());
			if (cell != null) {
				setShape(shape().withCell(cell[0], cell[1], paint));
			}
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		paint = null;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (shape().type().usesArea() && scrollY != 0 && mouseX >= left + SIDE_X && mouseX < left + WIDTH
				&& mouseY >= top + DEPTH_LABEL_Y && mouseY < top + DEPTH_Y + DEPTH_HEIGHT) {
			setShape(shape().withDepth(shape().depth() + (scrollY > 0 ? 1 : -1)));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	// ---- 描画 ----

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, PANEL_BORDER);
		graphics.fill(left, top, left + WIDTH, top + HEIGHT, PANEL_COLOR);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		BulkShape shape = shape();
		boolean area = shape.type().usesArea();

		graphics.text(font, fit(font, title.getString(), WIDTH - MARGIN * 2), left + MARGIN, top + TITLE_Y, TEXT_COLOR, false);
		graphics.text(font, fit(font, tr("screen", "bulk_break_candidates").getString(), CANDIDATE_LABEL_WIDTH - 2), left + MARGIN,
				top + CANDIDATE_Y + 6, TEXT_COLOR, false);
		graphics.text(font, fit(font, tr("screen", "bulk_break_shape").getString(), SIDE_WIDTH), left + SIDE_X,
				top + SHAPE_LABEL_Y, TEXT_COLOR, false);

		extractGrid(graphics, shape, area, mouseX, mouseY);

		// 奥行きのゲージ
		graphics.text(font, fit(font, tr("screen", "bulk_break_depth", shape.depth()).getString(), SIDE_WIDTH), left + SIDE_X,
				top + DEPTH_LABEL_Y, area ? TEXT_COLOR : HINT_COLOR, false);
		for (int i = 0; i < BulkShape.MAX_DEPTH; i++) {
			int sx = left + SIDE_X + i * DEPTH_SEGMENT;
			int color = area && i < shape.depth() ? DEPTH_ON : DEPTH_OFF;
			graphics.fill(sx, top + DEPTH_Y, sx + DEPTH_SEGMENT - 2, top + DEPTH_Y + DEPTH_HEIGHT, color);
		}

		// 壊す数と上限
		int limit = ClientServerConfig.bulkBreakMaxBlocks();
		int count = shape.areaVolume();
		boolean over = area && count > limit;
		Component countText = area ? tr("screen", "bulk_break_count", count) : tr("screen", "bulk_break_count_connected");
		graphics.text(font, fit(font, countText.getString(), SIDE_WIDTH), left + SIDE_X, top + COUNT_Y, over ? OVER_LIMIT_COLOR : TEXT_COLOR, false);
		graphics.text(font, fit(font, tr("screen", "bulk_break_limit", limit).getString(), SIDE_WIDTH), left + SIDE_X,
				top + COUNT_Y + 11, over ? OVER_LIMIT_COLOR : TEXT_COLOR, false);
		if (over && mouseX >= left + SIDE_X && mouseX < left + WIDTH - MARGIN && mouseY >= top + COUNT_Y && mouseY < top + COUNT_Y + 20) {
			graphics.setTooltipForNextFrame(tr("screen", "bulk_break_over_limit", limit), mouseX, mouseY);
		}

		// 操作の説明
		if (area) {
			graphics.text(font, fit(font, tr("screen", "bulk_break_hint_left").getString(), SIDE_WIDTH), left + SIDE_X,
					top + HINT_Y, HINT_COLOR, false);
			graphics.text(font, fit(font, tr("screen", "bulk_break_hint_right").getString(), SIDE_WIDTH), left + SIDE_X,
					top + HINT_Y + 11, HINT_COLOR, false);
		}
	}

	private void extractGrid(GuiGraphicsExtractor graphics, BulkShape shape, boolean area, int mouseX, int mouseY) {
		int[] hovered = area ? cellAt(mouseX, mouseY) : null;
		for (int row = 0; row < BulkShape.SIZE; row++) {
			for (int col = 0; col < BulkShape.SIZE; col++) {
				int cx = left + GRID_X + col * CELL;
				int cy = top + GRID_Y + row * CELL;
				graphics.fill(cx, cy, cx + CELL - 1, cy + CELL - 1, CELL_SHADE);
				graphics.fill(cx + 1, cy + 1, cx + CELL - 2, cy + CELL - 2, CELL_COLOR);
				if (shape.isOrigin(col, row)) {
					// 緑の「＋」
					graphics.fill(cx + 6, cy + 2, cx + 8, cy + 11, ORIGIN_COLOR);
					graphics.fill(cx + 2, cy + 6, cx + 11, cy + 8, ORIGIN_COLOR);
				} else if (shape.cell(col, row)) {
					// 白い印
					graphics.fill(cx + 5, cy + 3, cx + 8, cy + 10, MARK_COLOR);
				}
				if (hovered != null && hovered[0] == col && hovered[1] == row) {
					graphics.fill(cx, cy, cx + CELL - 1, cy + CELL - 1, CELL_HOVER);
				}
			}
		}
		if (!area) {
			int gx = left + GRID_X;
			int gy = top + GRID_Y;
			graphics.fill(gx, gy, gx + GRID_SIZE, gy + GRID_SIZE, DISABLED_COVER);
		}
	}
}
