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

package io.github.yuroyami.kiteqr.oned.rss.expanded

import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.TestFiles
import io.github.yuroyami.kiteqr.common.AbstractBlackBoxTest
import io.github.yuroyami.kiteqr.common.GlobalHistogramBinarizer
import io.github.yuroyami.kiteqr.oned.rss.FinderPattern
import io.github.yuroyami.kiteqr.render.PngImage
import kotlin.test.*

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 * @author Eduardo Castillejo, University of Deusto (eduardo.castillejo@deusto.es)
 */
class RSSExpandedInternalTest {

  @Test
  fun testFindFinderPatterns() {
    if (!TestFiles.available) {
      return
    }
    val image = readImage("2.png")
    val binaryMap = BinaryBitmap(GlobalHistogramBinarizer(AbstractBlackBoxTest.luminanceSource(image)))
    val rowNumber = binaryMap.getHeight() / 2
    val row = binaryMap.getBlackRow(rowNumber, null)
    val previousPairs = ArrayList<ExpandedPair>()

    val rssExpandedReader = RSSExpandedReader()
    val pair1 = rssExpandedReader.retrieveNextPair(row, previousPairs, rowNumber)
    previousPairs.add(pair1)
    var finderPattern = pair1.getFinderPattern()
    assertNotNull(finderPattern)
    assertEquals(0, finderPattern.getValue())

    val pair2 = rssExpandedReader.retrieveNextPair(row, previousPairs, rowNumber)
    previousPairs.add(pair2)
    finderPattern = pair2.getFinderPattern()
    assertNotNull(finderPattern)
    assertEquals(1, finderPattern.getValue())

    val pair3 = rssExpandedReader.retrieveNextPair(row, previousPairs, rowNumber)
    previousPairs.add(pair3)
    finderPattern = pair3.getFinderPattern()
    assertNotNull(finderPattern)
    assertEquals(1, finderPattern.getValue())

    try {
      rssExpandedReader.retrieveNextPair(row, previousPairs, rowNumber)
      //   the previous was the last pair
      fail("NotFoundException expected")
    } catch (nfe: NotFoundException) {
      // ok
    }
  }

  @Test
  fun testRetrieveNextPairPatterns() {
    if (!TestFiles.available) {
      return
    }
    val image = readImage("3.png")
    val binaryMap = BinaryBitmap(GlobalHistogramBinarizer(AbstractBlackBoxTest.luminanceSource(image)))
    val rowNumber = binaryMap.getHeight() / 2
    val row = binaryMap.getBlackRow(rowNumber, null)
    val previousPairs = ArrayList<ExpandedPair>()

    val rssExpandedReader = RSSExpandedReader()
    val pair1 = rssExpandedReader.retrieveNextPair(row, previousPairs, rowNumber)
    previousPairs.add(pair1)
    var finderPattern = pair1.getFinderPattern()
    assertNotNull(finderPattern)
    assertEquals(0, finderPattern.getValue())

    val pair2 = rssExpandedReader.retrieveNextPair(row, previousPairs, rowNumber)
    previousPairs.add(pair2)
    finderPattern = pair2.getFinderPattern()
    assertNotNull(finderPattern)
    assertEquals(0, finderPattern.getValue())
  }

  @Test
  fun testDecodeCheckCharacter() {
    if (!TestFiles.available) {
      return
    }
    val image = readImage("3.png")
    val binaryMap = BinaryBitmap(GlobalHistogramBinarizer(AbstractBlackBoxTest.luminanceSource(image)))
    val row = binaryMap.getBlackRow(binaryMap.getHeight() / 2, null)

    val startEnd = intArrayOf(145, 243) //image pixels where the A1 pattern starts (at 124) and ends (at 214)
    val value = 0 // A
    val finderPatternA1 = FinderPattern(value, startEnd, startEnd[0], startEnd[1], image.height / 2)
    //{1, 8, 4, 1, 1};
    val rssExpandedReader = RSSExpandedReader()
    val dataCharacter = rssExpandedReader.decodeDataCharacter(row, finderPatternA1, true, true)

    assertEquals(98, dataCharacter.getValue())
  }

  @Test
  fun testDecodeDataCharacter() {
    if (!TestFiles.available) {
      return
    }
    val image = readImage("3.png")
    val binaryMap = BinaryBitmap(GlobalHistogramBinarizer(AbstractBlackBoxTest.luminanceSource(image)))
    val row = binaryMap.getBlackRow(binaryMap.getHeight() / 2, null)

    val startEnd = intArrayOf(145, 243) //image pixels where the A1 pattern starts (at 124) and ends (at 214)
    val value = 0 // A
    val finderPatternA1 = FinderPattern(value, startEnd, startEnd[0], startEnd[1], image.height / 2)
    //{1, 8, 4, 1, 1};
    val rssExpandedReader = RSSExpandedReader()
    val dataCharacter = rssExpandedReader.decodeDataCharacter(row, finderPatternA1, true, false)

    assertEquals(19, dataCharacter.getValue())
    assertEquals(1007, dataCharacter.getChecksumPortion())
  }

  private fun readImage(fileName: String): PngImage {
    val path = AbstractBlackBoxTest.buildTestBase("src/test/resources/blackbox/rssexpanded-1") + "/" + fileName
    return TestFiles.readImage(path)
  }

}
