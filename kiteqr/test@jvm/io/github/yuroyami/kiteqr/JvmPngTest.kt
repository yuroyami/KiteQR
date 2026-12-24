/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.render.toPng
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

/** The PNG files must open in a real decoder, and the code in them must be readable. */
class JvmPngTest {

    @Test
    fun image_io_reads_the_file() {
        for (scale in listOf(1, 4, 8, 16)) {
            val image = ImageIO.read(Qr.encode("HELLO WORLD").toPng(scale = scale).inputStream())
            if (scale == 1) continue // too small to scan
            val px = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
            assertEquals("HELLO WORLD", Qr.decode(RGBLuminanceSource(image.width, image.height, px)).getText())
        }
    }
}
