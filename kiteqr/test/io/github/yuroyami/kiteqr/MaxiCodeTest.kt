/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.maxicode.decoder.DecodedBitStreamParser
import kotlin.test.Test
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
}
