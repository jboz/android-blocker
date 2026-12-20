package com.banan4.androidblocker

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckGateTest {
    @Test
    fun automaticCheckIsAllowedExactlyAtThe24HourBoundary() {
        val gate = UpdateCheckGate()
        val attempt = 1_000L
        assertFalse(gate.tryStart(manual = false, lastAttempt = attempt, now = attempt + 86_399_999))
        assertTrue(gate.tryStart(manual = false, lastAttempt = attempt, now = attempt + 86_400_000))
    }

    @Test
    fun manualCheckBypassesTheDelayWithoutStartingDuplicateRequests() {
        val gate = UpdateCheckGate()
        val attempt = 1_000L
        assertTrue(gate.tryStart(manual = true, lastAttempt = attempt, now = attempt))
        assertFalse(gate.tryStart(manual = true, lastAttempt = attempt, now = attempt))
        assertTrue(gate.finish())
        assertFalse(gate.tryStart(manual = false, lastAttempt = attempt, now = attempt))
    }

    @Test
    fun manualCheckJoinsAnAutomaticRequestAndReceivesItsResult() {
        val gate = UpdateCheckGate()
        assertTrue(gate.tryStart(manual = false, lastAttempt = null, now = 1_000))
        assertFalse(gate.tryStart(manual = false, lastAttempt = 1_000, now = 1_001))
        assertFalse(gate.tryStart(manual = true, lastAttempt = 1_000, now = 1_001))
        assertTrue(gate.finish())
    }
}
