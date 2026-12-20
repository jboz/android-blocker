package com.banan4.androidblocker

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.MainThread
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONException
import java.io.IOException
import java.util.concurrent.Executors

internal object UpdateChecker {
    enum class Outcome { AVAILABLE, UP_TO_DATE, FAILED }

    data class Completion(val outcome: Outcome, val userRequested: Boolean)

    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private val gate = UpdateCheckGate()

    @set:MainThread
    var onCompletion: ((Completion) -> Unit)? = null

    @MainThread
    fun check(context: Context, manual: Boolean) {
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        if (!gate.tryStart(manual, Prefs.lastUpdateAttempt(app), now)) return
        Prefs.setLastUpdateAttempt(app, now)

        executor.execute {
            try {
                val release = GitHubRelease.fetch(installedVersion(app))
                main.post {
                    Prefs.setAvailableUpdate(app, release?.versionCode)
                    finish(if (release == null) Outcome.UP_TO_DATE else Outcome.AVAILABLE)
                }
            } catch (e: IOException) {
                fail(e)
            } catch (e: JSONException) {
                fail(e)
            }
        }
    }

    fun availableUpdate(context: Context): GitHubRelease? =
        Prefs.availableUpdate(context)
            ?.takeIf { it > installedVersion(context) }
            ?.let(::GitHubRelease)

    private fun fail(error: Exception) {
        Log.w("UpdateChecker", "Could not check for updates: ${error.message}", error)
        main.post { finish(Outcome.FAILED) }
    }

    private fun finish(outcome: Outcome) {
        val userRequested = gate.finish()
        onCompletion?.invoke(Completion(outcome, userRequested))
    }

    @Suppress("DEPRECATION")
    private fun installedVersion(context: Context): Long = PackageInfoCompat.getLongVersionCode(
        context.packageManager.getPackageInfo(context.packageName, 0),
    )
}
