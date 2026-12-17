package gg.alertoverlay.app.util

import java.net.URI
import java.util.Locale
import java.util.regex.Pattern

/**
 * Detecta URLs que provavelmente exibem uma imagem estatica, como o QR code de
 * uma doacao. Essas janelas nao recebem alertas e, por isso, devem continuar
 * visiveis no Modo Jogo mesmo com "mostrar overlay somente durante alertas".
 *
 * A deteccao e' local (sem rede) e usa apenas sinais da propria URL: extensao
 * do caminho, hosts conhecidos de imagem/QR e formatos pedidos na query.
 */
fun isLikelyStaticImage(raw: String): Boolean {
    val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
    if (scheme != "http" && scheme != "https") return false
    val host = uri.host?.lowercase(Locale.ROOT) ?: return false
    val path = (uri.path ?: "").lowercase(Locale.ROOT)
    val query = (uri.query ?: "").lowercase(Locale.ROOT)

    if (IMAGE_HOSTS.any { host == it || host.endsWith(".$it") }) return true

    val ext = path.substringAfterLast('.', "")
    if (ext in IMAGE_EXTENSIONS) return true

    // Geradores de QR code costumam entregar a imagem sem extensao no caminho.
    if (QR_HOSTS.any { host == it || host.endsWith(".$it") }) return true
    val segments = path.split('/').filter { it.isNotEmpty() }
    if (segments.any { it == "qr" || it == "qrcode" || it == "qr-code" }) return true
    if (path.contains("create-qr-code") || path.contains("qr-code-generator")) return true

    // Formatos de imagem pedidos explicitamente na query (ex.: ?format=png).
    if (IMAGE_FORMAT_QUERY.matcher(query).find()) return true

    return false
}

private val IMAGE_EXTENSIONS = setOf(
    "png", "jpg", "jpeg", "gif", "webp", "bmp", "svg", "avif", "ico", "apng"
)

private val IMAGE_HOSTS = setOf(
    "api.qrserver.com",
    "quickchart.io",
    "chart.googleapis.com",
    "image-charts.com",
    "placehold.co",
    "via.placeholder.com",
    "dummyimage.com",
    "picsum.photos",
    "images.weserv.nl",
    "wsrv.nl"
)

private val QR_HOSTS = setOf(
    "api.qrserver.com",
    "quickchart.io",
    "qr-code-generator.com",
    "qrcode-monkey.com",
    "goqr.me",
    "me-qr.com",
    "qr.io",
    "the-qrcode-generator.com"
)

private val IMAGE_FORMAT_QUERY =
    Pattern.compile("(^|&)(format|fm|type)=(png|jpe?g|gif|webp|bmp|svg)(&|$)")
