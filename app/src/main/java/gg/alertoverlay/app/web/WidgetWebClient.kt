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
    private val pageHostProvider: () -> String?,
    private val events: WidgetEvents
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val uri = request.url
        if (isAllowedHost(uri.host, pageHostProvider())) return false
        val scheme = uri.scheme?.lowercase()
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
        if (!isAllowedHost(host, pageHostProvider())) return
        events.onWidgetLoaded()
        val script = scriptProvider()
        if (script.isNotBlank()) {
            view.evaluateJavascript(script, null)
            // O observador define __lpSetMessageScale; reaplica a escala salva.
            val scale = messageScaleProvider().coerceIn(0.1f, 2f)
            view.evaluateJavascript(
                "(function(){try{if(window.__lpSetMessageScale)window.__lpSetMessageScale($scale);}catch(e){}})();",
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
        val message = describeError(error.errorCode, error.description?.toString())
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
            events.onWidgetError("O widget respondeu HTTP $code.")
        }
    }

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        // Nao chamar handler.proceed(): certificado invalido = conexao cancelada.
        handler.cancel()
        events.onWidgetError("Certificado SSL invalido para o widget.")
    }

    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        Log.e(TAG, "renderizador do WebView encerrado (crash=${detail.didCrash()})")
        events.onWidgetError("O renderizador da WebView foi encerrado pelo sistema. Recarregando…")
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

        private fun describeError(code: Int, description: String?): String {
            val base = when (code) {
                android.webkit.WebViewClient.ERROR_HOST_LOOKUP -> "Sem conexao com o servidor (DNS)."
                android.webkit.WebViewClient.ERROR_CONNECT -> "Nao foi possivel conectar ao servidor."
                android.webkit.WebViewClient.ERROR_TIMEOUT -> "Tempo esgotado ao carregar o widget."
                android.webkit.WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> "Falha no handshake SSL."
                android.webkit.WebViewClient.ERROR_BAD_URL -> "Endereco do widget invalido."
                android.webkit.WebViewClient.ERROR_UNSUPPORTED_SCHEME -> "Esquema de URL nao suportado."
                android.webkit.WebViewClient.ERROR_REDIRECT_LOOP -> "Loop de redirecionamento."
                android.webkit.WebViewClient.ERROR_IO -> "Erro de entrada/saida."
                else -> "Falha ao carregar o widget (codigo $code)."
            }
            return if (description.isNullOrBlank()) base else "$base $description"
        }
    }
}
