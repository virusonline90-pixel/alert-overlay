package gg.alertoverlay.app.web

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.View.MeasureSpec
import android.webkit.WebSettings
import android.webkit.WebView
import gg.alertoverlay.app.R
import gg.alertoverlay.app.util.locString
import gg.alertoverlay.app.alerts.AlertEvent
import gg.alertoverlay.app.storage.WIDGET_URL
import kotlin.math.min

/**
 * WebView transparente dedicada exclusivamente ao widget oficial do LivePix.
 * Sem barra de endereco, abas, zoom ou controles de navegador.
 *
 * Reconexao: em caso de erro de pagina principal, recarrega com backoff
 * exponencial (2s, 4s, 8s ... ate 60s). O contador e' publicado via
 * [WidgetEvents.onWidgetRetry] para a UI.
 */
@SuppressLint("SetJavaScriptEnabled")
class WidgetWebView(
    context: Context,
    private val events: WidgetEvents,
    private val onAlert: (AlertEvent) -> Unit
) : WebView(context) {

    private val handler = Handler(Looper.getMainLooper())
    private var attempt = 0
    private var destroyed = false
    private var retryPending = false
    private var lastError: String? = null
    private var messageScale: Float = 1f
    private var alertScale: Float = 1f
    private var pageUrl: String = WIDGET_URL
    private var pageHost: String? =
        WIDGET_URL.takeIf { it.isNotBlank() }
            ?.let { runCatching { android.net.Uri.parse(it).host }.getOrNull() }

    private val retryRunnable = Runnable {
        if (destroyed) return@Runnable
        retryPending = false
        loadWidget()
    }

    private val tickRunnable = object : Runnable {
        private var remaining = 0
        override fun run() {
            if (destroyed || !retryPending) return
            if (remaining > 0) {
                events.onWidgetRetry(remaining)
                remaining -= 1
                handler.postDelayed(this, 1000L)
            } else {
                events.onWidgetRetry(0)
            }
        }
        fun start(seconds: Int) {
            remaining = seconds
            handler.removeCallbacks(this)
            handler.post(this)
        }
    }

    init {
        setBackgroundColor(Color.TRANSPARENT)
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        setLayerType(View.LAYER_TYPE_HARDWARE, null)

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = false
            loadsImagesAutomatically = true
            // Necessario para os alertas com audio tocarem sem toque do usuario.
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            displayZoomControls = false
            setSupportZoom(false)
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = userAgentString + " LivePixOverlay/1.0"
        }

        addJavascriptInterface(
            AlertJsBridge(
                onAlert = { event -> if (!destroyed) onAlert(event) },
                onReady = { url -> if (!destroyed) events.onWidgetReady(url) }
            ),
            AlertJsBridge.NAME
        )

        webViewClient = WidgetWebClient(
            context = context,
            scriptProvider = { scriptText(context) },
            messageScaleProvider = { messageScale },
            pageHostProvider = { pageHost },
            events = object : WidgetEvents {
                override fun onWidgetLoaded() {
                    attempt = 0
                    lastError = null
                    cancelRetry()
                    events.onWidgetLoaded()
                }

                override fun onWidgetReady(url: String) {
                    events.onWidgetReady(url)
                }

                override fun onWidgetError(message: String) {
                    handleLoadError(message)
                }

                override fun onWidgetRetry(seconds: Int) = events.onWidgetRetry(seconds)

                override fun onBlockedNavigation(url: String) {
                    events.onBlockedNavigation(url)
                }
            }
        )
    }

    /**
     * Carrega a URL configurada para esta janela. Qualquer endereco http/https
     * e' aceito. Sem URL configurada, nada e' carregado e a janela orienta o
     * usuario a informar uma URL na aba Janelas (nao ha link padrao embutido).
     */
    fun loadWidget(url: String = pageUrl) {
        if (destroyed) return
        val target = url.trim()
        pageUrl = target
        attempt = 0
        cancelRetry()
        if (target.isEmpty()) {
            pageHost = null
            lastError = null
            runCatching {
                stopLoading()
                loadUrl("about:blank")
            }
            events.onWidgetError(context.locString(R.string.overlay_url_required))
            return
        }
        pageHost = runCatching { android.net.Uri.parse(target).host }.getOrNull()
        runCatching { loadUrl(target) }
            .onFailure { handleLoadError(context.locString(R.string.overlay_load_start_failed)) }
    }

    fun reloadWidget() {
        if (destroyed) return
        attempt = 0
        lastError = null
        cancelRetry()
        loadWidget(pageUrl)
    }

    fun currentPageUrl(): String = pageUrl

    fun currentUrlSafe(): String? = if (destroyed) null else runCatching { url }.getOrNull()

    /**
     * Ajusta somente o tamanho do texto da mensagem do alerta (o cartao e a
     * janela nao mudam). Aplica no cartao nativo (via AlertSettings) e no
     * cartao real do widget por CSS injetado (best-effort).
     */
    fun setMessageScale(scale: Float) {
        val clamped = scale.coerceIn(0.1f, 2f)
        if (destroyed) return
        messageScale = clamped
        evaluateJavascript(
            "(function(){try{if(window.__lpSetMessageScale)window.__lpSetMessageScale($clamped);}catch(e){}})();",
            null
        )
    }

    /**
     * Ajusta o tamanho do alerta real do LivePix (10% a 200%) escalando o
     * proprio WebView, como um zoom visual de navegador. O WebView e' medido
     * com largura minima de 600 CSS px (largura nativa do cartao do widget),
     * centralizado no container e depois escalado: em 100% o cartao ocupa a
     * largura da janela sem ser cortado nas laterais, mesmo em janelas com
     * menos de 600 dp. A janela e a barra de controles nao mudam.
     */
    fun setAlertScale(scale: Float) {
        val clamped = scale.coerceIn(0.1f, 2f)
        if (destroyed) return
        if (alertScale == clamped) return
        alertScale = clamped
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val modeW = MeasureSpec.getMode(widthMeasureSpec)
        val parentW = MeasureSpec.getSize(widthMeasureSpec)
        val parentH = MeasureSpec.getSize(heightMeasureSpec)
        if (modeW != MeasureSpec.EXACTLY || parentW <= 0 || parentH <= 0) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            val cardW = cardWidthPx()
            val fit = if (measuredWidth < cardW) measuredWidth.toFloat() / cardW else 1f
            val eff = (alertScale * fit).coerceAtLeast(0.05f)
            scaleX = eff
            scaleY = eff
            return
        }
        val cardW = cardWidthPx()
        val virtualW = maxOf(parentW, cardW)
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(virtualW, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(parentH, MeasureSpec.EXACTLY)
        )
        val fit = if (parentW < cardW) parentW.toFloat() / cardW else 1f
        val eff = (alertScale * fit).coerceAtLeast(0.05f)
        // Pivot padrao e' o centro; o pai (Gravity.CENTER) centraliza o View
        // com largura virtual maior que a janela.
        scaleX = eff
        scaleY = eff
    }

    private fun cardWidthPx(): Int =
        (CARD_WIDTH_CSS * resources.displayMetrics.density).toInt().coerceAtLeast(1)

    private fun handleLoadError(message: String) {
        if (destroyed) return
        lastError = message
        events.onWidgetError(message)
        scheduleRetry()
    }

    private fun scheduleRetry() {
        if (destroyed || retryPending) return
        retryPending = true
        attempt += 1
        // 2, 4, 8, 16, 32, 60, 60...
        val seconds = min(60, 2 shl min(attempt - 1, 5))
        events.onWidgetRetry(seconds)
        handler.removeCallbacks(retryRunnable)
        handler.postDelayed(retryRunnable, seconds * 1000L)
        tickRunnable.start(seconds - 1)
    }

    private fun cancelRetry() {
        retryPending = false
        handler.removeCallbacks(retryRunnable)
        handler.removeCallbacks(tickRunnable)
        events.onWidgetRetry(0)
    }

    /** Encerra a WebView de forma segura (chamado ao destruir o servico). */
    fun shutdown() {
        if (destroyed) return
        destroyed = true
        handler.removeCallbacksAndMessages(null)
        runCatching {
            stopLoading()
            loadUrl("about:blank")
            removeJavascriptInterface(AlertJsBridge.NAME)
            webViewClient = android.webkit.WebViewClient()
            removeAllViews()
            destroy()
        }
    }

    companion object {
        /** Largura nativa do cartao do template oficial do widget, em CSS px. */
        private const val CARD_WIDTH_CSS = 600f

        @Volatile
        private var cachedScript: String? = null

        fun scriptText(context: Context): String {
            cachedScript?.let { return it }
            val text = runCatching {
                context.applicationContext.assets.open("dom_observer.js")
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.getOrDefault("")
            cachedScript = text
            return text
        }
    }
}
