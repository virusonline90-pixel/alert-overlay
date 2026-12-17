package gg.alertoverlay.app.alerts

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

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

    init {
        sampleId = runCatching {
            pool.load(context.applicationContext, gg.alertoverlay.app.R.raw.alert_preview, 1)
        }.getOrDefault(0)
    }

    fun play(volume: Float) {
        if (sampleId == 0) return
        val v = volume.coerceIn(0f, 1f)
        runCatching { pool.play(sampleId, v, v, 1, 0, 1f) }
    }

    fun release() {
        runCatching { pool.release() }
    }
}
