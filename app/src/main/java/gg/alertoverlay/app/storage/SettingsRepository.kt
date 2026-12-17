package gg.alertoverlay.app.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "alert_overlay_settings"
)

/**
 * Persistencia unica de configuracao. Todas as janelas (ate MAX_WINDOWS)
 * ficam no mesmo documento JSON, com configuracao e estilo proprios.
 */
class SettingsRepository(private val context: Context) {

    private val settingsKey = stringPreferencesKey("settings_v1")

    val settings: Flow<AppSettings> = context.dataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs -> SettingsJson.decode(prefs[settingsKey]) }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = SettingsJson.decode(prefs[settingsKey])
            prefs[settingsKey] = SettingsJson.encode(transform(current))
        }
    }

    suspend fun updateWindow(id: String, transform: (WindowProfile) -> WindowProfile) =
        update { s ->
            s.copy(windows = s.windows.map { if (it.id == id) transform(it) else it })
        }

    suspend fun updateWindowConfig(id: String, transform: (OverlayConfig) -> OverlayConfig) =
        updateWindow(id) { it.copy(config = transform(it.config)) }

    suspend fun updateWindowAlerts(id: String, transform: (AlertSettings) -> AlertSettings) =
        updateWindow(id) { it.copy(alerts = transform(it.alerts)) }

    suspend fun updateGamingMode(transform: (GamingSettings) -> GamingSettings) =
        update { it.copy(gamingSettings = transform(it.gamingSettings)) }

    suspend fun updateSystem(transform: (SystemSettings) -> SystemSettings) =
        update { it.copy(system = transform(it.system)) }

    /** Grava geometria (posicao e tamanho) de uma janela sem tocar no restante. */
    suspend fun saveGeometry(windowId: String, x: Int, y: Int, widthDp: Int, heightDp: Int) {
        updateWindowConfig(windowId) {
            it.copy(x = x, y = y, widthDp = widthDp, heightDp = heightDp)
        }
    }
}
