package gg.alertoverlay.app.stream

import android.util.Log
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Conexao TLS segura ate' um servidor: handshake com SNI + validacao do
 * certificado pelo TrustManager do sistema + verificacao do hostname.
 */
object SecureSocketConnector {
    fun connect(host: String, port: Int, timeoutMs: Int = 8_000): SSLSocket {
        val plain = Socket()
        try {
            plain.connect(InetSocketAddress(InetAddress.getByName(host), port), timeoutMs)
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val ssl = factory.createSocket(plain, host, port, true) as SSLSocket
            ssl.soTimeout = timeoutMs
            ssl.startHandshake()
            val verified = HttpsURLConnection.getDefaultHostnameVerifier().verify(host, ssl.session)
            if (!verified) {
                runCatching { ssl.close() }
                throw SSLPeerUnverifiedException("hostname $host not verified")
            }
            ssl.soTimeout = 0
            return ssl
        } catch (t: Throwable) {
            runCatching { plain.close() }
            throw t
        }
    }
}

/**
 * Tunel TLS local para o RTMPS.
 *
 * O RootEncoder conecta em RTMP simples em 127.0.0.1:<porta> (so' dentro do
 * aparelho) e este tunel repassa os bytes por uma conexao TLS validada ate' a
 * Twitch. Assim o trafego na internet continua criptografado e o app nao
 * depende do TrustManager interno do RootEncoder, que quebra com a
 * network_security_config do Android ("Domain specific configurations
 * require that hostname aware checkServerTrusted ...").
 *
 * Aceita UMA conexao local. [remoteConnector] abre o socket remoto (TLS);
 * nos testes pode devolver um Socket comum.
 */
class RtmpsTunnel(
    private val remoteConnector: () -> Socket,
    private val onClosed: (String?) -> Unit = {}
) {
    private val closed = AtomicBoolean(false)

    @Volatile
    private var server: ServerSocket? = null

    @Volatile
    private var client: Socket? = null

    @Volatile
    private var remote: Socket? = null

    /** Abre o servidor local (somente loopback) e devolve a porta. */
    fun start(): Int {
        val ss = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        server = ss
        Thread({ acceptLoop(ss) }, "rtmps-tunnel-accept").apply {
            isDaemon = true
            start()
        }
        return ss.localPort
    }

    fun close(reason: String? = null) {
        if (!closed.compareAndSet(false, true)) return
        runCatching { server?.close() }
        runCatching { client?.close() }
        runCatching { remote?.close() }
        onClosed(reason)
    }

    private fun acceptLoop(ss: ServerSocket) {
        try {
            val c = ss.accept()
            client = c
            runCatching { ss.close() }
            if (closed.get()) {
                runCatching { c.close() }
                return
            }
            c.tcpNoDelay = true
            val r = remoteConnector()
            remote = r
            if (closed.get()) {
                runCatching { r.close() }
                return
            }
            runCatching { r.tcpNoDelay = true }
            pump(c.getInputStream(), r.getOutputStream(), "up")
            pump(r.getInputStream(), c.getOutputStream(), "down")
        } catch (t: Throwable) {
            if (closed.get()) return
            log("falha ao abrir o tunel: ${t.javaClass.simpleName}: ${t.message}")
            close("${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun pump(input: InputStream, output: OutputStream, name: String) {
        Thread({
            val buffer = ByteArray(16 * 1024)
            var reason: String? = null
            var forwarded = 0L
            var lastLog = System.nanoTime()
            try {
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    output.write(buffer, 0, n)
                    output.flush()
                    forwarded += n
                    val now = System.nanoTime()
                    if (now - lastLog >= 5_000_000_000L) {
                        log("tunel $name: $forwarded bytes encaminhados")
                        lastLog = now
                    }
                }
            } catch (t: Throwable) {
                if (!closed.get()) {
                    reason = "$name: ${t.javaClass.simpleName}: ${t.message}"
                    log("tunel $reason")
                }
            }
            if (forwarded > 0L) log("tunel $name encerrado: $forwarded bytes no total")
            close(reason)
        }, "rtmps-tunnel-$name").apply {
            isDaemon = true
            start()
        }
    }

    private fun log(msg: String) {
        // runCatching: em teste JVM o android.util.Log nao esta disponivel.
        runCatching { Log.w("RtmpsTunnel", msg) }
    }
}
