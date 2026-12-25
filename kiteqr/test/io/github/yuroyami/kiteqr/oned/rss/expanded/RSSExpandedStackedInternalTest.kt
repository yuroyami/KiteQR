/*
 * Copyright (C) 2012 ZXing authors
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

package io.github.yuroyami.kiteqr.oned.rss.expanded

import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.TestFiles
import kotlin.test.*

/**
 * Tests [RSSExpandedReader] handling of stacked RSS barcodes.
 */
class RSSExpandedStackedInternalTest {

  @Test
  fun testDecodingRowByRow() {
    if (!TestFiles.available) {
      return
    }
    val rssExpandedReader = RSSExpandedReader()

    val binaryMap = TestCaseUtil.getBinaryBitmap("src/test/resources/blackbox/rssexpandedstacked-2/1000.png")

    val firstRowNumber = binaryMap.getHeight() / 3
    val firstRow = binaryMap.getBlackRow(firstRowNumber, null)
    try {
      rssExpandedReader.decodeRow2pairs(firstRowNumber, firstRow)
      fail("NotFoundException expected")
    } catch (nfe: NotFoundException) {
      // ok
    }

    assertEquals(1, rssExpandedReader.getRows().size)
    val firstExpandedRow = rssExpandedReader.getRows().get(0)
    assertEquals(firstRowNumber, firstExpandedRow.getRowNumber())

    assertEquals(2, firstExpandedRow.getPairs().size)

    firstExpandedRow.getPairs().get(1).getFinderPattern()!!.getStartEnd()[1] = 0

    val secondRowNumber = 2 * binaryMap.getHeight() / 3
    val secondRow = binaryMap.getBlackRow(secondRowNumber, null)
    secondRow.reverse()

    val totalPairs: List<ExpandedPair> = rssExpandedReader.decodeRow2pairs(secondRowNumber, secondRow)

    val result = RSSExpandedReader.constructResult(totalPairs)
    assertEquals("(01)98898765432106(3202)012345(15)991231", result.getText())
  }

  @Test
  fun testCompleteDecode() {
    if (!TestFiles.available) {
      return
    }
    val rssExpandedReader = RSSExpandedReader()

    val binaryMap = TestCaseUtil.getBinaryBitmap("src/test/resources/blackbox/rssexpandedstacked-2/1000.png")

    val result = rssExpandedReader.decode(binaryMap)
    assertEquals("(01)98898765432106(3202)012345(15)991231", result.getText())
  }

}
