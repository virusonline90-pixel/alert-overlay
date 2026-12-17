package gg.alertoverlay.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import gg.alertoverlay.app.overlay.OverlayCommands
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Reinicia o overlay apos o boot, somente se o usuario ativou essa opcao. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val pending = goAsync()
        val app = context.applicationContext as? AlertOverlayApp ?: run {
            pending.finish()
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = app.repository.settings.first()
                val shouldStart = when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED -> settings.system.autoStart
                    else -> {
                        val state = gg.alertoverlay.app.overlay.OverlayController.state.value
                        state.serviceRunning || settings.system.autoStart
                    }
                }
                if (shouldStart && Settings.canDrawOverlays(context)) {
                    OverlayCommands.start(context)
                }
            } catch (_: Throwable) {
                // Ignora: o usuario pode iniciar manualmente pelo app.
            } finally {
                pending.finish()
            }
        }
    }
}
