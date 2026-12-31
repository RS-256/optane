# Optane

Minecraft Java Edition 1.21.11 / 26.4.1 向けのクライアント専用描画最適化Modです。
現在は設定機能とテスト環境まで実装済みです。描画最適化はまだ入っていません。

## 設定

Fabric Loader 0.20.0以上と対応するFabric APIを使用します。
Mod MenuとYetAnotherConfigLib（YACL）を導入すると、Mod Menu → Optane → 設定 から有効・無効を切り替えられます。両方とも任意依存です。

既定は有効です。設定画面で変更を保存すると `config/optane.json` に反映されます。
画面を使わない場合は次の内容でファイルを作ると、次回起動時から無効になります。

```json
{
  "enabled": false
}
```

## 開発

JDK 25でGradle Wrapperを実行します。Windowsでは `./gradlew` を `.\gradlew.bat` に読み替えてください。

| コマンド | 用途 |
| --- | --- |
| `./gradlew buildAndCollect` | 両版のビルドと自動テスト。成果物は `build/libs/0.1.0/` |
| `./gradlew :1.21.11:runClient` | 1.21.11を `versions/1.21.11/run/` で起動 |
| `./gradlew :26.4.1:runClient` | 26.4.1を `versions/26.4.1/run/` で起動 |
| `./gradlew runClientCurrentVersion` | Stonecutterで選択した版を起動 |

開発時はMod MenuとYACLを標準で読み込みます。**実クライアントは必ず1版ずつ起動し、終了を確認してから次の版へ進みます。**

[開発方針と進捗](docs/README.md) · [クライアント検証とCodex Cloud](docs/testing.md) · [互換性](docs/compatibility.md) · [性能試験](docs/performance.md)

## GitHub Actions

[Build](https://github.com/RS-256/optane/actions/workflows/build.yml) はpushとPRで両版のjarを作り、JUnitを実行します。
機能完成時には [Client test](https://github.com/RS-256/optane/actions/workflows/client-test.yml) の **Run workflow** から両版の起動と設定保存を確認できます。
実行条件とログの見方は[検証手順](docs/testing.md#github-actions)を参照してください。
