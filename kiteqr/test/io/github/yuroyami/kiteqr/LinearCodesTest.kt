/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.oned.CodaBarReader
import io.github.yuroyami.kiteqr.oned.CodaBarWriter
import io.github.yuroyami.kiteqr.oned.Code128Reader
import io.github.yuroyami.kiteqr.oned.Code128Writer
import io.github.yuroyami.kiteqr.oned.EAN13Reader
import io.github.yuroyami.kiteqr.oned.EAN13Writer
import io.github.yuroyami.kiteqr.oned.rss.RSS14Reader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LinearCodesTest {

    private val fnc1 = '\u00F1' // as Code128Writer wants it

    private fun code128(text: String, vararg hints: Pair<DecodeHintType, Any>): Result =
        Code128Reader().decodeRow(0, Code128Writer().encode(text, BarcodeFormat.CODE_128, 0, 1).getRow(0, null), mapOf(*hints))

    private fun rss14(row: BitArray): String? {
        val reader = RSS14Reader() // reports a code after it has seen it in several rows
        for (y in 1..5) {
            try {
                return reader.decodeRow(y, row, null).getText()
            } catch (e: NotFoundException) {
                // next row
            }
        }
        return null
    }

    @Test
    fun gs1_128_separators_are_kept() {
        val text = "${fnc1}010950110153000310AB12${fnc1}17271231"
        assertEquals("010950110153000310AB12\u001D17271231", code128(text).getText())
        assertEquals("]C1010950110153000310AB12\u001D17271231", code128(text, DecodeHintType.ASSUME_GS1 to true).getText())
        assertEquals("]C1", code128(text).getResultMetadata()!![ResultMetadataType.SYMBOLOGY_IDENTIFIER])
    }

    /** The check character has a value like any other, but it is neither text nor a function code. */
    @Test
    fun check_character_is_not_data() {
        for (n in 0..999) {
            val gs1 = code128("${fnc1}010950110153000310A$n", DecodeHintType.ASSUME_GS1 to true)
            assertEquals("]C1010950110153000310A$n", gs1.getText())
            val plain = code128("PART-$n")
            assertEquals("PART-$n", plain.getText())
            assertEquals("]C0", plain.getResultMetadata()!![ResultMetadataType.SYMBOLOGY_IDENTIFIER])
            assertEquals(false, plain.getResultMetadata()!![ResultMetadataType.READER_INIT])
        }
    }

    @Test
    fun databar_with_elements_that_look_like_a_finder_pattern() {
        for ((number, widths) in listOf(
            "09501101530003" to "151115111382114121113213212123116522312132211",
            "00033383000565" to "111112181157113111212411211171114721113315111",
            "00033383000008" to "111112181157113111212413111161119131113315111",
            "89308447217294" to "115311131319112211223211131422112834232112111",
        )) {
            assertEquals(number, rss14(row(widths)))
        }
    }

    @Test
    fun databar_with_a_composite_part() {
        assertEquals("09501101530003", rss14(row("121221233238112141141132122113119131223223111")))
    }

    @Test
    fun databar_with_one_narrow_element() {
        val widths = "151115111382114121113213212123116522312132211"
        // first element and direction of the four data characters
        for ((start, step) in listOf(1 to 1, 21 to -1, 22 to 1, 42 to -1)) for (i in 0 until 8) {
            val thin = start + step * i
            if (widths[thin] > '1') {
                assertEquals("09501101530003", rss14(row(widths, scale = 10, thin = thin, thinBy = 6)), "element $thin")
            }
        }
    }

    private fun turned(matrix: BitMatrix): BitMatrix { // 90 degrees clockwise
        val r = BitMatrix(matrix.getHeight(), matrix.getWidth())
        for (y in 0 until matrix.getHeight()) for (x in 0 until matrix.getWidth()) {
            if (matrix.get(x, y)) r.set(matrix.getHeight() - 1 - y, x)
        }
        return r
    }

    @Test
    fun orientation_is_the_clockwise_turn() {
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)
        for (format in listOf(BarcodeFormat.CODE_128, BarcodeFormat.CODABAR, BarcodeFormat.PDF_417)) {
            var picture = MultiFormatWriter().encode("12345678", format, 200, 80)
            for (degrees in listOf(0, 90, 180, 270)) {
                val r = MultiFormatReader().decode(bitmapOf(picture, 2), hints + (DecodeHintType.POSSIBLE_FORMATS to listOf(format)))
                assertEquals(degrees, r.getResultMetadata()!![ResultMetadataType.ORIENTATION] ?: 0, "$format")
                picture = turned(picture)
            }
        }
    }

    private fun picture(row: BitArray, upsideDown: Boolean) = BitMatrix(row.getSize(), 40).also {
        for (x in 0 until row.getSize()) if (row.get(if (upsideDown) row.getSize() - 1 - x else x)) for (y in 0 until 40) it.set(x, y)
    }

    @Test
    fun result_points_of_upside_down_codes() {
        val ean = MultiFormatWriter().encode("9501101530003", BarcodeFormat.EAN_13, 190, 1).getRow(0, null)
        val withAddOn = BitArray(ean.getSize() + 100)
        for (x in 0 until ean.getSize()) if (ean.get(x)) withAddOn.set(x)
        var bar = ean.getSize() - 1
        while (!ean.get(bar)) bar--
        // guard 1011, digit 1 in set A, 01, digit 2 in set A
        val extension = "1011" + "0011001" + "01" + "0010011"
        extension.forEachIndexed { i, c -> if (c == '1') for (d in 0 until 2) withAddOn.set(bar + 1 + 2 * (9 + i) + d) }
        for ((format, row, count) in listOf(
            Triple(BarcodeFormat.RSS_14, row("151115111382114121113213212123116522312132211", 3), 4),
            Triple(BarcodeFormat.EAN_13, withAddOn, 4),
        )) {
            val hints = mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.POSSIBLE_FORMATS to listOf(format))
            val (up, down) = listOf(false, true).map { turn ->
                MultiFormatReader().decode(bitmapOf(picture(row, turn), 1, 10), hints).getResultPoints()!!.map { it.getX() }
            }
            assertEquals(count, up.size, "$format")
            for (i in up.indices) assertEquals(row.getSize() + 20 - 1 - up[i], down[i], 3f, "$format")
        }
    }

    @Test
    fun codabar_after_a_dark_edge() {
        val code = CodaBarWriter().encode("A1234B")
        for (dark in listOf(0, 60)) {
            val row = BitArray(dark + 20 + code.size + 20)
            for (x in 0 until dark) row.set(x)
            for (x in code.indices) if (code[x]) row.set(dark + 20 + x)
            val points = CodaBarReader().decodeRow(0, row, null).getResultPoints()!!
            assertEquals(listOf(dark + 20f, dark + 20f + code.size), points.map { it.getX() })
        }
        for (text in listOf("A１２３B", "A٣٤٥B")) assertFailsWith<IllegalArgumentException> { CodaBarWriter().encode(text) }
    }

    @Test
    fun code_128_with_an_application_indicator() {
        for ((text, id) in listOf("A${fnc1}123" to "]C2", "12${fnc1}3456" to "]C2", "1234${fnc1}56" to "]C0", "AB${fnc1}12" to "]C0")) {
            assertEquals(id, code128(text).getResultMetadata()!![ResultMetadataType.SYMBOLOGY_IDENTIFIER], text)
        }
    }

    @Test
    fun code_39_check_digit_without_a_format() {
        val hints = mapOf(DecodeHintType.ASSUME_CODE_39_CHECK_DIGIT to true)
        fun picture(text: String) = bitmapOf(MultiFormatWriter().encode(text, BarcodeFormat.CODE_39, 200, 40), 2)
        assertFailsWith<NotFoundException> { MultiFormatReader().decode(picture("ABC123/"), hints) }
        val sum = "ABC123".sumOf { "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ-. $/+%".indexOf(it) } % 43
        val r = MultiFormatReader().decode(picture("ABC123" + "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ-. $/+%"[sum]), hints)
        assertEquals("ABC123", r.getText())
    }

    @Test
    fun ean_countries() {
        for ((number, country) in listOf("940012345678" to "NZ", "949912345678" to "NZ", "476012345678" to "AZ", "860012345678" to "RS")) {
            val r = EAN13Reader().decodeRow(0, EAN13Writer().encode(number, BarcodeFormat.EAN_13, 0, 1).getRow(0, null), null)
            assertEquals(country, r.getResultMetadata()!![ResultMetadataType.POSSIBLE_COUNTRY])
        }
    }
}
