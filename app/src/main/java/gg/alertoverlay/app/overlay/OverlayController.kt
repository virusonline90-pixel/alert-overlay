package gg.alertoverlay.app.overlay

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import androidx.core.content.ContextCompat
import gg.alertoverlay.app.capture.CaptureReport
import gg.alertoverlay.app.overlay.OverlayService.Companion.ACTION_CLOSE
import gg.alertoverlay.app.overlay.OverlayService.Companion.ACTION_HIDE
import gg.alertoverlay.app.overlay.OverlayService.Companion.ACTION_RELOAD
import gg.alertoverlay.app.overlay.OverlayService.Companion.ACTION_RESTORE
import gg.alertoverlay.app.overlay.OverlayService.Companion.ACTION_SHOW
import gg.alertoverlay.app.overlay.OverlayService.Companion.ACTION_START
import gg.alertoverlay.app.overlay.OverlayService.Companion.ACTION_TEST_ALERT
import gg.alertoverlay.app.overlay.OverlayService.Companion.ACTION_TOGGLE_PASSIVE
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Estado observavel do overlay para a UI (a UI nunca fala direto com o WindowManager). */
object OverlayController {

    data class WindowUiState(
        val attached: Boolean = false,
        val visible: Boolean = false,
        val passive: Boolean = false,
        val minimized: Boolean = false,
        val rect: Rect? = null,
        val screenWidth: Int = 0,
        val screenHeight: Int = 0,
        val widgetLoaded: Boolean = false,
        val widgetError: String? = null,
        val retryInSeconds: Int = 0
    )

    data class State(
        val serviceRunning: Boolean = false,
        val windowStates: Map<String, WindowUiState> = emptyMap(),
        val windowAttached: Boolean = false,
        val windowVisible: Boolean = false,
        val passive: Boolean = false,
        val gamingModeActive: Boolean = false,
        val minimized: Boolean = false,
        val widgetLoaded: Boolean = false,
        val widgetError: String? = null,
        val retryInSeconds: Int = 0,
        val overlayRect: Rect? = null,
        val screenWidth: Int = 0,
        val screenHeight: Int = 0,
        val lastCapture: CaptureReport? = null
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    fun update(transform: (State) -> State) = _state.update(transform)

    fun setCaptureReport(report: CaptureReport?) = update { it.copy(lastCapture = report) }

    fun reset() {
        val previous = _state.value
        _state.value = State(lastCapture = previous.lastCapture)
    }
}

/** Envia comandos para o servico em primeiro plano. */
object OverlayCommands {

    private fun intent(context: Context, action: String): Intent =
        Intent(context, OverlayService::class.java).setAction(action)

    private fun send(context: Context, action: String) {
        ContextCompat.startForegroundService(context, intent(context, action))
    }

    fun start(context: Context) = send(context, ACTION_START)
    fun show(context: Context) = send(context, ACTION_SHOW)
    fun hide(context: Context) = send(context, ACTION_HIDE)
    fun reload(context: Context) = send(context, ACTION_RELOAD)
    fun restore(context: Context) = send(context, ACTION_RESTORE)
    fun togglePassive(context: Context) = send(context, ACTION_TOGGLE_PASSIVE)
    fun testAlert(context: Context, windowId: String? = null) {
        val i = intent(context, ACTION_TEST_ALERT)
        if (!windowId.isNullOrBlank()) i.putExtra(EXTRA_WINDOW_ID, windowId)
        ContextCompat.startForegroundService(context, i)
    }

    const val EXTRA_WINDOW_ID = "gg.alertoverlay.app.extra.WINDOW_ID"

    /** Fecha o overlay e encerra o servico em primeiro plano. */
    fun close(context: Context) {
        context.startService(intent(context, ACTION_CLOSE))
    }
}
