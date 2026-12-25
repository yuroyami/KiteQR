/*
 * Copyright 2024 ZXing authors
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

package io.github.yuroyami.kiteqr.maxicode.decoder

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.test.*

/**
 * Tests [Decoder].
 */
class DecoderTest {

  @Test
  fun testOversizedMatrix() {
    // A matrix larger than the 30x33 MaxiCode size must be rejected as a format error,
    // not indexed past the fixed bit-number table.
    val bits = BitMatrix(40, 40)
    for (y in 0 until 40) {
      for (x in 0 until 40) {
        if (((x * 7 + y * 13) and 1) == 0) {
          bits.set(x, y)
        }
      }
    }
    try {
      Decoder().decode(bits)
      fail("Expected FormatException")
    } catch (expected: FormatException) {
      // good
    }
  }

  @Test
  fun testStructuredCarrierMessageLocaleIndependent() {
    // Mode 2 prepends a numeric postcode, country code and service class. These must decode to
    // Latin digits regardless of the JVM default locale (e.g. Arabic-Indic digits otherwise).
    val datawords = ByteArray(94)
    // The original switches the default locale of the JVM. Common code has none to switch.
    val result = DecodedBitStreamParser.decode(datawords, 2)
    assertTrue(result.getText()!!.startsWith("0"))
  }

  @Test
  fun testTruncatedStructuredCarrierMessageHeader() {
    // A mode 2/3 secondary message that starts with the structured append header "[)>RS01GS"
    // but is shorter than the 9 characters the postcode/country/service splice assumes must be
    // rejected as a format error, not insert past the end of the buffer.
    val datawords = ByteArray(94)
    // SHIFTB '[' ')' SHIFTB '>' RS '0' '1' GS -> decodes to exactly "[)>01" (7 chars)
    val message = intArrayOf(59, 42, 41, 59, 40, 30, 48, 49, 29)
    for (i in 0 until message.size) {
      datawords[10 + i] = message[i].toByte()
    }
    for (i in 10 + message.size until datawords.size) {
      datawords[i] = 33 // PAD, trimmed off the decoded message
    }
    try {
      DecodedBitStreamParser.decode(datawords, 2)
      fail("Expected FormatException")
    } catch (expected: FormatException) {
      // good
    }
  }

  @Test
  fun testWrongDimensions() {
    for (wh in arrayOf(intArrayOf(31, 33), intArrayOf(30, 34), intArrayOf(29, 33), intArrayOf(30, 32))) {
      try {
        Decoder().decode(BitMatrix(wh[0], wh[1]))
        fail("Expected FormatException for " + wh[0] + "x" + wh[1])
      } catch (expected: FormatException) {
        // good
      }
    }
  }

}
