package com.novelsavage.quickrec.recording

import kotlin.math.log10
import kotlin.math.pow

class RelativeAmplitudeMeter {
    private var noiseFloorDb: Double = INITIAL_NOISE_FLOOR_DB
    private var speechPeakDb: Double = MIN_PEAK_CEILING_DB
    private var smoothedLevel: Float = 0f
    private var frameCount: Int = 0
    private var consecutiveZeroCount: Int = 0

    fun reset() {
        noiseFloorDb = INITIAL_NOISE_FLOOR_DB
        speechPeakDb = MIN_PEAK_CEILING_DB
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
                if (smoothedLevel < 0.02f) {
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
            minOf(db, MIN_PEAK_CEILING_DB)
        } else {
            db
        }
        if (peakInputDb > speechPeakDb) {
            val step = minOf((peakInputDb - speechPeakDb) * 0.42, 4.0)
            speechPeakDb += step
        } else {
            speechPeakDb += (peakInputDb - speechPeakDb) * 0.035
        }
        val minCeiling = maxOf(MIN_PEAK_CEILING_DB, noiseFloorDb + 18.0)
        speechPeakDb = speechPeakDb.coerceIn(minCeiling, -4.0)

        val gateDb = noiseFloorDb + NOISE_GATE_MARGIN_DB
        val span = (speechPeakDb - gateDb).coerceIn(MIN_SPAN_DB, MAX_SPAN_DB)
        val rawNorm = if (db <= gateDb) {
            0.0
        } else {
            ((db - gateDb) / span).coerceIn(0.0, 1.0)
        }

        val shaped = rawNorm.pow(EXPANDER_EXPONENT).toFloat()
        smoothedLevel = when {
            rawNorm == 0.0 -> (smoothedLevel - SILENCE_DECAY_STEP).coerceAtLeast(0f)
            shaped > smoothedLevel -> smoothedLevel + (shaped - smoothedLevel) * 0.65f
            else -> smoothedLevel + (shaped - smoothedLevel) * 0.26f
        }
        if (smoothedLevel < 0.02f) {
            smoothedLevel = 0f
        }
        return smoothedLevel.coerceIn(0f, 1f)
    }

    companion object {
        private const val INITIAL_NOISE_FLOOR_DB = -55.0
        private const val MIN_PEAK_CEILING_DB = -20.0
        private const val NOISE_GATE_MARGIN_DB = 5.0
        private const val MIN_SPAN_DB = 20.0
        private const val MAX_SPAN_DB = 34.0
        private const val EXPANDER_EXPONENT = 1.45
        private const val SILENCE_DECAY_STEP = 0.14f
    }
}
