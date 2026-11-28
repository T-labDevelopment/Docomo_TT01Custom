# 無線機接続・上位ネットワーク要求仕様

2026-11-28 / 設計段階・TT01実機未検証

無線機への通信経路とWebTRXサービスへの通信経路を独立して選択する。既存Android ARM32、USBホスト、Ethernet、Wi-Fi STAを活用し、root化・カーネル変更・SoftAPは基本要件にしない。

## 接続モード
- MODE 1: 同一イントラネット内のIP接続。無線機とTT01は既存ルーター/スイッチ経由で接続し、TT01の上位回線はEthernetまたはWi-Fi。無線機IPを指定する。
- MODE 2: 無線機とTT01のEthernetポートをLANケーブルで直結し、TT01内蔵Wi-Fiでインターネットへ接続する。直結区間は固定IPv4を基本候補とし、上位Wi-Fiとは異なるサブネットとする。直結区間にデフォルトゲートウェイ/DNSは原則設けず、外部通信はWi-Fiへ送る。設定例: TT01 192.168.77.1/24、無線機 192.168.77.2/24。ただし既存LANとの重複時は変更。TT01の有線LAN/Wi-Fi同時稼働、固定IP設定、ルート維持は実機未確認であり、成立を保証しない。
- MODE 3: 無線機とTT01をUSBケーブル1本で接続し、CI-V・双方向Audioを扱う。上位回線はEthernetまたはWi-Fi。詳細は USB_RADIO_REQUIREMENTS.md。

IP接続には無線機自身が対応するリモート制御・音声プロトコルを必要とする。単なるIP疎通のみで互換性を判断しない。当面の開発・完成判定はTT01一台に無線機一台とし、MODE 1/2/3を排他的に選択する。複数無線機同時運用は将来の拡張目標として MULTI_RADIO_REQUIREMENTS.md に保留する。単一無線機の実機動作を確立するまでは複数プロファイル管理や同時処理を実装しない。自動的な別無線機/経路への切替は行わず、再接続後に送信状態を復元しない。

## 初期設定・監視
既存Android設定からLAN/Wi-Fiを設定し、専用APKでは経路・IP・インターネット疎通・無線機疎通・WebTRX接続状態を分離して表示する。通常はDHCP。直結区間の固定IP変更はAndroid設定の実機可否を確認してから実装する。Wi-Fiパスワードの独自保存を必須としない。
AndroidのConnectivityManager / Network / LinkProperties を利用してインターフェース、アドレス、ルート、VALIDATEDを観測する。MODE 2で必要なら無線機向けソケットとWebTRX向けソケットを個別のNetworkにバインドする。プロセス全体のバインドは避ける。公式Goコア/別プロセスではJava側のバインドがそのまま適用されるとは仮定せず、I/Oブリッジまたはコア側の対応を検討する。NAT/ブリッジ/テザリングは不要。

## 検証
1. 有線のみ、Wi-Fiのみの疎通確認。
2. Wi-Fi接続状態から無線機にEthernet直結し、両経路のLinkPropertiesと実際の通信を同時確認する。LAN抜き差し・Wi-Fi再接続・再起動後も確認。
3. 直結時にWi-Fiが停止する場合、メーカー設定・公開APIを調査し、無理なOS改造はせずMODE 1または3を先行する。
4. 無線機のIP接続・USB接続とも受信優先で評価し、双方向音声、PTT安全停止、再接続、長時間動作を別途実証する。

## 公開参考資料
- https://www.docomo.ne.jp/support/product/tt01/spec.html
- https://developer.android.com/reference/android/net/Network
- https://developer.android.com/reference/android/net/ConnectivityManager
- https://developer.android.com/ndk/reference/group/networking
- https://www.icomjapan.com/lineup/products/IC-9700/

本記録は要求仕様の追加のみ。Androidの同時接続や公式WebTRXコアの動作・APK生成を検証済みとはしない。
