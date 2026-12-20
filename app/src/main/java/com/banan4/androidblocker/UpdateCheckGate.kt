package com.banan4.androidblocker

import java.util.concurrent.TimeUnit

internal class UpdateCheckGate {
    private var inFlight = false
    private var userRequested = false

    fun tryStart(manual: Boolean, lastAttempt: Long?, now: Long): Boolean {
        if (inFlight) {
            userRequested = userRequested || manual
            return false
        }
        if (!manual && lastAttempt != null && now - lastAttempt < TimeUnit.DAYS.toMillis(1)) {
            return false
        }
        inFlight = true
        userRequested = manual
        return true
    }

    fun finish(): Boolean {
        inFlight = false
        return userRequested
    }
}
