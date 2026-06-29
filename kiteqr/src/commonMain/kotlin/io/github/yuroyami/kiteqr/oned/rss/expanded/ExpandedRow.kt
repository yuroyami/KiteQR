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
// Ported to Kotlin for KiteQR from ZXing core/oned/rss/expanded/ExpandedRow.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded

/**
 * One row of an RSS Expanded Stacked symbol, consisting of 1+ expanded pairs.
 */
class ExpandedRow(pairs: List<ExpandedPair>, rowNumber: Int) {

    private val pairs: List<ExpandedPair>
    private val rowNumber: Int

    init {
        this.pairs = ArrayList(pairs)
        this.rowNumber = rowNumber
    }

    fun getPairs(): List<ExpandedPair> {
        return this.pairs
    }

    fun getRowNumber(): Int {
        return this.rowNumber
    }

    fun isEquivalent(otherPairs: List<ExpandedPair>): Boolean {
        return this.pairs == otherPairs
    }

    override fun toString(): String {
        return "{ $pairs }"
    }

    /**
     * Two rows are equal if they contain the same pairs in the same order.
     */
    override fun equals(o: Any?): Boolean {
        if (o !is ExpandedRow) {
            return false
        }
        val that = o
        return this.pairs == that.pairs
    }

    override fun hashCode(): Int {
        return pairs.hashCode()
    }

}
