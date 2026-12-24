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
// Ported to Kotlin for KiteQR from ZXing core/oned/rss/RSS14Reader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.ResultPointCallback
import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.common.detector.MathUtils

/**
 * Decodes RSS-14, including truncated and stacked variants. See ISO/IEC 24724:2006.
 */
class RSS14Reader : AbstractRSSReader() {

    private val possibleLeftPairs: MutableList<Pair> = ArrayList()
    private val possibleRightPairs: MutableList<Pair> = ArrayList()

    @Throws(NotFoundException::class)
    override fun decodeRow(rowNumber: Int,
                           row: BitArray,
                           hints: Map<DecodeHintType, *>?): Result {
        val leftPair = decodePair(row, false, rowNumber, hints)
        addOrTally(possibleLeftPairs, leftPair)
        row.reverse()
        val rightPair = decodePair(row, true, rowNumber, hints)
        addOrTally(possibleRightPairs, rightPair)
        row.reverse()
        for (left in possibleLeftPairs) {
            if (left.getCount() > 1) {
                for (right in possibleRightPairs) {
                    if (right.getCount() > 1 && checkChecksum(left, right)) {
                        return constructResult(left, right)
                    }
                }
            }
        }
        throw NotFoundException.getNotFoundInstance()
    }

    override fun reset() {
        possibleLeftPairs.clear()
        possibleRightPairs.clear()
    }

    private fun decodePair(row: BitArray, right: Boolean, rowNumber: Int, hints: Map<DecodeHintType, *>?): Pair? {
        // A data character can hold elements that look like a finder pattern. When the characters around a candidate
        // cannot be decoded, go on two elements further.
        var offset = 0
        while (true) {
            val startEnd = try {
                findFinderPattern(row, right, offset)
            } catch (ignored: NotFoundException) {
                return null
            }
            decodePair(row, right, rowNumber, startEnd, hints)?.let { return it }
            offset = if (row.get(startEnd[0])) {
                row.getNextSet(row.getNextUnset(startEnd[0]))
            } else {
                row.getNextUnset(row.getNextSet(startEnd[0]))
            }
        }
    }

    private fun decodePair(
        row: BitArray, right: Boolean, rowNumber: Int, finderStartEnd: IntArray, hints: Map<DecodeHintType, *>?
    ): Pair? {
        try {
            var startEnd = finderStartEnd
            val pattern = parseFoundFinderPattern(row, rowNumber, right, startEnd)

            val resultPointCallback = if (hints == null) null else
                hints[DecodeHintType.NEED_RESULT_POINT_CALLBACK] as ResultPointCallback?

            if (resultPointCallback != null) {
                startEnd = pattern.getStartEnd()
                var center = (startEnd[0] + startEnd[1] - 1) / 2.0f
                if (right) {
                    // row is actually reversed
                    center = row.getSize() - 1 - center
                }
                resultPointCallback.foundPossibleResultPoint(ResultPoint(center, rowNumber.toFloat()))
            }

            val outside = decodeDataCharacter(row, pattern, true)
            val inside = decodeDataCharacter(row, pattern, false)
            return Pair(1597 * outside.getValue() + inside.getValue(),
                outside.getChecksumPortion() + 4 * inside.getChecksumPortion(),
                pattern)
        } catch (ignored: NotFoundException) {
            return null
        }
    }

