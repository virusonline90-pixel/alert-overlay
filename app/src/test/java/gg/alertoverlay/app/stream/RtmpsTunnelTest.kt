package gg.alertoverlay.app.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

class RtmpsTunnelTest {

    @Test
    fun relaysBytesToRemoteAndBack() {
        val echo = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        Thread {
            runCatching {
                echo.accept().use { s ->
                    val buf = ByteArray(64)
                    val n = s.getInputStream().read(buf)
                    s.getOutputStream().write(buf, 0, n)
                    s.getOutputStream().flush()
                }
            }
        }.apply {
            isDaemon = true
            start()
        }

        val tunnel = RtmpsTunnel({ Socket("127.0.0.1", echo.localPort) })
        val port = tunnel.start()
        Socket("127.0.0.1", port).use { c ->
            c.soTimeout = 3_000
            c.getOutputStream().write("rtmp-test".toByteArray())
            c.getOutputStream().flush()
            val buf = ByteArray(64)
            val n = c.getInputStream().read(buf)
            assertEquals("rtmp-test", String(buf, 0, n))
        }
        tunnel.close()
        echo.close()
    }

    @Test
    fun reportsReasonWhenRemoteConnectionFails() {
        var reason: String? = null
        val tunnel = RtmpsTunnel(
            remoteConnector = { throw java.io.IOException("sem rota") },
            onClosed = { reason = it }
        )
        val port = tunnel.start()
        Socket("127.0.0.1", port).use { c ->
            c.soTimeout = 3_000
            // O tunel fecha a conexao local quando o remoto falha.
            val n = runCatching { c.getInputStream().read() }.getOrDefault(-1)
            assertEquals(-1, n)
        }
        Thread.sleep(200)
        assertNotNull(reason)
        tunnel.close()
    }
}
