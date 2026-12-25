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

// Ported to Kotlin for KiteQR from ZXing core/.../AI01decoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded.decoders

import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.common.BitArray

internal abstract class AI01decoder internal constructor(information: BitArray) : AbstractExpandedDecoder(information) {

  fun encodeCompressedGtin(buf: StringBuilder, currentPos: Int) {
    buf.append("(01)")
    val initialPosition = buf.length
    buf.append('9')

    encodeCompressedGtinWithoutAI(buf, currentPos, initialPosition)
  }

  fun encodeCompressedGtinWithoutAI(buf: StringBuilder, currentPos: Int, initialBufferPosition: Int) {
    for (i in 0 until 4) {
      val currentBlock = this.getGeneralDecoder().extractNumericValueFromBitArray(currentPos + 10 * i, 10)
      if (currentBlock > 999) {
        throw NotFoundException.getNotFoundInstance() // a reading error, because ten bits stand for three digits
      }
      if (currentBlock / 100 == 0) {
        buf.append('0')
      }
      if (currentBlock / 10 == 0) {
        buf.append('0')
      }
      buf.append(currentBlock)
    }

    appendCheckDigit(buf, initialBufferPosition)
  }

  companion object {
    const val GTIN_SIZE: Int = 40

    private fun appendCheckDigit(buf: StringBuilder, currentPos: Int) {
      var checkDigit = 0
      for (i in 0 until 13) {
        val digit = buf[i + currentPos].code - '0'.code
        checkDigit += if ((i and 0x01) == 0) 3 * digit else digit
      }

      checkDigit = 10 - (checkDigit % 10)
      if (checkDigit == 10) {
        checkDigit = 0
      }

      buf.append(checkDigit)
    }
  }

}
