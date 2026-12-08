package com.novelsavage.quickrec.recording

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.AudioRouting
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.novelsavage.quickrec.R
import com.novelsavage.quickrec.assist.AssistRecordActivity
import com.novelsavage.quickrec.data.PostRecordAction
import com.novelsavage.quickrec.data.QuickRecPrefs
import com.novelsavage.quickrec.data.RecordingFormatters
import com.novelsavage.quickrec.data.RecordingItem
import com.novelsavage.quickrec.data.RecordingRepository
import com.novelsavage.quickrec.data.SttEngine
import com.novelsavage.quickrec.data.UploadStatus
import com.novelsavage.quickrec.data.WebhookResult
import com.novelsavage.quickrec.data.WebhookUploader
import com.novelsavage.quickrec.share.ShareHelper
import com.novelsavage.quickrec.stt.SpeechTranscriber
import com.novelsavage.quickrec.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class QuickRecForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val amplitudeMeter = RelativeAmplitudeMeter()

    private var mediaRecorder: MediaRecorder? = null
    private var routingListener: AudioRouting.OnRoutingChangedListener? = null
    private var currentOutputFile: File? = null
    private var recordingStartWallMillis: Long = 0L
    private var recordingStartElapsedMillis: Long = 0L
    private var meterJob: Job? = null
    private var usedCommunicationRouting: Boolean = false
    private var currentRecordedMicName: String = "本体マイク"

    @Volatile
    private var isStopping: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart()
            ACTION_STOP -> handleStop(cancel = false)
            ACTION_CANCEL -> handleStop(cancel = true)
            else -> {
                if (!RecordingState.isRecording.value && !RecordingState.isTranscribing.value) {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        meterJob?.cancel()
        releaseRecorderSafely()
        cleanupAudioRouting()
        if (RecordingState.isRecording.value) {
            RecordingState.setRecording(false)
        }
        RecordingState.setTranscribing(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleStart() {
        promoteToForeground(
            title = "QuickRec 録音中",
            text = "タップして録音画面を開く・停止する",
            includeActions = true,
        )

        if (RecordingState.isRecording.value || RecordingState.isTranscribing.value) {
            return
        }

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMic) {
            RecordingState.postBanner("マイク権限が必要です。設定から許可してください。")
            finishServiceImmediately()
            return
        }

        val settings = QuickRecPrefs.ensureLoaded(this)
        val audioManager = getSystemService(AudioManager::class.java)
        val targetDevice = AudioInputMonitor.findAudioDeviceInfo(this, settings.micPreference)

        usedCommunicationRouting = false
        val useBluetoothRouting = targetDevice != null &&
            AudioInputMonitor.isBluetoothInputType(targetDevice.type) &&
            setupBluetoothCommunicationRouting(audioManager)

        val audioSource = if (useBluetoothRouting) {
            MediaRecorder.AudioSource.VOICE_COMMUNICATION
        } else {
            MediaRecorder.AudioSource.MIC
        }

        val (initialMicName, initialIsExternal) = AudioInputMonitor.describeAudioDevice(targetDevice)
        currentRecordedMicName = initialMicName
        RecordingState.setActiveMic(initialMicName, initialIsExternal)

        val nowWall = System.currentTimeMillis()
        val outputFile = RecordingRepository.createOutputFile(this, nowWall)

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        val listener = AudioRouting.OnRoutingChangedListener { router ->
            val routed = router?.routedDevice
            if (routed != null) {
                val (name, ext) = AudioInputMonitor.describeAudioDevice(routed)
                currentRecordedMicName = name
                RecordingState.setActiveMic(name, ext)
            }
        }

        val started = runCatching {
            recorder.setAudioSource(audioSource)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioSamplingRate(44_100)
            recorder.setAudioEncodingBitRate(128_000)
            recorder.setAudioChannels(1)
            if (!useBluetoothRouting && targetDevice != null) {
                recorder.setPreferredDevice(targetDevice)
            }
            recorder.setOutputFile(outputFile.absolutePath)
            recorder.prepare()
            recorder.addOnRoutingChangedListener(listener, Handler(Looper.getMainLooper()))
            recorder.start()
        }

        if (started.isFailure) {
            runCatching { recorder.removeOnRoutingChangedListener(listener) }
            runCatching { recorder.release() }
            runCatching { outputFile.delete() }
            cleanupAudioRouting()
            RecordingState.postBanner("マイクの起動に失敗しました: ${started.exceptionOrNull()?.message ?: "不明なエラー"}")
            finishServiceImmediately()
            return
        }

        mediaRecorder = recorder
        routingListener = listener
        currentOutputFile = outputFile
        recordingStartWallMillis = nowWall
        recordingStartElapsedMillis = SystemClock.elapsedRealtime()
        isStopping = false

        runCatching { recorder.routedDevice }.getOrNull()?.let { routed ->
            val (name, ext) = AudioInputMonitor.describeAudioDevice(routed)
            currentRecordedMicName = name
            RecordingState.setActiveMic(name, ext)
        }

        amplitudeMeter.reset()
        RecordingState.clearShareRequest()
        RecordingState.clearPostRecordSheet()
        RecordingState.setRecording(true)
        vibrateStart()

        meterJob?.cancel()
        meterJob = serviceScope.launch {
            while (isActive && RecordingState.isRecording.value) {
                val elapsed = SystemClock.elapsedRealtime() - recordingStartElapsedMillis
                val rawAmp = runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val relativeLevel = amplitudeMeter.process(rawAmp)
                RecordingState.updateMeter(elapsed, relativeLevel)
                delay(40L)
            }
        }
    }

    private fun setupBluetoothCommunicationRouting(audioManager: AudioManager?): Boolean {
        if (audioManager == null) return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val commDevice = audioManager.availableCommunicationDevices
                    .firstOrNull { AudioInputMonitor.isBluetoothInputType(it.type) }
                    ?: return@runCatching false
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                val ok = audioManager.setCommunicationDevice(commDevice)
                if (!ok) {
                    audioManager.mode = AudioManager.MODE_NORMAL
                    return@runCatching false
                }
                usedCommunicationRouting = true
                true
            } else {
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                @Suppress("DEPRECATION")
                audioManager.startBluetoothSco()
                usedCommunicationRouting = true
                true
            }
        }.getOrElse {
            cleanupAudioRouting()
            false
        }
    }

    private fun cleanupAudioRouting() {
        if (!usedCommunicationRouting) return
        val audioManager = getSystemService(AudioManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { audioManager?.clearCommunicationDevice() }
        } else {
            @Suppress("DEPRECATION")
            runCatching { audioManager?.stopBluetoothSco() }
        }
        runCatching { audioManager?.mode = AudioManager.MODE_NORMAL }
        usedCommunicationRouting = false
    }

    private fun handleStop(cancel: Boolean) {
        if (!RecordingState.isRecording.value || isStopping) {
            if (!RecordingState.isRecording.value && !RecordingState.isTranscribing.value) {
                cleanupAudioRouting()
                finishServiceImmediately()
            }
            return
        }

        isStopping = true
        meterJob?.cancel()
        meterJob = null

        val durationMillis = (SystemClock.elapsedRealtime() - recordingStartElapsedMillis).coerceAtLeast(0L)
        val file = currentOutputFile
        val startWall = recordingStartWallMillis
        val micUsed = currentRecordedMicName

        val stoppedCleanly = runCatching {
            mediaRecorder?.stop()
        }.isSuccess
        releaseRecorderSafely()
        cleanupAudioRouting()
        currentOutputFile = null
        RecordingState.setRecording(false)

        if (cancel) {
            vibrateCancel()
            runCatching { file?.delete() }
            RecordingState.postBanner("録音をキャンセルしました")
            finishServiceImmediately()
            return
        }

        if (!stoppedCleanly || file == null || !file.exists() || file.length() <= 0L) {
            vibrateCancel()
            runCatching { file?.delete() }
            RecordingState.postBanner("録音が短すぎたため保存できませんでした")
            finishServiceImmediately()
            return
        }

        vibrateStop()

        var item = RecordingRepository.registerCompletedRecording(
            context = this,
            file = file,
            createdAtMillis = startWall,
            durationMillis = durationMillis,
            micName = micUsed,
        )

        val settings = QuickRecPrefs.getSettings(this)
        val needsStt = settings.sttEngine != SttEngine.OFF
        val needsWebhook = settings.postAction == PostRecordAction.WEBHOOK && settings.webhookUrl.isNotBlank()

        if (!needsStt && !needsWebhook) {
            finalizePostActionSync(item, settings, durationMillis, micUsed, copied = false, sttError = null)
            return
        }

        if (needsStt) {
            promoteToForeground(
                title = "QuickRec 文字起こし中",
                text = "${settings.sttEngine.label} で変換しています…",
                includeActions = false,
            )
            RecordingState.setTranscribing(true)
        }

        serviceScope.launch {
            var copied = false
            var sttError: String? = null

            if (needsStt) {
                val outcome = SpeechTranscriber.transcribeFile(
                    context = this@QuickRecForegroundService,
                    audioFile = file,
                    engine = settings.sttEngine,
                )
                RecordingState.setTranscribing(false)

                val text = outcome.text
                if (!text.isNullOrBlank()) {
                    RecordingRepository.updateTranscript(
                        context = this@QuickRecForegroundService,
                        id = item.id,
                        text = text,
                        engineLabel = outcome.engineLabel,
                        elapsedMs = outcome.elapsedMs,
                    )
                    item = item.copy(
                        transcript = text,
                        transcriptEngine = outcome.engineLabel,
                        transcriptElapsedMs = outcome.elapsedMs,
                    )
                    if (settings.autoCopyTranscript) {
                        ShareHelper.copyTextToClipboard(
                            context = this@QuickRecForegroundService,
                            label = "QuickRec文字起こし",
                            text = text,
                        )
                        copied = true
                    }
                } else {
                    sttError = outcome.error
                }
            }

            if (settings.postAction == PostRecordAction.WEBHOOK && settings.webhookUrl.isNotBlank()) {
                promoteToForeground(
                    title = "QuickRec 送信中",
                    text = "Webhookへ音声を送信しています…",
                    includeActions = false,
                )
                RecordingRepository.updateUploadStatus(
                    this@QuickRecForegroundService,
                    item.id,
                    UploadStatus.UPLOADING,
                    "送信中…",
                )
                when (
                    val result = WebhookUploader.upload(
                        urlString = settings.webhookUrl,
                        authToken = settings.webhookAuthToken,
                        fieldName = settings.webhookFieldName,
                        item = item,
                    )
                ) {
                    is WebhookResult.Success -> {
                        RecordingRepository.updateUploadStatus(
                            context = this@QuickRecForegroundService,
                            id = item.id,
                            status = UploadStatus.SUCCESS,
                            message = result.message,
                        )
                        val prefix = if (copied) "コピー＆" else ""
                        RecordingState.postBanner("${prefix}Webhook送信完了（${result.message}）")
                    }

                    is WebhookResult.Failure -> {
                        RecordingRepository.updateUploadStatus(
                            context = this@QuickRecForegroundService,
                            id = item.id,
                            status = UploadStatus.ERROR,
                            message = result.message,
                        )
                        RecordingState.postBanner("Webhook送信失敗: ${result.message}")
                    }
                }
                finishServiceImmediately()
            } else {
                finalizePostActionSync(item, settings, durationMillis, micUsed, copied = copied, sttError = sttError)
            }
        }
    }

    private fun finalizePostActionSync(
        item: RecordingItem,
        settings: com.novelsavage.quickrec.data.QuickRecSettings,
        durationMillis: Long,
        micUsed: String,
        copied: Boolean,
        sttError: String?,
    ) {
        val durStr = RecordingFormatters.formatDuration(durationMillis)
        when (settings.postAction) {
            PostRecordAction.SHARE -> {
                RecordingState.openPostRecordSheet(item.id)
                val msg = when {
                    copied -> "文字起こしをコピーしました（$durStr）"
                    !sttError.isNullOrBlank() -> "保存完了（文字起こし: $sttError）"
                    else -> "録音完了（$durStr · $micUsed）"
                }
                RecordingState.postBanner(msg)
            }

            PostRecordAction.SAVE_ONLY -> {
                val msg = when {
                    copied -> "コピー＆保存しました（$durStr）"
                    !sttError.isNullOrBlank() -> "保存完了（$sttError）"
                    else -> "保存しました（$durStr · $micUsed）"
                }
                RecordingState.postBanner(msg)
            }

            PostRecordAction.WEBHOOK -> {
                RecordingRepository.updateUploadStatus(
                    context = this,
                    id = item.id,
                    status = UploadStatus.ERROR,
                    message = "Webhook URLが未設定です",
                )
                RecordingState.postBanner(
                    if (copied) "コピー＆保存（Webhook URL未設定）" else "保存しました（Webhook URL未設定）",
                )
            }
        }
        finishServiceImmediately()
    }

    private fun releaseRecorderSafely() {
        val listener = routingListener
        if (listener != null) {
            runCatching { mediaRecorder?.removeOnRoutingChangedListener(listener) }
        }
        routingListener = null
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
    }

    private fun finishServiceImmediately() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun promoteToForeground(
        title: String,
        text: String,
        includeActions: Boolean,
    ) {
        val notification = buildNotification(title, text, includeActions)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private fun buildNotification(
        title: String,
        text: String,
        includeActions: Boolean,
    ): Notification {
        val openTarget = if (includeActions) {
            Intent(this, AssistRecordActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                putExtra(AssistRecordActivity.EXTRA_AUTO_START, false)
            }
        } else {
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        }

        val contentPendingIntent = PendingIntent.getActivity(
            this,
            101,
            openTarget,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mic_tile)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (includeActions) {
            val stopIntent = Intent(this, QuickRecForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            val stopPi = PendingIntent.getService(
                this,
                102,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val cancelIntent = Intent(this, QuickRecForegroundService::class.java).apply {
                action = ACTION_CANCEL
            }
            val cancelPi = PendingIntent.getService(
                this,
                103,
                cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "完了", stopPi)
            builder.addAction(0, "キャンセル", cancelPi)
        }

        return builder.build()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "QuickRec 録音ステータス",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "物理ボタン録音中の通知を表示します"
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun vibrateStart() {
        vibrateEffect(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun vibrateStop() {
        vibrateEffect(VibrationEffect.createWaveform(longArrayOf(0L, 35L, 55L, 45L), -1))
    }

    private fun vibrateCancel() {
        vibrateEffect(VibrationEffect.createOneShot(20L, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun vibrateEffect(effect: VibrationEffect) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Vibrator::class.java)
                v?.vibrate(effect)
            }
        }
    }

    companion object {
        const val ACTION_START = "com.novelsavage.quickrec.action.START"
        const val ACTION_STOP = "com.novelsavage.quickrec.action.STOP"
        const val ACTION_CANCEL = "com.novelsavage.quickrec.action.CANCEL"

        private const val CHANNEL_ID = "quickrec_recording"
        private const val NOTIFICATION_ID = 4101

        fun start(context: Context) {
            val intent = Intent(context, QuickRecForegroundService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, QuickRecForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, QuickRecForegroundService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }
    }
}
