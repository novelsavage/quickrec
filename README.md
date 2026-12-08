# QuickRec

**スマホの物理ボタン1つで即録音し、音声ファイル（`.m4a`）を好きなAIエージェントへ渡せる最小 Android アプリ（APK）**

> *Global Engineer* Week 10/11 課題「One small thing — for Alesha’s visit」

---

## 解く「小さな困りごと」

打刻やふと浮かんだタスクを残したいとき、**「スマホのロック解除 → メモアプリを開く → キーボードで打つ」**という数ステップが面倒で、結局あと回しにして忘れてしまいます。標準のボイスメモも、アプリ起動やファイル管理の手間があり、普段使っている AI エージェントへそのまま渡す導線がありません。

また、近年のスマートフォンは **Nothing Phone (3a) の Essential Key** のように物理 AI ボタンを搭載し始めていますが、メーカー純正アシスタントに固定されています。

---

## QuickRec v0.2.0 でできること

- **1. Nothing 風ミニマル UI（設定・履歴を隠した 1 画面）**
  - ピュアブラック背景に **5×7 ドットマトリクス時計・極細水平ライン波形・赤い録音ボタン・使用中マイク 1 行** だけを配置。
  - 履歴一覧は左上 `＝` のボトムシート、各種設定・渡し先（共有 / Webhook / 保存）は右上 `⚙` のボトムシートへ収納しました。
  - 物理ボタン起動時のオーバーレイも同デザインのコンパクトな黒シートに統一しています。
- **2. 使用中マイクの実測表示＆ 1 タップ切替（Bluetooth / 本体）**
  - Bluetooth イヤホンや USB マイクの接続を監視し、接続時は最下部に **`本体マイク`** / **接続中デバイス名** を表示して 1 タップで切り替えられます。
  - 録音中は `MediaRecorder.getRoutedDevice()` と `OnRoutingChangedListener` で **実際に OS が使っているマイク名** をリアルタイム表示します（Bluetooth 接続時は `AudioManager.setCommunicationDevice()` で SCO/BLE マイクへルーティングし、停止時に必ず復元）。
- **3. 電源ボタン長押しから即録音（全 Android 対応・ADB 不要）**
  - デフォルトのデジタルアシスタント（`ACTION_ASSIST` / `VoiceInteractionService`）として登録でき、どの画面からでも電源ボタン長押しですぐ録音オーバーレイが起動します。
- **4. Nothing Phone (3a) の Essential Key 割り当て（内蔵キー学習）**
  - ユーザー補助サービス（`AccessibilityService`）を内蔵しており、`⚙ 設定` の「物理キーを登録」からボタンを押して学習するだけで、Essential Key 押しで録音開始／再押しで停止ができます。
- **5. 録音してすぐ任意の AI エージェントへ渡す**
  - **共有シート（初期設定）**：停止直後に Android 共有シート（`ACTION_SEND`, `audio/mp4`）を開き、ChatGPT / Gemini / Claude / Slack / Obsidian / Google Drive 等へ1タップで `.m4a` を渡せます。
  - **Webhook 自動送信**：設定した URL へ `multipart/form-data`（`file`, `recorded_at`, `duration_ms`, `source`）で自動 POST します（任意 `Authorization` ヘッダ対応）。
  - **ローカル保存＋履歴再生**：`.m4a` ファイルをアプリ内と端末の `Recordings/QuickRec/` へ保存し、履歴シートから使用マイク名つきで再生・共有・Webhook 再送・削除できます。

---

## インストールとセットアップ

### APK のダウンロード・インストール
- [Releases (v0.2.0)](https://github.com/novelsavage/quickrec/releases) から `QuickRec-v0.2.0-debug.apk` をダウンロードして Android 端末にインストールするか、PC から以下でインストールします：
  ```bash
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```

### セットアップ手順
1. アプリを開き、右上の **`⚙ 設定`** から **マイク権限**（および通知・Bluetooth 接続権限）を許可します。
2. **電源ボタン長押しで使う場合**：
   - `⚙ 設定` 内の「アシスタントに指定」からデフォルトのデジタルアシスタントに `QuickRec` を選びます（機種によっては 端末設定 → システム → ジェスチャー → 電源ボタン長押し を「デジタルアシスタント」へ）。
3. **Nothing Phone (3a) の Essential Key で使う場合**：
   - USB / ワイヤレスデバッグで Nothing 純正パッケージを一時無効化します：
     ```bash
     adb shell pm disable-user --user 0 com.nothing.ntessentialspace
     adb shell pm disable-user --user 0 com.nothing.ntessentialrecorder
     ```
     ※ 元に戻したいときはいつでも復元できます：
     ```bash
     adb shell pm enable com.nothing.ntessentialspace
     adb shell pm enable com.nothing.ntessentialrecorder
     ```
   - 端末の「設定 → ユーザー補助」で **QuickRec 物理キー起動** を ON にし、`⚙ 設定` の「物理キーを登録」を押してから Essential Key を1回押して登録します。

---

## 実際に動く部分と外部依存の境界

- **単体で実動する部分（APK 内実装済み）**：
  - 端末マイクおよび Bluetooth/USB マイクによる `.m4a`（AAC 44.1kHz / 128kbps）録音、開始・停止バイブ通知、入力マイク監視と実測ルーティング表示、履歴シート管理と再生、MediaStore 書き出し、Android 共有シート送出、Webhook `multipart/form-data` POST、電源長押しアシスタント起動、ユーザー補助キー学習・検知、クイック設定タイル。
- **外部依存・今後の拡張**：
  - 音声の文字起こしやタスク登録・打刻ロジック自体は、共有先の AI アプリや受け手側 Webhook エンドポイントに委ねています（将来的な拡張案：端末内オフライン日本語音声認識エンジンとの連携）。

---

## 開発・ビルド方法

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

詳細設計は [PLAN.md](./PLAN.md) を参照してください。
