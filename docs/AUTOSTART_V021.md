# 常駐・電源投入自動起動 v0.2.1

完成時は初回設定、無線機接続確認、WebTRX登録を1回行い、次回から電源投入のみで受信待機へ移行する。設定画面の表示は不要。Android 8 API26のForeground ServiceとBOOT_COMPLETEDを採用し、通知で動作を明示する。既存OS・ホームは変更しない。

今回の実装は設定完了ボタンによる明示的な有効化、保存済み設定の検査、起動時の常駐監視、5秒周期のネットワーク/USB候補観測、停止と自動起動OFF、START_STICKYによるOSの再起動要求対応まで。無線機へのコマンド送信・音声・公式コア起動・WebTRX登録は行わない。強制停止後はAndroidの仕様により手動起動が必要になることがある。USB権限の再取得、HDMIなし稼働、電源復帰でTT01本体が起動するか、メーカー省電力処理、起動時間は実機未確認。

完成時は通信経路待機→機種識別→音声経路確認→登録済みトークンで接続→受信待機とする。切断・再接続時はPTTを復元しない。初回USB許可やGoogle承認が必要な場合は設定画面へ案内する。未登録状態で自動登録を実行しない。起動時に画面を強制前面表示しない。自動起動は設定完了時に明示的に有効化する。

参考: https://developer.android.com/about/versions/oreo/background
https://developer.android.com/develop/background-work/services

実機試験: 初回未設定で再起動→自動起動しない、設定完了→HOMEに戻っても監視継続、ADB reboot→通知・dumpsys activity services確認、HDMIなしでAC再投入、ネットワーク抜き差し、停止→再起動しても自動起動しない。すべて実機未検証。
