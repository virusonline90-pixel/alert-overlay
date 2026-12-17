package gg.alertoverlay.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaticContentTest {

    @Test
    fun detectsImageExtensions() {
        assertTrue(isLikelyStaticImage("https://exemplo.com/qr.png"))
        assertTrue(isLikelyStaticImage("https://exemplo.com/foto.JPG?x=1"))
        assertTrue(isLikelyStaticImage("https://exemplo.com/img.webp"))
        assertTrue(isLikelyStaticImage("https://exemplo.com/icone.svg"))
    }

    @Test
    fun detectsQrGeneratorsWithoutExtension() {
        assertTrue(isLikelyStaticImage("https://api.qrserver.com/v1/create-qr-code/?data=abc"))
        assertTrue(isLikelyStaticImage("https://quickchart.io/qr?text=abc"))
        assertTrue(isLikelyStaticImage("https://exemplo.com/qr"))
        assertTrue(isLikelyStaticImage("https://exemplo.com/qrcode/123"))
    }

    @Test
    fun detectsImageFormatInQuery() {
        assertTrue(isLikelyStaticImage("https://exemplo.com/render?format=png&id=1"))
        assertTrue(isLikelyStaticImage("https://exemplo.com/render?fm=webp"))
    }

    @Test
    fun ignoresRegularPages() {
        assertFalse(isLikelyStaticImage("https://widget.livepix.gg/embed/abc"))
        assertFalse(isLikelyStaticImage("https://exemplo.com/pagina"))
        assertFalse(isLikelyStaticImage("https://exemplo.com/qrcode-guia"))
        assertFalse(isLikelyStaticImage(""))
        assertFalse(isLikelyStaticImage("ftp://exemplo.com/qr.png"))
    }
}
