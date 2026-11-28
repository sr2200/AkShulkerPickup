package com.akf.shulkerpicker.bulkbreak;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 壊し方の形（設計書 4.11.2、5.4、8章）。 */
class BulkShapeTest {
	@Test
	void rectIsCenteredAndCounted() {
		BulkShape shape = BulkShape.rect(3, 3, 2);
		assertEquals(BulkShape.Type.AREA, shape.type());
		assertEquals(9, shape.cellCount());
		assertEquals(18, shape.areaVolume());
		assertTrue(shape.isOrigin(BulkShape.CENTER, BulkShape.CENTER));
		assertTrue(shape.cell(3, 3));
		assertFalse(shape.cell(2, 4));
		assertArrayEquals(new int[] {3, 3}, shape.rectangleSize());
	}

	@Test
	void originCannotBeRemovedAndMovesWithRightClick() {
		BulkShape shape = BulkShape.rect(1, 1, 1);
		assertEquals(shape, shape.withCell(BulkShape.CENTER, BulkShape.CENTER, false));
		BulkShape moved = shape.withOrigin(4, 6);
		assertTrue(moved.isOrigin(4, 6));
		// 元の起点のマスは壊すマスのまま残る
		assertTrue(moved.cell(4, 4));
		assertTrue(moved.cell(4, 6));
		assertEquals(2, moved.cellCount());
		assertEquals(1, moved.cleared().cellCount());
	}

	@Test
	void nonRectangleHasNoSize() {
		BulkShape cross = BulkShape.rect(1, 1, 1)
				.withCell(3, 4, true).withCell(5, 4, true).withCell(4, 3, true).withCell(4, 5, true);
		assertNull(cross.rectangleSize());
		assertEquals(5, cross.cellCount());
	}

	@Test
	void connectedHasNoVolume() {
		assertEquals(0, BulkShape.connected().areaVolume());
		assertFalse(BulkShape.Type.CONNECTED.usesArea());
		assertTrue(BulkShape.Type.CONNECTED_AREA.sameBlockOnly());
		assertFalse(BulkShape.Type.AREA.sameBlockOnly());
	}

	@Test
	void depthIsClamped() {
		assertEquals(1, BulkShape.rect(3, 3, 0).depth());
		assertEquals(9, BulkShape.rect(3, 3, 20).withDepth(12).depth());
	}

	@Test
	void jsonRoundTripKeepsOriginAndCells() {
		BulkShape shape = BulkShape.rect(5, 3, 4).withOrigin(4, 5).withType(BulkShape.Type.CONNECTED_AREA);
		BulkShape read = BulkShape.fromJson(JsonParser.parseString(shape.toJson().toString()));
		assertEquals(shape, read);
		assertEquals("..##+##..", read.cellsText()[5]);
		assertEquals("..#####..", read.cellsText()[4]);
	}

	@Test
	void jsonConnectedWithoutCells() {
		BulkShape read = BulkShape.fromJson(JsonParser.parseString("{\"shape\": \"connected\"}"));
		assertEquals(BulkShape.Type.CONNECTED, read.type());
	}

	@Test
	void invalidJsonReturnsNull() {
		List<String> bad = new ArrayList<>(List.of(
				"{\"shape\": \"cube\"}",
				"{\"shape\": \"area\"}",
				"{\"shape\": \"area\", \"depth\": 1, \"cells\": [\"#\"]}",
				"[1, 2]"));
		String rows = "\".........\", \".........\", \".........\", \".........\", \"....%s....\", \".........\", \".........\", \".........\", \".........\"";
		// 起点が無い、2つある、知らない文字
		bad.add("{\"shape\": \"area\", \"depth\": 1, \"cells\": [" + rows.formatted("#") + "]}");
		bad.add("{\"shape\": \"area\", \"depth\": 1, \"cells\": [" + rows.formatted("+").replaceFirst("\\.\\.\\.\\.\\.\\.\\.\\.\\.", "+........") + "]}");
		bad.add("{\"shape\": \"area\", \"depth\": 1, \"cells\": [" + rows.formatted("x") + "]}");
		for (String text : bad) {
			assertNull(BulkShape.fromJson(JsonParser.parseString(text)), text);
		}
		String good = "{\"shape\": \"area\", \"depth\": 2, \"cells\": [" + rows.formatted("+") + "]}";
		assertEquals(BulkShape.rect(1, 1, 2), BulkShape.fromJson(JsonParser.parseString(good)));
	}

	@Test
	void streamCodecRoundTrip() {
		BulkShape shape = BulkShape.rect(5, 5, 7).withOrigin(0, 8).withCell(8, 0, true).withType(BulkShape.Type.CONNECTED_AREA);
		ByteBuf buf = Unpooled.buffer();
		BulkShape.STREAM_CODEC.encode(buf, shape);
		assertEquals(shape, BulkShape.STREAM_CODEC.decode(buf));
	}

	@Test
	void toolShapesCycleAddAndRemove() {
		ToolShapes shapes = new ToolShapes(0, List.of(BulkShape.rect(3, 3, 1), BulkShape.connected()));
		assertEquals(BulkShape.Type.CONNECTED, shapes.next().current().type());
		assertEquals(0, shapes.next().next().selected());
		ToolShapes added = shapes.addCopy();
		assertEquals(3, added.shapes().size());
		assertEquals(2, added.selected());
		ToolShapes full = added.addCopy().addCopy().addCopy();
		assertEquals(BulkShape.MAX_CANDIDATES, full.shapes().size());
		ToolShapes one = new ToolShapes(0, List.of(BulkShape.connected()));
		assertEquals(one, one.removeCurrent());
		assertEquals(1, new ToolShapes(1, List.of(BulkShape.connected(), BulkShape.rect(3, 3, 1))).removeCurrent().shapes().size());
		// 番号が候補の数を超えたら最初に戻す
		assertEquals(0, new ToolShapes(7, List.of(BulkShape.connected())).selected());
	}

	@Test
	void toolShapesFromJsonUsesDefaultsForBrokenValues() {
		List<String> warnings = new ArrayList<>();
		ToolShapes read = ToolShapes.fromJson(JsonParser.parseString(
				"{\"selected\": 1, \"shapes\": [{\"shape\": \"connected\"}, {\"shape\": \"nope\"}]}"), ToolKind.AXE, warnings);
		assertEquals(2, read.shapes().size());
		assertEquals(1, read.selected());
		assertEquals(BulkShape.rect(3, 3, 1), read.current());
		assertEquals(1, warnings.size());
		assertEquals(ToolShapes.defaults(ToolKind.AXE), ToolShapes.fromJson(null, ToolKind.AXE, warnings));
		assertEquals(ToolShapes.defaults(ToolKind.AXE),
				ToolShapes.fromJson(JsonParser.parseString("{\"shapes\": []}"), ToolKind.AXE, warnings));
	}
}
