# TT01 端末カスタマイズ計画

2026-11-28 / 設計段階・実機未検証

## 目的と範囲
既存のメーカー製Android TV（ARM32）を維持し、ドコモ専用ホーム画面から汎用ランチャーへ変更する。初期設定、ADB導入、不要アプリの個別無効化、標準設定画面・入力・通信・USBの維持を対象とする。AOSPへのOS置換、root化、64bit化、ブートローダー・カーネル・起動画面の書換えは対象外。WebTRXアプリ自体の開発は別ブランチとする。

## 参照資料
- https://unagidojyou.com/2023/06-27/tt01-soft/ — TT01でのADB・FLauncher・アプリ無効化の報告。純正ホームが再有効化される場合がある。外部ストレージ初期化・権限の問題にも注意。
- https://github.com/google/ExoPlayer/issues/5291 — 類似Huawei STBのローカル動画再生時のFD増加報告。ファームウェア更新後に再現しなくなったとの報告（https://github.com/google/ExoPlayer/issues/5291#issuecomment-536524650）。TT01実機の不具合とは断定せず、長時間稼働試験の参考とする。ExoPlayer導入や報告中の遅延パッチは必須としない。

## 手順案（実機検証後に確定）
1. 純正初期セットアップを完了。現在のファームウェア、ABI、パッケージ一覧、有効・無効状態、既定HOME、IME、ネットワーク設定を記録する。個体情報を含むログは公開しない。
2. 隔離した有線LANでADBを認証。代替ランチャーは信頼できる配布元から取得し、Android 8 / ARM32との適合性を確認する。
3. 代替ランチャーをインストールし、HOMEキー、リモコン、設定画面、USB機器・キーボードを確認。既定HOMEの変更を優先する。
4. 不要アプリは個別に確認後、ユーザー0に対する disable-user で停止する。代替HOMEが起動でき、復旧方法を確認した後に限り純正ホームを対象にする。純正パッケージの削除や一括無効化は初期工程では行わない。
5. 再起動後のHOME、設定、ネットワーク、ADB、USB、音声、初期化後の再セットアップ経路を確認する。DHCP等を元の設定に戻し、運用時に不要なADBを無効にする。
6. WebTRXアプリを別途導入し、HDMI接続・未接続で動作評価する。24時間、次いで72時間を目安にメモリ・FD（取得可能な範囲）・音声・通信・再接続を確認する。

## 読み取り専用調査コマンド例
```text
adb devices
adb shell getprop ro.build.version.release
adb shell getprop ro.product.cpu.abilist
adb shell pm list packages -f
adb shell pm list packages -d
adb shell pm list packages -e
adb shell dumpsys package
adb shell dumpsys input_method
adb shell dumpsys audio
adb shell dumpsys usb
```

## 変更・復旧方針
無効化候補は実機で役割を確認し、明示的に選択したパッケージに限定する。記事で例示される com.nttdocomo.android.atvhome も初期状態・依存性を確認するまでは自動変更しない。
変更前に対象と状態を記録し、元が有効なら adb shell pm enable --user 0 PACKAGE で復旧を試みる。初期状態が default などの場合は対応する状態に戻す。HOME選択も元に戻す。ADB接続不能時の復旧経路は変更前に確認する。
システム設定、SystemUI、Google Playサービス、パッケージインストーラー、ネットワーク、USB、入力、メディア、セキュリティ関連を一括停止しない。メーカー更新機構の停止も既定では行わない。

## 完了条件
- 純正カスタムホームではなく汎用ホームが再起動後も利用できる
- リモコン、設定、ネットワーク、USB、HDMI、音声が使用可能
- 変更履歴と個別復旧手順を保管
- WebTRXアプリ開発に依存せず独立検証ができる

本ファイルは計画・参照資料の登録のみ。端末設定変更、APK導入、実機検証は未実施。
