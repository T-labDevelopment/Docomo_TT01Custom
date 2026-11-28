# TT01接続方式パイロット v0.2.0

要求仕様 NETWORK_CONNECTION_MODES.md / USB_RADIO_REQUIREMENTS.md に基づく。既存AndroidとUSBドライバーの設定は変更しない。公式コア未同梱の評価アプリであり、実運用WebTRXサーバーではない。

- MODE 1: IPv4指定、同一サブネットのEthernet/Wi-Fi経路を選択。
- MODE 2: Ethernet直結経路とWi-Fi上位経路を別々に確認。サブネット重複を拒否し、直結側のデフォルトルートを警告。固定IPの書込みはAndroid標準設定で行う。
- MODE 3: 既存CP2102/Icom CDC ACM CI-V ID照会とUSB RX音声試験。TX/PTTは未実装。
- Android標準/ Ethernet / Wi-Fiの上位回線選択、SharedPreferences保存、IP・ルート・VALIDATED表示、個別NetworkにバインドしたUDPソケット（送信なし）とHTTPS HEAD疎通試験を追加。UDP connectは無線機応答ではない。HTTPSは公開サイト応答のみでWebTRX登録ではない。
- MODE 1の初期試験は同一サブネットに限定し、ルーティング経由の別サブネットは未対応。
- CIの既存録音権限エラー対策、動的レシーバーのAPI 33以降のフラグ、Android TVのマイク任意宣言とアイコンを追加。Lint全件の確認はCIで行い、失敗時もレポート保存する。
- 参照: https://developer.android.com/reference/android/net/Network , https://developer.android.com/reference/android/net/ConnectivityManager

## 初回実機試験
1. ADBで診断APKを導入しHDMI画面から接続設定を開く。
2. MODE 1: 同一LANで無線機IP指定、経路とHTTPSを確認。
3. MODE 2: Wi-Fi接続後Ethernet直結、例TT01 192.168.77.1/24、無線機192.168.77.2/24。重複しないこと、両インターフェースが残ること、HTTPSのWi-Fi経路を確認。
4. MODE 3: 無線機側で送信禁止、USB SEND/PTTのDTR/RTS割当解除を確認し、USB CI-V・RX音声の試験へ進む。
5. 再起動・ケーブル抜き差し・設定保存を確認。実機ログは公開しない。

未実装: LAN無線機のプロトコル接続、双方向音声、PTT、安全停止、公式ARM32 WebTRXコア、常駐サービス。実機動作未確認。CI完了後にAPK生成・署名・lint結果を記録する。
