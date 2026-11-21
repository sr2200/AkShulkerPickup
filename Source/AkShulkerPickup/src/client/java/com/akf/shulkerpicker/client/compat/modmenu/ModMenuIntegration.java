package com.akf.shulkerpicker.client.compat.modmenu;

import com.akf.shulkerpicker.client.compat.yacl.YaclConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Mod Menu 連携（設計書 6章）。Mod Menu があるときだけ呼ばれる。
 * YACL が無いときは設定ボタンを出さない。YACL のクラスは、YACL があると確かめてからだけ読み込む。
 */
public class ModMenuIntegration implements ModMenuApi {
	private static final String YACL_ID = "yet_another_config_lib_v3";

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		if (FabricLoader.getInstance().isModLoaded(YACL_ID)) {
			return parent -> YaclConfigScreen.create(parent);
		}
		return parent -> null;
	}
}
