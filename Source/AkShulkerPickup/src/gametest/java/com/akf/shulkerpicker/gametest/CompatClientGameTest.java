package com.akf.shulkerpicker.gametest;

import com.akf.shulkerpicker.AkShulkerPicker;
import java.lang.reflect.Method;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.client.gui.screens.Screen;

/**
 * Mod Menu と YACL の連携（設計書 6章、10章）。{@code -Pcompat=none / modmenu / all} の3通りで動かす。
 * <ul>
 * <li>Mod Menu なし：連携のエントリーポイントは呼ばれない（起動できれば良い）
 * <li>Mod Menu だけ：設定画面のファクトリーが null を返し、設定ボタンが無効になる
 * <li>両方あり：YACL の設定画面が開く
 * </ul>
 * Mod Menu の API はテストのコンパイルに入っていないので、リフレクションで呼ぶ。
 */
public class CompatClientGameTest implements FabricClientGameTest {
	private static final String MODMENU_ID = "modmenu";
	private static final String YACL_ID = "yet_another_config_lib_v3";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) {
			return; // shots.bat の時は撮影だけ
		}
		FabricLoader loader = FabricLoader.getInstance();
		boolean modMenu = loader.isModLoaded(MODMENU_ID);
		boolean yacl = loader.isModLoaded(YACL_ID);
		AkShulkerPicker.LOGGER.info("CompatClientGameTest: modmenu={}, yacl={}", modMenu, yacl);
		if (!modMenu) {
			return;
		}
		Object integration = loader.getEntrypointContainers(MODMENU_ID, Object.class).stream()
				.filter(c -> c.getProvider().getMetadata().getId().equals(AkShulkerPicker.MOD_ID))
				.map(EntrypointContainer::getEntrypoint)
				.findFirst()
				.orElseThrow(() -> new AssertionError("Mod Menu のエントリーポイントが無い"));

		Screen screen = context.computeOnClient(client -> {
			try {
				Object factory = integration.getClass().getMethod("getModConfigScreenFactory").invoke(integration);
				Method create = factory.getClass().getMethod("create", Screen.class);
				create.setAccessible(true);
				return (Screen) create.invoke(factory, (Screen) null);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError("設定画面のファクトリーを呼べない", e);
			}
		});
		if (!yacl) {
			if (screen != null) {
				throw new AssertionError("YACL が無いのに設定画面が作られた: " + screen);
			}
			return;
		}
		if (screen == null) {
			throw new AssertionError("YACL があるのに設定画面が作られない");
		}
		context.runOnClient(client -> client.gui.setScreen(screen));
		context.waitTicks(5);
		context.takeScreenshot("compat_yacl_config");
		context.runOnClient(client -> client.gui.setScreen(null));
	}
}
