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

package io.github.yuroyami.kiteqr.qrcode.encoder

import io.github.yuroyami.kiteqr.EncodeHintType
import io.github.yuroyami.kiteqr.WriterException
import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.common.StringUtils
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.qrcode.decoder.Decoder
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel
import io.github.yuroyami.kiteqr.qrcode.decoder.Mode
import io.github.yuroyami.kiteqr.qrcode.decoder.Version
import io.github.yuroyami.kiteqr.toBytes
import kotlin.test.*

/**
 * @author satorux@google.com (Satoru Takabayashi) - creator
 * @author mysen@google.com (Chris Mysen) - ported from C++
 */
class EncoderTest {

  @Test
  fun testGetAlphanumericCode() {
    // The first ten code points are numbers.
    for (i in 0 until 10) {
      assertEquals(i, Encoder.getAlphanumericCode('0'.code + i))
    }

    // The next 26 code points are capital alphabet letters.
    for (i in 10 until 36) {
      assertEquals(i, Encoder.getAlphanumericCode('A'.code + i - 10))
    }

    // Others are symbol letters
    assertEquals(36, Encoder.getAlphanumericCode(' '.code))
    assertEquals(37, Encoder.getAlphanumericCode('$'.code))
    assertEquals(38, Encoder.getAlphanumericCode('%'.code))
    assertEquals(39, Encoder.getAlphanumericCode('*'.code))
    assertEquals(40, Encoder.getAlphanumericCode('+'.code))
    assertEquals(41, Encoder.getAlphanumericCode('-'.code))
    assertEquals(42, Encoder.getAlphanumericCode('.'.code))
    assertEquals(43, Encoder.getAlphanumericCode('/'.code))
    assertEquals(44, Encoder.getAlphanumericCode(':'.code))

    // Should return -1 for other letters;
    assertEquals(-1, Encoder.getAlphanumericCode('a'.code))
    assertEquals(-1, Encoder.getAlphanumericCode('#'.code))
    assertEquals(-1, Encoder.getAlphanumericCode('\u0000'.code))
  }

  @Test
  fun testChooseMode() {
    // Numeric mode.
    assertSame(Mode.NUMERIC, Encoder.chooseMode("0"))
    assertSame(Mode.NUMERIC, Encoder.chooseMode("0123456789"))
    // Alphanumeric mode.
    assertSame(Mode.ALPHANUMERIC, Encoder.chooseMode("A"))
    assertSame(Mode.ALPHANUMERIC,
               Encoder.chooseMode("0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ \$%*+-./:"))
    // 8-bit byte mode.
    assertSame(Mode.BYTE, Encoder.chooseMode("a"))
    assertSame(Mode.BYTE, Encoder.chooseMode("#"))
    assertSame(Mode.BYTE, Encoder.chooseMode(""))
    // Kanji mode.  We used to use MODE_KANJI for these, but we stopped
    // doing that as we cannot distinguish Shift_JIS from other encodings
    // from data bytes alone.  See also comments in qrcode_encoder.h.

    // AIUE in Hiragana in Shift_JIS
    assertSame(Mode.BYTE,
               Encoder.chooseMode(shiftJISString(bytes(0x8, 0xa, 0x8, 0xa, 0x8, 0xa, 0x8, 0xa6))))

    // Nihon in Kanji in Shift_JIS.
    assertSame(Mode.BYTE, Encoder.chooseMode(shiftJISString(bytes(0x9, 0xf, 0x9, 0x7b))))

    // Sou-Utsu-Byou in Kanji in Shift_JIS.
    assertSame(Mode.BYTE, Encoder.chooseMode(shiftJISString(bytes(0xe, 0x4, 0x9, 0x5, 0x9, 0x61))))
  }

  @Test
  fun testEncode() {
    val qrCode = Encoder.encode("ABCDEF", ErrorCorrectionLevel.H)
    val expected = "<<\n" +
        " mode: ALPHANUMERIC\n" +
        " ecLevel: H\n" +
        " version: 1\n" +
        " maskPattern: 0\n" +
        " matrix:\n" +
        " 1 1 1 1 1 1 1 0 1 1 1 1 0 0 1 1 1 1 1 1 1\n" +
        " 1 0 0 0 0 0 1 0 0 1 1 1 0 0 1 0 0 0 0 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 0 1 1 0 1 0 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 1 1 1 0 1 0 1 0 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 1 1 0 0 1 0 1 1 1 0 1\n" +
        " 1 0 0 0 0 0 1 0 0 1 0 0 0 0 1 0 0 0 0 0 1\n" +
        " 1 1 1 1 1 1 1 0 1 0 1 0 1 0 1 1 1 1 1 1 1\n" +
        " 0 0 0 0 0 0 0 0 0 0 1 0 1 0 0 0 0 0 0 0 0\n" +
        " 0 0 1 0 1 1 1 0 1 1 0 0 1 1 0 0 0 1 0 0 1\n" +
        " 1 0 1 1 1 0 0 1 0 0 0 1 0 1 0 0 0 0 0 0 0\n" +
        " 0 0 1 1 0 0 1 0 1 0 0 0 1 0 1 0 1 0 1 1 0\n" +
        " 1 1 0 1 0 1 0 1 1 1 0 1 0 1 0 0 0 0 0 1 0\n" +
        " 0 0 1 1 0 1 1 1 1 0 0 0 1 0 1 0 1 1 1 1 0\n" +
        " 0 0 0 0 0 0 0 0 1 0 0 1 1 1 0 1 0 1 0 0 0\n" +
        " 1 1 1 1 1 1 1 0 0 0 1 0 1 0 1 1 0 0 0 0 1\n" +
        " 1 0 0 0 0 0 1 0 1 1 1 1 0 1 0 1 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 1 0 1 1 0 1 0 1 0 0 0 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 1 0 1 1 1 1 0 1 0 1 0\n" +
        " 1 0 1 1 1 0 1 0 1 0 0 0 1 0 1 0 1 1 1 0 1\n" +
        " 1 0 0 0 0 0 1 0 0 1 1 0 1 1 0 1 0 0 0 1 1\n" +
        " 1 1 1 1 1 1 1 0 0 0 0 0 0 0 0 0 1 0 1 0 1\n" +
        ">>\n"
    assertEquals(expected, qrCode.toString())
  }

