# クライアントの検証環境

[開発方針](README.md) ｜ [互換性](compatibility.md)

## 全AI共通の手順

- Javaコードは本体・テストともに `net.rs256.optane.client` 以下に置く。共通サーバー用の初期化は作らない。`runServer` は試験対象外。
- 通常の `runClient` はLoom標準の `versions/<MC版>/run/` を使う。ルートの `run/` は共有しない。普段遊んでいるインスタンス、セーブ、アカウント情報は持ち込まない。
- **同時起動は1クライアントまで。** 同じGradle実行内は共有サービスで直列化する。他のAI・IDE・別のGradle実行からの起動は制御できないので、既に検証中なら終了を待つ。バージョンを省略した `runClient` や `runClientSmoke` は使わない。ビルドと単体テストだけなら両版まとめて実行できる。
- 開発時はMod MenuとYACLを入れる。Mod Menuは画面の入口であり、抜き試験は不要。設定周りを変えた場合だけ、Mod Menuを残してYACLなしでも追加検証する。
- 設定変更は `OptaneClient.isEnabled()` から参照する。描画処理ではディスクを読まない。機能別の設定は該当機能を実装した時に追加する。YACL参照は設定画面専用クラスに隔離する。
- 設定ファイルがない場合は有効。形式不正ならログに警告し、入力を自動上書きせず無効で開始する。明示的に保存すれば修復できる。保存に失敗した変更は現在のセッションだけに反映される。

## GitHub Actions

通常のリモート検証はGitHub Actionsを使う。いずれもUbuntu 24.04、Temurin 25、リポジトリのGradle Wrapperで実行する。必要な権限はリポジトリの読み取りのみ。専用サーバーを起動しない。

