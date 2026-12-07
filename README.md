# QuickRec

**スマホの物理ボタン1つで即録音し、音声ファイル（`.m4a`）を好きなAIエージェントへ渡せる最小 Android アプリ（APK）**

> *Global Engineer* Week 10/11 課題「One small thing — for Alesha’s visit」

---

## 解く「小さな困りごと」

打刻やふと浮かんだタスクを残したいとき、**「スマホのロック解除 → メモアプリを開く → キーボードで打つ」**という数ステップが面倒で、結局あと回しにして忘れてしまいます。標準のボイスメモも、アプリ起動やファイル管理の手間があり、普段使っている AI エージェントへそのまま渡す導線がありません。

また、近年のスマートフォンは **Nothing Phone (3a) の Essential Key** のように物理 AI ボタンを搭載し始めていますが、メーカー純正アシスタントに固定されています。

---

## QuickRec でできること（実装済み v0.1.0）

- **1. 電源ボタン長押しから即録音（全 Android 対応・ADB 不要）**
  - デフォルトのデジタルアシスタント（`ACTION_ASSIST` / `VoiceInteractionService`）として登録でき、どの画面からでも電源ボタン長押しですぐ録音オーバーレイが起動します。
- **2. Nothing Phone (3a) の Essential Key 割り当て（内蔵キー学習）**
  - ユーザー補助サービス（`AccessibilityService`）を内蔵しており、アプリ内の「物理キーを登録」からボタンを押して学習するだけで、Essential Key 押しで録音開始／再押しで停止ができます（Nothing OS 純正の割り込み停止には下記 ADB コマンドを使用）。
- **3. 録音してすぐ任意の AI エージェントへ渡す（3つの出力モード）**
  - **共有シート（初期設定）**：録音停止直後に Android 共有シート（`ACTION_SEND`, `audio/mp4`）を開き、ChatGPT / Gemini / Claude / Slack / Obsidian / Google Drive 等へ1タップで音声を渡せます。
  - **Webhook 自動送信**：設定した URL へ `multipart/form-data`（`file`, `recorded_at`, `duration_ms`, `source`）で停止と同時に自動 POST します（任意 `Authorization` ヘッダ対応）。
  - **ローカル保存＋履歴再生**：`.m4a` ファイルをアプリ内と端末の `Recordings/QuickRec/` へ保存し、履歴から再生・共有・Webhook 再送・削除できます。
- **4. クイック設定パネルタイル**
  - Android 通知パネルのクイック設定タイル（「即録音」）からも1タップ起動できます。

---

## インストールとセットアップ

### APK のダウンロード・インストール
- [Releases (v0.1.0)](https://github.com/novelsavage/quickrec/releases) から `QuickRec-v0.1.0-debug.apk` をダウンロードして Android 端末にインストールするか、PC から以下でインストールします：
  ```bash
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```

### セットアップ手順
1. アプリを開き、**マイク権限**（および Android 13+ の**通知権限**）を許可します。
2. **電源ボタン長押しで使う場合**：
   - アプリ内の「アシスタントに指定」からデフォルトのデジタルアシスタントに `QuickRec` を選びます（機種によっては 端末設定 → システム → ジェスチャー → 電源ボタン長押し を「デジタルアシスタント」へ）。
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
   - 端末の「設定 → ユーザー補助」で **QuickRec 物理キー起動** を ON にし、アプリ内の「物理キーを登録」を押してから Essential Key を1回押して登録します。

---

## 実際に動く部分と外部依存の境界

- **単体で実動する部分（APK 内実装済み）**：
  - 端末マイクによる `.m4a`（AAC 44.1kHz / 128kbps）録音、開始・停止バイブ通知、アプリ内履歴管理と再生、MediaStore 書き出し、Android 共有シート送出、Webhook `multipart/form-data` POST、電源長押しアシスタント起動、ユーザー補助キー学習・検知、クイック設定タイル。
- **外部依存・スコープ外**：
  - 音声の文字起こしやタスク登録・打刻ロジック自体は、共有先の AI アプリや受け手側 Webhook エンドポイントに委ねています（QuickRec は「物理ボタン → 音声渡し」の入口に徹しています）。

---

## 今後の予定（12/8 授業までに実施）

- **One test**：自分以外の1名に Nothing Phone (3a) 実機を触ってもらい、録音開始のわかりやすさ・停止やキャンセルの迷い・渡しやすさを観察する。
- **One improvement**：テストで見つかった一番の引っかかりを1箇所修正して APK を更新する。
- **One bigger possibility**：メーカーごとに囲い込まれつつあるスマホの物理 AI ボタンを、ユーザーが自分の好きな AI エージェントへ自由に繋げるオープンな入力層へ広げる。

---

## 開発・ビルド方法

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

詳細設計は [PLAN.md](./PLAN.md) を参照してください。
