package io.github.yuroyami.kiteqr.compose

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** `drawQrCode` at sizes where a module is not a whole number of pixels. */
class DrawQrCodeTest {

    @OptIn(InternalComposeUiApi::class)
    @BeforeTest
    fun registerTheSkiaBackend() {
        registerSkikoComposeImplementation()
    }

    @Test
    fun aDarkAreaHasNoLightLines() {
        val block = BitMatrix(21, 21).also { it.setRegion(0, 0, 21, 21) }
        for (side in listOf(290, 240, 333, 720, 101)) {
            val image = ImageBitmap(side, side)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(side.toFloat(), side.toFloat())) {
                drawQrCode(block)
            }
            val pixels = IntArray(side * side).also { image.readPixels(it) }
            val cell = side / 29f
            val inside = (4 * cell).toInt() + 1..(25 * cell).toInt() - 1
            val worst = inside.maxOf { y -> inside.maxOf { x -> pixels[y * side + x] and 0xFF } }
            assertEquals(0, worst, "lightest pixel of the dark block at $side px")
            assertEquals(255, pixels[(3 * cell).toInt() * side + side / 2] and 0xFF)
        }
    }

    @Test
    fun aNegativeQuietZoneIsRefusedAndAHugeOneDrawsTheBackground() {
        val image = ImageBitmap(100, 100)
        fun draw(quietZone: Int) =
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(100f, 100f)) {
                drawQrCode(BitMatrix(21, 21), light = Color.Red, quietZone = quietZone)
            }
        assertFailsWith<IllegalArgumentException> { draw(-1) }
        draw(Int.MAX_VALUE)
        assertEquals(Color.Red.toArgb(), IntArray(100 * 100).also { image.readPixels(it) }[50 * 100 + 50])
    }
}
