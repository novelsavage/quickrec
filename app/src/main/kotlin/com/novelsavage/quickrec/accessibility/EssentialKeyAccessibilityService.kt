package com.novelsavage.quickrec.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.novelsavage.quickrec.assist.AssistRecordActivity
import com.novelsavage.quickrec.data.KeyBinding
import com.novelsavage.quickrec.data.QuickRecPrefs
import com.novelsavage.quickrec.recording.QuickRecForegroundService
import com.novelsavage.quickrec.recording.RecordingState

class EssentialKeyAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        QuickRecPrefs.ensureLoaded(this)
        RecordingState.setAccessibilityConnected(true)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        RecordingState.setAccessibilityConnected(false)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        RecordingState.setAccessibilityConnected(false)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 画面内容の読み取りは行わない（物理キーイベントのみ監視）
    }

    override fun onInterrupt() {
        // 読み上げ等を使用しないため処理不要
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) {
            return super.onKeyEvent(event)
        }

        if (RecordingState.isLearningKey.value) {
            if (isProtectedSystemKey(event.keyCode)) {
                return super.onKeyEvent(event)
            }
            val label = buildKeyLabel(event.keyCode, event.scanCode)
            val binding = KeyBinding(
                keyCode = event.keyCode,
                scanCode = event.scanCode,
                label = label,
            )
            QuickRecPrefs.saveKeyBinding(this, binding)
            RecordingState.finishKeyLearning(binding)
            RecordingState.postBanner("物理キーを登録しました: $label")
            vibrateConfirm()
            return true
        }

        val binding = QuickRecPrefs.getKeyBinding(this) ?: return super.onKeyEvent(event)
        if (!binding.matches(event.keyCode, event.scanCode)) {
            return super.onKeyEvent(event)
        }

        if (event.repeatCount > 0) {
            return true
        }

        if (!RecordingState.isRecording.value) {
            QuickRecForegroundService.start(this)
            val pm = getSystemService(PowerManager::class.java)
            if (pm?.isInteractive == true) {
                val overlayIntent = Intent(this, AssistRecordActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP,
                    )
                    putExtra(AssistRecordActivity.EXTRA_AUTO_START, false)
                    putExtra(AssistRecordActivity.EXTRA_TRIGGER_SOURCE, "essential_key")
                }
                runCatching { startActivity(overlayIntent) }
            }
        } else {
            QuickRecForegroundService.stop(this)
        }
        return true
    }

    private fun isProtectedSystemKey(keyCode: Int): Boolean {
        return keyCode == KeyEvent.KEYCODE_BACK ||
            keyCode == KeyEvent.KEYCODE_HOME ||
            keyCode == KeyEvent.KEYCODE_APP_SWITCH ||
            keyCode == KeyEvent.KEYCODE_POWER
    }

    private fun buildKeyLabel(keyCode: Int, scanCode: Int): String {
        return if (keyCode == KeyEvent.KEYCODE_UNKNOWN) {
            "物理キー (scan=$scanCode)"
        } else {
            "${KeyEvent.keyCodeToString(keyCode)} (scan=$scanCode)"
        }
    }

    private fun vibrateConfirm() {
        runCatching {
            val effect = VibrationEffect.createOneShot(40L, VibrationEffect.DEFAULT_AMPLITUDE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator?.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)?.vibrate(effect)
            }
        }
    }
}
