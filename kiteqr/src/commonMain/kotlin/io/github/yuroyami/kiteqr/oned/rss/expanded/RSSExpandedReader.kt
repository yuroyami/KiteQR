/*
 * Copyright (C) 2010 ZXing authors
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

/*
 * These authors would like to acknowledge the Spanish Ministry of Industry,
 * Tourism and Trade, for the support in the project TSI020301-2008-2
 * "PIRAmIDE: Personalizable Interactions with Resources on AmI-enabled
 * Mobile Dynamic Environments", led by Treelogic
 * ( http://www.treelogic.com/ ):
 *
 *   http://www.piramidepse.com/
 */
// Ported to Kotlin for KiteQR from ZXing core/oned/rss/expanded/RSSExpandedReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.common.detector.MathUtils
import io.github.yuroyami.kiteqr.oned.rss.AbstractRSSReader
import io.github.yuroyami.kiteqr.oned.rss.DataCharacter
import io.github.yuroyami.kiteqr.oned.rss.FinderPattern
import io.github.yuroyami.kiteqr.oned.rss.RSSUtils
import io.github.yuroyami.kiteqr.oned.rss.expanded.decoders.AbstractExpandedDecoder
import kotlin.math.abs

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 * @author Eduardo Castillejo, University of Deusto (eduardo.castillejo@deusto.es)
 */
class RSSExpandedReader : AbstractRSSReader() {

    private val pairs: MutableList<ExpandedPair> = ArrayList(MAX_PAIRS)
    private val rows: MutableList<ExpandedRow> = ArrayList()
    private val startEnd = IntArray(2)
    private var startFromEven = false

    override fun decodeRow(rowNumber: Int,
                           row: BitArray,
                           hints: Map<DecodeHintType, *>?): Result {
        // Rows can start with even pattern if previous rows had an odd number of patterns, so we try twice.
        this.startFromEven = false
        try {
            return constructResult(decodeRow2pairs(rowNumber, row))
        } catch (e: NotFoundException) {
            // OK
        }

        this.startFromEven = true
        return constructResult(decodeRow2pairs(rowNumber, row))
    }

    override fun reset() {
        this.pairs.clear()
        this.rows.clear()
    }

    // Not private for testing
    fun decodeRow2pairs(rowNumber: Int, row: BitArray): List<ExpandedPair> {
        this.pairs.clear()
        var done = false
        while (!done) {
            try {
                this.pairs.add(retrieveNextPair(row, this.pairs, rowNumber))
            } catch (nfe: NotFoundException) {
                if (this.pairs.isEmpty()) {
                    throw nfe
                }
                // exit this loop when retrieveNextPair() fails and throws
                done = true
            }
        }

        if (checkChecksum() && isValidSequence(this.pairs, true)) {
            return this.pairs
        }

        val tryStackedDecode = !this.rows.isEmpty()
        storeRow(rowNumber) // TODO: deal with reversed rows
        if (tryStackedDecode) {
            // When the image is 180-rotated, then rows are sorted in wrong direction.
            // Try twice with both the directions.
            var ps = checkRows(false)
            if (ps != null) {
                return ps
            }
            ps = checkRows(true)
            if (ps != null) {
                return ps
            }
        }

        throw NotFoundException.getNotFoundInstance()
    }

    private fun checkRows(reverse: Boolean): List<ExpandedPair>? {
        // Limit number of rows we are checking
        // We use recursive algorithm with pure complexity and don't want it to take forever
        // Stacked barcode can have up to 11 rows, so 25 seems reasonable enough
        if (this.rows.size > 25) {
            this.rows.clear()  // We will never have a chance to get result, so clear it
            return null
        }

        this.pairs.clear()
        if (reverse) {
            this.rows.reverse()
        }

        var ps: List<ExpandedPair>? = null
        try {
            ps = checkRows(ArrayList(), 0)
        } catch (e: NotFoundException) {
            // OK
        }

        if (reverse) {
            this.rows.reverse()
        }

        return ps
    }

