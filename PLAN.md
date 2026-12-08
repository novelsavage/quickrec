# PLAN — QuickRec（Global Engineer Week 10/11 "One small thing"）

更新日: 2026-12-08 JST  
課題: `One small thing — for Alesha’s visit`（提出先: `alesha-submit.html` / 発表: 2026-12-08 Week 11）  
ターゲット端末: **Nothing Phone (3a)** ＋ 汎用 Android 端末（Android 10+ / `minSdk = 29`, `targetSdk = 35`, `compileSdk = 36`）

---

## 1. 解く「小さな困りごと」（One Small Problem）

- 打刻やふと浮かんだタスクを残そうとしても、「ロック解除 → メモアプリを開く → キーボードで打つ」という手間が面倒で忘れてしまう。
- 標準のボイスメモでも起動とファイル管理が必要で、録った音声を普段使っている AI エージェントへ渡す導線がない。
- Bluetooth イヤホン装着時に「今どっちのマイクで録られているか」が分かりづらく、切り替えも面倒。

---

## 2. 実装した「One Thing」：QuickRec v0.2.0（`com.novelsavage.quickrec`）

### 主な構成ファイル（`app/src/main/kotlin/com/novelsavage/quickrec/`）
- `ui/MainActivity.kt` / `ui/components/NothingRecorderComponents.kt` / `ui/theme/{Color,Theme,Type}.kt`:
  - Nothing 風ピュアブラック `#000000` UI（5×7 ドットマトリクス時計、極細水平ライン波形、赤録音ボタン、最下部 1 行マイク切替）。
  - 履歴（左上 `＝`）と設定・渡し先・権限・Essential Key・Webhook 設定（右上 `⚙`）はボトムシートへ収納。
- `assist/AssistRecordActivity.kt`:
  - 物理ボタン起動時のコンパクト黒オーバーレイ（ドット時計・極細水平ライン・`✕` / `完了`・実測マイク表示）。
- `recording/AudioInputMonitor.kt` & `QuickRecForegroundService.kt` & `RecordingState.kt`:
  - `AudioDeviceCallback` で BT / USB / 本体マイクを監視。Bluetooth 選択時は `setCommunicationDevice()`（API 31+）/ `startBluetoothSco()`（API 29-30）でルーティングし、`routedDevice` と `OnRoutingChangedListener` で実測使用マイクをリアルタイム表示。停止・破棄時は確実に `MODE_NORMAL` へ復元。
  - `MediaRecorder`（`.m4a` / AAC 44.1kHz / 128kbps）によるフォアグラウンド録音、バイブ通知、停止時の `SHARE` / `WEBHOOK` / `SAVE_ONLY` 分岐。
- `assist/QuickRecVoiceInteractionService.kt`, `QuickRecVoiceInteractionSessionService.kt`, `QuickRecRecognitionService.kt`:
  - Android デフォルトデジタルアシスタント登録（`ACTION_ASSIST` + `VoiceInteractionService`）。
- `accessibility/EssentialKeyAccessibilityService.kt`:
  - `flagRequestFilterKeyEvents` による物理キー学習・検知サービス（`keyCode == 0` でも `scanCode` で一致判定）。
- `data/RecordingModels.kt`, `QuickRecPrefs.kt`, `RecordingRepository.kt`, `WebhookUploader.kt`:
  - 設定保存、使用マイク名つき履歴、MediaStore（`Recordings/QuickRec`）書き出し、`HttpURLConnection` による `multipart/form-data` POST。
- `share/ShareHelper.kt`, `tile/QuickRecTileService.kt`:
  - `FileProvider` 経由の `.m4a` 共有シート起動、クイック設定パネルタイル。

### テスト・ビルド確認済み（v0.2.0）
- `./gradlew :app:testDebugUnitTest :app:assembleDebug` 成功（`KeyBindingAndWebhookTest` 8件全通過）。
- `aapt2` にて `versionCode=2`, `versionName=0.2.0`, `BLUETOOTH_CONNECT`, `MODIFY_AUDIO_SETTINGS`, 全サービスおよび `FileProvider` 組込みを確認済み。

---

## 3. 授業前までの残りタスク

1. **実機インストール＆動作確認（Nothing Phone 3a）**
   - 電源長押し・Essential Key・Bluetooth イヤホン切替（実測マイク表示）を確認。
2. **One test → One improvement → フォーム再提出**
   - 他者テストで気づいた点を1回改善し、`前田守海` で `alesha-submit.html` を再提出する。
