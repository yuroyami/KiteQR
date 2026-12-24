/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.multi.ByQuadrantReader
import io.github.yuroyami.kiteqr.multi.GenericMultipleBarcodeReader
import io.github.yuroyami.kiteqr.pdf417.PDF417Reader
import io.github.yuroyami.kiteqr.pdf417.PDF417Writer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Pdf417Test {

    private fun write(text: String, vararg hints: Pair<EncodeHintType, Any>): BitMatrix =
        PDF417Writer().encode(text, BarcodeFormat.PDF_417, 0, 0, mapOf(EncodeHintType.MARGIN to 0, *hints))

    private fun autoEci(text: String) =
        PDF417Reader().decode(bitmapOf(write(text, EncodeHintType.PDF417_AUTO_ECI to true), scale = 3)).getText()

    @Test
    fun auto_eci_writes_everything_once() {
        for (text in listOf("hello\u00E9\u00E91234567890123", "hi\uD83D\uDE00!", "Party \uD83C\uDF89 at 5")) {
            assertEquals(text, autoEci(text))
        }
    }

    /** The lower half stands a few pixels to the side: decodeMultiple() must still return. */
    @Test
    fun shifted_lower_half_does_not_hang() {
        val m = write("PDF417 sheet with a shifted lower half 0123456789")
        for (shift in listOf(0, 6, 10)) {
            val shifted = BitMatrix(m.getWidth() * 3 + shift, m.getHeight() * 3)
            for (y in 0 until shifted.getHeight()) for (x in 0 until m.getWidth() * 3) {
                if (m.get(x / 3, y / 3)) shifted.set(x + if (y >= shifted.getHeight() / 2) shift else 0, y)
            }
            val results = try {
                PDF417Reader().decodeMultiple(bitmapOf(shifted, scale = 1, quiet = 30))
            } catch (e: NotFoundException) {
                emptyArray()
            }
            assertTrue(results.size <= 2, "shift $shift: ${results.size} results")
            if (shift == 0) assertEquals(1, results.size)
        }
    }

    /** A symbol without its right side, at [dx], [dy] of an otherwise white picture. */
    private fun cutSymbol(width: Int, height: Int, dx: Int, dy: Int): BinaryBitmap {
        val m = write("This is PDF417", EncodeHintType.MARGIN to 4)
        val picture = BitMatrix(width, height)
        for (y in 0 until m.getHeight()) for (x in 0 until m.getWidth() - 30) if (m.get(x, y)) picture.set(dx + x, dy + y)
        return bitmapOf(picture, scale = 1, quiet = 0)
    }

    /** Without the stop pattern there are 4 points, and none of them may be null. */
    @Test
    fun cut_symbol_has_no_null_points() {
        val image = cutSymbol(300, 120, 0, 40)
        val result = MultiFormatReader().decode(image)
        assertEquals("This is PDF417", result.getText())
        val points = result.getResultPoints()!!
        assertEquals(4, points.size)
        for (p in points) assertTrue(p.getX() >= 0 && p.getY() >= 0)

        val multiple = GenericMultipleBarcodeReader(MultiFormatReader()).decodeMultiple(image)
        assertEquals("This is PDF417", multiple.single().getText())
        val quadrant = ByQuadrantReader(MultiFormatReader()).decode(cutSymbol(600, 240, 300, 160))
        assertEquals("This is PDF417", quadrant.getText())
    }
}
