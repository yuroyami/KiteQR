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
// Ported to Kotlin for KiteQR from ZXing core/oned/rss/Pair.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss

internal class Pair(value: Int, checksumPortion: Int, finderPattern: FinderPattern) :
    DataCharacter(value, checksumPortion) {

    private val finderPattern: FinderPattern = finderPattern
    private var count: Int = 0

    fun getFinderPattern(): FinderPattern {
        return finderPattern
    }

    fun getCount(): Int {
        return count
    }

    fun incrementCount() {
        count++
    }

}
