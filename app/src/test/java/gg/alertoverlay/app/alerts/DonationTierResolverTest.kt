package gg.alertoverlay.app.alerts

import gg.alertoverlay.app.storage.DonationTierSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DonationTierResolverTest {

    private val settings = DonationTierSettings()

    @Test
    fun parsesCommonCurrencyFormats() {
        assertEquals(10.0, DonationTierResolver.parseAmount("R$ 10,00") ?: 0.0, 0.001)
        assertEquals(1234.56, DonationTierResolver.parseAmount("R$ 1.234,56") ?: 0.0, 0.001)
        assertEquals(1234.56, DonationTierResolver.parseAmount("US$ 1,234.56") ?: 0.0, 0.001)
        assertNull(DonationTierResolver.parseAmount("sem valor"))
    }

    @Test
    fun classifiesByConfiguredThresholds() {
        assertEquals(DonationTier.SMALL, DonationTierResolver.resolve("R$ 5,00", settings).tier)
        assertEquals(DonationTier.MEDIUM, DonationTierResolver.resolve("R$ 20,00", settings).tier)
        assertEquals(DonationTier.LARGE, DonationTierResolver.resolve("R$ 20,01", settings).tier)
    }

    @Test
    fun unreadableAmountFallsBackToSmall() {
        assertEquals(DonationTier.SMALL, DonationTierResolver.resolve("", settings).tier)
        assertEquals(DonationTier.SMALL, DonationTierResolver.resolve("doação", settings).tier)
    }
}
