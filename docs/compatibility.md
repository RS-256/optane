# 互換性の検証

[開発方針](README.md) ｜ [基準Mod一覧](mods-1.21.11.csv) ｜ [計測手順](performance.md)

## 構成を固定する

提供された一覧からMarkdownエスケープを外し、表示名、状態、版、ファイル名、URLを元の順序でCSVに保存した。104件のうち `.jar` の98件を有効と推定し、`.jar.disabled` の6件を無効として扱う。実際にロードされたMod IDや内包ライブラリの数とは区別する。初期調査時、リポジトリの `run/mods` に実物はなかった。

- **1.21.11** はCSVの有効98件を全構成とする。ファイル名から版を補正しない。例えばCompact Chatのファイル名には1.21.1が入っている。URLのない有効項目はJukebox、viewable、virtualResolution。別の同名Modで代用しない。
- **26.4.1** も同じ98件の機能・設定を目標とする。各プロジェクトの対応版を照合し、別の構成表に元の行、対応Mod ID、版、ファイル名、入手元、依存、検証状態を記録する。1.21.11用jarの流用、依存条件の強制解除、代替Modへの自動置換はしない。不足があれば該当行と全構成を保留にする。
- **無効6件** は CompatibleIrisSkyOverride、Flashback Export Extras、SchematicPreview、Screenshot to Clipboard、Syncmatica Revolution、XaeroZoomout。普段の構成ではこの状態を維持する。有効化試験は各々を別構成で記録する。別の有効なScreenshotToClipboardやSyncmaticaと混同しない。
- 試験前にLoader、実ロード一覧、jarのSHA-256、設定、リソースパックの順序、シェーダーパックとプリセット、描画バックエンドを記録する。添付からはこれらすべてを確定できない。テンプレートのLoader下限0.20.0も実環境と照合する。

### 26.4.1 の先行調査

2026-12-31 に配布ページで確認した候補。下表は全件調査前の抜粋で、起動や相互互換の確認は未実施。

| プロジェクト | 1.21.11の指定 | Fabric 移行候補・確認事項 |
| --- | --- | --- |
| Sodium | 0.8.12 | [0.9.4](https://modrinth.com/mod/sodium/version/mc26.4-0.9.4-fabric) の対象表記は26.4.x |
| Iris | 1.10.7 | [1.12.5](https://modrinth.com/mod/iris/changelog?l=fabric) に26.4.1対応の記載あり。Sodiumとの依存条件を照合 |
| Sodium Extra | 0.9.1 | [0.9.10](https://modrinth.com/project/PtjYWJkn/version/tYzJ2H4y) の26.4.1版あり |
| BBE | 1.3.4 | [1.5.2+mc26.4](https://modrinth.com/mod/better-block-entities/versions) の対象表記は26.4.x |
| Voxy | 0.2.16-beta | [公開版一覧](https://modrinth.com/mod/voxy/versions)で26.4.1向けを確認できず。全構成試験は保留 |

## 重点確認箇所

以下は試験の優先順位を決めるための仮説。併用不可という判定ではない。対象版の変換後クラスと実際の設定を確認する。

| 領域と併用Mod | 変更を避ける箇所と確認する表示 |
| --- | --- |
| [Sodium](https://github.com/CaffeineMC/sodium)、Sodium Extra、Reese's Sodium Options、Sodium Shadowy Path Blocks、Continuity、Better Biome Blend / ReBlend | 地形メッシュ、面の選択、色計算を置換しない。チャンク境界、接続テクスチャ、水・葉・道の色、設定変更後を比較 |
| [Iris](https://github.com/IrisShaders/Iris)、Euphoria Patcher、[GPUBooster](https://modrinth.com/mod/5CTSrY8X)、[BadOptimizations](https://modrinth.com/mod/g96Z4WVZ) | 影用の別視点を区別。GPU状態、深度、ライトマップ更新を変更しない。昼夜、光源変化、半透明、水中、シェーダー切替・再読込を確認 |
| [BBE](https://modrinth.com/mod/ONZm0H7Y)、[EntityCulling](https://github.com/tr7zw/EntityCulling)、[ImmediatelyFast](https://modrinth.com/mod/5ZwdcRci) | 静的・動的描画の切替、遮蔽判定、バッファの一括送信を重複実装しない。チェスト開閉、壁越しからの出現、額縁、地図、文字を比較 |
| [Voxy](https://modrinth.com/mod/fxxUqruK)、Bobby | 遠景と通常距離の境界を往復。再接続時の欠落・二重表示を確認。シェーダーとの組合せはOptaneなしでも検証 |
| Axiom、Litematica、MaLiLib、MiniHUD、Tweakeroo、TweakerMore、WorldEditCUI、Xaero系 | 投影、半透明の選択範囲、チャンク線、ミニマップ、フリーカメラの座標と重なり順を確認 |
| Flashback、Flashback Extras、FlashbackTurbo、Fabrishot、Zoomify、viewable、virtualResolution | 再生、シーク、別視点、ズーム、解像度変更、静止画と動画出力を比較。出力とメイン画面の処理結果を共有しない |
| 残りの全有効Modを含む構成 | スキン・マント、HUD、チャット、インベントリ、言語変更、ディメンション移動、再接続を確認。Carpet系やLithium等も共存試験に残し、処理には触れない |

## 実行順と合否

各版・各構成で、同じ設定の **Optaneなし → 全機能無効 → 対象機能のみ有効 → 採用機能すべて有効** を比較する。依存Modは常に必要な組合せで揃える。

1. Fabric Loader、Fabric API、Mod Menu、YACLを開発時の基本構成にする。初回起動、ワールドへの入退場、リソース再読込、終了。設定に触れたときだけYACLなしも試す。Mod Menuは常に残す。[版別・逐次実行の手順](testing.md)を参照。
2. Sodiumを追加。続いてIris導入・シェーダー無効、その後シェーダー有効。実環境で使用するパックとプリセットを記録。
3. 他の最適化、遠景、建築支援、撮影の各グループを順に追加して切り分ける。
4. 省略なしの全構成で手順2のシェーダー切替を再試験。統合サーバーでのプレイと既存マルチサーバーへの通常接続の両方を確認。サーバーへのOptane導入は不要とする。

26.4.1 の本体jarには RenderPearl の OpenGL と Vulkan 両バックエンドがある。利用できる組合せを別々に記録し、未試験のバックエンドへ結果を広げない。診断時にはログも確認し、画面上でGLエラーが見えないだけで合格にしない。

[地形の試作](results/2027-01-01-terrain.md)で検証したのは両版ともSodiumのOpenGL経路のみ。判定用の箱は色と深度を書き込まず、変更したGL状態を元に戻す。Sodiumのメッシュとシェーダーは変更しない。Irisでシェーダー使用中、影用パス、Irisの状態が取得できない場合やVulkanでは判定を行わない。これらの経路と全Mod併用時の実機試験は保留。

| 判定 | 条件 |
| --- | --- |
| 合格 | 対象機能の適用を確認。新規クラッシュ、Mixin失敗、描画エラー、表示差分、他Modの機能低下がない |
| 退避動作 | 危険な経路だけOptaneが停止し、元の表示と他Modの動作を維持。停止理由と失われた最適化を記録 |
| 不合格 | Optane追加で問題が再現。対象機能を無効にして再試験し、最小再現構成を残す |
| 保留 | 未試験、対応版不足、またはOptaneなしでも問題が発生。原因と再試験条件を記録 |

試験結果には構成・版・シーン・機能ごとの判定を残す。全機能停止、最小構成のみの成功、未移行Modを除いた成功は完全互換の根拠にしない。