    // Try to construct a valid rows sequence
    // Recursion is used to implement backtracking
    private fun checkRows(collectedRows: MutableList<ExpandedRow>, currentRow: Int): List<ExpandedPair> {
        for (i in currentRow until rows.size) {
            val row = rows[i]
            this.pairs.addAll(row.getPairs())
            val addSize = row.getPairs().size

            if (isValidSequence(this.pairs, false)) {
                if (checkChecksum()) {
                    return this.pairs
                }
                collectedRows.add(row)
                try {
                    // Recursion: try to add more rows
                    return checkRows(collectedRows, i + 1)
                } catch (e: NotFoundException) {
                    // We failed, try the next candidate
                    collectedRows.removeAt(collectedRows.size - 1)
                    this.pairs.subList(this.pairs.size - addSize, this.pairs.size).clear()
                }
            } else {
                this.pairs.subList(this.pairs.size - addSize, this.pairs.size).clear()
            }
        }

        throw NotFoundException.getNotFoundInstance()
    }

    private fun storeRow(rowNumber: Int) {
        // Discard if duplicate above or below; otherwise insert in order by row number.
        var insertPos = 0
        var prevIsSame = false
        var nextIsSame = false
        while (insertPos < this.rows.size) {
            val erow = this.rows[insertPos]
            if (erow.getRowNumber() > rowNumber) {
                nextIsSame = erow.isEquivalent(this.pairs)
                break
            }
            prevIsSame = erow.isEquivalent(this.pairs)
            insertPos++
        }
        if (nextIsSame || prevIsSame) {
            return
        }

        // When the row was partially decoded (e.g. 2 pairs found instead of 3),
        // it will prevent us from detecting the barcode.
        // Try to merge partial rows

        // Check whether the row is part of an already detected row
        if (isPartialRow(this.pairs, this.rows)) {
            return
        }

        this.rows.add(insertPos, ExpandedRow(this.pairs, rowNumber))

        removePartialRows(this.pairs, this.rows)
    }

    private fun checkChecksum(): Boolean {
        val firstPair = this.pairs[0]
        val checkCharacter = firstPair.getLeftChar()
        val firstCharacter = firstPair.getRightChar()

        if (firstCharacter == null) {
            return false
        }

        var checksum = firstCharacter.getChecksumPortion()
        var s = 2

        for (i in 1 until this.pairs.size) {
            val currentPair = this.pairs[i]
            checksum += currentPair.getLeftChar()!!.getChecksumPortion()
            s++
            val currentRightChar = currentPair.getRightChar()
            if (currentRightChar != null) {
                checksum += currentRightChar.getChecksumPortion()
                s++
            }
        }

        checksum %= 211

        val checkCharacterValue = 211 * (s - 4) + checksum

        return checkCharacterValue == checkCharacter!!.getValue()
    }

    // not private for testing
    fun retrieveNextPair(row: BitArray, previousPairs: List<ExpandedPair>, rowNumber: Int): ExpandedPair {
        var isOddPattern = previousPairs.size % 2 == 0
        if (startFromEven) {
            isOddPattern = !isOddPattern
        }

        var pattern: FinderPattern?
        var leftChar: DataCharacter? = null

        var keepFinding = true
        var forcedOffset = -1
        do {
            this.findNextPair(row, previousPairs, forcedOffset)
            pattern = parseFoundFinderPattern(row, rowNumber, isOddPattern, previousPairs)
            if (pattern == null) {
                forcedOffset = getNextSecondBar(row, this.startEnd[0]) // probable false positive, keep looking
            } else {
                try {
                    leftChar = this.decodeDataCharacter(row, pattern, isOddPattern, true)
                    keepFinding = false
                } catch (ignored: NotFoundException) {
                    forcedOffset = getNextSecondBar(row, this.startEnd[0]) // probable false positive, keep looking
                }
            }
        } while (keepFinding)

        // When stacked symbol is split over multiple rows, there's no way to guess if this pair can be last or not.
        // boolean mayBeLast = checkPairSequence(previousPairs, pattern);

        if (!previousPairs.isEmpty() && previousPairs[previousPairs.size - 1].mustBeLast()) {
            throw NotFoundException.getNotFoundInstance()
        }

        var rightChar: DataCharacter?
        try {
            rightChar = this.decodeDataCharacter(row, pattern!!, isOddPattern, false)
        } catch (ignored: NotFoundException) {
            rightChar = null
        }
        return ExpandedPair(leftChar, rightChar, pattern)
    }

