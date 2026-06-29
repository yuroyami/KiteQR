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

// Ported to Kotlin for KiteQR from ZXing core/.../AI01AndOtherAIs.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded.decoders

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.common.BitArray

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 * @author Eduardo Castillejo, University of Deusto (eduardo.castillejo@deusto.es)
 */
internal class AI01AndOtherAIs internal constructor(information: BitArray) : AI01decoder(information) {

  @Throws(NotFoundException::class, FormatException::class)
  override fun parseInformation(): String {
    if (this.getInformation().getSize() < HEADER_SIZE + GTIN_SIZE + 4) {
      throw NotFoundException.getNotFoundInstance()
    }

    val buff = StringBuilder()

    buff.append("(01)")
    val initialGtinPosition = buff.length
    val firstGtinDigit = this.getGeneralDecoder().extractNumericValueFromBitArray(HEADER_SIZE, 4)
    buff.append(firstGtinDigit)

    this.encodeCompressedGtinWithoutAI(buff, HEADER_SIZE + 4, initialGtinPosition)

    return this.getGeneralDecoder().decodeAllCodes(buff, HEADER_SIZE + 44)
  }

  companion object {
    //first bit encodes the linkage flag,
    //the second one is the encodation method, and the other two are for the variable length
    private const val HEADER_SIZE = 1 + 1 + 2
  }
}
