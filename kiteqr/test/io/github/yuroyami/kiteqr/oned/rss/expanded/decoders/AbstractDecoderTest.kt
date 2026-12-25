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

import io.github.yuroyami.kiteqr.oned.rss.expanded.BinaryUtil
import kotlin.test.*

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 */
abstract class AbstractDecoderTest {

  val numeric10 = "..X..XX"
  val numeric12 = "..X.X.X"
  val numeric1FNC1 = "..XXX.X"
  // static final String numericFNC11                  = "XXX.XXX";

  val numeric2alpha = "...."

  val alphaA = "X....."
  val alphaFNC1 = ".XXXX"
  val alpha2numeric = "..."
  val alpha2isoiec646 = "..X.."

  val i646B = "X.....X"
  val i646C = "X....X."
  val i646FNC1 = ".XXXX"
  val isoiec6462alpha = "..X.."

  val compressedGtin900123456798908 = ".........X..XXX.X.X.X...XX.XXXXX.XXXX.X."
  val compressedGtin900000000000008 = "........................................"

  val compressed15bitWeight1750 = "....XX.XX.X.XX."
  val compressed15bitWeight11750 = ".X.XX.XXXX..XX."
  val compressed15bitWeight0 = "..............."

  val compressed20bitWeight1750 = ".........XX.XX.X.XX."

  val compressedDateMarch12th2010 = "....XXXX.X..XX.."
  val compressedDateEnd = "X..X.XX........."

  fun assertCorrectBinaryString(binaryString: CharSequence, expectedNumber: String) {
    val binary = BinaryUtil.buildBitArrayFromStringWithoutSpaces(binaryString)
    val decoder = AbstractExpandedDecoder.createDecoder(binary)
    val result = decoder.parseInformation()
    assertEquals(expectedNumber, result)
  }
}
