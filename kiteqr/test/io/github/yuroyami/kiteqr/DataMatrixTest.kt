/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.EncodeHintType.DATA_MATRIX_COMPACT
import io.github.yuroyami.kiteqr.EncodeHintType.FORCE_C40
import io.github.yuroyami.kiteqr.EncodeHintType.GS1_FORMAT
import io.github.yuroyami.kiteqr.datamatrix.DataMatrixWriter
import io.github.yuroyami.kiteqr.datamatrix.decoder.DataBlock
import io.github.yuroyami.kiteqr.datamatrix.decoder.Decoder
import io.github.yuroyami.kiteqr.datamatrix.decoder.Version
import io.github.yuroyami.kiteqr.datamatrix.encoder.ErrorCorrection
import io.github.yuroyami.kiteqr.datamatrix.encoder.SymbolInfo
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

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

    @Test
    fun random_texts() {
        val random = Random(1)
        for (alphabet in listOf("ABCDEFGHIJ0123456789-./\$ ", "ABC.,-/()!#\$%&0123", "AB01'(!\u00E1\u00C9 ", "abC1\u001D.")) {
            repeat(400) {
                val text = CharArray(random.nextInt(1, 40)) { alphabet.random(random) }.concatToString()
                check(text)
                check(text, DATA_MATRIX_COMPACT to true)
                assertEquals("\u001D$text", readBack(text, DATA_MATRIX_COMPACT to true, GS1_FORMAT to true))
                check(text, FORCE_C40 to true)
            }
        }
    }
}
