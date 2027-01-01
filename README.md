# Optane

**OptaneはAIを使って開発しています。** プロジェクトの方針と検証条件を人間が決め、Optane独自の実装・テスト・ドキュメントの作成にCodexなどの生成AIを使用しています。検証結果と未確認の範囲は[開発記録](docs/README.md)で公開しています。

Minecraft Java Edition 1.21.11 / 26.4.1 向けのクライアント専用描画最適化Modです。
最初の試験機能として、エンティティの足元の影を計算するときに同じチャンクを何度も取得する処理を減らします。影の表示範囲、濃さ、明るさの計算はMinecraftに任せます。

## 設定

Fabric Loader 0.20.0以上と対応するFabric APIを使用します。
Mod MenuとYetAnotherConfigLib（YACL）を導入すると、Mod Menu → Optane → 設定 から有効・無効を切り替えられます。両方とも任意依存です。

全体設定は既定でON、試験機能は既定でOFFです。「Optane を有効にする」と「足元の影でチャンクを再利用（試験的）」を両方ONにして保存してください。Minecraft側でエンティティの影が無効なら、この機能は実行されません。

設定画面を使わない場合は、起動前に `config/optane.json` を次の内容にすると有効になります。`enabled` を `false` にすれば、個別の設定を保持したまま全機能を停止できます。

```json
{
  "enabled": true,
  "shadowChunks": true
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
[Shadow benchmark](https://github.com/RS-256/optane/actions/workflows/benchmark.yml) で、影の抽出結果が一致することと、機能のON/OFFによるCPU時間の差を調べられます。[測定範囲と読み方](docs/performance.md#足元の影のベンチマーク)も参照してください。
