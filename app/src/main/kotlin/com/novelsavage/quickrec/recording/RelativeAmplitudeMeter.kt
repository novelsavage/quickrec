package com.novelsavage.quickrec.recording

import kotlin.math.log10
import kotlin.math.pow

class RelativeAmplitudeMeter {
    private var noiseFloorDb: Double = INITIAL_NOISE_FLOOR_DB
    private var speechPeakDb: Double = INITIAL_SPEECH_PEAK_DB
    private var smoothedLevel: Float = 0f
    private var frameCount: Int = 0
    private var consecutiveZeroCount: Int = 0

    fun reset() {
        noiseFloorDb = INITIAL_NOISE_FLOOR_DB
        speechPeakDb = INITIAL_SPEECH_PEAK_DB
        smoothedLevel = 0f
        frameCount = 0
        consecutiveZeroCount = 0
    }

    fun process(rawAmplitude: Int): Float {
        frameCount++

        if (rawAmplitude <= 0) {
            consecutiveZeroCount++
            if (consecutiveZeroCount <= 2 && frameCount > 1) {
                smoothedLevel *= 0.86f
                if (smoothedLevel < 0.015f) {
                    smoothedLevel = 0f
                }
                return smoothedLevel.coerceIn(0f, 1f)
            }
        } else {
            consecutiveZeroCount = 0
        }

        val db = 20.0 * log10(rawAmplitude.coerceAtLeast(1) / 32_767.0)

        if (frameCount <= 10) {
            if (db <= noiseFloorDb + 15.0) {
                noiseFloorDb += (db - noiseFloorDb) * 0.28
            }
        } else {
            when {
                db < noiseFloorDb -> noiseFloorDb += (db - noiseFloorDb) * 0.22
                db <= noiseFloorDb + 4.0 -> noiseFloorDb += (db - noiseFloorDb) * 0.08
                else -> noiseFloorDb += (db - noiseFloorDb) * 0.003
            }
        }
        noiseFloorDb = noiseFloorDb.coerceIn(-72.0, -24.0)

        val peakInputDb = if (frameCount <= 4) {
            minOf(db, noiseFloorDb + 16.0)
        } else {
            db
        }
        if (peakInputDb > speechPeakDb) {
            val step = minOf((peakInputDb - speechPeakDb) * 0.45, 3.5)
            speechPeakDb += step
        } else {
            speechPeakDb += (peakInputDb - speechPeakDb) * 0.08
        }
        speechPeakDb = speechPeakDb.coerceIn(noiseFloorDb + 10.0, -4.0)

        val gateDb = noiseFloorDb + 2.0
        val span = (speechPeakDb - gateDb).coerceIn(10.0, 26.0)
        val rawNorm = if (db <= gateDb) {
            0.0
        } else {
            ((db - gateDb) / span).coerceIn(0.0, 1.0)
        }

        val shaped = rawNorm.pow(0.60).toFloat()
        val alpha = if (shaped > smoothedLevel) 0.88f else 0.26f
        smoothedLevel += (shaped - smoothedLevel) * alpha
        if (smoothedLevel < 0.015f) {
            smoothedLevel = 0f
        }
        return smoothedLevel.coerceIn(0f, 1f)
    }

    companion object {
        private const val INITIAL_NOISE_FLOOR_DB = -55.0
        private const val INITIAL_SPEECH_PEAK_DB = -42.0
    }
}
