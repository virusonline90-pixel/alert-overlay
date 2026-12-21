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
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.pedro.common.AudioCodec
import com.pedro.common.VideoCodec
import com.pedro.common.ConnectChecker
import com.pedro.encoder.input.sources.audio.AudioSource
import com.pedro.encoder.input.sources.audio.InternalAudioSource
import com.pedro.encoder.input.sources.audio.MicrophoneSource
import com.pedro.encoder.input.sources.audio.MixAudioSource
import com.pedro.encoder.input.sources.audio.NoAudioSource
import com.pedro.encoder.input.sources.video.ScreenSource
import com.pedro.library.generic.GenericStream
import gg.alertoverlay.app.MainActivity
import gg.alertoverlay.app.R
import gg.alertoverlay.app.capture.CaptureDiagnosticService
import gg.alertoverlay.app.util.locString
import android.net.wifi.WifiManager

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
        private const val EXTRA_FPS = "fps"
        private const val EXTRA_AUDIO_RATE = "audio_rate"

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
                .putExtra(EXTRA_FPS, settings.fps.name)
                .putExtra(EXTRA_AUDIO_RATE, settings.audioRate.name)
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
    @Volatile
    private var retryingEndpoint = false

    @Volatile
    private var failureInProgress = false
    private var firstFailureReason: String? = null
    private var streamKeyValue = ""
    private var streamQuality = TwitchQuality.P720
    private var streamFps = TwitchFps.FPS30
    private var streamAudioRate = TwitchAudioRate.B128
    private var streamRotation = 0
    @Volatile
    private var probeToken = 0
    private var endpointIndex = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Remove a stream key de qualquer texto antes de ir para o Logcat. */
    private fun safe(text: String?): String {
        val t = text.orEmpty()
        return if (streamKeyValue.isNotBlank()) t.replace(streamKeyValue, "***") else t
    }
    // Endpoints publicados pela Twitch: ingest global seguro e ingest regional
    // de São Paulo como fallback para usuários no Brasil.
    private val endpoints = listOf(
        "rtmps://ingest.global-contribute.live-video.net:443/app/",
        "rtmp://sae10.contribute.live-video.net:1935/app/"
    )

    private val connectionTimeoutMs = 30_000L
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private val connectionTimeout = Runnable {
        if (!stopping && TwitchStreamController.state.value.status == TwitchStreamStatus.PREPARING) {
            handleConnectionFailure(getString(R.string.twitch_err_connect_timeout))
        }
    }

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
        streamFps = TwitchFps.fromName(intent.getStringExtra(EXTRA_FPS))
        streamAudioRate = TwitchAudioRate.fromName(intent.getStringExtra(EXTRA_AUDIO_RATE))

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
            mp.registerCallback(projectionCallbackRef, mainHandler)

            streamKeyValue = key
            streamQuality = quality
            val portrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
            streamRotation = if (portrait) 90 else 0
            endpointIndex = 0
            firstFailureReason = null
            failureInProgress = false
            retryingEndpoint = false
            probeAndStart(mp)
        } catch (t: Throwable) {
            failStream(t.message ?: getString(R.string.twitch_err_start))
        }
    }

    /**
     * Escolhe um ingest alcancavel ANTES de criar a captura. No Android 14+ o
     * MediaProjection so' aceita uma VirtualDisplay; retentar depois de iniciar
     * a captura lancaria SecurityException e esconderia o erro real.
     */
    private fun probeAndStart(mp: MediaProjection) {
        TwitchStreamController.update(
            TwitchStreamStatus.PREPARING,
            getString(R.string.twitch_probing)
        )
        val token = ++probeToken
        Thread {
            val details = mutableListOf<String>()
            var chosen = -1
            for ((i, url) in endpoints.withIndex()) {
                val r = TwitchIngestProbe.probe(url)
                details += r.detail
                if (r.reachable) {
                    chosen = i
                    break
                }
            }
            mainHandler.post {
                // Parou/cancelou enquanto o teste de rede rodava.
                if (token != probeToken || projection == null) return@post
                if (chosen < 0) {
                    failStream(getString(R.string.twitch_err_probe_fmt, details.joinToString("; ")))
                    return@post
                }
                endpointIndex = chosen
                try {
                    startAttempt(mp)
                } catch (t: Throwable) {
                    Log.e(TAG, "startAttempt falhou", t)
                    failStream(safe(t.message).ifBlank { getString(R.string.twitch_err_start) })
                }
            }
        }.apply {
            name = "twitch-probe"
            isDaemon = true
            start()
        }
    }

    private fun startAttempt(mp: MediaProjection) {
        // No RootEncoder 2.5.x as fontes precisam existir ANTES de
        // prepareVideo/prepareAudio: o prepare chama source.init(...), e
        // changeVideoSource/changeAudioSource nao inicializam a fonte nova
        // quando ela e' trocada antes de startStream. Com NoVideoSource o
        // ScreenSource ficava sem init (largura/altura 0) e a VirtualDisplay
        // falhava, entao a live nunca subia.
        var generic = GenericStream(this, this, ScreenSource(this, mp), buildAudioSource(mp))
        stream = generic
        var prepared = runCatching {
            prepareStream(generic, streamQuality, streamRotation, streamFps, streamAudioRate)
        }.onFailure { Log.e(TAG, "prepare falhou (audio=$audioMode)", it) }.getOrDefault(false)
        Log.i(TAG, "prepare ok=$prepared quality=$streamQuality fps=${streamFps.value} audio=$audioMode")
        if (!prepared && isInternalAudioMode() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { generic.release() }
            TwitchStreamController.update(
                TwitchStreamStatus.PREPARING,
                getString(R.string.twitch_internal_audio_fallback)
            )
            generic = GenericStream(this, this, ScreenSource(this, mp), MicrophoneSource())
            stream = generic
            prepared = runCatching {
                prepareStream(generic, streamQuality, streamRotation, streamFps, streamAudioRate)
            }.onFailure { Log.e(TAG, "prepare (fallback microfone) falhou", it) }.getOrDefault(false)
            Log.i(TAG, "prepare fallback ok=$prepared")
        }
        if (!prepared) {
            throw IllegalStateException(getString(R.string.twitch_err_prepare))
        }
        if (isInternalAudioMode() && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            TwitchStreamController.update(
                TwitchStreamStatus.PREPARING,
                getString(R.string.twitch_internal_audio_fallback)
            )
        }
        // Twitch exige H.264/AAC; deixa explicito para nao depender do default
        // do encoder do aparelho (que poderia escolher H.265 em alguns modelos).
        generic.setVideoCodec(VideoCodec.H264)
        generic.setAudioCodec(AudioCodec.AAC)
        generic.getGlInterface().setForceRender(true, 15)
        acquireStreamLocks()
        mainHandler.removeCallbacks(connectionTimeout)
        TwitchStreamController.update(
            TwitchStreamStatus.PREPARING,
            getString(R.string.twitch_connecting_fmt, if (endpointIndex == 0) "RTMPS" else "RTMP")
        )
        notifyStatus(getString(R.string.twitch_notif_connecting))
        Log.i(TAG, "startStream endpoint=${endpoints[endpointIndex]} (tentativa ${endpointIndex + 1}/${endpoints.size})")
        generic.startStream(endpoints[endpointIndex] + streamKeyValue)
        mainHandler.postDelayed(connectionTimeout, connectionTimeoutMs)
    }

    private fun failStream(reason: String) {
        Log.e(TAG, "failStream: ${safe(reason)}")
        mainHandler.removeCallbacks(connectionTimeout)
        retryingEndpoint = false
        failureInProgress = false
        TwitchStreamController.update(TwitchStreamStatus.ERROR, reason)
        notifyStatus(reason)
        cleanup(resetState = false)
        stopSelf()
    }

    private fun acquireStreamLocks() {
        if (wakeLock == null) {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AlertOverlay:TwitchStream")
                .apply { setReferenceCounted(false) }
        }
        runCatching { wakeLock?.acquire() }
        if (wifiLock == null) {
            val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
            wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "AlertOverlay:TwitchStream")
                .apply { setReferenceCounted(false) }
        }
        runCatching { wifiLock?.acquire() }
    }

    private fun releaseStreamLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
        wakeLock = null
        wifiLock = null
    }

    private fun isInternalAudioMode(): Boolean =
        audioMode == TwitchAudio.INTERNAL || audioMode == TwitchAudio.MIX

    private fun buildAudioSource(mp: MediaProjection): AudioSource = when (audioMode) {
        TwitchAudio.NONE -> NoAudioSource()
        TwitchAudio.MIC -> MicrophoneSource()
        TwitchAudio.INTERNAL ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) InternalAudioSource(mp)
            else MicrophoneSource()
        TwitchAudio.MIX ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MixAudioSource(mp)
            else MicrophoneSource()
    }

    private fun prepareStream(
        generic: GenericStream,
        quality: TwitchQuality,
        rotation: Int,
        fps: TwitchFps,
        audioRate: TwitchAudioRate
    ): Boolean {
        // 480p segue a recomendacao da Twitch com 30 fps.
        val effectiveFps = if (quality == TwitchQuality.P480) 30 else fps.value
        return generic.prepareVideo(
            quality.width,
            quality.height,
            quality.bitrate,
            effectiveFps,
            2,
            rotation
        ) && generic.prepareAudio(44_100, true, audioRate.bitrate, true, true)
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
        probeToken++
        mainHandler.removeCallbacks(connectionTimeout)
        releaseStreamLocks()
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
        Log.i(TAG, "onConnectionStarted endpoint=${endpoints[endpointIndex]}")
        TwitchStreamController.update(TwitchStreamStatus.PREPARING)
        notifyStatus(getString(R.string.twitch_notif_connecting))
    }

    override fun onConnectionSuccess() {
        Log.i(TAG, "onConnectionSuccess: ao vivo em ${endpoints[endpointIndex]}")
        mainHandler.removeCallbacks(connectionTimeout)
        retryingEndpoint = false
        failureInProgress = false
        TwitchStreamController.update(TwitchStreamStatus.LIVE)
        notifyStatus(getString(R.string.twitch_notif_live))
    }

    override fun onConnectionFailed(reason: String) {
        // Callback do RootEncoder pode chegar fora da main thread.
        Log.w(TAG, "onConnectionFailed endpoint=${endpoints[endpointIndex]} motivo=${safe(reason)}")
        failureInProgress = true
        mainHandler.post { handleConnectionFailure(reason) }
    }

    private fun handleConnectionFailure(reason: String) {
        if (stopping || TwitchStreamController.state.value.status == TwitchStreamStatus.ERROR) return
        mainHandler.removeCallbacks(connectionTimeout)
        if (firstFailureReason == null) firstFailureReason = reason
        val next = endpointIndex + 1
        val mp = projection
        // Android 14+: MediaProjection so' pode criar uma VirtualDisplay; recriar a
        // captura para outro ingest lancaria SecurityException. O ingest ja foi
        // escolhido pelo probe de rede, entao aqui mostramos o erro real.
        val canRetryEndpoint = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        if (canRetryEndpoint && next < endpoints.size && mp != null) {
            endpointIndex = next
            retryingEndpoint = true
            TwitchStreamController.update(
                TwitchStreamStatus.PREPARING,
                getString(R.string.twitch_fallback_ingest)
            )
            runCatching { stream?.stopStream() }
            runCatching { stream?.release() }
            stream = null
            try {
                startAttempt(mp)
                retryingEndpoint = false
                failureInProgress = false
            } catch (t: Throwable) {
                val first = firstFailureReason.orEmpty()
                failStream(getString(R.string.twitch_err_all_endpoints, t.message ?: reason, first))
            }
            return
        }
        val first = firstFailureReason
        val message = if (first != null && first != reason) {
            getString(R.string.twitch_err_all_endpoints, reason, first)
        } else {
            reason
        }
        failStream(message)
    }

    override fun onDisconnect() {
        Log.i(TAG, "onDisconnect status=${TwitchStreamController.state.value.status}")
        // Durante a conexao/retentativa o RtmpClient pode chamar onDisconnect
        // junto com onConnectionFailed; nesse caso o erro/fallback e' tratado
        // em onConnectionFailed e nao podemos encerrar como "Parado".
        if (retryingEndpoint || failureInProgress) return
        if (TwitchStreamController.state.value.status == TwitchStreamStatus.PREPARING) return
        if (TwitchStreamController.state.value.status != TwitchStreamStatus.ERROR) {
            TwitchStreamController.reset()
        }
        cleanup(resetState = false)
        stopSelf()
    }

    override fun onAuthError() {
        Log.e(TAG, "onAuthError (chave de transmissao recusada)")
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
