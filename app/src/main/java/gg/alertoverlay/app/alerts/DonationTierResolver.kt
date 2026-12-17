package gg.alertoverlay.app.alerts

import gg.alertoverlay.app.storage.DonationTierSettings

enum class DonationTier { SMALL, MEDIUM, LARGE }

data class ResolvedDonation(val tier: DonationTier, val amount: Double?)

/**
 * Converte o texto de valor recebido do widget (ex.: "R$ 10,00") em numero e
 * escolhe a faixa configurada. Valor ausente/ilegivel cai na faixa pequena.
 */
object DonationTierResolver {

    fun resolve(rawAmount: String, settings: DonationTierSettings): ResolvedDonation {
        val value = parseAmount(rawAmount)
        val tier = when {
            value == null -> DonationTier.SMALL
            value <= settings.smallMax.coerceAtLeast(0f) -> DonationTier.SMALL
            value <= settings.mediumMax.coerceAtLeast(settings.smallMax) -> DonationTier.MEDIUM
            else -> DonationTier.LARGE
        }
        return ResolvedDonation(tier, value)
    }

    fun durationMs(tier: DonationTier, s: DonationTierSettings): Int = when (tier) {
        DonationTier.SMALL -> s.smallDurationMs
        DonationTier.MEDIUM -> s.mediumDurationMs
        DonationTier.LARGE -> s.largeDurationMs
    }.coerceIn(800, 60_000)

    fun alertScale(tier: DonationTier, s: DonationTierSettings): Float = when (tier) {
        DonationTier.SMALL -> s.smallAlertScale
        DonationTier.MEDIUM -> s.mediumAlertScale
        DonationTier.LARGE -> s.largeAlertScale
    }.coerceIn(0.1f, 2f)

    fun soundEnabled(tier: DonationTier, s: DonationTierSettings): Boolean = when (tier) {
        DonationTier.SMALL -> s.smallSound
        DonationTier.MEDIUM -> s.mediumSound
        DonationTier.LARGE -> s.largeSound
    }

    /** Aceita "R$ 1.234,56", "US$ 1,234.56", "10,00", "10.00" etc. */
    fun parseAmount(raw: String): Double? {
        val numeric = raw.filter { it.isDigit() || it == ',' || it == '.' }
        if (numeric.isBlank()) return null
        val lastComma = numeric.lastIndexOf(',')
        val lastDot = numeric.lastIndexOf('.')
        val normalized = when {
            lastComma >= 0 && lastDot >= 0 -> {
                if (lastComma > lastDot) {
                    numeric.replace(".", "").replace(',', '.')
                } else {
                    numeric.replace(",", "")
                }
            }
            lastComma >= 0 -> {
                val decimals = numeric.length - lastComma - 1
                if (decimals == 3) numeric.replace(",", "") else numeric.replace(',', '.')
            }
            else -> numeric
        }
        return normalized.toDoubleOrNull()
    }
}
