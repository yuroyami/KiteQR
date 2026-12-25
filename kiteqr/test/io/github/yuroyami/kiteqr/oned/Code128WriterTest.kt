/*
 * Copyright 2014 ZXing authors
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
import io.github.yuroyami.kiteqr.EncodeHintType
import io.github.yuroyami.kiteqr.Writer
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.BitMatrixTest
import kotlin.test.*

/**
 * Tests [Code128Writer].
 */
class Code128WriterTest {

  private val FNC1 = "11110101110"
  private val FNC2 = "11110101000"
  private val FNC3 = "10111100010"
  private val FNC4A = "11101011110"
  private val FNC4B = "10111101110"
  private val START_CODE_A = "11010000100"
  private val START_CODE_B = "11010010000"
  private val START_CODE_C = "11010011100"
  private val SWITCH_CODE_A = "11101011110"
  private val SWITCH_CODE_B = "10111101110"
  private val QUIET_SPACE = "00000"
  private val STOP = "1100011101011"
  private val LF = "10000110010"

  private val writer: Writer = Code128Writer()
  private val reader = Code128Reader()

  @Test
  fun testEncodeWithFunc3() {
    val toEncode = "\u00f3" + "123"
    val expected = QUIET_SPACE + START_CODE_B + FNC3 +
        // "1"            "2"             "3"            check digit 51
        "10011100110" + "11001110010" + "11001011100" + "11101000110" + STOP + QUIET_SPACE

    var result = encode(toEncode, false, "123")

    val actual = BitMatrixTest.matrixToString(result)
    assertEquals(expected, actual)

    val width = result.getWidth()
    result = encode(toEncode, true, "123")

    assertEquals(width, result.getWidth())
  }

  @Test
  fun testEncodeWithFunc2() {
    val toEncode = "\u00f2" + "123"
    val expected = QUIET_SPACE + START_CODE_B + FNC2 +
        // "1"            "2"             "3"             check digit 56
        "10011100110" + "11001110010" + "11001011100" + "11100010110" + STOP + QUIET_SPACE

    var result = encode(toEncode, false, "123")

    val actual = BitMatrixTest.matrixToString(result)
    assertEquals(expected, actual)

    val width = result.getWidth()
    result = encode(toEncode, true, "123")

    assertEquals(width, result.getWidth())
  }

  @Test
  fun testEncodeWithFunc1() {
    val toEncode = "\u00f1" + "123"
    val expected = QUIET_SPACE + START_CODE_C + FNC1 +
        // "12"                           "3"            check digit 92
        "10110011100" + SWITCH_CODE_B + "11001011100" + "10101111000" + STOP + QUIET_SPACE

    var result = encode(toEncode, false, "123")

    val actual = BitMatrixTest.matrixToString(result)
    assertEquals(expected, actual)

    val width = result.getWidth()
    result = encode(toEncode, true, "123")

    assertEquals(width, result.getWidth())
  }

  @Test
  fun testRoundtrip() {
    val toEncode = "\u00f1" + "10958" + "\u00f1" + "17160526"
    // Deviation: upstream drops the separator between two fields. KiteQR returns it (issue 101).
    val expected = "10958\u001D17160526"

    var encResult = encode(toEncode, false, expected)

    val width = encResult.getWidth()
    encResult = encode(toEncode, true, expected)
    //Compact encoding has one latch less and encodes as STARTA,FNC1,1,CODEC,09,58,FNC1,17,16,05,26
    assertEquals(width, encResult.getWidth() + 11)
  }

  @Test
  fun testLongCompact() {
    //test longest possible input
    val toEncode = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"
    encode(toEncode, true, toEncode)
  }

  @Test
  fun testShift() {
    //compare fast to compact
    val toEncode = "a\na\na\na\na\na\na\na\na\na\na\na\na\na\na\na\na\na\na\na\na\na\na\na\n"
    var result = encode(toEncode, false, toEncode)

    val width = result.getWidth()
    result = encode(toEncode, true, toEncode)

    //big difference since the fast algoritm doesn't make use of SHIFT
    assertEquals(width, result.getWidth() + 253)
  }

