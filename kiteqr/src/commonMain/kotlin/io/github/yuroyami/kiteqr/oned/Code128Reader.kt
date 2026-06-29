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
// Ported to Kotlin for KiteQR from ZXing core/.../Code128Reader.java (Apache-2.0).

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
import kotlin.math.min

/**
 * <p>Decodes Code 128 barcodes.</p>
 *
 * @author Sean Owen
 */
class Code128Reader : OneDReader() {

    override fun decodeRow(rowNumber: Int, row: BitArray, hints: Map<DecodeHintType, *>?): Result {

        val convertFNC1 = hints != null && hints.containsKey(DecodeHintType.ASSUME_GS1)

        var symbologyModifier = 0
        var readerInit = false

        val startPatternInfo = findStartPattern(row)
        val startCode = startPatternInfo[2]

        val rawCodes = ArrayList<Byte>(20)
        rawCodes.add(startCode.toByte())

        var codeSet: Int
        when (startCode) {
            CODE_START_A -> codeSet = CODE_CODE_A
            CODE_START_B -> codeSet = CODE_CODE_B
            CODE_START_C -> codeSet = CODE_CODE_C
            else -> throw FormatException.getFormatInstance()
        }

        var done = false
        var isNextShifted = false

        val result = StringBuilder(20)

        var lastStart = startPatternInfo[0]
        var nextStart = startPatternInfo[1]
        val counters = IntArray(6)

        var lastCode = 0
        var code = 0
        var checksumTotal = startCode
        var multiplier = 0
        var lastCharacterWasPrintable = true
        var upperMode = false
        var shiftUpperMode = false

        while (!done) {

            val unshift = isNextShifted
            isNextShifted = false

            // Save off last code
            lastCode = code

            // Decode another code from image
            code = decodeCode(row, counters, nextStart)

            rawCodes.add(code.toByte())

            // Remember whether the last code was printable or not (excluding CODE_STOP)
            if (code != CODE_STOP) {
                lastCharacterWasPrintable = true
            }

            // Add to checksum computation (if not CODE_STOP of course)
            if (code != CODE_STOP) {
                multiplier++
                checksumTotal += multiplier * code
            }

            // Advance to where the next code will to start
            lastStart = nextStart
            for (counter in counters) {
                nextStart += counter
            }

            // Take care of illegal start codes
            when (code) {
                CODE_START_A, CODE_START_B, CODE_START_C ->
                    throw FormatException.getFormatInstance()
            }

            when (codeSet) {

                CODE_CODE_A -> {
                    if (code < 64) {
                        if (shiftUpperMode == upperMode) {
                            result.append((' '.code + code).toChar())
                        } else {
                            result.append((' '.code + code + 128).toChar())
                        }
                        shiftUpperMode = false
                    } else if (code < 96) {
                        if (shiftUpperMode == upperMode) {
                            result.append((code - 64).toChar())
                        } else {
                            result.append((code + 64).toChar())
                        }
                        shiftUpperMode = false
                    } else {
                        // Don't let CODE_STOP, which always appears, affect whether whether we think the last
                        // code was printable or not.
                        if (code != CODE_STOP) {
                            lastCharacterWasPrintable = false
                        }
                        when (code) {
                            CODE_FNC_1 -> {
                                if (result.length == 0) { // FNC1 at first or second character determines the symbology
                                    symbologyModifier = 1
                                } else if (result.length == 1) {
                                    symbologyModifier = 2
                                }
                                if (convertFNC1) {
                                    if (result.length == 0) {
                                        // GS1 specification 5.4.3.7. and 5.4.6.4. If the first char after the start code
                                        // is FNC1 then this is GS1-128. We add the symbology identifier.
                                        result.append("]C1")
                                    } else {
                                        // GS1 specification 5.4.7.5. Every subsequent FNC1 is returned as ASCII 29 (GS)
                                        result.append(29.toChar())
                                    }
                                }
                            }
                            CODE_FNC_2 ->
                                symbologyModifier = 4
                            CODE_FNC_3 ->
                                readerInit = true
                            CODE_FNC_4_A ->
                                if (!upperMode && shiftUpperMode) {
                                    upperMode = true
                                    shiftUpperMode = false
                                } else if (upperMode && shiftUpperMode) {
                                    upperMode = false
                                    shiftUpperMode = false
                                } else {
                                    shiftUpperMode = true
                                }
                            CODE_SHIFT -> {
                                isNextShifted = true
                                codeSet = CODE_CODE_B
                            }
                            CODE_CODE_B ->
                                codeSet = CODE_CODE_B
                            CODE_CODE_C ->
                                codeSet = CODE_CODE_C
                            CODE_STOP ->
                                done = true
                        }
                    }
                }
                CODE_CODE_B -> {
                    if (code < 96) {
                        if (shiftUpperMode == upperMode) {
                            result.append((' '.code + code).toChar())
                        } else {
                            result.append((' '.code + code + 128).toChar())
                        }
                        shiftUpperMode = false
                    } else {
                        if (code != CODE_STOP) {
                            lastCharacterWasPrintable = false
                        }
                        when (code) {
                            CODE_FNC_1 -> {
                                if (result.length == 0) { // FNC1 at first or second character determines the symbology
                                    symbologyModifier = 1
                                } else if (result.length == 1) {
                                    symbologyModifier = 2
                                }
                                if (convertFNC1) {
                                    if (result.length == 0) {
                                        // GS1 specification 5.4.3.7. and 5.4.6.4. If the first char after the start code
                                        // is FNC1 then this is GS1-128. We add the symbology identifier.
                                        result.append("]C1")
                                    } else {
                                        // GS1 specification 5.4.7.5. Every subsequent FNC1 is returned as ASCII 29 (GS)
                                        result.append(29.toChar())
                                    }
                                }
                            }
                            CODE_FNC_2 ->
                                symbologyModifier = 4
                            CODE_FNC_3 ->
                                readerInit = true
                            CODE_FNC_4_B ->
                                if (!upperMode && shiftUpperMode) {
                                    upperMode = true
                                    shiftUpperMode = false
                                } else if (upperMode && shiftUpperMode) {
                                    upperMode = false
                                    shiftUpperMode = false
                                } else {
                                    shiftUpperMode = true
                                }
                            CODE_SHIFT -> {
                                isNextShifted = true
                                codeSet = CODE_CODE_A
                            }
                            CODE_CODE_A ->
                                codeSet = CODE_CODE_A
                            CODE_CODE_C ->
                                codeSet = CODE_CODE_C
                            CODE_STOP ->
                                done = true
                        }
                    }
                }
                CODE_CODE_C -> {
                    if (code < 100) {
                        if (code < 10) {
                            result.append('0')
                        }
                        result.append(code)
                    } else {
                        if (code != CODE_STOP) {
                            lastCharacterWasPrintable = false
                        }
                        when (code) {
                            CODE_FNC_1 -> {
                                if (result.length == 0) { // FNC1 at first or second character determines the symbology
                                    symbologyModifier = 1
                                } else if (result.length == 1) {
                                    symbologyModifier = 2
                                }
                                if (convertFNC1) {
                                    if (result.length == 0) {
                                        // GS1 specification 5.4.3.7. and 5.4.6.4. If the first char after the start code
                                        // is FNC1 then this is GS1-128. We add the symbology identifier.
                                        result.append("]C1")
                                    } else {
                                        // GS1 specification 5.4.7.5. Every subsequent FNC1 is returned as ASCII 29 (GS)
                                        result.append(29.toChar())
                                    }
                                }
                            }
                            CODE_CODE_A ->
                                codeSet = CODE_CODE_A
                            CODE_CODE_B ->
                                codeSet = CODE_CODE_B
                            CODE_STOP ->
                                done = true
                        }
                    }
                }
            }

            // Unshift back to another code set if we were shifted
            if (unshift) {
                codeSet = if (codeSet == CODE_CODE_A) CODE_CODE_B else CODE_CODE_A
            }
        }

        val lastPatternSize = nextStart - lastStart

        // Check for ample whitespace following pattern, but, to do this we first need to remember that
        // we fudged decoding CODE_STOP since it actually has 7 bars, not 6. There is a black bar left
        // to read off. Would be slightly better to properly read. Here we just skip it:
        nextStart = row.getNextUnset(nextStart)
        if (!row.isRange(
                nextStart,
                min(row.getSize(), nextStart + (nextStart - lastStart) / 2),
                false
            )
        ) {
            throw NotFoundException.getNotFoundInstance()
        }

        // Pull out from sum the value of the penultimate check code
        checksumTotal -= multiplier * lastCode
        // lastCode is the checksum then:
        if (checksumTotal % 103 != lastCode) {
            throw ChecksumException.getChecksumInstance()
        }

        // Need to pull out the check digits from string
        val resultLength = result.length
        if (resultLength == 0) {
            // false positive
            throw NotFoundException.getNotFoundInstance()
        }

        // Only bother if the result had at least one character, and if the checksum digit happened to
        // be a printable character. If it was just interpreted as a control code, nothing to remove.
        if (resultLength > 0 && lastCharacterWasPrintable) {
            if (codeSet == CODE_CODE_C) {
                result.deleteRange(resultLength - 2, resultLength)
            } else {
                result.deleteRange(resultLength - 1, resultLength)
            }
        }

        val left = (startPatternInfo[1] + startPatternInfo[0]) / 2.0f
        val right = lastStart + lastPatternSize / 2.0f

        val rawCodesSize = rawCodes.size
        val rawBytes = ByteArray(rawCodesSize)
        for (i in 0 until rawCodesSize) {
            rawBytes[i] = rawCodes[i]
        }

        val resultObject = Result(
            result.toString(),
            rawBytes,
            arrayOf(
                ResultPoint(left, rowNumber.toFloat()),
                ResultPoint(right, rowNumber.toFloat())
            ),
            BarcodeFormat.CODE_128
        )

        resultObject.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]C" + symbologyModifier)
        resultObject.putMetadata(ResultMetadataType.READER_INIT, readerInit)

