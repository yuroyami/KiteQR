/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.oned.Code128Reader
import io.github.yuroyami.kiteqr.oned.Code128Writer
import io.github.yuroyami.kiteqr.oned.rss.RSS14Reader
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
