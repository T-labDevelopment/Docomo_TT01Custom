# v0.1.0 公開用初期開発スナップショット

既存Android 8 / ARM32を維持する。診断アプリはUSB列挙・許可・音声経路確認・ネットワーク表示・別途提供される適合コアの起動試験用。WebTRX通信やUSB CI-V、双方向音声、PTT制御の実装・検証は未完了。常用しない。

## 開発環境
JDK 17 / Gradle 8.9 / AGP 8.7.3 / compileSdk 35 / minSdk 26 / targetSdk 28（内部試験）。
Gradle wrapper未同梱。androidディレクトリで gradle :app:assembleDebug を実行する。APKビルド・実機動作は未確認。

## 実機診断
Windows PowerShellで adb devices を確認し、無線機未接続で Collect-TT01.ps1 -Stage baseline を実行。次いでUSB接続・送信しない状態で -Stage radio を実行する。ログは公開しない。
コア起動試験ではUSBおよびLANの無線機をすべて切り離す。コアは未同梱。停止操作はPTT解除を保証しない。

## 管理方針
公開許諾未確認の配布物、非公開参照資料由来の解析・ビルド情報は登録しない。認証情報・設定ファイル・実機ログは除外。公式コアの移植は使用許諾とソースの入手後に行う。既存の非公開参照プロジェクトは改変しない。
公開用初期スナップショットであり、元のローカルGit履歴の完全な移行ではない。

## 検証
python3 -m unittest discover -s tests -v でELF判定の単体テストを実行可能。実際のAndroid ELF実行やUSB通信を保証しない。