    private fun findNextPair(row: BitArray, previousPairs: List<ExpandedPair>, forcedOffset: Int) {
        val counters = this.getDecodeFinderCounters()
        counters[0] = 0
        counters[1] = 0
        counters[2] = 0
        counters[3] = 0

        val width = row.getSize()

        var rowOffset: Int
        if (forcedOffset >= 0) {
            rowOffset = forcedOffset
        } else if (previousPairs.isEmpty()) {
            rowOffset = 0
        } else {
            val lastPair = previousPairs[previousPairs.size - 1]
            rowOffset = lastPair.getFinderPattern()!!.getStartEnd()[1]
        }
        var searchingEvenPair = previousPairs.size % 2 != 0
        if (startFromEven) {
            searchingEvenPair = !searchingEvenPair
        }

        var isWhite = false
        while (rowOffset < width) {
            isWhite = !row.get(rowOffset)
            if (!isWhite) {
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
                    if (searchingEvenPair) {
                        reverseCounters(counters)
                    }

                    if (isFinderPattern(counters)) {
                        this.startEnd[0] = patternStart
                        this.startEnd[1] = x
                        return
                    }

                    if (searchingEvenPair) {
                        reverseCounters(counters)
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

    private fun parseFoundFinderPattern(row: BitArray,
                                        rowNumber: Int,
                                        oddPattern: Boolean,
                                        previousPairs: List<ExpandedPair>): FinderPattern? {
        // Actually we found elements 2-5.
        val firstCounter: Int
        val start: Int
        val end: Int

        if (oddPattern) {
            // If pattern number is odd, we need to locate element 1 *before* the current block.

            var firstElementStart = this.startEnd[0] - 1
            // Locate element 1
            while (firstElementStart >= 0 && !row.get(firstElementStart)) {
                firstElementStart--
            }

            firstElementStart++
            firstCounter = this.startEnd[0] - firstElementStart
            start = firstElementStart
            end = this.startEnd[1]

        } else {
            // If pattern number is even, the pattern is reversed, so we need to locate element 1 *after* the current block.

            start = this.startEnd[0]

            end = row.getNextUnset(this.startEnd[1] + 1)
            firstCounter = end - this.startEnd[1]
        }

        // Make 'counters' hold 1-4
        val counters = this.getDecodeFinderCounters()
        counters.copyInto(counters, 1, 0, counters.size - 1)

        counters[0] = firstCounter
        val value: Int
        try {
            value = parseFinderValue(counters, FINDER_PATTERNS)
        } catch (ignored: NotFoundException) {
            return null
        }

        // Check that the pattern type that we *think* we found can exist as part of a valid sequence of finder patterns.
        if (!mayFollow(previousPairs, value)) {
            return null
        }

        // Check that the finder pattern that we *think* we found is not too far from where we would expect to find it,
        // given that finder patterns are 15 modules wide and the data characters between them are 17 modules wide.
        if (!previousPairs.isEmpty()) {
            val prev = previousPairs[previousPairs.size - 1]
            val prevStart = prev.getFinderPattern()!!.getStartEnd()[0]
            val prevEnd = prev.getFinderPattern()!!.getStartEnd()[1]
            val prevWidth = prevEnd - prevStart
            val charWidth = (prevWidth / FINDER_PATTERN_MODULES) * DATA_CHARACTER_MODULES
            val minX = prevEnd + (2 * charWidth * (1 - MAX_FINDER_PATTERN_DISTANCE_VARIANCE))
            val maxX = prevEnd + (2 * charWidth * (1 + MAX_FINDER_PATTERN_DISTANCE_VARIANCE))
            if (start < minX || start > maxX) {
                return null
            }
        }

        return FinderPattern(value, intArrayOf(start, end), start, end, rowNumber)
    }

    fun decodeDataCharacter(row: BitArray,
                            pattern: FinderPattern,
                            isOddPattern: Boolean,
                            leftChar: Boolean): DataCharacter {
        val counters = this.getDataCharacterCounters()
        counters.fill(0)

        if (leftChar) {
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
        } //counters[] has the pixels of the module

        val numModules = 17 //left and right data characters have all the same length
        val elementWidth = MathUtils.sum(counters) / numModules.toFloat()

        // Sanity check: element width for pattern and the character should match
        val expectedElementWidth = (pattern.getStartEnd()[1] - pattern.getStartEnd()[0]) / 15.0f
        if (abs(elementWidth - expectedElementWidth) / expectedElementWidth > 0.3f) {
            throw NotFoundException.getNotFoundInstance()
        }

        val oddCounts = this.getOddCounts()
        val evenCounts = this.getEvenCounts()
        val oddRoundingErrors = this.getOddRoundingErrors()
        val evenRoundingErrors = this.getEvenRoundingErrors()

        for (i in counters.indices) {
            val value = 1.0f * counters[i] / elementWidth
            var count = (value + 0.5f).toInt() // Round
            if (count < 1) {
                if (value < 0.3f) {
                    throw NotFoundException.getNotFoundInstance()
                }
                count = 1
            } else if (count > 8) {
                if (value > 8.7f) {
                    throw NotFoundException.getNotFoundInstance()
                }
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

        adjustOddEvenCounts(numModules)

        val weightRowNumber = 4 * pattern.getValue() + (if (isOddPattern) 0 else 2) + (if (leftChar) 0 else 1) - 1

        var oddSum = 0
        var oddChecksumPortion = 0
        for (i in oddCounts.indices.reversed()) {
            if (isNotA1left(pattern, isOddPattern, leftChar)) {
                val weight = WEIGHTS[weightRowNumber][2 * i]
                oddChecksumPortion += oddCounts[i] * weight
            }
            oddSum += oddCounts[i]
        }
        var evenChecksumPortion = 0
        for (i in evenCounts.indices.reversed()) {
            if (isNotA1left(pattern, isOddPattern, leftChar)) {
                val weight = WEIGHTS[weightRowNumber][2 * i + 1]
                evenChecksumPortion += evenCounts[i] * weight
            }
        }
        val checksumPortion = oddChecksumPortion + evenChecksumPortion

        if ((oddSum and 0x01) != 0 || oddSum > 13 || oddSum < 4) {
            throw NotFoundException.getNotFoundInstance()
        }

        val group = (13 - oddSum) / 2
        val oddWidest = SYMBOL_WIDEST[group]
        val evenWidest = 9 - oddWidest
        val vOdd = RSSUtils.getRSSvalue(oddCounts, oddWidest, true)
        val vEven = RSSUtils.getRSSvalue(evenCounts, evenWidest, false)
        val tEven = EVEN_TOTAL_SUBSET[group]
        val gSum = GSUM[group]
        val value = vOdd * tEven + vEven + gSum

        return DataCharacter(value, checksumPortion)
    }

    private fun adjustOddEvenCounts(numModules: Int) {

        val oddSum = MathUtils.sum(this.getOddCounts())
        val evenSum = MathUtils.sum(this.getEvenCounts())

        var incrementOdd = false
        var decrementOdd = false

        if (oddSum > 13) {
            decrementOdd = true
        } else if (oddSum < 4) {
            incrementOdd = true
        }
        var incrementEven = false
        var decrementEven = false
        if (evenSum > 13) {
            decrementEven = true
        } else if (evenSum < 4) {
            incrementEven = true
        }

        val mismatch = oddSum + evenSum - numModules
        val oddParityBad = (oddSum and 0x01) == 1
        val evenParityBad = (evenSum and 0x01) == 0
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
            increment(this.getOddCounts(), this.getOddRoundingErrors())
        }
        if (decrementOdd) {
            decrement(this.getOddCounts(), this.getOddRoundingErrors())
        }
        if (incrementEven) {
            if (decrementEven) {
                throw NotFoundException.getNotFoundInstance()
            }
            increment(this.getEvenCounts(), this.getOddRoundingErrors())
        }
        if (decrementEven) {
            decrement(this.getEvenCounts(), this.getEvenRoundingErrors())
        }
    }

    // Only used for unit testing
    fun getRows(): List<ExpandedRow> {
        return this.rows
    }

    companion object {

        private val SYMBOL_WIDEST = intArrayOf(7, 5, 4, 3, 1)
        private val EVEN_TOTAL_SUBSET = intArrayOf(4, 20, 52, 104, 204)
        private val GSUM = intArrayOf(0, 348, 1388, 2948, 3988)

        /** Finder pattern element widths, from section 7.2.7 of ISO/IEC 24724:2006. */
        private val FINDER_PATTERNS = arrayOf(
            intArrayOf(1, 8, 4, 1), // A
            intArrayOf(3, 6, 4, 1), // B
            intArrayOf(3, 4, 6, 1), // C
            intArrayOf(3, 2, 8, 1), // D
            intArrayOf(2, 6, 5, 1), // E
            intArrayOf(2, 2, 9, 1)  // F
        )

        /** The element weights used in the checksum calculation, from section 7.2.6 of ISO/IEC 24724:2006. */
        private val WEIGHTS = arrayOf(
            intArrayOf(  1,   3,   9,  27,  81,  32,  96,  77),
            intArrayOf( 20,  60, 180, 118, 143,   7,  21,  63),
            intArrayOf(189, 145,  13,  39, 117, 140, 209, 205),
            intArrayOf(193, 157,  49, 147,  19,  57, 171,  91),
            intArrayOf( 62, 186, 136, 197, 169,  85,  44, 132),
            intArrayOf(185, 133, 188, 142,   4,  12,  36, 108),
            intArrayOf(113, 128, 173,  97,  80,  29,  87,  50),
            intArrayOf(150,  28,  84,  41, 123, 158,  52, 156),
            intArrayOf( 46, 138, 203, 187, 139, 206, 196, 166),
            intArrayOf( 76,  17,  51, 153,  37, 111, 122, 155),
            intArrayOf( 43, 129, 176, 106, 107, 110, 119, 146),
            intArrayOf( 16,  48, 144,  10,  30,  90,  59, 177),
            intArrayOf(109, 116, 137, 200, 178, 112, 125, 164),
            intArrayOf( 70, 210, 208, 202, 184, 130, 179, 115),
            intArrayOf(134, 191, 151,  31,  93,  68, 204, 190),
            intArrayOf(148,  22,  66, 198, 172,   94, 71,   2),
            intArrayOf(  6,  18,  54, 162,  64,  192,154,  40),
            intArrayOf(120, 149,  25,  75,  14,   42,126, 167),
            intArrayOf( 79,  26,  78,  23,  69,  207,199, 175),
            intArrayOf(103,  98,  83,  38, 114, 131, 182, 124),
            intArrayOf(161,  61, 183, 127, 170,  88,  53, 159),
            intArrayOf( 55, 165,  73,   8,  24,  72,   5,  15),
            intArrayOf( 45, 135, 194, 160,  58, 174, 100,  89)
        )

        private const val FINDER_PAT_A = 0
        private const val FINDER_PAT_B = 1
        private const val FINDER_PAT_C = 2
        private const val FINDER_PAT_D = 3
        private const val FINDER_PAT_E = 4
        private const val FINDER_PAT_F = 5

        /** The possible finder pattern sequences, from section 7.2.7 of ISO/IEC 24724:2006. */
        private val FINDER_PATTERN_SEQUENCES = arrayOf(
            intArrayOf(FINDER_PAT_A, FINDER_PAT_A),
            intArrayOf(FINDER_PAT_A, FINDER_PAT_B, FINDER_PAT_B),
            intArrayOf(FINDER_PAT_A, FINDER_PAT_C, FINDER_PAT_B, FINDER_PAT_D),
            intArrayOf(FINDER_PAT_A, FINDER_PAT_E, FINDER_PAT_B, FINDER_PAT_D, FINDER_PAT_C),
            intArrayOf(FINDER_PAT_A, FINDER_PAT_E, FINDER_PAT_B, FINDER_PAT_D, FINDER_PAT_D, FINDER_PAT_F),
            intArrayOf(FINDER_PAT_A, FINDER_PAT_E, FINDER_PAT_B, FINDER_PAT_D, FINDER_PAT_E, FINDER_PAT_F, FINDER_PAT_F),
            intArrayOf(FINDER_PAT_A, FINDER_PAT_A, FINDER_PAT_B, FINDER_PAT_B, FINDER_PAT_C, FINDER_PAT_C, FINDER_PAT_D, FINDER_PAT_D),
            intArrayOf(FINDER_PAT_A, FINDER_PAT_A, FINDER_PAT_B, FINDER_PAT_B, FINDER_PAT_C, FINDER_PAT_C, FINDER_PAT_D, FINDER_PAT_E, FINDER_PAT_E),
            intArrayOf(FINDER_PAT_A, FINDER_PAT_A, FINDER_PAT_B, FINDER_PAT_B, FINDER_PAT_C, FINDER_PAT_C, FINDER_PAT_D, FINDER_PAT_E, FINDER_PAT_F, FINDER_PAT_F),
            intArrayOf(FINDER_PAT_A, FINDER_PAT_A, FINDER_PAT_B, FINDER_PAT_B, FINDER_PAT_C, FINDER_PAT_D, FINDER_PAT_D, FINDER_PAT_E, FINDER_PAT_E, FINDER_PAT_F, FINDER_PAT_F)
        )

        private const val MAX_PAIRS = 11

        private const val FINDER_PATTERN_MODULES = 15f
        private const val DATA_CHARACTER_MODULES = 17f
        private const val MAX_FINDER_PATTERN_DISTANCE_VARIANCE = 0.1f

        // Not private for unit testing
        fun constructResult(pairs: List<ExpandedPair>): Result {
            val binary = BitArrayBuilder.buildBitArray(pairs)

            val decoder = AbstractExpandedDecoder.createDecoder(binary)
            val resultingString = decoder.parseInformation()

            val firstPoints = pairs[0].getFinderPattern()!!.getResultPoints()
            val lastPoints = pairs[pairs.size - 1].getFinderPattern()!!.getResultPoints()

            val result = Result(
                resultingString,
                null,
                arrayOf(firstPoints[0], firstPoints[1], lastPoints[0], lastPoints[1]),
                BarcodeFormat.RSS_EXPANDED
            )
            result.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]e0")
            return result
        }

        // Whether the pairs form a valid finder pattern sequence, either complete or a prefix
        private fun isValidSequence(pairs: List<ExpandedPair>, complete: Boolean): Boolean {

            for (sequence in FINDER_PATTERN_SEQUENCES) {
                val sizeOk = (if (complete) pairs.size == sequence.size else pairs.size <= sequence.size)
                if (sizeOk) {
                    var stop = true
                    for (j in 0 until pairs.size) {
                        if (pairs[j].getFinderPattern()!!.getValue() != sequence[j]) {
                            stop = false
                            break
                        }
                    }
                    if (stop) {
                        return true
                    }
                }
            }

            return false
        }

        // Whether the pairs, plus another pair of the specified type, would together
        // form a valid finder pattern sequence, either complete or partial
        private fun mayFollow(pairs: List<ExpandedPair>, value: Int): Boolean {

            if (pairs.isEmpty()) {
                return true
            }

            for (sequence in FINDER_PATTERN_SEQUENCES) {
                if (pairs.size + 1 <= sequence.size) {
                    // the proposed sequence (i.e. pairs + value) would fit in this allowed sequence
                    for (i in pairs.size until sequence.size) {
                        if (sequence[i] == value) {
                            // we found our value in this allowed sequence, check to see if the elements preceding it match our existing
                            // pairs; note our existing pairs may not be a full sequence (e.g. if processing a row in a stacked symbol)
                            var matched = true
                            for (j in 0 until pairs.size) {
                                val allowed = sequence[i - j - 1]
                                val actual = pairs[pairs.size - j - 1].getFinderPattern()!!.getValue()
                                if (allowed != actual) {
                                    matched = false
                                    break
                                }
                            }
                            if (matched) {
                                return true
                            }
                        }
                    }
                }
            }

            // the proposed finder pattern sequence is illegal
            return false
        }

        // Remove all the rows that contains only specified pairs
        private fun removePartialRows(pairs: Collection<ExpandedPair>, rows: MutableCollection<ExpandedRow>) {
            val iterator = rows.iterator()
            while (iterator.hasNext()) {
                val r = iterator.next()
                if (r.getPairs().size != pairs.size) {
                    var allFound = true
                    for (p in r.getPairs()) {
                        if (!pairs.contains(p)) {
                            allFound = false
                            break
                        }
                    }
                    if (allFound) {
                        // 'pairs' contains all the pairs from the row 'r'
                        iterator.remove()
                    }
                }
            }
        }

        // Returns true when one of the rows already contains all the pairs
        private fun isPartialRow(pairs: Iterable<ExpandedPair>, rows: Iterable<ExpandedRow>): Boolean {
            for (r in rows) {
                var allFound = true
                for (p in pairs) {
                    var found = false
                    for (pp in r.getPairs()) {
                        if (p == pp) {
                            found = true
                            break
                        }
                    }
                    if (!found) {
                        allFound = false
                        break
                    }
                }
                if (allFound) {
                    // the row 'r' contain all the pairs from 'pairs'
                    return true
                }
            }
            return false
        }

        private fun getNextSecondBar(row: BitArray, initialPos: Int): Int {
            var currentPos: Int
            if (row.get(initialPos)) {
                currentPos = row.getNextUnset(initialPos)
                currentPos = row.getNextSet(currentPos)
            } else {
                currentPos = row.getNextSet(initialPos)
                currentPos = row.getNextUnset(currentPos)
            }
            return currentPos
        }

        private fun reverseCounters(counters: IntArray) {
            val length = counters.size
            for (i in 0 until length / 2) {
                val tmp = counters[i]
                counters[i] = counters[length - i - 1]
                counters[length - i - 1] = tmp
            }
        }

        private fun isNotA1left(pattern: FinderPattern, isOddPattern: Boolean, leftChar: Boolean): Boolean {
            // A1: pattern.getValue is 0 (A), and it's an oddPattern, and it is a left char
            return !(pattern.getValue() == 0 && isOddPattern && leftChar)
        }
    }
}
