package gg.alertoverlay.app.gaming

import gg.alertoverlay.app.storage.ForbiddenArea
import gg.alertoverlay.app.storage.GamingCorner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeAreaManagerTest {

    private val screenW = 1000
    private val screenH = 500
    private val w = 200
    private val h = 100
    private val margin = 10

    @Test
    fun usesPreferredCornerWhenItIsFree() {
        val result = SafeAreaManager.place(
            w, h, screenW, screenH, margin,
            GamingCorner.TOP_END,
            emptyList()
        )
        assertEquals(GamingCorner.TOP_END, result.corner)
        assertEquals(0, result.collisions)
        assertEquals(790, result.x)
        assertEquals(10, result.y)
    }

    @Test
    fun movesToNextFreeCornerWhenPreferredIsBlocked() {
        val blocked = listOf(
            ForbiddenArea("top_end", "top end", 0.6f, 0f, 1f, 0.4f)
        )
        val result = SafeAreaManager.place(
            w, h, screenW, screenH, margin,
            GamingCorner.TOP_END,
            blocked
        )
        assertEquals(GamingCorner.TOP_START, result.corner)
        assertEquals(0, result.collisions)
        assertEquals(10, result.x)
        assertEquals(10, result.y)
    }

    @Test
    fun picksCornerWithFewestCollisionsWhenAllAreBlocked() {
        val all = listOf(
            ForbiddenArea("all", "all", 0f, 0f, 1f, 1f)
        )
        val result = SafeAreaManager.place(
            w, h, screenW, screenH, margin,
            GamingCorner.TOP_END,
            all
        )
        assertEquals(1, result.collisions)
        assertTrue(result.x >= 0 && result.y >= 0)
    }

    @Test
    fun cornerPositionNeverGoesNegative() {
        val (x, y) = SafeAreaManager.cornerPosition(
            GamingCorner.BOTTOM_END,
            screenW, screenH, screenW, screenH, margin
        )
        assertEquals(0, x)
        assertEquals(0, y)
    }
}
