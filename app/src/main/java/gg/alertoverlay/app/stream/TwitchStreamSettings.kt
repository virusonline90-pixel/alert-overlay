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

enum class TwitchFps(val labelRes: Int, val value: Int) {
    FPS30(R.string.twitch_fps_30, 30),
    FPS60(R.string.twitch_fps_60, 60);

    companion object {
        fun fromName(name: String?): TwitchFps =
            entries.firstOrNull { it.name == name } ?: FPS30
    }
}

enum class TwitchAudioRate(val labelRes: Int, val bitrate: Int) {
    B96(R.string.twitch_audio_rate_96, 96_000),
    B128(R.string.twitch_audio_rate_128, 128_000),
    B160(R.string.twitch_audio_rate_160, 160_000);

    companion object {
        fun fromName(name: String?): TwitchAudioRate =
            entries.firstOrNull { it.name == name } ?: B128
    }
}

enum class TwitchCountdown(val labelRes: Int, val seconds: Int) {
    OFF(R.string.twitch_countdown_off, 0),
    S3(R.string.twitch_countdown_3, 3),
    S5(R.string.twitch_countdown_5, 5),
    S10(R.string.twitch_countdown_10, 10);

    companion object {
        fun fromName(name: String?): TwitchCountdown =
            entries.firstOrNull { it.name == name } ?: OFF
    }
}

data class TwitchStreamSettings(
    val streamKey: String = "",
    val quality: TwitchQuality = TwitchQuality.P720,
    val audio: TwitchAudio = TwitchAudio.MIX,
    val rememberKey: Boolean = true,
    val fps: TwitchFps = TwitchFps.FPS30,
    val audioRate: TwitchAudioRate = TwitchAudioRate.B128,
    val countdown: TwitchCountdown = TwitchCountdown.OFF,
    val keepScreenOn: Boolean = false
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
    private const val KEY_FPS = "fps"
    private const val KEY_AUDIO_RATE = "audio_rate"
    private const val KEY_COUNTDOWN = "countdown"
    private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"

    fun load(context: Context): TwitchStreamSettings {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return TwitchStreamSettings(
            streamKey = p.getString(KEY_STREAM_KEY, "").orEmpty(),
            quality = TwitchQuality.fromName(p.getString(KEY_QUALITY, null)),
            audio = TwitchAudio.fromName(p.getString(KEY_AUDIO, null)),
            rememberKey = p.getBoolean(KEY_REMEMBER, true),
            fps = TwitchFps.fromName(p.getString(KEY_FPS, null)),
            audioRate = TwitchAudioRate.fromName(p.getString(KEY_AUDIO_RATE, null)),
            countdown = TwitchCountdown.fromName(p.getString(KEY_COUNTDOWN, null)),
            keepScreenOn = p.getBoolean(KEY_KEEP_SCREEN_ON, false)
        )
    }

    fun save(context: Context, settings: TwitchStreamSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            if (settings.rememberKey) putString(KEY_STREAM_KEY, settings.streamKey)
            else remove(KEY_STREAM_KEY)
            putString(KEY_QUALITY, settings.quality.name)
            putString(KEY_AUDIO, settings.audio.name)
            putBoolean(KEY_REMEMBER, settings.rememberKey)
            putString(KEY_FPS, settings.fps.name)
            putString(KEY_AUDIO_RATE, settings.audioRate.name)
            putString(KEY_COUNTDOWN, settings.countdown.name)
            putBoolean(KEY_KEEP_SCREEN_ON, settings.keepScreenOn)
            apply()
        }
    }
}
