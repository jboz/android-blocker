package com.banan4.androidblocker

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.LinearLayoutManager
import com.banan4.androidblocker.databinding.ActivityMainBinding
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private lateinit var adapter: AppAdapter
    private val blocked = mutableSetOf<String>()
    private var allApps: List<AppInfo> = emptyList()
    private val executor = Executors.newSingleThreadExecutor()

    private val vpnPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                BlockerVpnService.start(this)
            } else {
                Prefs.setEnabled(this, false)
                Toast.makeText(this, R.string.vpn_permission_denied, Toast.LENGTH_LONG).show()
                refreshState()
            }
        }

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refreshState()
    }

    private val onUpdateCheckCompleted: (UpdateChecker.Completion) -> Unit = { completion ->
        renderAvailableUpdate()
        if (completion.userRequested) {
            when (completion.outcome) {
                UpdateChecker.Outcome.AVAILABLE -> Unit
                UpdateChecker.Outcome.UP_TO_DATE -> showUpdateMessage(R.string.update_up_to_date)
                UpdateChecker.Outcome.FAILED -> showUpdateMessage(R.string.update_check_failed)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        b = ActivityMainBinding.inflate(layoutInflater)
        val paddingLeft = b.root.paddingLeft
        val paddingTop = b.root.paddingTop
        val paddingRight = b.root.paddingRight
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { view, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            view.updatePadding(
                left = paddingLeft + insets.left,
                top = paddingTop + insets.top,
                right = paddingRight + insets.right,
                bottom = insets.bottom,
            )
            WindowInsetsCompat.CONSUMED
        }
        setContentView(b.root)

        blocked += Prefs.blocked(this)

        adapter = AppAdapter(
            isBlocked = { it in blocked },
            onToggle = { app, checked -> onAppToggled(app, checked) },
            onOpen = ::openApp,
        )
        b.list.layoutManager = LinearLayoutManager(this)
        b.list.adapter = adapter

        b.search.addTextChangedListener { applyFilter() }
        b.showSystem.setOnCheckedChangeListener { _, _ -> applyFilter() }
        b.onlyBlocked.setOnCheckedChangeListener { _, _ -> applyFilter() }
        b.toggle.setOnClickListener { onToggleClicked() }
        b.clearAll.setOnClickListener { clearSelection() }
        b.moreOptions.setOnClickListener { showOptionsMenu() }

        loadApps()
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this, stateReceiver, IntentFilter(BlockerVpnService.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        refreshState()
        UpdateChecker.onCompletion = onUpdateCheckCompleted
        renderAvailableUpdate()
        UpdateChecker.check(this, manual = false)
    }

    override fun onStop() {
        if (UpdateChecker.onCompletion === onUpdateCheckCompleted) UpdateChecker.onCompletion = null
        unregisterReceiver(stateReceiver)
        super.onStop()
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun loadApps() {
        b.progress.visibility = View.VISIBLE
        executor.execute {
            val pm = packageManager
            @Suppress("DEPRECATION")
            val packages: List<PackageInfo> = if (Build.VERSION.SDK_INT >= 33) {
                pm.getInstalledPackages(
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            }
            val apps = packages
                .filter { it.packageName != packageName && it.applicationInfo != null }
                .map { p ->
                    val ai = p.applicationInfo!!
                    AppInfo(
                        packageName = p.packageName,
                        label = ai.loadLabel(pm).toString(),
                        icon = ai.loadIcon(pm),
                        isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                            (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0,
                        usesInternet = p.requestedPermissions
                            ?.contains(Manifest.permission.INTERNET) == true,
                        canOpen = pm.getLaunchIntentForPackage(p.packageName) != null,
                    )
                }
                .sortedBy { it.label.lowercase() }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                allApps = apps
                b.progress.visibility = View.GONE
                applyFilter()
            }
        }
    }

    private fun openApp(app: AppInfo) {
        val intent = packageManager.getLaunchIntentForPackage(app.packageName)
        if (intent != null) {
            try {
                startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                // The app may have changed since the list was loaded.
            } catch (_: SecurityException) {
                // Android can restrict launching apps in managed environments.
            }
        }
        Toast.makeText(this, getString(R.string.open_app_failed, app.label), Toast.LENGTH_SHORT).show()
    }

    private fun showOptionsMenu() {
        PopupMenu(this, b.moreOptions).apply {
            inflate(R.menu.main_options)
            setOnMenuItemClickListener { item ->
                if (item.itemId != R.id.checkForUpdates) return@setOnMenuItemClickListener false
                showUpdateMessage(R.string.update_check_in_progress)
                UpdateChecker.check(this@MainActivity, manual = true)
                true
            }
            show()
        }
    }

    private fun renderAvailableUpdate() {
        val release = UpdateChecker.availableUpdate(this)
        b.updateBanner.visibility = if (release == null) View.GONE else View.VISIBLE
        if (release == null) {
            b.downloadUpdate.setOnClickListener(null)
            return
        }
        b.updateAvailable.text = getString(R.string.update_available, release.versionName)
        b.downloadUpdate.setOnClickListener {
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, release.downloadUrl.toUri())
                        .addCategory(Intent.CATEGORY_BROWSABLE),
                )
            } catch (_: ActivityNotFoundException) {
                showUpdateMessage(R.string.update_download_open_failed)
            } catch (_: SecurityException) {
                showUpdateMessage(R.string.update_download_open_failed)
            }
        }
    }

    private fun showUpdateMessage(message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun applyFilter() {
        val query = b.search.text?.toString()?.trim()?.lowercase().orEmpty()
        val showSystem = b.showSystem.isChecked
        val onlyBlocked = b.onlyBlocked.isChecked
        val filtered = allApps.filter { app ->
            val selected = app.packageName in blocked
            (showSystem || !app.isSystem || selected) &&
                (!onlyBlocked || selected) &&
                (query.isEmpty() || app.label.lowercase().contains(query) ||
                    app.packageName.lowercase().contains(query))
        }
        // Selected apps first, then alphabetical.
        adapter.submit(filtered.sortedByDescending { it.packageName in blocked })
        b.empty.visibility = if (filtered.isEmpty() && allApps.isNotEmpty()) View.VISIBLE else View.GONE
        updateCounter()
    }

    private fun onAppToggled(app: AppInfo, checked: Boolean) {
        if (checked) blocked += app.packageName else blocked -= app.packageName
        Prefs.setBlocked(this, blocked)
        updateCounter()
        if (Prefs.isEnabled(this)) {
            // Re-apply live: restarting the tunnel with the new app list.
            if (blocked.isEmpty()) {
                Prefs.setEnabled(this, false)
                BlockerVpnService.stop(this)
            } else {
                BlockerVpnService.start(this)
            }
            refreshState()
        }
    }

    private fun clearSelection() {
        if (blocked.isEmpty()) return
        blocked.clear()
        Prefs.setBlocked(this, blocked)
        if (Prefs.isEnabled(this)) {
            Prefs.setEnabled(this, false)
            BlockerVpnService.stop(this)
        }
        applyFilter()
        refreshState()
    }

    private fun onToggleClicked() {
        if (Prefs.isEnabled(this) || BlockerVpnService.isRunning) {
            Prefs.setEnabled(this, false)
            BlockerVpnService.stop(this)
            refreshState()
            return
        }
        if (blocked.isEmpty()) {
            Toast.makeText(this, R.string.select_first, Toast.LENGTH_SHORT).show()
            return
        }
        Prefs.setEnabled(this, true)
        val intent = VpnService.prepare(this)
        if (intent != null) vpnPermission.launch(intent) else BlockerVpnService.start(this)
        refreshState()
    }

    private fun updateCounter() {
        b.counter.text = resources.getQuantityString(R.plurals.selected_count, blocked.size, blocked.size)
    }

    private fun refreshState() {
        val on = Prefs.isEnabled(this)
        b.status.text = getString(if (on) R.string.status_on else R.string.status_off)
        b.status.setTextColor(ContextCompat.getColor(this, if (on) R.color.mango else R.color.mint))
        b.toggle.text = getString(if (on) R.string.action_disable else R.string.action_enable)
    }
}
