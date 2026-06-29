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
// Ported to Kotlin for KiteQR from ZXing core/.../UPCEANReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.ChecksumException
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ReaderException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.ResultPointCallback
import io.github.yuroyami.kiteqr.common.BitArray

/**
 * <p>Encapsulates functionality and implementation that is common to UPC and EAN families
 * of one-dimensional barcodes.</p>
 *
 * @author dswitkin@google.com (Daniel Switkin)
 * @author Sean Owen
 * @author alasdair@google.com (Alasdair Mackintosh)
 */
abstract class UPCEANReader protected constructor() : OneDReader() {

    private val decodeRowStringBuffer: StringBuilder = StringBuilder(20)
    private val extensionReader: UPCEANExtensionSupport = UPCEANExtensionSupport()
    private val eanManSupport: EANManufacturerOrgSupport = EANManufacturerOrgSupport()

    override fun decodeRow(rowNumber: Int, row: BitArray, hints: Map<DecodeHintType, *>?): Result {
        return decodeRow(rowNumber, row, findStartGuardPattern(row), hints)
    }

    /**
     * <p>Like [decodeRow], but
     * allows caller to inform method about where the UPC/EAN start pattern is
     * found. This allows this to be computed once and reused across many implementations.</p>
     *
     * @param rowNumber row index into the image
     * @param row encoding of the row of the barcode image
     * @param startGuardRange start/end column where the opening start pattern was found
     * @param hints optional hints that influence decoding
     * @return [Result] encapsulating the result of decoding a barcode in the row
     * @throws NotFoundException if no potential barcode is found
     * @throws ChecksumException if a potential barcode is found but does not pass its checksum
     * @throws FormatException if a potential barcode is found but format is invalid
     */
    open fun decodeRow(
        rowNumber: Int,
        row: BitArray,
        startGuardRange: IntArray,
        hints: Map<DecodeHintType, *>?
    ): Result {

        val resultPointCallback = if (hints == null) null else
            hints[DecodeHintType.NEED_RESULT_POINT_CALLBACK] as ResultPointCallback?
        var symbologyIdentifier = 0

        if (resultPointCallback != null) {
            resultPointCallback.foundPossibleResultPoint(
                ResultPoint(
                    (startGuardRange[0] + startGuardRange[1]) / 2.0f, rowNumber.toFloat()
                )
            )
        }

        val result = decodeRowStringBuffer
        result.setLength(0)
        val endStart = decodeMiddle(row, startGuardRange, result)

        if (resultPointCallback != null) {
            resultPointCallback.foundPossibleResultPoint(
                ResultPoint(
                    endStart.toFloat(), rowNumber.toFloat()
                )
            )
        }

        val endRange = decodeEnd(row, endStart)

        if (resultPointCallback != null) {
            resultPointCallback.foundPossibleResultPoint(
                ResultPoint(
                    (endRange[0] + endRange[1]) / 2.0f, rowNumber.toFloat()
                )
            )
        }

        // Make sure there is a quiet zone at least as big as the end pattern after the barcode. The
        // spec might want more whitespace, but in practice this is the maximum we can count on.
        val end = endRange[1]
        val quietEnd = end + (end - endRange[0])
        if (quietEnd >= row.getSize() || !row.isRange(end, quietEnd, false)) {
            throw NotFoundException.getNotFoundInstance()
        }

        val resultString = result.toString()
        // UPC/EAN should never be less than 8 chars anyway
        if (resultString.length < 8) {
            throw FormatException.getFormatInstance()
        }
        if (!checkChecksum(resultString)) {
            throw ChecksumException.getChecksumInstance()
        }

        val left = (startGuardRange[1] + startGuardRange[0]) / 2.0f
        val right = (endRange[1] + endRange[0]) / 2.0f
        val format = getBarcodeFormat()
        val decodeResult = Result(
            resultString,
            null, // no natural byte representation for these barcodes
            arrayOf(
                ResultPoint(left, rowNumber.toFloat()),
                ResultPoint(right, rowNumber.toFloat())
            ),
            format
        )

        var extensionLength = 0

        try {
            val extensionResult = extensionReader.decodeRow(rowNumber, row, endRange[1])
            decodeResult.putMetadata(ResultMetadataType.UPC_EAN_EXTENSION, extensionResult.getText()!!)
            decodeResult.putAllMetadata(extensionResult.getResultMetadata())
            decodeResult.addResultPoints(extensionResult.getResultPoints())
            extensionLength = extensionResult.getText()!!.length
        } catch (re: ReaderException) {
            // continue
        }

        val allowedExtensions =
            if (hints == null) null else hints[DecodeHintType.ALLOWED_EAN_EXTENSIONS] as IntArray?
        if (allowedExtensions != null) {
            var valid = false
            for (length in allowedExtensions) {
                if (extensionLength == length) {
                    valid = true
                    break
                }
            }
            if (!valid) {
                throw NotFoundException.getNotFoundInstance()
            }
        }

        if (format == BarcodeFormat.EAN_13 || format == BarcodeFormat.UPC_A) {
            val countryID = eanManSupport.lookupCountryIdentifier(resultString)
            if (countryID != null) {
                decodeResult.putMetadata(ResultMetadataType.POSSIBLE_COUNTRY, countryID)
            }
        }
        if (format == BarcodeFormat.EAN_8) {
            symbologyIdentifier = 4
        }

        decodeResult.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]E" + symbologyIdentifier)

