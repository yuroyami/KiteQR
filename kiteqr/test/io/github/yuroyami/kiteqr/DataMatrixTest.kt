/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.EncodeHintType.DATA_MATRIX_COMPACT
import io.github.yuroyami.kiteqr.EncodeHintType.DATA_MATRIX_SHAPE
import io.github.yuroyami.kiteqr.EncodeHintType.FORCE_C40
import io.github.yuroyami.kiteqr.EncodeHintType.GS1_FORMAT
import io.github.yuroyami.kiteqr.EncodeHintType.MAX_SIZE
import io.github.yuroyami.kiteqr.EncodeHintType.MIN_SIZE
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.datamatrix.DataMatrixWriter
import io.github.yuroyami.kiteqr.datamatrix.decoder.DataBlock
import io.github.yuroyami.kiteqr.datamatrix.decoder.DecodedBitStreamParser
import io.github.yuroyami.kiteqr.datamatrix.decoder.Decoder
import io.github.yuroyami.kiteqr.datamatrix.decoder.Version
import io.github.yuroyami.kiteqr.datamatrix.encoder.DefaultPlacement
import io.github.yuroyami.kiteqr.datamatrix.encoder.ErrorCorrection
import io.github.yuroyami.kiteqr.datamatrix.encoder.SymbolInfo
import io.github.yuroyami.kiteqr.datamatrix.encoder.SymbolShapeHint
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Everything the Data Matrix writer writes must read back as the same text. */
class DataMatrixTest {

    private fun readBack(text: String, vararg hints: Pair<EncodeHintType, Any>): String? =
        Decoder().decode(DataMatrixWriter().encode(text, BarcodeFormat.DATA_MATRIX, 0, 0, mapOf(*hints))).getText()

    private fun check(text: String, vararg hints: Pair<EncodeHintType, Any>) =
        assertEquals(text, readBack(text, *hints), "hints ${hints.toList()}")

    @Test
    fun largest_symbol() {
        check("1234567890".repeat(270)) // 144x144
        check("1234567890".repeat(260)) // 132x132
    }

    @Test
    fun largest_symbol_with_rotated_error_correction_blocks() {
        val version = Version.getVersionForDimensions(144, 144)
        val data = CharArray(1558) { (it * 7 % 251).toChar() }.concatToString()
        val iso = ErrorCorrection.encodeECC200(data, SymbolInfo.lookup(1558)!!)
        val plain = ByteArray(iso.length) { iso[it].code.toByte() }
        val rotated = plain.copyOf()
        for (i in 1558 until plain.size) {
            val j = (i - 1558) % 10
            rotated[i] = plain[i - j + (j + 8) % 10]
        }
        val expected = DataBlock.getDataBlocks(plain, version)
        val actual = DataBlock.getDataBlocks(rotated, version, rotateECBlocks = true)
        for (i in expected.indices) assertContentEquals(expected[i].getCodewords(), actual[i].getCodewords())
    }

    @Test
    fun edifact_followed_by_accents() {
        check("!\"#\$%&'()*+,\u00E1a")
        check("'('(EK*CTSBE\u00E92")
    }

    @Test
    fun compact_edifact_at_the_end() {
        for (text in listOf("S3N4\$77ME37T1\$SH", "][-DEDWI3SVTUW77", "I9PS4\$TP\$M:WSLF BH-052/VBS\$C7N")) {
            check(text, DATA_MATRIX_COMPACT to true)
        }
    }

    @Test
    fun compact_prefixes_are_counted() {
        // The reader reports the leading FNC1 as a group separator
        assertEquals("\u001DSPORE", readBack("SPORE", DATA_MATRIX_COMPACT to true, GS1_FORMAT to true))
        check("[)>\u001E05\u001D;]IL/&VI*\$@\\+H\u001E\u0004", DATA_MATRIX_COMPACT to true)
    }

    @Test
    fun compact_gs1_separator_in_c40() {
        val text = "0104912345123459\u001D10ABCDEFGH\u001D21IJKLMNOPQR"
        assertEquals("\u001D$text", readBack(text, DATA_MATRIX_COMPACT to true, GS1_FORMAT to true))
    }

    @Test
    fun compact_character_set_switches() {
        for (text in listOf("Price 5€", "ABC\u042F", "Price 5€ each", "AB.-CD/.€", "\u03E8", "abc\u0001\u0002\u0003def")) {
            check(text, DATA_MATRIX_COMPACT to true)
        }
    }

    @Test
    fun compact_emoji() {
        for (text in listOf("hi\uD83D\uDE00!", "Party \uD83C\uDF89 at 5", "\uD83D\uDE00", "smile \uD83D\uDE00 end")) {
            check(text, DATA_MATRIX_COMPACT to true)
        }
    }

    @Test
    fun forced_c40() {
        for (text in listOf("A", "\u00E1", "AA!", "A\u00C1", "AA\u00C1", "ABC")) check(text, FORCE_C40 to true)
        for (n in 1..40) check("A".repeat(n) + "\u00C1", FORCE_C40 to true)
    }

