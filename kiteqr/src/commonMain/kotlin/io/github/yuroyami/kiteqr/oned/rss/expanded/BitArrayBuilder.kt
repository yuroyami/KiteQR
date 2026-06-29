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
// Ported to Kotlin for KiteQR from ZXing core/oned/rss/expanded/BitArrayBuilder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded

import io.github.yuroyami.kiteqr.common.BitArray

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 * @author Eduardo Castillejo, University of Deusto (eduardo.castillejo@deusto.es)
 */
internal object BitArrayBuilder {

    fun buildBitArray(pairs: List<ExpandedPair>): BitArray {
        var charNumber = (pairs.size * 2) - 1
        if (pairs[pairs.size - 1].getRightChar() == null) {
            charNumber -= 1
        }

        val size = 12 * charNumber

        val binary = BitArray(size)
        var accPos = 0

        val firstPair = pairs[0]
        val firstValue = firstPair.getRightChar()!!.getValue()
        for (i in 11 downTo 0) {
            if ((firstValue and (1 shl i)) != 0) {
                binary.set(accPos)
            }
            accPos++
        }

        for (i in 1 until pairs.size) {
            val currentPair = pairs[i]

            val leftValue = currentPair.getLeftChar()!!.getValue()
            for (j in 11 downTo 0) {
                if ((leftValue and (1 shl j)) != 0) {
                    binary.set(accPos)
                }
                accPos++
            }

            if (currentPair.getRightChar() != null) {
                val rightValue = currentPair.getRightChar()!!.getValue()
                for (j in 11 downTo 0) {
                    if ((rightValue and (1 shl j)) != 0) {
                        binary.set(accPos)
                    }
                    accPos++
                }
            }
        }
        return binary
    }
}