        return decodeResult
    }

    /**
     * @param s string of digits to check
     * @return [checkStandardUPCEANChecksum]
     * @throws FormatException if the string does not contain only digits
     */
    open fun checkChecksum(s: String): Boolean {
        return checkStandardUPCEANChecksum(s)
    }

    open fun decodeEnd(row: BitArray, endStart: Int): IntArray {
        return findGuardPattern(row, endStart, false, START_END_PATTERN)
    }

    /**
     * Get the format of this decoder.
     *
     * @return The 1D format.
     */
    abstract fun getBarcodeFormat(): BarcodeFormat

    /**
     * Subclasses override this to decode the portion of a barcode between the start
     * and end guard patterns.
     *
     * @param row row of black/white values to search
     * @param startRange start/end offset of start guard pattern
     * @param resultString [StringBuilder] to append decoded chars to
     * @return horizontal offset of first pixel after the "middle" that was decoded
     * @throws NotFoundException if decoding could not complete successfully
     */
    internal abstract fun decodeMiddle(
        row: BitArray,
        startRange: IntArray,
        resultString: StringBuilder
    ): Int

    companion object {

        // These two values are critical for determining how permissive the decoding will be.
        // We've arrived at these values through a lot of trial and error. Setting them any higher
        // lets false positives creep in quickly.
        private const val MAX_AVG_VARIANCE = 0.48f
        private const val MAX_INDIVIDUAL_VARIANCE = 0.7f

        /**
         * Start/end guard pattern.
         */
        val START_END_PATTERN = intArrayOf(1, 1, 1)

        /**
         * Pattern marking the middle of a UPC/EAN pattern, separating the two halves.
         */
        val MIDDLE_PATTERN = intArrayOf(1, 1, 1, 1, 1)

        /**
         * end guard pattern.
         */
        val END_PATTERN = intArrayOf(1, 1, 1, 1, 1, 1)

        /**
         * "Odd", or "L" patterns used to encode UPC/EAN digits.
         */
        val L_PATTERNS = arrayOf(
            intArrayOf(3, 2, 1, 1), // 0
            intArrayOf(2, 2, 2, 1), // 1
            intArrayOf(2, 1, 2, 2), // 2
            intArrayOf(1, 4, 1, 1), // 3
            intArrayOf(1, 1, 3, 2), // 4
            intArrayOf(1, 2, 3, 1), // 5
            intArrayOf(1, 1, 1, 4), // 6
            intArrayOf(1, 3, 1, 2), // 7
            intArrayOf(1, 2, 1, 3), // 8
            intArrayOf(3, 1, 1, 2)  // 9
        )

        /**
         * As above but also including the "even", or "G" patterns used to encode UPC/EAN digits.
         */
        val L_AND_G_PATTERNS: Array<IntArray> = Array(20) { IntArray(0) }

        init {
            L_PATTERNS.copyInto(L_AND_G_PATTERNS, 0, 0, 10)
            for (i in 10 until 20) {
                val widths = L_PATTERNS[i - 10]
                val reversedWidths = IntArray(widths.size)
                for (j in widths.indices) {
                    reversedWidths[j] = widths[widths.size - j - 1]
                }
                L_AND_G_PATTERNS[i] = reversedWidths
            }
        }

        fun findStartGuardPattern(row: BitArray): IntArray {
            var foundStart = false
            var startRange: IntArray? = null
            var nextStart = 0
            val counters = IntArray(START_END_PATTERN.size)
            while (!foundStart) {
                counters.fill(0, 0, START_END_PATTERN.size)
                startRange = findGuardPattern(row, nextStart, false, START_END_PATTERN, counters)
                val start = startRange[0]
                nextStart = startRange[1]
                // Make sure there is a quiet zone at least as big as the start pattern before the barcode.
                // If this check would run off the left edge of the image, do not accept this barcode,
                // as it is very likely to be a false positive.
                val quietStart = start - (nextStart - start)
                if (quietStart >= 0) {
                    foundStart = row.isRange(quietStart, start, false)
                }
            }
            return startRange!!
        }

        /**
         * Computes the UPC/EAN checksum on a string of digits, and reports
         * whether the checksum is correct or not.
         *
         * @param s string of digits to check
         * @return true iff string of digits passes the UPC/EAN checksum algorithm
         * @throws FormatException if the string does not contain only digits
         */
        fun checkStandardUPCEANChecksum(s: CharSequence): Boolean {
            val length = s.length
            if (length == 0) {
                return false
            }
            val check = s[length - 1].digitToIntOrNull(10) ?: -1
            return getStandardUPCEANChecksum(s.subSequence(0, length - 1)) == check
        }

        fun getStandardUPCEANChecksum(s: CharSequence): Int {
            val length = s.length
            var sum = 0
            var i = length - 1
            while (i >= 0) {
                val digit = s[i].code - '0'.code
                if (digit < 0 || digit > 9) {
                    throw FormatException.getFormatInstance()
                }
                sum += digit
                i -= 2
            }
            sum *= 3
            i = length - 2
            while (i >= 0) {
                val digit = s[i].code - '0'.code
                if (digit < 0 || digit > 9) {
                    throw FormatException.getFormatInstance()
                }
                sum += digit
                i -= 2
            }
            return (1000 - sum) % 10
        }

        fun findGuardPattern(
            row: BitArray,
            rowOffset: Int,
            whiteFirst: Boolean,
            pattern: IntArray
        ): IntArray {
            return findGuardPattern(row, rowOffset, whiteFirst, pattern, IntArray(pattern.size))
        }

        /**
         * @param row row of black/white values to search
         * @param rowOffset position to start search
         * @param whiteFirst if true, indicates that the pattern specifies white/black/white/...
         * pixel counts, otherwise, it is interpreted as black/white/black/...
         * @param pattern pattern of counts of number of black and white pixels that are being
         * searched for as a pattern
         * @param counters array of counters, as long as pattern, to re-use
         * @return start/end horizontal offset of guard pattern, as an array of two ints
         * @throws NotFoundException if pattern is not found
         */
        private fun findGuardPattern(
            row: BitArray,
            rowOffset: Int,
            whiteFirst: Boolean,
            pattern: IntArray,
            counters: IntArray
        ): IntArray {
            val width = row.getSize()
            var rowOffset = if (whiteFirst) row.getNextUnset(rowOffset) else row.getNextSet(rowOffset)
            var counterPosition = 0
            var patternStart = rowOffset
            val patternLength = pattern.size
            var isWhite = whiteFirst
            for (x in rowOffset until width) {
                if (row.get(x) != isWhite) {
                    counters[counterPosition]++
                } else {
                    if (counterPosition == patternLength - 1) {
                        if (patternMatchVariance(counters, pattern, MAX_INDIVIDUAL_VARIANCE) < MAX_AVG_VARIANCE) {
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
         * Attempts to decode a single UPC/EAN-encoded digit.
         *
         * @param row row of black/white values to decode
         * @param counters the counts of runs of observed black/white/black/... values
         * @param rowOffset horizontal offset to start decoding from
         * @param patterns the set of patterns to use to decode -- sometimes different encodings
         * for the digits 0-9 are used, and this indicates the encodings for 0 to 9 that should
         * be used
         * @return horizontal offset of first pixel beyond the decoded digit
         * @throws NotFoundException if digit cannot be decoded
         */
        fun decodeDigit(row: BitArray, counters: IntArray, rowOffset: Int, patterns: Array<IntArray>): Int {
            recordPattern(row, rowOffset, counters)
            var bestVariance = MAX_AVG_VARIANCE // worst variance we'll accept
            var bestMatch = -1
            val max = patterns.size
            for (i in 0 until max) {
                val pattern = patterns[i]
                val variance = patternMatchVariance(counters, pattern, MAX_INDIVIDUAL_VARIANCE)
                if (variance < bestVariance) {
                    bestVariance = variance
                    bestMatch = i
                }
            }
            if (bestMatch >= 0) {
                return bestMatch
            } else {
                throw NotFoundException.getNotFoundInstance()
            }
        }
    }
}
