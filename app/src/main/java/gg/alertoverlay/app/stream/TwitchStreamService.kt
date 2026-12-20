package gg.alertoverlay.app.stream

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.pedro.common.ConnectChecker
import com.pedro.encoder.input.sources.audio.InternalAudioSource
import com.pedro.encoder.input.sources.audio.MicrophoneSource
import com.pedro.encoder.input.sources.audio.MixAudioSource
import com.pedro.encoder.input.sources.audio.NoAudioSource
import com.pedro.encoder.input.sources.video.NoVideoSource
import com.pedro.encoder.input.sources.video.ScreenSource
import com.pedro.library.generic.GenericStream
import gg.alertoverlay.app.MainActivity
import gg.alertoverlay.app.R
import gg.alertoverlay.app.capture.CaptureDiagnosticService
import gg.alertoverlay.app.util.locString

/**
 * Transmite a tela do aparelho para a Twitch via RTMP usando RootEncoder.
 *
 * A stream key vai no endpoint RTMP e nao e' registrada em log, notificacao ou
 * backup. O servico usa MediaProjection + microfone/audio interno.
 */
class TwitchStreamService : Service(), ConnectChecker {

    companion object {
        private const val TAG = "TwitchStreamService"
        private const val CHANNEL_ID = "twitch_stream"
        private const val NOTIF_ID = 4210
        private const val ACTION_START = "gg.alertoverlay.app.action.TWITCH_START"
        private const val ACTION_STOP = "gg.alertoverlay.app.action.TWITCH_STOP"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_RESULT_DATA = "result_data"
        private const val EXTRA_KEY = "stream_key"
        private const val EXTRA_QUALITY = "quality"
        private const val EXTRA_AUDIO = "audio"

        fun start(
            context: Context,
            resultCode: Int,
            data: Intent,
            settings: TwitchStreamSettings
        ) {
            val i = Intent(context, TwitchStreamService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_RESULT_DATA, data)
                .putExtra(EXTRA_KEY, settings.streamKey.trim())
                .putExtra(EXTRA_QUALITY, settings.quality.name)
                .putExtra(EXTRA_AUDIO, settings.audio.name)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i)
            } else {
                context.startService(i)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, TwitchStreamService::class.java).setAction(ACTION_STOP)
                )
            }
        }
    }

    private var projection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var stream: GenericStream? = null
    private var notificationManager: NotificationManager? = null
    private var audioMode = TwitchAudio.MIX
    private var stopping = false

    private val projectionCallbackRef = object : MediaProjection.Callback() {
        override fun onStop() {
            cleanup(resetState = true)
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                locString(R.string.twitch_notif_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            notificationManager?.createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            cleanup(resetState = true)
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action != ACTION_START) {
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        val key = intent.getStringExtra(EXTRA_KEY).orEmpty().trim()
        val quality = TwitchQuality.fromName(intent.getStringExtra(EXTRA_QUALITY))
        audioMode = TwitchAudio.fromName(intent.getStringExtra(EXTRA_AUDIO))

        // startForegroundService exige startForeground em poucos segundos,
        // mesmo que os extras estejam invalidos.
        try {
            startForegroundCompat(getString(R.string.twitch_notif_preparing))
        } catch (t: Throwable) {
            TwitchStreamController.update(
                TwitchStreamStatus.ERROR,
                t.message ?: getString(R.string.twitch_err_start)
            )
            stopSelf()
            return START_NOT_STICKY
        }

        if (key.isBlank() || data == null || resultCode == 0) {
            TwitchStreamController.update(
                TwitchStreamStatus.ERROR,
                locString(R.string.twitch_err_missing_data)
            )
            stopSelf()
            return START_NOT_STICKY
        }
        // A captura de diagnostico tambem usa MediaProjection; nao rode as duas.
        runCatching { stopService(Intent(this, CaptureDiagnosticService::class.java)) }
        startStreaming(resultCode, data, key, quality)
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(text: String) {
        var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        if (audioMode != TwitchAudio.NONE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(text), type)
    }

    private fun startStreaming(
        resultCode: Int,
        resultData: Intent,
        key: String,
        quality: TwitchQuality
    ) {
        TwitchStreamController.update(TwitchStreamStatus.PREPARING)
        try {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mp = manager.getMediaProjection(resultCode, resultData)
                ?: throw IllegalStateException(getString(R.string.twitch_err_projection))
            projection = mp
            projectionCallback = projectionCallbackRef
            mp.registerCallback(projectionCallbackRef, Handler(Looper.getMainLooper()))

            val generic = GenericStream(this, this, NoVideoSource(), NoAudioSource())
            stream = generic

            val portrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
            val rotation = if (portrait) 90 else 0
            val prepared = generic.prepareVideo(
                quality.width,
                quality.height,
                quality.bitrate,
                30,
                2,
                rotation
            ) && generic.prepareAudio(44_100, true, 128_000, true, true)
            if (!prepared) {
                throw IllegalStateException(getString(R.string.twitch_err_prepare))
            }

            generic.changeVideoSource(ScreenSource(this, mp))
            applyAudioSource(generic, mp)
            generic.getGlInterface().setForceRender(true, 15)
            generic.startStream("rtmp://live.twitch.tv/app/$key")
            notifyStatus(getString(R.string.twitch_notif_connecting))
        } catch (t: Throwable) {
            TwitchStreamController.update(
                TwitchStreamStatus.ERROR,
                t.message ?: getString(R.string.twitch_err_start)
            )
            cleanup(resetState = false)
            stopSelf()
        }
    }

    private fun applyAudioSource(generic: GenericStream, mp: MediaProjection) {
        when (audioMode) {
            // NoAudioSource ja foi preparado no construtor: a faixa fica
            // silenciosa e o video continua.
            TwitchAudio.NONE -> Unit
            TwitchAudio.MIC -> generic.changeAudioSource(MicrophoneSource())
            TwitchAudio.INTERNAL -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    try {
                        generic.changeAudioSource(InternalAudioSource(mp))
                    } catch (_: Throwable) {
                        fallbackToMic(generic)
                    }
                } else {
                    fallbackToMic(generic)
                }
            }
            TwitchAudio.MIX -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    try {
                        generic.changeAudioSource(MixAudioSource(mp))
                    } catch (_: Throwable) {
                        fallbackToMic(generic)
                    }
                } else {
                    fallbackToMic(generic)
                }
            }
        }
    }

    private fun fallbackToMic(generic: GenericStream) {
        generic.changeAudioSource(MicrophoneSource())
        TwitchStreamController.update(
            TwitchStreamStatus.PREPARING,
            getString(R.string.twitch_internal_audio_fallback)
        )
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, TwitchStreamService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle(getString(R.string.twitch_notif_title))
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, getString(R.string.twitch_notif_stop), stop)
            .build()
    }

    private fun notifyStatus(text: String) {
        runCatching {
            notificationManager?.notify(NOTIF_ID, buildNotification(text))
        }
    }

    private fun cleanup(resetState: Boolean) {
        if (stopping) return
        stopping = true
        runCatching {
            stream?.let { s ->
                if (s.isStreaming) s.stopStream()
                s.release()
            }
        }
        stream = null
        runCatching {
            projectionCallback?.let { projection?.unregisterCallback(it) }
            projection?.stop()
        }
        projection = null
        projectionCallback = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        if (resetState) TwitchStreamController.reset()
        stopping = false
    }

    override fun onDestroy() {
        cleanup(resetState = false)
        super.onDestroy()
    }

    // ------------------------------------------------------------ ConnectChecker

    override fun onConnectionStarted(url: String) {
        TwitchStreamController.update(TwitchStreamStatus.PREPARING)
        notifyStatus(getString(R.string.twitch_notif_connecting))
    }

    override fun onConnectionSuccess() {
        TwitchStreamController.update(TwitchStreamStatus.LIVE)
        notifyStatus(getString(R.string.twitch_notif_live))
    }

    override fun onConnectionFailed(reason: String) {
        TwitchStreamController.update(TwitchStreamStatus.ERROR, reason)
        notifyStatus(reason)
        cleanup(resetState = false)
        stopSelf()
    }

    override fun onDisconnect() {
        if (TwitchStreamController.state.value.status != TwitchStreamStatus.ERROR) {
            TwitchStreamController.reset()
        }
        cleanup(resetState = false)
        stopSelf()
    }

    override fun onAuthError() {
        TwitchStreamController.update(
            TwitchStreamStatus.ERROR,
            getString(R.string.twitch_err_auth)
        )
        notifyStatus(getString(R.string.twitch_err_auth))
        cleanup(resetState = false)
        stopSelf()
    }

    override fun onAuthSuccess() = Unit

    override fun onNewBitrate(bitrate: Long) = Unit
}
