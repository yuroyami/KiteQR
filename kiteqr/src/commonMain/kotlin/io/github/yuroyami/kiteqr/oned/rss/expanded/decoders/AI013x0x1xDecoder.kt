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

// Ported to Kotlin for KiteQR from ZXing core/.../AI013x0x1xDecoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded.decoders

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.common.BitArray

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 * @author Eduardo Castillejo, University of Deusto (eduardo.castillejo@deusto.es)
 */
internal class AI013x0x1xDecoder internal constructor(
  information: BitArray,
  private val firstAIdigits: String,
  private val dateCode: String
) : AI01weightDecoder(information) {

  // Must list the same exceptions as AbstractExpandedDecoder.parseInformation:
  // Kotlin/Native rejects an override that narrows the @Throws set, so declaring
  // only NotFoundException here breaks every Apple target.
  @Throws(NotFoundException::class, FormatException::class)
  override fun parseInformation(): String {
    if (this.getInformation().getSize() != HEADER_SIZE + GTIN_SIZE + WEIGHT_SIZE + DATE_SIZE) {
      throw NotFoundException.getNotFoundInstance()
    }

    val buf = StringBuilder()

    encodeCompressedGtin(buf, HEADER_SIZE)
    encodeCompressedWeight(buf, HEADER_SIZE + GTIN_SIZE, WEIGHT_SIZE)
    encodeCompressedDate(buf, HEADER_SIZE + GTIN_SIZE + WEIGHT_SIZE)

    return buf.toString()
  }

  private fun encodeCompressedDate(buf: StringBuilder, currentPos: Int) {
    var numericDate = this.getGeneralDecoder().extractNumericValueFromBitArray(currentPos, DATE_SIZE)
    if (numericDate == 38400) {
      return
    }

    buf.append('(')
    buf.append(this.dateCode)
    buf.append(')')

    val day = numericDate % 32
    numericDate /= 32
    val month = numericDate % 12 + 1
    numericDate /= 12
    val year = numericDate

    if (year / 10 == 0) {
      buf.append('0')
    }
    buf.append(year)
    if (month / 10 == 0) {
      buf.append('0')
    }
    buf.append(month)
    if (day / 10 == 0) {
      buf.append('0')
    }
    buf.append(day)
  }

  override fun addWeightCode(buf: StringBuilder, weight: Int) {
    buf.append('(')
    buf.append(this.firstAIdigits)
    buf.append(weight / 100000)
    buf.append(')')
  }

  override fun checkWeight(weight: Int): Int {
    return weight % 100000
  }

  companion object {
    private const val HEADER_SIZE = 7 + 1
    private const val WEIGHT_SIZE = 20
    private const val DATE_SIZE = 16
  }
}
