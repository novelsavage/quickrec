# PLAN — QuickRec（Global Engineer Week 10/11 "One small thing"）

更新日: 2026-12-08 JST  
課題: `One small thing — for Alesha’s visit`（提出先: `alesha-submit.html` / 発表: 2026-12-08 Week 11）  
ターゲット端末: **Nothing Phone (3a)** ＋ 汎用 Android 端末（Android 10+ / `minSdk = 29`, `targetSdk = 35`, `compileSdk = 36`）

---

## 1. 解く「小さな困りごと」（One Small Problem）

- 打刻やふと浮かんだタスクを残そうとしても、「ロック解除 → メモアプリを開く → キーボードで打つ」という手間が面倒で忘れてしまう。
- 標準のボイスメモでも起動とファイル管理が必要で、録った音声を普段使っている AI エージェントへ渡す導線がない。
- Nothing Phone (3a) の **Essential Key** など物理 AI ボタンが増えてきているが、メーカー純正アプリに固定されている。

---

## 2. 実装した「One Thing」：QuickRec（`com.novelsavage.quickrec`）

### 主な構成ファイル（`app/src/main/kotlin/com/novelsavage/quickrec/`）
- `ui/MainActivity.kt` / `ui/theme/{Color,Theme,Type}.kt`:
  - 日本語ホーム画面（即録音カード、権限・アシスタント・Essential Key 学習＆ADBコマンドコピー、渡し先設定、履歴一覧＋アプリ内再生・共有・Webhook再送・削除）。
- `assist/AssistRecordActivity.kt`:
  - 物理ボタン起動時の半透明ボトムシート型オーバーレイ録音画面（タイマー・リアルタイム音量バー・「完了して渡す」／「キャンセル」）。
- `assist/QuickRecVoiceInteractionService.kt`, `QuickRecVoiceInteractionSessionService.kt`, `QuickRecRecognitionService.kt`:
  - Android デフォルトデジタルアシスタント登録（`ACTION_ASSIST` + `VoiceInteractionService`、`startAssistantActivity` による起動）。
- `accessibility/EssentialKeyAccessibilityService.kt`:
  - `flagRequestFilterKeyEvents` による物理キー学習・検知サービス（`keyCode == 0` でも `scanCode` で一致判定）。
- `recording/QuickRecForegroundService.kt`, `RecordingState.kt`:
  - `MediaRecorder`（`.m4a` / AAC 44.1kHz / 128kbps）によるフォアグラウンド録音、バイブ通知、停止時の `SHARE` / `WEBHOOK` / `SAVE_ONLY` 分岐。
- `data/RecordingModels.kt`, `QuickRecPrefs.kt`, `RecordingRepository.kt`, `WebhookUploader.kt`:
  - 設定保存、MediaStore（`Recordings/QuickRec`）書き出し、JSON メタデータ永続化、`HttpURLConnection` による `multipart/form-data` POST。
- `share/ShareHelper.kt`, `tile/QuickRecTileService.kt`:
  - `FileProvider` 経由の `.m4a` 共有シート起動、クイック設定パネルタイル。

### テスト・ビルド確認済み（2026-12-08 00:09 JST）
- `./gradlew :app:testDebugUnitTest :app:assembleDebug` 成功（`KeyBindingAndWebhookTest` 6件全通過）。
- `aapt2` にて `AndroidManifest.xml` の必須権限・全サービス・`FileProvider` 組込みを確認済み。
- 出力 APK: `app/build/outputs/apk/debug/app-debug.apk`

---

## 3. 授業前までの残りタスク

1. **実機インストール＆動作確認（Nothing Phone 3a）**
   - 電源長押し起動、ADB 無効化＋Essential Key 学習・トグル録音、ChatGPT / Gemini 等への共有、Webhook 送信を確認。
2. **One test（他者テスト）**
   - クラスメート／友人／家族1名に実機を渡し、「メモアプリを開かずに思いついたタスクを声で残して渡してみて」と試してもらう。
3. **One improvement（1回改善）**
   - テストで見つかった最大の引っかかりを1箇所修正して APK を再ビルド＆GitHub Releases 更新。
4. **フォーム再提出（同じ名前 `前田守海` で更新）**
   - テスト学び・改善内容・Working/Simulated 境界を反映して `alesha-submit.html` を再送する。
