# 地形の描画命令をどこまでまとめられるか

2027-01-01 ｜ [フレーム全体の試験計画](frame-time.md) ｜ [互換性](compatibility.md)

**初回調査の実績** ｜ [両版の送信件数、遮蔽判定とフレーム時間](results/2027-01-01-terrain.md)。Actionsのソフトウェア描画では距離12で既存の命令をそのまま連結できるか、実際に深度テストを通るかを調べた。以下の距離16・32での実機GPU時間とCPU時間の切り分けは未実施。

**最初に、Sodium適用後に残るCPUの送信負荷とGPUの地形描画時間を同じ経路で測る。** 32チャンクで遠くが見渡せる平地と、山や建物で視界が遮られる経路の両方を使う。実装難度を理由に候補を落とさず、画質と互換性を維持して短縮できるフレーム時間で選ぶ。

## Antimatterから参考にすること

[公式解説](https://antimatter.rip/wiki/how-it-works)と[設定一覧](https://antimatter.rip/wiki/switches)を参照。ここでまとめる単位は描画命令。複数の描画を一度のAPI呼び出しで送る方式と、描画引数をバッファに置いてGPUが読む方式を区別する。間接描画でもCPUが引数を用意する場合があり、可視判定をGPUで実行するかどうかは別の選択になる。

- `terrain.pageDraws` は共通バッファを使える描画をまとめる。`terrain.indirect` は間接描画に関する別設定。対応版や既定値が異なる。Vulkan対応世代では可視リストの再利用や転送効率も重視している。
- [公式配布](https://antimatter.rip/downloads)の対象は確認時点で26.4.1と1.21.1。1.21.11は掲載されていない。[公式の互換性説明](https://antimatter.rip/wiki/compatibility)ではSodium併用時にAntimatter側の地形描画を停止する。OptaneはSodiumとIrisを維持し、Antimatterを依存に加えない。
- [公開ベンチマーク](https://antimatter.rip/)は複数機能を含む製品の各条件でのベストラン。Sodiumに機能を1つ追加した効果の見積もりには使わない。シミュレーション、サーバー、画質を変える仕組みは対象外。

## 現状の描画経路

公開jarと開発用MC本体のクラスを `javap -p -c` で確認した。実機での経路選択と処理時間は未確認。

| 構成 | 既にまとめている処理 | 調べる残りの処理 |
| --- | --- | --- |
| 1.21.11、Sodium 0.8.12 | `DefaultChunkRenderer.render` が領域ごとのキャッシュを使い、`executeDrawBatch` から最終的に `nglMultiDrawElementsBaseVertex` を呼ぶ | 領域ごとのバッファとテッセレーションの準備、座標・チャンク情報の更新、バッチ再構築 |
| 26.4.1、[Sodium 0.9.4 Fabric](https://modrinth.com/mod/sodium/version/mc26.4-0.9.4-fabric)（移行候補） | `DrawBackend.chooseBackend` がOpenGLとVulkanを区別。Vulkanでは対応機能により `VK_MULTIDRAW` を優先し、別経路に `VK_INDIRECT` がある | `DefaultChunkRenderer.prepare` と `render` を分ける。領域ごとのバッファ設定、プッシュ定数、間接描画時の `VKIndirectDrawBatch.prepare` の命令コピー |
| 26.4.1、MC本体 | `LevelRenderer.extractSectionDrawGroups` と `ChunkSectionsToRender` にグループ化と間接描画の経路がある | Sodiumなしの対照でのみ評価。併用時に本体経路がそのまま残ると仮定しない |

[OpenGLの複数間接描画](https://raw.githubusercontent.com/KhronosGroup/OpenGL-Registry/main/extensions/ARB/ARB_multi_draw_indirect.txt)と[Vulkanの実装例](https://docs.vulkan.org/samples/latest/samples/performance/multi_draw_indirect/README.html)はメーカー共通の仕組み。[GeForce RTX 40シリーズのノートPC向け仕様](https://www.nvidia.com/en-us/geforce/laptops/compare/)はOpenGL 4.6とVulkanに対応する。試験時には実際に選択されたGPU、ドライバー、バックエンド、有効な機能と上限値を記録する。製品名で処理を決めない。

## 何を測って選ぶか

1. **変更しない基準走行。** シェーダー無効、同じリソースと視点で距離16と32を診断用に比較する。CPU側では可視リスト作成、命令作成・コピー、状態設定・送信、待ちを分ける。GPU側では不透明地形の時間を遅延取得し、結果待ちで描画を止めない。フレーム上限と同期の待ちを送信コストに含めない。
2. **統合できる量を先に計算。** 別走行で、パス別に描画APIの呼び出し数、内部の描画件数、空でない領域数、キャッシュ再構築、転送バイト数を記録する。描画順を保ち、パイプライン、頂点・インデックスバッファと型、テクスチャ、領域別の定数が一致する連続区間を数える。領域ごとに状態が変わる場合、呼び出しだけを連結できない。
3. **CPUが支配的なら**、同じ命令を繰り返し組み直す時間と、領域ごとの送信時間を比較する。前者なら不変部分と毎フレーム変わる部分を分ける。後者なら複数領域で共有するバッファと描画ごとの座標表を試作候補にする。既存のメッシュ形式やIrisのシェーダー契約を維持できない場合はその経路を見送る。毎フレームのメッシュ再コピー、キャッシュ無効化、VRAM増加、GPUとの同期も費用に含める。
4. **GPUが支配的なら**、[同じフレームの深度を使った遮蔽判定](frame-time.md)を先に評価する。処理する頂点・画素が同じままAPI呼び出しだけが減っても、GPU時間の短縮は保証できない。GPUで命令を絞る場合も、CPUへの同期読み戻しは避ける。
5. **比較は独立に行う。** 基準、命令の統合のみ、遮蔽判定のみ、両方の順に構成を分け、各機能のOFF/ONを交互に試す。両機能を同時に実装する必要はない。まず不透明地形の通常視点に絞る。透過順序、フェード、影用パス、リプレイ、設計図、再読込で差が出る経路は元の描画を維持する。機能なしの負担も含め、[フレーム全体の採用基準](performance.md#採用基準)で判断する。

地形の比率が小さければ、拠点で同じモデルを繰り返すアイテムやエンティティのCPU前処理と送信の負担を調べる。GitHub Actionsのソフトウェア描画は検証・回帰試験用とし、実GPUの改善率を推定しない。