  @Test
  fun testDigitMixCompaction() {
    //compare fast to compact
    val toEncode = "A1A12A123A1234A12345AA1AA12AA123AA1234AA1235"
    var result = encode(toEncode, false, toEncode)

    val width = result.getWidth()
    result = encode(toEncode, true, toEncode)

    //very good, no difference
    assertEquals(width, result.getWidth())
  }

  @Test
  fun testCompaction1() {
    //compare fast to compact
    val toEncode = "AAAAAAAAAAA12AAAAAAAAA"
    var result = encode(toEncode, false, toEncode)

    val width = result.getWidth()
    result = encode(toEncode, true, toEncode)

    //very good, no difference
    assertEquals(width, result.getWidth())
  }

  @Test
  fun testCompaction2() {
    //compare fast to compact
    val toEncode = "AAAAAAAAAAA1212aaaaaaaaa"
    var result = encode(toEncode, false, toEncode)

    val width = result.getWidth()
    result = encode(toEncode, true, toEncode)

    //very good, no difference
    assertEquals(width, result.getWidth())
  }

  @Test
  fun testEncodeWithFunc4() {
    val toEncode = "\u00f4" + "123"
    val expected = QUIET_SPACE + START_CODE_B + FNC4B +
        // "1"            "2"             "3"            check digit 59
        "10011100110" + "11001110010" + "11001011100" + "11100011010" + STOP + QUIET_SPACE

    var result = encode(toEncode, false, null)

    val actual = BitMatrixTest.matrixToString(result)
    assertEquals(expected, actual)

    val width = result.getWidth()
    result = encode(toEncode, true, null)
    assertEquals(width, result.getWidth())
  }

  @Test
  fun testEncodeWithFncsAndNumberInCodesetA() {
    val toEncode = "\n" + "\u00f1" + "\u00f4" + "1" + "\n"

    val expected = QUIET_SPACE + START_CODE_A + LF + FNC1 + FNC4A +
        "10011100110" + LF + "10101111000" + STOP + QUIET_SPACE

    var result = encode(toEncode, false, null)

    val actual = BitMatrixTest.matrixToString(result)

    assertEquals(expected, actual)

    val width = result.getWidth()
    result = encode(toEncode, true, null)
    assertEquals(width, result.getWidth())
  }

  @Test
  fun testEncodeSwitchBetweenCodesetsAAndB() {
    // start with A switch to B and back to A
    testEncode("\u0000ABab\u0010", QUIET_SPACE + START_CODE_A +
        // "\0"            "A"             "B"             Switch to B     "a"             "b"
        "10100001100" + "10100011000" + "10001011000" + SWITCH_CODE_B + "10010110000" + "10010000110" +
        // Switch to A    "\u0010"        check digit
        SWITCH_CODE_A + "10100111100" + "11001110100" + STOP + QUIET_SPACE)

    // start with B switch to A and back to B
    // the compact encoder encodes this shorter as STARTB,a,b,SHIFT,NUL,a,b
    testEncode("ab\u0000ab", QUIET_SPACE + START_CODE_B +
        //  "a"             "b"            Switch to A     "\0"           Switch to B
        "10010110000" + "10010000110" + SWITCH_CODE_A + "10100001100" + SWITCH_CODE_B +
        //  "a"             "b"            check digit
        "10010110000" + "10010000110" + "11010001110" + STOP + QUIET_SPACE)
  }

  private fun testEncode(toEncode: String, expected: String) {
    var result = encode(toEncode, false, toEncode)
    val actual = BitMatrixTest.matrixToString(result)
    assertEquals(expected, actual, toEncode)

    val width = result.getWidth()
    result = encode(toEncode, true, toEncode)
    assertTrue(result.getWidth() <= width)

  }

  @Test
  fun testEncodeWithForcedCodeSetFailureCodeSetABadCharacter() {
    assertFailsWith<IllegalArgumentException> {
      // Lower case characters should not be accepted when the code set is forced to A.
      val toEncode = "ASDFx0123"

      val hints = HashMap<EncodeHintType, Any>()
      hints.put(EncodeHintType.FORCE_CODE_SET, "A")
      writer.encode(toEncode, BarcodeFormat.CODE_128, 0, 0, hints)
    }
  }

