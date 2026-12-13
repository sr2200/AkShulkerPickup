package com.akf.shulkerpicker.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.akf.shulkerpicker.MinecraftTestBootstrap;
import com.akf.shulkerpicker.bulkbreak.BulkBreakMode;
import com.akf.shulkerpicker.bulkbreak.BulkShape;
import com.akf.shulkerpicker.bulkbreak.SneakMode;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import java.util.List;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** パケットの読み書き（設計書 8章）。書いたものがそのまま読め、余りが残らないこと。 */
class PayloadCodecTest {
	@BeforeAll
	static void bootstrap() {
		MinecraftTestBootstrap.init();
	}

	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	@Test
	void serverConfigRoundTrip() {
		for (ServerConfigPayload payload : new ServerConfigPayload[] {
				new ServerConfigPayload(true, false, true, true, 64, 1.5, List.of()),
				new ServerConfigPayload(false, true, false, false, 729, 0.0,
						List.of(Identifier.parse("minecraft:oak_planks"), Identifier.parse("other_mod:board"))),
				new ServerConfigPayload(true, true, true, false, 1, 100.0, List.of(Identifier.parse("minecraft:stone_bricks")))}) {
			RegistryFriendlyByteBuf buf = buffer();
			ServerConfigPayload.STREAM_CODEC.encode(buf, payload);
			assertEquals(payload, ServerConfigPayload.STREAM_CODEC.decode(buf));
			assertEquals(0, buf.readableBytes());
		}
	}

	@Test
	void bulkBreakModeRoundTrip() {
		BulkBreakModePayload payload = new BulkBreakModePayload(new BulkBreakMode(true, SneakMode.ONLY,
				BulkShape.rect(3, 3, 3), BulkShape.rect(5, 5, 1).withOrigin(0, 4).withCell(4, 4, false),
				BulkShape.connected(), BulkShape.rect(9, 9, 1).withType(BulkShape.Type.CONNECTED_AREA),
				BulkShape.rect(5, 5, 5)));
		RegistryFriendlyByteBuf buf = buffer();
		BulkBreakModePayload.STREAM_CODEC.encode(buf, payload);
		assertEquals(payload, BulkBreakModePayload.STREAM_CODEC.decode(buf));
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void offModeRoundTrip() {
		BulkBreakModePayload payload = new BulkBreakModePayload(BulkBreakMode.OFF);
		RegistryFriendlyByteBuf buf = buffer();
		BulkBreakModePayload.STREAM_CODEC.encode(buf, payload);
		assertEquals(payload, BulkBreakModePayload.STREAM_CODEC.decode(buf));
		assertEquals(0, buf.readableBytes());
	}
}
