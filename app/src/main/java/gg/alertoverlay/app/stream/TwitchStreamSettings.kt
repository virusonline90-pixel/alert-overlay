package gg.alertoverlay.app.stream

import android.content.Context
import gg.alertoverlay.app.R

enum class TwitchQuality(
    val labelRes: Int,
    val width: Int,
    val height: Int,
    val bitrate: Int
) {
    P480(R.string.twitch_quality_480, 854, 480, 1_200_000),
    P720(R.string.twitch_quality_720, 1280, 720, 2_500_000),
    P1080(R.string.twitch_quality_1080, 1920, 1080, 4_500_000);

    companion object {
        fun fromName(name: String?): TwitchQuality =
            entries.firstOrNull { it.name == name } ?: P720
    }
}

enum class TwitchAudio {
    MIX, MIC, INTERNAL, NONE;

    companion object {
        fun fromName(name: String?): TwitchAudio =
            entries.firstOrNull { it.name == name } ?: MIX
    }
}

data class TwitchStreamSettings(
    val streamKey: String = "",
    val quality: TwitchQuality = TwitchQuality.P720,
    val audio: TwitchAudio = TwitchAudio.MIX,
    val rememberKey: Boolean = true
)

/**
 * Preferencias locais da transmissao. A chave da Twitch fica fora do
 * SettingsJson/backup e o app usa android:allowBackup="false".
 */
object TwitchStreamStore {
    private const val PREFS = "twitch_stream"
    private const val KEY_STREAM_KEY = "stream_key"
    private const val KEY_QUALITY = "quality"
    private const val KEY_AUDIO = "audio"
    private const val KEY_REMEMBER = "remember_key"

    fun load(context: Context): TwitchStreamSettings {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return TwitchStreamSettings(
            streamKey = p.getString(KEY_STREAM_KEY, "").orEmpty(),
            quality = TwitchQuality.fromName(p.getString(KEY_QUALITY, null)),
            audio = TwitchAudio.fromName(p.getString(KEY_AUDIO, null)),
            rememberKey = p.getBoolean(KEY_REMEMBER, true)
        )
    }

    fun save(context: Context, settings: TwitchStreamSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            if (settings.rememberKey) putString(KEY_STREAM_KEY, settings.streamKey)
            else remove(KEY_STREAM_KEY)
            putString(KEY_QUALITY, settings.quality.name)
            putString(KEY_AUDIO, settings.audio.name)
            putBoolean(KEY_REMEMBER, settings.rememberKey)
            apply()
        }
    }
}
