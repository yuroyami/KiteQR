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
 *
 * This software consists of contributions made by many individuals,
 * listed below:
 *
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 * @author Eduardo Castillejo, University of Deusto (eduardo.castillejo@deusto.es)
 *
 * These authors would like to acknowledge the Spanish Ministry of Industry,
 * Tourism and Trade, for the support in the project TSI020301-2008-2
 * "PIRAmIDE: Personalizable Interactions with Resources on AmI-enabled
 * Mobile Dynamic Environments", leaded by Treelogic
 * ( http://www.treelogic.com/ ):
 *
 *   http://www.piramidepse.com/
 *
 */

package io.github.yuroyami.kiteqr.oned.rss.expanded

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.ReaderException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.TestFiles
import io.github.yuroyami.kiteqr.client.result.ExpandedProductParsedResult
import io.github.yuroyami.kiteqr.client.result.ResultParser
import io.github.yuroyami.kiteqr.common.AbstractBlackBoxTest
import io.github.yuroyami.kiteqr.common.GlobalHistogramBinarizer
import kotlin.test.*

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 * @author Eduardo Castillejo, University of Deusto (eduardo.castillejo@deusto.es)
 */
class RSSExpandedImage2resultTest {

  @Test
  fun testDecodeRow2result2() {
    // (01)90012345678908(3103)001750
    val expected =
        ExpandedProductParsedResult("(01)90012345678908(3103)001750",
                                        "90012345678908",
                                        null, null, null, null, null, null,
                                        "001750",
                                        ExpandedProductParsedResult.KILOGRAM,
                                        "3", null, null, null, HashMap())

    assertCorrectImage2result("2.png", expected)
  }

  private fun assertCorrectImage2result(fileName: String, expected: ExpandedProductParsedResult) {
    if (!TestFiles.available) {
      return
    }
    val path = AbstractBlackBoxTest.buildTestBase("src/test/resources/blackbox/rssexpanded-1") + "/" + fileName

    val image = TestFiles.readImage(path)
    val binaryMap = BinaryBitmap(GlobalHistogramBinarizer(AbstractBlackBoxTest.luminanceSource(image)))
    val rowNumber = binaryMap.getHeight() / 2
    val row = binaryMap.getBlackRow(rowNumber, null)

    var theResult: Result
    try {
      val rssExpandedReader = RSSExpandedReader()
      theResult = rssExpandedReader.decodeRow(rowNumber, row, null)
    } catch (re: ReaderException) {
      fail(re.toString())
      return
    }

    assertSame(BarcodeFormat.RSS_EXPANDED, theResult.getBarcodeFormat())

    val result = ResultParser.parseResult(theResult)

    assertEquals(expected, result)
  }

}
