package com.evodraw.app.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShakeDetectorTest {

    private fun detector() = ShakeDetector(
        thresholdMps2 = 12f, windowMs = 400, minSpikes = 2, cooldownMs = 1200
    )

    private fun spike(d: ShakeDetector, nowMs: Long, magnitude: Float = 30f) =
        d.onAcceleration(magnitude, 0f, 0f, nowMs)

    private fun calm(d: ShakeDetector, nowMs: Long) =
        d.onAcceleration(0f, 0f, ShakeDetector.GRAVITY, nowMs)

    @Test
    fun noShakeOnCalmReadings() {
        val d = detector()
        for (t in 0L..2000L step 50L) {
            assertFalse(calm(d, t))
        }
    }

    @Test
    fun twoSpikesWithinWindowTriggerShake() {
        val d = detector()
        assertFalse(spike(d, 1000L))
        assertTrue(spike(d, 1150L))
    }

    @Test
    fun singleSpikeDoesNotTrigger() {
        val d = detector()
        assertFalse(spike(d, 1000L))
        assertFalse(calm(d, 1500L))
    }

    @Test
    fun spikesTooFarApartDoNotTrigger() {
        val d = detector()
        assertFalse(spike(d, 1000L))
        assertFalse(spike(d, 1000L + 500L)) // outside the 400 ms window
    }

    @Test
    fun cooldownPreventsRepeatShakes() {
        val d = detector()
        assertFalse(spike(d, 1000L))
        assertTrue(spike(d, 1100L))
        // Immediate second shake within cooldown is ignored
        assertFalse(spike(d, 1200L))
        assertFalse(spike(d, 1300L))
        // After the cooldown a new shake is detected
        assertFalse(spike(d, 1000L + 1200L + 100L))
        assertTrue(spike(d, 1000L + 1200L + 200L))
    }

    @Test
    fun smallMovementBelowThresholdIsIgnored() {
        val d = detector()
        // 9.81 + 5 = 14.81 -> deviation 5 < 12 threshold
        assertFalse(d.onAcceleration(14.81f, 0f, 0f, 1000L))
        assertFalse(d.onAcceleration(14.81f, 0f, 0f, 1100L))
    }

    @Test
    fun resetClearsState() {
        val d = detector()
        assertFalse(spike(d, 1000L))
        d.reset()
        // After reset the cooldown restarts, so a fresh double-spike fires immediately
        assertFalse(spike(d, 2000L))
        assertTrue(spike(d, 2100L))
    }
}
