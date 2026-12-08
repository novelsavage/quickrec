# PLAN — QuickRec（Global Engineer Week 10/11 "One small thing"）

更新日: 2026-12-08 JST  
課題: `One small thing — for Alesha’s visit`（提出先: `alesha-submit.html` / 発表: 2026-12-08 Week 11）  
ターゲット端末: **Nothing Phone (3a)** (`A059` / Android 17) ＋ 汎用 Android 端末（`minSdk = 29`, `targetSdk = 35`, `compileSdk = 36`）

---

## 1. 解く「小さな困りごと」（One Small Problem）

- 打刻やふと浮かんだタスクを残したいとき、「ロック解除 → メモアプリを開く → キーボードで打つ」という手間が面倒で忘れてしまう。
- OS 標準共有シートから毎回 AI アプリを探すのが面倒で、テキスト化されず音声ファイルだけ渡すと結局手動入力が残る。
- Bluetooth イヤホン装着時に「今どっちのマイクで録られているか」や音声が入っているかが分かりづらい。
- Nothing Phone (3a) の Essential Key など物理 AI ボタンの起動先がメーカー純正サービスに固定されている。

---

## 2. 実装済み機能：QuickRec v0.6.0（`com.novelsavage.quickrec`）

### 主な構成ファイル（`app/src/main/kotlin/com/novelsavage/quickrec/`）
- `recording/RelativeAmplitudeMeter.kt`:
  - Open WebUI（`^1.45` エクスパンダー）× LiveKit（`-20.0 dBFS` 固定天井下限アンカー）× Pipecat（無音時高速減衰）のハイブリッド相対音量メーター＋ゼロフレーム欠損ガード。
- `stt/AudioDecoder.kt`, `ReazonSpeechTranscriber.kt`, `SenseVoiceTranscriber.kt`, `AndroidSpeechTranscriber.kt`, `SpeechTranscriber.kt`:
  - `MediaExtractor` + `MediaCodec` + Hann 窓付き Sinc ローパスリサンプラー（半径 6 タップ）＋ピーク正規化＋前後 `0.35 秒` 無音パディングで 16kHz モノラル PCM へ変換。
  - **ReazonSpeech v2 (`sherpa-onnx-zipformer-ja-reazonspeech-2024-08-01`)** をデフォルト搭載し、SenseVoice-Small・OS 標準（`SpeechRecognizer`）と比較切替可能。
- `share/ShareHelper.kt` & `ui/components/PostRecordAiSheet.kt`:
  - 端末にインストール済みの `Gemini / ChatGPT / Claude / NotebookLM / Slack / Obsidian / Keep / Discord` を自動検出し、`Intent.setPackage()` で OS 共有シートを飛ばして `テキスト` / `音声(.m4a)` / `両方` を 1 タップ直送り。自動クリップボードコピー対応。
- `assist/AssistRecordActivity.kt` & `accessibility/EssentialKeyAccessibilityService.kt`:
  - `taskAffinity=""` + `launchMode="singleInstance"` によりメイン画面を前面に出さず他アプリの上に極小フローティングバー（赤ライブヘッド付き 25Hz 左スクロール波形・`✕`・`完了`・実測マイク名）だけを表示＋完了後の `PostRecordAiSheet`。
- `ui/MainActivity.kt` & `ui/components/NothingRecorderComponents.kt`:
  - Nothing 風ピュアブラック `#000000` ホーム（5×7 ドット時計・波形・赤録音ボタン・最下部マイク切替）。
  - 洗練版タイムライン履歴シート（左上 `＝`）と 4 択音声エンジン切替付き設定シート（右上 `⚙`）。
  - アプリアイコン: Nothing Phone (3a) 実機側面実測比準拠の完全フラットデザイン（輪郭線 `#8E8E94` をボタン前面に配置＋モノクロ対応）。
- `recording/AudioInputMonitor.kt` & `QuickRecForegroundService.kt`:
  - BT / USB / 本体マイク監視と `setCommunicationDevice()` ルーティング（終了時 `MODE_NORMAL` 復元）、40ms 周期メーター、文字起こし＆自動コピー＆Webhook POST（`transcript` 含む）。

---

## 3. テスト・実機検証結果（v0.6.0）

- `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`：**成功**（`KeyBindingAndWebhookTest` **17/17 件**通過、`versionCode=6`, `versionName="0.6.0"`）。
- Nothing Phone (3a)（`A059` / Tailscale ADB `100.87.110.78:33601`）実機確認：
  - `v0.6.0` 上書きインストール成功、`EssentialKeyAccessibilityService` バインド維持・デフォルトデジタルアシスタント維持を確認。
  - ReazonSpeech v2 モデル 4 ファイル（計 162M）および SenseVoice モデル（227M）を `files/models/` へ配置。
  - 実機文字起こし改善を確認（SenseVoice `'MA T日'` / `'麻迷 T'` → ReazonSpeech `'うわあっマイクテストマイクテスト'` / `'これからハノテーションの作業を始めます'` 355–472ms）。

---

## 4. 次のステップ

1. **クラス・他者テスト（One test）の実施＆観察結果を README に追記**
2. **GitHub Pages 発表スライド（`docs/index.html`）の作成・公開**（プラン合意後）
3. **`alesha-submit.html` へ提出用テキスト送信**
