/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.multi.ByQuadrantReader
import io.github.yuroyami.kiteqr.multi.GenericMultipleBarcodeReader
import io.github.yuroyami.kiteqr.multi.MultipleBarcodeReader
import io.github.yuroyami.kiteqr.pdf417.PDF417Reader
import io.github.yuroyami.kiteqr.pdf417.PDF417Writer
import io.github.yuroyami.kiteqr.pdf417.decoder.DecodedBitStreamParser
import io.github.yuroyami.kiteqr.pdf417.encoder.Compaction
import io.github.yuroyami.kiteqr.pdf417.encoder.Dimensions
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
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

    private fun readBack(text: String, vararg hints: Pair<EncodeHintType, Any>): String? =
        PDF417Reader().decode(bitmapOf(write(text, *hints), scale = 3)).getText()

    @Test
    fun compaction_modes_refuse_what_they_cannot_encode() {
        val numeric = EncodeHintType.PDF417_COMPACTION to Compaction.NUMERIC
        val text = EncodeHintType.PDF417_COMPACTION to Compaction.TEXT
        val byte = EncodeHintType.PDF417_COMPACTION to Compaction.BYTE
        val autoEci = EncodeHintType.PDF417_AUTO_ECI to true
        val latin1 = EncodeHintType.CHARACTER_SET to "ISO-8859-1"
        assertEquals("12345678901234567890", readBack("12345678901234567890", numeric))
        assertEquals("12345678901234567890", readBack("12345678901234567890", numeric, autoEci))
        for (t in listOf("2026-12-24", "123A", "12 34", "1.5")) assertFailsWith<WriterException>(t) { write(t, numeric) }
        assertEquals("Some text,\r\n\tand more: 1.5", readBack("Some text,\r\n\tand more: 1.5", text))
        for (t in listOf("a\u0001b", "(01)04912345123459\u001D(10)A1", "\u007F")) assertFailsWith<WriterException> { write(t, text) }
        assertEquals("5 \u00E9", readBack("5 \u00E9", byte, latin1))
        assertFailsWith<WriterException> { write("5 \u20AC", byte, latin1) }
    }

    @Test
    fun utf16_character_set() {
        val hint = EncodeHintType.CHARACTER_SET to "UTF-16BE"
        for (text in listOf("Hello", "12345678901234567890", "\u4F60\u5979 and 5 \u20AC")) {
            assertEquals(text, readBack(text, hint))
            assertEquals(text, readBack(text, hint, EncodeHintType.PDF417_AUTO_ECI to true))
        }
    }

    @Test
    fun auto_eci_after_punctuation() {
        for (text in listOf("12;;;\u4F60\u5979\u4F60\u5979", "12;;\u4F60\u5979\u4F60\u5979")) assertEquals(text, autoEci(text))
    }

    @Test
    fun dimensions_have_a_limit() {
        fun size(cols: Int, rows: Int) = EncodeHintType.PDF417_DIMENSIONS to Dimensions(cols, cols, rows, rows)
        assertEquals("ABC", readBack("ABC", size(29, 32))) // 928 codewords, the maximum
        assertFailsWith<WriterException> { write("ABC", size(30, 32)) }
        assertFailsWith<WriterException> { write("ABC", size(30, 31)) }
    }

    /** Draws [symbols] at 3 pixels per module into a white picture, below each other, 60 pixels apart. */
    private fun sheet(vararg symbols: BitMatrix, top: Int = 40): BitMatrix {
        val picture = BitMatrix(symbols.maxOf { it.getWidth() } * 3 + 80, symbols.sumOf { it.getHeight() * 3 + 60 } + 80)
        var y0 = top
        for (m in symbols) {
            for (y in 0 until m.getHeight() * 3) for (x in 0 until m.getWidth() * 3) {
                if (y0 + y >= 0 && m.get(x / 3, y / 3)) picture.set(40 + x, y0 + y)
            }
            y0 += m.getHeight() * 3 + 60
        }
        return picture
    }

    private fun read(picture: BitMatrix) = PDF417Reader().decode(bitmapOf(picture, scale = 1, quiet = 0)).getText()

    private fun readAll(picture: BitMatrix, reader: MultipleBarcodeReader = PDF417Reader()) =
        reader.decodeMultiple(bitmapOf(picture, scale = 1, quiet = 0)).map { it.getText() }

    @Test
    fun one_damaged_symbol_of_several() {
        val picture = sheet(write("FIRST SYMBOL 11111"), write("SECOND SYMBOL 22222"), write("THIRD SYMBOL 33333"))
        assertEquals(listOf("FIRST SYMBOL 11111", "SECOND SYMBOL 22222", "THIRD SYMBOL 33333"), readAll(picture))
        val h = write("FIRST SYMBOL 11111").getHeight() * 3
        for (y in 45 until 35 + h) for (x in 110 until 260) picture.unset(x, y)
        assertEquals(listOf("SECOND SYMBOL 22222", "THIRD SYMBOL 33333"), readAll(picture))
        assertEquals("SECOND SYMBOL 22222", read(picture))
    }

    @Test
    fun cut_symbol_does_not_hide_the_next_one() {
        val first = write("FIRST SYMBOL")
        for (rows in listOf(0, 1, 5, 9, 10, 20, 30)) {
            val picture = sheet(first, write("SECOND SYMBOL"), top = rows - first.getHeight() * 3)
            assertEquals("SECOND SYMBOL", read(picture), "$rows rows")
            assertEquals(listOf("SECOND SYMBOL"), readAll(picture), "$rows rows")
        }
        val all = readAll(sheet(first, write("SECOND SYMBOL")), GenericMultipleBarcodeReader(MultiFormatReader()))
        assertEquals(setOf<String?>("FIRST SYMBOL", "SECOND SYMBOL"), all.toSet())
    }

    @Test
    fun points_of_a_turned_symbol() {
        val picture = BitMatrix(900, 700)
        val symbol = sheet(write("Turned symbol"))
        for (y in 0 until symbol.getHeight()) for (x in 0 until symbol.getWidth()) if (symbol.get(x, y)) picture.set(x, y)
        for (rotation in listOf(0, 90, 180, 270)) {
            val turned = picture.clone().also { it.rotate(rotation) }
            val (left, top, width, height) = turned.getEnclosingRectangle()!!.toList()
            val points = MultiFormatReader().decode(bitmapOf(turned, scale = 1, quiet = 0)).getResultPoints()!!
            assertEquals(8, points.size)
            // The points lie at the edges of the symbol, or inside it, and reach over its whole length
            for (p in points) {
                assertTrue(p.getX() >= left - 1 && p.getX() <= left + width && p.getY() >= top - 1 && p.getY() <= top + height,
                    "$rotation: $p outside $left,$top ${width}x$height")
            }
            assertTrue(points.maxOf { it.getX() } - points.minOf { it.getX() } >= width - 4)
            assertTrue(points.maxOf { it.getY() } - points.minOf { it.getY() } >= height - 4)
        }
    }

    /** Level 0 can only detect errors. Correcting one with it gave a wrong text now and then. */
    @Test
    fun damaged_symbols_are_not_read_wrong() {
        val random = Random(3)
        for (level in 0..2) {
            var read = 0
            repeat(60) {
                val text = CharArray(27) { "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".random(random) }.concatToString()
                val picture = sheet(write(text, EncodeHintType.ERROR_CORRECTION to level))
                val x0 = random.nextInt(100, picture.getWidth() - 150)
                val y0 = random.nextInt(40, picture.getHeight() - 140)
                for (y in y0 until y0 + 30) for (x in x0 until x0 + 40) picture.unset(x, y)
                try {
                    assertEquals(text, read(picture))
                    read++
                } catch (e: ReaderException) {
                    // not read is fine
                }
            }
            if (level == 2) assertTrue(read > 30, "$read of 60")
        }
    }

    @Test
    fun numeric_compaction_with_auto_eci_and_a_character_set() {
        val matrix = write("7", EncodeHintType.PDF417_COMPACTION to Compaction.NUMERIC,
            EncodeHintType.PDF417_AUTO_ECI to true, EncodeHintType.CHARACTER_SET to "UTF-8")
        assertEquals("7", PDF417Reader().decode(bitmapOf(matrix, scale = 3)).getText())
    }

    @Test
    fun a_symbol_has_three_rows_or_more() {
        val level0 = EncodeHintType.ERROR_CORRECTION to 0
        for (hints in listOf(arrayOf(level0), arrayOf(level0, EncodeHintType.PDF417_DIMENSIONS to Dimensions(2, 30, 2, 30)))) {
            val matrix = write("7", *hints)
            assertEquals(3 * 4, minOf(matrix.getWidth(), matrix.getHeight()))
            assertEquals("7", PDF417Reader().decode(bitmapOf(matrix, scale = 3)).getText())
        }
        assertFailsWith<WriterException> {
            write("7", level0, EncodeHintType.PDF417_DIMENSIONS to Dimensions(2, 30, 2, 2))
        }
    }

    @Test
    fun an_eci_does_not_change_the_compaction_mode() {
        fun parse(vararg codewords: Int) = DecodedBitStreamParser.decode(codewords, "0").getText()
        assertEquals("ABCD", parse(6, 926, 0, 0, 1, 63))
        assertEquals("ABCD", parse(5, 925, 0, 1, 63))
        assertEquals("524524", parse(8, 902, 1, 624, 927, 26, 1, 624))
        assertEquals("\u00C8ABCDEFG", parse(11, 901, 200, 927, 3, 109, 326, 368, 127, 330, 71))
        assertFailsWith<FormatException> { parse(3, 926, 0) }
        assertFailsWith<FormatException> { parse(3, 913, 256) }
    }

    @Test
    fun decode_multiple_without_a_code() {
        val blank = bitmapOf(BitMatrix(200, 200), scale = 1, quiet = 0)
        assertFailsWith<NotFoundException> { PDF417Reader().decodeMultiple(blank) }
    }
}
