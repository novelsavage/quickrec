# QuickRec

**スマホの物理ボタン1つで即録音し、オンデバイス文字起こし＆音声（`.m4a`）を好きな AI エージェントへ 1 タップで渡せる Android アプリ（APK）**

> *Global Engineer* Week 10/11 課題「One small thing — for Alesha’s visit」

---

## 解く「小さな困りごと」

打刻やふと浮かんだタスクを残したいとき、**「スマホのロック解除 → メモアプリを開く → キーボードで打つ」**という数ステップが面倒で、結局あと回しにして忘れてしまいます。標準のボイスメモも、OS 共有シートから毎回目的のアプリを探す手間があり、Bluetooth イヤホン装着時に「今どっちのマイクで録られているか」も分かりづらい問題がありました。

また、近年のスマートフォンは **Nothing Phone (3a) の Essential Key** のように物理 AI ボタンを搭載し始めていますが、メーカー純正アシスタントに固定されています。

---

## QuickRec v0.3.0 でできること

- **1. Nothing 風ミニマル UI × 相対音量ヴィジュアライザー**
  - ピュアブラック背景に **5×7 ドットマトリクス時計・極細水平ライン波形・赤い録音ボタン・最下部マイク 1 行** だけを配置。
  - **適応ノイズフロア＋移動ピーク正規化**（[RelativeAmplitudeMeter.kt](app/src/main/kotlin/com/novelsavage/quickrec/recording/RelativeAmplitudeMeter.kt)）により、小声や Bluetooth マイク入力でも大きく反応し、無音時は静かに沈みます。
  - 物理ボタン起動時は、画面下部に浮かぶ **極小フローティングバー**（時間・相対音量波形・`✕`・`完了`・実測マイク名）で開いている画面を邪魔しません。
- **2. オンデバイス音声認識 2 エンジン対応（比較切替）**
  - **SenseVoice-Small (`sherpa-onnx` int8)**：完全オフラインで録音後の `.m4a` を高速文字起こし（BT マイクとも非競合）。
  - **OS 標準 (`Android SpeechRecognizer`)**：Android 13+ の端末内蔵オンデバイス認識へデコード済み PCM を渡して比較テスト可能。
  - 認識テキストは自動でクリップボードへコピーでき、AI シート上で別エンジンでの再変換比較もできます。
- **3. OS 共有シートをスキップする「AI 直行シート」**
  - 録音完了後に、インストール済みの **Gemini / ChatGPT / Claude / NotebookLM / Slack / Obsidian / Webhook** へ **`テキスト` / `音声(.m4a)` / `両方`** を選んで 1 タップで直接渡せます。
- **4. 使用中マイクの実測表示＆ 1 タップ切替（Bluetooth / 本体）**
  - `AudioDeviceCallback` と `MediaRecorder.routedDevice` / `OnRoutingChangedListener` で接続中デバイスと実測使用マイクを表示し、最下部で `本体マイク` ⇄ Bluetooth イヤホンを 1 タップ切替できます（停止時に `MODE_NORMAL` へ確実復元）。
- **5. 電源ボタン長押し＆ Nothing Phone (3a) Essential Key 対応**
  - デフォルトデジタルアシスタント（`ACTION_ASSIST` / `VoiceInteractionService`）と、内蔵キー学習付き `AccessibilityService` により、どちらの物理ボタンからも即録音・再押し完了ができます。

---

## インストールとセットアップ

### APK のダウンロード・インストール
- [Releases (v0.3.0)](https://github.com/novelsavage/quickrec/releases) から `QuickRec-v0.3.0-debug.apk` をダウンロードしてインストールするか、PC から以下を実行します：
  ```bash
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```

### SenseVoice-Small (int8) モデルの配置（USB 接続時）
APK 本体を軽量に保つため、モデルファイル（約 227MB）は端末のアプリ専用領域へ配置します：
```bash
curl -fL "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2025-09-09.tar.bz2" -o model.tar.bz2
tar -xjf model.tar.bz2
adb shell mkdir -p /data/local/tmp/quickrec_models
adb push sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2025-09-09/model.int8.onnx /data/local/tmp/quickrec_models/
adb push sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2025-09-09/tokens.txt /data/local/tmp/quickrec_models/
adb shell chmod 755 /data/local/tmp/quickrec_models
adb shell chmod 644 /data/local/tmp/quickrec_models/model.int8.onnx /data/local/tmp/quickrec_models/tokens.txt
adb shell run-as com.novelsavage.quickrec mkdir -p files/models/sense-voice
adb shell run-as com.novelsavage.quickrec cp /data/local/tmp/quickrec_models/model.int8.onnx files/models/sense-voice/model.int8.onnx
adb shell run-as com.novelsavage.quickrec cp /data/local/tmp/quickrec_models/tokens.txt files/models/sense-voice/tokens.txt
adb shell rm -rf /data/local/tmp/quickrec_models
```

### 物理ボタン設定（Nothing Phone 3a）
1. 右上の **`⚙`** から権限（マイク・通知・Bluetooth 接続）と「アシスタントに指定」を設定。
2. Essential Key を割り当てる場合は以下で純正パッケージを無効化（`enable` でいつでも復元可）：
   ```bash
   adb shell pm disable-user --user 0 com.nothing.ntessentialspace
   adb shell pm disable-user --user 0 com.nothing.ntessentialrecorder
   ```
   そのあとユーザー補助で **QuickRec 物理キー起動** を ON にし、`⚙ → 物理キーを登録` から Essential Key を 1 回押します。

---

## 開発・ビルド方法（ソースからビルドする場合）

`sherpa-onnx-2.0.3.aar` はサイズ都合上リポジトリへ含めていないため、ビルド前に `app/libs/` へ配置します：
```bash
mkdir -p app/libs
curl -fL "https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.3/sherpa-onnx-2.0.3.aar" -o app/libs/sherpa-onnx-2.0.3.aar
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

---

## 実際に動く部分と外部依存の境界

- **端末単体で動作する部分（APK 内実装済み）**：
  - `.m4a`（AAC 44.1kHz / 128kbps）録音、相対音量ヴィジュアライザー、入力マイク監視と BT SCO/BLE ルーティング、MediaCodec による 16kHz モノラル PCM デコード、`sherpa-onnx` SenseVoice-Small / Android 標準 `SpeechRecognizer` による文字起こし、自動クリップボードコピー、指定 AI アプリへの `Intent.setPackage()` 直送り、Webhook `multipart/form-data` POST（音声＋`transcript`）。
- **外部依存・スコープ外**：
  - AI アプリ起動後のプロンプト送信ボタン押下や応答生成自体は各 AI アプリ側（Gemini / ChatGPT / Claude 等）および受け手側 Webhook サーバーに委ねています。

詳細設計は [PLAN.md](./PLAN.md) を参照してください。
