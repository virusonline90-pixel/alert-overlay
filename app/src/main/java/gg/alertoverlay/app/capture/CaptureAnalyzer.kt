package gg.alertoverlay.app.capture

import android.graphics.Bitmap
import android.graphics.Rect
import kotlin.math.abs

/**
 * Compara dois quadros da mesma tela: A (overlay oculto) e B (overlay visivel).
 * Se a projecao de tela incluir a janela SYSTEM_ALERT_WINDOW, a regiao do
 * overlay muda entre os quadros; caso contrario, so ha ruido/animacao do jogo.
 */
object CaptureAnalyzer {

    fun analyze(
        a: Bitmap,
        b: Bitmap,
        overlayRect: Rect?,
        frameAFile: String? = null,
        frameBFile: String? = null
    ): CaptureReport {
        val w = a.width
        val h = a.height
        if (b.width != w || b.height != h) {
            return errorReport(w, h, overlayRect, "Quadros com dimensoes diferentes.", frameAFile, frameBFile)
        }
        if (overlayRect == null || overlayRect.isEmpty) {
            return CaptureReport(
                verdict = CaptureVerdict.INCONCLUSIVE,
                changedInsideOverlay = 0f,
                changedOutsideOverlay = 0f,
                changedTotal = 0f,
                width = w,
                height = h,
                overlayRect = null,
                message = "Overlay nao estava visivel/ativo durante a captura. Ative o overlay e tente novamente com a tela do jogo parada.",
                frameAFile = frameAFile,
                frameBFile = frameBFile
            )
        }

        val rect = Rect(overlayRect)
        val clamped = rect.intersect(0, 0, w, h)
        if (!clamped) {
            return CaptureReport(
                verdict = CaptureVerdict.INCONCLUSIVE,
                changedInsideOverlay = 0f,
                changedOutsideOverlay = 0f,
                changedTotal = 0f,
                width = w,
                height = h,
                overlayRect = overlayRect,
                message = "O retangulo do overlay esta fora da area capturada.",
                frameAFile = frameAFile,
                frameBFile = frameBFile
            )
        }

        val step = 3
        var total = 0
        var changed = 0
        var inTotal = 0
        var inChanged = 0
        var outTotal = 0
        var outChanged = 0

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val ca = a.getPixel(x, y)
                val cb = b.getPixel(x, y)
                val diff = abs(((ca shr 16) and 0xFF) - ((cb shr 16) and 0xFF)) +
                    abs(((ca shr 8) and 0xFF) - ((cb shr 8) and 0xFF)) +
                    abs((ca and 0xFF) - (cb and 0xFF)) > 60
                total++
                if (diff) changed++
                if (rect.contains(x, y)) {
                    inTotal++
                    if (diff) inChanged++
                } else {
                    outTotal++
                    if (diff) outChanged++
                }
                x += step
            }
            y += step
        }

        val insideRatio = if (inTotal > 0) inChanged.toFloat() / inTotal else 0f
        val outsideRatio = if (outTotal > 0) outChanged.toFloat() / outTotal else 0f
        val totalRatio = if (total > 0) changed.toFloat() / total else 0f

        val captured = inTotal >= 30 && insideRatio >= 0.01f &&
            (insideRatio >= outsideRatio * 1.5f || outsideRatio < 0.01f)

        val (verdict, message) = when {
            inTotal < 30 -> CaptureVerdict.INCONCLUSIVE to
                "Regiao do overlay muito pequena na captura; aumente o overlay e repita."
            captured -> CaptureVerdict.CAPTURED to
                "A projecao local do Android (MediaProjection) incluiu a janela do overlay. " +
                "Isso valida a captura de tela do sistema, mas NAO garante que o app oficial da Twitch " +
                "ira captura-la: faca o teste de transmissao descrito no README."
            insideRatio < 0.0015f -> CaptureVerdict.NOT_CAPTURED to
                "A regiao do overlay nao mudou entre os quadros (overlay oculto x visivel). " +
                "A projecao usada neste teste nao incluiu a janela flutuante."
            else -> CaptureVerdict.INCONCLUSIVE to
                "Houve mudancas na tela (jogo/animacoes). Repita com a tela estatica para um resultado confiavel."
        }

        return CaptureReport(
            verdict = verdict,
            changedInsideOverlay = insideRatio,
            changedOutsideOverlay = outsideRatio,
            changedTotal = totalRatio,
            width = w,
            height = h,
            overlayRect = overlayRect,
            message = message,
            frameAFile = frameAFile,
            frameBFile = frameBFile
        )
    }

    fun errorReport(
        w: Int,
        h: Int,
        overlayRect: Rect?,
        message: String,
        frameAFile: String? = null,
        frameBFile: String? = null
    ) = CaptureReport(
        verdict = CaptureVerdict.ERROR,
        changedInsideOverlay = 0f,
        changedOutsideOverlay = 0f,
        changedTotal = 0f,
        width = w,
        height = h,
        overlayRect = overlayRect,
        message = message,
        frameAFile = frameAFile,
        frameBFile = frameBFile
    )
}
