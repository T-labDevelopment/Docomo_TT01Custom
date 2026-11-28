# TT01 Pilot v0.2.1 APKビルド完了記録

2026-11-28 / 単一無線機用診断パイロット

ビルド元: c442937ee46b161c31908e47c6539bc7275893bf
CI run: https://github.com/T-labDevelopment/Docomo_TT01Custom/actions/runs/46150491906
Job 140995847916: completed / success
APK artifact 15265197056 (tt01-pilot-debug)

- ELFテスト5件、CI-V parser、PilotConfigテスト合格。
- assembleDebug / lintDebug 成功。Lint 0 errors, 19 warnings。ADB専用targetSdk警告を含む。
- apksigner verify 成功、APK Signature Scheme v2 true、v1/v3/v4 false。
- package jp.tlab.tt01, versionCode 5, versionName 0.2.1, minSdk26, targetSdk28, compileSdk35。
- APKサイズ 868439 bytes、SHA256 e8c485eecff3ee908477c9b6d10587cd7af56b787032f40fe71f0977426eb31c
- GitHub artifact ZIPサイズ 861394 bytes、SHA256 e864ba8d97c56c7e4c0b349e44dfb9c78d249168ab7ad3b59b086035a56e1f75
- ダウンロードしたZIPとAPKを検査。APK SHA256は同梱チェックサムと一致。ZIP CRC検査合格、classes.dexとManifest存在、lib/なし。公式コア未同梱。
- APKはデバッグ署名。CIランナー間で署名鍵が異なる可能性あり。既存APK更新時に署名不一致なら自動削除せず対応を判断する。

実機試験は未実施。LAN無線機プロトコル、WebTRX登録、双方向Audio、PTT、公式ARM32コアは未完成。自動起動は受信待機ではなく常駐監視までの実装。単一無線機の実証を優先し、複数台機能は保留。main統合なし。APKバイナリや鍵はGitにコミットせずCI成果物として管理する。成果物の保管期限は2026-12-05（GitHub設定による）。
