package com.novelsavage.quickrec.recording

import kotlin.math.log10
import kotlin.math.pow

class RelativeAmplitudeMeter {
    private var noiseFloorDb: Double = INITIAL_NOISE_FLOOR_DB
    private var speechPeakDb: Double = INITIAL_SPEECH_PEAK_DB
    private var smoothedLevel: Float = 0f

    fun reset() {
        noiseFloorDb = INITIAL_NOISE_FLOOR_DB
        speechPeakDb = INITIAL_SPEECH_PEAK_DB
        smoothedLevel = 0f
    }

    fun process(rawAmplitude: Int): Float {
        val db = 20.0 * log10(rawAmplitude.coerceAtLeast(1) / 32_767.0)

        if (db <= noiseFloorDb + 2.0) {
            noiseFloorDb += (db - noiseFloorDb) * 0.16
        } else {
            noiseFloorDb += (db - noiseFloorDb) * 0.008
        }
        noiseFloorDb = noiseFloorDb.coerceIn(-74.0, -26.0)

        if (db > speechPeakDb) {
            speechPeakDb += (db - speechPeakDb) * 0.38
        } else {
            speechPeakDb += (db - speechPeakDb) * 0.025
        }
        val effectivePeak = maxOf(speechPeakDb, noiseFloorDb + 16.0)

        val gateDb = noiseFloorDb + 3.5
        val rawNorm = if (db <= gateDb) {
            0.0
        } else {
            ((db - gateDb) / (effectivePeak - gateDb)).coerceIn(0.0, 1.0)
        }

        val shaped = rawNorm.pow(0.82).toFloat()
        val alpha = if (shaped > smoothedLevel) 0.68f else 0.34f
        smoothedLevel += (shaped - smoothedLevel) * alpha
        if (smoothedLevel < 0.02f) {
            smoothedLevel = 0f
        }
        return smoothedLevel.coerceIn(0f, 1f)
    }

    companion object {
        private const val INITIAL_NOISE_FLOOR_DB = -58.0
        private const val INITIAL_SPEECH_PEAK_DB = -40.0
    }
}
