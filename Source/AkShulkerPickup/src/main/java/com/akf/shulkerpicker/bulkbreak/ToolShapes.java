package com.akf.shulkerpicker.bulkbreak;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;

/**
 * 1つの道具の種類の、壊し方の候補（1〜5個）と今選んでいる候補の番号（設計書 4.11.2、Mod 設定 bulkBreakPickaxe など）。
 * 変更できない値として扱う。
 */
public record ToolShapes(int selected, List<BulkShape> shapes) {
	public ToolShapes {
		if (shapes.isEmpty()) {
			throw new IllegalArgumentException("shapes is empty");
		}
		shapes = List.copyOf(shapes.size() > BulkShape.MAX_CANDIDATES ? shapes.subList(0, BulkShape.MAX_CANDIDATES) : shapes);
		// 候補の数を超えたら最初に戻す（4.11.2）
		if (selected < 0 || selected >= shapes.size()) {
			selected = 0;
		}
	}

	public static ToolShapes defaults(ToolKind kind) {
		return new ToolShapes(0, kind.defaultShapes());
	}

	public BulkShape current() {
		return shapes.get(selected);
	}

	/** H キー：次の候補へ（最後まで行ったら最初へ）。 */
	public ToolShapes next() {
		return new ToolShapes((selected + 1) % shapes.size(), shapes);
	}

	public ToolShapes select(int index) {
		return new ToolShapes(index, shapes);
	}

	public ToolShapes replace(int index, BulkShape shape) {
		List<BulkShape> list = new ArrayList<>(shapes);
		list.set(index, shape);
		return new ToolShapes(selected, list);
	}

	/** 今の候補を複製して後ろに足し、それを選ぶ（5個まで）。 */
	public ToolShapes addCopy() {
		if (shapes.size() >= BulkShape.MAX_CANDIDATES) {
			return this;
		}
		List<BulkShape> list = new ArrayList<>(shapes);
		list.add(current());
		return new ToolShapes(list.size() - 1, list);
	}

	/** 今の候補を消す（1個は残す）。 */
	public ToolShapes removeCurrent() {
		if (shapes.size() <= 1) {
			return this;
		}
		List<BulkShape> list = new ArrayList<>(shapes);
		list.remove(selected);
		return new ToolShapes(Math.min(selected, list.size() - 1), list);
	}

	public JsonObject toJson() {
		JsonObject json = new JsonObject();
		json.addProperty("selected", selected);
		JsonArray array = new JsonArray();
		for (BulkShape shape : shapes) {
			array.add(shape.toJson());
		}
		json.add("shapes", array);
		return json;
	}

	/**
	 * 設定ファイルから読む。無ければ既定値。読めない候補は既定の 3×3×1 にし、候補が0個なら既定値にする（5.4）。
	 */
	public static ToolShapes fromJson(JsonElement element, ToolKind kind, List<String> warnings) {
		if (element == null) {
			return defaults(kind);
		}
		if (!(element instanceof JsonObject json) || !(json.get("shapes") instanceof JsonArray array)) {
			warnings.add(kind.id() + ": not an object with 'shapes'");
			return defaults(kind);
		}
		List<BulkShape> list = new ArrayList<>();
		for (JsonElement item : array) {
			BulkShape shape = BulkShape.fromJson(item);
			if (shape == null) {
				warnings.add(kind.id() + ": invalid shape " + item);
				shape = BulkShape.rect(3, 3, 1);
			}
			list.add(shape);
		}
		if (list.isEmpty()) {
			warnings.add(kind.id() + ": no shapes");
			return defaults(kind);
		}
		if (list.size() > BulkShape.MAX_CANDIDATES) {
			warnings.add(kind.id() + ": more than " + BulkShape.MAX_CANDIDATES + " shapes");
		}
		int selected = 0;
		if (json.get("selected") instanceof JsonPrimitive p && p.isNumber()) {
			selected = p.getAsInt();
		}
		return new ToolShapes(selected, list);
	}
}
