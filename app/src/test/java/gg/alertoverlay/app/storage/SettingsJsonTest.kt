package gg.alertoverlay.app.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsJsonTest {

    @Test
    fun roundTripKeepsWindowUrlStylesAndNewOptions() {
        val original = AppSettings(
            windows = listOf(
                WindowProfile(
                    id = "w1",
                    name = "Janela 1",
                    url = "https://example.com/widget",
                    alerts = AlertSettings(
                        nativeForReal = true,
                        ttsEnabled = true,
                        ttsVolume = 0.5f,
                        ttsMaxChars = 80,
                        ttsBlockedWords = "spam,ofensa",
                        tiers = DonationTierSettings(
                            smallMax = 7f,
                            mediumMax = 30f,
                            largeDurationMs = 9000
                        )
                    )
                )
            ),
            system = SystemSettings(autoStart = true)
        )
        val json = SettingsJson.encode(original)
        val decoded = SettingsJson.decodeStrict(json)
        assertNotNull(decoded)
        requireNotNull(decoded)
        assertEquals(1, decoded.windows.size)
        assertEquals("https://example.com/widget", decoded.windows[0].url)
        assertTrue(decoded.windows[0].alerts.nativeForReal)
        assertTrue(decoded.windows[0].alerts.ttsEnabled)
        assertEquals(0.5, decoded.windows[0].alerts.ttsVolume.toDouble(), 0.0001)
        assertEquals(80, decoded.windows[0].alerts.ttsMaxChars)
        assertEquals("spam,ofensa", decoded.windows[0].alerts.ttsBlockedWords)
        assertEquals(7.0, decoded.windows[0].alerts.tiers.smallMax.toDouble(), 0.0001)
        assertEquals(30.0, decoded.windows[0].alerts.tiers.mediumMax.toDouble(), 0.0001)
        assertEquals(9000, decoded.windows[0].alerts.tiers.largeDurationMs)
        assertTrue(decoded.system.autoStart)
    }

    @Test
    fun invalidJsonIsRejectedWithoutFallback() {
        assertNull(SettingsJson.decodeStrict("{"))
        assertNull(SettingsJson.decodeStrict(""))
    }

    @Test
    fun jsonWithoutWindowsIsRejected() {
        assertNull(SettingsJson.decodeStrict("{\"gamingSettings\":{}}"))
    }

    @Test
    fun legacyMasterSwitchOffDoesNotEnableAnyOption() {
        val json = """
            {"version":5,"windows":[{"id":"w1","name":"Window 1","url":""}],
             "gamingSettings":{"enabled":false,"showOnlyOnAlert":true,"passive":true,"reduceMotion":true}}
        """.trimIndent()
        val decoded = SettingsJson.decodeStrict(json)
        requireNotNull(decoded)
        val g = decoded.gamingSettings
        assertFalse(g.anyActive)
        assertFalse(g.safePlacement)
        assertFalse(g.showOnlyOnAlert)
        assertFalse(g.passive)
        assertFalse(g.reduceMotion)
        assertFalse(g.hideControls)
        assertFalse(g.minDurationEnabled)
    }

    @Test
    fun legacyMasterSwitchOnMigratesToIndependentOptions() {
        val json = """
            {"version":5,"windows":[{"id":"w1","name":"Window 1","url":""}],
             "gamingSettings":{"enabled":true,"showOnlyOnAlert":false,"passive":true,"reduceMotion":true}}
        """.trimIndent()
        val decoded = SettingsJson.decodeStrict(json)
        requireNotNull(decoded)
        val g = decoded.gamingSettings
        assertTrue(g.anyActive)
        assertTrue(g.safePlacement)
        assertTrue(g.minDurationEnabled)
        assertTrue(g.hideControls)
        assertTrue(g.passive)
        assertTrue(g.reduceMotion)
        assertFalse(g.showOnlyOnAlert)
    }

    @Test
    fun independentGameOptionsRoundTrip() {
        val original = AppSettings(
            windows = listOf(WindowProfile(id = "w1", url = "")),
            gamingSettings = GamingSettings(
                safePlacement = true,
                showOnlyOnAlert = true,
                minDurationEnabled = true,
                reduceMotion = false,
                passive = true,
                hideControls = true
            )
        )
        val decoded = SettingsJson.decodeStrict(SettingsJson.encode(original))
        requireNotNull(decoded)
        val g = decoded.gamingSettings
        assertTrue(g.safePlacement)
        assertTrue(g.showOnlyOnAlert)
        assertTrue(g.minDurationEnabled)
        assertFalse(g.reduceMotion)
        assertTrue(g.passive)
        assertTrue(g.hideControls)
    }

    @Test
    fun missingOptionalFieldsUseSafeDefaults() {
        val json = """
            {"version":5,"windows":[{"id":"w1","name":"Window 1","url":""}]}
        """.trimIndent()
        val decoded = SettingsJson.decodeStrict(json)
        assertNotNull(decoded)
        requireNotNull(decoded)
        val alerts = decoded.windows[0].alerts
        assertFalse(alerts.nativeForReal)
        assertFalse(alerts.ttsEnabled)
        assertEquals(120, alerts.ttsMaxChars)
        assertEquals(5.0, alerts.tiers.smallMax.toDouble(), 0.0001)
        assertEquals(20.0, alerts.tiers.mediumMax.toDouble(), 0.0001)
    }
}
