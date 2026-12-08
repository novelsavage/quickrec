package com.novelsavage.quickrec.recording

import com.novelsavage.quickrec.data.KeyBinding
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object RecordingState {
    private const val WAVE_BAR_COUNT = 25
    private val FLAT_WAVE = List(WAVE_BAR_COUNT) { 0.05f }

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isTranscribing = MutableStateFlow(false)
    val isTranscribing: StateFlow<Boolean> = _isTranscribing.asStateFlow()

    private val _elapsedMillis = MutableStateFlow(0L)
    val elapsedMillis: StateFlow<Long> = _elapsedMillis.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _amplitudeHistory = MutableStateFlow(FLAT_WAVE)
    val amplitudeHistory: StateFlow<List<Float>> = _amplitudeHistory.asStateFlow()

    private val _activeMicName = MutableStateFlow("本体マイク")
    val activeMicName: StateFlow<String> = _activeMicName.asStateFlow()

    private val _activeMicIsExternal = MutableStateFlow(false)
    val activeMicIsExternal: StateFlow<Boolean> = _activeMicIsExternal.asStateFlow()

    private val _isLearningKey = MutableStateFlow(false)
    val isLearningKey: StateFlow<Boolean> = _isLearningKey.asStateFlow()

    private val _lastDetectedKey = MutableStateFlow<KeyBinding?>(null)
    val lastDetectedKey: StateFlow<KeyBinding?> = _lastDetectedKey.asStateFlow()

    private val _accessibilityConnected = MutableStateFlow(false)
    val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

    private val _pendingShareFilePath = MutableStateFlow<String?>(null)
    val pendingShareFilePath: StateFlow<String?> = _pendingShareFilePath.asStateFlow()

    private val _activePostRecordItemId = MutableStateFlow<String?>(null)
    val activePostRecordItemId: StateFlow<String?> = _activePostRecordItemId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun setRecording(recording: Boolean) {
        _isRecording.value = recording
        if (!recording) {
            _amplitude.value = 0f
            _amplitudeHistory.value = FLAT_WAVE
        } else {
            _elapsedMillis.value = 0L
            _amplitude.value = 0f
            _amplitudeHistory.value = FLAT_WAVE
        }
    }

    fun setTranscribing(transcribing: Boolean) {
        _isTranscribing.value = transcribing
    }

    fun updateMeter(elapsedMillis: Long, amplitude: Float) {
        val clamped = amplitude.coerceIn(0f, 1f)
        _elapsedMillis.value = elapsedMillis
        _amplitude.value = clamped
        _amplitudeHistory.value = _amplitudeHistory.value.drop(1) + clamped
    }

    fun setActiveMic(name: String, isExternal: Boolean) {
        _activeMicName.value = name.ifBlank { "本体マイク" }
        _activeMicIsExternal.value = isExternal
    }

    fun startKeyLearning() {
        _isLearningKey.value = true
    }

    fun finishKeyLearning(binding: KeyBinding) {
        _lastDetectedKey.value = binding
        _isLearningKey.value = false
    }

    fun cancelKeyLearning() {
        _isLearningKey.value = false
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _accessibilityConnected.value = connected
    }

    fun requestShare(filePath: String) {
        _pendingShareFilePath.value = filePath
    }

    fun clearShareRequest() {
        _pendingShareFilePath.value = null
    }

    fun openPostRecordSheet(itemId: String) {
        _activePostRecordItemId.value = itemId
    }

    fun clearPostRecordSheet() {
        _activePostRecordItemId.value = null
    }

    fun postBanner(message: String) {
        _statusBanner.value = message
    }

    fun clearBanner() {
        _statusBanner.value = null
    }
}
