package gg.alertoverlay.app.web

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.util.Log
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import gg.alertoverlay.app.R
import gg.alertoverlay.app.util.locString

interface WidgetEvents {
    fun onWidgetLoaded()
    fun onWidgetReady(url: String)
    fun onWidgetError(message: String)
    fun onWidgetRetry(seconds: Int)
    fun onBlockedNavigation(url: String)
}

/**
 * WebViewClient restrito ao dominio do widget.
 *
 * - Nunca ignora erros de SSL (onReceivedSslError mantem o comportamento padrao
 *   de cancelar a conexao).
 * - Navegacoes para fora do dominio da URL configurada sao abertas no
 *   navegador padrao (e nao dentro do overlay), evitando que a janela saia do
 *   site configurado.
 */
class WidgetWebClient(
    private val context: Context,
    private val scriptProvider: () -> String,
    private val messageScaleProvider: () -> Float,
    private val alertScaleProvider: () -> Float,
    private val controlsVisibleProvider: () -> Boolean,
    private val pageHostProvider: () -> String?,
    private val events: WidgetEvents
) : WebViewClient() {

    // Hosts alcancados por redirecionamentos da navegacao inicial (ex.: URL de
    // imagem/QR code que redireciona para um CDN). Zerado a cada novo loadWidget.
    private val redirectHosts = mutableSetOf<String>()

    fun beginNavigation() {
        redirectHosts.clear()
    }

    private fun isTrustedHost(host: String?): Boolean {
        if (isAllowedHost(host, pageHostProvider())) return true
        val h = host?.lowercase()?.removePrefix("www.") ?: return false
        return h in redirectHosts
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val uri = request.url
        if (isTrustedHost(uri.host)) return false
        val scheme = uri.scheme?.lowercase()
        // Redirecionamento do servidor (sem toque do usuario) na pagina
        // principal faz parte da URL que o usuario configurou: segue dentro da
        // janela em vez de abrir o navegador e deixar a janela vazia.
        if (request.isForMainFrame && request.isRedirect && !request.hasGesture() &&
            (scheme == "http" || scheme == "https")
        ) {
            uri.host?.lowercase()?.removePrefix("www.")?.let { redirectHosts.add(it) }
            return false
        }
        if (scheme == "http" || scheme == "https") {
            events.onBlockedNavigation(uri.toString())
            openExternally(uri)
        }
        // qualquer outro esquema (intent:, javascript:, file:) e' bloqueado
        return true
    }

    override fun onPageFinished(view: WebView, url: String) {
        super.onPageFinished(view, url)
        val host = runCatching { Uri.parse(url).host }.getOrNull()
        if (!isTrustedHost(host)) return
        events.onWidgetLoaded()
        // Pagina que e' so uma imagem (ex.: QR code): preenche a janela inteira
        // mantendo a proporcao, sem recorte nem margens do visualizador padrao.
        view.evaluateJavascript(IMAGE_DOC_JS, null)
        val script = scriptProvider()
        if (script.isNotBlank()) {
            view.evaluateJavascript(script, null)
            // O observador define __lpSetMessageScale; reaplica a escala salva.
            val scale = messageScaleProvider().coerceIn(0.1f, 2f)
            view.evaluateJavascript(
                "(function(){try{if(window.__lpSetMessageScale)window.__lpSetMessageScale($scale);}catch(e){}})();",
                null
            )
            // Estado da janela: faixa dos controles e escala do alerta.
            val showControls = controlsVisibleProvider()
            val alertScale = alertScaleProvider().coerceIn(0.1f, 2f)
            view.evaluateJavascript(
                "(function(){try{" +
                    "if(window.__lpSetControlsVisible)window.__lpSetControlsVisible($showControls);" +
                    "if(window.__lpSetAlertScale)window.__lpSetAlertScale($alertScale);" +
                    "}catch(e){}})();",
                null
            )
        }
    }

    override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: WebResourceError
    ) {
        super.onReceivedError(view, request, error)
        if (!request.isForMainFrame) return
        val message = describeError(context, error.errorCode, error.description?.toString())
        Log.w(TAG, "erro ao carregar widget: $message")
        events.onWidgetError(message)
    }

    override fun onReceivedHttpError(
        view: WebView,
        request: WebResourceRequest,
        errorResponse: WebResourceResponse
    ) {
        super.onReceivedHttpError(view, request, errorResponse)
        if (!request.isForMainFrame) return
        val code = errorResponse.statusCode
        if (code >= 400) {
            events.onWidgetError(context.locString(R.string.widget_http_error, code))
        }
    }

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        // Nao chamar handler.proceed(): certificado invalido = conexao cancelada.
        handler.cancel()
        events.onWidgetError(context.locString(R.string.widget_ssl_invalid))
    }

    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        Log.e(TAG, "renderizador do WebView encerrado (crash=${detail.didCrash()})")
        events.onWidgetError(context.locString(R.string.widget_renderer_gone))
        return true
    }

    private fun openExternally(uri: Uri) {
        runCatching {
            val i = Intent(Intent.ACTION_VIEW, uri)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
        }.onFailure { Log.w(TAG, "nao foi possivel abrir link externo: $uri") }
    }

    companion object {
        private const val TAG = "WidgetWebClient"

        private const val IMAGE_DOC_JS =
            "(function(){try{if(!document.contentType||document.contentType.indexOf('image/')!==0)return;" +
                "var i=document.images&&document.images[0];if(!i)return;" +
                "var s=document.createElement('style');" +
                "s.textContent='html,body{margin:0!important;width:100%!important;height:100%!important;" +
                "overflow:hidden!important;background:transparent!important;}" +
                "img{position:fixed!important;inset:0!important;margin:0!important;width:100%!important;" +
                "height:100%!important;max-width:none!important;max-height:none!important;" +
                "object-fit:contain!important;cursor:default!important;}';" +
                "document.head.appendChild(s);}catch(e){}})();"

        /**
         * Considera permitido o proprio host configurado e seus subdominios
         * (ignorando o prefixo "www."). Os demais links abrem no navegador.
         */
        fun isAllowedHost(host: String?, baseHost: String?): Boolean {
            if (host.isNullOrBlank() || baseHost.isNullOrBlank()) return false
            val h = host.lowercase().removePrefix("www.")
            val b = baseHost.lowercase().removePrefix("www.")
            return h == b || h.endsWith(".$b") || b.endsWith(".$h")
        }

        private fun describeError(context: android.content.Context, code: Int, description: String?): String {
            val base = when (code) {
                android.webkit.WebViewClient.ERROR_HOST_LOOKUP -> context.locString(R.string.widget_err_dns)
                android.webkit.WebViewClient.ERROR_CONNECT -> context.locString(R.string.widget_err_connect)
                android.webkit.WebViewClient.ERROR_TIMEOUT -> context.locString(R.string.widget_err_timeout)
                android.webkit.WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> context.locString(R.string.widget_err_ssl_handshake)
                android.webkit.WebViewClient.ERROR_BAD_URL -> context.locString(R.string.widget_err_bad_url)
                android.webkit.WebViewClient.ERROR_UNSUPPORTED_SCHEME -> context.locString(R.string.widget_err_scheme)
                android.webkit.WebViewClient.ERROR_REDIRECT_LOOP -> context.locString(R.string.widget_err_redirect)
                android.webkit.WebViewClient.ERROR_IO -> context.locString(R.string.widget_err_io)
                else -> context.locString(R.string.widget_err_generic, code)
            }
            return if (description.isNullOrBlank()) base else "$base $description"
        }
    }
}
