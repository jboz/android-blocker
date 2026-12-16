package com.julien.coupenet

import android.content.Context

/** Persists the set of blocked package names and whether blocking is enabled. */
object Prefs {
    private const val FILE = "coupenet"
    private const val KEY_BLOCKED = "blocked_packages"
    private const val KEY_ENABLED = "enabled"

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
}
