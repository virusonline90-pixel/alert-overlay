package gg.alertoverlay.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import gg.alertoverlay.app.AlertOverlayApp
import gg.alertoverlay.app.MainActivity
import gg.alertoverlay.app.R
import gg.alertoverlay.app.alerts.AlertCenter
import gg.alertoverlay.app.alerts.AlertEvent
import gg.alertoverlay.app.alerts.AlertPresenter
import gg.alertoverlay.app.alerts.AlertSound
import gg.alertoverlay.app.storage.AlertSettings
import gg.alertoverlay.app.storage.AppSettings
import gg.alertoverlay.app.storage.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Servico em primeiro plano que mantem ate MAX_WINDOWS janelas flutuantes,
 * cada uma com URL, configuracao e estilo de alerta proprios.
 *
 * Tipo do FGS: specialUse (declarado no manifesto com subtipo). No Android 14
 * um FGS sem tipo e' encerrado pelo sistema.
 */
class OverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var repository: SettingsRepository
    private val managers = LinkedHashMap<String, OverlayWindowManager>()
    private val states = LinkedHashMap<String, OverlayController.WindowUiState>()
    private lateinit var sound: AlertSound
    private lateinit var presenter: AlertPresenter

    private var settings: AppSettings = AppSettings()
    private var ready = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "onCreate")
        repository = (application as AlertOverlayApp).repository
        AlertCenter.init(this)
        createChannel()
        try {
            startAsForeground()
        } catch (t: Throwable) {
            Log.e(TAG, "falha ao entrar em primeiro plano", t)
            stopSelf()
            return
        }
        OverlayController.update { it.copy(serviceRunning = true) }

        sound = AlertSound(this)
        presenter = AlertPresenter(
            scope = scope,
            sound = sound,
            hostProvider = { id ->
                managers[id] ?: managers.values.firstOrNull()
            },
            styleProvider = { id ->
                val s = settings
                (s.windows.firstOrNull { it.id == id } ?: s.windows.firstOrNull())?.alerts
                    ?: AlertSettings()
            },
            durationProvider = { id ->
                if (settings.gamingSettings.enabled) {
                    settings.gamingSettings.alertDurationMs
                } else {
                    val s = settings
                    (s.windows.firstOrNull { it.id == id } ?: s.windows.firstOrNull())
                        ?.alerts?.durationMs ?: 6000
                }
            },
            reduceMotionProvider = {
                settings.gamingSettings.enabled && settings.gamingSettings.reduceMotion
            }
        )

        scope.launch {
            repository.settings.collect { s -> onSettings(s) }
        }

        // Atualiza a notificacao quando o estado muda.
        scope.launch {
            combine(OverlayController.state, repository.settings) { st, s -> st to s }
                .distinctUntilChanged { a, b ->
                    val sa = a.first
                    val sb = b.first
                    sa.windowVisible == sb.windowVisible &&
                        sa.minimized == sb.minimized &&
                        sa.gamingModeActive == sb.gamingModeActive &&
                        sa.widgetError == sb.widgetError &&
                        sa.widgetLoaded == sb.widgetLoaded &&
                        sa.retryInSeconds == sb.retryInSeconds &&
                        a.second.gamingSettings.enabled == b.second.gamingSettings.enabled
                }
                .collect { (state, s) ->
                    if (ready) updateNotification(state, s.gamingSettings.enabled)
                }
        }
    }

    private fun onSettings(s: AppSettings) {
        settings = s
        val firstAlerts = s.windows.firstOrNull()?.alerts ?: AlertSettings()
        AlertCenter.setLimits(firstAlerts.historyLimit, firstAlerts.queueLimit)

        val ids = s.windows.map { it.id }.toSet()
        // Remove gerenciadores de janelas excluidas.
        managers.keys.filter { it !in ids }.forEach { id ->
            val m = managers.remove(id)
            states.remove(id)
            m?.detach()
        }
        for (w in s.windows) {
            var m = managers[w.id]
            if (m == null) {
                m = OverlayWindowManager(this, WindowHost(w.id), w.id)
                managers[w.id] = m
                states.putIfAbsent(w.id, OverlayController.WindowUiState())
            }
            m.updateWindow(w.url, w.config, s.gamingSettings.enabled, s.gamingSettings, w.alerts)
        }
        syncController()

        if (!ready) {
            ready = true
            if (!Settings.canDrawOverlays(this)) {
                OverlayController.update {
                    it.copy(
                        serviceRunning = false,
                        windowAttached = false,
                        widgetError = "Permissao de sobreposicao nao concedida."
                    )
                }
                stopSelf()
                return
            }
            AlertCenter.setPresenter { presenter.onAlertQueued() }
            managers.values.forEach { it.attach() }
            if (managers.values.none { it.isAttached }) {
                OverlayController.update {
                    it.copy(
                        serviceRunning = false,
                        windowAttached = false,
                        widgetError = "Nao foi possivel anexar nenhuma janela flutuante."
                    )
                }
                stopSelf()
            }
        }
    }

    private inner class WindowHost(val id: String) : OverlayWindowManager.Host {
        override fun onRequestReload() {
            managers[id]?.reloadWidget()
        }

        override fun onRequestClose() {
            closeWindow(id)
        }

        override fun onRequestToggleLock() {
            scope.launch {
                repository.updateWindowConfig(id) { it.copy(locked = !it.locked) }
            }
        }

        override fun onRequestMinimize() {
            managers[id]?.minimize()
        }

        override fun onRequestRestore() {
            managers[id]?.restoreFromMinimize()
        }

        override fun onRequestHide() {
            updateWindowVisible(id, false)
        }

        override fun onWebAlert(event: AlertEvent) {
            AlertCenter.submit(event.copy(windowId = id), present = true)
        }

        override fun onGeometrySaved(gaming: Boolean, x: Int, y: Int, widthDp: Int, heightDp: Int) {
            scope.launch { repository.saveGeometry(id, x, y, widthDp, heightDp) }
        }

        override fun onAttachError(message: String) {
            updateWindowState(id) { it.copy(widgetError = message) }
            OverlayController.update { it.copy(widgetError = message) }
        }

        override fun onWidgetLoaded() {
            updateWindowState(id) { it.copy(widgetLoaded = true, widgetError = null, retryInSeconds = 0) }
            managers[id]?.hideError()
        }

        override fun onWidgetReady(url: String) {
            Log.i(TAG, "janela $id pronta: $url")
            updateWindowState(id) { it.copy(widgetLoaded = true, widgetError = null, retryInSeconds = 0) }
            managers[id]?.hideError()
        }

        override fun onWidgetError(message: String) {
            updateWindowState(id) { it.copy(widgetLoaded = false, widgetError = message) }
            managers[id]?.showError(message)
        }

        override fun onWidgetRetry(seconds: Int) {
            updateWindowState(id) { it.copy(retryInSeconds = seconds) }
            managers[id]?.setRetryCountdown(seconds)
        }

        override fun onBlockedNavigation(url: String) {
            Log.i(TAG, "navegacao externa bloqueada na janela $id: $url")
        }

        override fun onWindowState(state: OverlayController.WindowUiState) {
            if (!managers.containsKey(id)) return
            val old = states[id] ?: OverlayController.WindowUiState()
            states[id] = state.copy(
                widgetLoaded = old.widgetLoaded,
                widgetError = old.widgetError,
                retryInSeconds = old.retryInSeconds
            )
            syncController()
        }
    }

    private fun updateWindowState(
        id: String,
        transform: (OverlayController.WindowUiState) -> OverlayController.WindowUiState
    ) {
        if (!managers.containsKey(id)) return
        val old = states[id] ?: OverlayController.WindowUiState()
        states[id] = transform(old)
        syncController()
    }

    /** Consolida o estado de todas as janelas no [OverlayController]. */
    private fun syncController() {
        val active = states.filterKeys { managers.containsKey(it) }
        val anyAttached = active.values.any { it.attached }
        val anyVisible = active.values.any { it.visible }
        val firstState = active.values.firstOrNull { it.screenWidth > 0 }
        OverlayController.update {
            it.copy(
                serviceRunning = true,
                windowStates = active.toMap(),
                windowAttached = anyAttached,
                windowVisible = anyVisible,
                passive = active.isNotEmpty() && active.values.all { w -> w.passive },
                gamingModeActive = settings.gamingSettings.enabled,
                minimized = active.isNotEmpty() && active.values.all { w -> w.minimized },
                widgetLoaded = active.isNotEmpty() && active.values.all { w -> w.widgetLoaded },
                widgetError = active.values.firstNotNullOfOrNull { w -> w.widgetError },
                retryInSeconds = active.values.maxOfOrNull { w -> w.retryInSeconds } ?: 0,
                overlayRect = active.values.firstNotNullOfOrNull { w -> w.rect },
                screenWidth = firstState?.screenWidth ?: it.screenWidth,
                screenHeight = firstState?.screenHeight ?: it.screenHeight
            )
        }
    }

    private fun closeWindow(id: String) {
        if (managers.size <= 1) {
            stopSelf()
            return
        }
        scope.launch {
            repository.update { s -> s.copy(windows = s.windows.filter { it.id != id }) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CLOSE -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SHOW -> updateVisible(true)
            ACTION_HIDE -> updateVisible(false)
            ACTION_RESTORE -> {
                updateVisible(true)
                managers.values.forEach { it.restoreFromMinimize() }
            }
            ACTION_RELOAD -> managers.values.forEach { it.reloadWidget() }
            ACTION_TOGGLE_PASSIVE -> scope.launch {
                repository.update { s ->
                    val target = !(s.windows.firstOrNull()?.config?.passive ?: false)
                    s.copy(
                        windows = s.windows.map { w ->
                            w.copy(config = w.config.copy(passive = target))
                        }
                    )
                }
            }
            ACTION_TEST_ALERT -> triggerTestAlert(intent.getStringExtra(OverlayCommands.EXTRA_WINDOW_ID))
            ACTION_START, null -> Unit
        }
        return START_STICKY
    }

    private fun triggerTestAlert(windowId: String?) {
        scope.launch {
            val s = settings
            val target = windowId?.takeIf { id -> s.windows.any { it.id == id } }
                ?: s.windows.firstOrNull()?.id
                ?: return@launch
            // Garante que a janela escolhida esteja visivel para o alerta.
            if (s.windows.firstOrNull { it.id == target }?.config?.visible == false) {
                repository.updateWindowConfig(target) { it.copy(visible = true) }
            }
            AlertCenter.submit(
                AlertEvent(
                    name = "Jogador de Teste",
                    amount = "R$ 25,00",
                    message = "Alerta nativo de teste (nao e' um alerta real do site)",
                    source = AlertEvent.Source.TEST,
                    windowId = target
                ),
                present = true
            )
        }
    }

    private fun updateVisible(visible: Boolean) {
        scope.launch {
            repository.update { s ->
                s.copy(
                    windows = s.windows.map { w ->
                        w.copy(config = w.config.copy(visible = visible))
                    }
                )
            }
        }
    }

    private fun updateWindowVisible(id: String, visible: Boolean) {
        scope.launch {
            repository.updateWindowConfig(id) { it.copy(visible = visible) }
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        managers.values.forEach { it.onConfigurationChanged() }
    }

    override fun onDestroy() {
        Log.i(TAG, "onDestroy")
        AlertCenter.setPresenter(null)
        if (::presenter.isInitialized) presenter.clearActive()
        AlertCenter.clearQueue()
        managers.values.forEach { runCatching { it.detach() } }
        managers.clear()
        states.clear()
        if (::sound.isInitialized) sound.release()
        OverlayController.reset()
        scope.cancel()
        super.onDestroy()
    }

    // --------------------------------------------------------- notificacao

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Overlay de alertas",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Servico em primeiro plano do overlay"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun startAsForeground() {
        val notif = buildNotification(
            visible = true,
            minimized = false,
            gaming = false,
            windows = 1,
            widgetLoaded = false,
            widgetError = null
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun updateNotification(state: OverlayController.State, gaming: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = buildNotification(
            visible = state.windowVisible,
            minimized = state.minimized,
            gaming = gaming,
            windows = state.windowStates.size.coerceAtLeast(1),
            widgetLoaded = state.widgetLoaded,
            widgetError = state.widgetError
        )
        runCatching { nm.notify(NOTIF_ID, notif) }
    }

    private fun buildNotification(
        visible: Boolean,
        minimized: Boolean,
        gaming: Boolean,
        windows: Int,
        widgetLoaded: Boolean,
        widgetError: String?
    ): Notification {
        val contentIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        fun servicePending(requestCode: Int, action: String): PendingIntent =
            PendingIntent.getService(
                this,
                requestCode,
                Intent(this, OverlayService::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

        val estado = when {
            widgetError != null -> "Widget: ${widgetError.take(70)}"
            !widgetLoaded -> "Carregando widget…"
            windows > 1 -> "$windows janelas ativas"
            else -> "Conectado"
        }
        val modo = if (gaming) "Gaming Mode" else "Normal"
        val estadoJanela = when {
            minimized -> "Minimizado"
            visible -> "Ativo"
            gaming -> "Aguardando alerta"
            else -> "Oculto"
        }
        val title = "Alert Overlay — $estadoJanela ($modo)"
        val toggleLabel: String
        val toggleAction: String
        val toggleRequest: Int
        if (minimized) {
            toggleLabel = "Restaurar"
            toggleAction = ACTION_RESTORE
            toggleRequest = 4
        } else if (visible) {
            toggleLabel = "Ocultar"
            toggleAction = ACTION_HIDE
            toggleRequest = 1
        } else {
            toggleLabel = "Mostrar"
            toggleAction = ACTION_SHOW
            toggleRequest = 1
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle(title)
            .setContentText(estado)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, toggleLabel, servicePending(toggleRequest, toggleAction))
            .addAction(0, "Testar alerta", servicePending(2, ACTION_TEST_ALERT))
            .addAction(0, "Fechar", servicePending(3, ACTION_CLOSE))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return builder.build()
    }

    companion object {
        private const val TAG = "OverlayService"
        const val CHANNEL_ID = "livepix_overlay"
        const val NOTIF_ID = 4201

        const val ACTION_START = "gg.alertoverlay.app.action.START"
        const val ACTION_SHOW = "gg.alertoverlay.app.action.SHOW"
        const val ACTION_HIDE = "gg.alertoverlay.app.action.HIDE"
        const val ACTION_RESTORE = "gg.alertoverlay.app.action.RESTORE"
        const val ACTION_RELOAD = "gg.alertoverlay.app.action.RELOAD"
        const val ACTION_TOGGLE_PASSIVE = "gg.alertoverlay.app.action.TOGGLE_PASSIVE"
        const val ACTION_TEST_ALERT = "gg.alertoverlay.app.action.TEST_ALERT"
        const val ACTION_CLOSE = "gg.alertoverlay.app.action.CLOSE"
    }
}