  @Test
  fun testEncodeWithVersion() {
    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.QR_VERSION, 7)
    val qrCode = Encoder.encode("ABCDEF", ErrorCorrectionLevel.H, hints)
    assertTrue(qrCode.toString().contains(" version: 7\n"))
  }

  @Test
  fun testEncodeWithVersionTooSmall() {
    assertFailsWith<WriterException> {
      val hints = HashMap<EncodeHintType, Any>()
      hints.put(EncodeHintType.QR_VERSION, 3)
      Encoder.encode("THISMESSAGEISTOOLONGFORAQRCODEVERSION3", ErrorCorrectionLevel.H, hints)
    }
  }

  @Test
  fun testSimpleUTF8ECI() {
    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.CHARACTER_SET, "UTF8")
    val qrCode = Encoder.encode("hello", ErrorCorrectionLevel.H, hints)
    val expected = "<<\n" +
        " mode: BYTE\n" +
        " ecLevel: H\n" +
        " version: 1\n" +
        " maskPattern: 3\n" +
        " matrix:\n" +
        " 1 1 1 1 1 1 1 0 0 0 0 0 0 0 1 1 1 1 1 1 1\n" +
        " 1 0 0 0 0 0 1 0 0 0 1 0 1 0 1 0 0 0 0 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 0 1 0 0 1 0 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 1 0 1 0 1 0 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 1 0 1 0 1 0 1 0 1 1 1 0 1\n" +
        " 1 0 0 0 0 0 1 0 0 0 0 0 1 0 1 0 0 0 0 0 1\n" +
        " 1 1 1 1 1 1 1 0 1 0 1 0 1 0 1 1 1 1 1 1 1\n" +
        " 0 0 0 0 0 0 0 0 1 1 1 0 0 0 0 0 0 0 0 0 0\n" +
        " 0 0 1 1 0 0 1 1 1 1 0 0 0 1 1 0 1 0 0 0 0\n" +
        " 0 0 1 1 1 0 0 0 0 0 1 1 0 0 0 1 0 1 1 1 0\n" +
        " 0 1 0 1 0 1 1 1 0 1 0 1 0 0 0 0 0 1 1 1 1\n" +
        " 1 1 0 0 1 0 0 1 1 0 0 1 1 1 1 0 1 0 1 1 0\n" +
        " 0 0 0 0 1 0 1 1 1 1 0 0 0 0 0 1 0 0 1 0 0\n" +
        " 0 0 0 0 0 0 0 0 1 1 1 1 0 0 1 1 1 0 0 0 1\n" +
        " 1 1 1 1 1 1 1 0 1 1 1 0 1 0 1 1 0 0 1 0 0\n" +
        " 1 0 0 0 0 0 1 0 0 0 1 0 0 1 1 1 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 0 0 0 0 1 1 0 0 0 0 0\n" +
        " 1 0 1 1 1 0 1 0 1 1 1 0 1 0 0 0 1 1 0 0 0\n" +
        " 1 0 1 1 1 0 1 0 1 1 0 0 0 1 0 0 1 0 0 0 0\n" +
        " 1 0 0 0 0 0 1 0 0 0 0 1 1 0 1 0 1 0 1 1 0\n" +
        " 1 1 1 1 1 1 1 0 0 1 0 1 1 1 0 1 1 0 0 0 0\n" +
        ">>\n"
    assertEquals(expected, qrCode.toString())
  }

  @Test
  fun testEncodeKanjiMode() {
    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.CHARACTER_SET, "Shift_JIS")
    // Nihon in Kanji
    val qrCode = Encoder.encode("\u65e5\u672c", ErrorCorrectionLevel.M, hints)
    val expected = "<<\n" +
        " mode: KANJI\n" +
        " ecLevel: M\n" +
        " version: 1\n" +
        " maskPattern: 4\n" +
        " matrix:\n" +
        " 1 1 1 1 1 1 1 0 1 1 1 1 0 0 1 1 1 1 1 1 1\n" +
        " 1 0 0 0 0 0 1 0 0 0 0 1 1 0 1 0 0 0 0 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 0 1 0 0 0 1 0 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 1 0 1 0 1 0 1 0 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 1 1 0 1 1 0 1 0 1 1 1 0 1\n" +
        " 1 0 0 0 0 0 1 0 1 0 1 0 1 0 1 0 0 0 0 0 1\n" +
        " 1 1 1 1 1 1 1 0 1 0 1 0 1 0 1 1 1 1 1 1 1\n" +
        " 0 0 0 0 0 0 0 0 1 0 0 0 0 0 0 0 0 0 0 0 0\n" +
        " 1 0 0 0 1 0 1 1 1 0 0 0 1 1 1 1 1 1 0 0 1\n" +
        " 0 1 1 0 0 1 0 1 1 0 1 0 1 1 1 0 0 0 1 0 1\n" +
        " 1 1 1 1 0 1 1 1 0 0 1 0 1 1 0 0 0 0 1 1 1\n" +
        " 1 0 1 0 1 1 0 0 0 0 1 1 1 0 0 1 0 0 1 1 0\n" +
        " 0 0 1 0 1 1 1 1 1 1 1 1 0 0 1 1 1 1 0 1 1\n" +
        " 0 0 0 0 0 0 0 0 1 1 1 1 1 0 0 1 0 1 0 0 0\n" +
        " 1 1 1 1 1 1 1 0 1 1 0 1 0 0 1 1 1 1 1 1 0\n" +
        " 1 0 0 0 0 0 1 0 0 0 0 0 0 1 1 0 1 0 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 1 0 1 0 1 1 1 0 0 0 1 1 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 0 0 1 1 1 0 0 0 1 1 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 1 0 1 1 0 0 0 1 0 0 0\n" +
        " 1 0 0 0 0 0 1 0 0 0 1 1 1 0 0 1 0 1 0 0 0\n" +
        " 1 1 1 1 1 1 1 0 1 1 1 1 0 0 1 1 1 0 1 1 0\n" +
        ">>\n"
    assertEquals(expected, qrCode.toString())
  }

  @Test
  fun testEncodeShiftjisNumeric() {
    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.CHARACTER_SET, "Shift_JIS")
    val qrCode = Encoder.encode("0123", ErrorCorrectionLevel.M, hints)
    val expected = "<<\n" +
        " mode: NUMERIC\n" +
        " ecLevel: M\n" +
        " version: 1\n" +
        " maskPattern: 0\n" +
        " matrix:\n" +
        " 1 1 1 1 1 1 1 0 0 0 0 0 1 0 1 1 1 1 1 1 1\n" +
        " 1 0 0 0 0 0 1 0 1 1 0 1 0 0 1 0 0 0 0 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 1 0 0 0 1 0 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 0 1 0 0 0 1 0 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 1 0 1 1 1 0 1 0 1 1 1 0 1\n" +
        " 1 0 0 0 0 0 1 0 0 1 0 1 0 0 1 0 0 0 0 0 1\n" +
        " 1 1 1 1 1 1 1 0 1 0 1 0 1 0 1 1 1 1 1 1 1\n" +
        " 0 0 0 0 0 0 0 0 0 1 1 0 0 0 0 0 0 0 0 0 0\n" +
        " 1 0 1 0 1 0 1 0 0 0 0 0 1 0 0 0 1 0 0 1 0\n" +
        " 0 0 0 0 0 0 0 1 1 0 1 1 0 1 0 1 0 1 0 1 0\n" +
        " 0 1 0 1 0 1 1 1 1 0 0 1 0 1 1 1 0 1 0 1 0\n" +
        " 0 1 1 1 0 0 0 0 0 0 1 1 1 1 0 1 1 1 0 1 0\n" +
        " 0 0 0 1 1 1 1 1 1 1 1 1 0 1 1 1 0 0 1 0 1\n" +
        " 0 0 0 0 0 0 0 0 1 1 0 0 0 0 1 0 0 0 1 1 0\n" +
        " 1 1 1 1 1 1 1 0 0 1 0 0 1 0 0 0 1 0 0 0 1\n" +
        " 1 0 0 0 0 0 1 0 0 1 0 0 0 0 1 0 0 0 1 0 0\n" +
        " 1 0 1 1 1 0 1 0 1 1 0 0 1 0 1 0 1 0 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 1 1 0 1 0 1 0 1 0 1 0\n" +
        " 1 0 1 1 1 0 1 0 1 0 1 1 0 1 1 1 0 1 1 0 1\n" +
        " 1 0 0 0 0 0 1 0 0 0 1 1 1 1 0 1 1 1 0 0 0\n" +
        " 1 1 1 1 1 1 1 0 1 0 1 1 0 1 1 1 0 1 1 0 1\n" +
        ">>\n"
    assertEquals(expected, qrCode.toString())
  }

  @Test
  fun testEncodeGS1WithStringTypeHint() {
    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.GS1_FORMAT, "true")
    val qrCode = Encoder.encode("100001%11171218", ErrorCorrectionLevel.H, hints)
    verifyGS1EncodedData(qrCode)
  }

  @Test
  fun testEncodeGS1WithBooleanTypeHint() {
    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.GS1_FORMAT, true)
    val qrCode = Encoder.encode("100001%11171218", ErrorCorrectionLevel.H, hints)
    verifyGS1EncodedData(qrCode)
  }

  @Test
  fun testDoesNotEncodeGS1WhenBooleanTypeHintExplicitlyFalse() {
    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.GS1_FORMAT, false)
    val qrCode = Encoder.encode("ABCDEF", ErrorCorrectionLevel.H, hints)
    verifyNotGS1EncodedData(qrCode)
  }

  @Test
  fun testDoesNotEncodeGS1WhenStringTypeHintExplicitlyFalse() {
    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.GS1_FORMAT, "false")
    val qrCode = Encoder.encode("ABCDEF", ErrorCorrectionLevel.H, hints)
    verifyNotGS1EncodedData(qrCode)
  }

  @Test
  fun testGS1ModeHeaderWithECI() {
    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.CHARACTER_SET, "UTF8")
    hints.put(EncodeHintType.GS1_FORMAT, true)
    val qrCode = Encoder.encode("hello", ErrorCorrectionLevel.H, hints)
    val expected = "<<\n" +
        " mode: BYTE\n" +
        " ecLevel: H\n" +
        " version: 1\n" +
        " maskPattern: 6\n" +
        " matrix:\n" +
        " 1 1 1 1 1 1 1 0 0 0 1 1 0 0 1 1 1 1 1 1 1\n" +
        " 1 0 0 0 0 0 1 0 0 1 1 0 0 0 1 0 0 0 0 0 1\n" +
        " 1 0 1 1 1 0 1 0 1 1 0 0 0 0 1 0 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 1 1 0 1 0 0 1 0 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 0 1 1 0 0 1 0 1 1 1 0 1\n" +
        " 1 0 0 0 0 0 1 0 0 1 0 0 1 0 1 0 0 0 0 0 1\n" +
        " 1 1 1 1 1 1 1 0 1 0 1 0 1 0 1 1 1 1 1 1 1\n" +
        " 0 0 0 0 0 0 0 0 0 0 1 1 1 0 0 0 0 0 0 0 0\n" +
        " 0 0 0 1 1 0 1 1 0 1 0 0 0 0 0 0 0 1 1 0 0\n" +
        " 0 1 0 1 1 0 0 1 0 1 1 1 1 1 1 0 1 1 1 0 1\n" +
        " 0 1 1 1 1 0 1 0 0 1 0 1 0 1 1 1 0 0 1 0 1\n" +
        " 1 1 1 1 1 0 0 1 0 0 0 1 1 0 0 1 0 0 1 0 0\n" +
        " 1 0 0 1 0 0 1 1 0 1 1 0 1 0 1 0 0 1 0 0 1\n" +
        " 0 0 0 0 0 0 0 0 1 1 1 1 1 1 0 0 1 0 0 0 1\n" +
        " 1 1 1 1 1 1 1 0 1 0 0 1 0 1 1 0 1 0 1 0 0\n" +
        " 1 0 0 0 0 0 1 0 0 1 0 0 0 0 1 0 1 1 1 0 0\n" +
        " 1 0 1 1 1 0 1 0 1 1 0 1 1 0 0 0 1 1 0 0 0\n" +
        " 1 0 1 1 1 0 1 0 1 0 1 1 1 1 1 0 0 0 1 1 0\n" +
        " 1 0 1 1 1 0 1 0 0 0 1 0 0 1 0 0 1 0 1 1 1\n" +
        " 1 0 0 0 0 0 1 0 0 1 0 0 0 0 0 0 0 1 1 0 0\n" +
        " 1 1 1 1 1 1 1 0 0 1 0 1 0 0 1 0 0 0 0 0 0\n" +
        ">>\n"
    assertEquals(expected, qrCode.toString())
  }

  @Test
  fun testAppendModeInfo() {
    val bits = BitArray()
    Encoder.appendModeInfo(Mode.NUMERIC, bits)
    assertEquals(" ...X", bits.toString())
  }

  @Test
  fun testAppendLengthInfo() {
    var bits = BitArray()
    Encoder.appendLengthInfo(1,  // 1 letter (1/1).
                             Version.getVersionForNumber(1),
                             Mode.NUMERIC,
                             bits)
    assertEquals(" ........ .X", bits.toString())  // 10 bits.
    bits = BitArray()
    Encoder.appendLengthInfo(2,  // 2 letters (2/1).
                             Version.getVersionForNumber(10),
                             Mode.ALPHANUMERIC,
                             bits)
    assertEquals(" ........ .X.", bits.toString())  // 11 bits.
    bits = BitArray()
    Encoder.appendLengthInfo(255,  // 255 letter (255/1).
                             Version.getVersionForNumber(27),
                             Mode.BYTE,
                             bits)
    assertEquals(" ........ XXXXXXXX", bits.toString())  // 16 bits.
    bits = BitArray()
    Encoder.appendLengthInfo(512,  // 512 letters (1024/2).
                             Version.getVersionForNumber(40),
                             Mode.KANJI,
                             bits)
    assertEquals(" ..X..... ....", bits.toString())  // 12 bits.
  }

  @Test
  fun testAppendBytes() {
    // Should use appendNumericBytes.
    // 1 = 01 = 0001 in 4 bits.
    var bits = BitArray()
    Encoder.appendBytes("1", Mode.NUMERIC, bits, Encoder.DEFAULT_BYTE_MODE_ENCODING)
    assertEquals(" ...X" , bits.toString())
    // Should use appendAlphanumericBytes.
    // A = 10 = 0xa = 001010 in 6 bits
    bits = BitArray()
    Encoder.appendBytes("A", Mode.ALPHANUMERIC, bits, Encoder.DEFAULT_BYTE_MODE_ENCODING)
    assertEquals(" ..X.X." , bits.toString())
    // Lower letters such as 'a' cannot be encoded in MODE_ALPHANUMERIC.
    try {
      Encoder.appendBytes("a", Mode.ALPHANUMERIC, bits, Encoder.DEFAULT_BYTE_MODE_ENCODING)
    } catch (we: WriterException) {
      // good
    }
    // Should use append8BitBytes.
    // 0x61, 0x62, 0x63
    bits = BitArray()
    Encoder.appendBytes("abc", Mode.BYTE, bits, Encoder.DEFAULT_BYTE_MODE_ENCODING)
    assertEquals(" .XX....X .XX...X. .XX...XX", bits.toString())
    // Anything can be encoded in QRCode.MODE_8BIT_BYTE.
    Encoder.appendBytes("\u0000", Mode.BYTE, bits, Encoder.DEFAULT_BYTE_MODE_ENCODING)
    // Should use appendKanjiBytes.
    // 0x93, 0x5f
    bits = BitArray()
    Encoder.appendBytes(shiftJISString(bytes(0x93, 0x5f)), Mode.KANJI, bits,
        Encoder.DEFAULT_BYTE_MODE_ENCODING)
    assertEquals(" .XX.XX.. XXXXX", bits.toString())
  }

  @Test
  fun testTerminateBits() {
    var v = BitArray()
    Encoder.terminateBits(0, v)
    assertEquals("", v.toString())
    v = BitArray()
    Encoder.terminateBits(1, v)
    assertEquals(" ........", v.toString())
    v = BitArray()
    v.appendBits(0, 3)  // Append 000
    Encoder.terminateBits(1, v)
    assertEquals(" ........", v.toString())
    v = BitArray()
    v.appendBits(0, 5)  // Append 00000
    Encoder.terminateBits(1, v)
    assertEquals(" ........", v.toString())
    v = BitArray()
    v.appendBits(0, 8)  // Append 00000000
    Encoder.terminateBits(1, v)
    assertEquals(" ........", v.toString())
    v = BitArray()
    Encoder.terminateBits(2, v)
    assertEquals(" ........ XXX.XX..", v.toString())
    v = BitArray()
    v.appendBits(0, 1)  // Append 0
    Encoder.terminateBits(3, v)
    assertEquals(" ........ XXX.XX.. ...X...X", v.toString())
  }

  @Test
  fun testGetNumDataBytesAndNumECBytesForBlockID() {
    val numDataBytes = IntArray(1)
    val numEcBytes = IntArray(1)
    // Version 1-H.
    Encoder.getNumDataBytesAndNumECBytesForBlockID(26, 9, 1, 0, numDataBytes, numEcBytes)
    assertEquals(9, numDataBytes[0])
    assertEquals(17, numEcBytes[0])

    // Version 3-H.  2 blocks.
    Encoder.getNumDataBytesAndNumECBytesForBlockID(70, 26, 2, 0, numDataBytes, numEcBytes)
    assertEquals(13, numDataBytes[0])
    assertEquals(22, numEcBytes[0])
    Encoder.getNumDataBytesAndNumECBytesForBlockID(70, 26, 2, 1, numDataBytes, numEcBytes)
    assertEquals(13, numDataBytes[0])
    assertEquals(22, numEcBytes[0])

    // Version 7-H. (4 + 1) blocks.
    Encoder.getNumDataBytesAndNumECBytesForBlockID(196, 66, 5, 0, numDataBytes, numEcBytes)
    assertEquals(13, numDataBytes[0])
    assertEquals(26, numEcBytes[0])
    Encoder.getNumDataBytesAndNumECBytesForBlockID(196, 66, 5, 4, numDataBytes, numEcBytes)
    assertEquals(14, numDataBytes[0])
    assertEquals(26, numEcBytes[0])

    // Version 40-H. (20 + 61) blocks.
    Encoder.getNumDataBytesAndNumECBytesForBlockID(3706, 1276, 81, 0, numDataBytes, numEcBytes)
    assertEquals(15, numDataBytes[0])
    assertEquals(30, numEcBytes[0])
    Encoder.getNumDataBytesAndNumECBytesForBlockID(3706, 1276, 81, 20, numDataBytes, numEcBytes)
    assertEquals(16, numDataBytes[0])
    assertEquals(30, numEcBytes[0])
    Encoder.getNumDataBytesAndNumECBytesForBlockID(3706, 1276, 81, 80, numDataBytes, numEcBytes)
    assertEquals(16, numDataBytes[0])
    assertEquals(30, numEcBytes[0])
  }

  @Test
  fun testInterleaveWithECBytes() {
    var dataBytes = bytes(32, 65, 205, 69, 41, 220, 46, 128, 236)
    var input = BitArray()
    for (dataByte in dataBytes) {
      input.appendBits(dataByte.toInt(), 8)
    }
    var out = Encoder.interleaveWithECBytes(input, 26, 9, 1)
    var expected = bytes(
        // Data bytes.
        32, 65, 205, 69, 41, 220, 46, 128, 236,
        // Error correction bytes.
        42, 159, 74, 221, 244, 169, 239, 150, 138, 70,
        237, 85, 224, 96, 74, 219, 61
    )
    assertEquals(expected.size, out.getSizeInBytes())
    var outArray = ByteArray(expected.size)
    out.toBytes(0, outArray, 0, expected.size)
    // Can't use Arrays.equals(), because outArray may be longer than out.sizeInBytes()
    for (x in 0 until expected.size) {
      assertEquals(expected[x], outArray[x])
    }
    // Numbers are from http://www.swetake.com/qr/qr8.html
    dataBytes = bytes(
        67, 70, 22, 38, 54, 70, 86, 102, 118, 134, 150, 166, 182,
        198, 214, 230, 247, 7, 23, 39, 55, 71, 87, 103, 119, 135,
        151, 166, 22, 38, 54, 70, 86, 102, 118, 134, 150, 166,
        182, 198, 214, 230, 247, 7, 23, 39, 55, 71, 87, 103, 119,
        135, 151, 160, 236, 17, 236, 17, 236, 17, 236,
        17
    )
    input = BitArray()
    for (dataByte in dataBytes) {
      input.appendBits(dataByte.toInt(), 8)
    }

    out = Encoder.interleaveWithECBytes(input, 134, 62, 4)
    expected = bytes(
        // Data bytes.
        67, 230, 54, 55, 70, 247, 70, 71, 22, 7, 86, 87, 38, 23, 102, 103, 54, 39,
        118, 119, 70, 55, 134, 135, 86, 71, 150, 151, 102, 87, 166,
        160, 118, 103, 182, 236, 134, 119, 198, 17, 150,
        135, 214, 236, 166, 151, 230, 17, 182,
        166, 247, 236, 198, 22, 7, 17, 214, 38, 23, 236, 39,
        17,
        // Error correction bytes.
        175, 155, 245, 236, 80, 146, 56, 74, 155, 165,
        133, 142, 64, 183, 132, 13, 178, 54, 132, 108, 45,
        113, 53, 50, 214, 98, 193, 152, 233, 147, 50, 71, 65,
        190, 82, 51, 209, 199, 171, 54, 12, 112, 57, 113, 155, 117,
        211, 164, 117, 30, 158, 225, 31, 190, 242, 38,
        140, 61, 179, 154, 214, 138, 147, 87, 27, 96, 77, 47,
        187, 49, 156, 214
    )
    assertEquals(expected.size, out.getSizeInBytes())
    outArray = ByteArray(expected.size)
    out.toBytes(0, outArray, 0, expected.size)
    for (x in 0 until expected.size) {
      assertEquals(expected[x], outArray[x])
    }
  }

  private fun bytes(vararg ints: Int): ByteArray {
    val bytes = ByteArray(ints.size)
    for (i in 0 until ints.size) {
      bytes[i] = ints[i].toByte()
    }
    return bytes
  }

  @Test
  fun testAppendNumericBytes() {
    // 1 = 01 = 0001 in 4 bits.
    var bits = BitArray()
    Encoder.appendNumericBytes("1", bits)
    assertEquals(" ...X" , bits.toString())
    // 12 = 0xc = 0001100 in 7 bits.
    bits = BitArray()
    Encoder.appendNumericBytes("12", bits)
    assertEquals(" ...XX.." , bits.toString())
    // 123 = 0x7b = 0001111011 in 10 bits.
    bits = BitArray()
    Encoder.appendNumericBytes("123", bits)
    assertEquals(" ...XXXX. XX" , bits.toString())
    // 1234 = "123" + "4" = 0001111011 + 0100
    bits = BitArray()
    Encoder.appendNumericBytes("1234", bits)
    assertEquals(" ...XXXX. XX.X.." , bits.toString())
    // Empty.
    bits = BitArray()
    Encoder.appendNumericBytes("", bits)
    assertEquals("" , bits.toString())
  }

  @Test
  fun testAppendAlphanumericBytes() {
    // A = 10 = 0xa = 001010 in 6 bits
    var bits = BitArray()
    Encoder.appendAlphanumericBytes("A", bits)
    assertEquals(" ..X.X." , bits.toString())
    // AB = 10 * 45 + 11 = 461 = 0x1cd = 00111001101 in 11 bits
    bits = BitArray()
    Encoder.appendAlphanumericBytes("AB", bits)
    assertEquals(" ..XXX..X X.X", bits.toString())
    // ABC = "AB" + "C" = 00111001101 + 001100
    bits = BitArray()
    Encoder.appendAlphanumericBytes("ABC", bits)
    assertEquals(" ..XXX..X X.X..XX. ." , bits.toString())
    // Empty.
    bits = BitArray()
    Encoder.appendAlphanumericBytes("", bits)
    assertEquals("" , bits.toString())
    // Invalid data.
    try {
      Encoder.appendAlphanumericBytes("abc", BitArray())
    } catch (we: WriterException) {
      // good
    }
  }

  @Test
  fun testAppend8BitBytes() {
    // 0x61, 0x62, 0x63
    var bits = BitArray()
    Encoder.append8BitBytes("abc", bits, Encoder.DEFAULT_BYTE_MODE_ENCODING)
    assertEquals(" .XX....X .XX...X. .XX...XX", bits.toString())
    // Empty.
    bits = BitArray()
    Encoder.append8BitBytes("", bits, Encoder.DEFAULT_BYTE_MODE_ENCODING)
    assertEquals("", bits.toString())
  }

  // Numbers are from page 21 of JISX0510:2004
  @Test
  fun testAppendKanjiBytes() {
    val bits = BitArray()
    Encoder.appendKanjiBytes(shiftJISString(bytes(0x93, 0x5f)), bits)
    assertEquals(" .XX.XX.. XXXXX", bits.toString())
    Encoder.appendKanjiBytes(shiftJISString(bytes(0xe4, 0xaa)), bits)
    assertEquals(" .XX.XX.. XXXXXXX. X.X.X.X. X.", bits.toString())
  }

  // Numbers are from http://www.swetake.com/qr/qr3.html and
  // http://www.swetake.com/qr/qr9.html
  @Test
  fun testGenerateECBytes() {
    var dataBytes = bytes(32, 65, 205, 69, 41, 220, 46, 128, 236)
    var ecBytes = Encoder.generateECBytes(dataBytes, 17)
    var expected = intArrayOf(
        42, 159, 74, 221, 244, 169, 239, 150, 138, 70, 237, 85, 224, 96, 74, 219, 61
    )
    assertEquals(expected.size, ecBytes.size)
    for (x in 0 until expected.size) {
      assertEquals(expected[x], ecBytes[x].toInt() and 0xFF)
    }
    dataBytes = bytes(67, 70, 22, 38, 54, 70, 86, 102, 118, 134, 150, 166,  182, 198, 214)
    ecBytes = Encoder.generateECBytes(dataBytes, 18)
    expected = intArrayOf(
        175, 80, 155, 64, 178, 45, 214, 233, 65, 209, 12, 155, 117, 31, 140, 214, 27, 187
    )
    assertEquals(expected.size, ecBytes.size)
    for (x in 0 until expected.size) {
      assertEquals(expected[x], ecBytes[x].toInt() and 0xFF)
    }
    // High-order zero coefficient case.
    dataBytes = bytes(32, 49, 205, 69, 42, 20, 0, 236, 17)
    ecBytes = Encoder.generateECBytes(dataBytes, 17)
    expected = intArrayOf(
        0, 3, 130, 179, 194, 0, 55, 211, 110, 79, 98, 72, 170, 96, 211, 137, 213
    )
    assertEquals(expected.size, ecBytes.size)
    for (x in 0 until expected.size) {
      assertEquals(expected[x], ecBytes[x].toInt() and 0xFF)
    }
  }

  @Test
  fun testBugInBitVectorNumBytes() {
    // There was a bug in BitVector.sizeInBytes() that caused it to return a
    // smaller-by-one value (ex. 1465 instead of 1466) if the number of bits
    // in the vector is not 8-bit aligned.  In QRCodeEncoder::InitQRCode(),
    // BitVector::sizeInBytes() is used for finding the smallest QR Code
    // version that can fit the given data.  Hence there were corner cases
    // where we chose a wrong QR Code version that cannot fit the given
    // data.  Note that the issue did not occur with MODE_8BIT_BYTE, as the
    // bits in the bit vector are always 8-bit aligned.
    //
    // Before the bug was fixed, the following test didn't pass, because:
    //
    // - MODE_NUMERIC is chosen as all bytes in the data are '0'
    // - The 3518-byte numeric data needs 1466 bytes
    //   - 3518 / 3 * 10 + 7 = 11727 bits = 1465.875 bytes
    //   - 3 numeric bytes are encoded in 10 bits, hence the first
    //     3516 bytes are encoded in 3516 / 3 * 10 = 11720 bits.
    //   - 2 numeric bytes can be encoded in 7 bits, hence the last
    //     2 bytes are encoded in 7 bits.
    // - The version 27 QR Code with the EC level L has 1468 bytes for data.
    //   - 1828 - 360 = 1468
    // - In InitQRCode(), 3 bytes are reserved for a header.  Hence 1465 bytes
    //   (1468 -3) are left for data.
    // - Because of the bug in BitVector::sizeInBytes(), InitQRCode() determines
    //   the given data can fit in 1465 bytes, despite it needs 1466 bytes.
    // - Hence QRCodeEncoder.encode() failed and returned false.
    //   - To be precise, it needs 11727 + 4 (getMode info) + 14 (length info) =
    //     11745 bits = 1468.125 bytes are needed (i.e. cannot fit in 1468
    //     bytes).
    val builder = StringBuilder(3518)
    for (x in 0 until 3518) {
      builder.append('0')
    }
    Encoder.encode(builder.toString(), ErrorCorrectionLevel.L)
  }

  @Test
  fun testMinimalEncoder1() {
    verifyMinimalEncoding("A", "ALPHANUMERIC(A)", null, false)
  }

  @Test
  fun testMinimalEncoder2() {
    verifyMinimalEncoding("AB", "ALPHANUMERIC(AB)", null, false)
  }

  @Test
  fun testMinimalEncoder3() {
    verifyMinimalEncoding("ABC", "ALPHANUMERIC(ABC)", null, false)
  }

  @Test
  fun testMinimalEncoder4() {
    verifyMinimalEncoding("ABCD", "ALPHANUMERIC(ABCD)", null, false)
  }

  @Test
  fun testMinimalEncoder5() {
    verifyMinimalEncoding("ABCDE", "ALPHANUMERIC(ABCDE)", null, false)
  }

  @Test
  fun testMinimalEncoder6() {
    verifyMinimalEncoding("ABCDEF", "ALPHANUMERIC(ABCDEF)", null, false)
  }

  @Test
  fun testMinimalEncoder7() {
    verifyMinimalEncoding("ABCDEFG", "ALPHANUMERIC(ABCDEFG)", null, false)
  }

  @Test
  fun testMinimalEncoder8() {
    verifyMinimalEncoding("1", "NUMERIC(1)", null, false)
  }

  @Test
  fun testMinimalEncoder9() {
    verifyMinimalEncoding("12", "NUMERIC(12)", null, false)
  }

  @Test
  fun testMinimalEncoder10() {
    verifyMinimalEncoding("123", "NUMERIC(123)", null, false)
  }

  @Test
  fun testMinimalEncoder11() {
    verifyMinimalEncoding("1234", "NUMERIC(1234)", null, false)
  }

  @Test
  fun testMinimalEncoder12() {
    verifyMinimalEncoding("12345", "NUMERIC(12345)", null, false)
  }

  @Test
  fun testMinimalEncoder13() {
    verifyMinimalEncoding("123456", "NUMERIC(123456)", null, false)
  }

  @Test
  fun testMinimalEncoder14() {
    verifyMinimalEncoding("123A", "ALPHANUMERIC(123A)", null, false)
  }

  @Test
  fun testMinimalEncoder15() {
    verifyMinimalEncoding("A1", "ALPHANUMERIC(A1)", null, false)
  }

  @Test
  fun testMinimalEncoder16() {
    verifyMinimalEncoding("A12", "ALPHANUMERIC(A12)", null, false)
  }

  @Test
  fun testMinimalEncoder17() {
    verifyMinimalEncoding("A123", "ALPHANUMERIC(A123)", null, false)
  }

  @Test
  fun testMinimalEncoder18() {
    verifyMinimalEncoding("A1234", "ALPHANUMERIC(A1234)", null, false)
  }

  @Test
  fun testMinimalEncoder19() {
    verifyMinimalEncoding("A12345", "ALPHANUMERIC(A12345)", null, false)
  }

  @Test
  fun testMinimalEncoder20() {
    verifyMinimalEncoding("A123456", "ALPHANUMERIC(A123456)", null, false)
  }

  @Test
  fun testMinimalEncoder21() {
    verifyMinimalEncoding("A1234567", "ALPHANUMERIC(A1234567)", null, false)
  }

  @Test
  fun testMinimalEncoder22() {
    verifyMinimalEncoding("A12345678", "BYTE(A),NUMERIC(12345678)", null, false)
  }

  @Test
  fun testMinimalEncoder23() {
    verifyMinimalEncoding("A123456789", "BYTE(A),NUMERIC(123456789)", null, false)
  }

  @Test
  fun testMinimalEncoder24() {
    verifyMinimalEncoding("A1234567890", "ALPHANUMERIC(A1),NUMERIC(234567890)", null, false)
  }

  @Test
  fun testMinimalEncoder25() {
    verifyMinimalEncoding("AB1", "ALPHANUMERIC(AB1)", null, false)
  }

  @Test
  fun testMinimalEncoder26() {
    verifyMinimalEncoding("AB12", "ALPHANUMERIC(AB12)", null, false)
  }

  @Test
  fun testMinimalEncoder27() {
    verifyMinimalEncoding("AB123", "ALPHANUMERIC(AB123)", null, false)
  }

  @Test
  fun testMinimalEncoder28() {
    verifyMinimalEncoding("AB1234", "ALPHANUMERIC(AB1234)", null, false)
  }

  @Test
  fun testMinimalEncoder29() {
    verifyMinimalEncoding("ABC1", "ALPHANUMERIC(ABC1)", null, false)
  }

  @Test
  fun testMinimalEncoder30() {
    verifyMinimalEncoding("ABC12", "ALPHANUMERIC(ABC12)", null, false)
  }

  @Test
  fun testMinimalEncoder31() {
    verifyMinimalEncoding("ABC1234", "ALPHANUMERIC(ABC1234)", null, false)
  }

  @Test
  fun testMinimalEncoder32() {
    verifyMinimalEncoding("http://foo.com", "BYTE(http://foo.com)" +
        "", null, false)
  }

  @Test
  fun testMinimalEncoder33() {
    verifyMinimalEncoding("HTTP://FOO.COM", "ALPHANUMERIC(HTTP://FOO.COM" +
        ")", null, false)
  }

  @Test
  fun testMinimalEncoder34() {
    verifyMinimalEncoding("1001114670010%01201220%107211220%140045003267781", 
        "NUMERIC(1001114670010),ALPHANUMERIC(%01201220%107211220%),NUMERIC(140045003267781)", null, false)
  }

  @Test
  fun testMinimalEncoder35() {
    verifyMinimalEncoding("\u0150", "ECI(ISO-8859-2),BYTE(.)", null, false)
  }

  @Test
  fun testMinimalEncoder36() {
    verifyMinimalEncoding("\u015C", "ECI(ISO-8859-3),BYTE(.)", null, false)
  }

  @Test
  fun testMinimalEncoder37() {
    verifyMinimalEncoding("\u0150\u015C", "ECI(UTF-8),BYTE(..)", null, false)
  }

  @Test
  fun testMinimalEncoder38() {
    verifyMinimalEncoding("\u0150\u0150\u015C\u015C", "ECI(ISO-8859-2),BYTE(." +
        ".),ECI(ISO-8859-3),BYTE(..)", null, false)
  }

  @Test
  fun testMinimalEncoder39() {
    verifyMinimalEncoding("abcdef\u0150ghij", "ECI(ISO-8859-2),BYTE(abcde" +
        "f.ghij)", null, false)
  }

  @Test
  fun testMinimalEncoder40() {
    verifyMinimalEncoding("2938928329832983\u01502938928329832983\u015C2938928329832983", 
        "NUMERIC(2938928329832983),ECI(ISO-8859-2),BYTE(.),NUMERIC(2938928329832983),ECI(ISO-8" +
        "859-3),BYTE(.),NUMERIC(2938928329832983)", null, false)
  }

  @Test
  fun testMinimalEncoder41() {
    // Deviation: upstream puts "%" into alphanumeric segments, where it reads back as a separator (issue 77).
    verifyMinimalEncoding("1001114670010%01201220%107211220%140045003267781", "FNC1_FIRST_POSITION(),NUMERIC(100111" +
        "4670010),BYTE(%),NUMERIC(01201220),BYTE(%),NUMERIC(107211220),BYTE(%),NUMERIC(140045003267781)", null,
        true)
  }

  @Test
  fun testMinimalEncoder42() {
    // test halfwidth Katakana character (they are single byte encoded in Shift_JIS)
    verifyMinimalEncoding("Katakana:\uFF66\uFF66\uFF66\uFF66\uFF66\uFF66", "ECI(Shift_JIS),BYTE(Katakana:......)", null
        , false)
  }

  @Test
  fun testMinimalEncoder43() {
    // The character \u30A2 encodes as double byte in Shift_JIS so KANJI is more compact in this case
    verifyMinimalEncoding("Katakana:\u30A2\u30A2\u30A2\u30A2\u30A2\u30A2", "BYTE(Katakana:),KANJI(......)", null,
        false)
  }

  @Test
  fun testMinimalEncoder44() {
    // The character \u30A2 encodes as double byte in Shift_JIS but KANJI is not more compact in this case because
    // KANJI is only more compact when it encodes pairs of characters. In the case of mixed text it can however be
    // that Shift_JIS encoding is more compact as in this example
    verifyMinimalEncoding("Katakana:\u30A2a\u30A2a\u30A2a\u30A2a\u30A2a\u30A2", "ECI(Shift_JIS),BYTE(Katakana:.a.a.a" +
        ".a.a.)", null, false)
  }

  fun verifyMinimalEncoding(input: String, expectedResult: String, priorityCharset: KiteCharset?, isGS1: Boolean) {
    val result = MinimalEncoder.encode(input, null, priorityCharset, isGS1,
        ErrorCorrectionLevel.L)
    assertEquals(result.toString(), expectedResult)
  }

  // Deviation: upstream compares the modules of a code in which "%" reads back as a separator.
  // KiteQR writes "%" as data (issue 77), so this checks what the code says instead.
  private fun verifyGS1EncodedData(qrCode: QRCode) {
    assertEquals(Mode.ALPHANUMERIC, qrCode.getMode())
    assertEquals(ErrorCorrectionLevel.H, qrCode.getECLevel())
    assertEquals(2, qrCode.getVersion()!!.getVersionNumber())
    val matrix = qrCode.getMatrix()!!
    val modules = Array(matrix.getHeight()) { y -> BooleanArray(matrix.getWidth()) { x -> matrix.get(x, y).toInt() == 1 } }
    val result = Decoder().decode(modules)
    assertEquals("100001%11171218", result.getText())
    assertEquals("]Q3", "]Q" + result.getSymbologyModifier())
  }

  private fun verifyNotGS1EncodedData(qrCode: QRCode) {
    val expected = "<<\n" +
        " mode: ALPHANUMERIC\n" +
        " ecLevel: H\n" +
        " version: 1\n" +
        " maskPattern: 0\n" +
        " matrix:\n" +
        " 1 1 1 1 1 1 1 0 1 1 1 1 0 0 1 1 1 1 1 1 1\n" +
        " 1 0 0 0 0 0 1 0 0 1 1 1 0 0 1 0 0 0 0 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 0 1 1 0 1 0 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 1 1 1 0 1 0 1 0 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 1 1 0 0 1 0 1 1 1 0 1\n" +
        " 1 0 0 0 0 0 1 0 0 1 0 0 0 0 1 0 0 0 0 0 1\n" +
        " 1 1 1 1 1 1 1 0 1 0 1 0 1 0 1 1 1 1 1 1 1\n" +
        " 0 0 0 0 0 0 0 0 0 0 1 0 1 0 0 0 0 0 0 0 0\n" +
        " 0 0 1 0 1 1 1 0 1 1 0 0 1 1 0 0 0 1 0 0 1\n" +
        " 1 0 1 1 1 0 0 1 0 0 0 1 0 1 0 0 0 0 0 0 0\n" +
        " 0 0 1 1 0 0 1 0 1 0 0 0 1 0 1 0 1 0 1 1 0\n" +
        " 1 1 0 1 0 1 0 1 1 1 0 1 0 1 0 0 0 0 0 1 0\n" +
        " 0 0 1 1 0 1 1 1 1 0 0 0 1 0 1 0 1 1 1 1 0\n" +
        " 0 0 0 0 0 0 0 0 1 0 0 1 1 1 0 1 0 1 0 0 0\n" +
        " 1 1 1 1 1 1 1 0 0 0 1 0 1 0 1 1 0 0 0 0 1\n" +
        " 1 0 0 0 0 0 1 0 1 1 1 1 0 1 0 1 1 1 1 0 1\n" +
        " 1 0 1 1 1 0 1 0 1 0 1 1 0 1 0 1 0 0 0 0 1\n" +
        " 1 0 1 1 1 0 1 0 0 1 1 0 1 1 1 1 0 1 0 1 0\n" +
        " 1 0 1 1 1 0 1 0 1 0 0 0 1 0 1 0 1 1 1 0 1\n" +
        " 1 0 0 0 0 0 1 0 0 1 1 0 1 1 0 1 0 0 0 1 1\n" +
        " 1 1 1 1 1 1 1 0 0 0 0 0 0 0 0 0 1 0 1 0 1\n" +
        ">>\n"
    assertEquals(expected, qrCode.toString())
  }

  private fun shiftJISString(bytes: ByteArray): String {
    return StringUtils.SHIFT_JIS_CHARSET!!.decode(bytes)
  }

}
