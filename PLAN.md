# PLAN — QuickRec（Global Engineer Week 10/11 "One small thing"）

更新日: 2026-12-07 JST  
課題: `One small thing — for Alesha’s visit`（提出先: `alesha-submit.html` / 発表: 2026-12-08 Week 11）  
ターゲット端末: **Nothing Phone (3a)**（Android 15 / Nothing OS 3.x）＋ 汎用 Android 端末

---

## 1. 解く「小さな困りごと」（One Small Problem）

- 勤務打刻や、ふと浮かんだタスクをスマホでメモしようとしても、「ロック解除 → メモアプリを開く → キーボードで打つ」という数ステップが面倒で、結局あと回しにして忘れる。
- 標準のボイスメモでもアプリ起動とファイル管理が必要で、録った音声を普段使っているAIエージェントへ渡す導線がない。
- 一方、Nothing Phone (3a) の **Essential Key** や Android の電源ボタン長押しなど物理AIボタンは増えているが、メーカー純正アプリ（Essential Space 等）に固定されている。

---

## 2. 作る「One Thing」：QuickRec（Android APK）

**「物理ボタンを押して喋るだけ → 音声ファイル（`.m4a`）を好きなAIエージェントへ渡す」**ことに特化した最小 Android アプリ。

### 2.1 起動トリガー（2系統）
1. **電源ボタン長押し（全 Android 共通・ADB不要）**
   - `ACTION_ASSIST` Activity および `VoiceInteractionService` / `VoiceInteractionSessionService` を実装し、Android の「デフォルトのデジタルアシスタントアプリ」として選択可能にする。
   - どの画面・ロック画面からでも、電源ボタン長押し1発で即録音オーバーレイを起動して録音開始。
2. **Nothing Phone (3a) Essential Key ハック（任意・復元可能）**
   - 事前 ADB コマンドで純正の横取りパッケージを無効化（`enable` でいつでも復元可能）：
     ```bash
     adb shell pm disable-user --user 0 com.nothing.ntessentialspace
     adb shell pm disable-user --user 0 com.nothing.ntessentialrecorder
     ```
   - APK 内に **物理キー学習つき `AccessibilityService`** を同梱し、アプリ画面で Essential Key を1回押して登録するだけで、別アプリ（Key Mapper 等）なしに **Essential Key → 録音開始／停止** を実現する。

### 2.2 録音 → いろんなエージェントへ渡す導線（3モード）
録音形式は軽量で主要AI（Gemini / Whisper / 各種エージェント）がそのまま読める **`.m4a`（AAC）** とし、端末の `Recordings/QuickRec/`（MediaStore）へ保存。録音停止時の動作を設定可能にする：

1. **共有シート即起動（`ACTION_SEND` / `audio/mp4`）**：ChatGPT / Gemini / Claude / Slack / Obsidian / Drive 等へ1タップで音声を渡す。
2. **Webhook 自動 POST（`multipart/form-data`）**：任意エンドポイント URL（自前エージェント・Hermes・n8n・Cloudflare Worker 等）＋任意 Bearer トークンを設定しておけば、録音停止と同時にバックグラウンド送信。
3. **保存のみ＋履歴画面から後送り**：オフライン時や連投用。一覧から再生・1タップ共有・Webhook 再送・削除が可能。

### 2.3 画面構成（最小2画面）
- **録音オーバーレイ画面（ボタン起動時）**
  - 起動と同時に短いバイブ（開始合図）＋即録音スタート
  - リアルタイム音量レベルメーター＋経過時間表示
  - 下部に大きな **`[ 完了して渡す ]`** と **`[ キャンセル（破棄） ]`**（物理ボタン再押しでも完了）
- **ホーム／設定画面**
  - セットアップカード（マイク権限／デジタルアシスタント設定を開く／Essential Key 学習＆Accessibility設定を開く）
  - 録音後のアクション設定（`共有シート` / `Webhook自動送信` / `保存のみ`）＋ Webhook URL・ヘッダ設定
  - 直近の録音リスト（再生・共有・Webhook再送・削除）

---

## 3. 事実・動作範囲の明確な線引き（Working vs. Planned / Simulated）

- **本リポジトリ v0（12/7 23:59 時点）**：設計・アーキテクチャ・テスト計画の公開。
- **v1 APK（実動予定）**：
  - **実際に動く部分**：電源ボタン長押し起動（デフォルトアシスタント）、Essential Key 学習＆検知（ADB無効化後）、実機マイクでの `.m4a` 録音・バイブ通知・MediaStore保存、Android 共有シート渡し、Webhook HTTP POST 送信。
  - **外部依存／スコープ外**：受け手側エージェントの内部処理（文字起こし・タスク登録・打刻API自体は受け手側のWebhookや共有先アプリに委譲）。

---

## 4. 課題4要件の実行計画

1. **One thing**：`QuickRec`（v1 APK をビルドし、Nothing Phone (3a) 実機で電源長押し＆Essential Key動作を確認、GitHub Releases に APK と短いデモ動画を掲載）。
2. **One test（12/8 授業前）**：自分以外の1名（クラスメート／友人／家族）に Nothing Phone (3a) を渡し、「メモアプリを開かずに思いついたタスクを声で残して、別のアプリへ渡してみて」と試してもらう。
   - **観察項目**：
     - 録音が始まったことが画面・振動で直感的にわかったか
     - 録音の止め方（ボタン再押し vs 画面タップ）で迷わなかったか
     - 誤押し時のキャンセルがすぐ見つかったか
     - 録音後の共有／送信フローでどこに一番ストレスを感じたか
3. **One improvement**：テストで見つかった最大の詰まりポイントを1箇所修正し、APK を再ビルドして再検証 → 同じ名前（`前田守海`）で提出フォームを再提出（最新が有効）。
4. **One bigger possibility**：
   - メーカーが自社エコシステムへ囲い込む物理AIボタン（Essential Key / Action Button / 電源長押し）を、**「どのデバイスでもユーザーの好きなAIエージェントへ音声・コンテキストを直接ルーティングできるオープンな入力層」**へ発展させる。

---

## 5. 技術スタック・開発環境

- 言語 / UI：Kotlin + Jetpack Compose（Material 3）
- SDK：Android SDK `compileSdk = 35` / `targetSdk = 35` / `minSdk = 29`（Android 10+、Nothing Phone (3a) の Android 15 対応）
- 主な Android API：`MediaRecorder` / `VoiceInteractionService` / `ACTION_ASSIST` / `AccessibilityService` / `FileProvider` / `MediaStore` / `HttpURLConnection`（外部ライブラリ最小）
- ビルド＆実機検証：`android` CLI / Gradle / `adb`
