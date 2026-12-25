/*
 * Copyright 2008 ZXing authors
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

package io.github.yuroyami.kiteqr.datamatrix.decoder

import io.github.yuroyami.kiteqr.FormatException
import kotlin.test.*

/**
 * @author bbrown@google.com (Brian Brown)
 */
class DecodedBitStreamParserTest {

  @Test
  fun testAsciiStandardDecode() {
    // ASCII characters 0-127 are encoded as the value + 1
    val bytes = byteArrayOf(('a' + 1).toByte(), ('b' + 1).toByte(), ('c' + 1).toByte(),
                    ('A' + 1).toByte(), ('B' + 1).toByte(), ('C' + 1).toByte())
    val decodedString = DecodedBitStreamParser.decode(bytes).getText()
    assertEquals("abcABC", decodedString)
  }

  @Test
  fun testAsciiDoubleDigitDecode() {
    // ASCII double digit (00 - 99) Numeric Value + 130
    val bytes = byteArrayOf(130.toByte(), (1 + 130).toByte(),
                    (98 + 130).toByte(), (99 + 130).toByte())
    val decodedString = DecodedBitStreamParser.decode(bytes).getText()
    assertEquals("00019899", decodedString)
  }
  
  @Test
  fun testBase256TruncatedLongLength() {
    assertFailsWith<FormatException> {
      // 231 latches to Base 256. The next byte unrandomizes to 250 at codeword position 2,
      // which signals a multi-byte length, but no further byte is present to read.
      val bytes = byteArrayOf(231.toByte(), 38.toByte())
      DecodedBitStreamParser.decode(bytes)
    }
  }

  // TODO(bbrown): Add test cases for each encoding type
  // TODO(bbrown): Add test cases for switching encoding types
}
