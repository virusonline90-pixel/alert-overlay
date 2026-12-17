package gg.alertoverlay.app.capture

import android.content.Context
import android.graphics.Rect
import gg.alertoverlay.app.R
import gg.alertoverlay.app.util.locString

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
    fun verdictLabel(context: Context): String = when (verdict) {
        CaptureVerdict.CAPTURED -> context.locString(R.string.capture_verdict_captured)
        CaptureVerdict.NOT_CAPTURED -> context.locString(R.string.capture_verdict_not_captured)
        CaptureVerdict.INCONCLUSIVE -> context.locString(R.string.capture_verdict_inconclusive)
        CaptureVerdict.ERROR -> context.locString(R.string.capture_verdict_error)
    }

    fun toText(context: Context): String = buildString {
        appendLine(context.locString(R.string.capture_report_title))
        val date = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
            .format(java.util.Date(timestamp))
        appendLine(context.locString(R.string.capture_report_date_fmt, date))
        appendLine(context.locString(R.string.capture_report_verdict_fmt, verdictLabel(context)))
        appendLine(context.locString(R.string.capture_report_message_fmt, message))
        appendLine(context.locString(R.string.capture_report_screen_fmt, width, height))
        appendLine(context.locString(R.string.capture_report_overlay_rect_fmt, overlayRect?.toString() ?: "n/d"))
        appendLine(context.locString(R.string.capture_report_inside_fmt, "%.2f".format(changedInsideOverlay * 100)))
        appendLine(context.locString(R.string.capture_report_outside_fmt, "%.2f".format(changedOutsideOverlay * 100)))
        appendLine(context.locString(R.string.capture_report_total_fmt, "%.2f".format(changedTotal * 100)))
        if (frameAFile != null) appendLine(context.locString(R.string.capture_report_frame_a_fmt, frameAFile))
        if (frameBFile != null) appendLine(context.locString(R.string.capture_report_frame_b_fmt, frameBFile))
    }
}
