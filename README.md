# Optane

**OptaneはAIを使って開発しています。** プロジェクトの方針と検証条件を人間が決め、Optane独自の実装・テスト・ドキュメントの作成にCodexなどの生成AIを使用しています。検証結果と未確認の範囲は[開発記録](docs/README.md)で公開しています。

Minecraft Java Edition 1.21.11 / 26.4.1 向けのクライアント専用描画最適化Modです。
エンティティの足元の影と、Sodiumの不透明地形描画を対象に、3つの試験機能を提供します。

## 設定

Fabric Loader 0.20.0以上と対応するFabric APIを使用します。
Mod MenuとYetAnotherConfigLib（YACL）を導入すると、Mod Menu → Optane → 設定 から有効・無効を切り替えられます。両方とも任意依存です。

全体設定は既定でON、個別機能は既定でOFFです。試す機能だけをONにして保存してください。

- **足元の影でチャンクを再利用** — 1体の影を準備する間だけ重複した参照を減らします。Minecraft側で影が無効なら動作しません。
- **地形の遮蔽判定** — 手前に完全に隠れる不透明地形の描画をGPU側で省く実験です。1.21.11はSodium 0.8.12、26.4.1はSodium 0.9.4のOpenGL経路が対象です。Vulkan、Irisのシェーダー使用時、対象外のSodiumでは通常の描画を維持します。ソフトウェア描画の試験で安定した高速化は確認できていないため、通常プレイではOFFを推奨します。[測定結果と制限](docs/results/2027-01-01-terrain.md)を確認してください。
- **地形の描画命令を統合** — 1.21.11は領域内の描画範囲、26.4.1は同じ頂点バッファを使う複数領域の送信をまとめます。上記のSodiumとOpenGLが対象です。26.4.1では `GL_ARB_shader_draw_parameters` も必要です。遮蔽判定もONの場合は遮蔽判定を優先します。[試験結果](docs/results/2027-01-01-batching.md)では安定した高速化は確認できていません。通常はOFFを推奨します。

設定画面を使わない場合は、起動前に `config/optane.json` を編集します。次の例では足元の影の機能だけが有効になります。`enabled` を `false` にすれば、個別の設定を保持したまま全機能を停止できます。

```json
{
  "enabled": true,
  "shadowChunks": true,
  "terrainOcclusion": false,
  "terrainBatching": false
}
```

## デバッグプロファイラー

配布用jarで利用できます。**設定 → 操作設定 → キー割り当て → Optane デバッグ** で「描画プロファイルの記録開始・停止」と「3機能の自動比較・中止」にキーを割り当てます。初期状態は未割り当てです。

- 普段のプレイを記録するときは「記録」を押し、もう一度押して保存します。
- **Irisでシェーダーを有効にして「記録」** すると、パック名、影マップ、地形、深度コピー、合成などのCPU・GPU時間と、20 msを超えたフレームの割合を自動で記録します。パックごとに別の記録を作ります。[撮影時の計測手順](docs/render-profiler.md#撮影時のシェーダー計測)
- 比較するときはOptane全体を有効にし、周辺が読み込まれた場所で「自動比較」を押します。視点を固定して1,408フレーム待ちます。保存済みの設定は変更しません。
- ゲームフォルダーの `debug/optane/` に集計（.txt）とフレーム別の記録（.csv）を保存します。対象のSodiumとOpenGLで、不透明地形の命令準備・API発行・GPU時刻差を計測します。[使い方と数値の読み方](docs/render-profiler.md)を参照してください。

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
[Sodium terrain](https://github.com/RS-256/optane/actions/workflows/terrain.yml) はSodium導入時の描画を調査し、描画命令の統合、遮蔽判定、3機能のプロファイル、Irisのシェーダー計測を選んで検証できます。
