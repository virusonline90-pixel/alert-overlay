package gg.alertoverlay.app

import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.navigation.NavigationView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import gg.alertoverlay.app.ui.AlertSettingsFragment
import gg.alertoverlay.app.ui.GamingModeFragment
import gg.alertoverlay.app.ui.HomeFragment
import gg.alertoverlay.app.ui.SystemFragment
import gg.alertoverlay.app.ui.WindowSettingsFragment
import gg.alertoverlay.app.stream.TwitchStreamController
import gg.alertoverlay.app.stream.TwitchStreamStatus
import gg.alertoverlay.app.stream.TwitchStreamStore
import gg.alertoverlay.app.update.UpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : AppCompatActivity() {

    private var updateDialog: AlertDialog? = null
    private var updateWarningDialog: AlertDialog? = null
    private var updateMessage: TextView? = null
    private var updateProgress: ProgressBar? = null
    private var updateButton: Button? = null
    private var updateInfo: UpdateManager.UpdateInfo? = null
    private var downloadedApk: File? = null
    private var downloadJob: Job? = null
    private var checkingUpdate = false
    private var lastCheckAt = 0L
    private var awaitingInstallPermission = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        lifecycleScope.launch {
            TwitchStreamController.state.collect { st ->
                val keepOn = st.status == TwitchStreamStatus.LIVE &&
                    TwitchStreamStore.load(this@MainActivity).keepScreenOn
                if (keepOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }

        val drawer = findViewById<DrawerLayout>(R.id.drawer_layout)
        val nav = findViewById<NavigationView>(R.id.nav_view)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, HomeFragment())
                .commit()
        }
        nav.setNavigationItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_home -> HomeFragment()
                R.id.nav_window -> WindowSettingsFragment()
                R.id.nav_alerts -> AlertSettingsFragment()
                R.id.nav_gaming -> GamingModeFragment()
                R.id.nav_system -> SystemFragment()
                else -> return@setNavigationItemSelectedListener false
            }
            supportFragmentManager.beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragment_container, fragment)
                .commit()
            drawer.closeDrawer(GravityCompat.START)
            true
        }

        findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbar)
            ?.setNavigationOnClickListener { drawer.openDrawer(GravityCompat.START) }

        // Voltar fecha o menu lateral antes de sair da tela.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (drawer.isDrawerOpen(GravityCompat.START)) {
                    drawer.closeDrawer(GravityCompat.START)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        if (awaitingInstallPermission) {
            if (UpdateManager.canInstall(this)) {
                awaitingInstallPermission = false
                if (downloadedApk != null) afterDownloadReady(auto = true)
            }
            return
        }
        if (updateDialog?.isShowing == true || updateWarningDialog?.isShowing == true || checkingUpdate) return
        val now = SystemClock.elapsedRealtime()
        if (lastCheckAt == 0L || now - lastCheckAt >= CHECK_INTERVAL_MS) {
            checkForUpdate()
        }
    }

    override fun onDestroy() {
        downloadJob?.cancel()
        updateDialog?.dismiss()
        updateDialog = null
        updateWarningDialog?.dismiss()
        updateWarningDialog = null
        super.onDestroy()
    }

    private fun checkForUpdate() {
        lastCheckAt = SystemClock.elapsedRealtime()
        checkingUpdate = true
        lifecycleScope.launch {
            try {
                val info = UpdateManager.fetchLatest()
                val current = runCatching {
                    packageManager.getPackageInfo(packageName, 0).versionName
                }.getOrNull()
                if (info != null && UpdateManager.isNewer(info.version, current)) {
                    handleAvailableUpdate(info)
                }
            } finally {
                checkingUpdate = false
            }
        }
    }

    private fun handleAvailableUpdate(info: UpdateManager.UpdateInfo) {
        val prefs = getSharedPreferences("update_grace", MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val savedVersion = prefs.getString("version", null)
        val firstSeen = if (savedVersion == info.version) {
            prefs.getLong("first_seen", 0L).takeIf { it > 0L } ?: now.also { saveGraceStart(prefs, info.version, it) }
        } else {
            saveGraceStart(prefs, info.version, now)
            now
        }
        val elapsed = now - firstSeen
        if (elapsed >= GRACE_MS) {
            showForceUpdateDialog(info)
        } else {
            val days = ((GRACE_MS - elapsed + DAY_MS - 1L) / DAY_MS).toInt().coerceAtLeast(1)
            showUpdateWarning(info, days)
        }
    }

    private fun saveGraceStart(prefs: android.content.SharedPreferences, version: String, at: Long) {
        prefs.edit().putString("version", version).putLong("first_seen", at).apply()
    }

    private fun showUpdateWarning(info: UpdateManager.UpdateInfo, days: Int) {
        if (updateWarningDialog?.isShowing == true || updateDialog?.isShowing == true) return
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.update_available_title)
            .setMessage(getString(R.string.update_available_msg, info.version, days))
            .setPositiveButton(R.string.update_now) { _, _ -> showForceUpdateDialog(info) }
            .setNegativeButton(R.string.update_later, null)
            .create()
        dialog.setOnDismissListener { updateWarningDialog = null }
        updateWarningDialog = dialog
        dialog.show()
    }

    private fun showForceUpdateDialog(info: UpdateManager.UpdateInfo) {
        if (updateDialog?.isShowing == true) return
        updateInfo = info
        val density = resources.displayMetrics.density
        val pad = (20 * density).toInt()
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, (8 * density).toInt(), pad, 0)
        }
        val message = TextView(this).apply {
            textSize = 14f
            setTextColor(getColor(R.color.lp_on_surface_variant))
        }
        val progress = ProgressBar(
            this,
            null,
            android.R.attr.progressBarStyleHorizontal
        ).apply {
            max = 100
            isIndeterminate = true
            visibility = View.GONE
        }
        layout.addView(message)
        if (info.body.isNotBlank()) {
            val notesTitle = TextView(this).apply {
                text = getString(R.string.update_notes_title)
                textSize = 13f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(getColor(R.color.lp_on_surface_variant))
                setPadding(0, (12 * density).toInt(), 0, (4 * density).toInt())
            }
            val notes = TextView(this).apply {
                text = info.body.take(6000)
                textSize = 12f
                setTextColor(getColor(R.color.lp_on_surface_variant))
            }
            val notesScroll = ScrollView(this).apply {
                addView(notes)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    (160 * density).toInt()
                )
            }
            layout.addView(notesTitle)
            layout.addView(notesScroll)
        }
        layout.addView(
            progress,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * density).toInt() }
        )
        updateMessage = message
        updateProgress = progress

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.update_title)
            .setView(layout)
            .setCancelable(false)
            .setPositiveButton(R.string.update_downloading_wait, null)
            .create()
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnShowListener {
            updateButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        }
        updateDialog = dialog
        dialog.show()
        startDownload()
    }

    private fun setUpdateAction(label: String, enabled: Boolean, action: () -> Unit) {
        val button = updateButton ?: return
        button.text = label
        button.isEnabled = enabled
        button.setOnClickListener { action() }
    }

    private fun startDownload() {
        val info = updateInfo ?: return
        downloadedApk = null
        downloadJob?.cancel()
        val progress = updateProgress
        progress?.visibility = View.VISIBLE
        progress?.isIndeterminate = true
        progress?.progress = 0
        updateMessage?.text = getString(R.string.update_downloading_version, info.version)
        setUpdateAction(getString(R.string.update_downloading_wait), false) {}
        downloadJob = lifecycleScope.launch {
            try {
                val file = UpdateManager.download(this@MainActivity, info, File(cacheDir, "updates")) { pct ->
                    updateDialog?.let {
                        progress?.isIndeterminate = false
                        progress?.progress = pct
                        updateMessage?.text = getString(R.string.update_downloading_version_pct, info.version, pct)
                    }
                }
                downloadedApk = file
                afterDownloadReady(auto = false)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                updateProgress?.visibility = View.GONE
                updateMessage?.text = getString(
                    R.string.update_error_fmt,
                    t.message ?: getString(R.string.update_error_network)
                )
                setUpdateAction(getString(R.string.overlay_retry), true) { startDownload() }
            }
        }
    }

    private fun afterDownloadReady(auto: Boolean) {
        val apk = downloadedApk ?: return
        updateProgress?.visibility = View.GONE
        if (!UpdateManager.canInstall(this)) {
            updateMessage?.text = getString(R.string.update_permission_msg, updateInfo?.version)
            setUpdateAction(getString(R.string.update_button_allow), true) {
                awaitingInstallPermission = true
                UpdateManager.openInstallPermissionSettings(this)
            }
            return
        }
        updateMessage?.text = getString(R.string.update_ready_msg, updateInfo?.version)
        setUpdateAction(getString(R.string.update_button_install), true) { attemptInstall() }
        if (auto && apk.exists()) attemptInstall()
    }

    private fun attemptInstall() {
        val apk = downloadedApk ?: return
        if (!apk.exists()) {
            updateMessage?.text = getString(R.string.update_file_missing)
            setUpdateAction(getString(R.string.update_button_redownload), true) { startDownload() }
            return
        }
        if (!UpdateManager.canInstall(this)) {
            afterDownloadReady(auto = false)
            return
        }
        if (!UpdateManager.install(this, apk)) {
            updateMessage?.text = getString(R.string.update_installer_failed)
            setUpdateAction(getString(R.string.update_button_retry_install), true) { attemptInstall() }
        }
    }

    fun navigateTo(itemId: Int) {
        val fragment: Fragment = when (itemId) {
            R.id.nav_home -> HomeFragment()
            R.id.nav_window -> WindowSettingsFragment()
            R.id.nav_alerts -> AlertSettingsFragment()
            R.id.nav_gaming -> GamingModeFragment()
            R.id.nav_system -> SystemFragment()
            else -> return
        }
        findViewById<NavigationView>(R.id.nav_view)?.setCheckedItem(itemId)
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
            .replace(R.id.fragment_container, fragment)
            .commit()
        findViewById<DrawerLayout>(R.id.drawer_layout)?.closeDrawers()
    }

    private companion object {
        const val CHECK_INTERVAL_MS = 60L * 60L * 1000L
        /** Prazo de aviso antes de bloquear. Ajuste aqui (2 dias por padrao). */
        const val GRACE_DAYS = 2L
        const val DAY_MS = 24L * 60L * 60L * 1000L
        const val GRACE_MS = GRACE_DAYS * DAY_MS
    }
}
