package com.akf.shulkerpicker.bulkbreak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.akf.shulkerpicker.AkShulkerPicker;
import com.akf.shulkerpicker.MinecraftTestBootstrap;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * 一括破壊のブロックのタグのファイル（設計書 4.11.2、4.11.3、4.11.9、決定 #55）。
 * 書いてあるブロックとタグが実在すること。組どうしが重ならないことは、タグを読み込んだワールドで
 * サーバー GameTest（bulkBreakGroupTags）が確かめる。
 */
class BulkBreakTagFilesTest {
	private static final String TAG_DIR = "/data/" + AkShulkerPicker.MOD_ID + "/tags/block/";
	/** つながりの組の数（鉱石8・木13。決定 #55）。 */
	private static final int GROUP_COUNT = 21;

	@BeforeAll
	static void bootstrap() {
		MinecraftTestBootstrap.init();
	}

	private static JsonObject read(String path) throws IOException {
		try (InputStream in = BulkBreakTagFilesTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	/** この Mod のブロックのタグの名前（tags/block/ からの相対で、.json なし）。 */
	private static List<String> tagNames() throws IOException, URISyntaxException {
		URL url = BulkBreakTagFilesTest.class.getResource(TAG_DIR);
		assertNotNull(url, TAG_DIR);
		Path dir = Path.of(url.toURI());
		try (Stream<Path> files = Files.walk(dir)) {
			return files.filter(p -> p.toString().endsWith(".json"))
					.map(p -> dir.relativize(p).toString().replace('\\', '/'))
					.map(name -> name.substring(0, name.length() - ".json".length()))
					.sorted()
					.toList();
		}
	}

	/** タグのファイルがある（この Mod のものは resources、バニラのものは Minecraft の jar）。 */
	private static boolean tagExists(Identifier id) {
		return BulkBreakTagFilesTest.class.getResource("/data/" + id.getNamespace() + "/tags/block/" + id.getPath() + ".json") != null;
	}

	@Test
	void expectedTagsExist() throws IOException, URISyntaxException {
		List<String> names = tagNames();
		for (String name : List.of("bulk_break_excluded", "bulk_harvest", "bulk_break_hoe")) {
			assertTrue(names.contains(name), name + " が無い");
		}
		assertEquals(GROUP_COUNT, names.stream().filter(n -> n.startsWith(BulkBreakRules.GROUP_PREFIX)).count(), "つながりの組の数");
	}

	@Test
	void everyEntryExists() throws IOException, URISyntaxException {
		List<String> bad = new ArrayList<>();
		for (String name : tagNames()) {
			JsonObject json = read(TAG_DIR + name + ".json");
			assertTrue(json.has("values"), name + " に values が無い");
			// replace: true だと、ほかのデータパックが足した分を消してしまう
			assertFalse(json.has("replace") && json.get("replace").getAsBoolean(), name + " が replace: true");
			assertFalse(json.getAsJsonArray("values").isEmpty(), name + " が空");
			for (JsonElement element : json.getAsJsonArray("values")) {
				String value = element.isJsonObject() ? element.getAsJsonObject().get("id").getAsString() : element.getAsString();
				if (value.startsWith("#")) {
					if (!tagExists(Identifier.parse(value.substring(1)))) {
						bad.add(name + ": タグ " + value);
					}
				} else if (!BuiltInRegistries.BLOCK.containsKey(Identifier.parse(value))) {
					bad.add(name + ": ブロック " + value);
				}
			}
		}
		assertTrue(bad.isEmpty(), "見つからない項目: " + bad);
	}

	@Test
	void onlyGroupFilesAreGroupTags() throws IOException, URISyntaxException {
		for (String name : tagNames()) {
			TagKey<net.minecraft.world.level.block.Block> tag = TagKey.create(Registries.BLOCK, AkShulkerPicker.id(name));
			assertEquals(name.startsWith(BulkBreakRules.GROUP_PREFIX), BulkBreakRules.isGroupTag(tag), name);
		}
		// バニラの同じ名前のタグは組にしない（名前空間で見分ける）
		assertFalse(BulkBreakRules.isGroupTag(TagKey.create(Registries.BLOCK,
				Identifier.fromNamespaceAndPath("minecraft", BulkBreakRules.GROUP_PREFIX + "iron_ores"))));
	}
}
