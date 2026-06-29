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
// Ported to Kotlin for KiteQR from ZXing core/.../Code39Reader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.ChecksumException
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitArray
import kotlin.math.max

/**
 * <p>Decodes Code 39 barcodes. Supports "Full ASCII Code 39" if USE_CODE_39_EXTENDED_MODE is set.</p>
 *
 * @author Sean Owen
 * @see Code93Reader
 */
class Code39Reader
/**
 * Creates a reader that can be configured to check the last character as a check digit,
 * or optionally attempt to decode "extended Code 39" sequences that are used to encode
 * the full ASCII character set.
 *
 * @param usingCheckDigit if true, treat the last data character as a check digit, not
 * data, and verify that the checksum passes.
 * @param extendedMode if true, will attempt to decode extended Code 39 sequences in the
 * text.
 */
constructor(
    private val usingCheckDigit: Boolean = false,
    private val extendedMode: Boolean = false
) : OneDReader() {

    private val decodeRowResult: StringBuilder = StringBuilder(20)
    private val counters: IntArray = IntArray(9)

    override fun decodeRow(rowNumber: Int, row: BitArray, hints: Map<DecodeHintType, *>?): Result {

        val theCounters = counters
        theCounters.fill(0)
        val result = decodeRowResult
        result.setLength(0)

        val start = findAsteriskPattern(row, theCounters)
        // Read off white space
        var nextStart = row.getNextSet(start[1])
        val end = row.getSize()

        var decodedChar: Char
        var lastStart: Int
        do {
            recordPattern(row, nextStart, theCounters)
            val pattern = toNarrowWidePattern(theCounters)
            if (pattern < 0) {
                throw NotFoundException.getNotFoundInstance()
            }
            decodedChar = patternToChar(pattern)
            result.append(decodedChar)
            lastStart = nextStart
            for (counter in theCounters) {
                nextStart += counter
            }
            // Read off white space
            nextStart = row.getNextSet(nextStart)
        } while (decodedChar != '*')
        result.setLength(result.length - 1) // remove asterisk

        // Look for whitespace after pattern:
        var lastPatternSize = 0
        for (counter in theCounters) {
            lastPatternSize += counter
        }
        val whiteSpaceAfterEnd = nextStart - lastStart - lastPatternSize
        // If 50% of last pattern size, following last pattern, is not whitespace, fail
        // (but if it's whitespace to the very end of the image, that's OK)
        if (nextStart != end && (whiteSpaceAfterEnd * 2) < lastPatternSize) {
            throw NotFoundException.getNotFoundInstance()
        }

        if (usingCheckDigit) {
            if (result.length == 0) {
                // false positive -- a symbol with no payload cannot carry a check digit
                throw NotFoundException.getNotFoundInstance()
            }
            val max = result.length - 1
            var total = 0
            for (i in 0 until max) {
                total += ALPHABET_STRING.indexOf(decodeRowResult[i])
            }
            if (result[max] != ALPHABET_STRING[total % 43]) {
                throw ChecksumException.getChecksumInstance()
            }
            result.setLength(max)
        }

        if (result.length == 0) {
            // false positive
            throw NotFoundException.getNotFoundInstance()
        }

        val resultString: String
        if (extendedMode) {
            resultString = decodeExtended(result)
        } else {
            resultString = result.toString()
        }

        val left = (start[1] + start[0]) / 2.0f
        val right = lastStart + lastPatternSize / 2.0f

        val resultObject = Result(
            resultString,
            null,
            arrayOf(
                ResultPoint(left, rowNumber.toFloat()),
                ResultPoint(right, rowNumber.toFloat())
            ),
            BarcodeFormat.CODE_39
        )
        resultObject.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]A0")
        return resultObject
    }

    companion object {

        const val ALPHABET_STRING = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ-. \$/+%"

        /**
         * These represent the encodings of characters, as patterns of wide and narrow bars.
         * The 9 least-significant bits of each int correspond to the pattern of wide and narrow,
         * with 1s representing "wide" and 0s representing narrow.
         */
        val CHARACTER_ENCODINGS = intArrayOf(
            0x034, 0x121, 0x061, 0x160, 0x031, 0x130, 0x070, 0x025, 0x124, 0x064, // 0-9
            0x109, 0x049, 0x148, 0x019, 0x118, 0x058, 0x00D, 0x10C, 0x04C, 0x01C, // A-J
            0x103, 0x043, 0x142, 0x013, 0x112, 0x052, 0x007, 0x106, 0x046, 0x016, // K-T
            0x181, 0x0C1, 0x1C0, 0x091, 0x190, 0x0D0, 0x085, 0x184, 0x0C4, 0x0A8, // U-$
            0x0A2, 0x08A, 0x02A // /-%
        )

        const val ASTERISK_ENCODING = 0x094

        private fun findAsteriskPattern(row: BitArray, counters: IntArray): IntArray {
            val width = row.getSize()
            val rowOffset = row.getNextSet(0)

            var counterPosition = 0
            var patternStart = rowOffset
            var isWhite = false
            val patternLength = counters.size

            for (i in rowOffset until width) {
                if (row.get(i) != isWhite) {
                    counters[counterPosition]++
                } else {
                    if (counterPosition == patternLength - 1) {
                        // Look for whitespace before start pattern, >= 50% of width of start pattern
                        if (toNarrowWidePattern(counters) == ASTERISK_ENCODING &&
                            row.isRange(max(0, patternStart - ((i - patternStart) / 2)), patternStart, false)
                        ) {
                            return intArrayOf(patternStart, i)
                        }
                        patternStart += counters[0] + counters[1]
                        counters.copyInto(counters, 0, 2, 2 + (counterPosition - 1))
                        counters[counterPosition - 1] = 0
                        counters[counterPosition] = 0
                        counterPosition--
                    } else {
                        counterPosition++
                    }
                    counters[counterPosition] = 1
                    isWhite = !isWhite
                }
            }
            throw NotFoundException.getNotFoundInstance()
        }

        // For efficiency, returns -1 on failure. Not throwing here saved as many as 700 exceptions
        // per image when using some of our blackbox images.
        private fun toNarrowWidePattern(counters: IntArray): Int {
            val numCounters = counters.size
            var maxNarrowCounter = 0
            var wideCounters: Int
            do {
                var minCounter = Int.MAX_VALUE
                for (counter in counters) {
                    if (counter < minCounter && counter > maxNarrowCounter) {
                        minCounter = counter
                    }
                }
                maxNarrowCounter = minCounter
                wideCounters = 0
                var totalWideCountersWidth = 0
                var pattern = 0
                for (i in 0 until numCounters) {
                    val counter = counters[i]
                    if (counter > maxNarrowCounter) {
                        pattern = pattern or (1 shl (numCounters - 1 - i))
                        wideCounters++
                        totalWideCountersWidth += counter
                    }
                }
                if (wideCounters == 3) {
                    // Found 3 wide counters, but are they close enough in width?
                    // We can perform a cheap, conservative check to see if any individual
                    // counter is more than 1.5 times the average:
                    var i = 0
                    while (i < numCounters && wideCounters > 0) {
                        val counter = counters[i]
                        if (counter > maxNarrowCounter) {
                            wideCounters--
                            // totalWideCountersWidth = 3 * average, so this checks if counter >= 3/2 * average
                            if ((counter * 2) >= totalWideCountersWidth) {
                                return -1
                            }
                        }
                        i++
                    }
                    return pattern
                }
            } while (wideCounters > 3)
            return -1
        }

        private fun patternToChar(pattern: Int): Char {
            for (i in CHARACTER_ENCODINGS.indices) {
                if (CHARACTER_ENCODINGS[i] == pattern) {
                    return ALPHABET_STRING[i]
                }
            }
            if (pattern == ASTERISK_ENCODING) {
                return '*'
            }
            throw NotFoundException.getNotFoundInstance()
        }

        private fun decodeExtended(encoded: CharSequence): String {
            val length = encoded.length
            val decoded = StringBuilder(length)
            var i = 0
            while (i < length) {
                val c = encoded[i]
                if (c == '+' || c == '$' || c == '%' || c == '/') {
                    if (i >= length - 1) {
                        throw FormatException.getFormatInstance()
                    }
                    val next = encoded[i + 1]
                    var decodedChar = ' '
                    when (c) {
                        '+' ->
                            // +A to +Z map to a to z
                            if (next in 'A'..'Z') {
                                decodedChar = (next.code + 32).toChar()
                            } else {
                                throw FormatException.getFormatInstance()
                            }
                        '$' ->
                            // $A to $Z map to control codes SH to SB
                            if (next in 'A'..'Z') {
                                decodedChar = (next.code - 64).toChar()
                            } else {
                                throw FormatException.getFormatInstance()
                            }
                        '%' ->
                            // %A to %E map to control codes ESC to US
                            if (next in 'A'..'E') {
                                decodedChar = (next.code - 38).toChar()
                            } else if (next in 'F'..'J') {
                                decodedChar = (next.code - 11).toChar()
                            } else if (next in 'K'..'O') {
                                decodedChar = (next.code + 16).toChar()
                            } else if (next in 'P'..'T') {
                                decodedChar = (next.code + 43).toChar()
                            } else if (next == 'U') {
                                decodedChar = 0.toChar()
                            } else if (next == 'V') {
                                decodedChar = '@'
                            } else if (next == 'W') {
                                decodedChar = '`'
                            } else if (next == 'X' || next == 'Y' || next == 'Z') {
                                decodedChar = 127.toChar()
                            } else {
                                throw FormatException.getFormatInstance()
                            }
                        '/' ->
                            // /A to /O map to ! to , and /Z maps to :
                            if (next in 'A'..'O') {
                                decodedChar = (next.code - 32).toChar()
                            } else if (next == 'Z') {
                                decodedChar = ':'
                            } else {
                                throw FormatException.getFormatInstance()
                            }
                    }
                    decoded.append(decodedChar)
                    // bump up i again since we read two characters
                    i++
                } else {
                    decoded.append(c)
                }
                i++
            }
            return decoded.toString()
        }
    }
}
