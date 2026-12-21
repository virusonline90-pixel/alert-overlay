package gg.alertoverlay.app.stream

import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Servidor de ingest da Twitch. [secure] = RTMPS (via [RtmpsTunnel]); caso
 * contrario RTMP simples.
 */
data class IngestTarget(
    val label: String,
    val host: String,
    val port: Int,
    val secure: Boolean
)

data class ProbeResult(val reachable: Boolean, val detail: String)

/**
 * Teste de rede ANTES de iniciar a captura de tela: DNS, TCP e (RTMPS) TLS com
 * validacao de certificado.
 *
 * No Android 14+ o MediaProjection so' pode criar uma VirtualDisplay; nao da'
 * para recomecar a captura com outro servidor depois que ela iniciou. Por isso
 * o servidor e' escolhido aqui, e o motivo de uma falha (DNS, porta bloqueada,
 * TLS) aparece na tela. Deve rodar fora da main thread. Nunca recebe a stream key.
 */
object TwitchIngestProbe {
    private const val TIMEOUT_MS = 6_000

    // O endereco "global" da Twitch (documentado em dev.twitch.tv) escolhe o
    // servidor mais proximo. RTMPS primeiro; RTMP simples so' se o RTMPS estiver
    // bloqueado na rede do usuario.
    val targets: List<IngestTarget> = listOf(
        IngestTarget("RTMPS", "ingest.global-contribute.live-video.net", 443, true),
        IngestTarget("RTMP", "ingest.global-contribute.live-video.net", 1935, false)
    )

    fun probe(target: IngestTarget): ProbeResult {
        val where = "${target.host}:${target.port}"
        return try {
            if (target.secure) {
                SecureSocketConnector.connect(target.host, target.port, TIMEOUT_MS).close()
            } else {
                val address = InetAddress.getByName(target.host)
                Socket().use { it.connect(InetSocketAddress(address, target.port), TIMEOUT_MS) }
            }
            ProbeResult(true, "ok ${target.label} $where")
        } catch (e: UnknownHostException) {
            ProbeResult(false, "${target.label}: DNS failed for ${target.host}")
        } catch (e: SSLException) {
            ProbeResult(false, "${target.label}: TLS failed on $where (${e.javaClass.simpleName})")
        } catch (e: SocketTimeoutException) {
            ProbeResult(false, "${target.label}: timeout on $where")
        } catch (e: IOException) {
            ProbeResult(false, "${target.label}: port blocked or unreachable $where (${e.javaClass.simpleName})")
        } catch (e: Throwable) {
            ProbeResult(false, "${target.label}: ${e.javaClass.simpleName} on $where")
        }
    }
}
