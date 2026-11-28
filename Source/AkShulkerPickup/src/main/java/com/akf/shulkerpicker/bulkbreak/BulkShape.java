package com.akf.shulkerpicker.bulkbreak;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.network.codec.StreamCodec;

/**
 * 一括破壊の壊し方の候補1つ（設計書 4.11.2）。変更できない値として扱う（with〜 で新しいものを作る）。
 *
 * <p>範囲は 9×9 のマス目（{@link #SIZE}）で面の形を決め、奥行きの分だけ重ねる。マス目の行 0 が上、列 0 が左。
 * 起点のマスはいつも壊すマスとして扱う。
 */
public final class BulkShape {
	public static final int SIZE = 9;
	public static final int CENTER = SIZE / 2;
	public static final int MAX_DEPTH = 9;
	public static final int MAX_CANDIDATES = 5;

	/** 壊し方の種類。 */
	public enum Type {
		CONNECTED("connected"),
		AREA("area"),
		CONNECTED_AREA("connected_area");

		private final String id;

		Type(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}

		/** マス目と奥行きを使うか。 */
		public boolean usesArea() {
			return this != CONNECTED;
		}

		/** 起点と同じブロックだけを壊すか。 */
		public boolean sameBlockOnly() {
			return this != AREA;
		}

		public Type next() {
			Type[] values = values();
			return values[(ordinal() + 1) % values.length];
		}

		public static Type byId(String id) {
			for (Type type : values()) {
				if (type.id.equals(id)) {
					return type;
				}
			}
			return null;
		}
	}

	private final Type type;
	/** 行ごとの9ビット。ビット c が列 c。 */
	private final int[] rows;
	private final int originCol;
	private final int originRow;
	private final int depth;

	private BulkShape(Type type, int[] rows, int originCol, int originRow, int depth) {
		this.type = type;
		this.rows = rows.clone();
		this.originCol = originCol;
		this.originRow = originRow;
		this.depth = depth;
		// 起点はいつも壊すマス
		this.rows[originRow] |= 1 << originCol;
	}

	/** 起点を真ん中にした 幅×高さ×奥行き の四角。幅と高さは奇数にする。 */
	public static BulkShape rect(int width, int height, int depth) {
		int[] rows = new int[SIZE];
		int halfW = width / 2;
		int halfH = height / 2;
		for (int r = CENTER - halfH; r <= CENTER + halfH; r++) {
			for (int c = CENTER - halfW; c <= CENTER + halfW; c++) {
				rows[r] |= 1 << c;
			}
		}
		return new BulkShape(Type.AREA, rows, CENTER, CENTER, clampDepth(depth));
	}

	/** つながり。マス目は 3×3×1 を持っておく（範囲に切り替えたときに使う）。 */
	public static BulkShape connected() {
		return rect(3, 3, 1).withType(Type.CONNECTED);
	}

	public static BulkShape of(Type type, int[] rows, int originCol, int originRow, int depth) {
		if (rows.length != SIZE || !inGrid(originCol) || !inGrid(originRow)) {
			throw new IllegalArgumentException("bad shape");
		}
		int[] masked = new int[SIZE];
		for (int i = 0; i < SIZE; i++) {
			masked[i] = rows[i] & ((1 << SIZE) - 1);
		}
		return new BulkShape(type, masked, originCol, originRow, clampDepth(depth));
	}

	private static int clampDepth(int depth) {
		return Math.max(1, Math.min(MAX_DEPTH, depth));
	}

	private static boolean inGrid(int v) {
		return v >= 0 && v < SIZE;
	}

	public Type type() {
		return type;
	}

	public int depth() {
		return depth;
	}

	public int originCol() {
		return originCol;
	}

	public int originRow() {
		return originRow;
	}

	public boolean cell(int col, int row) {
		return inGrid(col) && inGrid(row) && (rows[row] & (1 << col)) != 0;
	}

	public boolean isOrigin(int col, int row) {
		return col == originCol && row == originRow;
	}

	public BulkShape withType(Type newType) {
		return new BulkShape(newType, rows, originCol, originRow, depth);
	}

	public BulkShape withDepth(int newDepth) {
		return new BulkShape(type, rows, originCol, originRow, clampDepth(newDepth));
	}

	/** マスを壊す／壊さないにする。起点のマスは外せない。 */
	public BulkShape withCell(int col, int row, boolean on) {
		if (!inGrid(col) || !inGrid(row) || (isOrigin(col, row) && !on)) {
			return this;
		}
		int[] copy = rows.clone();
		if (on) {
			copy[row] |= 1 << col;
		} else {
			copy[row] &= ~(1 << col);
		}
		return new BulkShape(type, copy, originCol, originRow, depth);
	}

	/** 起点を移す。移した先は壊すマスになり、元の起点のマスは壊すマスのまま残る。 */
	public BulkShape withOrigin(int col, int row) {
		if (!inGrid(col) || !inGrid(row)) {
			return this;
		}
		return new BulkShape(type, rows, col, row, depth);
	}

	/** 起点以外のマスをすべて外す。 */
	public BulkShape cleared() {
		return new BulkShape(type, new int[SIZE], originCol, originRow, depth);
	}

	/** 面の形のマス数。 */
	public int cellCount() {
		int count = 0;
		for (int row : rows) {
			count += Integer.bitCount(row);
		}
		return count;
	}

	/** 範囲で壊すブロックの数（面の形のマス数 × 奥行き）。つながりのときは 0。 */
	public int areaVolume() {
		return type.usesArea() ? cellCount() * depth : 0;
	}