    @Throws(NotFoundException::class)
    private fun decodeDataCharacter(row: BitArray, pattern: FinderPattern, outsideChar: Boolean): DataCharacter {

        val counters = getDataCharacterCounters()
        counters.fill(0)

        if (outsideChar) {
            recordPatternInReverse(row, pattern.getStartEnd()[0], counters)
        } else {
            recordPattern(row, pattern.getStartEnd()[1], counters)
            // reverse it
            var i = 0
            var j = counters.size - 1
            while (i < j) {
                val temp = counters[i]
                counters[i] = counters[j]
                counters[j] = temp
                i++
                j--
            }
        }

        val numModules = if (outsideChar) 16 else 15
        val elementWidth = MathUtils.sum(counters) / numModules.toFloat()

        val oddCounts = this.getOddCounts()
        val evenCounts = this.getEvenCounts()
        val oddRoundingErrors = this.getOddRoundingErrors()
        val evenRoundingErrors = this.getEvenRoundingErrors()

        for (i in counters.indices) {
            val value = counters[i] / elementWidth
            var count = (value + 0.5f).toInt() // Round
            if (count < 1) {
                count = 1
            } else if (count > 8) {
                count = 8
            }
            val offset = i / 2
            if ((i and 0x01) == 0) {
                oddCounts[offset] = count
                oddRoundingErrors[offset] = value - count
            } else {
                evenCounts[offset] = count
                evenRoundingErrors[offset] = value - count
            }
        }

        adjustOddEvenCounts(outsideChar, numModules)

        var oddSum = 0
        var oddChecksumPortion = 0
        for (i in oddCounts.indices.reversed()) {
            oddChecksumPortion *= 9
            oddChecksumPortion += oddCounts[i]
            oddSum += oddCounts[i]
        }
        var evenChecksumPortion = 0
        var evenSum = 0
        for (i in evenCounts.indices.reversed()) {
            evenChecksumPortion *= 9
            evenChecksumPortion += evenCounts[i]
            evenSum += evenCounts[i]
        }
        val checksumPortion = oddChecksumPortion + 3 * evenChecksumPortion

        if (outsideChar) {
            if ((oddSum and 0x01) != 0 || oddSum > 12 || oddSum < 4) {
                throw NotFoundException.getNotFoundInstance()
            }
            val group = (12 - oddSum) / 2
            val oddWidest = OUTSIDE_ODD_WIDEST[group]
            val evenWidest = 9 - oddWidest
            val vOdd = RSSUtils.getRSSvalue(oddCounts, oddWidest, false)
            val vEven = RSSUtils.getRSSvalue(evenCounts, evenWidest, true)
            val tEven = OUTSIDE_EVEN_TOTAL_SUBSET[group]
            val gSum = OUTSIDE_GSUM[group]
            return DataCharacter(vOdd * tEven + vEven + gSum, checksumPortion)
        } else {
            if ((evenSum and 0x01) != 0 || evenSum > 10 || evenSum < 4) {
                throw NotFoundException.getNotFoundInstance()
            }
            val group = (10 - evenSum) / 2
            val oddWidest = INSIDE_ODD_WIDEST[group]
            val evenWidest = 9 - oddWidest
            val vOdd = RSSUtils.getRSSvalue(oddCounts, oddWidest, true)
            val vEven = RSSUtils.getRSSvalue(evenCounts, evenWidest, false)
            val tOdd = INSIDE_ODD_TOTAL_SUBSET[group]
            val gSum = INSIDE_GSUM[group]
            return DataCharacter(vEven * tOdd + vOdd + gSum, checksumPortion)
        }

    }

