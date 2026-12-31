# クライアントの検証環境

[開発方針](README.md) ｜ [互換性](compatibility.md)

## 全AI共通の手順

- Javaコードは本体・テストともに `io.github.rs256.optane.client` 以下に置く。共通サーバー用の初期化は作らない。`runServer` は試験対象外。
- 通常の `runClient` はLoom標準の `versions/<MC版>/run/` を使う。ルートの `run/` は共有しない。普段遊んでいるインスタンス、セーブ、アカウント情報は持ち込まない。
- **同時起動は1クライアントまで。** 同じGradle実行内は共有サービスで直列化する。他のAI・IDE・別のGradle実行からの起動は制御できないので、既に検証中なら終了を待つ。バージョンを省略した `runClient` や `runClientSmoke` は使わない。ビルドと単体テストだけなら両版まとめて実行できる。
- 開発時はMod MenuとYACLを入れる。Mod Menuは画面の入口であり、抜き試験は不要。設定周りを変えた場合だけ、Mod Menuを残してYACLなしでも追加検証する。
- 設定変更は `OptaneClient.isEnabled()` から参照する。描画処理ではディスクを読まない。機能別の設定は該当機能を実装した時に追加する。YACL参照は設定画面専用クラスに隔離する。
- 設定ファイルがない場合は有効。形式不正ならログに警告し、入力を自動上書きせず無効で開始する。明示的に保存すれば修復できる。保存に失敗した変更は現在のセッションだけに反映される。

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
4. ソフトウェア描画での合格は起動・設定の確認に限定する。FPSやIris・Voxyの実用性能は、対象機能を満たすGPU・ドライバーが使える検証機で別に測定する。

初回調査では実行可能なDefault environmentを確認した。このWindowsセッションからクラウドのGPU、画面、実ゲーム起動は検証していない。公式ガイドも全タスクでのDesktop viewerやGPU提供を保証していない。ローカルでの版別フォルダ分離はOSやGPUまで分離する仮想環境とは異なる。
