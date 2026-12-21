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
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.pedro.common.AudioCodec
import com.pedro.common.ConnectChecker
import com.pedro.common.VideoCodec
import com.pedro.encoder.input.sources.audio.AudioSource
import com.pedro.encoder.input.sources.audio.InternalAudioSource
import com.pedro.encoder.input.sources.audio.MicrophoneSource
import com.pedro.encoder.input.sources.audio.MixAudioSource
import com.pedro.encoder.input.sources.audio.NoAudioSource
import com.pedro.encoder.input.sources.video.ScreenSource
import com.pedro.library.generic.GenericStream
import com.pedro.library.view.GlStreamInterface
import gg.alertoverlay.app.MainActivity
import gg.alertoverlay.app.R
import gg.alertoverlay.app.capture.CaptureDiagnosticService
import gg.alertoverlay.app.util.locString

/**
 * Transmite a tela do aparelho para a Twitch (RootEncoder).
 *
 * Fluxo (v2.7):
 *  1. servico em primeiro plano + MediaProjection;
 *  2. teste de rede (DNS/TCP/TLS) escolhe o ingest ANTES de capturar a tela;
 *  3. RTMPS: abre um tunel TLS local ([RtmpsTunnel]) e o RootEncoder fala RTMP
 *     simples com 127.0.0.1; RTMP: conecta direto;
 *  4. timeout de 30 s, erro real na tela e no Logcat (tag TwitchStreamService).
 *
 * Nao ha troca de servidor depois que a captura comecou: no Android 14+ o
 * MediaProjection so' aceita uma VirtualDisplay. A stream key nunca vai para
 * log, notificacao ou backup.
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
        private const val CONNECT_TIMEOUT_MS = 30_000L
        private const val MAX_BITRATE = 6_000_000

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

    private val mainHandler = Handler(Looper.getMainLooper())
    private var notificationManager: NotificationManager? = null

    private var projection: MediaProjection? = null
    private var stream: GenericStream? = null
    private var tunnel: RtmpsTunnel? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    private var audioMode = TwitchAudio.MIX
    private var streamKeyValue = ""
    private var streamQuality = TwitchQuality.P720
    private var streamFps = TwitchFps.FPS30
    private var streamAudioRate = TwitchAudioRate.B128
    private var streamRotation = 0

    /** true depois do cleanup: callbacks atrasados do RootEncoder sao ignorados. */
    @Volatile
    private var finished = false

    /** Invalida o teste de rede pendente quando o servico para. */
    @Volatile
    private var runToken = 0

    /** Motivo real de uma falha no tunel TLS (mais claro que o erro do RootEncoder). */
    @Volatile
    private var tunnelError: String? = null

    private val connectionTimeout = Runnable {
        if (!finished && TwitchStreamController.state.value.status == TwitchStreamStatus.PREPARING) {
            failStream(connectFailureMessage(getString(R.string.twitch_err_connect_timeout)))
        }
    }

    private val projectionCallbackRef = object : MediaProjection.Callback() {
        override fun onStop() {
            Log.i(TAG, "MediaProjection parada pelo sistema/usuario")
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
            Log.e(TAG, "startForeground falhou", t)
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

    // ------------------------------------------------------------------ fluxo

    private fun startStreaming(
        resultCode: Int,
        resultData: Intent,
        key: String,
        quality: TwitchQuality
    ) {
        finished = false
        tunnelError = null
        TwitchStreamController.update(TwitchStreamStatus.PREPARING)
        try {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mp = manager.getMediaProjection(resultCode, resultData)
                ?: throw IllegalStateException(getString(R.string.twitch_err_projection))
            projection = mp
            // Android 14+: o callback precisa estar registrado antes da VirtualDisplay.
            mp.registerCallback(projectionCallbackRef, mainHandler)

            streamKeyValue = key
            streamQuality = quality
            val portrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
            streamRotation = if (portrait) 90 else 0
            probeAndStart(mp)
        } catch (t: Throwable) {
            Log.e(TAG, "startStreaming falhou", t)
            failStream(safe(t.message).ifBlank { getString(R.string.twitch_err_start) })
        }
    }

    /** Escolhe um ingest alcancavel (fora da main thread) e so' depois inicia a captura. */
    private fun probeAndStart(mp: MediaProjection) {
        TwitchStreamController.update(
            TwitchStreamStatus.PREPARING,
            getString(R.string.twitch_probing)
        )
        val token = ++runToken
        Thread({
            val details = mutableListOf<String>()
            var chosen: IngestTarget? = null
            for (target in TwitchIngestProbe.targets) {
                val r = TwitchIngestProbe.probe(target)
                Log.i(TAG, "probe: ${r.detail}")
                details += r.detail
                if (r.reachable) {
                    chosen = target
                    break
                }
            }
            mainHandler.post {
                if (token != runToken || finished) return@post
                val target = chosen
                if (target == null) {
                    failStream(getString(R.string.twitch_err_probe_fmt, details.joinToString("; ")))
                } else {
                    try {
                        startAttempt(mp, target)
                    } catch (t: Throwable) {
                        Log.e(TAG, "startAttempt falhou", t)
                        failStream(safe(t.message).ifBlank { getString(R.string.twitch_err_start) })
                    }
                }
            }
        }, "twitch-probe").apply {
            isDaemon = true
            start()
        }
    }

    private fun startAttempt(mp: MediaProjection, target: IngestTarget) {
        // No RootEncoder 2.5.x as fontes precisam existir ANTES de
        // prepareVideo/prepareAudio: o prepare chama source.init(...), e
        // changeVideoSource/changeAudioSource nao inicializam a fonte nova
        // quando ela e' trocada antes de startStream.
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
        // ScreenSource: quem manda na orientacao e' o MediaProjection. O
        // prepareVideo(rotation=0) deixava a camera em 270 graus e o video
        // saia girado/esticado no modo paisagem.
        (generic.getGlInterface() as? GlStreamInterface)?.apply {
            autoHandleOrientation = false
            setCameraOrientation(0)
        }
        generic.getGlInterface().setForceRender(true, 15)
        acquireStreamLocks()

        val url = buildIngestUrl(target)
        mainHandler.removeCallbacks(connectionTimeout)
        TwitchStreamController.update(
            TwitchStreamStatus.PREPARING,
            getString(R.string.twitch_connecting_fmt, target.label)
        )
        notifyStatus(getString(R.string.twitch_notif_connecting))
        Log.i(TAG, "startStream via ${target.label} ${target.host}:${target.port}")
        generic.startStream(url)
        mainHandler.postDelayed(connectionTimeout, CONNECT_TIMEOUT_MS)
    }

    /**
     * RTMPS: sobe o tunel TLS local e devolve a URL RTMP de 127.0.0.1.
     * RTMP: URL direta. O sufixo "/app/<key>" e' o padrao da Twitch.
     */
    private fun buildIngestUrl(target: IngestTarget): String {
        if (!target.secure) {
            return "rtmp://${target.host}:${target.port}/app/$streamKeyValue"
        }
        val t = RtmpsTunnel(
            remoteConnector = { SecureSocketConnector.connect(target.host, target.port) },
            onClosed = { reason -> if (reason != null) tunnelError = reason }
        )
        tunnel = t
        val localPort = t.start()
        return "rtmp://127.0.0.1:$localPort/app/$streamKeyValue"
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
        // 60 fps precisa de mais bitrate para nao ficar borrado; limite de 6 Mbps.
        val bitrate = if (effectiveFps >= 60) {
            minOf(quality.bitrate * 3 / 2, MAX_BITRATE)
        } else {
            quality.bitrate
        }
        return generic.prepareVideo(
            quality.width,
            quality.height,
            bitrate,
            effectiveFps,
            2,
            rotation
        ) && generic.prepareAudio(44_100, true, audioRate.bitrate, true, true)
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

    // ----------------------------------------------------------- erro / limpeza

    /** Remove a stream key de qualquer texto antes de ir para a tela ou o Logcat. */
    private fun safe(text: String?): String {
        val t = text.orEmpty()
        return if (streamKeyValue.isNotBlank()) t.replace(streamKeyValue, "***") else t
    }

    private fun connectFailureMessage(fallback: String): String {
        val tErr = tunnelError
        return if (tErr != null) getString(R.string.twitch_err_tunnel_fmt, tErr) else safe(fallback)
    }

    private fun failStream(reason: String) {
        if (finished) return
        val msg = safe(reason)
        Log.e(TAG, "failStream: $msg")
        TwitchStreamController.update(TwitchStreamStatus.ERROR, msg)
        notifyStatus(msg)
        cleanup(resetState = false)
        stopSelf()
    }

    private fun cleanup(resetState: Boolean) {
        runToken++
        mainHandler.removeCallbacks(connectionTimeout)
        if (!finished) {
            finished = true
            releaseStreamLocks()
            runCatching { tunnel?.close() }
            tunnel = null
            runCatching {
                stream?.let { s ->
                    if (s.isStreaming) s.stopStream()
                    s.release()
                }
            }
            stream = null
            runCatching {
                projection?.unregisterCallback(projectionCallbackRef)
                projection?.stop()
            }
            projection = null
            runCatching {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            }
        }
        if (resetState) TwitchStreamController.reset()
    }

    override fun onDestroy() {
        cleanup(resetState = false)
        super.onDestroy()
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

    // -------------------------------------------------------------- notificacao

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

    // ------------------------------------------------------------ ConnectChecker

    override fun onConnectionStarted(url: String) {
        // Nao registrar a url: ela contem a stream key.
        Log.i(TAG, "onConnectionStarted")
    }

    override fun onConnectionSuccess() {
        Log.i(TAG, "onConnectionSuccess: ao vivo")
        mainHandler.post {
            if (finished) return@post
            mainHandler.removeCallbacks(connectionTimeout)
            TwitchStreamController.update(TwitchStreamStatus.LIVE)
            notifyStatus(getString(R.string.twitch_notif_live))
        }
    }

    override fun onConnectionFailed(reason: String) {
        // Callback do RootEncoder pode chegar fora da main thread.
        Log.w(TAG, "onConnectionFailed: ${safe(reason)} tunel=${safe(tunnelError)}")
        mainHandler.post {
            if (finished) return@post
            failStream(connectFailureMessage(reason))
        }
    }

    override fun onDisconnect() {
        Log.i(TAG, "onDisconnect status=${TwitchStreamController.state.value.status}")
        mainHandler.post {
            if (finished) return@post
            // Queda no meio da live. Durante a conexao, quem trata e' onConnectionFailed/timeout.
            if (TwitchStreamController.state.value.status == TwitchStreamStatus.LIVE) {
                failStream(connectFailureMessage(getString(R.string.twitch_err_dropped)))
            }
        }
    }

    override fun onAuthError() {
        Log.e(TAG, "onAuthError (chave de transmissao recusada)")
        mainHandler.post {
            if (!finished) failStream(getString(R.string.twitch_err_auth))
        }
    }

    override fun onAuthSuccess() = Unit

    override fun onNewBitrate(bitrate: Long) {
        val kbps = (bitrate / 1000L).toInt().coerceAtLeast(0)
        TwitchStreamController.updateBitrate(kbps)
        val stats = runCatching {
            val c = stream?.getStreamClient()
            c?.let {
                "${it.getSentVideoFrames()} quadros de video enviados, ${it.getDroppedVideoFrames()} descartados"
            }
        }.getOrNull()
        Log.i(TAG, "onNewBitrate: ${kbps} kbps${if (stats != null) " ($stats)" else ""}")
    }
}
