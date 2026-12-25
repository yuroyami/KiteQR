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

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 */
object BinaryUtil {

  /*
  * Constructs a BitArray from a String like the one returned from BitArray.toString()
  */
  fun buildBitArrayFromString(data: CharSequence): BitArray {
    val dotsAndXs = data.toString().replace('1', 'X').replace('0', '.')
    val binary = BitArray(dotsAndXs.count { it != ' ' })
    var counter = 0

    for (i in 0 until dotsAndXs.length) {
      if (i % 9 == 0) { // spaces
        if (dotsAndXs[i] != ' ') {
          throw IllegalStateException("space expected")
        }
        continue
      }

      val currentChar: Char = dotsAndXs[i]
      if (currentChar == 'X' || currentChar == 'x') {
        binary.set(counter)
      }
      counter++
    }
    return binary
  }

  fun buildBitArrayFromStringWithoutSpaces(data: CharSequence): BitArray {
    val sb = StringBuilder()
    val dotsAndXs = data.toString().replace('1', 'X').replace('0', '.')
    var current = 0
    while (current < dotsAndXs.length) {
      sb.append(' ')
      for (i in 0 until minOf(8, dotsAndXs.length - current)) {
        sb.append(dotsAndXs[current])
        current++
      }
    }
    return buildBitArrayFromString(sb.toString())
  }

}
