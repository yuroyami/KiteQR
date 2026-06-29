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
// Ported to Kotlin for KiteQR from ZXing core/.../CodaBarReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitArray

/**
 * <p>Decodes Codabar barcodes.</p>
 *
 * @author Bas Vijfwinkel
 * @author David Walker
 */
class CodaBarReader : OneDReader() {

    // Keep some instance variables to avoid reallocations
    private val decodeRowResult: StringBuilder = StringBuilder(20)
    private var counters: IntArray = IntArray(80)
    private var counterLength: Int = 0

    override fun decodeRow(rowNumber: Int, row: BitArray, hints: Map<DecodeHintType, *>?): Result {

        counters.fill(0)
        setCounters(row)
        val startOffset = findStartPattern()
        var nextStart = startOffset

        decodeRowResult.setLength(0)
        do {
            val charOffset = toNarrowWidePattern(nextStart)
            if (charOffset == -1) {
                throw NotFoundException.getNotFoundInstance()
            }
            // Hack: We store the position in the alphabet table into a
            // StringBuilder, so that we can access the decoded patterns in
            // validatePattern. We'll translate to the actual characters later.
            decodeRowResult.append(charOffset.toChar())
            nextStart += 8
            // Stop as soon as we see the end character.
            if (decodeRowResult.length > 1 &&
                arrayContains(STARTEND_ENCODING, ALPHABET[charOffset])
            ) {
                break
            }
        } while (nextStart < counterLength) // no fixed end pattern so keep on reading while data is available

        // Look for whitespace after pattern:
        val trailingWhitespace = counters[nextStart - 1]
        var lastPatternSize = 0
        for (i in -8..-2) {
            lastPatternSize += counters[nextStart + i]
        }

        // We need to see whitespace equal to 50% of the last pattern size,
        // otherwise this is probably a false positive. The exception is if we are
        // at the end of the row. (I.e. the barcode barely fits.)
        if (nextStart < counterLength && trailingWhitespace < lastPatternSize / 2) {
            throw NotFoundException.getNotFoundInstance()
        }

        validatePattern(startOffset)

        // Translate character table offsets to actual characters.
        for (i in 0 until decodeRowResult.length) {
            decodeRowResult[i] = ALPHABET[decodeRowResult[i].code]
        }
        // Ensure a valid start and end character
        val startchar = decodeRowResult[0]
        if (!arrayContains(STARTEND_ENCODING, startchar)) {
            throw NotFoundException.getNotFoundInstance()
        }
        val endchar = decodeRowResult[decodeRowResult.length - 1]
        if (!arrayContains(STARTEND_ENCODING, endchar)) {
            throw NotFoundException.getNotFoundInstance()
        }

        // remove stop/start characters character and check if a long enough string is contained
        if (decodeRowResult.length <= MIN_CHARACTER_LENGTH) {
            // Almost surely a false positive ( start + stop + at least 1 character)
            throw NotFoundException.getNotFoundInstance()
        }

        if (hints == null || !hints.containsKey(DecodeHintType.RETURN_CODABAR_START_END)) {
            decodeRowResult.deleteAt(decodeRowResult.length - 1)
            decodeRowResult.deleteAt(0)
        }

        var runningCount = 0
        for (i in 0 until startOffset) {
            runningCount += counters[i]
        }
        val left = runningCount.toFloat()
        for (i in startOffset until nextStart - 1) {
            runningCount += counters[i]
        }
        val right = runningCount.toFloat()

        val result = Result(
            decodeRowResult.toString(),
            null,
            arrayOf(
                ResultPoint(left, rowNumber.toFloat()),
                ResultPoint(right, rowNumber.toFloat())
            ),
            BarcodeFormat.CODABAR
        )
        result.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]F0")
        return result
    }

    private fun validatePattern(start: Int) {
        // First, sum up the total size of our four categories of stripe sizes;
        val sizes = intArrayOf(0, 0, 0, 0)
        val counts = intArrayOf(0, 0, 0, 0)
        val end = decodeRowResult.length - 1

        // We break out of this loop in the middle, in order to handle
        // inter-character spaces properly.
        var pos = start
        for (i in 0..end) {
            var pattern = CHARACTER_ENCODINGS[decodeRowResult[i].code]
            for (j in 6 downTo 0) {
                // Even j = bars, while odd j = spaces. Categories 2 and 3 are for
                // long stripes, while 0 and 1 are for short stripes.
                val category = (j and 1) + (pattern and 1) * 2
                sizes[category] += counters[pos + j]
                counts[category]++
                pattern = pattern shr 1
            }
            // We ignore the inter-character space - it could be of any size.
            pos += 8
        }

        // Calculate our allowable size thresholds using fixed-point math.
        val maxes = FloatArray(4)
        val mins = FloatArray(4)
        // Define the threshold of acceptability to be the midpoint between the
        // average small stripe and the average large stripe. No stripe lengths
        // should be on the "wrong" side of that line.
        for (i in 0 until 2) {
            mins[i] = 0.0f // Accept arbitrarily small "short" stripes.
            mins[i + 2] = (sizes[i].toFloat() / counts[i] + sizes[i + 2].toFloat() / counts[i + 2]) / 2.0f
            maxes[i] = mins[i + 2]
            maxes[i + 2] = (sizes[i + 2] * MAX_ACCEPTABLE + PADDING) / counts[i + 2]
        }

        // Now verify that all of the stripes are within the thresholds.
        pos = start
        for (i in 0..end) {
            var pattern = CHARACTER_ENCODINGS[decodeRowResult[i].code]
            for (j in 6 downTo 0) {
                // Even j = bars, while odd j = spaces. Categories 2 and 3 are for
                // long stripes, while 0 and 1 are for short stripes.
                val category = (j and 1) + (pattern and 1) * 2
                val size = counters[pos + j]
                if (size < mins[category] || size > maxes[category]) {
                    throw NotFoundException.getNotFoundInstance()
                }
                pattern = pattern shr 1
            }
            pos += 8
        }
    }

    /**
     * Records the size of all runs of white and black pixels, starting with white.
     * This is just like recordPattern, except it records all the counters, and
     * uses our builtin "counters" member for storage.
     * @param row row to count from
     */
    private fun setCounters(row: BitArray) {
        counterLength = 0
        // Start from the first white bit.
        var i = row.getNextUnset(0)
        val end = row.getSize()
        if (i >= end) {
            throw NotFoundException.getNotFoundInstance()
        }
        var isWhite = true
        var count = 0
        while (i < end) {
            if (row.get(i) != isWhite) {
                count++
            } else {
                counterAppend(count)
                count = 1
                isWhite = !isWhite
            }
            i++
        }
        counterAppend(count)
    }

    private fun counterAppend(e: Int) {
        counters[counterLength] = e
        counterLength++
        if (counterLength >= counters.size) {
            val temp = IntArray(counterLength * 2)
            counters.copyInto(temp, 0, 0, counterLength)
            counters = temp
        }
    }

    private fun findStartPattern(): Int {
        var i = 1
        while (i < counterLength) {
            val charOffset = toNarrowWidePattern(i)
            if (charOffset != -1 && arrayContains(STARTEND_ENCODING, ALPHABET[charOffset])) {
                // Look for whitespace before start pattern, >= 50% of width of start pattern
                // We make an exception if the whitespace is the first element.
                var patternSize = 0
                for (j in i until i + 7) {
                    patternSize += counters[j]
                }
                if (i == 1 || counters[i - 1] >= patternSize / 2) {
                    return i
                }
            }
            i += 2
        }
        throw NotFoundException.getNotFoundInstance()
    }

    // Assumes that counters[position] is a bar.
    private fun toNarrowWidePattern(position: Int): Int {
        val end = position + 7
        if (end >= counterLength) {
            return -1
        }

        val theCounters = counters

        var maxBar = 0
        var minBar = Int.MAX_VALUE
        var j = position
        while (j < end) {
            val currentCounter = theCounters[j]
            if (currentCounter < minBar) {
                minBar = currentCounter
            }
            if (currentCounter > maxBar) {
                maxBar = currentCounter
            }
            j += 2
        }
        val thresholdBar = (minBar + maxBar) / 2

        var maxSpace = 0
        var minSpace = Int.MAX_VALUE
        j = position + 1
        while (j < end) {
            val currentCounter = theCounters[j]
            if (currentCounter < minSpace) {
                minSpace = currentCounter
            }
            if (currentCounter > maxSpace) {
                maxSpace = currentCounter
            }
            j += 2
        }
        val thresholdSpace = (minSpace + maxSpace) / 2

        var bitmask = 1 shl 7
        var pattern = 0
        for (i in 0 until 7) {
            val threshold = if ((i and 1) == 0) thresholdBar else thresholdSpace
            bitmask = bitmask shr 1
            if (theCounters[position + i] > threshold) {
                pattern = pattern or bitmask
            }
        }

        for (i in CHARACTER_ENCODINGS.indices) {
            if (CHARACTER_ENCODINGS[i] == pattern) {
                return i
            }
        }
        return -1
    }

    companion object {

        // These values are critical for determining how permissive the decoding
        // will be. All stripe sizes must be within the window these define, as
        // compared to the average stripe size.
        private const val MAX_ACCEPTABLE = 2.0f
        private const val PADDING = 1.5f

        private const val ALPHABET_STRING = "0123456789-\$:/.+ABCD"
        val ALPHABET = ALPHABET_STRING.toCharArray()

        /**
         * These represent the encodings of characters, as patterns of wide and narrow bars. The 7 least-significant bits of
         * each int correspond to the pattern of wide and narrow, with 1s representing "wide" and 0s representing narrow.
         */
        val CHARACTER_ENCODINGS = intArrayOf(
            0x003, 0x006, 0x009, 0x060, 0x012, 0x042, 0x021, 0x024, 0x030, 0x048, // 0-9
            0x00c, 0x018, 0x045, 0x051, 0x054, 0x015, 0x01A, 0x029, 0x00B, 0x00E  // -$:/.+ABCD
        )

        // minimal number of characters that should be present (including start and stop characters)
        // under normal circumstances this should be set to 3, but can be set higher
        // as a last-ditch attempt to reduce false positives.
        private const val MIN_CHARACTER_LENGTH = 3

        // official start and end patterns
        private val STARTEND_ENCODING = charArrayOf('A', 'B', 'C', 'D')

        fun arrayContains(array: CharArray?, key: Char): Boolean {
            if (array != null) {
                for (c in array) {
                    if (c == key) {
                        return true
                    }
                }
            }
            return false
        }
    }
}
