# 初期実機検証パッケージ v0.4.0（2026-12-01）
基準ソース 71d8cb2a7a46680659c40ceac6feb934bae48f2c、CI 46587953052 成功。APKはCI生成物を変更・再署名しない。
基準版 v0.4.0 code17 SHA256 cd8e3fc9f3637ee11dbd412c07ed1c0c7057a18ead26c78226655d1a726129ec
更新試験 v0.4.1 code18 SHA256 94ff84e255188db32c4f3d831cfe3b52d2b5e41ca7bad4868934d20776c1120f
両APKの署名証明書 SHA256 8899b66c9a25a39828ffd6253112cd2901bfa1f6904fa7c13aa71f106f0b4089。CI成果物15458615639 SHA256 64900af002a5ffd7e618111c9e4c7c6045d90db59e7b4a38d26bb741b1bd448a。ZIP CRCと各APKハッシュ照合済み。CI署名検証成功。
Lint 0 errors/45 warnings: SetTextI18n 40, UnspecifiedRegisterReceiverFlag 2, ApplySharedPref 1, ExpiredTargetSdkVersion 1, StaticFieldLeak 1。旧Androidの受信レシーバ、同期保存、Application Context保持等は実機検証対象。警告ゼロではない。
導入・ログ回収は tools/TT01-Bench.ps1。基準APKと同じフォルダーから実行。前版とのデバッグ署名不一致時は中止し、自動アンインストールしない。Windows実行未検証。
手順は INITIAL_BENCH_PACKAGE_V037.md の基本環境確認を維持し、実機診断のRF試験は BENCH_V040_RF.md を適用。ダミーロードを先に取り付け、無線機を送信禁止にした状態でCI-V/RX診断を先行。実送信試験時のみ送信禁止を解除し、免許範囲の周波数、FM、最低付近のRF POWER、USB MOD、VOX OFF、DTR/RTS SEND無効、TOT・物理停止手段を確認。IC-705 A4限定。出力設定値25/255以下の読み取りとUSB出力経路が成立してから約2秒のPTT/トーン試験。実W/変調は計器で確認。RX未確認は直ちに本体停止。更新・診断中に他の操作端末から送信しない。
自動記録は初回USB保存先指定後に継続、USBの最新完全ファイルまたはADB run-asによる内部ジャーナルを回収。GUI停止とプロセス停止は区別。遠隔WebRTC/PTT/双方向音声、LAN無線機実通信は未統合。実RF、USB出力、RX復帰、Windowsスクリプト、TT01実機、更新動作は未検証。main未統合。
