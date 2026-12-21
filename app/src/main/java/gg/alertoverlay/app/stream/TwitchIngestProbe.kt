package gg.alertoverlay.app.stream

import android.util.Log
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

data class ProbeResult(val reachable: Boolean, val detail: String)

/**
 * Teste de rede ANTES de iniciar a captura de tela: DNS, TCP e (para rtmps) TLS.
 *
 * No Android 14+ o MediaProjection so' pode criar uma VirtualDisplay uma vez,
 * entao nao da' para "tentar de novo" com outro ingest depois que a captura
 * comecou. Por isso o ingest e' escolhido aqui, antes, e o motivo da falha
 * (DNS, porta bloqueada, TLS) aparece na tela em vez de "Conectando" eterno.
 *
 * Deve ser chamado fora da main thread. Nao recebe nem registra a stream key.
 */
object TwitchIngestProbe {
    private const val TAG = "TwitchIngestProbe"
    private const val TIMEOUT_MS = 6_000

    fun probe(endpointUrl: String): ProbeResult {
        val uri = runCatching { URI(endpointUrl) }.getOrNull()
        val host = uri?.host
        if (uri == null || host.isNullOrBlank()) {
            return ProbeResult(false, "invalid endpoint")
        }
        val secure = uri.scheme.equals("rtmps", ignoreCase = true)
        val port = if (uri.port > 0) uri.port else if (secure) 443 else 1935

        val address = try {
            InetAddress.getByName(host)
        } catch (t: Throwable) {
            Log.w(TAG, "DNS falhou para $host", t)
            return ProbeResult(false, "DNS failed for $host")
        }

        val socket = Socket()
        return try {
            socket.connect(InetSocketAddress(address, port), TIMEOUT_MS)
            if (secure) {
                val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
                val ssl = factory.createSocket(socket, host, port, true) as SSLSocket
                ssl.soTimeout = TIMEOUT_MS
                try {
                    ssl.startHandshake()
                } catch (t: Throwable) {
                    Log.w(TAG, "TLS falhou em $host:$port", t)
                    return ProbeResult(false, "TLS failed on $host:$port (${t.javaClass.simpleName})")
                }
            }
            Log.i(TAG, "ok $host:$port (${address.hostAddress})")
            ProbeResult(true, "ok $host:$port")
        } catch (t: Throwable) {
            Log.w(TAG, "TCP falhou em $host:$port", t)
            ProbeResult(false, "TCP blocked or unreachable $host:$port (${t.javaClass.simpleName})")
        } finally {
            runCatching { socket.close() }
        }
    }
}
