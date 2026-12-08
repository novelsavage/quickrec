# PLAN — QuickRec（Global Engineer Week 10/11 "One small thing"）

更新日: 2026-12-08 JST  
課題: `One small thing — for Alesha’s visit`（提出先: `alesha-submit.html` / 発表: 2026-12-08 Week 11）  
ターゲット端末: **Nothing Phone (3a)** (`A059` / Android 17) ＋ 汎用 Android 端末（`minSdk = 29`, `targetSdk = 35`, `compileSdk = 36`）

---

## 1. 解く「小さな困りごと」（One Small Problem）

- 打刻やふと浮かんだタスクを残そうとしても、「ロック解除 → メモアプリを開く → キーボードで打つ」という手間が面倒で忘れてしまう。
- OS 標準共有シートから毎回 AI アプリを探すのが面倒で、テキスト化されず音声ファイルだけ渡すと結局手動入力が残る。
- Bluetooth イヤホン装着時に「今どっちのマイクで録られているか」や音声が入っているかが分かりづらい。

---

## 2. 実装済み機能：QuickRec v0.3.0（`com.novelsavage.quickrec`）

### 主な構成ファイル（`app/src/main/kotlin/com/novelsavage/quickrec/`）
- `recording/RelativeAmplitudeMeter.kt`:
  - dB 変換＋適応ノイズフロア学習＋移動ピーク正規化による相対音量メーター（小声・BT 入力もメリハリよく反応し、無音時は 0 へ沈む）。
- `stt/AudioDecoder.kt`, `SenseVoiceTranscriber.kt`, `AndroidSpeechTranscriber.kt`, `SpeechTranscriber.kt`:
  - `MediaExtractor` + `MediaCodec` で `.m4a` を 16kHz モノラル `FloatArray` + 16-bit PCM ファイルへデコード。
  - **SenseVoice-Small (`sherpa-onnx 2.0.3`, int8)** と **OS 標準 (`SpeechRecognizer.createOnDeviceSpeechRecognizer` + `EXTRA_AUDIO_SOURCE`)** を設定および AI シート上で比較切替可能。
- `share/ShareHelper.kt` & `ui/components/PostRecordAiSheet.kt`:
  - 端末にインストール済みの `Gemini / ChatGPT / Claude / NotebookLM / Slack / Obsidian / Keep / Discord` を自動検出し、`Intent.setPackage()` で OS 共有シートを飛ばして `テキスト` / `音声(.m4a)` / `両方` を 1 タップ直送り。自動クリップボードコピー対応。
- `assist/AssistRecordActivity.kt`:
  - 画面下部に浮かぶ **極小フローティングバー型** オーバーレイ（赤ドット・時計・相対音量波形・`✕`・`完了`・実測マイク名）＋ 完了後の `PostRecordAiSheet`。
- `ui/MainActivity.kt` & `ui/components/NothingRecorderComponents.kt`:
  - Nothing 風ピュアブラック `#000000` ホーム（ドット時計・水平ライン波形・赤録音ボタン・最下部 1 行マイク切替）。
  - 洗練版タイムライン履歴シート（左上 `＝`・展開式試聴/テキスト/AI再送）と音声エンジン切替付き設定シート（右上 `⚙`）。
- `recording/AudioInputMonitor.kt` & `QuickRecForegroundService.kt`:
  - BT / USB / 本体マイク監視と `setCommunicationDevice()` ルーティング、文字起こし＆自動コピー＆Webhook POST（`transcript` 含む）。

### テスト・実機検証結果（v0.3.0）
- `./gradlew :app:testDebugUnitTest :app:assembleDebug`：**成功**（`KeyBindingAndWebhookTest` 9件全通過）。
- Nothing Phone (3a) (`001552538000198`) 実機確認：
  - `versionCode=3`, `versionName=0.3.0` インストール成功。
  - Essential Key 無効化（`ntessentialspace` / `ntessentialrecorder`）および `EssentialKeyAccessibilityService` バインド確認。
  - SenseVoice int8 モデル（`model.int8.onnx` 226MB, `tokens.txt` 308KB）をアプリ内部ディレクトリへ配置し、設定シート上で「準備OK」・Bluetooth 接続状態でのマイク認識を確認。
  - 極小フローティングバー起動 → 録音完了 → SenseVoice 推論パイプライン完走（クラッシュなし）→ AI 直行シート表示を実機スクリーンショットで確認。

---

## 3. 発表までの残りステップ

1. **日本語発話での実機比較テスト（SenseVoice vs OS標準 + Essential Key + BT マイク）**
2. **One test（他者テスト）→ One improvement（1回改善）→ フォーム再提出（`前田守海`）**