        return resultObject
    }

    companion object {

        val CODE_PATTERNS = arrayOf(
            intArrayOf(2, 1, 2, 2, 2, 2), // 0
            intArrayOf(2, 2, 2, 1, 2, 2),
            intArrayOf(2, 2, 2, 2, 2, 1),
            intArrayOf(1, 2, 1, 2, 2, 3),
            intArrayOf(1, 2, 1, 3, 2, 2),
            intArrayOf(1, 3, 1, 2, 2, 2), // 5
            intArrayOf(1, 2, 2, 2, 1, 3),
            intArrayOf(1, 2, 2, 3, 1, 2),
            intArrayOf(1, 3, 2, 2, 1, 2),
            intArrayOf(2, 2, 1, 2, 1, 3),
            intArrayOf(2, 2, 1, 3, 1, 2), // 10
            intArrayOf(2, 3, 1, 2, 1, 2),
            intArrayOf(1, 1, 2, 2, 3, 2),
            intArrayOf(1, 2, 2, 1, 3, 2),
            intArrayOf(1, 2, 2, 2, 3, 1),
            intArrayOf(1, 1, 3, 2, 2, 2), // 15
            intArrayOf(1, 2, 3, 1, 2, 2),
            intArrayOf(1, 2, 3, 2, 2, 1),
            intArrayOf(2, 2, 3, 2, 1, 1),
            intArrayOf(2, 2, 1, 1, 3, 2),
            intArrayOf(2, 2, 1, 2, 3, 1), // 20
            intArrayOf(2, 1, 3, 2, 1, 2),
            intArrayOf(2, 2, 3, 1, 1, 2),
            intArrayOf(3, 1, 2, 1, 3, 1),
            intArrayOf(3, 1, 1, 2, 2, 2),
            intArrayOf(3, 2, 1, 1, 2, 2), // 25
            intArrayOf(3, 2, 1, 2, 2, 1),
            intArrayOf(3, 1, 2, 2, 1, 2),
            intArrayOf(3, 2, 2, 1, 1, 2),
            intArrayOf(3, 2, 2, 2, 1, 1),
            intArrayOf(2, 1, 2, 1, 2, 3), // 30
            intArrayOf(2, 1, 2, 3, 2, 1),
            intArrayOf(2, 3, 2, 1, 2, 1),
            intArrayOf(1, 1, 1, 3, 2, 3),
            intArrayOf(1, 3, 1, 1, 2, 3),
            intArrayOf(1, 3, 1, 3, 2, 1), // 35
            intArrayOf(1, 1, 2, 3, 1, 3),
            intArrayOf(1, 3, 2, 1, 1, 3),
            intArrayOf(1, 3, 2, 3, 1, 1),
            intArrayOf(2, 1, 1, 3, 1, 3),
            intArrayOf(2, 3, 1, 1, 1, 3), // 40
            intArrayOf(2, 3, 1, 3, 1, 1),
            intArrayOf(1, 1, 2, 1, 3, 3),
            intArrayOf(1, 1, 2, 3, 3, 1),
            intArrayOf(1, 3, 2, 1, 3, 1),
            intArrayOf(1, 1, 3, 1, 2, 3), // 45
            intArrayOf(1, 1, 3, 3, 2, 1),
            intArrayOf(1, 3, 3, 1, 2, 1),
            intArrayOf(3, 1, 3, 1, 2, 1),
            intArrayOf(2, 1, 1, 3, 3, 1),
            intArrayOf(2, 3, 1, 1, 3, 1), // 50
            intArrayOf(2, 1, 3, 1, 1, 3),
            intArrayOf(2, 1, 3, 3, 1, 1),
            intArrayOf(2, 1, 3, 1, 3, 1),
            intArrayOf(3, 1, 1, 1, 2, 3),
            intArrayOf(3, 1, 1, 3, 2, 1), // 55
            intArrayOf(3, 3, 1, 1, 2, 1),
            intArrayOf(3, 1, 2, 1, 1, 3),
            intArrayOf(3, 1, 2, 3, 1, 1),
            intArrayOf(3, 3, 2, 1, 1, 1),
            intArrayOf(3, 1, 4, 1, 1, 1), // 60
            intArrayOf(2, 2, 1, 4, 1, 1),
            intArrayOf(4, 3, 1, 1, 1, 1),
            intArrayOf(1, 1, 1, 2, 2, 4),
            intArrayOf(1, 1, 1, 4, 2, 2),
            intArrayOf(1, 2, 1, 1, 2, 4), // 65
            intArrayOf(1, 2, 1, 4, 2, 1),
            intArrayOf(1, 4, 1, 1, 2, 2),
            intArrayOf(1, 4, 1, 2, 2, 1),
            intArrayOf(1, 1, 2, 2, 1, 4),
            intArrayOf(1, 1, 2, 4, 1, 2), // 70
            intArrayOf(1, 2, 2, 1, 1, 4),
            intArrayOf(1, 2, 2, 4, 1, 1),
            intArrayOf(1, 4, 2, 1, 1, 2),
            intArrayOf(1, 4, 2, 2, 1, 1),
            intArrayOf(2, 4, 1, 2, 1, 1), // 75
            intArrayOf(2, 2, 1, 1, 1, 4),
            intArrayOf(4, 1, 3, 1, 1, 1),
            intArrayOf(2, 4, 1, 1, 1, 2),
            intArrayOf(1, 3, 4, 1, 1, 1),
            intArrayOf(1, 1, 1, 2, 4, 2), // 80
            intArrayOf(1, 2, 1, 1, 4, 2),
            intArrayOf(1, 2, 1, 2, 4, 1),
            intArrayOf(1, 1, 4, 2, 1, 2),
            intArrayOf(1, 2, 4, 1, 1, 2),
            intArrayOf(1, 2, 4, 2, 1, 1), // 85
            intArrayOf(4, 1, 1, 2, 1, 2),
            intArrayOf(4, 2, 1, 1, 1, 2),
            intArrayOf(4, 2, 1, 2, 1, 1),
            intArrayOf(2, 1, 2, 1, 4, 1),
            intArrayOf(2, 1, 4, 1, 2, 1), // 90
            intArrayOf(4, 1, 2, 1, 2, 1),
            intArrayOf(1, 1, 1, 1, 4, 3),
            intArrayOf(1, 1, 1, 3, 4, 1),
            intArrayOf(1, 3, 1, 1, 4, 1),
            intArrayOf(1, 1, 4, 1, 1, 3), // 95
            intArrayOf(1, 1, 4, 3, 1, 1),
            intArrayOf(4, 1, 1, 1, 1, 3),
            intArrayOf(4, 1, 1, 3, 1, 1),
            intArrayOf(1, 1, 3, 1, 4, 1),
            intArrayOf(1, 1, 4, 1, 3, 1), // 100
            intArrayOf(3, 1, 1, 1, 4, 1),
            intArrayOf(4, 1, 1, 1, 3, 1),
            intArrayOf(2, 1, 1, 4, 1, 2),
            intArrayOf(2, 1, 1, 2, 1, 4),
            intArrayOf(2, 1, 1, 2, 3, 2), // 105
            intArrayOf(2, 3, 3, 1, 1, 1, 2)
        )

        private const val MAX_AVG_VARIANCE = 0.25f
        private const val MAX_INDIVIDUAL_VARIANCE = 0.7f

        private const val CODE_SHIFT = 98

        private const val CODE_CODE_C = 99
        private const val CODE_CODE_B = 100
        private const val CODE_CODE_A = 101

        private const val CODE_FNC_1 = 102
        private const val CODE_FNC_2 = 97
        private const val CODE_FNC_3 = 96
        private const val CODE_FNC_4_A = 101
        private const val CODE_FNC_4_B = 100

        private const val CODE_START_A = 103
        private const val CODE_START_B = 104
        private const val CODE_START_C = 105
        private const val CODE_STOP = 106

        private fun findStartPattern(row: BitArray): IntArray {
            val width = row.getSize()
            val rowOffset = row.getNextSet(0)

            var counterPosition = 0
            val counters = IntArray(6)
            var patternStart = rowOffset
            var isWhite = false
            val patternLength = counters.size

            for (i in rowOffset until width) {
                if (row.get(i) != isWhite) {
                    counters[counterPosition]++
                } else {
                    if (counterPosition == patternLength - 1) {
                        var bestVariance = MAX_AVG_VARIANCE
                        var bestMatch = -1
                        for (startCode in CODE_START_A..CODE_START_C) {
                            val variance = patternMatchVariance(
                                counters, CODE_PATTERNS[startCode],
                                MAX_INDIVIDUAL_VARIANCE
                            )
                            if (variance < bestVariance) {
                                bestVariance = variance
                                bestMatch = startCode
                            }
                        }
                        // Look for whitespace before start pattern, >= 50% of width of start pattern
                        if (bestMatch >= 0 &&
                            row.isRange(max(0, patternStart - (i - patternStart) / 2), patternStart, false)
                        ) {
                            return intArrayOf(patternStart, i, bestMatch)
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

        private fun decodeCode(row: BitArray, counters: IntArray, rowOffset: Int): Int {
            recordPattern(row, rowOffset, counters)
            var bestVariance = MAX_AVG_VARIANCE // worst variance we'll accept
            var bestMatch = -1
            for (d in CODE_PATTERNS.indices) {
                val pattern = CODE_PATTERNS[d]
                val variance = patternMatchVariance(counters, pattern, MAX_INDIVIDUAL_VARIANCE)
                if (variance < bestVariance) {
                    bestVariance = variance
                    bestMatch = d
                }
            }
            // TODO We're overlooking the fact that the STOP pattern has 7 values, not 6.
            if (bestMatch >= 0) {
                return bestMatch
            } else {
                throw NotFoundException.getNotFoundInstance()
            }
        }
    }
}
