package io.github.yuroyami.kiteqr.compose

import io.github.yuroyami.kitecanvas.pixels.AlphaKind
import io.github.yuroyami.kitecanvas.pixels.PixelBuffer
import io.github.yuroyami.kitecanvas.pixels.PixelLayout
import io.github.yuroyami.kitecanvas.pixels.converted
import io.github.yuroyami.kiteqr.Qr
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The PixelBuffer of a matrix, and the scan input made from a PixelBuffer. */
class QrPixelsTest {

    @Test
    fun aMatrixBecomesItsModulesAndItsQuietZone() {
        val matrix = Qr.encode("KiteQR")
        val pixels = matrix.toPixelBuffer(scale = 2, quietZone = 4)
        assertEquals((matrix.getWidth() + 8) * 2, pixels.width)
        assertEquals(WHITE, pixels.argbAt(0, 0))
        // The top left finder pattern starts dark right after the quiet zone.
        assertEquals(BLACK, pixels.argbAt(8, 8))
        assertEquals(BLACK, pixels.argbAt(9, 9))
    }

    @Test
    fun aTranslucentDarkColourIsDrawnOverTheLightOne() {
        val pixels = Qr.encode("KiteQR").toPixelBuffer(scale = 1, quietZone = 1, dark = 0x80000000.toInt())
        // Half black over white: alpha 255 and a grey that rounds to 0x7F.
        assertEquals(0xFF7F7F7F.toInt(), pixels.argbAt(1, 1))
        assertEquals(WHITE, pixels.argbAt(0, 0))
    }

    @Test
    fun aPixelBufferOfAnyLayoutScansBackToItsText() {
        val drawn = Qr.encode("HELLO WORLD").toPixelBuffer(scale = 4)
        for (layout in PixelLayout.entries) {
            val buffer: PixelBuffer = drawn.converted(layout, AlphaKind.Premultiplied)
            assertEquals("HELLO WORLD", Qr.decode(buffer.toLuminanceSource()).getText(), "$layout")
        }
    }

    @Test
    fun aTransparentBackgroundCountsAsWhite() {
        for (light in listOf(0, 0x00FFFFFF, 0x20000000)) {
            val drawn = Qr.encode("HELLO WORLD").toPixelBuffer(scale = 4, light = light)
            for (layout in PixelLayout.entries) for (alpha in listOf(AlphaKind.Straight, AlphaKind.Premultiplied)) {
                val source = drawn.converted(layout, alpha).toLuminanceSource()
                assertEquals("HELLO WORLD", Qr.decode(source).getText(), "$light $layout $alpha")
            }
        }
    }

    @Test
    fun aBadScaleIsRefused() {
        assertFailsWith<IllegalArgumentException> { Qr.encode("x").toPixelBuffer(scale = 0) }
    }

    @Test
    fun anImageThatIsTooLargeIsRefused() {
        val matrix = Qr.encode("x")
        for (scale in listOf(2260, 1700, 148102321)) {
            assertFailsWith<IllegalArgumentException> { matrix.toPixelBuffer(scale = scale) }
        }
        assertFailsWith<IllegalArgumentException> { matrix.toPixelBuffer(quietZone = Int.MAX_VALUE) }
    }

    private companion object {
        const val WHITE = 0xFFFFFFFF.toInt()
        const val BLACK = 0xFF000000.toInt()
    }
}