  @Test
  fun testEncodeWithForcedCodeSetFailureCodeSetBBadCharacter() {
    assertFailsWith<IllegalArgumentException> {
      val toEncode = "ASdf\u000123" // \0 (ascii value 0)
      // Characters with ASCII value below 32 should not be accepted when the code set is forced to B.

      val hints = HashMap<EncodeHintType, Any>()
      hints.put(EncodeHintType.FORCE_CODE_SET, "B")
      writer.encode(toEncode, BarcodeFormat.CODE_128, 0, 0, hints)
    }
  }

  @Test
  fun testEncodeWithForcedCodeSetFailureCodeSetCBadCharactersNonNum() {
    assertFailsWith<IllegalArgumentException> {
      val toEncode = "123a5678"
      // Non-digit characters should not be accepted when the code set is forced to C.

      val hints = HashMap<EncodeHintType, Any>()
      hints.put(EncodeHintType.FORCE_CODE_SET, "C")
      writer.encode(toEncode, BarcodeFormat.CODE_128, 0, 0, hints)
    }
  }

  @Test
  fun testEncodeWithForcedCodeSetFailureCodeSetCBadCharactersFncCode() {
    assertFailsWith<IllegalArgumentException> {
      val toEncode = "123\u00f2a678"
      // Function codes other than 1 should not be accepted when the code set is forced to C.

      val hints = HashMap<EncodeHintType, Any>()
      hints.put(EncodeHintType.FORCE_CODE_SET, "C")
      writer.encode(toEncode, BarcodeFormat.CODE_128, 0, 0, hints)
    }
  }

  @Test
  fun testEncodeWithForcedCodeSetFailureCodeSetCWrongAmountOfDigits() {
    assertFailsWith<IllegalArgumentException> {
      val toEncode = "123456789"
      // An uneven amount of digits should not be accepted when the code set is forced to C.

      val hints = HashMap<EncodeHintType, Any>()
      hints.put(EncodeHintType.FORCE_CODE_SET, "C")
      writer.encode(toEncode, BarcodeFormat.CODE_128, 0, 0, hints)
    }
  }

  @Test
  fun testEncodeWithForcedCodeSetFailureCodeSetA() {
    val toEncode = "AB123"
    //                          would default to B   "A"             "B"             "1"
    val expected = QUIET_SPACE + START_CODE_A + "10100011000" + "10001011000" + "10011100110" +
        // "2"             "3"           check digit 10
        "11001110010" + "11001011100" + "11001000100" + STOP + QUIET_SPACE

    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.FORCE_CODE_SET, "A")
    val result = writer.encode(toEncode, BarcodeFormat.CODE_128, 0, 0, hints)

    val actual = BitMatrixTest.matrixToString(result)
    assertEquals(expected, actual)
  }

  @Test
  fun testEncodeWithForcedCodeSetFailureCodeSetB() {
    val toEncode = "1234"
    //                          would default to C   "1"             "2"             "3"
    val expected = QUIET_SPACE + START_CODE_B + "10011100110" + "11001110010" + "11001011100" +
        // "4"           check digit 88
        "11001001110" + "11110010010" + STOP + QUIET_SPACE

    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.FORCE_CODE_SET, "B")
    val result = writer.encode(toEncode, BarcodeFormat.CODE_128, 0, 0, hints)

    val actual = BitMatrixTest.matrixToString(result)
    assertEquals(expected, actual)
  }

  private fun encode(toEncode: String, compact: Boolean, expectedLoopback: String?): BitMatrix {
    val hints = HashMap<EncodeHintType, Any>()
    if (compact) {
      hints.put(EncodeHintType.CODE128_COMPACT, true)
    }
    val encResult = writer.encode(toEncode, BarcodeFormat.CODE_128, 0, 0, hints)
    if (expectedLoopback != null) {
      val row = encResult.getRow(0, null)
      val rtResult = reader.decodeRow(0, row, null)
      val actual = rtResult.getText()
      assertEquals(expectedLoopback, actual)
    }
    if (compact) {
      //check that what is encoded compactly yields the same on loopback as what was encoded fast.
      var row = encResult.getRow(0, null)
      var rtResult = reader.decodeRow(0, row, null)
      val actual = rtResult.getText()
      val encResultFast = writer.encode(toEncode, BarcodeFormat.CODE_128, 0, 0)
      row = encResultFast.getRow(0, null)
      rtResult = reader.decodeRow(0, row, null)
      assertEquals(rtResult.getText(), actual)
    }
    return encResult
  }
}
