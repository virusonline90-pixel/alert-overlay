package gg.alertoverlay.app

import android.app.Application
import gg.alertoverlay.app.alerts.AlertCenter
import gg.alertoverlay.app.storage.SettingsRepository

class AlertOverlayApp : Application() {

    lateinit var repository: SettingsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = SettingsRepository(this)
        AlertCenter.init(this)
    }
}
