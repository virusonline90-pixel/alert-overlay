package gg.alertoverlay.app.gaming

import gg.alertoverlay.app.storage.ForbiddenArea
import gg.alertoverlay.app.storage.GamingCorner

/**
 * Calcula a posicao do overlay no Modo Jogo respeitando as areas proibidas
 * configuradas. O canto preferido e' tentado primeiro; se colidir com alguma
 * area, o proximo canto e' avaliado. Em ultimo caso, escolhe o canto com menor
 * numero de colisoes. Nao depende de nenhum jogo especifico.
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
}
