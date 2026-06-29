/*
 * Copyright 2026 yuroyami — Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel
import io.github.yuroyami.kiteqr.render.toPng
import io.github.yuroyami.kiteqr.render.toSvg
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QrRoundTripTest {

    /** Rasterise a tight module matrix into an ARGB image with a quiet zone. */
    private fun rasterize(matrix: BitMatrix, scale: Int, quiet: Int): Triple<Int, Int, IntArray> {
        val w = matrix.getWidth()
        val h = matrix.getHeight()
        val pxW = (w + 2 * quiet) * scale
        val pxH = (h + 2 * quiet) * scale
        val px = IntArray(pxW * pxH)
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        var i = 0
        for (py in 0 until pxH) {
            val my = py / scale - quiet
            for (pxx in 0 until pxW) {
                val mx = pxx / scale - quiet
                val dark = mx in 0 until w && my in 0 until h && matrix.get(mx, my)
                px[i++] = if (dark) black else white
            }
        }
        return Triple(pxW, pxH, px)
    }

    private fun roundTrip(text: String, ec: ErrorCorrectionLevel, charset: String? = null): String? {
        val matrix = Qr.encode(text, ec, characterSet = charset)
        val (w, h, px) = rasterize(matrix, scale = 8, quiet = 4)
        return Qr.decode(RGBLuminanceSource(w, h, px)).getText()
    }

    @Test
    fun encode_then_decode_roundtrips() {
        for (text in listOf(
            "HELLO WORLD",
            "https://github.com/yuroyami/KiteQR",
            "1234567890",
            "Grüße aus Köln",          // Latin-1
            "The quick brown fox jumps over the lazy dog 0123456789",
        )) {
            assertEquals(text, roundTrip(text, ErrorCorrectionLevel.Q), "round-trip failed for: $text")
        }
    }

    @Test
    fun kanji_shiftjis_roundtrips() {
        // Exercises the generated Shift_JIS table + QR Kanji mode.
        val text = "漢字テスト"
        assertEquals(text, roundTrip(text, ErrorCorrectionLevel.M, charset = "Shift_JIS"))
    }

    @Test
    fun svg_is_wellformed() {
        val svg = Qr.encode("KiteQR", ErrorCorrectionLevel.M).toSvg()
        assertTrue(svg.startsWith("<svg"), "svg head")
        assertTrue(svg.trimEnd().endsWith("</svg>"), "svg tail")
        assertTrue(svg.contains("<path fill="), "svg has a path")
    }

    @Test
    fun png_has_signature() {
        val png = Qr.encode("KiteQR", ErrorCorrectionLevel.M).toPng(scale = 4)
        // PNG magic: 89 50 4E 47 0D 0A 1A 0A
        val magic = byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10)
        assertTrue(png.size > magic.size)
        for (i in magic.indices) assertEquals(magic[i], png[i], "png byte $i")
    }
}
