# CLAUDE.md

Ak Shulker Picker（Mod ID: `ak_shulker_picker`）の開発ガイド。仕様の正本は [Docs/設計書.md](Docs/設計書.md)。仕様を変えるときは、先に設計書を更新する。

## リポジトリ構成

| パス | 内容 |
| --- | --- |
| `Docs/` | 設計書 |
| `Docs/wiki/` | GitHub Wiki（遊ぶ人向けの使い方）の原稿。Wiki は別のリポジトリ `AkShulkerPickup.wiki.git` で、ここを直したらそちらにコピーして push する（画像は `Docs/release/Screenshot/auto/` から `images/` へ） |
| `Source/AkShulkerPickup/` | Mod の Gradle プロジェクト（fabric-example-mod の雛形。`src/main` と `src/client` に分かれている） |
| `TODO.todo` | タスク管理（VSCode 拡張 Todo+ の形式） |

## 環境

- Minecraft 26.4.1 / Fabric Loader 0.20.1 以上 / Fabric API 0.170.1+26.4.1 以上 / Java 25 / Gradle 9.9.4 / Loom 1.20-SNAPSHOT（0.1.0 は 26.3。2026-12-09 に 26.4 へ、2026-12-30 に 26.4.1 へ移した。設計書 決定 #73・#76）
- Gradle は JDK 25 で動かす。JDK の場所はリポジトリではなく、ユーザーの `~/.gradle/gradle.properties` の `org.gradle.java.home` に書く（PC ごとに違うため。2026-12-17 に `gradle.properties` から移した）
- Loom は難読化なし版向け（プラグイン ID `net.fabricmc.fabric-loom`）。依存は `implementation` / `compileOnly` / `localRuntime` で書き、`modImplementation` などの `mod*` 系は使わない
- 識別子は `Identifier`（`ResourceLocation` ではない）
- Minecraft 26.x は難読化されていない。**名前は Mojang 公式名を使う**（Yarn の名前は使わない）。例：`ItemEntity`、`AbstractContainerMenu`、`DataComponents`、`InteractionResult`、`CreativeModeTab`
- 任意の連携：Mod Menu、YACL v3（`compileOnly` と `localRuntime`。jar に同梱しない）

## よく使うコマンド

`Source/AkShulkerPickup/` で実行する。

```text
build.bat                # ビルドとテスト（版は上げない。開発中の版 0.1.1-dev.3+26.4.1 の形が自動で付く。./gradlew build と同じ）
release.bat minor        # 公開用（patch / minor / major で版を上げ、CHANGES.md の「未リリース」を版と日付にし、-Prelease で jar と配布用の zip（build/distributions/AkShulkerPicker-<版>+26.4.1.zip：jar・LICENSE・src/dist/README.txt）、サムネイル、スクリーンショットを作る。遊ぶ人向けの説明を変えたら README.txt も直す。ユーザーに確認してから実行する）
./gradlew runClient      # クライアントを起動
./gradlew runServer      # 専用サーバーを起動
./gradlew runClientGameTest  # クライアント GameTest（画面の文字の確認。スクリーンショットは build/run/clientGameTest/screenshots）
python tools/gen_gui_textures.py  # GUI テクスチャを作り直す
shots.bat                # 投稿ページ用のスクリーンショット5枚（下の説明）
pwsh tools/thumbnail/genthumb.ps1  # 投稿ページのサムネイル（Docs/release/thumbnail.png、1280×720、版の番号入り。release.bat が作り直す。Windows PowerShell 5 では日本語が化ける）
```

`shots.bat` は、クラフターズコロニーの投稿ページ（下書きは `Docs/release/post-draft.md`）用のスクリーンショット5枚（一括破壊・設定画面・ツールチップ・壊し方の設定画面・クワの収穫、1920×1080）を `Docs/release/Screenshot/auto/` に撮る（`runClientGameTestShots`、テストの `PostScreenshots`。平らな世界に坑道と麦畑を作って撮る。ほかのクライアント GameTest はこの時は何もしない。版は上げない。ゲームの窓が数分開くので操作しない）。手本は AK Trade Expansion の `shots.bat`。

版の付け方は設計書 7.6（2026-12-04 に変えた。テンプレート `../_ModTemplate` と同じ）。版は `大.中.小+26.4.1`。`gradle.properties` の `version` は**最後に公開した版**で、変えるのは `release.bat` だけ（手で書きかえない）。小は直しだけ（`patch`）、中は機能を足した・変えた（`minor`）、大はワールドや設定の形が変わる（`major`）。開発中のビルドは自動で `<次の小の版>-dev.<コミット数>+26.4.1` になる。公開したら、コミットしてからタグ `v<版>`（例 `v0.2.0`）を付けて push する（ユーザーに確認してから）。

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
- 26.4 では入れ物の画面のスロットがウィジェット（`SlotWidget`）になった。スロットのツールチップは `updateSlotWidgets` と `SlotWidget.TooltipProvider` で出す。`super.init()` の後で `leftPos` / `topPos` を動かしたら `updateScreenPositions()` を呼ぶ。`Slot` は `Slot.Section` を渡して作る。画面や item model の条件は `BuiltInClientRegistries` に登録する（設計書 決定 #73）。
- クライアント GameTest は OpenGL で動かす（`build.gradle` の `--graphicsBackend OPENGL`。26.4 の Vulkan ではウィンドウの大きさを変えると落ちることがある）。
- GUI の配置を変えたら、`ShulkerPickerMenu` / `PickerContentsMenu` の定数と `tools/gen_gui_textures.py` の定数をそろえ、テクスチャを作り直す。画面の右上（他の Mod がボタンを置きやすい場所）にはボタンや表示を置かない（設計書 4.6）。
- 表示する文字列はすべて翻訳キーにし、`en_us.json` と `ja_jp.json` の両方に追加する。キーはバニラと同じ形 `<種類>.ak_shulker_picker.<名前>`（例：`message.ak_shulker_picker.registered`）。種類の一覧は設計書 7.5。

