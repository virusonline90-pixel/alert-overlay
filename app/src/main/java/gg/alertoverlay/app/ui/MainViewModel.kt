package gg.alertoverlay.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import gg.alertoverlay.app.AlertOverlayApp
import gg.alertoverlay.app.R
import gg.alertoverlay.app.alerts.AlertCenter
import gg.alertoverlay.app.alerts.AlertEvent
import gg.alertoverlay.app.overlay.OverlayController
import gg.alertoverlay.app.storage.AlertSettings
import gg.alertoverlay.app.storage.AppSettings
import gg.alertoverlay.app.storage.GamingSettings
import gg.alertoverlay.app.storage.MAX_WINDOWS
import gg.alertoverlay.app.storage.OverlayConfig
import gg.alertoverlay.app.storage.SettingsRepository
import gg.alertoverlay.app.storage.SystemSettings
import gg.alertoverlay.app.storage.WIDGET_URL
import gg.alertoverlay.app.storage.WindowProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repository: SettingsRepository = (app as AlertOverlayApp).repository

    val settings: StateFlow<AppSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    /** Janela atualmente selecionada nas abas Janelas e Alertas. */
    private val _selectedWindowId = MutableStateFlow("")
    val selectedWindowId: StateFlow<String> = _selectedWindowId.asStateFlow()

    val overlayState: StateFlow<OverlayController.State> = OverlayController.state
    val alertHistory: StateFlow<List<AlertEvent>> = AlertCenter.history
    val alertQueue: StateFlow<List<AlertEvent>> = AlertCenter.queue
    val lastAlert: StateFlow<AlertEvent?> = AlertCenter.last

    init {
        viewModelScope.launch {
            repository.settings.collect { s ->
                val ids = s.windows.map { it.id }
                if (_selectedWindowId.value !in ids) {
                    _selectedWindowId.value = ids.firstOrNull() ?: ""
                }
            }
        }
    }

    fun selectWindow(id: String) {
        if (settings.value.windows.any { it.id == id }) _selectedWindowId.value = id
    }

    fun selectedWindow(): WindowProfile? {
        val s = settings.value
        val id = _selectedWindowId.value
        return s.windows.firstOrNull { it.id == id } ?: s.windows.firstOrNull()
    }

    fun update(block: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repository.update(block) }
    }

    fun updateWindow(id: String, block: (WindowProfile) -> WindowProfile) {
        viewModelScope.launch { repository.updateWindow(id, block) }
    }

    fun updateWindowConfig(id: String, block: (OverlayConfig) -> OverlayConfig) {
        viewModelScope.launch { repository.updateWindowConfig(id, block) }
    }

    fun updateWindowAlerts(id: String, block: (AlertSettings) -> AlertSettings) {
        viewModelScope.launch { repository.updateWindowAlerts(id, block) }
    }

    /** Cria uma nova janela (ate MAX_WINDOWS) e seleciona-a. */
    fun addWindow(): WindowProfile? {
        val s = settings.value
        if (s.windows.size >= MAX_WINDOWS) return null
        val used = s.windows.map { it.id }.toSet()
        var n = s.windows.size + 1
        while ("w$n" in used) n++
        val id = "w$n"
        val density = getApplication<Application>().resources.displayMetrics.density
        val cascade = (s.windows.size.coerceAtMost(2) * 28 * density).toInt()
        val profile = WindowProfile(
            id = id,
            name = getApplication<Application>().getString(R.string.window_name_fmt, n),
            url = WIDGET_URL,
            config = OverlayConfig(x = cascade, y = cascade),
            alerts = s.windows.firstOrNull()?.alerts ?: AlertSettings()
        )
        viewModelScope.launch {
            repository.update { cur ->
                if (cur.windows.size >= MAX_WINDOWS) cur
                else cur.copy(windows = cur.windows + profile)
            }
        }
        _selectedWindowId.value = id
        return profile
    }

    /** Remove uma janela; nunca deixa a lista vazia. */
    fun removeWindow(id: String) {
        val remaining = settings.value.windows.filter { it.id != id }
        if (remaining.isEmpty()) return
        viewModelScope.launch {
            repository.update { cur ->
                val rest = cur.windows.filter { it.id != id }
                if (rest.isEmpty()) cur else cur.copy(windows = rest)
            }
        }
        _selectedWindowId.value = remaining.first().id
    }

    fun updateGamingMode(block: (GamingSettings) -> GamingSettings) =
        update { it.copy(gamingSettings = block(it.gamingSettings)) }

    fun updateSystem(block: (SystemSettings) -> SystemSettings) =
        update { it.copy(system = block(it.system)) }

    fun replaceSettings(newSettings: AppSettings) {
        _selectedWindowId.value = newSettings.windows.firstOrNull()?.id ?: ""
        viewModelScope.launch { repository.update { newSettings } }
    }

    fun clearQueue() = AlertCenter.clearQueue()
    fun clearHistory() = AlertCenter.clearHistory()

    fun isTwitchInstalled(): Boolean = runCatching {
        getApplication<Application>().packageManager
            .getPackageInfo("tv.twitch.android.app", 0)
    }.isSuccess
}
