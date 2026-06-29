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

// Ported to Kotlin for KiteQR from ZXing core/.../AbstractExpandedDecoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded.decoders

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.common.BitArray

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 * @author Eduardo Castillejo, University of Deusto (eduardo.castillejo@deusto.es)
 */
internal abstract class AbstractExpandedDecoder internal constructor(private val information: BitArray) {

  private val generalDecoder: GeneralAppIdDecoder = GeneralAppIdDecoder(information)

  protected fun getInformation(): BitArray {
    return information
  }

  protected fun getGeneralDecoder(): GeneralAppIdDecoder {
    return generalDecoder
  }

  @Throws(NotFoundException::class, FormatException::class)
  abstract fun parseInformation(): String

  companion object {
    fun createDecoder(information: BitArray): AbstractExpandedDecoder {
      if (information.get(1)) {
        return AI01AndOtherAIs(information)
      }
      if (!information.get(2)) {
        return AnyAIDecoder(information)
      }

      val fourBitEncodationMethod = GeneralAppIdDecoder.extractNumericValueFromBitArray(information, 1, 4)

      when (fourBitEncodationMethod) {
        4 -> return AI013103decoder(information)
        5 -> return AI01320xDecoder(information)
      }

      val fiveBitEncodationMethod = GeneralAppIdDecoder.extractNumericValueFromBitArray(information, 1, 5)
      when (fiveBitEncodationMethod) {
        12 -> return AI01392xDecoder(information)
        13 -> return AI01393xDecoder(information)
      }

      val sevenBitEncodationMethod = GeneralAppIdDecoder.extractNumericValueFromBitArray(information, 1, 7)
      when (sevenBitEncodationMethod) {
        56 -> return AI013x0x1xDecoder(information, "310", "11")
        57 -> return AI013x0x1xDecoder(information, "320", "11")
        58 -> return AI013x0x1xDecoder(information, "310", "13")
        59 -> return AI013x0x1xDecoder(information, "320", "13")
        60 -> return AI013x0x1xDecoder(information, "310", "15")
        61 -> return AI013x0x1xDecoder(information, "320", "15")
        62 -> return AI013x0x1xDecoder(information, "310", "17")
        63 -> return AI013x0x1xDecoder(information, "320", "17")
      }

      throw IllegalStateException("unknown decoder: $information")
    }
  }

}
