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

package io.github.yuroyami.kiteqr.multi

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.MultiFormatReader
import io.github.yuroyami.kiteqr.TestFiles
import io.github.yuroyami.kiteqr.common.AbstractBlackBoxTest
import io.github.yuroyami.kiteqr.common.HybridBinarizer
import kotlin.test.*

/**
 * Tests [MultipleBarcodeReader].
 */
class MultiTest {

  @Test
  fun testMulti() {
    if (!TestFiles.available) {
      return
    }
    // Very basic test for now
    val testImage = AbstractBlackBoxTest.buildTestBase("src/test/resources/blackbox/multi-1") + "/1.png"
    val image = TestFiles.readImage(testImage)
    val source = AbstractBlackBoxTest.luminanceSource(image)
    val bitmap = BinaryBitmap(HybridBinarizer(source))

    val reader = GenericMultipleBarcodeReader(MultiFormatReader())
    val results = reader.decodeMultiple(bitmap)
    assertNotNull(results)
    assertEquals(2, results.size)

    assertEquals("031415926531", results[0].getText())
    assertEquals(BarcodeFormat.UPC_A, results[0].getBarcodeFormat())

    assertEquals("www.airtable.com/jobs", results[1].getText())
    assertEquals(BarcodeFormat.QR_CODE, results[1].getBarcodeFormat())
  }

}
