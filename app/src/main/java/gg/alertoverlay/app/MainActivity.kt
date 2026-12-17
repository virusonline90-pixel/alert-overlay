package gg.alertoverlay.app

import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import gg.alertoverlay.app.ui.AlertSettingsFragment
import gg.alertoverlay.app.ui.GamingModeFragment
import gg.alertoverlay.app.ui.HomeFragment
import gg.alertoverlay.app.ui.SystemFragment
import gg.alertoverlay.app.ui.WindowSettingsFragment
import gg.alertoverlay.app.update.UpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : AppCompatActivity() {

    private var updateDialog: AlertDialog? = null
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

        val nav = findViewById<BottomNavigationView>(R.id.bottomNav)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, HomeFragment())
                .commit()
        }
        nav.setOnItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_home -> HomeFragment()
                R.id.nav_window -> WindowSettingsFragment()
                R.id.nav_alerts -> AlertSettingsFragment()
                R.id.nav_gaming -> GamingModeFragment()
                R.id.nav_system -> SystemFragment()
                else -> return@setOnItemSelectedListener false
            }
            supportFragmentManager.beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragmentContainer, fragment)
                .commit()
            true
        }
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
        if (updateDialog?.isShowing == true || checkingUpdate) return
        val now = SystemClock.elapsedRealtime()
        if (lastCheckAt == 0L || now - lastCheckAt >= CHECK_INTERVAL_MS) {
            checkForUpdate()
        }
    }

    override fun onDestroy() {
        downloadJob?.cancel()
        updateDialog?.dismiss()
        updateDialog = null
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
                    showForceUpdateDialog(info)
                }
            } finally {
                checkingUpdate = false
            }
        }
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
            .setTitle("Atualização obrigatória")
            .setView(layout)
            .setCancelable(false)
            .setPositiveButton("Atualizando…", null)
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
        updateMessage?.text = "Baixando a versão ${info.version}…"
        setUpdateAction("Baixando…", false) {}
        downloadJob = lifecycleScope.launch {
            try {
                val file = UpdateManager.download(info, File(cacheDir, "updates")) { pct ->
                    updateDialog?.let {
                        progress?.isIndeterminate = false
                        progress?.progress = pct
                        updateMessage?.text = "Baixando a versão ${info.version}… $pct%"
                    }
                }
                downloadedApk = file
                afterDownloadReady(auto = false)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                updateProgress?.visibility = View.GONE
                updateMessage?.text =
                    "Não foi possível baixar a atualização: ${t.message ?: "erro de rede"}."
                setUpdateAction("Tentar novamente", true) { startDownload() }
            }
        }
    }

    private fun afterDownloadReady(auto: Boolean) {
        val apk = downloadedApk ?: return
        updateProgress?.visibility = View.GONE
        if (!UpdateManager.canInstall(this)) {
            updateMessage?.text =
                "Baixei a versão ${updateInfo?.version}. Para instalar, permita \"Instalar apps desconhecidos\" para o Alert Overlay e volte ao app."
            setUpdateAction("Permitir instalação", true) {
                awaitingInstallPermission = true
                UpdateManager.openInstallPermissionSettings(this)
            }
            return
        }
        updateMessage?.text =
            "Versão ${updateInfo?.version} baixada. Toque em Instalar atualização e confirme no instalador do Android."
        setUpdateAction("Instalar atualização", true) { attemptInstall() }
        if (auto && apk.exists()) attemptInstall()
    }

    private fun attemptInstall() {
        val apk = downloadedApk ?: return
        if (!apk.exists()) {
            updateMessage?.text = "O arquivo baixado não está mais disponível."
            setUpdateAction("Baixar novamente", true) { startDownload() }
            return
        }
        if (!UpdateManager.canInstall(this)) {
            afterDownloadReady(auto = false)
            return
        }
        if (!UpdateManager.install(this, apk)) {
            updateMessage?.text = "Não foi possível abrir o instalador do Android."
            setUpdateAction("Tentar instalar novamente", true) { attemptInstall() }
        }
    }

    fun navigateTo(itemId: Int) {
        val nav = findViewById<BottomNavigationView>(R.id.bottomNav)
        if (nav.selectedItemId != itemId) {
            nav.selectedItemId = itemId
        }
    }

    private companion object {
        const val CHECK_INTERVAL_MS = 60L * 60L * 1000L
    }
}
