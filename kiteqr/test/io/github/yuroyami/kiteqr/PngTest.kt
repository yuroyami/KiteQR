/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.render.toPng
import kotlin.test.Test
import kotlin.test.assertEquals

class PngTest {

    private fun ByteArray.u32(at: Int): Int =
        (0 until 4).fold(0) { v, i -> (v shl 8) or (this[at + i].toInt() and 0xFF) }

    /** The Adler-32 at the end of the zlib data must match the image, or decoders reject the file. */
    @Test
    fun zlib_checksum_is_right() {
        for (scale in listOf(1, 4, 8, 16)) {
            val png = Qr.encode("HELLO WORLD").toPng(scale = scale)
            val idat = 8 + 25 // signature, IHDR chunk
            val length = png.u32(idat)
            val data = png.copyOfRange(idat + 8, idat + 8 + length)
            var a = 1L
            var b = 0L
            var at = 2 // zlib header
            while (true) {
                val last = data[at].toInt() == 1
                val size = (data[at + 1].toInt() and 0xFF) or ((data[at + 2].toInt() and 0xFF) shl 8)
                for (i in at + 5 until at + 5 + size) {
                    a = (a + (data[i].toInt() and 0xFF)) % 65521
                    b = (b + a) % 65521
                }
                at += 5 + size
                if (last) break
            }
            assertEquals(data.size - 4, at)
            assertEquals(((b shl 16) or a).toInt(), data.u32(at), "scale $scale")
        }
    }
}
