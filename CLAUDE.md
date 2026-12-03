# CLAUDE.md

Ak Shulker Picker（Mod ID: `ak_shulker_picker`）の開発ガイド。仕様の正本は [Docs/設計書.md](Docs/設計書.md)。仕様を変えるときは、先に設計書を更新する。

## リポジトリ構成

| パス | 内容 |
| --- | --- |
| `Docs/` | 設計書 |
| `Source/AkShulkerPickup/` | Mod の Gradle プロジェクト（fabric-example-mod の雛形。`src/main` と `src/client` に分かれている） |
| `TODO.todo` | タスク管理（VSCode 拡張 Todo+ の形式） |

## 環境

- Minecraft 26.3 / Fabric Loader 0.20.1 以上 / Fabric API 0.166.2+26.3 以上 / Java 25 / Gradle 9.8.2 / Loom 1.19-SNAPSHOT
- Loom は難読化なし版向け（プラグイン ID `net.fabricmc.fabric-loom`）。依存は `implementation` / `compileOnly` / `localRuntime` で書き、`modImplementation` などの `mod*` 系は使わない
- 識別子は `Identifier`（`ResourceLocation` ではない）
- Minecraft 26.x は難読化されていない。**名前は Mojang 公式名を使う**（Yarn の名前は使わない）。例：`ItemEntity`、`AbstractContainerMenu`、`DataComponents`、`InteractionResult`、`CreativeModeTab`
- 任意の連携：Mod Menu、YACL v3（`compileOnly` と `localRuntime`。jar に同梱しない）

## よく使うコマンド

`Source/AkShulkerPickup/` で実行する。

```text
./gradlew build          # ビルドとテスト（成功するとパッチ番号が上がる：0.0.1 → 0.0.2）
./gradlew build -Prelease releaseZip  # リリースビルド（マイナーを上げてパッチを 0 に：0.0.2 → 0.1.0）と配布用の zip（build/distributions/AkShulkerPicker-<版>.zip：jar・LICENSE・src/dist/README.txt。releaseZip だけなら版は上がらない。遊ぶ人向けの説明を変えたら README.txt も直す）
./gradlew runClient      # クライアントを起動
./gradlew runServer      # 専用サーバーを起動
./gradlew runClientGameTest  # クライアント GameTest（画面の文字の確認。スクリーンショットは build/run/clientGameTest/screenshots）
python tools/gen_gui_textures.py  # GUI テクスチャを作り直す
shots.bat                # 投稿ページ用のスクリーンショット5枚（下の説明）
pwsh tools/thumbnail/genthumb.ps1  # 投稿ページのサムネイル（Docs/release/thumbnail.png、1280×720、版の番号入り。リリースビルドの後に作り直す。Windows PowerShell 5 では日本語が化ける）
```

`shots.bat` は、クラフターズコロニーの投稿ページ（下書きは `Docs/release/post-draft.md`）用のスクリーンショット5枚（一括破壊・設定画面・ツールチップ・壊し方の設定画面・クワの収穫、1920×1080）を `Docs/release/Screenshot/auto/` に撮る（`runClientGameTestShots`、テストの `PostScreenshots`。平らな世界に坑道と麦畑を作って撮る。ほかのクライアント GameTest はこの時は何もしない。版は上げない。ゲームの窓が数分開くので操作しない）。手本は AK Trade Expansion の `shots.bat`。

バージョンは `Source/AkShulkerPickup/version.properties` に記録する（設計書 7.6）。`gradle.properties` に `version` は書かない。試しにビルドしただけで番号を進めたくないときは、`version.properties` を元に戻す。

## 実装ルール

- **設定は ItemStack のデータコンポーネントに保存する**（`stored_shulker` と `filter`）。ワールドごとのファイルや Data Attachment は使わない。
- ItemStack とコンポーネントは変更できない値として扱う。書き換えたら `set` し直す。
- ワールドでの操作（W1〜W6）と自動収納は**サーバー側だけ**で行う。クライアント側は `InteractionResult` を返すだけにする。メニューの中の操作（バンドル式の B1〜B5、登録スロット、見本スロット）はバニラのバンドルと同じく両側で同じ処理を動かし、サーバーの結果で確定する（設計書 4.2.2、8章）。
- YACL のクラスを参照してよいのは `client/.../compat/yacl` パッケージの中だけ。Mod Menu のクラスは `compat/modmenu` の中だけ。どちらも無い環境で Mod が起動することを必ず確認する。
- `ModConfig` は YACL に依存させない（Gson だけで読み書きする）。
- クライアント専用のコードは `src/client` に置く。`src/main` から参照しない。
- Mixin は最小限にする（今は `ItemEntityMixin`、`ShulkerBoxSlotMixin`、`BundleContentsMixin` の3つ）。Fabric API にあるイベントで済むならそちらを使う。
- アイテムの複製と消失を防ぐ。登録では、ブロックエンティティの中身を空にしてからブロックを消す。シュルカーやバンドルに入れられるのは未登録のピッカーだけにし、中身（バンドルの中も含む）に登録済みのピッカーがあるシュルカーは登録しない（設計書 5.3）。
- `stored_shulker` の値はバニラの `ItemStackTemplate`（変更できない record）にする。`ItemStack` をそのままコンポーネントの値にしない。
- 26.3 では `ClickType` が `ContainerInput` に改名されている。
- GUI の配置を変えたら、`ShulkerPickerMenu` / `PickerContentsMenu` の定数と `tools/gen_gui_textures.py` の定数をそろえ、テクスチャを作り直す。画面の右上（他の Mod がボタンを置きやすい場所）にはボタンや表示を置かない（設計書 4.6）。
- 表示する文字列はすべて翻訳キーにし、`en_us.json` と `ja_jp.json` の両方に追加する。キーはバニラと同じ形 `<種類>.ak_shulker_picker.<名前>`（例：`message.ak_shulker_picker.registered`）。種類の一覧は設計書 7.5。

## 作業の進め方

- タスクは `TODO.todo` で管理する。終わったものは `✔` にし、`@done(YY-MM-DD HH:mm)` を付ける。
- **変更履歴**：0.1.0 より後に入れた、遊ぶ人に見える変更は `Docs/release/CHANGES.md` の「未リリース」に、遊ぶ人向けの言葉で書く（追加・変更・修正。設定を足したら設定名も書く。公開前の機能を直した時は、その機能の「追加」の説明を書き直す）。短い版 `Docs/release/CHANGES-short.md`（投稿ページの更新履歴用、1つの変更を1行）も合わせて直す。リリースビルド（`./gradlew build -Prelease releaseZip`）を実行したら、両方の「未リリース」の見出しをそのバージョンと日付に変え、新しい「未リリース」を上に作る。同時に投稿ページの下書き `Docs/release/post-draft.md` の「更新履歴」の先頭に、そのバージョンの `CHANGES-short.md` を1行にまとめて足し、機能を足した時は「できること」と zip の `src/dist/README.txt` も直す（手本は AK Trade Expansion の `docs/release/CHANGES.md`）
- 仕様で迷ったら設計書 11章「未決事項・確認事項」を見る。そこに無ければユーザーに確認する。
