/*
 * Copyright 2011 ZXing authors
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
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.BitMatrixTest
import kotlin.test.*

/**
 * @author dsbnatut@gmail.com (Kazuki Nishiura)
 * @author Sean Owen
 */
class CodaBarWriterTest {

  @Test
  fun testEncode() {
    doTest("B515-3/B",
           "00000" +
           "1001001011" + "0110101001" + "0101011001" + "0110101001" + "0101001101" +
           "0110010101" + "01101101011" + "01001001011" +
           "00000")
  }

  @Test
  fun testEncode2() {
    doTest("T123T",
           "00000" +
           "1011001001" + "0101011001" + "0101001011" + "0110010101" + "01011001001" +
           "00000")
  }

  @Test
  fun testAltStartEnd() {
    assertEquals(encode("T123456789-\$T"), encode("A123456789-\$A"))
  }

  private fun doTest(input: String, expected: CharSequence) {
    val result = encode(input)
    assertEquals(expected, BitMatrixTest.matrixToString(result))
  }

  private fun encode(input: String): BitMatrix {
    return CodaBarWriter().encode(input, BarcodeFormat.CODABAR, 0, 0)
  }

}
