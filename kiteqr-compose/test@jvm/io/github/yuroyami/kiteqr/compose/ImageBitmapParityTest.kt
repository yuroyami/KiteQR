package io.github.yuroyami.kiteqr.compose

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals

/**
 * `toImageBitmap` through the pixels layer gives the same pixels as the Compose canvas path it
 * replaced. The canvas path needs the Skia backend of Compose, which a window registers in an app.
 */
class ImageBitmapParityTest {

    @OptIn(InternalComposeUiApi::class)
    @BeforeTest
    fun registerTheSkiaBackend() {
        registerSkikoComposeImplementation()
    }

    @Test
    fun theNewImageEqualsTheCanvasImagePixelForPixel() {
        val matrix = Qr.encode("https://github.com/yuroyami/KiteQR")
        for ((dark, light) in listOf(Color.Black to Color.White, Color(0xFF2060C0) to Color(0xFFFFF4E0))) {
            for (scale in listOf(1, 3, 8)) {
                val old = canvasImage(matrix, scale, 4, dark, light).pixels()
                val new = matrix.toImageBitmap(scale, 4, dark, light).pixels()
                assertContentEquals(old, new, "scale $scale, dark $dark")
            }
        }
    }

    private fun ImageBitmap.pixels(): IntArray = IntArray(width * height).also { readPixels(it) }

    /** The body of `toImageBitmap` before it moved to the pixels layer. */
    private fun canvasImage(matrix: BitMatrix, scale: Int, quietZone: Int, dark: Color, light: Color): ImageBitmap {
        val w = matrix.getWidth()
        val h = matrix.getHeight()
        val pxW = (w + 2 * quietZone) * scale
        val pxH = (h + 2 * quietZone) * scale
        val image = ImageBitmap(pxW, pxH)
        val canvas = Canvas(image)
        val paint = Paint()
        paint.color = light
        canvas.drawRect(0f, 0f, pxW.toFloat(), pxH.toFloat(), paint)
        paint.color = dark
        for (y in 0 until h) {
            var x = 0
            while (x < w) {
                if (matrix.get(x, y)) {
                    var x2 = x
                    while (x2 < w && matrix.get(x2, y)) x2++
                    val left = ((x + quietZone) * scale).toFloat()
                    val top = ((y + quietZone) * scale).toFloat()
                    canvas.drawRect(left, top, ((x2 + quietZone) * scale).toFloat(), top + scale, paint)
                    x = x2
                } else {
                    x++
                }
            }
        }
        return image
    }
}