	/** 選んだマスが四角なら {幅, 高さ}、そうでなければ null。 */
	public int[] rectangleSize() {
		int minC = SIZE, maxC = -1, minR = SIZE, maxR = -1;
		for (int r = 0; r < SIZE; r++) {
			for (int c = 0; c < SIZE; c++) {
				if (cell(c, r)) {
					minC = Math.min(minC, c);
					maxC = Math.max(maxC, c);
					minR = Math.min(minR, r);
					maxR = Math.max(maxR, r);
				}
			}
		}
		int w = maxC - minC + 1;
		int h = maxR - minR + 1;
		return w * h == cellCount() ? new int[] {w, h} : null;
	}

	// ---- 設定ファイル（設計書 5.4） ----

	/** 9行の文字列。'#' が壊すマス、'.' が壊さないマス、'+' が起点。 */
	public String[] cellsText() {
		String[] text = new String[SIZE];
		for (int r = 0; r < SIZE; r++) {
			StringBuilder sb = new StringBuilder(SIZE);
			for (int c = 0; c < SIZE; c++) {
				sb.append(isOrigin(c, r) ? '+' : cell(c, r) ? '#' : '.');
			}
			text[r] = sb.toString();
		}
		return text;
	}

	public JsonObject toJson() {
		JsonObject json = new JsonObject();
		json.addProperty("shape", type.id());
		if (type.usesArea()) {
			json.addProperty("depth", depth);
		}
		// つながりでもマス目は残す（範囲に切り替えたときに使う）
		JsonArray cells = new JsonArray();
		for (String row : cellsText()) {
			cells.add(row);
		}
		json.add("cells", cells);
		return json;
	}

	/**
	 * 設定ファイルの1つの候補を読む。読めないときは null（呼ぶ側で既定値にする）。
	 * つながりでマス目が無いときは 3×3×1 のマス目を持たせる。
	 */
	public static BulkShape fromJson(JsonElement element) {
		if (!(element instanceof JsonObject json)) {
			return null;
		}
		if (!(json.get("shape") instanceof JsonPrimitive shapeValue) || !shapeValue.isString()) {
			return null;
		}
		Type type = Type.byId(shapeValue.getAsString().toLowerCase(Locale.ROOT));
		if (type == null) {
			return null;
		}
		int depth = 1;
		if (json.get("depth") instanceof JsonPrimitive depthValue && depthValue.isNumber()) {
			depth = depthValue.getAsInt();
		} else if (json.has("depth")) {
			return null;
		}
		JsonElement cells = json.get("cells");
		if (cells == null) {
			return type.usesArea() ? null : connected();
		}
		BulkShape grid = parseCells(cells);
		if (grid == null) {
			return null;
		}
		return grid.withType(type).withDepth(depth);
	}

	private static BulkShape parseCells(JsonElement element) {
		if (!(element instanceof JsonArray array) || array.size() != SIZE) {
			return null;
		}
		int[] rows = new int[SIZE];
		int originCol = -1;
		int originRow = -1;
		for (int r = 0; r < SIZE; r++) {
			if (!(array.get(r) instanceof JsonPrimitive p) || !p.isString()) {
				return null;
			}
			String line = p.getAsString();
			if (line.length() != SIZE) {
				return null;
			}
			for (int c = 0; c < SIZE; c++) {
				switch (line.charAt(c)) {
					case '.' -> {
					}
					case '#' -> rows[r] |= 1 << c;
					case '+' -> {
						if (originCol >= 0) {
							return null;
						}
						originCol = c;
						originRow = r;
						rows[r] |= 1 << c;
					}
					default -> {
						return null;
					}
				}
			}
		}
		if (originCol < 0) {
			return null;
		}
		return new BulkShape(Type.AREA, rows, originCol, originRow, 1);
	}

	// ---- 通信（設計書 8章） ----

	public static final StreamCodec<ByteBuf, BulkShape> STREAM_CODEC = StreamCodec.of(BulkShape::write, BulkShape::read);

	private static void write(ByteBuf buf, BulkShape shape) {
		buf.writeByte(shape.type.ordinal());
		for (int row : shape.rows) {
			buf.writeShort(row);
		}
		buf.writeByte(shape.originRow * SIZE + shape.originCol);
		buf.writeByte(shape.depth);
	}

	/** 知らない値は既定に近い形に直す（設計書 8章）。 */
	private static BulkShape read(ByteBuf buf) {
		int typeIndex = buf.readUnsignedByte();
		int[] rows = new int[SIZE];
		for (int r = 0; r < SIZE; r++) {
			rows[r] = buf.readUnsignedShort() & ((1 << SIZE) - 1);
		}
		int origin = buf.readUnsignedByte();
		int depth = buf.readUnsignedByte();
		Type[] types = Type.values();
		Type type = typeIndex < types.length ? types[typeIndex] : Type.AREA;
		if (origin >= SIZE * SIZE) {
			origin = CENTER * SIZE + CENTER;
		}
		return new BulkShape(type, rows, origin % SIZE, origin / SIZE, clampDepth(depth));
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof BulkShape other && type == other.type && depth == other.depth
				&& originCol == other.originCol && originRow == other.originRow && Arrays.equals(rows, other.rows);
	}

	@Override
	public int hashCode() {
		return ((Arrays.hashCode(rows) * 31 + type.hashCode()) * 31 + depth) * 31 + originRow * SIZE + originCol;
	}

	@Override
	public String toString() {
		return type.id() + "(" + String.join("/", cellsText()) + "x" + depth + ")";
	}
}
