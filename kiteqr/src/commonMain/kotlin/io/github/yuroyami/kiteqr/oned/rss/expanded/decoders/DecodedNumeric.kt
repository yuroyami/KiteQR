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

// Ported to Kotlin for KiteQR from ZXing core/.../DecodedNumeric.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded.decoders

import io.github.yuroyami.kiteqr.FormatException

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 * @author Eduardo Castillejo, University of Deusto (eduardo.castillejo@deusto.es)
 */
internal class DecodedNumeric @Throws(FormatException::class) internal constructor(
  newPosition: Int,
  private val firstDigit: Int,
  private val secondDigit: Int
) : DecodedObject(newPosition) {

  init {
    if (firstDigit < 0 || firstDigit > 10 || secondDigit < 0 || secondDigit > 10) {
      throw FormatException.getFormatInstance()
    }
  }

  fun getFirstDigit(): Int {
    return this.firstDigit
  }

  fun getSecondDigit(): Int {
    return this.secondDigit
  }

  fun getValue(): Int {
    return this.firstDigit * 10 + this.secondDigit
  }

  fun isFirstDigitFNC1(): Boolean {
    return this.firstDigit == FNC1
  }

  fun isSecondDigitFNC1(): Boolean {
    return this.secondDigit == FNC1
  }

  companion object {
    const val FNC1: Int = 10
  }

}
