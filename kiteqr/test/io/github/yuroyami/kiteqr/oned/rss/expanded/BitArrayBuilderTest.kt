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

package io.github.yuroyami.kiteqr.oned.rss.expanded

import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.oned.rss.DataCharacter
import kotlin.test.*

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 * @author Eduardo Castillejo, University of Deusto (eduardo.castillejo@deusto.es)
 */
class BitArrayBuilderTest {

  @Test
  fun testBuildBitArray1() {
    val pairValues = arrayOf(intArrayOf(19), intArrayOf(673, 16))

    val expected = " .......X ..XX..X. X.X....X .......X ...."

    checkBinary(pairValues, expected)
  }

  private fun checkBinary(pairValues: Array<IntArray>, expected: String) {
    val binary = buildBitArray(pairValues)
    assertEquals(expected, binary.toString())
  }

  private fun buildBitArray(pairValues: Array<IntArray>): BitArray {
    val pairs = ArrayList<ExpandedPair>()
    for (i in 0 until pairValues.size) {
      val pair = pairValues[i]

      val leftChar: DataCharacter?
      if (i == 0) {
        leftChar = null
      } else {
        leftChar = DataCharacter(pair[0], 0)
      }

      val rightChar: DataCharacter?
      if (i == 0) {
        rightChar = DataCharacter(pair[0], 0)
      } else if (pair.size == 2) {
        rightChar = DataCharacter(pair[1], 0)
      } else {
        rightChar = null
      }

      val expandedPair = ExpandedPair(leftChar, rightChar, null)
      pairs.add(expandedPair)
    }

    return BitArrayBuilder.buildBitArray(pairs)
  }
}
