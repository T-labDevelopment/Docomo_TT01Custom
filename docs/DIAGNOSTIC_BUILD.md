# 診断APKのビルドと実機評価

対象：Android 8.0（API 26）/ ARM32。現段階のAPKは診断専用で、WebTRXサーバーコアを同梱しない。CI-Vコマンド送信、PTT、音声送受信は実装していない。APK自体はJavaのみでネイティブライブラリを必要としない。

## ビルド
JDK 17、Gradle 8.9、AGP 8.7.3、Android SDK platform 35、build-tools 35.0.0。
GitHub Actions の TT01 diagnostic APK で、作業ブランチのソースから単体テスト・debug APK生成・lint・署名検査を行う。成功時のみ成果物 tt01-diagnostic-debug を保存する。ローカルの場合は Android SDK を導入し、android ディレクトリで gradle --no-daemon :app:assembleDebug :app:lintDebug を実行する。

## 初回インストール（Windows）
1. 隔離したLANでTT01の初期設定とADB認証を完了し、adb devices で確認する。無線機を外す。
2. 成果物を展開し、Get-FileHash -Algorithm SHA256 .\app-debug.apk で照合する。
3. adb -s SERIAL install -r .\app-debug.apk（SERIALはadb devicesの対象端末）。署名不一致時に既存アプリを自動削除しない。
4. adb -s SERIAL shell am start -n jp.tlab.tt01/.MainActivity で起動。汎用ホームへの変更は不要。
5. HDMI画面でABI、Android、USB、AudioPolicy、ネットワークを確認。公式コアは未同梱のため起動試験は行えない。
6. 無線機をUSB接続する前に送信しない状態を確保する。接続後「再調査」「USB許可」で列挙と権限を確認する。音声経路の列挙は音声入出力成功を意味しない。
7. Collect-TT01.ps1 -Stage baseline と -Stage radio のログをローカル保管し比較する。実機固有情報は公開しない。
8. 不要時は adb -s SERIAL shell am force-stop jp.tlab.tt01 で停止。削除は adb -s SERIAL uninstall jp.tlab.tt01（アプリ内データも削除）。

## 完了条件
CIのビルド成功、APK署名とハッシュ確認、TT01へのインストール・起動、USB列挙・権限取得、音声経路の実機観測。CIの成功と実機の成功は別々に記録する。
メーカーOS、既定HOME、ブートローダーには変更を加えない。公式配布物・トークン・非公開資料はコミットしない。
