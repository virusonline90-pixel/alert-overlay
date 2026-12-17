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
                toast("Permissão de sobreposição não concedida.")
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
                toast("Ative o overlay primeiro.")
            } else {
                OverlayCommands.testAlert(requireContext(), vm.selectedWindowId.value)
            }
        }
        btnShowHide.setOnClickListener {
            if (!vm.overlayState.value.serviceRunning) {
                toast("Ative o overlay primeiro.")
                return@setOnClickListener
            }
            val st = vm.overlayState.value
            when {
                st.minimized -> OverlayCommands.restore(requireContext())
                st.windowVisible -> OverlayCommands.hide(requireContext())
                else -> OverlayCommands.show(requireContext())
            }
        }
        btnReload.setOnClickListener {
            if (!vm.overlayState.value.serviceRunning) {
                toast("Ative o overlay primeiro.")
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
                            active -> "Ativo"
                            st.serviceRunning -> "Oculto"
                            else -> "Desativado"
                        }
                        statusOverlay.setTextColor(
                            ContextCompat.getColor(
                                requireContext(),
                                when {
                                    active -> R.color.lp_success
                                    st.serviceRunning -> R.color.lp_warning
                                    else -> R.color.lp_on_surface_variant
                                }
                            )
                        )
                        btnToggle.text = if (st.serviceRunning) "Desativar overlay" else "Ativar overlay"
                        btnShowHide.text = when {
                            st.minimized -> "Restaurar"
                            st.windowVisible -> "Ocultar"
                            else -> "Mostrar"
                        }

                        statusWidget.text = when {
                            !st.serviceRunning -> "Widget: —"
                            st.widgetError != null -> "Widget: erro — ${st.widgetError}"
                            st.retryInSeconds > 0 -> "Widget: reconectando em ${st.retryInSeconds}s"
                            st.widgetLoaded -> "Widget: carregado"
                            else -> "Widget: carregando…"
                        }
                        statusConnection.text = when {
                            !st.serviceRunning -> "Conexão do widget: —"
                            st.widgetError != null -> "Conexão do widget: desconectada"
                            st.widgetLoaded -> "Conexão do widget: conectada"
                            else -> "Conexão do widget: conectando…"
                        }
                        val nWindows = st.windowStates.size
                        if (nWindows > 1) {
                            statusOverlay.text = if (active) "Ativo · $nWindows janelas" else statusOverlay.text
                        }
                        val preferredCorner = vm.settings.value.gamingSettings.corner
                        statusMode.text = if (!st.serviceRunning) {
                            "Modo: —"
                        } else if (st.gamingModeActive) {
                            val cornerLabel = when (preferredCorner) {
                                GamingCorner.TOP_START -> "sup. esq."
                                GamingCorner.TOP_END -> "sup. dir."
                                GamingCorner.BOTTOM_START -> "inf. esq."
                                GamingCorner.BOTTOM_END -> "inf. dir."
                            }
                            "Modo: Gaming · canto preferido ${cornerLabel} · passivo=${if (st.passive) "sim" else "não"}"
                        } else {
                            "Modo: Normal · passivo=${if (st.passive) "sim" else "não"}"
                        }
                    }
                }
                launch {
                    vm.lastAlert.collect { e ->
                        lastAlert.text = if (e == null) {
                            "Nenhum alerta ainda. O widget só desenha o cartão quando chega um alerta — use Testar alerta."
                        } else {
                            val parts = listOfNotNull(
                                e.name.takeIf { it.isNotBlank() },
                                e.amount.takeIf { it.isNotBlank() },
                                e.message.takeIf { it.isNotBlank() }
                            )
                            val origem = if (e.source == gg.alertoverlay.app.alerts.AlertEvent.Source.TEST) "teste" else "widget"
                            "Último (${origem}): " + parts.joinToString(" · ")
                        }
                    }
                }
                launch {
                    vm.alertQueue.collect {
                        queueInfo.text = "Fila: ${vm.alertQueue.value.size} · Histórico: ${vm.alertHistory.value.size}"
                    }
                }
                launch {
                    vm.alertHistory.collect { hist ->
                        queueInfo.text = "Fila: ${vm.alertQueue.value.size} · Histórico: ${hist.size}"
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
            toast("Conceda a permissão de sobreposição para o Alert Overlay.")
            runCatching { overlayPermissionLauncher.launch(Permissions.overlaySettingsIntent(ctx)) }
                .onFailure { toast("Não foi possível abrir as configurações de sobreposição.") }
            return
        }
        startOverlay()
    }

    private fun startOverlay() {
        runCatching { OverlayCommands.start(requireContext()) }
            .onFailure { toast("Não foi possível iniciar o overlay: ${it.message}") }
    }

    private fun toast(msg: String) {
        if (isAdded) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }
}
