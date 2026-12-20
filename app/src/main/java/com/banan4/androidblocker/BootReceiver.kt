package com.banan4.androidblocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.util.Log

/** Restores blocking after a reboot or an app update if it was enabled. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        if (!Prefs.isEnabled(context) || Prefs.blocked(context).isEmpty()) return
        // Only possible if the VPN permission is still granted (prepare() returns null).
        if (VpnService.prepare(context) != null) {
            Prefs.setEnabled(context, false)
            Log.w(TAG, "VPN permission is missing; blocking was not restored")
            return
        }
        try {
            BlockerVpnService.start(context)
        } catch (e: IllegalStateException) {
            // Background start restrictions; Always-on VPN is the reliable fallback.
            Prefs.setEnabled(context, false)
            Log.e(TAG, "Android rejected the VPN service restart", e)
        }
    }

    companion object {
        private const val TAG = "AndroidBlocker"
    }
}
