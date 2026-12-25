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

// Ported to Kotlin for KiteQR from ZXing core/.../AI01weightDecoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded.decoders

import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.common.BitArray

internal abstract class AI01weightDecoder internal constructor(information: BitArray) : AI01decoder(information) {

  fun encodeCompressedWeight(buf: StringBuilder, currentPos: Int, weightSize: Int) {
    val originalWeightNumeric = this.getGeneralDecoder().extractNumericValueFromBitArray(currentPos, weightSize)
    if (originalWeightNumeric > 999999) {
      throw NotFoundException.getNotFoundInstance() // a reading error
    }
    addWeightCode(buf, originalWeightNumeric)

    val weightNumeric = checkWeight(originalWeightNumeric)

    var currentDivisor = 100000
    for (i in 0 until 5) {
      if (weightNumeric / currentDivisor == 0) {
        buf.append('0')
      }
      currentDivisor /= 10
    }
    buf.append(weightNumeric)
  }

  protected abstract fun addWeightCode(buf: StringBuilder, weight: Int)

  protected abstract fun checkWeight(weight: Int): Int

}
