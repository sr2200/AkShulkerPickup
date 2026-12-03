package com.akf.shulkerpicker.bulkbreak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.akf.shulkerpicker.MinecraftTestBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** スニーク中の動き（設計書 4.11.1、Mod 設定 bulkBreakSneak）。 */
class SneakModeTest {
	@BeforeAll
	static void bootstrap() {
		MinecraftTestBootstrap.init();
	}

	@Test
	void activeBySneaking() {
		assertTrue(SneakMode.PAUSE.active(false));
		assertFalse(SneakMode.PAUSE.active(true));
		assertTrue(SneakMode.IGNORE.active(false));
		assertTrue(SneakMode.IGNORE.active(true));
		assertFalse(SneakMode.ONLY.active(false));
		assertTrue(SneakMode.ONLY.active(true));
	}

	@Test
	void idRoundTrip() {
		for (SneakMode mode : SneakMode.values()) {
			assertEquals(mode, SneakMode.byId(mode.id()));
		}
		assertEquals("ignore", SneakMode.IGNORE.id());
	}

	@Test
	void unknownIdIsNull() {
		assertNull(SneakMode.byId("sometimes"));
		assertNull(SneakMode.byId("PAUSE"));
		assertNull(SneakMode.byId(""));
	}

	@Test
	void modeIsActiveOnlyWhenEnabledAndSneakMatches() {
		BulkBreakMode on = new BulkBreakMode(true, SneakMode.ONLY, BulkShape.connected(), BulkShape.connected(),
				BulkShape.connected(), BulkShape.connected(), BulkShape.connected());
		assertTrue(on.activeFor(true));
		assertFalse(on.activeFor(false));
		BulkBreakMode off = new BulkBreakMode(false, SneakMode.IGNORE, BulkShape.connected(), BulkShape.connected(),
				BulkShape.connected(), BulkShape.connected(), BulkShape.connected());
		assertFalse(off.activeFor(true));
		assertFalse(off.activeFor(false));
	}

	@Test
	void modeStreamCodecRoundTrip() {
		BulkBreakMode mode = new BulkBreakMode(true, SneakMode.IGNORE, BulkShape.rect(5, 5, 5), BulkShape.connected(),
				BulkShape.rect(3, 3, 1).withOrigin(0, 0), BulkShape.rect(9, 9, 1).withType(BulkShape.Type.CONNECTED_AREA),
				BulkShape.rect(1, 2, 1));
		ByteBuf buf = Unpooled.buffer();
		BulkBreakMode.STREAM_CODEC.encode(buf, mode);
		assertEquals(mode, BulkBreakMode.STREAM_CODEC.decode(buf));
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void unknownSneakOrdinalFallsBackToPause() {
		// 壊れた値や、新しい版のクライアントから来た知らない値は既定（PAUSE）にする。
		// 先頭は enabled（1バイト）、次がスニーク中の動きの番号（VarInt。128 未満なら1バイト）
		BulkBreakMode ignore = new BulkBreakMode(true, SneakMode.IGNORE, BulkShape.connected(), BulkShape.connected(),
				BulkShape.connected(), BulkShape.connected(), BulkShape.connected());
		ByteBuf buf = Unpooled.buffer();
		BulkBreakMode.STREAM_CODEC.encode(buf, ignore);
		assertEquals(SneakMode.IGNORE.ordinal(), buf.getByte(1));
		buf.setByte(1, 99);
		BulkBreakMode decoded = BulkBreakMode.STREAM_CODEC.decode(buf);
		assertEquals(SneakMode.PAUSE, decoded.sneak());
		assertEquals(ignore.pickaxe(), decoded.pickaxe());
	}
}
