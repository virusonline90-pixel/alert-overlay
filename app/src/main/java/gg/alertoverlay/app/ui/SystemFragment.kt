package gg.alertoverlay.app.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import gg.alertoverlay.app.R
import gg.alertoverlay.app.capture.CaptureDiagnosticService
import gg.alertoverlay.app.capture.CaptureReport
import gg.alertoverlay.app.util.Permissions
import kotlinx.coroutines.launch

class SystemFragment : Fragment() {

    private val vm: MainViewModel by activityViewModels<MainViewModel>()
    private var syncing = false

    private val overlaySettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refreshPermissions() }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshPermissions() }

    private val batterySettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refreshPermissions() }

    private val captureConsentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            CaptureDiagnosticService.start(requireContext(), result.resultCode, data)
        } else {
            toast("Consentimento de captura não concedido.")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_system, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<MaterialButton>(R.id.btnOverlayPerm).setOnClickListener {
            runCatching { overlaySettingsLauncher.launch(Permissions.overlaySettingsIntent(requireContext())) }
                .onFailure { toast("Não foi possível abrir as configurações de sobreposição.") }
        }
        view.findViewById<MaterialButton>(R.id.btnNotifPerm).setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                runCatching {
                    startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, requireContext().packageName))
                }
            }
        }
        view.findViewById<MaterialButton>(R.id.btnBattery).setOnClickListener {
            runCatching { batterySettingsLauncher.launch(Permissions.batterySettingsIntent()) }
                .onFailure {
                    runCatching { batterySettingsLauncher.launch(Permissions.appDetailsIntent(requireContext())) }
                        .onFailure { toast("Não foi possível abrir as configurações de bateria.") }
                }
        }

        val switchAutoStart = view.findViewById<MaterialSwitch>(R.id.switchAutoStart)
        switchAutoStart.setOnCheckedChangeListener { _, c ->
            if (!syncing) vm.updateSystem { it.copy(autoStart = c) }
        }

        val btnCapture = view.findViewById<MaterialButton>(R.id.btnCaptureTest)
        val txtResult = view.findViewById<TextView>(R.id.txtCaptureResult)
        val txtDetail = view.findViewById<TextView>(R.id.txtCaptureDetail)
        val btnCopy = view.findViewById<MaterialButton>(R.id.btnCopyReport)

        btnCapture.setOnClickListener {
            val st = vm.overlayState.value
            if (!st.serviceRunning || !st.windowVisible) {
                toast("Ative o overlay e deixe-o visível antes do teste de captura.")
                return@setOnClickListener
            }
            val mpm = requireContext()
                .getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            runCatching { captureConsentLauncher.launch(mpm.createScreenCaptureIntent()) }
                .onFailure { toast("Não foi possível solicitar a captura de tela.") }
        }

        btnCopy.setOnClickListener {
            val report = vm.overlayState.value.lastCapture
            if (report == null) {
                toast("Nenhum relatório para copiar.")
            } else {
                val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Alert Overlay capture report", report.toText()))
                toast("Relatório copiado.")
            }
        }

        val txtTwitch = view.findViewById<TextView>(R.id.txtTwitchStatus)
        val twitchInstalled = vm.isTwitchInstalled()
        val mlbbInstalled = vm.isMlbbInstalled()
        txtTwitch.text = buildString {
            append(if (twitchInstalled) "App da Twitch: instalado." else "App da Twitch: não encontrado neste aparelho.")
            append("\n")
            append(if (mlbbInstalled) "Mobile Legends: Bang Bang: instalado." else "Mobile Legends: Bang Bang: não encontrado.")
            append("\nA compatibilidade real com a transmissão da Twitch só pode ser confirmada por um teste de transmissão (veja o roteiro abaixo).")
        }

        val txtAppInfo = view.findViewById<TextView>(R.id.txtAppInfo)
        val version = runCatching {
            requireContext().packageManager.getPackageInfo(requireContext().packageName, 0).versionName
        }.getOrNull() ?: "1.0.0"
        txtAppInfo.text = "Alert Overlay $version · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.SUPPORTED_ABIS.firstOrNull() ?: "?"}"

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.overlayState.collect { st ->
                        val r = st.lastCapture
                        if (r == null) {
                            txtResult.text = "Nenhum teste executado ainda."
                            txtDetail.text = ""
                        } else {
                            txtResult.text = "${r.verdictLabel}\n${r.message}"
                            txtDetail.text = renderDetail(r)
                        }
                    }
                }
                launch {
                    vm.settings.collect { s ->
                        syncing = true
                        switchAutoStart.isChecked = s.system.autoStart
                        syncing = false
                    }
                }
            }
        }
    }

    private fun renderDetail(r: CaptureReport): String = buildString {
        append("Tela: ${r.width}×${r.height} px · Overlay: ${r.overlayRect ?: "n/d"}\n")
        append("Alteração dentro do overlay: ${"%.2f".format(r.changedInsideOverlay * 100)}% · fora: ${"%.2f".format(r.changedOutsideOverlay * 100)}%\n")
        if (r.frameAFile != null) append("Quadro A: ${r.frameAFile}\n")
        if (r.frameBFile != null) append("Quadro B: ${r.frameBFile}\n")
        if (r.reportFile != null) append("Relatório: ${r.reportFile}")
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    private fun refreshPermissions() {
        val v = view ?: return
        val ctx = requireContext()
        val overlayOk = Permissions.canDrawOverlays(ctx)
        v.findViewById<TextView>(R.id.txtOverlayPerm).text =
            "Sobreposição (SYSTEM_ALERT_WINDOW): ${if (overlayOk) "concedida" else "não concedida"}"
        v.findViewById<MaterialButton>(R.id.btnOverlayPerm).text =
            if (overlayOk) "Gerenciar permissão de sobreposição" else "Conceder sobreposição"
        val notifOk = Permissions.areNotificationsEnabled(ctx)
        v.findViewById<TextView>(R.id.txtNotifPerm).text =
            "Notificações do serviço: ${if (notifOk) "habilitadas" else "desabilitadas"}"
        val batteryOk = Permissions.isIgnoringBatteryOptimizations(ctx)
        v.findViewById<TextView>(R.id.txtBattery).text =
            "Otimização de bateria: ${if (batteryOk) "desativada para o app" else "ativa (pode encerrar o overlay em segundo plano)"}"
    }

    private fun toast(msg: String) {
        if (isAdded) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }
}
