package gg.alertoverlay.app.web

import android.util.Log
import android.webkit.JavascriptInterface
import gg.alertoverlay.app.alerts.AlertEvent
import org.json.JSONObject

/**
 * Ponte JavaScript -> Kotlin. Somente paginas do widget (dominio livepix.gg)
 * recebem este objeto, pois a navegacao externa e' bloqueada/aberta no browser.
 *
 * O conteudo vindo do JS e' tratado como texto nao confiavel: tamanho limitado,
 * JSON parseado defensivamente e nenhum HTML interpretado.
 */
class AlertJsBridge(
    private val onAlert: (AlertEvent) -> Unit,
    private val onReady: (String) -> Unit
) {

    @JavascriptInterface
    fun onEvent(type: String?, payload: String?) {
        if (type.isNullOrBlank()) return
        when (type) {
            "alert" -> handleAlert(payload)
            "ready" -> {
                val url = runCatching { JSONObject(payload ?: "{}").optString("url") }
                    .getOrDefault("")
                onReady(url.take(512))
            }
            else -> Log.d(TAG, "evento JS ignorado: $type")
        }
    }

    private fun handleAlert(payload: String?) {
        val json = runCatching { JSONObject(payload ?: "{}") }.getOrNull() ?: return
        val name = json.optString("name").clean(60)
        val amount = json.optString("amount").clean(40)
        val message = json.optString("message").clean(200)
        val raw = json.optString("raw").clean(300)
        if (name.isBlank() && amount.isBlank() && message.isBlank()) return
        val event = AlertEvent(
            name = name,
            amount = amount,
            message = message,
            source = AlertEvent.Source.WIDGET,
            raw = raw
        )
        if (!event.isValid()) return
        Log.i(TAG, "alerta detectado no widget: $name $amount")
        onAlert(event)
    }

    private fun String.clean(max: Int): String =
        replace(Regex("[\\u0000-\\u001F\\u007F]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(max)

    companion object {
        private const val TAG = "LivePixBridge"
        const val NAME = "AlertOverlayBridge"
    }
}
