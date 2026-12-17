package gg.alertoverlay.app.util

/** Mantem a janela dentro da tela respeitando a margem configurada. */
object WindowGeometry {

    fun clampFree(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        screenW: Int,
        screenH: Int,
        marginPx: Int
    ): Pair<Int, Int> {
        val minX = marginPx.coerceAtMost((screenW - w).coerceAtLeast(0) / 2)
        val minY = marginPx.coerceAtMost((screenH - h).coerceAtLeast(0) / 2)
        val maxX = (screenW - w - marginPx).coerceAtLeast(minX)
        val maxY = (screenH - h - marginPx).coerceAtLeast(minY)
        return x.coerceIn(minX, maxX) to y.coerceIn(minY, maxY)
    }
}
