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

package io.github.yuroyami.kiteqr.oned.rss.expanded.decoders

import kotlin.test.*

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 */
class AI0132023203DecoderTest : AbstractDecoderTest() {

  private val header = "..X.X"

  @Test
  fun test0132021() {
    val data = header + compressedGtin900123456798908 + compressed15bitWeight1750
    val expected = "(01)90012345678908(3202)001750"

    assertCorrectBinaryString(data, expected)
  }

  @Test
  fun test0132031() {
    val data = header + compressedGtin900123456798908 + compressed15bitWeight11750
    val expected = "(01)90012345678908(3203)001750"

    assertCorrectBinaryString(data, expected)
  }
}
