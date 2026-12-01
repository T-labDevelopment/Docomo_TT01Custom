# 初期実機検証パッケージ v0.3.7（2026-12-01）
基準ソース 618804b61449b6e4d2343b5d1b6b50734d590b63、CI 46155916098 成功。既存APKの再ビルド・再署名なし。基準APK versionCode 15、更新試験APK 16、同一デバッグ署名。CI成果物15267118707 SHA256 6bedafcc685c3a2e089a58750b5df868d79653a6a9e3660c029e7893092cfced。
基準APK SHA256 e564217f4242e3645bea44f668f9f0f108278f285be5944cec306f181bb9c1aa
更新APK SHA256 98c7638b361579e4655afa47c7e8b2ffa82c625501b603d6b5e16a8b02b2dabe
署名証明書SHA256 7380b45384c7836d911ea534a8bf3249ac280ae8526a9cd0e2528a9f1edb3bdb。
Lint 0 errors / 41 warnings（SetTextI18n 36、UnspecifiedRegisterReceiverFlag 2、ApplySharedPref 1、ExpiredTargetSdkVersion 1、StaticFieldLeak 1。最後はApplication Context保持、実機リーク未検証）。純Java・ELF等のCIテスト成功。実機未検証。

WindowsでADBをPATHに配置し、正規のデバッグ許可を取得済みTT01を選択。tools/TT01-Bench.ps1 を基準APKと同じフォルダに置き、-Mode InstallでSHA照合・明示確認後install -r、DashboardActivity起動。失敗時は既存アプリをアンインストールしない。-Mode Collect はデバッグAPKのrun-asで固定の内部journal-0..3.txtだけを回収、ZIPにする。GUI停止時もADBとOSが応答すれば使用可能。生ログcat・登録データ・設定ファイル・端末IDは収集しない。回収中ローテーションの欠落重複あり。Windows実行と実機回収は未検証。

検証順: 無線機切離し→インストール→GUI/内部自動記録→USB保存先初回指定→USB自動ログ/抜去再接続→ネットワーク選択→本人承認登録→管理hello→再起動・常駐→送信禁止/DTR RTS SEND無効でCI-V読取/RX診断→運用停止・RFなし確認→隔離LANまたはUSBで更新試験APK適用→登録設定保持。USB・LAN双方の更新完了検証には同一署名でさらに増加した版が必要。UI停止の自然発生時はUSB/ADBログ回収、意図的フリーズ注入ツールは未実装。全プロセス停止や電源断時の連続記録は不可。WebRTC・遠隔制御/TX/PTT・LAN無線機実通信は未統合。公式自動更新なし、main統合なし。LANアップロードは暗号化なしの隔離LAN専用。