## 作業の進め方

- タスクは `TODO.todo` で管理する。終わったものは `✔` にし、`@done(YY-MM-DD HH:mm)` を付ける。
- **変更履歴**：0.1.0 より後に入れた、遊ぶ人に見える変更は `Docs/release/CHANGES.md` の「未リリース」に、遊ぶ人向けの言葉で書く（追加・変更・修正。設定を足したら設定名も書く。公開前の機能を直した時は、その機能の「追加」の説明を書き直す）。短い版 `Docs/release/CHANGES-short.md`（投稿ページの更新履歴用、1つの変更を1行）も合わせて直す。公開の時は `release.bat patch` / `minor` / `major` が、両方の「未リリース」の見出しをその版と日付に変え、新しい「未リリース」を上に作る。同時に投稿ページの下書き `Docs/release/post-draft.md` の「更新履歴」の先頭に、そのバージョンの `CHANGES-short.md` を1行にまとめて足し、機能を足した時は「できること」と zip の `src/dist/README.txt`、Wiki の原稿 `Docs/wiki/` も直す（手本は AK Trade Expansion の `docs/release/CHANGES.md`）
- 仕様で迷ったら設計書 11章「未決事項・確認事項」を見る。そこに無ければユーザーに確認する。

## TODO.todo の更新

2026-12-31 に決めた（AK Trade Expansion で、古い記録と新しい記録が食いちがったり、置き場所をまちがえたりしたため。全部の Mod で同じ。正本は `../_ModTemplate/template/CLAUDE.md`）。

- **確かめる項目の置き場所は「残っている確かめ方」で決める**（項目の名前や、もともとあった場所では決めない）。項目が多くなったら、次のまとまりに分ける（少ないうちは分けなくてよい）：
  - 記録で判定：ログと保存データの数値で決まる。「数値を見て判定できる」（もう決められる）と「データ不足で判定できない」に分ける。後ろの方には「足りないもの」（何の記録が、あとどれだけ要るか）を必ず書く
  - 画像で判定：画像だけで決まるもの。動き・重さ・音・数値のつり合いは入れない
  - 動かして判定：ゲームを動かして Claude が確かめる。感想待ち：ユーザーの好みで決まる。1人ではできない：2人か別のサーバーが要る
- 確かめ方が2つ以上残る項目は、項目を分ける。1つだけ残ったら、その場所へ移す
- 一部が済んだら、題名から済んだ部分を消して「→ 済み：」に短く書く。題名には残っていることだけを書く。タグ（`@画像`・`@感想` など）も済んだら外す
- 記録の行（→）は書き足さず、今の結論に**書きかえる**（前の数値や「まだ0回」を残さない）。判定した日か版を書く
- 「集計がまだ無い」「まだ使っていない」と書く前に、ログと今ある集計を確かめる
- ユーザーが決めたことは、日付と一緒に「決めたこと」と書き、同じ問いを残さない。問題を見つけて直すか決まっていない時は、次にすることとして書く
- 終わった項目は `✔` と `@done` を付けて、すぐ `Archive` の先頭へ移す。PR をマージしたら、項目の中の「マージした後に」やブランチ名も直す
- 更新したら、同じ機能の名前で `TODO.todo` を検索し、ほかの項目と食いちがっていないかを見る

## 作業の流れ（ブランチと PR）

2026-12-12 に決めた（AK Evolving Blueprints と同じ）。

| 場面 | すること |
| --- | --- |
| 小さな直し（文書・1か所の直し） | `main` に直接コミットしてよい（push はユーザーに確かめてから） |
| 機能の追加・大きな直し | 始める前に `main` からブランチ（例：`feature/bulk-break`・`fix/crash-on-join`）を作り、そこにコミットする（`main` には直接コミットしない）。できたら push して PR にし、GitHub Actions の `build.yml` が ✔ になってからマージする。PR の本文は日本語で、変えたことと確かめたこと（ビルド・テスト）を書く |
| Issue を直す | コミットか PR の本文に `Closes #<番号>` と書く（マージした時に Issue が閉じる） |

- Minecraft の版ごとのブランチ（2026-12-30）：`main` は 26.4.1。26.4 向けの直しは `mc-26.4`（26.4.1 に上げる直前の `main`）で行い、両方に要る直しは `main` でコミットしてから `git cherry-pick` で `mc-26.4` に写す（`main` を `mc-26.4` にマージしない）。`mc-26.4` でビルドすると `my_mods` の jar が 26.4 用に入れ替わる（`-PnoCopyMyMods` で止められる）
- 作業を始める時は今のブランチを確かめる（`git branch --show-current`）。続きの作業は、`TODO.todo` やブランチ名を見て、そのブランチで行う
- ブランチの push・PR を作ること・PR のマージ・ブランチの削除・Issue を閉じることは、ユーザーに言われた時だけ行う
- 公開（`release.bat`・タグ `v<版>`）は、PR をマージした後の `main` で行う
- Claude Code の `/ship`（コミット・push・PR 作り・CI の見張り）を使ってもよい。ユーザーが打った時だけ動く
