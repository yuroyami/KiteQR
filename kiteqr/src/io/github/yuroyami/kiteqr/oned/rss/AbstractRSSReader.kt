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
// Ported to Kotlin for KiteQR from ZXing core/oned/rss/AbstractRSSReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss

import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.common.detector.MathUtils
import io.github.yuroyami.kiteqr.oned.OneDReader

/**
 * Superclass of [OneDReader] implementations that read barcodes in the RSS family
 * of formats.
 */
abstract class AbstractRSSReader protected constructor() : OneDReader() {

    private val decodeFinderCounters: IntArray
    private val dataCharacterCounters: IntArray
    private val oddRoundingErrors: FloatArray
    private val evenRoundingErrors: FloatArray
    private val oddCounts: IntArray
    private val evenCounts: IntArray

    init {
        decodeFinderCounters = IntArray(4)
        dataCharacterCounters = IntArray(8)
        oddRoundingErrors = FloatArray(4)
        evenRoundingErrors = FloatArray(4)
        oddCounts = IntArray(dataCharacterCounters.size / 2)
        evenCounts = IntArray(dataCharacterCounters.size / 2)
    }

    protected fun getDecodeFinderCounters(): IntArray {
        return decodeFinderCounters
    }

    protected fun getDataCharacterCounters(): IntArray {
        return dataCharacterCounters
    }

    protected fun getOddRoundingErrors(): FloatArray {
        return oddRoundingErrors
    }

    protected fun getEvenRoundingErrors(): FloatArray {
        return evenRoundingErrors
    }

    protected fun getOddCounts(): IntArray {
        return oddCounts
    }

    protected fun getEvenCounts(): IntArray {
        return evenCounts
    }

    @Throws(NotFoundException::class)
    protected fun parseFinderValue(counters: IntArray,
                                   finderPatterns: Array<IntArray>): Int {
        for (value in finderPatterns.indices) {
            if (patternMatchVariance(counters, finderPatterns[value], MAX_INDIVIDUAL_VARIANCE) <
                MAX_AVG_VARIANCE) {
                return value
            }
        }
        throw NotFoundException.getNotFoundInstance()
    }

    /**
     * @param array values to sum
     * @return sum of values
     */
    @Deprecated("call MathUtils.sum(IntArray)")
    protected fun count(array: IntArray): Int {
        return MathUtils.sum(array)
    }

    protected fun increment(array: IntArray, errors: FloatArray) {
        var index = 0
        var biggestError = errors[0]
        for (i in 1 until array.size) {
            if (errors[i] > biggestError) {
                biggestError = errors[i]
                index = i
            }
        }
        array[index]++
    }

    protected fun decrement(array: IntArray, errors: FloatArray) {
        var index = 0
        var biggestError = errors[0]
        for (i in 1 until array.size) {
            if (errors[i] < biggestError) {
                biggestError = errors[i]
                index = i
            }
        }
        array[index]--
    }

    protected fun isFinderPattern(counters: IntArray): Boolean {
        val firstTwoSum = counters[0] + counters[1]
        val sum = firstTwoSum + counters[2] + counters[3]
        val ratio = firstTwoSum / sum.toFloat()
        if (ratio >= MIN_FINDER_PATTERN_RATIO && ratio <= MAX_FINDER_PATTERN_RATIO) {
            // passes ratio test in spec, but see if the counts are unreasonable
            var minCounter = Int.MAX_VALUE
            var maxCounter = Int.MIN_VALUE
            for (counter in counters) {
                if (counter > maxCounter) {
                    maxCounter = counter
                }
                if (counter < minCounter) {
                    minCounter = counter
                }
            }
            return maxCounter < 10 * minCounter
        }
        return false
    }

    companion object {

        private const val MAX_AVG_VARIANCE = 0.2f
        private const val MAX_INDIVIDUAL_VARIANCE = 0.45f

        /** Minimum ratio 10:12 (minus 0.5 for variance), from section 7.2.7 of ISO/IEC 24724:2006. */
        private const val MIN_FINDER_PATTERN_RATIO = 9.5f / 12.0f

        /** Maximum ratio 12:14 (plus 0.5 for variance), from section 7.2.7 of ISO/IEC 24724:2006. */
        private const val MAX_FINDER_PATTERN_RATIO = 12.5f / 14.0f
    }
}
