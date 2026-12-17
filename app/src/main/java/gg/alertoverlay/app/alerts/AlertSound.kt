package gg.alertoverlay.app.alerts

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import gg.alertoverlay.app.R

/**
 * Som curto usado apenas nos alertas de TESTE/pre-visualizacao nativos.
 * O audio dos alertas reais e' reproduzido pela propria WebView (o volume
 * depende do volume de midia do dispositivo e do player interno do widget).
 */
class AlertSound(context: Context) {

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private var sampleId: Int = 0
    private var mediumId: Int = 0
    private var largeId: Int = 0

    init {
        val app = context.applicationContext
        sampleId = runCatching { pool.load(app, R.raw.alert_preview, 1) }.getOrDefault(0)
        mediumId = runCatching { pool.load(app, R.raw.alert_medium, 1) }.getOrDefault(0)
        largeId = runCatching { pool.load(app, R.raw.alert_large, 1) }.getOrDefault(0)
    }

    fun play(volume: Float) {
        playSample(sampleId, volume)
    }

    fun playDonation(tier: DonationTier, volume: Float) {
        val id = when (tier) {
            DonationTier.SMALL -> sampleId
            DonationTier.MEDIUM -> mediumId
            DonationTier.LARGE -> largeId
        }
        playSample(id, volume)
    }

    private fun playSample(id: Int, volume: Float) {
        if (id == 0) return
        val v = volume.coerceIn(0f, 1f)
        runCatching { pool.play(id, v, v, 1, 0, 1f) }
    }

    fun release() {
        runCatching { pool.release() }
    }
}
