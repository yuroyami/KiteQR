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
// Ported to Kotlin for KiteQR from ZXing core/.../ITFReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitArray
import kotlin.math.min

/**
 * <p>Implements decoding of the ITF format, or Interleaved Two of Five.</p>
 *
 * <p>This Reader will scan ITF barcodes of certain lengths only.</p>
 *
 * @author kevin.osullivan@sita.aero, SITA Lab.
 */
class ITFReader : OneDReader() {

    // Stores the actual narrow line width of the image being decoded.
    private var narrowLineWidth = -1

    override fun decodeRow(rowNumber: Int, row: BitArray, hints: Map<DecodeHintType, *>?): Result {

        // Find out where the Middle section (payload) starts & ends
        val startRange = decodeStart(row)
        val endRange = decodeEnd(row)

        val result = StringBuilder(20)
        decodeMiddle(row, startRange[1], endRange[0], result)
        val resultString = result.toString()

        var allowedLengths: IntArray? = null
        if (hints != null) {
            allowedLengths = hints[DecodeHintType.ALLOWED_LENGTHS] as IntArray?
        }
        if (allowedLengths == null) {
            allowedLengths = DEFAULT_ALLOWED_LENGTHS
        }

        // To avoid false positives with 2D barcodes (and other patterns), make
        // an assumption that the decoded string must be a 'standard' length if it's short
        val length = resultString.length
        var lengthOK = false
        var maxAllowedLength = 0
        for (allowedLength in allowedLengths) {
            if (length == allowedLength) {
                lengthOK = true
                break
            }
            if (allowedLength > maxAllowedLength) {
                maxAllowedLength = allowedLength
            }
        }
        if (!lengthOK && length > maxAllowedLength) {
            lengthOK = true
        }
        if (!lengthOK) {
            throw FormatException.getFormatInstance()
        }

        val resultObject = Result(
            resultString,
            null, // no natural byte representation for these barcodes
            arrayOf(
                ResultPoint(startRange[1].toFloat(), rowNumber.toFloat()),
                ResultPoint(endRange[0].toFloat(), rowNumber.toFloat())
            ),
            BarcodeFormat.ITF
        )
        resultObject.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]I0")
        return resultObject
    }

    /**
     * Identify where the start of the middle / payload section starts.
     *
     * @param row row of black/white values to search
     * @return Array, containing index of start of 'start block' and end of
     *         'start block'
     */
    private fun decodeStart(row: BitArray): IntArray {
        val endStart = skipWhiteSpace(row)
        val startPattern = findGuardPattern(row, endStart, START_PATTERN)

        // Determine the width of a narrow line in pixels. We can do this by
        // getting the width of the start pattern and dividing by 4 because its
        // made up of 4 narrow lines.
        this.narrowLineWidth = (startPattern[1] - startPattern[0]) / 4

        validateQuietZone(row, startPattern[0])

        return startPattern
    }

    /**
     * The start & end patterns must be pre/post fixed by a quiet zone. This
     * zone must be at least 10 times the width of a narrow line.  Scan back until
     * we either get to the start of the barcode or match the necessary number of
     * quiet zone pixels.
     *
     * @param row bit array representing the scanned barcode.
     * @param startPattern index into row of the start or end pattern.
     * @throws NotFoundException if the quiet zone cannot be found
     */
    private fun validateQuietZone(row: BitArray, startPattern: Int) {

        var quietCount = this.narrowLineWidth * 10 // expect to find this many pixels of quiet zone

        // if there are not so many pixel at all let's try as many as possible
        quietCount = min(quietCount, startPattern)

        var i = startPattern - 1
        while (quietCount > 0 && i >= 0) {
            if (row.get(i)) {
                break
            }
            quietCount--
            i--
        }
        if (quietCount != 0) {
            // Unable to find the necessary number of quiet zone pixels.
            throw NotFoundException.getNotFoundInstance()
        }
    }

    /**
     * Identify where the end of the middle / payload section ends.
     *
     * @param row row of black/white values to search
     * @return Array, containing index of start of 'end block' and end of 'end
     *         block'
     */
    private fun decodeEnd(row: BitArray): IntArray {

        // For convenience, reverse the row and then
        // search from 'the start' for the end block
        row.reverse()
        try {
            val endStart = skipWhiteSpace(row)
            var endPattern: IntArray
            try {
                endPattern = findGuardPattern(row, endStart, END_PATTERN_REVERSED[0])
            } catch (nfe: NotFoundException) {
                endPattern = findGuardPattern(row, endStart, END_PATTERN_REVERSED[1])
            }

            // The start & end patterns must be pre/post fixed by a quiet zone. This
            // zone must be at least 10 times the width of a narrow line.
            validateQuietZone(row, endPattern[0])

            // Now recalculate the indices of where the 'endblock' starts & stops to
            // accommodate the reversed nature of the search
            val temp = endPattern[0]
            endPattern[0] = row.getSize() - endPattern[1]
            endPattern[1] = row.getSize() - temp

            return endPattern
        } finally {
            // Put the row back the right way.
            row.reverse()
        }
    }

    companion object {

        private const val MAX_AVG_VARIANCE = 0.38f
        private const val MAX_INDIVIDUAL_VARIANCE_2X = 0.5f // 2x wide lines -> stricter
        private const val MAX_INDIVIDUAL_VARIANCE_3X = 0.75f // 3x wide lines -> less strict

        private const val W = 3 // Pixel width of a 3x wide line
        private const val w = 2 // Pixel width of a 2x wide line
        private const val N = 1 // Pixel width of a narrow line

        /** Valid ITF lengths. Anything longer than the largest value is also allowed. */
        private val DEFAULT_ALLOWED_LENGTHS = intArrayOf(6, 8, 10, 12, 14)

        /**
         * Start/end guard pattern.
         *
         * Note: The end pattern is reversed because the row is reversed before
         * searching for the END_PATTERN
         */
        private val START_PATTERN = intArrayOf(N, N, N, N)
        private val END_PATTERN_REVERSED = arrayOf(
            intArrayOf(N, N, w), // 2x
            intArrayOf(N, N, W)  // 3x
        )

        // See ITFWriter.PATTERNS

        /**
         * Patterns of Wide / Narrow lines to indicate each digit
         */
        private val PATTERNS = arrayOf(
            intArrayOf(N, N, w, w, N), // 0
            intArrayOf(w, N, N, N, w), // 1
            intArrayOf(N, w, N, N, w), // 2
            intArrayOf(w, w, N, N, N), // 3
            intArrayOf(N, N, w, N, w), // 4
            intArrayOf(w, N, w, N, N), // 5
            intArrayOf(N, w, w, N, N), // 6
            intArrayOf(N, N, N, w, w), // 7
            intArrayOf(w, N, N, w, N), // 8
            intArrayOf(N, w, N, w, N), // 9
            intArrayOf(N, N, W, W, N), // 0
            intArrayOf(W, N, N, N, W), // 1
            intArrayOf(N, W, N, N, W), // 2
            intArrayOf(W, W, N, N, N), // 3
            intArrayOf(N, N, W, N, W), // 4
            intArrayOf(W, N, W, N, N), // 5
            intArrayOf(N, W, W, N, N), // 6
            intArrayOf(N, N, N, W, W), // 7
            intArrayOf(W, N, N, W, N), // 8
            intArrayOf(N, W, N, W, N)  // 9
        )

        /**
         * @param row          row of black/white values to search
         * @param payloadStart offset of start pattern
         * @param resultString [StringBuilder] to append decoded chars to
         * @throws NotFoundException if decoding could not complete successfully
         */
        private fun decodeMiddle(
            row: BitArray,
            payloadStart: Int,
            payloadEnd: Int,
            resultString: StringBuilder
        ) {
            var payloadStart = payloadStart

            // Digits are interleaved in pairs - 5 black lines for one digit, and the
            // 5 interleaved white lines for the second digit.
            // Therefore, need to scan 10 lines and then
            // split these into two arrays
            val counterDigitPair = IntArray(10)
            val counterBlack = IntArray(5)
            val counterWhite = IntArray(5)

            while (payloadStart < payloadEnd) {

                // Get 10 runs of black/white.
                recordPattern(row, payloadStart, counterDigitPair)
                // Split them into each array
                for (k in 0 until 5) {
                    val twoK = 2 * k
                    counterBlack[k] = counterDigitPair[twoK]
                    counterWhite[k] = counterDigitPair[twoK + 1]
                }

                var bestMatch = decodeDigit(counterBlack)
                resultString.append(('0'.code + bestMatch).toChar())
                bestMatch = decodeDigit(counterWhite)
                resultString.append(('0'.code + bestMatch).toChar())

                for (counterDigit in counterDigitPair) {
                    payloadStart += counterDigit
                }
            }
        }

        /**
         * Skip all whitespace until we get to the first black line.
         *
         * @param row row of black/white values to search
         * @return index of the first black line.
         * @throws NotFoundException Throws exception if no black lines are found in the row
         */
        private fun skipWhiteSpace(row: BitArray): Int {
            val width = row.getSize()
            val endStart = row.getNextSet(0)
            if (endStart == width) {
                throw NotFoundException.getNotFoundInstance()
            }

            return endStart
        }

        /**
         * @param row       row of black/white values to search
         * @param rowOffset position to start search
         * @param pattern   pattern of counts of number of black and white pixels that are
         *                  being searched for as a pattern
         * @return start/end horizontal offset of guard pattern, as an array of two
         *         ints
         * @throws NotFoundException if pattern is not found
         */
        private fun findGuardPattern(row: BitArray, rowOffset: Int, pattern: IntArray): IntArray {
            val patternLength = pattern.size
            val counters = IntArray(patternLength)
            val width = row.getSize()
            var isWhite = false

            var counterPosition = 0
            var patternStart = rowOffset
            for (x in rowOffset until width) {
                if (row.get(x) != isWhite) {
                    counters[counterPosition]++
                } else {
                    if (counterPosition == patternLength - 1) {
                        if (patternMatchVariance(counters, pattern, MAX_INDIVIDUAL_VARIANCE_2X) < MAX_AVG_VARIANCE) {
                            return intArrayOf(patternStart, x)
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

        /**
         * Attempts to decode a sequence of ITF black/white lines into single
         * digit.
         *
         * @param counters the counts of runs of observed black/white/black/... values
         * @return The decoded digit
         * @throws NotFoundException if digit cannot be decoded
         */
        private fun decodeDigit(counters: IntArray): Int {
            var bestVariance = MAX_AVG_VARIANCE // worst variance we'll accept
            var bestMatch = -1
            val max = PATTERNS.size
            for (i in 0 until max) {
                val pattern = PATTERNS[i]
                val maxVariance = if (i <= 9) MAX_INDIVIDUAL_VARIANCE_2X else MAX_INDIVIDUAL_VARIANCE_3X
                val variance = patternMatchVariance(counters, pattern, maxVariance)
                if (variance < bestVariance) {
                    bestVariance = variance
                    bestMatch = i
                } else if (variance == bestVariance) {
                    // if we find a second 'best match' with the same variance, we can not reliably report to have a suitable match
                    bestMatch = -1
                }
            }
            if (bestMatch >= 0) {
                return bestMatch % 10
            } else {
                throw NotFoundException.getNotFoundInstance()
            }
        }
    }
}
