package com.banan4.androidblocker

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.FileInputStream
import java.io.IOException

/**
 * Local "black hole" VPN: only the selected apps are routed into the tunnel,
 * and every packet they send is read and discarded. Nothing leaves the phone,
 * and apps that are not selected keep their normal connection.
 */
class BlockerVpnService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private var drainThread: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTunnel()
            stopSelf()
            return START_NOT_STICKY
        }
        // ACTION_START, always-on VPN (action "android.net.VpnService") or a restart.
        return if (startTunnel()) START_STICKY else {
            stopSelf()
            START_NOT_STICKY
        }
    }

    override fun onRevoke() {
        // Another VPN took over or the user disconnected us from system settings.
        Prefs.setEnabled(this, false)
        stopTunnel()
        notifyState(false)
        stopSelf()
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }

    @Synchronized
    private fun startTunnel(): Boolean {
        val packages = Prefs.blocked(this).filter { it != packageName }
        val builder = Builder()
            .setSession(getString(R.string.app_name))
            .addAddress("10.111.222.1", 32)
            .addRoute("0.0.0.0", 0)
            .addAddress("fd00:111:222::1", 128)
            .addRoute("::", 0)
            .addDnsServer("10.111.222.2")
            .setBlocking(true)

        var added = 0
        for (pkg in packages) {
            try {
                builder.addAllowedApplication(pkg)
                added++
            } catch (e: PackageManager.NameNotFoundException) {
                Log.w(TAG, "App not installed anymore: $pkg")
            }
        }
        // Without any allowed app the VPN would capture EVERY app: never do that.
        if (added == 0) {
            Log.i(TAG, "No app selected, tunnel not started")
            stopTunnel()
            Prefs.setEnabled(this, false)
            notifyState(false)
            return false
        }

        val newTun = try {
            builder.establish()
        } catch (e: Exception) {
            Log.e(TAG, "establish() failed", e)
            null
        }
        if (newTun == null) {
            // VPN permission was not granted (or was revoked).
            Prefs.setEnabled(this, false)
            notifyState(false)
            return false
        }

        // Swap the tunnel: the new interface replaces the old one atomically.
        val old = tun
        tun = newTun
        drainThread?.interrupt()
        drainThread = Thread({ drain(newTun) }, "android-blocker-drain").apply { start() }
        try { old?.close() } catch (_: IOException) {}

        Prefs.setEnabled(this, true)
        notifyState(true)
        Log.i(TAG, "Blocking $added app(s)")
        return true
    }

    /** Reads and drops every packet so the blocked apps simply get no answer. */
    private fun drain(fd: ParcelFileDescriptor) {
        val buffer = ByteArray(32767)
        try {
            FileInputStream(fd.fileDescriptor).use { input ->
                while (!Thread.currentThread().isInterrupted) {
                    if (input.read(buffer) < 0) break
                }
            }
        } catch (_: IOException) {
            // Tunnel closed.
        }
    }

    @Synchronized
    private fun stopTunnel() {
        drainThread?.interrupt()
        drainThread = null
        try { tun?.close() } catch (_: IOException) {}
        tun = null
    }

    private fun notifyState(running: Boolean) {
        isRunning = running
        sendBroadcast(Intent(ACTION_STATE_CHANGED).setPackage(packageName))
    }

    companion object {
        private const val TAG = "AndroidBlocker"
        const val ACTION_START = "com.banan4.androidblocker.START"
        const val ACTION_STOP = "com.banan4.androidblocker.STOP"
        const val ACTION_STATE_CHANGED = "com.banan4.androidblocker.STATE_CHANGED"

        @Volatile
        var isRunning = false
            private set

        fun start(ctx: Context) {
            ctx.startService(Intent(ctx, BlockerVpnService::class.java).setAction(ACTION_START))
        }

        fun stop(ctx: Context) {
            ctx.startService(Intent(ctx, BlockerVpnService::class.java).setAction(ACTION_STOP))
        }
    }
}
