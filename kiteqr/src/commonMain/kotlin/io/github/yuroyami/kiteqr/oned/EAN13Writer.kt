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
// Ported to Kotlin for KiteQR from ZXing core/.../EAN13Writer.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.FormatException

/**
 * <p>This object renders an EAN13 code as a [io.github.yuroyami.kiteqr.common.BitMatrix].</p>
 *
 * @author aripollak@gmail.com (Ari Pollak)
 */
class EAN13Writer : UPCEANWriter() {

    override fun getSupportedWriteFormats(): Collection<BarcodeFormat>? {
        return setOf(BarcodeFormat.EAN_13)
    }

    override fun encode(contents: String): BooleanArray {
        var contents = contents
        val length = contents.length
        when (length) {
            12 -> {
                // No check digit present, calculate it and add it
                val check: Int
                try {
                    check = UPCEANReader.getStandardUPCEANChecksum(contents)
                } catch (fe: FormatException) {
                    throw IllegalArgumentException(fe)
                }
                contents += check
            }
            13 -> {
                try {
                    if (!UPCEANReader.checkStandardUPCEANChecksum(contents)) {
                        throw IllegalArgumentException("Contents do not pass checksum")
                    }
                } catch (ignored: FormatException) {
                    throw IllegalArgumentException("Illegal contents")
                }
            }
            else -> throw IllegalArgumentException(
                "Requested contents should be 12 or 13 digits long, but got " + length
            )
        }

        checkNumeric(contents)

        val firstDigit = contents[0].digitToInt(10)
        val parities = EAN13Reader.FIRST_DIGIT_ENCODINGS[firstDigit]
        val result = BooleanArray(CODE_WIDTH)
        var pos = 0

        pos += appendPattern(result, pos, UPCEANReader.START_END_PATTERN, true)

        // See EAN13Reader for a description of how the first digit & left bars are encoded
        for (i in 1..6) {
            var digit = contents[i].digitToInt(10)
            if ((parities shr (6 - i) and 1) == 1) {
                digit += 10
            }
            pos += appendPattern(result, pos, UPCEANReader.L_AND_G_PATTERNS[digit], false)
        }

        pos += appendPattern(result, pos, UPCEANReader.MIDDLE_PATTERN, false)

        for (i in 7..12) {
            val digit = contents[i].digitToInt(10)
            pos += appendPattern(result, pos, UPCEANReader.L_PATTERNS[digit], true)
        }
        appendPattern(result, pos, UPCEANReader.START_END_PATTERN, true)

        return result
    }

    companion object {
        private const val CODE_WIDTH = 3 + // start guard
            (7 * 6) + // left bars
            5 + // middle guard
            (7 * 6) + // right bars
            3 // end guard
    }
}
