/*
 * Copyright 2009 ZXing authors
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

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.common.BitMatrixTest
import kotlin.test.*

/**
 * @author Ari Pollak
 */
class EAN8WriterTest {

  @Test
  fun testEncode() {
    val testStr = "0000001010001011010111101111010110111010101001110111001010001001011100101000000"
    val result = EAN8Writer().encode("96385074", BarcodeFormat.EAN_8, testStr.length, 0)
    assertEquals(testStr, BitMatrixTest.matrixToString(result))
  }

  @Test
  fun testAddChecksumAndEncode() {
    val testStr = "0000001010001011010111101111010110111010101001110111001010001001011100101000000"
    val result = EAN8Writer().encode("9638507", BarcodeFormat.EAN_8, testStr.length, 0)
    assertEquals(testStr, BitMatrixTest.matrixToString(result))
  }

  @Test
  fun testEncodeIllegalCharacters() {
    assertFailsWith<IllegalArgumentException> {
      EAN8Writer().encode("96385abc", BarcodeFormat.EAN_8, 0, 0)
    }
  }
}
