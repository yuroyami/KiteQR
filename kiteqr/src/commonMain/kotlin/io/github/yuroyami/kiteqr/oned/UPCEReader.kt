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
// Ported to Kotlin for KiteQR from ZXing core/.../UPCEReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.common.BitArray

/**
 * <p>Implements decoding of the UPC-E format.</p>
 * <p><a href="http://www.barcodeisland.com/upce.phtml">This</a> is a great reference for
 * UPC-E information.</p>
 *
 * @author Sean Owen
 */
class UPCEReader : UPCEANReader() {

    private val decodeMiddleCounters: IntArray = IntArray(4)

    override fun decodeMiddle(row: BitArray, startRange: IntArray, result: StringBuilder): Int {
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
            result.append(('0'.code + bestMatch % 10).toChar())
            for (counter in counters) {
                rowOffset += counter
            }
            if (bestMatch >= 10) {
                lgPatternFound = lgPatternFound or (1 shl (5 - x))
            }
            x++
        }

        determineNumSysAndCheckDigit(result, lgPatternFound)

        return rowOffset
    }

    override fun decodeEnd(row: BitArray, endStart: Int): IntArray {
        return findGuardPattern(row, endStart, true, MIDDLE_END_PATTERN)
    }

    override fun checkChecksum(s: String): Boolean {
        return super.checkChecksum(convertUPCEtoUPCA(s))
    }

    override fun getBarcodeFormat(): BarcodeFormat {
        return BarcodeFormat.UPC_E
    }

    companion object {

        /**
         * The pattern that marks the middle, and end, of a UPC-E pattern.
         * There is no "second half" to a UPC-E barcode.
         */
        private val MIDDLE_END_PATTERN = intArrayOf(1, 1, 1, 1, 1, 1)

        /**
         * See [L_AND_G_PATTERNS]; these values similarly represent patterns of
         * even-odd parity encodings of digits that imply both the number system (0 or 1)
         * used, and the check digit.
         */
        val NUMSYS_AND_CHECK_DIGIT_PATTERNS = arrayOf(
            intArrayOf(0x38, 0x34, 0x32, 0x31, 0x2C, 0x26, 0x23, 0x2A, 0x29, 0x25),
            intArrayOf(0x07, 0x0B, 0x0D, 0x0E, 0x13, 0x19, 0x1C, 0x15, 0x16, 0x1A)
        )

        private fun determineNumSysAndCheckDigit(resultString: StringBuilder, lgPatternFound: Int) {
            for (numSys in 0..1) {
                for (d in 0 until 10) {
                    if (lgPatternFound == NUMSYS_AND_CHECK_DIGIT_PATTERNS[numSys][d]) {
                        resultString.insert(0, ('0'.code + numSys).toChar())
                        resultString.append(('0'.code + d).toChar())
                        return
                    }
                }
            }
            throw NotFoundException.getNotFoundInstance()
        }

        /**
         * Expands a UPC-E value back into its full, equivalent UPC-A code value.
         *
         * @param upce UPC-E code as string of digits
         * @return equivalent UPC-A code as string of digits
         */
        fun convertUPCEtoUPCA(upce: String): String {
            val upceChars = CharArray(6)
            // upce.getChars(1, 7, upceChars, 0)
            for (i in 0 until 6) {
                upceChars[i] = upce[1 + i]
            }
            val result = StringBuilder(12)
            result.append(upce[0])
            val lastChar = upceChars[5]
            when (lastChar) {
                '0', '1', '2' -> {
                    result.append(upceChars.concatToString(0, 2))
                    result.append(lastChar)
                    result.append("0000")
                    result.append(upceChars.concatToString(2, 5))
                }
                '3' -> {
                    result.append(upceChars.concatToString(0, 3))
                    result.append("00000")
                    result.append(upceChars.concatToString(3, 5))
                }
                '4' -> {
                    result.append(upceChars.concatToString(0, 4))
                    result.append("00000")
                    result.append(upceChars[4])
                }
                else -> {
                    result.append(upceChars.concatToString(0, 5))
                    result.append("0000")
                    result.append(lastChar)
                }
            }
            // Only append check digit in conversion if supplied
            if (upce.length >= 8) {
                result.append(upce[7])
            }
            return result.toString()
        }
    }
}
