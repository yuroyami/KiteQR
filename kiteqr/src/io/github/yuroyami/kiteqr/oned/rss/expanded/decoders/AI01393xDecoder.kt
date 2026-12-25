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

// Ported to Kotlin for KiteQR from ZXing core/.../AI01393xDecoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded.decoders

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.common.BitArray

internal class AI01393xDecoder internal constructor(information: BitArray) : AI01decoder(information) {

  @Throws(NotFoundException::class, FormatException::class)
  override fun parseInformation(): String {
    if (this.getInformation().getSize() < HEADER_SIZE + GTIN_SIZE + LAST_DIGIT_SIZE + FIRST_THREE_DIGITS_SIZE) {
      throw NotFoundException.getNotFoundInstance()
    }

    val buf = StringBuilder()

    encodeCompressedGtin(buf, HEADER_SIZE)

    val lastAIdigit =
        this.getGeneralDecoder().extractNumericValueFromBitArray(HEADER_SIZE + GTIN_SIZE, LAST_DIGIT_SIZE)

    buf.append("(393")
    buf.append(lastAIdigit)
    buf.append(')')

    val firstThreeDigits = this.getGeneralDecoder().extractNumericValueFromBitArray(
        HEADER_SIZE + GTIN_SIZE + LAST_DIGIT_SIZE, FIRST_THREE_DIGITS_SIZE)
    if (firstThreeDigits > 999) {
      throw NotFoundException.getNotFoundInstance() // a reading error
    }
    if (firstThreeDigits / 100 == 0) {
      buf.append('0')
    }
    if (firstThreeDigits / 10 == 0) {
      buf.append('0')
    }
    buf.append(firstThreeDigits)

    val generalInformation = this.getGeneralDecoder().decodeGeneralPurposeField(
        HEADER_SIZE + GTIN_SIZE + LAST_DIGIT_SIZE + FIRST_THREE_DIGITS_SIZE, null)
    buf.append(generalInformation.getNewString())

    return this.getGeneralDecoder().decodeAllCodesAfter(buf, generalInformation)
  }

  companion object {
    private const val HEADER_SIZE = 5 + 1 + 2
    private const val LAST_DIGIT_SIZE = 2
    private const val FIRST_THREE_DIGITS_SIZE = 10
  }
}
