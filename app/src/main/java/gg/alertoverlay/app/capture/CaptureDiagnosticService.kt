package gg.alertoverlay.app.capture

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import gg.alertoverlay.app.MainActivity
import gg.alertoverlay.app.R
import gg.alertoverlay.app.overlay.OverlayCommands
import gg.alertoverlay.app.overlay.OverlayController
import gg.alertoverlay.app.overlay.OverlayService
import gg.alertoverlay.app.util.locString
import gg.alertoverlay.app.util.screenSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Teste local de captura com MediaProjection.
 *
 * O teste NAO tenta avaliar o app da Twitch (isso nao e' possivel de dentro do
 * app). Ele responde: "a projecao de tela do Android, com consentimento do
 * usuario, inclui a janela SYSTEM_ALERT_WINDOW?".
 *
 * Fluxo: esconde o overlay -> captura quadro A -> mostra o overlay -> captura
 * quadro B -> compara os pixels dentro da area do overlay.
 */
class CaptureDiagnosticService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        startAsForeground()

        if (resultCode != Activity.RESULT_OK || data == null) {
            publishError(locString(R.string.toast_capture_consent_denied))
            stopSelf()
            return START_NOT_STICKY
        }
        if (job == null) {
            job = scope.launch { runCapture(resultCode, data) }
        }
        return START_NOT_STICKY
    }

    private fun startAsForeground() {
        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle(locString(R.string.app_name))
            .setContentText(locString(R.string.capture_running))
            .setOngoing(true)
            .setContentIntent(pi)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private suspend fun runCapture(resultCode: Int, data: Intent) {
        val screen = screenSize()
        val w = screen.width
        val h = screen.height
        var frameAFile: String? = null
        var frameBFile: String? = null
        try {
            val state = OverlayController.state.value
            val initialRect = state.overlayRect
            if (!state.serviceRunning || initialRect == null) {
                publish(
                    CaptureAnalyzer.errorReport(
                        w, h, null,
                        locString(R.string.capture_need_overlay)
                    )
                )
                return
            }

            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mp = mpm.getMediaProjection(resultCode, data)
            if (mp == null) {
                publish(
                    CaptureAnalyzer.errorReport(w, h, initialRect, locString(R.string.capture_err_projection_null))
                )
                return
            }
            projection = mp
            val cb = object : MediaProjection.Callback() {
                override fun onStop() {
                    // Usuario ou sistema encerrou a projecao.
                }
            }
            projectionCallback = cb
            mp.registerCallback(cb, Handler(Looper.getMainLooper()))

            val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
            imageReader = reader
            val dpi = resources.displayMetrics.densityDpi
            virtualDisplay = mp.createVirtualDisplay(
                "LivePixCaptureDiag",
                w, h, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface, null, null
            )

            // 1) Overlay oculto -> quadro A
            OverlayCommands.hide(this@CaptureDiagnosticService)
            delay(700)
            val bitmapA = withContext(Dispatchers.Default) { grabFrame(reader, w, h) }
                ?: throw IllegalStateException(locString(R.string.capture_err_grab_frame_a))

            // 2) Overlay visivel -> quadro B
            OverlayCommands.show(this@CaptureDiagnosticService)
            delay(800)
            val bitmapB = withContext(Dispatchers.Default) { grabFrame(reader, w, h) }
                ?: throw IllegalStateException(locString(R.string.capture_err_grab_frame_b))

            val rect: Rect? = OverlayController.state.value.overlayRect ?: initialRect

            val dir = File(filesDir, "captures").apply { mkdirs() }
            val ts = System.currentTimeMillis()
            val fa = File(dir, "capture_${ts}_a.png")
            val fb = File(dir, "capture_${ts}_b.png")
            withContext(Dispatchers.IO) {
                fa.outputStream().use { bitmapA.compress(Bitmap.CompressFormat.PNG, 100, it) }
                fb.outputStream().use { bitmapB.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            frameAFile = fa.absolutePath
            frameBFile = fb.absolutePath
            bitmapA.recycle()
            bitmapB.recycle()

            // Pequena pausa para a UI/overlay assentar antes da analise.
            delay(200)
            val report = withContext(Dispatchers.Default) {
                val a = android.graphics.BitmapFactory.decodeFile(fa.absolutePath)
                val b = android.graphics.BitmapFactory.decodeFile(fb.absolutePath)
                if (a == null || b == null) {
                    CaptureAnalyzer.errorReport(w, h, rect, locString(R.string.capture_err_reread_frames))
                } else {
                    val r = CaptureAnalyzer.analyze(this@CaptureDiagnosticService, a, b, rect, frameAFile, frameBFile)
                    a.recycle()
                    b.recycle()
                    r
                }
            }
            publish(withReportFile(report, dir, ts))
        } catch (t: Throwable) {
            publish(
                CaptureAnalyzer.errorReport(
                    w, h, OverlayController.state.value.overlayRect,
                    locString(R.string.capture_err_failed_fmt, t.message ?: t.javaClass.simpleName),
                    frameAFile, frameBFile
                )
            )
        } finally {
            cleanupProjection()
            // Garante que o overlay volte a ficar visivel ao final do teste.
            if (OverlayController.state.value.serviceRunning &&
                !OverlayController.state.value.windowVisible
            ) {
                OverlayCommands.show(this@CaptureDiagnosticService)
            }
            stopSelf()
        }
    }

    private fun withReportFile(report: CaptureReport, dir: File, ts: Long): CaptureReport {
        val file = File(dir, "capture_$ts.txt")
        runCatching { file.writeText(report.toText(this@CaptureDiagnosticService)) }
        return report.copy(reportFile = file.absolutePath)
    }

    private fun publish(report: CaptureReport) {
        OverlayController.setCaptureReport(report)
    }

    private fun publishError(message: String) {
        val s = screenSize()
        publish(
            CaptureAnalyzer.errorReport(s.width, s.height, OverlayController.state.value.overlayRect, message)
        )
    }

    /** Captura o quadro mais recente do ImageReader convertendo-o em Bitmap. */
    private suspend fun grabFrame(reader: ImageReader, w: Int, h: Int): Bitmap? {
        // Descarta quadros antigos para evitar pegar um quadro anterior a troca de estado.
        repeat(3) {
            val old = runCatching { reader.acquireLatestImage() }.getOrNull()
            old?.close()
            delay(30)
        }
        repeat(40) {
            val img = runCatching { reader.acquireLatestImage() }.getOrNull()
            if (img != null) {
                return try {
                    imageToBitmap(img, w, h)
                } finally {
                    img.close()
                }
            }
            delay(40)
        }
        return null
    }

    private fun imageToBitmap(image: Image, w: Int, h: Int): Bitmap {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * w
        val paddedWidth = w + rowPadding / pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, h, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(buffer)
        if (paddedWidth == w) return padded
        val cropped = Bitmap.createBitmap(padded, 0, 0, w, h)
        padded.recycle()
        return cropped
    }

    private fun cleanupProjection() {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
        val mp = projection
        val cb = projectionCallback
        if (mp != null && cb != null) runCatching { mp.unregisterCallback(cb) }
        runCatching { mp?.stop() }
        projection = null
        projectionCallback = null
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    locString(R.string.capture_channel_title),
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = locString(R.string.capture_channel_desc) }
                nm.createNotificationChannel(ch)
            }
        }
    }

    override fun onDestroy() {
        cleanupProjection()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "livepix_capture"
        const val NOTIF_ID = 4202
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        fun start(context: Context, resultCode: Int, data: Intent) {
            val i = Intent(context, CaptureDiagnosticService::class.java)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_RESULT_DATA, data)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i)
            } else {
                context.startService(i)
            }
        }
    }
}
