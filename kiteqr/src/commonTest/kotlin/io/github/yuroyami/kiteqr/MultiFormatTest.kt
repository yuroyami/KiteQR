/*
 * Copyright 2026 yuroyami — Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.HybridBinarizer
import kotlin.test.Test
import kotlin.test.assertEquals

class MultiFormatTest {

    private fun toLuminance(m: BitMatrix): RGBLuminanceSource {
        val w = m.getWidth()
        val h = m.getHeight()
        val px = IntArray(w * h)
        var i = 0
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        for (y in 0 until h) {
            for (x in 0 until w) {
                px[i++] = if (m.get(x, y)) black else white
            }
        }
        return RGBLuminanceSource(w, h, px)
    }

    private data class Case(val format: BarcodeFormat, val text: String, val w: Int, val h: Int)

    @Test
    fun symbologies_roundtrip_through_multiformat() {
        val cases = listOf(
            Case(BarcodeFormat.QR_CODE, "MULTIFORMAT-QR", 240, 240),
            Case(BarcodeFormat.DATA_MATRIX, "DataMatrix-123", 240, 240),
            Case(BarcodeFormat.AZTEC, "Aztec-test-123", 240, 240),
            Case(BarcodeFormat.PDF_417, "PDF417-hello", 480, 200),
            Case(BarcodeFormat.CODE_128, "CODE128TEST", 480, 120),
            Case(BarcodeFormat.CODE_39, "CODE39", 480, 120),
            Case(BarcodeFormat.ITF, "1234567890", 480, 120),
            Case(BarcodeFormat.EAN_13, "9780201379624", 480, 120),
        )

        val writer = MultiFormatWriter()
        val reader = MultiFormatReader()
        for (c in cases) {
            val matrix = writer.encode(c.text, c.format, c.w, c.h)
            val result = reader.decode(BinaryBitmap(HybridBinarizer(toLuminance(matrix))))
            assertEquals(c.text, result.getText(), "text mismatch for ${c.format}")
            assertEquals(c.format, result.getBarcodeFormat(), "format mismatch for ${c.format}")
        }
    }
}
