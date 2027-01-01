# 描画プロファイラー

2027-01-01 ｜ [性能の採用基準](performance.md#採用基準)

## 測定の方針

- 描画スレッドの経過時間を、影の抽出、Sodiumの命令構築、Optane固有の準備、描画・転送APIの発行、残りに分ける。送信にはドライバー側の処理や待ちも含む。物理バスの転送時間は計測できない。
- OpenGLの [ARB_timer_query](https://raw.githubusercontent.com/KhronosGroup/OpenGL-Registry/main/extensions/ARB/ARB_timer_query.txt) でワールドと不透明地形にタイムスタンプを挿入する。結果を後続フレームで取得し、未取得は欠測とする。CPUとGPUは並行するため足し合わせない。GPU時刻の差には命令の供給待ちが混ざる。影は共通バッファに入るため単独のGPU実行時間を主張しない。
- 実機とActionsで同じクライアント専用の記録処理を使う。保存済み設定を変更せず、OFF同士と3機能のOFF/ONを比較する。計測時だけタイマーを有効にし、出力は計測後にまとめる。常用環境でのGPU計測は利用者が行う。
- FPSへの効果を判断する際は計測器自体の負荷とA/Aの揺れを考慮し、[前回の計測結果](results/2027-01-01-batching.md)と照合する。
