# TT01専用APKのLint対象範囲

ユーザー了承に基づき、既存の armeabi-v7a 指定を維持し、対象外の ChromeOS ABI サポート検査だけを disable する。x86/x86_64は追加しない。既存のtargetSdk 28、v0.2.1、アプリソース、依存ライブラリは変更しない。

基準ビルド c442937ee46b161c31908e47c6539bc7275893bf は成功、Lint 0 errors / 19 warnings。今回の変更後は0 errors / 18 warningsを期待するが、CIで確認するまでは未検証。既存のビルド成功APKは維持する。公式コアとTT01実機動作は未検証。mainへ統合しない。
