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
// Ported to Kotlin for KiteQR from ZXing core/oned/rss/FinderPattern.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss

import io.github.yuroyami.kiteqr.ResultPoint

/**
 * Encapsulates an RSS barcode finder pattern, including its start/end position and row.
 */
class FinderPattern(value: Int, startEnd: IntArray, start: Int, end: Int, rowNumber: Int) {

    private val value: Int
    private val startEnd: IntArray
    private val resultPoints: Array<ResultPoint>

    init {
        this.value = value
        this.startEnd = startEnd
        this.resultPoints = arrayOf(
            ResultPoint(start.toFloat(), rowNumber.toFloat()),
            ResultPoint(end.toFloat(), rowNumber.toFloat())
        )
    }

    fun getValue(): Int {
        return value
    }

    fun getStartEnd(): IntArray {
        return startEnd
    }

    fun getResultPoints(): Array<ResultPoint> {
        return resultPoints
    }

    override fun equals(o: Any?): Boolean {
        if (o !is FinderPattern) {
            return false
        }
        val that = o
        return value == that.value
    }

    override fun hashCode(): Int {
        return value
    }

}
