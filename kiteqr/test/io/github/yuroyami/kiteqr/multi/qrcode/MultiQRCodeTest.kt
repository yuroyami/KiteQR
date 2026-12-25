/*
 * Copyright 2016 ZXing authors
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

package io.github.yuroyami.kiteqr.multi.qrcode

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.TestFiles
import io.github.yuroyami.kiteqr.common.AbstractBlackBoxTest
import io.github.yuroyami.kiteqr.common.HybridBinarizer
import kotlin.test.*

/**
 * Tests [QRCodeMultiReader].
 */
class MultiQRCodeTest {

  @Test
  fun testMultiQRCodes() {
    if (!TestFiles.available) {
      return
    }
    // Very basic test for now
    val testImage = AbstractBlackBoxTest.buildTestBase("src/test/resources/blackbox/multi-qrcode-1") + "/1.png"
    val image = TestFiles.readImage(testImage)
    val source = AbstractBlackBoxTest.luminanceSource(image)
    val bitmap = BinaryBitmap(HybridBinarizer(source))

    val reader = QRCodeMultiReader()
    val results = reader.decodeMultiple(bitmap)
    assertNotNull(results)
    assertEquals(4, results.size)

    val barcodeContents = HashSet<String>()
    for (result in results) {
      barcodeContents.add(result.getText()!!)
      assertEquals(BarcodeFormat.QR_CODE, result.getBarcodeFormat())
      assertNotNull(result.getResultMetadata())
    }
    val expectedContents = HashSet<String>()
    expectedContents.add("You earned the class a 5 MINUTE DANCE PARTY!!  Awesome!  Way to go!  Let's boogie!")
    expectedContents.add("You earned the class 5 EXTRA MINUTES OF RECESS!!  Fabulous!!  Way to go!!")
    expectedContents.add(
        "You get to SIT AT MRS. SIGMON'S DESK FOR A DAY!!  Awesome!!  Way to go!! Guess I better clean up! :)")
    expectedContents.add("You get to CREATE OUR JOURNAL PROMPT FOR THE DAY!  Yay!  Way to go!  ")
    assertEquals(expectedContents, barcodeContents)
  }

  @Test
  fun testProcessStructuredAppend() {
    val sa1 = Result("SA1", byteArrayOf(), arrayOf(), BarcodeFormat.QR_CODE)
    val sa2 = Result("SA2", byteArrayOf(), arrayOf(), BarcodeFormat.QR_CODE)
    val sa3 = Result("SA3", byteArrayOf(), arrayOf(), BarcodeFormat.QR_CODE)
    sa1.putMetadata(ResultMetadataType.STRUCTURED_APPEND_SEQUENCE, 2)
    sa1.putMetadata(ResultMetadataType.ERROR_CORRECTION_LEVEL, "L")
    sa2.putMetadata(ResultMetadataType.STRUCTURED_APPEND_SEQUENCE, (1 shl 4) + 2)
    sa2.putMetadata(ResultMetadataType.ERROR_CORRECTION_LEVEL, "L")
    sa3.putMetadata(ResultMetadataType.STRUCTURED_APPEND_SEQUENCE, (2 shl 4) + 2)
    sa3.putMetadata(ResultMetadataType.ERROR_CORRECTION_LEVEL, "L")

    val nsa = Result("NotSA", byteArrayOf(), arrayOf(), BarcodeFormat.QR_CODE)
    nsa.putMetadata(ResultMetadataType.ERROR_CORRECTION_LEVEL, "L")

    val inputs = mutableListOf(sa3, sa1, nsa, sa2)

    val results: List<Result> = QRCodeMultiReader.processStructuredAppend(inputs)
    assertNotNull(results)
    assertEquals(2, results.size)

    val barcodeContents = HashSet<String>()
    for (result in results) {
      barcodeContents.add(result.getText()!!)
    }
    val expectedContents = HashSet<String>()
    expectedContents.add("SA1SA2SA3")
    expectedContents.add("NotSA")
    assertEquals(expectedContents, barcodeContents)
  }
}
