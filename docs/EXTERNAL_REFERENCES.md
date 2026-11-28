# 外部公開リポジトリ調査 / v0.1.1

- https://github.com/mik3y/usb-serial-for-android/tree/v3.9.0 — USB Host Javaドライバー。v3.9.0固定、CP210x / CDC ACM。ライブラリを依存関係として使用。TT01実機未検証。
- https://github.com/kai-morich/SimpleUsbTerminal — USB通信サービスの参考。ソース直接複製なし。
- https://github.com/N0BOY/FT8CN — Android上の無線運用例。ソース直接複製なし。
- https://github.com/GetStream/webrtc-android — AudioRecordの経路選択の参考。
- https://github.com/OperatorFoundation/SignalBridge — USB AudioRecordの参考。
- https://github.com/libusb/libusb/wiki/Android — 標準AudioPolicy経路で動作しない場合の候補。現版未採用。
- https://source.android.com/docs/core/audio/usb — Android標準UAC対応とメーカー実装依存。
- https://github.com/android-actions/setup-android/releases/tag/v4.0.4 — CIのSDK導入。前回はsdkmanager未配置でコンパイル前に失敗。

## 試作
v0.1.1: 明示選択のCP2102/Icom CDC ACMポートに19 00機種ID読出しを1回だけ送る。標準CI-Vアドレスとボーレートは手入力/選択。DTR/RTSをUSB SEND/PTTに割り当てない状態、送信禁止を確認して使用する。USB制御線の実機動作は未検証。未知機種の自動スキャン、PTT、書込み、TX音声、WebTRXプロトコル実装なし。
音声は標準AudioRecordでUSB入力を明示し、実際の経路を検査し、48k mono PCM16のサンプル数/RMSを最大約1秒計測する。録音ファイルなし。USB出力試験は送信安全性の確認後。ステレオなど別形式は今後。
公式コア・非公開参照資料は公開しない。既存メーカーOSは変更しない。APKビルド・実機試験の成否はCIと実機ログで別途確認。