| ワークフロー | 実行条件 | 内容・成果物 |
| --- | --- | --- |
| [Build](../.github/workflows/build.yml) | push、PR、手動 | `buildAndCollect` で両版のJUnitとjar検査を実行。`optane-jars` にバイナリ・ソースjarを14日、`junit-reports` にテストレポートを7日保存 |
| [Client test](../.github/workflows/client-test.yml) | 手動、またはmainで設定実装・YACL試験・このワークフローを更新したとき（自動実行ではYACL抜きも確認） | XvfbとMesaを使い、Minecraft 1.21.11、26.4.1の順に起動。各試行のコンソール出力とクラッシュレポートを `client-logs` に7日保存 |
| [Shadow benchmark](../.github/workflows/benchmark.yml) | 手動、または`main`・`feature/**` で対象のMixinや測定コードを更新したとき | [足元の影のベンチマーク](performance.md#足元の影のベンチマーク)。Client testと同じ同時実行グループを使う。計測CSV、環境、ログを `shadow-benchmark` に14日保存 |
| [Sodium terrain](../.github/workflows/terrain.yml) | 手動、または `main`・`feature/sodium-terrain`・`feature/sodium-batching`・`feature/render-profiler` の地形実装・試験・集計の更新 | `-Pterrain` でSodiumを追加。両版のOpenGLで描画命令の統合（`batching`）、遮蔽判定（`occlusion`）、プロファイル（`profile`）を検証し、フレーム間隔と比較結果を `terrain-results` に14日保存。起動試験と同じ実行枠を使う |

1. 機能完成時に [Client test](https://github.com/RS-256/optane/actions/workflows/client-test.yml) → **Run workflow** から対象ブランチを選ぶ。設定変更時だけ `without_yacl` をオンにする。通常の2版の後に、Mod Menuを残してYACLなしでも両版を試す。
2. クライアントは1ジョブ内で順番に実行する。複数の実行要求は共通の同時実行グループで重複起動を防ぐ。先に失敗した場合、後続の版は未検証として修正後に再実行する。
3. ロード完了後、テスト用ModがMod Menuの登録先からYACL画面を開き、値を反転して保存し、メモリとJSONの一致を確認して終了する。YACLなしでは画面が提供されないことを確認する。Gradleの正常終了と該当する成功ログの両方を要求し、成功した組をSummaryに追記する。
4. 失敗時はログの該当版と最初の例外を確認する。起動試験にはワールド入退場、全Mod構成、描画の目視比較、性能測定を含めない。ソフトウェア描画の実行時間を実GPUの性能評価に使わない。

## 開発中と機能完成時の分担

1. **開発中** はローカルで差分を確認し、必要なビルドと単体テストだけを行う。負荷を抑える例は `./gradlew :1.21.11:test --max-workers=1 --no-parallel`。依存が揃っていれば `--offline` を付けられる。ローカルでのゲーム起動やベンチマークを毎回の必須手順にはしない。
2. **機能完成時** は実装・切替スイッチ・再現用入力・検証コードをひとまとまりにする。起動確認は可能なら隔離環境で済ませる。初めてリモートで起動する場合は同じタスクの先頭で確認し、失敗時は性能測定に進まない。
3. **リモートでの比較** は検証対象を共有する時点で一度だけ同期する。GitHubの `RS-256/optane` で参照可能なコミットを指定し、Cloudで `git rev-parse HEAD` と作業ツリーを確認する。比較中は同じチェックアウトから作った同一jarで機能を切り替える。各試行でのpush・fetchや別VMの作り直しは不要。試験用に共有されていない変更を自動でpushしない。
4. **結果の記録** は[性能試験](performance.md)に従う。リモートでGPUが不足した場合はCPU側の結果と実機で未確認の項目を分ける。ローカルでの高負荷試験へ自動的に切り替えない。

## 再現手順

JDK 25とGradle Wrapperを使う。Windowsでは `./gradlew` を `.\gradlew.bat` に読み替える。

```sh
./gradlew buildAndCollect
```

版ごとのJUnitで設定の初期値、保存・再読込、不正入力、成果物のクライアント宣言・任意依存・クラス配置などを確認する。実クライアントはこのコマンドでは起動しない。

次のコマンドは**上から1行ずつ**、前のプロセスが終了してから実行する。失敗時にはログを先に確認する。

```sh
./gradlew :1.21.11:runClientSmoke --no-parallel
./gradlew :26.4.1:runClientSmoke --no-parallel
```

テスト専用Modがロード完了を待ち、Mod Menuの登録先から画面を開き、スイッチを反転して保存し、メモリとディスクの値を照合して終了する。テスト環境は `versions/<MC版>/build/clientSmoke/` で、通常の開発環境の設定には触れない。終了コード0とログの `Optane client smoke passed (YACL=true)` を両方確認する。設定画面の見た目やワールド内の描画は別途確認する。

設定変更時だけ、以下も1版ずつ実行する。YACLなしで初期化でき、設定画面が提供されず、ログが `YACL=false` になることを確認する。

```sh
./gradlew :1.21.11:runClientSmoke --no-parallel -PwithoutYacl
./gradlew :26.4.1:runClientSmoke --no-parallel -PwithoutYacl
```

## Codex Cloudでの分離案

[OpenAI公式のCloud environmentsガイド](https://learn.chatgpt.com/docs/environments/cloud-environments)によると、クラウドタスクはそれぞれ独立した作業領域を持つ。デスクトップの新規タスクで Work in → Cloud を選び、Default environment またはOptane用に作成した環境を使う。ローカルだけのコミットはGitHubから取得できないので、検証対象のコミットがCloudの作業領域にあることを最初に確認する。

1. リポジトリ、作業ツリー、`git rev-parse HEAD`、`java -version` を確認。JDK 25とGradle・Fabric・Mojang・Modrinth等の依存取得先へのアクセスが必要。依存を取得して上のビルドを行う。個人のMinecraftログイン情報やセーブを転送する必要はない。
2. Linux環境で画面とGPUを調べる。以下は診断例。コマンドが未導入ならデバイスの有無は未判定とする。

   ```sh
   printf 'DISPLAY=%s WAYLAND_DISPLAY=%s\n' "$DISPLAY" "$WAYLAND_DISPLAY"
   glxinfo -B
   vulkaninfo --summary
   ```
3. 画面やGPUにアクセスできる場合は上の実クライアント試験を順番に行う。物理GPUがないLinux環境ではXvfbとMesaでのソフトウェア描画も候補。例として `xvfb-run -a ./gradlew :1.21.11:runClientSmoke --no-parallel` を試し、ログで実際に選択されたレンダラーと起動成否を確認する。26.4.1は使用バックエンドを別途記録する。
4. 画面が利用できなければ、ビルド、単体テスト、GPUを必要としない固定入力のCPU比較までを実施できる。ソフトウェア描画での実クライアント試験は起動・設定・表示の確認に使う。FPSやIris・Voxyの実用性能は、対象機能を満たすGPU・ドライバーが使える検証機で別に測定する。

初回調査では実行可能なDefault environmentを確認した。このWindowsセッションからクラウドのGPU、画面、実ゲーム起動は検証していない。公式ガイドも全タスクでのDesktop viewerやGPU提供を保証していない。ローカルでの版別フォルダ分離はOSやGPUまで分離する仮想環境とは異なる。

## 地形の試験

Actionsのpush時は統合の試験を行う。`feature/render-profiler` ブランチではプロファイル試験を実行する。手動実行時は `feature` から `batching`、`occlusion`、`profile` を選択する。統合の試験では `-Doptane.batchTrial=true -Doptane.timeTerrain=true` を試験プロセスに渡す。遮蔽判定と足元の影の再利用は停止する。[試験内容と対象条件](terrain-batching.md)を参照。

通常の開発起動ではSodiumは任意。調査用には `./gradlew :1.21.11:runClientTerrain -Pterrain --no-parallel` を使い、終了後に26.4.1も同様に実行する。新しいワールドを毎回作成する。既定では調査のみ。時間の比較にはActionsと同じく試験プロセスに `-Doptane.timeTerrain=true` を指定する。新しいワールドの生成負荷があるため、ローカルの常用クライアントでの計測は避ける。通常起動や配布jarには検証用の同期読み取りを含めない。

26.4.1のActionsでは通常起動時にVulkanが選ばれたため、地形試験だけ起動引数でOpenGLを選択し、実際に選ばれたバックエンドを確認する。仮想画面でGLXの初期化に失敗するため、MesaのEGLを導入し、[SDLのEGL指定](https://wiki.libsdl.org/SDL3/SDL_HINT_VIDEO_FORCE_EGL)を使う。

### プロファイル試験

[Sodium terrain](../.github/workflows/terrain.yml) の `shader` は、一時的なテスト環境にIris 1.10.7（1.21.11）と1.12.5（26.4.1）を順に導入し、[自作の最小パック](../.github/scripts/iris-trial.sh)を有効にする。テスト用jarのSHA-512を照合し、通常ビルドにIrisは含めない。通常の記録キーと同じ処理で出力し、パック名、各工程のCPU時間、主要なGPU時刻差、既存の地形最適化の対象外であることを検査する。ソフトウェア描画環境で計測経路を検証する。実機と撮影用パックでの速度や表示の検証は別に行う。

[Sodium terrain](../.github/workflows/terrain.yml) の `profile` は同じテスト用クライアントに `-Doptane.profileTrial=true` を渡す。版ごとに通常記録、固定入力での影の抽出、3機能の自動比較を順に実行する。影の試験は測定対象ワールドのプレイヤーの周囲に描画状態だけを用意し、エンティティやブロックを追加しない。

`terrain-results` にフレーム別CSV、集計テキスト、各組の統計、ログを保存する。計測器の仕様は[実機用手順](render-profiler.md)を参照。テストはGPU時刻の取得率、試行数、OFF時の処理停止、統合・遮蔽の実行、試験終了後の有効設定の復元を確認する。性能差そのものは成功条件にはしない。
