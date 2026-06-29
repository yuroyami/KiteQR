/*
 * Copyright 2009 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../UPCEWriter.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.FormatException

/**
 * This object renders an UPC-E code as a [io.github.yuroyami.kiteqr.common.BitMatrix].
 *
 * @author 0979097955s@gmail.com (RX)
 */
class UPCEWriter : UPCEANWriter() {

    override fun getSupportedWriteFormats(): Collection<BarcodeFormat>? {
        return setOf(BarcodeFormat.UPC_E)
    }

    override fun encode(contents: String): BooleanArray {
        var contents = contents
        val length = contents.length
        when (length) {
            7 -> {
                // No check digit present, calculate it and add it
                val check: Int
                try {
                    check = UPCEANReader.getStandardUPCEANChecksum(UPCEReader.convertUPCEtoUPCA(contents))
                } catch (fe: FormatException) {
                    throw IllegalArgumentException(fe)
                }
                contents += check
            }
            8 -> {
                try {
                    if (!UPCEANReader.checkStandardUPCEANChecksum(UPCEReader.convertUPCEtoUPCA(contents))) {
                        throw IllegalArgumentException("Contents do not pass checksum")
                    }
                } catch (ignored: FormatException) {
                    throw IllegalArgumentException("Illegal contents")
                }
            }
            else -> throw IllegalArgumentException(
                "Requested contents should be 7 or 8 digits long, but got " + length
            )
        }

        checkNumeric(contents)

        val firstDigit = contents[0].digitToInt(10)
        if (firstDigit != 0 && firstDigit != 1) {
            throw IllegalArgumentException("Number system must be 0 or 1")
        }

        val checkDigit = contents[7].digitToInt(10)
        val parities = UPCEReader.NUMSYS_AND_CHECK_DIGIT_PATTERNS[firstDigit][checkDigit]
        val result = BooleanArray(CODE_WIDTH)

        var pos = appendPattern(result, 0, UPCEANReader.START_END_PATTERN, true)

        for (i in 1..6) {
            var digit = contents[i].digitToInt(10)
            if ((parities shr (6 - i) and 1) == 1) {
                digit += 10
            }
            pos += appendPattern(result, pos, UPCEANReader.L_AND_G_PATTERNS[digit], false)
        }

        appendPattern(result, pos, UPCEANReader.END_PATTERN, false)

        return result
    }

    companion object {
        private const val CODE_WIDTH = 3 + // start guard
            (7 * 6) + // bars
            6 // end guard
    }
}
