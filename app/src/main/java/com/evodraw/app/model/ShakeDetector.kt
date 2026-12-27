package com.evodraw.app.model

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Detects a deliberate device "shake" from accelerometer samples.
 *
 * Pure Kotlin (no Android imports) so the detection logic is unit-testable on the JVM.
 * A shake = at least [minSpikes] acceleration spikes above [thresholdMps2] within
 * [windowMs], and at most one shake per [cooldownMs].
 */
class ShakeDetector(
    private val thresholdMps2: Float = 12f,
    private val windowMs: Long = 400,
    private val minSpikes: Int = 2,
    private val cooldownMs: Long = 1200
) {
    private var lastShakeMs = -cooldownMs
    private val spikeTimesMs = ArrayDeque<Long>()

    /**
     * Feeds one accelerometer sample (m/s², gravity included). [nowMs] is a monotonic
     * timestamp in milliseconds (SystemClock.elapsedRealtime() on Android).
     * Returns true exactly once per detected shake.
     */
    fun onAcceleration(x: Float, y: Float, z: Float, nowMs: Long): Boolean {
        val magnitude = sqrt(x * x + y * y + z * z)
        // Deviation from gravity (9.81 m/s²) is what a shake produces
        if (abs(magnitude - GRAVITY) >= thresholdMps2) {
            spikeTimesMs.addLast(nowMs)
        }
        // Drop spikes outside the window
        while (spikeTimesMs.isNotEmpty() && nowMs - spikeTimesMs.first() > windowMs) {
            spikeTimesMs.removeFirst()
        }
        if (spikeTimesMs.size >= minSpikes && nowMs - lastShakeMs >= cooldownMs) {
            lastShakeMs = nowMs
            spikeTimesMs.clear()
            return true
        }
        return false
    }

    fun reset() {
        spikeTimesMs.clear()
        lastShakeMs = -cooldownMs
    }

    companion object {
        const val GRAVITY = 9.81f
    }
}
