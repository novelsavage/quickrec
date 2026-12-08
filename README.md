<div align="center">
  <img src="docs/assets/app-icon.png" width="88" alt="QuickRec App Icon" />
  <h1>QuickRec</h1>
  <p><strong>スマホの物理ボタン 1 つで即録音し、オンデバイス文字起こし＆音声（<code>.m4a</code>）を好きな AI エージェントへ 1 タップで渡せる Android アプリ（APK）</strong></p>
  <p><em>Global Engineer (Reitaku University)</em> — Week 10/11「One small thing — for Alesha’s visit」</p>
  <p>
    <a href="https://novelsavage.github.io/quickrec/"><strong>発表スライド (GitHub Pages)</strong></a>
    ・
    <a href="https://github.com/novelsavage/quickrec/releases/tag/v0.6.0"><strong>最新の APK をダウンロード (v0.6.0)</strong></a>
    ・
    <a href="#english-summary-for-alesha">English Summary</a>
    ・
    <a href="./PLAN.md">詳細設計 (PLAN.md)</a>
  </p>
</div>

---

## スクリーンショット ＆ 発表スライド（GitHub Pages）

### 実機スクリーンショット（Nothing Phone 3a）

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/assets/screen-home.png" width="190" alt="QuickRec ホーム画面（Nothing 風ミニマル UI）" /><br />
      <sub><strong>ホーム画面</strong><br />ドット時計・赤トリガー・マイク 1 行切替</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/assets/screenshots/screen-overlay.png" width="190" alt="極小フローティングオーバーレイ録音バー" /><br />
      <sub><strong>極小オーバーレイバー</strong><br />物理ボタン押下で即録音＆波形表示</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/assets/screenshots/screen-ai-sheet.png" width="190" alt="AI 直行シート（1 タップ送信）" /><br />
      <sub><strong>AI 直行シート</strong><br />共有シートを飛ばし各 AI・Webhook へ直送</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/assets/screenshots/screen-settings.png" width="190" alt="設定シート（ASR エンジン・Webhook・権限）" /><br />
      <sub><strong>設定シート（右上の ⚙）</strong><br />STT エンジン・自動コピー・権限管理</sub>
    </td>
  </tr>
</table>

> ※ オーバーレイ・AI 直行・設定シートのスクショは `v0.3.0` 実機検証時に撮影したものです。`v0.6.0` ではこれに **Essential Key のタスク完全分離**、**OSS ハイブリッド波形**、デフォルトエンジンとしての **ReazonSpeech v2（日本語特化）** が追加されています。

### 発表スライド（GitHub Pages）の様子

👉 **公開 URL**：https://novelsavage.github.io/quickrec/ （初期表示：日本語／右下 `JP / EN` で英語切替・全 8 スライド・アニメーション＆インタラクション付き）

<table>
  <tr>
    <td align="center" width="50%">
      <a href="https://novelsavage.github.io/quickrec/#1"><img src="docs/assets/screenshots/pages-slide-01.png" alt="Slide 01: QuickRec タイトル" /></a><br />
      <sub><strong>01 / タイトル</strong> — 実寸比アイコン・日本語デフォルト・<code>JP / EN</code> 切替</sub>
    </td>
    <td align="center" width="50%">
      <a href="https://novelsavage.github.io/quickrec/#3"><img src="docs/assets/screenshots/pages-slide-03.png" alt="Slide 03: ライブインタラクティブフロー" /></a><br />
      <sub><strong>03 / ライブフロー</strong> — スマホ縦長比率デモ・オフライン日本語変換・AI 直行</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <a href="https://novelsavage.github.io/quickrec/#5"><img src="docs/assets/screenshots/pages-slide-05.png" alt="Slide 05: Antigravity × Gemini 4 Neon 全 24 往復 Raw 開発ログ" /></a><br />
      <sub><strong>05 / AI 開発ログ</strong> — Antigravity × Gemini 4 Neon の全 24 往復 raw 会話＋英訳</sub>
    </td>
    <td align="center" width="50%">
      <a href="https://novelsavage.github.io/quickrec/#6"><img src="docs/assets/screenshots/pages-slide-06.png" alt="Slide 06: 日本語音声認識パイプラインと理想的な音声入力" /></a><br />
      <sub><strong>06 / 日本語 ASR 改善</strong> — 4 段階処理パイプライン図解＆実機ログ比較</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <a href="https://novelsavage.github.io/quickrec/#7"><img src="docs/assets/screenshots/pages-slide-07.png" alt="Slide 07: 触り心地を変えた 3 つの改善" /></a><br />
      <sub><strong>07 / 触り心地の 3 改修</strong> — タスク分離・OSS ハイブリッド波形比較・実寸比アイコン</sub>
    </td>
    <td align="center" width="50%">
      <a href="https://novelsavage.github.io/quickrec/#8"><img src="docs/assets/screenshots/pages-slide-08.png" alt="Slide 08: 動作境界とエコシステム全体像" /></a><br />
      <sub><strong>08 / エコシステム全体像</strong> — 動作境界バッジ＆ドラッグ可能なアイコンネットワークグラフ</sub>
    </td>
  </tr>
