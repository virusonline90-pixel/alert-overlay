package gg.alertoverlay.app.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import gg.alertoverlay.app.R
import gg.alertoverlay.app.util.locString
import kotlin.math.abs

/**
 * Compara dois quadros da mesma tela: A (overlay oculto) e B (overlay visivel).
 * Se a projecao de tela incluir a janela SYSTEM_ALERT_WINDOW, a regiao do
 * overlay muda entre os quadros; caso contrario, so ha ruido/animacao do jogo.
 */
object CaptureAnalyzer {

    fun analyze(
        context: Context,
        a: Bitmap,
        b: Bitmap,
        overlayRect: Rect?,
        frameAFile: String? = null,
        frameBFile: String? = null
    ): CaptureReport {
        val w = a.width
        val h = a.height
        if (b.width != w || b.height != h) {
            return errorReport(w, h, overlayRect, context.locString(R.string.capture_err_frame_diff), frameAFile, frameBFile)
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
                message = context.locString(R.string.capture_err_not_visible),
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
                message = context.locString(R.string.capture_err_rect_outside),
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
                context.locString(R.string.capture_err_too_small)
            captured -> CaptureVerdict.CAPTURED to
                context.locString(R.string.capture_msg_captured)
            insideRatio < 0.0015f -> CaptureVerdict.NOT_CAPTURED to
                context.locString(R.string.capture_msg_not_captured)
            else -> CaptureVerdict.INCONCLUSIVE to
                context.locString(R.string.capture_msg_motion)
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
