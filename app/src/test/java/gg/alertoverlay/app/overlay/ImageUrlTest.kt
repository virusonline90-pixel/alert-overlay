package gg.alertoverlay.app.overlay

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageUrlTest {
    @Test fun detectsImageExtensions() {
        assertTrue(OverlayWindowManager.isImageUrl("https://exemplo.com/qr.PNG"))
        assertTrue(OverlayWindowManager.isImageUrl("https://exemplo.com/a/b.webp?x=1"))
    }

    @Test fun detectsQrGenerators() {
        assertTrue(OverlayWindowManager.isImageUrl("https://api.qrserver.com/v1/create-qr-code/?data=abc"))
    }

    @Test fun ignoresNormalPages() {
        assertFalse(OverlayWindowManager.isImageUrl("https://widget.livepix.gg/embed/abc"))
        assertFalse(OverlayWindowManager.isImageUrl(""))
    }
}
