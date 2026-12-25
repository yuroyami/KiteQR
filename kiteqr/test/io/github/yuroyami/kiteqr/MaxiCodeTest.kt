/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.maxicode.decoder.DecodedBitStreamParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MaxiCodeTest {

    /** "[)>" RS "01" GS and nothing after it: too short for the postcode, which goes in at index 9. */
    @Test
    fun truncated_structured_carrier_message() {
        for (mode in 2..3) {
            val codewords = ByteArray(94) { 33 } // PAD
            for (i in 0 until 10) codewords[i] = 0
            codewords[0] = mode.toByte()
            byteArrayOf(59, 42, 41, 59, 40, 30, 48, 49, 29).copyInto(codewords, 10)
            assertFailsWith<FormatException> { DecodedBitStreamParser.decode(codewords, mode) }
        }
    }

    @Test
    fun eci() {
        fun parse(vararg codewords: Int): String? {
            val all = ByteArray(94) { 33 } // PAD
            all[0] = 4
            codewords.forEachIndexed { i, c -> all[i + 1] = c.toByte() }
            return DecodedBitStreamParser.decode(all, 4).getText()
        }
        assertEquals("ABCA", parse(1, 2, 3, 27, 3, 1))
        // Shift D 0 and shift C 9 are the bytes E0 and C9: in ISO-8859-7 (ECI 9) two Greek letters
        assertEquals("\u00E0\u00C9", parse(61, 0, 60, 9))
        assertEquals("A\u03B0\u0399", parse(1, 27, 9, 61, 0, 60, 9))
        assertEquals("AB", parse(27, 0x20, 26, 1, 2)) // UTF-8, with two codewords
        assertFailsWith<FormatException> { parse(27, 0x2E, 3, 1) } // 899
        assertFailsWith<FormatException> { parse(27, 0x3F, 1) }
    }
}
