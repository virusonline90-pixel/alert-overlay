package gg.alertoverlay.app.alerts

import java.util.UUID

/** Um alerta exibido pelo widget (detectado por observacao de DOM) ou de teste. */
data class AlertEvent(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val amount: String,
    val message: String,
    val receivedAt: Long = System.currentTimeMillis(),
    val source: Source = Source.WIDGET,
    val raw: String = "",
    /** Janela que originou o alerta (ou que deve exibir o alerta de teste). */
    val windowId: String? = null
) {
    enum class Source { WIDGET, TEST }

    fun isValid(): Boolean =
        source == Source.TEST || name.isNotBlank() || amount.isNotBlank() || message.isNotBlank()
}
