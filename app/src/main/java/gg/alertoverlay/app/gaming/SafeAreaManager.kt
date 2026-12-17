package gg.alertoverlay.app.gaming

import gg.alertoverlay.app.storage.ForbiddenArea
import gg.alertoverlay.app.storage.GamingCorner

/**
 * Calcula a posicao do overlay no Gaming Mode respeitando as areas proibidas
 * (minimapa, habilidades, joystick, HUD). O canto preferido e' tentado primeiro;
 * se colidir com alguma area, o proximo canto e' avaliado. Em ultimo caso,
 * escolhe o canto com menor numero de colisoes.
 */
object SafeAreaManager {

    data class Placement(val x: Int, val y: Int, val corner: GamingCorner, val collisions: Int)

    fun place(
        overlayW: Int,
        overlayH: Int,
        screenW: Int,
        screenH: Int,
        marginPx: Int,
        preferred: GamingCorner,
        forbidden: List<ForbiddenArea>
    ): Placement {
        val order = listOf(preferred) + GamingCorner.entries.filter { it != preferred }
        var best: Placement? = null
        for (corner in order) {
            val (x, y) = cornerPosition(corner, overlayW, overlayH, screenW, screenH, marginPx)
            val collisions = forbidden.count { it.intersects(x, y, overlayW, overlayH, screenW, screenH) }
            val candidate = Placement(x, y, corner, collisions)
            if (best == null || collisions < best.collisions) best = candidate
            if (collisions == 0) return candidate
        }
        return best ?: Placement(marginPx, marginPx, preferred, 0)
    }

    fun cornerPosition(
        corner: GamingCorner,
        w: Int,
        h: Int,
        screenW: Int,
        screenH: Int,
        marginPx: Int
    ): Pair<Int, Int> {
        val x = when (corner) {
            GamingCorner.TOP_START, GamingCorner.BOTTOM_START -> marginPx
            GamingCorner.TOP_END, GamingCorner.BOTTOM_END -> screenW - w - marginPx
        }
        val y = when (corner) {
            GamingCorner.TOP_START, GamingCorner.TOP_END -> marginPx
            GamingCorner.BOTTOM_START, GamingCorner.BOTTOM_END -> screenH - h - marginPx
        }
        return x.coerceAtLeast(0) to y.coerceAtLeast(0)
    }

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

    /** Canto mais proximo de uma posicao livre (usado no modo normal como referencia). */
    fun nearestCorner(x: Int, y: Int, w: Int, h: Int, screenW: Int, screenH: Int): GamingCorner {
        val cx = x + w / 2
        val cy = y + h / 2
        val left = cx < screenW / 2
        val top = cy < screenH / 2
        return when {
            top && left -> GamingCorner.TOP_START
            top -> GamingCorner.TOP_END
            left -> GamingCorner.BOTTOM_START
            else -> GamingCorner.BOTTOM_END
        }
    }
}
