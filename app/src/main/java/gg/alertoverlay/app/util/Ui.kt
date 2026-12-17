package gg.alertoverlay.app.util

import android.content.Context
import android.graphics.Point
import android.os.Build
import android.view.WindowManager
import kotlin.math.roundToInt

fun Context.dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).roundToInt()
fun Context.dpToPx(dp: Float): Int = (dp * resources.displayMetrics.density).roundToInt()
fun Context.pxToDp(px: Int): Int = (px / resources.displayMetrics.density).roundToInt()

fun Context.spToPx(sp: Float): Float = sp * resources.displayMetrics.scaledDensity

data class ScreenSize(val width: Int, val height: Int)

/** Tamanho real da tela/area de janela atual, compativel com API 26+. */
fun Context.screenSize(): ScreenSize {
    val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val b = wm.currentWindowMetrics.bounds
        ScreenSize(b.width(), b.height())
    } else {
        @Suppress("DEPRECATION")
        val p = Point()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealSize(p)
        ScreenSize(p.x, p.y)
    }
}
