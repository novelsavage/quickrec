package com.novelsavage.quickrec.recording

import com.novelsavage.quickrec.data.KeyBinding
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object RecordingState {
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _elapsedMillis = MutableStateFlow(0L)
    val elapsedMillis: StateFlow<Long> = _elapsedMillis.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _isLearningKey = MutableStateFlow(false)
    val isLearningKey: StateFlow<Boolean> = _isLearningKey.asStateFlow()

    private val _lastDetectedKey = MutableStateFlow<KeyBinding?>(null)
    val lastDetectedKey: StateFlow<KeyBinding?> = _lastDetectedKey.asStateFlow()

    private val _accessibilityConnected = MutableStateFlow(false)
    val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

    private val _pendingShareFilePath = MutableStateFlow<String?>(null)
    val pendingShareFilePath: StateFlow<String?> = _pendingShareFilePath.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun setRecording(recording: Boolean) {
        _isRecording.value = recording
        if (!recording) {
            _amplitude.value = 0f
        } else {
            _elapsedMillis.value = 0L
            _amplitude.value = 0f
        }
    }

    fun updateMeter(elapsedMillis: Long, amplitude: Float) {
        _elapsedMillis.value = elapsedMillis
        _amplitude.value = amplitude.coerceIn(0f, 1f)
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

    fun postBanner(message: String) {
        _statusBanner.value = message
    }

    fun clearBanner() {
        _statusBanner.value = null
    }
}
