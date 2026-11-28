package com.akf.shulkerpicker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** 翻訳ファイル（設計書 7.5）。英語と日本語でキーと引数がそろっていること。 */
class LangFilesTest {
	private static final Pattern KEY = Pattern.compile(
			"(item|tooltip|message|container|button|config|command|key|key\\.category|hud|screen|bulk_shape)\\." + AkShulkerPicker.MOD_ID
					+ "\\.[A-Za-z0-9_.]+");
	/** %s、%1$s など。%% は数えない。 */
	private static final Pattern ARG = Pattern.compile("%(?:(\\d+)\\$)?s");

	private static Map<String, String> load(String lang) throws IOException {
		String path = "/assets/" + AkShulkerPicker.MOD_ID + "/lang/" + lang + ".json";
		try (InputStream in = LangFilesTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path);
			JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			Map<String, String> map = new LinkedHashMap<>();
			json.entrySet().forEach(e -> map.put(e.getKey(), e.getValue().getAsString()));
			return map;
		}
	}

	/** 文字列が使う引数の番号（%s は出てきた順に 1, 2, …）。 */
	private static TreeSet<Integer> args(String text) {
		TreeSet<Integer> set = new TreeSet<>();
		Matcher m = ARG.matcher(text.replace("%%", ""));
		int next = 1;
		while (m.find()) {
			set.add(m.group(1) != null ? Integer.parseInt(m.group(1)) : next++);
		}
		return set;
	}

	@Test
	void sameKeysInEnglishAndJapanese() throws IOException {
		assertEquals(new TreeSet<>(load("en_us").keySet()), new TreeSet<>(load("ja_jp").keySet()));
	}

	@Test
	void keysFollowVanillaFormat() throws IOException {
		List<String> bad = new ArrayList<>();
		for (String key : load("en_us").keySet()) {
			if (!KEY.matcher(key).matches()) {
				bad.add(key);
			}
		}
		assertTrue(bad.isEmpty(), "形が 7.5 と合わないキー: " + bad);
	}

	@Test
	void sameArgumentsInEnglishAndJapanese() throws IOException {
		Map<String, String> en = load("en_us");
		Map<String, String> ja = load("ja_jp");
		List<String> bad = new ArrayList<>();
		for (String key : en.keySet()) {
			if (ja.containsKey(key) && !args(en.get(key)).equals(args(ja.get(key)))) {
				bad.add(key);
			}
		}
		assertTrue(bad.isEmpty(), "引数が英語と日本語で違うキー: " + bad);
	}

	@Test
	void noEmptyValues() throws IOException {
		for (String lang : List.of("en_us", "ja_jp")) {
			load(lang).forEach((key, value) -> assertTrue(!value.isBlank(), lang + " の " + key + " が空"));
		}
	}
}