</table>

---

## English Summary (for Alesha)

- **One thing:** **QuickRec** is an Android voice-capture app (`minSdk 29`) designed to eliminate the friction of *"unlock phone → open note app → type"* and vendor lock-in on hardware AI buttons. Pressing the power button (long press) or Nothing Phone (3a)’s **Essential Key** pops up a tiny floating recording bar directly over any app, transcribes speech completely offline in Japanese, and hands off text and/or `.m4a` audio to Gemini, ChatGPT, Claude, NotebookLM, Obsidian, Slack, or a custom Webhook in a single tap.
- **AI Workflow:** Built across 6 rapid iterations (`v0.1.0` → `v0.6.0`) using **Google Antigravity (Gemini 4 Neon)** (HTML UI prototyping → Kotlin / Jetpack Compose / `sherpa-onnx` native implementation → Tailscale wireless ADB debugging on Nothing Phone (3a)). The full 24-turn raw conversation log with English translations is browsable in [Slide 05](https://novelsavage.github.io/quickrec/#5).
- **Testing & Improvements:**
  - *Essential Key overlay isolation (v0.4.0):* Moved `AssistRecordActivity` to a dedicated `singleInstance` task (`taskAffinity=""`) so the main app no longer flashes in front of other apps.
  - *Visualizer calibration (v0.5.0):* Combined ideas from Open WebUI, LiveKit, ElevenLabs, and Pipecat to stop over-amplifying room noise while keeping clear dynamic range.
  - *Japanese ASR overhaul (v0.6.0):* Switched default engine from multilingual SenseVoice-Small (which misrecognized Japanese as `'MA T日'` / `'麻迷 T'`) to Japanese-specialized **ReazonSpeech v2** (`sherpa-onnx-zipformer-ja-reazonspeech`, ~355–472 ms warm inference) with Hann-windowed Sinc resampling and silence padding.
  - *App icon refinement (v0.5.0–v0.6.0):* Redesigned to a flat close-up matching the real Nothing Phone (3a) right-edge button proportions, placing the side frame outline layer cleanly above the protruding buttons.
- **One bigger possibility:** Turning proprietary hardware AI triggers on smartphones into an open, user-owned capture layer that routes local speech directly to whichever AI agent, local LLM, or automated Webhook workflow the user prefers.
- **Working vs. External Scope:** Recording, waveform metering, Bluetooth/internal mic routing, PCM decoding, offline transcription, clipboard auto-copy, targeted `Intent` dispatch, and Webhook upload all run on-device in Kotlin. Prompt execution and AI responses are handled by the receiving AI apps or user’s Webhook server.

---

## 1. One thing — 解く「小さな困りごと」とプロダクト概要

打刻や作業メモ、ふと浮かんだタスクを残したいとき、<strong>「画面を見る → ロック解除 → メモアプリを開く → 入力する」</strong>という数ステップが面倒で、結局あと回しにして忘れてしまいます。標準のボイスメモも、毎回 OS 共有シートから目的のアプリを探す手間があり、Bluetooth イヤホン装着時に「今どっちのマイクで録られているか」が分かりづらい課題がありました。

また、近年のスマートフォン（**Nothing Phone (3a) の Essential Key** など）は専用の物理ボタンを搭載し始めていますが、起動先がメーカー純正サービスに固定されています。QuickRec はその物理ボタンを **「どの AI にも 1 タップで繋げられる自分の即録音ボタン」** に変えます。

### QuickRec v0.6.0 の主な機能

1. **物理ボタン即録音＆独立極小オーバーレイ**
   - 電源ボタン長押し（デジタルアシスタント `ACTION_ASSIST` / `VoiceInteractionService`）と **Nothing Phone (3a) Essential Key**（キー学習対応 `AccessibilityService`）の両方に対応。
   - `AssistRecordActivity` を `taskAffinity=""` + `launchMode="singleInstance"` でメイン画面から分離しているため、物理キー押下時にアプリ本体を開かず、現在開いている画面の下部に極小フローティングバーだけを浮かべます。
2. **Nothing 風ミニマル UI × Phone (3a) 実機比フラットアイコン**
   - ピュアブラック（`#000000`）背景に **5×7 ドットマトリクス時計・水平波形・赤い録音トリガー・最下部マイク切替 1 行** だけの引き算設計。
   - アプリアイコンは Nothing Phone (3a) 実機右側面の写真実測比率（本体高さに対し電源ボタン `9.2%` / Essential Key `6.2%`）をもとにした完全フラットデザイン＋モノクロアイコンパック対応。端末の輪郭線レイヤーをボタンより前面に配置して自然な立体感を両立しました。
3. **OSS 3 手法ハイブリッドの波形ビジュアライザー**（[RelativeAmplitudeMeter.kt](app/src/main/kotlin/com/novelsavage/quickrec/recording/RelativeAmplitudeMeter.kt)）
   - Open WebUI（`^1.45` エクスパンダー）、LiveKit（`-20.0 dBFS` 固定天井下限アンカー）、Pipecat（無音時の高速減衰）の考え方を組み合わせ、環境音や呼吸の過剰増幅を抑えつつ、ささやき声〜強調発話まで自然な抑揚を描画します（40ms 周期・25Hz 左スクロール波形）。
   - 参考にした OSS 実装：
     - [open-webui/open-webui — `VoiceRecording.svelte`](https://github.com/open-webui/open-webui/blob/main/src/lib/components/chat/MessageInput/VoiceRecording.svelte)
     - [livekit/components-js — `useTrackVolume.ts`](https://github.com/livekit/components-js/blob/main/packages/react/src/hooks/useTrackVolume.ts) / [livekit/components-android — `AudioBarVisualizer.kt`](https://github.com/livekit/components-android/blob/main/livekit-compose-components/src/main/java/io/livekit/android/compose/ui/audio/AudioBarVisualizer.kt)
     - [elevenlabs/ui — `live-waveform.tsx`](https://github.com/elevenlabs/ui/blob/main/apps/www/registry/elevenlabs-ui/ui/live-waveform.tsx)
     - [pipecat-ai/voice-ui-kit — `VoiceVisualizer/index.tsx`](https://github.com/pipecat-ai/voice-ui-kit/blob/main/package/src/visualizers/VoiceVisualizer/index.tsx)
4. **日本語特化オンデバイス音声認識（ReazonSpeech v2）＆高音質デコード**
   - 35,000 時間の日本語コーパスで学習された **ReazonSpeech v2**（`sherpa-onnx-zipformer-ja-reazonspeech-2024-08-01` int8）をデフォルト搭載（[ReazonSpeechTranscriber.kt](app/src/main/kotlin/com/novelsavage/quickrec/stt/ReazonSpeechTranscriber.kt)）。
   - [AudioDecoder.kt](app/src/main/kotlin/com/novelsavage/quickrec/stt/AudioDecoder.kt) に <strong>Hann 窓付き Sinc ローパスリサンプラー（半径 6 タップ）</strong>、小声向け穏やかなピーク正規化、前後 `0.35 秒` 無音パディングを導入し、44.1kHz → 16kHz 変換時の音質劣化と語頭・語尾欠けを防ぎます。
   - **SenseVoice-Small**・**OS 標準（`Android SpeechRecognizer`）** とのワンタップ比較切替や、自動クリップボードコピーにも対応。
5. **OS 共有シートをスキップする「AI 直行シート」＆マイク実測切替**
   - 録音完了後に **Gemini / ChatGPT / Claude / NotebookLM / Slack / Obsidian / Keep / Discord / Webhook** へ、`テキスト` / `音声(.m4a)` / `両方` を選んで `Intent.setPackage()` で直接送信。
   - `AudioDeviceCallback`＋`MediaRecorder.routedDevice` で実測使用マイクを表示し、Bluetooth イヤホン装着時は `本体マイク` ⇄ Bluetooth を 1 タップ切替できます。

---

## 2. AI ツールと制作プロセス（AI Tools & Workflow）

本プロジェクトは **Google Antigravity（Gemini 4 Neon）** を用いた対話駆動の開発サイクルで、`v0.1.0` から `v0.6.0` まで 6 回のイテレーションを重ねて実装しました（企画相談から v0.6.0 ビルドまでの全 24 往復の raw 会話ログ＋英訳は [発表スライド 05](https://novelsavage.github.io/quickrec/#5) でスクロール閲覧できます）。

1. **HTML プロトタイピング**: 最初に HTML/Tailwind で 3 種類の UI コンセプトと極小バーをレンダリングし、徹底的に削ぎ落とした「案 3」を採用してから Android（Jetpack Compose）へ移植。
2. **ワイヤレス実機デバッグ（USB → Tailscale ADB）**: Android SDK（`adb`, `aapt2`）と Tailscale 経由のワイヤレスデバッグを組み合わせ、実機（Nothing Phone 3a / Android 17）上でログ・音声波形・物理キーの `scanCode`・推論結果を検証しながら高速に改修。

| バージョン | 主な進化ポイント |
| :--- | :--- |
| **v0.1.0** | フォアグラウンド `.m4a` 録音、デフォルトアシスタント起動、アクセシビリティ物理キー学習、Webhook POST 実装 |
| **v0.2.0** | Nothing 風ピュアブラック UI へ刷新、Bluetooth / 本体マイク切替と実測デバイス表示を追加 |
| **v0.3.0** | 物理ボタン起動時の極小フローティングバー、AI 直行シート、`sherpa-onnx`（SenseVoice-Small）＆ OS 標準 STT 比較を統合 |
| **v0.4.0** | `AssistRecordActivity` のタスク分離による Essential Key 完全オーバーレイ化、40ms 左スクロール波形へ刷新 |
| **v0.5.0** | OSS 3 手法ハイブリッド・ビジュアライザーへ再設計、Phone (3a) 実機比フラットアプリアイコン作成 |
| **v0.6.0** | <strong>ReazonSpeech v2（日本語特化）</strong>統合＆デフォルト化、`AudioDecoder` 低域通過リサンプラー導入、アイコン輪郭線レイヤー修正 |

---

## 3. One test & One improvement — 検証で見つけた課題と改善

### 実機検証（Nothing Phone 3a / Android 17）での改善ループ

| テストで見つかった課題 | 原因の特定 | 実施した改善（v0.4.0 → v0.6.0） |
| :--- | :--- | :--- |
| **Essential Key 押下時に一度メインアプリが前面に出る** | `AssistRecordActivity` が `MainActivity` と同じタスクに属し、既存タスクごと引き上げられていた | `taskAffinity=""` + `launchMode="singleInstance"` でタスク完全分離、遷移アニメ撤廃（電源長押し同等の即バー表示を実現） |
| **波形が最初は鈍感、調整すると息で 100% 張り付く** | 移動ピーク天井が静寂中に `-48 dB` 付近まで下がりきり、ガンマ `^0.60` が微小音を増幅していた | Open WebUI の `^1.45` エクスパンダー × LiveKit 式の固定天井下限（`-20 dBFS`）× Pipecat 式の無音高速減衰へ再設計 |
| **SenseVoice で日本語の認識精度が崩壊する** | 多言語モデルゆえに短い日本語発話を漢字や英単語へ誤変換し、線形補間リサンプルも精度を落としていた | 日本語特化 **ReazonSpeech v2** へ切り替え、`AudioDecoder` に Hann 窓 Sinc ローパスと前後 0.35 秒パディングを導入 |
| **アイコンでボタンが端末輪郭線の上に浮いて見えた** | ボタン矩形のパスを輪郭線の後から描画していた | 描画順を「ボタン（下）→ 輪郭線（上）」へ逆転し、Phone (3a) の実測ボタン長比（`9.2%` vs `6.2%`）に合わせて再生成 |

#### 日本語音声認識の実測ビフォー・アフター（実機 `recordings_meta.json` ログより）

| 比較項目 | 使用エンジン | 推論時間 | 実際の出力例（実機ログ） | 観察 |
| :--- | :--- | :--- | :--- | :--- |
| **Before (v0.3–v0.5)** | `SenseVoice-Small` (int8) | `209〜2552 ms` | `'MA T日'` / `'麻迷 T'` / `'啊啊啊 TESTO TESTO TEST'` | 日本語発話が中国語・英語表記へ崩れ、メモとしてそのまま使えない |
| **After (v0.6.0)** | **`ReazonSpeech (日本語)`** | 初回 `2878 ms` / 2回目以降 **`355〜472 ms`** | `'うわあっマイクテストマイクテスト'` / `'これからハノテーションの作業を始めます'` / `'これからパモーテーションの作業を始めます'` | **日本語の文構造・助詞・言い回しが 0.3〜0.5 秒で実用レベルへ改善**（※専門カタカナ語の音韻揺れは後段の AI エージェントが文脈補完） |

### 他者テスト（One test）の記録

> 現時点では開発者自身の Nothing Phone (3a) 実機テスト・発話比較検証（およびユニットテスト 17/17 件通過）まで完了しています。クラス・友人への実機試用テスト（One test）で得られた気づきはここに追記予定です。
>
> - **観察メモ（追記枠）**: *（クラスメイト／友人による試用後に観察内容と追加改善を記載）*

---

## 4. One bigger possibility — 今後の広がり

- **「メーカー固定ボタン」から「オープンな物理 AI トリガー層」へ**: 端末ごとに純正 AI へロックされがちなサイドボタンを、ユーザーが選んだモデル・AI アプリ・自作 Webhook エージェントへ直結する開放的な入口にできます。
- **現場・ハンズフリー用途の拡大**: 画面を見ずに物理ボタン 1 回で記録できるため、移動中・介護/医療の現場メモ・作業現場の音声ログなどを完全オフライン文字起こしで残し、後から AI で構造化できます。
- **ローカル LLM × MCP / Webhook 連携**: 音声ファイル＋文字起こしテキストを自宅サーバーや社内ワークフローへ直接送り、「録音した瞬間にカレンダー登録・タスク起票・Obsidian 保存」まで自動化する構想へ広げられます。

---

## 5. 実際に動く部分と外部依存の境界（Working vs. Simulated / External）

| 区分 | 担当範囲・実装内容 |
| :--- | :--- |
| **端末ローカルで実際に動作（Working）** | ・`.m4a`（AAC 44.1kHz / 128kbps）フォアグラウンド録音<br>・OSS ハイブリッド相対音量メーター＆25Hz 左スクロール波形描画<br>・`AudioDeviceCallback` / `setCommunicationDevice()` による BT・本体マイク実測監視と切替（終了時 `MODE_NORMAL` 復元）<br>・`MediaCodec` による 16kHz モノラル PCM デコード（Hann 窓 Sinc ローパス・正規化・前後パディング）<br>・**ReazonSpeech v2** / SenseVoice-Small / Android 標準 `SpeechRecognizer` による完全オンデバイス文字起こし<br>・クリップボード自動コピー、対象アプリへの `Intent.setPackage()` 直接送信、Webhook `multipart/form-data` POST（音声＋`transcript`） |
| **外部アプリ・外部サーバー側（External）** | ・受け取り先 AI アプリ（Gemini / ChatGPT / Claude 等）内での最終送信タップおよび AI 応答生成<br>・Webhook 受信側サーバーでの自動処理・要約<br>・（※ Nothing Phone (3a) の Essential Key 上書きには、純正 Essential パッケージのユーザー単位無効化と `AccessibilityService` 許可が必要） |

---

## セットアップとビルド（v0.6.0）

### 1. APK のダウンロード・インストール
- [GitHub Releases (v0.6.0)](https://github.com/novelsavage/quickrec/releases/tag/v0.6.0) から `QuickRec-v0.6.0.apk` をダウンロードして端末へインストール、または PC から ADB で上書きインストールします：
  ```bash
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```

### 2. 日本語特化モデル（ReazonSpeech v2）の配置
APK 本体を肥大化させないため、オンデバイス音声認識モデル（約 162MB）はアプリ内部領域 `files/models/reazonspeech/` へ配置します：

```bash
curl -fSL "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-zipformer-ja-reazonspeech-2024-08-01.tar.bz2" -o model.tar.bz2
tar -xjf model.tar.bz2 --wildcards '*int8.onnx' '*decoder-epoch*.onnx' '*tokens.txt'
DIR="sherpa-onnx-zipformer-ja-reazonspeech-2024-08-01"

adb shell mkdir -p /data/local/tmp/reazonspeech
adb push "$DIR/encoder-epoch-99-avg-1.int8.onnx" /data/local/tmp/reazonspeech/
adb push "$DIR/decoder-epoch-99-avg-1.onnx" /data/local/tmp/reazonspeech/
adb push "$DIR/joiner-epoch-99-avg-1.int8.onnx" /data/local/tmp/reazonspeech/
adb push "$DIR/tokens.txt" /data/local/tmp/reazonspeech/

adb shell run-as com.novelsavage.quickrec mkdir -p files/models/reazonspeech
adb shell run-as com.novelsavage.quickrec cp /data/local/tmp/reazonspeech/encoder-epoch-99-avg-1.int8.onnx files/models/reazonspeech/encoder-epoch-99-avg-1.int8.onnx
adb shell run-as com.novelsavage.quickrec cp /data/local/tmp/reazonspeech/decoder-epoch-99-avg-1.onnx files/models/reazonspeech/decoder-epoch-99-avg-1.onnx
adb shell run-as com.novelsavage.quickrec cp /data/local/tmp/reazonspeech/joiner-epoch-99-avg-1.int8.onnx files/models/reazonspeech/joiner-epoch-99-avg-1.int8.onnx
adb shell run-as com.novelsavage.quickrec cp /data/local/tmp/reazonspeech/tokens.txt files/models/reazonspeech/tokens.txt
adb shell rm -rf /data/local/tmp/reazonspeech
```

> 比較テスト用に `SenseVoice-Small` を使う場合は、`sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2025-09-09` の `model.int8.onnx` と `tokens.txt` を同様に `files/models/sense-voice/` へ配置できます。

### 3. 物理ボタン設定（Nothing Phone 3a）
1. 右上の **`⚙`** から権限（マイク・通知・Bluetooth 接続）と「アシスタントに指定」を設定（電源ボタン長押しが有効になります）。
2. **Essential Key** を割り当てる場合は純正パッケージを無効化（`enable` でいつでも復元可能）：
   ```bash
   adb shell pm disable-user --user 0 com.nothing.ntessentialspace
   adb shell pm disable-user --user 0 com.nothing.ntessentialrecorder
   ```
   そのあと Android の「ユーザー補助」から **QuickRec 物理キー起動** を ON にし、アプリ内 `⚙ → 物理キーを登録` から Essential Key を 1 回押します。

### 4. ソースからテスト＆ビルド
`sherpa-onnx-2.0.3.aar` はサイズ都合上リポジトリへ含めていないため、事前に `app/libs/` へ配置します（ユニットテスト 17/17 件パス確認済み）：

```bash
mkdir -p app/libs
curl -fL "https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.3/sherpa-onnx-2.0.3.aar" -o app/libs/sherpa-onnx-2.0.3.aar
./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
```