    @Throws(NotFoundException::class)
    private fun findFinderPattern(row: BitArray, rightFinderPattern: Boolean, startOffset: Int): IntArray {

        val counters = getDecodeFinderCounters()
        counters[0] = 0
        counters[1] = 0
        counters[2] = 0
        counters[3] = 0

        val width = row.getSize()
        var isWhite = false
        var rowOffset = startOffset
        while (rowOffset < width) {
            isWhite = !row.get(rowOffset)
            if (rightFinderPattern == isWhite) {
                // Will encounter white first when searching for right finder pattern
                break
            }
            rowOffset++
        }

        var counterPosition = 0
        var patternStart = rowOffset
        for (x in rowOffset until width) {
            if (row.get(x) != isWhite) {
                counters[counterPosition]++
            } else {
                if (counterPosition == 3) {
                    if (isFinderPattern(counters)) {
                        return intArrayOf(patternStart, x)
                    }
                    patternStart += counters[0] + counters[1]
                    counters[0] = counters[2]
                    counters[1] = counters[3]
                    counters[2] = 0
                    counters[3] = 0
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

    @Throws(NotFoundException::class)
    private fun parseFoundFinderPattern(row: BitArray, rowNumber: Int, right: Boolean, startEnd: IntArray): FinderPattern {
        // Actually we found elements 2-5
        val firstIsBlack = row.get(startEnd[0])
        var firstElementStart = startEnd[0] - 1
        // Locate element 1
        while (firstElementStart >= 0 && firstIsBlack != row.get(firstElementStart)) {
            firstElementStart--
        }
        firstElementStart++
        val firstCounter = startEnd[0] - firstElementStart
        // Make 'counters' hold 1-4
        val counters = getDecodeFinderCounters()
        counters.copyInto(counters, 1, 0, counters.size - 1)
        counters[0] = firstCounter
        val value = parseFinderValue(counters, FINDER_PATTERNS)
        var start = firstElementStart
        var end = startEnd[1]
        if (right) {
            // row is actually reversed
            start = row.getSize() - 1 - start
            end = row.getSize() - 1 - end
        }
        return FinderPattern(value, intArrayOf(firstElementStart, startEnd[1]), start, end, rowNumber)
    }

    @Throws(NotFoundException::class)
    private fun adjustOddEvenCounts(outsideChar: Boolean, numModules: Int) {

        val oddSum = MathUtils.sum(getOddCounts())
        val evenSum = MathUtils.sum(getEvenCounts())

        var incrementOdd = false
        var decrementOdd = false
        var incrementEven = false
        var decrementEven = false

        if (outsideChar) {
            if (oddSum > 12) {
                decrementOdd = true
            } else if (oddSum < 4) {
                incrementOdd = true
            }
            if (evenSum > 12) {
                decrementEven = true
            } else if (evenSum < 4) {
                incrementEven = true
            }
        } else {
            if (oddSum > 11) {
                decrementOdd = true
            } else if (oddSum < 5) {
                incrementOdd = true
            }
            if (evenSum > 10) {
                decrementEven = true
            } else if (evenSum < 4) {
                incrementEven = true
            }
        }

        val mismatch = oddSum + evenSum - numModules
        val oddParityBad = (oddSum and 0x01) == (if (outsideChar) 1 else 0)
        val evenParityBad = (evenSum and 0x01) == 1
        /*if (mismatch == 2) {
          if (!(oddParityBad && evenParityBad)) {
            throw ReaderException.getInstance();
          }
          decrementOdd = true;
          decrementEven = true;
        } else if (mismatch == -2) {
          if (!(oddParityBad && evenParityBad)) {
            throw ReaderException.getInstance();
          }
          incrementOdd = true;
          incrementEven = true;
        } else */
        when (mismatch) {
            1 -> {
                if (oddParityBad) {
                    if (evenParityBad) {
                        throw NotFoundException.getNotFoundInstance()
                    }
                    decrementOdd = true
                } else {
                    if (!evenParityBad) {
                        throw NotFoundException.getNotFoundInstance()
                    }
                    decrementEven = true
                }
            }
            -1 -> {
                if (oddParityBad) {
                    if (evenParityBad) {
                        throw NotFoundException.getNotFoundInstance()
                    }
                    incrementOdd = true
                } else {
                    if (!evenParityBad) {
                        throw NotFoundException.getNotFoundInstance()
                    }
                    incrementEven = true
                }
            }
            0 -> {
                if (oddParityBad) {
                    if (!evenParityBad) {
                        throw NotFoundException.getNotFoundInstance()
                    }
                    // Both bad
                    if (oddSum < evenSum) {
                        incrementOdd = true
                        decrementEven = true
                    } else {
                        decrementOdd = true
                        incrementEven = true
                    }
                } else {
                    if (evenParityBad) {
                        throw NotFoundException.getNotFoundInstance()
                    }
                    // Nothing to do!
                }
            }
            else -> throw NotFoundException.getNotFoundInstance()
        }

        if (incrementOdd) {
            if (decrementOdd) {
                throw NotFoundException.getNotFoundInstance()
            }
            increment(getOddCounts(), getOddRoundingErrors())
        }
        if (decrementOdd) {
            decrement(getOddCounts(), getOddRoundingErrors())
        }
        if (incrementEven) {
            if (decrementEven) {
                throw NotFoundException.getNotFoundInstance()
            }
            increment(getEvenCounts(), getEvenRoundingErrors())
        }
        if (decrementEven) {
            decrement(getEvenCounts(), getEvenRoundingErrors())
        }

    }

    companion object {

        private val OUTSIDE_EVEN_TOTAL_SUBSET = intArrayOf(1, 10, 34, 70, 126)
        private val INSIDE_ODD_TOTAL_SUBSET = intArrayOf(4, 20, 48, 81)
        private val OUTSIDE_GSUM = intArrayOf(0, 161, 961, 2015, 2715)
        private val INSIDE_GSUM = intArrayOf(0, 336, 1036, 1516)
        private val OUTSIDE_ODD_WIDEST = intArrayOf(8, 6, 4, 3, 1)
        private val INSIDE_ODD_WIDEST = intArrayOf(2, 4, 6, 8)

        private val FINDER_PATTERNS = arrayOf(
            intArrayOf(3, 8, 2, 1),
            intArrayOf(3, 5, 5, 1),
            intArrayOf(3, 3, 7, 1),
            intArrayOf(3, 1, 9, 1),
            intArrayOf(2, 7, 4, 1),
            intArrayOf(2, 5, 6, 1),
            intArrayOf(2, 3, 8, 1),
            intArrayOf(1, 5, 7, 1),
            intArrayOf(1, 3, 9, 1)
        )

        private fun addOrTally(possiblePairs: MutableCollection<Pair>, pair: Pair?) {
            if (pair == null) {
                return
            }
            var found = false
            for (other in possiblePairs) {
                if (other.getValue() == pair.getValue()) {
                    other.incrementCount()
                    found = true
                    break
                }
            }
            if (!found) {
                possiblePairs.add(pair)
            }
        }

        private fun constructResult(leftPair: Pair, rightPair: Pair): Result {
            // A symbol with a composite component has the linkage flag, which adds 10^13 to the value
            val symbolValue = (4537077L * leftPair.getValue() + rightPair.getValue()) % 10_000_000_000_000L
            val text = symbolValue.toString()

            val buffer = StringBuilder(14)
            var i = 13 - text.length
            while (i > 0) {
                buffer.append('0')
                i--
            }
            buffer.append(text)

            var checkDigit = 0
            for (k in 0 until 13) {
                val digit = buffer[k].code - '0'.code
                checkDigit += if ((k and 0x01) == 0) 3 * digit else digit
            }
            checkDigit = 10 - (checkDigit % 10)
            if (checkDigit == 10) {
                checkDigit = 0
            }
            buffer.append(checkDigit)

            val leftPoints = leftPair.getFinderPattern().getResultPoints()
            val rightPoints = rightPair.getFinderPattern().getResultPoints()
            val result = Result(
                buffer.toString(),
                null,
                arrayOf(leftPoints[0], leftPoints[1], rightPoints[0], rightPoints[1]),
                BarcodeFormat.RSS_14)
            result.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]e0")
            return result
        }

        private fun checkChecksum(leftPair: Pair, rightPair: Pair): Boolean {
            val checkValue = (leftPair.getChecksumPortion() + 16 * rightPair.getChecksumPortion()) % 79
            var targetCheckValue =
                9 * leftPair.getFinderPattern().getValue() + rightPair.getFinderPattern().getValue()
            if (targetCheckValue > 72) {
                targetCheckValue--
            }
            if (targetCheckValue > 8) {
                targetCheckValue--
            }
            return checkValue == targetCheckValue
        }
    }

}
