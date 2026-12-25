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

package io.github.yuroyami.kiteqr.oned.rss.expanded.decoders

import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.oned.rss.expanded.BinaryUtil
import kotlin.test.*

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 */
class AI01AndOtherAIsTest : AbstractDecoderTest() {

  // first bit is the linkage flag, second bit selects this decoder
  @Test
  fun testTruncatedSymbol() {
    assertFailsWith<NotFoundException> {
      // 24 bits, too few to hold the compressed GTIN this decoder always reads
      val binary = BinaryUtil.buildBitArrayFromStringWithoutSpaces(".X......................")
      AbstractExpandedDecoder.createDecoder(binary).parseInformation()
    }
  }
}
