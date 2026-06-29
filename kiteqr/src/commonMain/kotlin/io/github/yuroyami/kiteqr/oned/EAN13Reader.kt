/*
 * Copyright 2008 ZXing authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Ported to Kotlin for KiteQR from ZXing core/.../EAN13Reader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.common.BitArray

/**
 * <p>Implements decoding of the EAN-13 format.</p>
 *
 * @author dswitkin@google.com (Daniel Switkin)
 * @author Sean Owen
 * @author alasdair@google.com (Alasdair Mackintosh)
 */
class EAN13Reader : UPCEANReader() {

    private val decodeMiddleCounters: IntArray = IntArray(4)

    override fun decodeMiddle(
        row: BitArray,
        startRange: IntArray,
        resultString: StringBuilder
    ): Int {
        val counters = decodeMiddleCounters
        counters[0] = 0
        counters[1] = 0
        counters[2] = 0
        counters[3] = 0
        val end = row.getSize()
        var rowOffset = startRange[1]

        var lgPatternFound = 0

        var x = 0
        while (x < 6 && rowOffset < end) {
            val bestMatch = decodeDigit(row, counters, rowOffset, L_AND_G_PATTERNS)
            resultString.append(('0'.code + bestMatch % 10).toChar())
            for (counter in counters) {
                rowOffset += counter
            }
            if (bestMatch >= 10) {
                lgPatternFound = lgPatternFound or (1 shl (5 - x))
            }
            x++
        }

        determineFirstDigit(resultString, lgPatternFound)

        val middleRange = findGuardPattern(row, rowOffset, true, MIDDLE_PATTERN)
        rowOffset = middleRange[1]

        x = 0
        while (x < 6 && rowOffset < end) {
            val bestMatch = decodeDigit(row, counters, rowOffset, L_PATTERNS)
            resultString.append(('0'.code + bestMatch).toChar())
            for (counter in counters) {
                rowOffset += counter
            }
            x++
        }

        return rowOffset
    }

    override fun getBarcodeFormat(): BarcodeFormat {
        return BarcodeFormat.EAN_13
    }

    companion object {

        // For an EAN-13 barcode, the first digit is represented by the parities used
        // to encode the next six digits, according to the table below. See
        // http://en.wikipedia.org/wiki/EAN-13
        //
        // The encoding is represented by the following array, which is a bit pattern
        // using Odd = 0 and Even = 1. For example, 5 is represented by:
        //
        //              Odd Even Even Odd Odd Even
        // in binary:
        //                0    1    1   0   0    1   == 0x19
        //
        val FIRST_DIGIT_ENCODINGS = intArrayOf(
            0x00, 0x0B, 0x0D, 0xE, 0x13, 0x19, 0x1C, 0x15, 0x16, 0x1A
        )

        /**
         * Based on pattern of odd-even ('L' and 'G') patterns used to encoded the explicitly-encoded
         * digits in a barcode, determines the implicitly encoded first digit and adds it to the
         * result string.
         *
         * @param resultString string to insert decoded first digit into
         * @param lgPatternFound int whose bits indicates the pattern of odd/even L/G patterns used to
         *  encode digits
         * @throws NotFoundException if first digit cannot be determined
         */
        private fun determineFirstDigit(resultString: StringBuilder, lgPatternFound: Int) {
            for (d in 0 until 10) {
                if (lgPatternFound == FIRST_DIGIT_ENCODINGS[d]) {
                    resultString.insert(0, ('0'.code + d).toChar())
                    return
                }
            }
            throw NotFoundException.getNotFoundInstance()
        }
    }
}
