package gg.alertoverlay.app.capture

import android.graphics.Rect

enum class CaptureVerdict { CAPTURED, NOT_CAPTURED, INCONCLUSIVE, ERROR }

data class CaptureReport(
    val timestamp: Long = System.currentTimeMillis(),
    val verdict: CaptureVerdict,
    val changedInsideOverlay: Float,
    val changedOutsideOverlay: Float,
    val changedTotal: Float,
    val width: Int,
    val height: Int,
    val overlayRect: Rect?,
    val message: String,
    val frameAFile: String? = null,
    val frameBFile: String? = null,
    val reportFile: String? = null
) {
    val verdictLabel: String
        get() = when (verdict) {
            CaptureVerdict.CAPTURED -> "Overlay CAPTURADO na projecao local"
            CaptureVerdict.NOT_CAPTURED -> "Overlay NAO apareceu na projecao local"
            CaptureVerdict.INCONCLUSIVE -> "Inconclusivo"
            CaptureVerdict.ERROR -> "Erro no teste"
        }

    fun toText(): String = buildString {
        appendLine("LivePix Overlay - Relatorio de captura")
        appendLine("Data: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date(timestamp))}")
        appendLine("Veredito: $verdictLabel")
        appendLine("Mensagem: $message")
        appendLine("Tela: ${width}x${height}")
        appendLine("Overlay rect: ${overlayRect ?: "n/d"}")
        appendLine("Pixels alterados dentro do overlay: ${"%.2f".format(changedInsideOverlay * 100)}%")
        appendLine("Pixels alterados fora do overlay: ${"%.2f".format(changedOutsideOverlay * 100)}%")
        appendLine("Pixels alterados no total: ${"%.2f".format(changedTotal * 100)}%")
        if (frameAFile != null) appendLine("Quadro A (overlay oculto): $frameAFile")
        if (frameBFile != null) appendLine("Quadro B (overlay visivel): $frameBFile")
    }
}