    private fun decode(vararg codewords: Int): DecoderResult {
        // Data codewords of a 14x14 symbol, padded
        val data = codewords + IntArray(8 - codewords.size) { if (it == 0) 129 else error("give at least 7 codewords") }
        val symbol = SymbolInfo.lookup(8)!!
        val placement = DefaultPlacement(
            ErrorCorrection.encodeECC200(data.map { it.toChar() }.toCharArray().concatToString(), symbol),
            symbol.getSymbolDataWidth(), symbol.getSymbolDataHeight(),
        ).also { it.place() }
        val size = symbol.getSymbolWidth()
        val bits = BitMatrix(size, size)
        for (y in 0 until size) for (x in 0 until size) {
            val black = when {
                x == 0 || y == size - 1 -> true
                y == 0 -> x % 2 == 0
                x == size - 1 -> y % 2 == 1
                else -> placement.getBit(x - 1, y - 1)
            }
            if (black) bits.set(x, y)
        }
        return Decoder().decode(bits)
    }

    @Test
    fun structured_append_header_is_not_text() {
        assertEquals("ABCDEFGH", decode(66, 67, 68, 69, 70, 71, 72, 73).getText())
        assertEquals("ABCD", decode(233, 15, 1, 1, 66, 67, 68, 69).getText())
        assertEquals("ABCD", decode(233, 34, 50, 66, 66, 67, 68, 69).getText())
        assertEquals(2, decode(233, 34, 50, 66, 232, 67, 68, 69).getSymbologyModifier())
    }

    @Test
    fun x12_and_edifact_need_allowed_characters() {
        for (text in listOf("N1*12*M-1*LOT 7\rPID*5", "N1*A/B\rDTM*AB.C**9/1*B2", "N3*12*9/1*LOT 7\rMAN*")) check(text)
        val random = Random(2)
        val parts = listOf("N1*", "PID*5", "LOT 7", "\r", "12*", "9/1*", "AB.C*", "M-1", ">", "B2")
        repeat(20_000) { check(List(random.nextInt(2, 9)) { parts.random(random) }.joinToString("")) }
    }

    @Test
    fun compact_rectangles_and_size_limits() {
        for (n in 1..60) {
            val text = "Rectangular label 7 (north) and some more text to fill it up".take(n)
            check(text, DATA_MATRIX_COMPACT to true, DATA_MATRIX_SHAPE to SymbolShapeHint.FORCE_RECTANGLE)
            check(text, DATA_MATRIX_COMPACT to true, MIN_SIZE to Dimension(20, 20))
            check(text, DATA_MATRIX_COMPACT to true, MAX_SIZE to Dimension(40, 40), DATA_MATRIX_SHAPE to SymbolShapeHint.FORCE_SQUARE)
        }
        assertFailsWith<IllegalArgumentException> { check("A".repeat(99), DATA_MATRIX_COMPACT to true, MAX_SIZE to Dimension(12, 12)) }
    }

    @Test
    fun gs1_format() {
        val text = "0104912345123459\u001D10abcdefgh\u001D21IJKLMNOPQR"
        for (mode in listOf(mapOf(), mapOf(DATA_MATRIX_COMPACT to true), mapOf(FORCE_C40 to true))) {
            val matrix = DataMatrixWriter().encode(text, BarcodeFormat.DATA_MATRIX, 0, 0, mode + (GS1_FORMAT to true))
            val result = Decoder().decode(matrix)
            assertEquals("\u001D$text", result.getText())
            assertEquals(2, result.getSymbologyModifier()) // ]d2 = GS1 Data Matrix
        }
    }

    @Test
    fun compact_yen_sign_and_overline() {
        for (text in listOf("\u308A\u3093\u3054\u00A5100", "\u65E5\u672C\u203E", "\u65E5\u672C\\ ~")) {
            check(text, DATA_MATRIX_COMPACT to true)
        }
    }

    @Test
    fun random_texts() {
        val random = Random(1)
        for (alphabet in listOf("ABCDEFGHIJ0123456789-./\$ ", "ABC.,-/()!#\$%&0123", "AB01'(!\u00E1\u00C9 ", "abC1\u001D.")) {
            repeat(400) {
                val text = CharArray(random.nextInt(1, 40)) { alphabet.random(random) }.concatToString()
                check(text)
                check(text, DATA_MATRIX_COMPACT to true)
                check(text, FORCE_C40 to true)
                // A separator at the start is the leading FNC1
                val gs1 = if (text.length > 1 && text[0] == '\u001D') text else "\u001D$text"
                assertEquals(gs1, readBack(text, GS1_FORMAT to true))
                assertEquals(gs1, readBack(text, DATA_MATRIX_COMPACT to true, GS1_FORMAT to true))
                assertEquals(gs1, readBack(text, FORCE_C40 to true, GS1_FORMAT to true))
            }
        }
    }

    @Test
    fun eci_of_two_and_three_codewords() {
        fun parse(vararg codewords: Int) =
            DecodedBitStreamParser.decode(ByteArray(codewords.size) { codewords[it].toByte() }).getText()
        assertEquals("ABCDE", parse(241, 27, 66, 67, 68, 69, 70))
        assertEquals("ABCDE", parse(241, 128, 44, 66, 67, 68, 69, 70)) // 170: ASCII
        assertFailsWith<FormatException> { parse(241, 131, 11, 66, 67, 68, 69, 70) } // 899: binary data
        assertFailsWith<FormatException> { parse(241, 192, 1, 1, 66) } // 16383
        assertFailsWith<FormatException> { parse(66, 241) }
        assertFailsWith<FormatException> { parse(241, 128, 0, 66) }
    }
}
