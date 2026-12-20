package com.banan4.androidblocker

import android.content.Context
import androidx.core.content.edit

object Prefs {
    private const val FILE = "coupenet"
    private const val KEY_BLOCKED = "blocked_packages"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LAST_UPDATE_ATTEMPT = "last_update_attempt"
    private const val KEY_AVAILABLE_UPDATE = "available_update"

    private fun sp(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun blocked(ctx: Context): Set<String> =
        sp(ctx).getStringSet(KEY_BLOCKED, emptySet())!!.toSet()

    fun setBlocked(ctx: Context, packages: Set<String>) {
        sp(ctx).edit().putStringSet(KEY_BLOCKED, HashSet(packages)).apply()
    }

    fun isEnabled(ctx: Context) = sp(ctx).getBoolean(KEY_ENABLED, false)

    fun setEnabled(ctx: Context, enabled: Boolean) {
        sp(ctx).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun lastUpdateAttempt(ctx: Context): Long? =
        sp(ctx).getLong(KEY_LAST_UPDATE_ATTEMPT, 0L).takeIf { it > 0 }

    fun setLastUpdateAttempt(ctx: Context, timestamp: Long) {
        sp(ctx).edit { putLong(KEY_LAST_UPDATE_ATTEMPT, timestamp) }
    }

    fun availableUpdate(ctx: Context): Long? =
        sp(ctx).getLong(KEY_AVAILABLE_UPDATE, 0L).takeIf { it in 1..Int.MAX_VALUE.toLong() }

    fun setAvailableUpdate(ctx: Context, versionCode: Long?) {
        sp(ctx).edit {
            if (versionCode == null) remove(KEY_AVAILABLE_UPDATE)
            else putLong(KEY_AVAILABLE_UPDATE, versionCode)
        }
    }
}
