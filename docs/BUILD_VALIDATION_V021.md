# v0.2.1 ビルド修正記録

2026-11-28 / 単一無線機パイロットを優先

CI run 46146016604 / commit 038b44b37a7be64d9d454ad622428e04478a2140:
SDK導入・ELFテスト・CI-Vパーサー・ネットワーク設定テスト・Javaコンパイル・assembleDebug成功。lintDebug失敗（2 errors / 18 warnings）。取得したlint-results-debug.txtで2件の原因を確認した。

- WrongConstant: GET_DEVICES_ALL を GET_DEVICES_INPUTS | GET_DEVICES_OUTPUTS へ変更。機能の変更なし。
- ExpiredTargetSdkVersion: ADB直接導入のAndroid 8専用試作でありGoogle Play非配布。targetSdk 28を維持し、この項目だけwarningに変更。他のlintエラーは引き続きビルド失敗とする。Play配布する場合は別途対象SDKと権限を再評価する。
- 成果物のSHA256ファイルにAPKの相対ファイル名を記録する。LintレポートをCIログにも出力する。

残存警告（修正前）は日本語直書き、SharedPreferences同期書込み、旧APIの受信登録、ChromeOS ABI非対応等。実機確認を優先するが、警告は記録し安全性を保証しない。
今回の変更でUSB・ネットワーク・常駐サービスの仕様は変更しない。公式ARM32コア、LAN無線機制御、双方向音声、PTT、実機動作は未完成。main未統合。

## 実機導入（CI成功後）
GitHub Actionsの成功したtt01-pilot-debug成果物を展開し、PowerShellで Get-FileHash .\app-debug.apk -Algorithm SHA256 の結果を同梱sha256と比較。無線機を外した状態で adb devices を確認し、対象端末に adb -s SERIAL install -r .\app-debug.apk を実行。既存署名が異なる場合は自動アンインストールせず原因を確認する。adb -s SERIAL shell am start -n jp.tlab.tt01/.MainActivity で初回起動。
