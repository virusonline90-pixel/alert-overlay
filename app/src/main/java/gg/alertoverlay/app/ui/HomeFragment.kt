package gg.alertoverlay.app.ui

import android.Manifest
import android.content.pm.PackageManager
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
import gg.alertoverlay.app.MainActivity
import gg.alertoverlay.app.R
import gg.alertoverlay.app.overlay.OverlayCommands
import gg.alertoverlay.app.overlay.OverlayController
import gg.alertoverlay.app.storage.GamingCorner
import gg.alertoverlay.app.util.Permissions
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private val vm: MainViewModel by activityViewModels<MainViewModel>()
    private var startAfterPermission = false

    private val overlayPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (startAfterPermission) {
            startAfterPermission = false
            if (Permissions.canDrawOverlays(requireContext())) {
                startOverlay()
            } else {
                toast(getString(R.string.toast_overlay_permission_missing))
            }
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Depois de responder ao dialogo de notificacoes, continua o fluxo
        // (pedir sobreposicao ou iniciar o servico).
        continueStartFlow()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_home, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val statusOverlay = view.findViewById<TextView>(R.id.statusOverlay)
        val statusWidget = view.findViewById<TextView>(R.id.statusWidget)
        val statusConnection = view.findViewById<TextView>(R.id.statusConnection)
        val statusMode = view.findViewById<TextView>(R.id.statusMode)
        val btnToggle = view.findViewById<MaterialButton>(R.id.btnToggle)
        val btnTest = view.findViewById<MaterialButton>(R.id.btnTest)
        val btnShowHide = view.findViewById<MaterialButton>(R.id.btnShowHide)
        val btnReload = view.findViewById<MaterialButton>(R.id.btnReload)
        val lastAlert = view.findViewById<TextView>(R.id.lastAlert)
        val queueInfo = view.findViewById<TextView>(R.id.queueInfo)

        btnToggle.setOnClickListener {
            val st = vm.overlayState.value
            if (st.serviceRunning) {
                OverlayCommands.close(requireContext())
            } else {
                requestStartFlow()
            }
        }
        btnTest.setOnClickListener {
            if (!vm.overlayState.value.serviceRunning) {
                toast(getString(R.string.toast_enable_overlay_first))
            } else {
                OverlayCommands.testAlert(requireContext(), vm.selectedWindowId.value)
            }
        }
        btnShowHide.setOnClickListener {
            if (!vm.overlayState.value.serviceRunning) {
                toast(getString(R.string.toast_enable_overlay_first))
                return@setOnClickListener
            }
            if (vm.overlayState.value.windowVisible) {
                OverlayCommands.hide(requireContext())
            } else {
                OverlayCommands.show(requireContext())
            }
        }
        btnReload.setOnClickListener {
            if (!vm.overlayState.value.serviceRunning) {
                toast(getString(R.string.toast_enable_overlay_first))
            } else {
                OverlayCommands.reload(requireContext())
            }
        }
        view.findViewById<MaterialButton>(R.id.btnGoGaming).setOnClickListener {
            (activity as? MainActivity)?.navigateTo(R.id.nav_gaming)
        }
        view.findViewById<MaterialButton>(R.id.btnGoDiagnostic).setOnClickListener {
            (activity as? MainActivity)?.navigateTo(R.id.nav_system)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.overlayState.collect { st ->
                        val active = st.serviceRunning && st.windowVisible
                        statusOverlay.text = when {
                            active -> getString(R.string.notif_state_active)
                            st.serviceRunning -> getString(R.string.notif_state_hidden)
                            else -> getString(R.string.home_inactive)
                        }
                        val bannerBg = when {
                            active -> R.color.lp_success
                            st.serviceRunning -> R.color.lp_warning
                            else -> R.color.lp_surface_high
                        }
                        val bannerFg = when {
                            active || st.serviceRunning -> R.color.lp_on_accent
                            else -> R.color.lp_on_surface
                        }
                        statusOverlay.setBackgroundColor(ContextCompat.getColor(requireContext(), bannerBg))
                        statusOverlay.setTextColor(ContextCompat.getColor(requireContext(), bannerFg))
                        btnToggle.text = if (st.serviceRunning) getString(R.string.home_disable_overlay) else getString(R.string.home_enable_overlay)
                        btnShowHide.text = if (st.windowVisible) getString(R.string.home_hide) else getString(R.string.home_show)

                        statusWidget.text = when {
                            !st.serviceRunning -> getString(R.string.home_widget_placeholder)
                            st.widgetError != null -> getString(R.string.home_widget_error_fmt, st.widgetError)
                            st.retryInSeconds > 0 -> getString(R.string.home_widget_reconnecting_fmt, st.retryInSeconds)
                            st.widgetLoaded -> getString(R.string.home_widget_loaded)
                            else -> getString(R.string.home_widget_loading)
                        }
                        statusConnection.text = when {
                            !st.serviceRunning -> getString(R.string.home_connection_placeholder)
                            st.widgetError != null -> getString(R.string.home_conn_disconnected)
                            st.widgetLoaded -> getString(R.string.home_conn_connected)
                            else -> getString(R.string.home_conn_connecting)
                        }
                        val nWindows = st.windowStates.size
                        if (nWindows > 1) {
                            statusOverlay.text = if (active) getString(R.string.home_active_windows_fmt, nWindows) else statusOverlay.text
                        }
                        val gs = vm.settings.value.gamingSettings
                        val preferredCorner = gs.corner
                        val yesNo = getString(if (st.passive) R.string.yes else R.string.no)
                        statusMode.text = if (!st.serviceRunning) {
                            getString(R.string.home_mode_placeholder)
                        } else if (st.gamingModeActive) {
                            if (gs.safePlacement) {
                                val cornerLabel = getString(
                                    when (preferredCorner) {
                                        GamingCorner.TOP_START -> R.string.gaming_corner_top_start
                                        GamingCorner.TOP_END -> R.string.gaming_corner_top_end
                                        GamingCorner.BOTTOM_START -> R.string.gaming_corner_bottom_start
                                        GamingCorner.BOTTOM_END -> R.string.gaming_corner_bottom_end
                                    }
                                )
                                getString(R.string.home_mode_gaming_fmt, cornerLabel, yesNo)
                            } else {
                                getString(R.string.home_mode_gaming_simple_fmt, yesNo)
                            }
                        } else {
                            getString(R.string.home_mode_normal_fmt, yesNo)
                        }
                    }
                }
                launch {
                    vm.lastAlert.collect { e ->
                        lastAlert.text = if (e == null) {
                            getString(R.string.home_no_alert_yet)
                        } else {
                            val parts = listOfNotNull(
                                e.name.takeIf { it.isNotBlank() },
                                e.amount.takeIf { it.isNotBlank() },
                                e.message.takeIf { it.isNotBlank() }
                            )
                            val origem = getString(
                                if (e.source == gg.alertoverlay.app.alerts.AlertEvent.Source.TEST) R.string.source_test
                                else R.string.source_widget
                            )
                            getString(R.string.home_last_alert_fmt, origem, parts.joinToString(" · "))
                        }
                    }
                }
                launch {
                    vm.alertQueue.collect {
                        queueInfo.text = getString(R.string.queue_history_fmt, vm.alertQueue.value.size, vm.alertHistory.value.size)
                    }
                }
                launch {
                    vm.alertHistory.collect { hist ->
                        queueInfo.text = getString(R.string.queue_history_fmt, vm.alertQueue.value.size, hist.size)
                    }
                }
            }
        }
    }

    private fun requestStartFlow() {
        val ctx = requireContext()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            // Pede notificacoes primeiro; o callback chama continueStartFlow().
            // Evita abrir duas telas do sistema ao mesmo tempo.
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        continueStartFlow()
    }

    private fun continueStartFlow() {
        val ctx = requireContext()
        if (!Permissions.canDrawOverlays(ctx)) {
            startAfterPermission = true
            toast(getString(R.string.toast_grant_overlay_app))
            runCatching { overlayPermissionLauncher.launch(Permissions.overlaySettingsIntent(ctx)) }
                .onFailure { toast(getString(R.string.toast_cannot_open_overlay_settings)) }
            return
        }
        startOverlay()
    }

    private fun startOverlay() {
        runCatching { OverlayCommands.start(requireContext()) }
            .onFailure { toast(getString(R.string.toast_cannot_start_overlay_fmt, it.message ?: "")) }
    }

    private fun toast(msg: String) {
        if (isAdded) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }
}
