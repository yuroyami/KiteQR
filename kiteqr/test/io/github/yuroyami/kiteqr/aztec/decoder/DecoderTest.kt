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
package io.github.yuroyami.kiteqr.aztec.decoder

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.aztec.AztecDetectorResult
import io.github.yuroyami.kiteqr.aztec.encoder.EncoderTest
import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.test.*

/**
 * Tests [Decoder].
 */
class DecoderTest {

  private val NO_POINTS = emptyArray<ResultPoint>()

  @Test
  fun testHighLevelDecode() {
    // no ECI codes
    testHighLevelDecodeString("A. b.",
        // 'A'  P/S   '. ' L/L    b    D/L    '.'
        "...X. ..... ...XX XXX.. ...XX XXXX. XX.X")

    // initial ECI code 26 (switch to UTF-8)
    testHighLevelDecodeString("Ça",
        // P/S FLG(n) 2  '2'  '6'  B/S   2     0xc3     0x87     L/L   'a'
        "..... ..... .X. .X.. X... XXXXX ...X. XX....XX X....XXX XXX.. ...X.")

    // initial character without ECI (must be interpreted as ISO_8859_1)
    // followed by ECI code 26 (= UTF-8) and UTF-8 text
    testHighLevelDecodeString("±Ça",
        // B/S 1     0xb1     P/S   FLG(n) 2  '2'  '6'  B/S   2     0xc3     0x87     L/L   'a'
        "XXXXX ....X X.XX...X ..... ..... .X. .X.. X... XXXXX ...X. XX....XX X....XXX XXX.. ...X.")

    // GS1 data
    testHighLevelDecodeString("101233742",
        // P/S FLG(n) 0  D/L   1    0    1    2    3    P/S  FLG(n) 0  3    7    4    2
        "..... ..... ... XXXX. ..XX ..X. ..XX .X.. .X.X .... ..... ... .X.X X..X .XX. .X..")
  }

  private fun testHighLevelDecodeString(expectedString: String, b: String) {
    val bits = EncoderTest.toBitArray(EncoderTest.stripSpace(b))
    assertEquals(expectedString, Decoder.highLevelDecode(EncoderTest.toBooleanArray(bits)), "highLevelDecode() failed for input bits: " + b)
  }

  @Test
  fun testHighLevelDecodeShortInput() {
    // fewer than 5 corrected bits decode to nothing and must not throw NegativeArraySizeException
    assertEquals("", Decoder.highLevelDecode(BooleanArray(0)))
    assertEquals("", Decoder.highLevelDecode(BooleanArray(1)))
  }

  @Test
  fun testDecodeNoDataCodewords() {
    // a detector result claiming zero (or negative) data codewords must fail as FormatException,
    // not IllegalArgumentException / NegativeArraySizeException out of the Reed-Solomon step
    val matrix = BitMatrix(151, 151)
    for (nbDatablocks in intArrayOf( 0, -1 )) {
      for (nbLayers in intArrayOf( 0, 1, 2 )) {
        for (compact in booleanArrayOf( true, false )) {
          try {
            Decoder().decode(AztecDetectorResult(matrix, NO_POINTS, compact, nbDatablocks, nbLayers))
            fail("nbDatablocks=" + nbDatablocks + " nbLayers=" + nbLayers + " should be rejected")
          } catch (expected: FormatException) {
            // expected
          }
        }
      }
    }
  }

  @Test
  fun testDecodeLayerCountMatrixMismatch() {
    // a detector result whose bit matrix is smaller than its layer count implies must fail as
    // FormatException, not ArrayIndexOutOfBoundsException out of the bit-extraction step
    val matrix = BitMatrix(15, 15) // the size of a compact one-layer symbol only
    for (compact in booleanArrayOf( true, false )) {
      for (nbLayers in intArrayOf( 2, 4, 10, 32 )) {
        try {
          Decoder().decode(AztecDetectorResult(matrix, NO_POINTS, compact, 10, nbLayers))
          fail("compact=" + compact + " nbLayers=" + nbLayers + " should be rejected")
        } catch (expected: FormatException) {
          // expected
        }
      }
    }
  }

  @Test
  fun testAztecResult() {
    val matrix = BitMatrix.parse(
        "X X X X X     X X X       X X X     X X X     \n" +
        "X X X     X X X     X X X X     X X X     X X \n" +
        "  X   X X       X   X   X X X X     X     X X \n" +
        "  X   X X     X X     X     X   X       X   X \n" +
        "  X X   X X         X               X X     X \n" +
        "  X X   X X X X X X X X X X X X X X X     X   \n" +
        "  X X X X X                       X   X X X   \n" +
        "  X   X   X   X X X X X X X X X   X X X   X X \n" +
        "  X   X X X   X               X   X X       X \n" +
        "  X X   X X   X   X X X X X   X   X X X X   X \n" +
        "  X X   X X   X   X       X   X   X   X X X   \n" +
        "  X   X   X   X   X   X   X   X   X   X   X   \n" +
        "  X X X   X   X   X       X   X   X X   X X   \n" +
        "  X X X X X   X   X X X X X   X   X X X   X X \n" +
        "X X   X X X   X               X   X   X X   X \n" +
        "  X       X   X X X X X X X X X   X   X     X \n" +
        "  X X   X X                       X X   X X   \n" +
        "  X X X   X X X X X X X X X X X X X X   X X   \n" +
        "X     X     X     X X   X X               X X \n" +
        "X   X X X X X   X X X X X     X   X   X     X \n" +
        "X X X   X X X X           X X X       X     X \n" +
        "X X     X X X     X X X X     X X X     X X   \n" +
        "    X X X     X X X       X X X     X X X X   \n",
        "X ", "  ")
    val r = AztecDetectorResult(matrix, NO_POINTS, false, 30, 2)
    val result = Decoder().decode(r)
    assertEquals("88888TTTTTTTTTTTTTTTTTTTTTTTTTTTTTT", result.getText())
    assertContentEquals(
        byteArrayOf(-11, 85, 85, 117, 107, 90, -42, -75, -83, 107,
            90, -42, -75, -83, 107, 90, -42, -75, -83, 107,
            90, -42, -80),
        result.getRawBytes())
    assertEquals(180, result.getNumBits())
  }

  @Test
  fun testAztecResultECI() {
    val matrix = BitMatrix.parse(
        "      X     X X X   X           X     \n" +
        "    X X   X X   X X X X X X X   X     \n" +
        "    X X                         X   X \n" +
        "  X X X X X X X X X X X X X X X X X   \n" +
        "      X                       X       \n" +
        "      X   X X X X X X X X X   X   X   \n" +
        "  X X X   X               X   X X X   \n" +
        "  X   X   X   X X X X X   X   X X X   \n" +
        "      X   X   X       X   X   X X X   \n" +
        "  X   X   X   X   X   X   X   X   X   \n" +
        "X   X X   X   X       X   X   X     X \n" +
        "  X X X   X   X X X X X   X   X X     \n" +
        "      X   X               X   X X   X \n" +
        "      X   X X X X X X X X X   X   X X \n" +
        "  X   X                       X       \n" +
        "X X   X X X X X X X X X X X X X X X   \n" +
        "X X     X   X         X X X       X X \n" +
        "  X   X   X   X X X X X     X X   X   \n" +
        "X     X       X X   X X X       X     \n",
        "X ", "  ")
    val r = AztecDetectorResult(matrix, NO_POINTS, false, 15, 1)
    val result = Decoder().decode(r)
    assertEquals("Français", result.getText())
  }

  @Test
  fun testDecodeTooManyErrors() {
    assertFailsWith<FormatException> {
      val matrix = BitMatrix.parse(""
          + "X X . X . . . X X . . . X . . X X X . X . X X X X X . \n"
          + "X X . . X X . . . . . X X . . . X X . . . X . X . . X \n"
          + "X . . . X X . . X X X . X X . X X X X . X X . . X . . \n"
          + ". . . . X . X X . . X X . X X . X . X X X X . X . . X \n"
          + "X X X . . X X X X X . . . . . X X . . . X . X . X . X \n"
          + "X X . . . . . . . . X . . . X . X X X . X . . X . . . \n"
          + "X X . . X . . . . . X X . . . . . X . . . . X . . X X \n"
          + ". . . X . X . X . . . . . X X X X X X . . . . . . X X \n"
          + "X . . . X . X X X X X X . . X X X . X . X X X X X X . \n"
          + "X . . X X X . X X X X X X X X X X X X X . . . X . X X \n"
          + ". . . . X X . . . X . . . . . . . X X . . . X X . X . \n"
          + ". . . X X X . . X X . X X X X X . X . . X . . . . . . \n"
          + "X . . . . X . X . X . X . . . X . X . X X . X X . X X \n"
          + "X . X . . X . X . X . X . X . X . X . . . . . X . X X \n"
          + "X . X X X . . X . X . X . . . X . X . X X X . . . X X \n"
          + "X X X X X X X X . X . X X X X X . X . X . X . X X X . \n"
          + ". . . . . . . X . X . . . . . . . X X X X . . . X X X \n"
          + "X X . . X . . X . X X X X X X X X X X X X X . . X . X \n"
          + "X X X . X X X X . . X X X X . . X . . . . X . . X X X \n"
          + ". . . . X . X X X . . . . X X X X . . X X X X . . . . \n"
          + ". . X . . X . X . . . X . X X . X X . X . . . X . X . \n"
          + "X X . . X . . X X X X X X X . . X . X X X X X X X . . \n"
          + "X . X X . . X X . . . . . X . . . . . . X X . X X X . \n"
          + "X . . X X . . X X . X . X . . . . X . X . . X . . X . \n"
          + "X . X . X . . X . X X X X X X X X . X X X X . . X X . \n"
          + "X X X X . . . X . . X X X . X X . . X . . . . X X X . \n"
          + "X X . X . X . . . X . X . . . . X X . X . . X X . . . \n",
          "X ", ". ")
      val r = AztecDetectorResult(matrix, NO_POINTS, true, 16, 4)
      Decoder().decode(r)
    }
  }

  @Test
  fun testDecodeTooManyErrors2() {
    assertFailsWith<FormatException> {
      val matrix = BitMatrix.parse(""
          + ". X X . . X . X X . . . X . . X X X . . . X X . X X . \n"
          + "X X . X X . . X . . . X X . . . X X . X X X . X . X X \n"
          + ". . . . X . . . X X X . X X . X X X X . X X . . X . . \n"
          + "X . X X . . X . . . X X . X X . X . X X . . . . . X . \n"
          + "X X . X . . X . X X . . . . . X X . . . . . X . . . X \n"
          + "X . . X . . . . . . X . . . X . X X X X X X X . . . X \n"
          + "X . . X X . . X . . X X . . . . . X . . . . . X X X . \n"
          + ". . X X X X . X . . . . . X X X X X X . . . . . . X X \n"
          + "X . . . X . X X X X X X . . X X X . X . X X X X X X . \n"
          + "X . . X X X . X X X X X X X X X X X X X . . . X . X X \n"
          + ". . . . X X . . . X . . . . . . . X X . . . X X . X . \n"
          + ". . . X X X . . X X . X X X X X . X . . X . . . . . . \n"
          + "X . . . . X . X . X . X . . . X . X . X X . X X . X X \n"
          + "X . X . . X . X . X . X . X . X . X . . . . . X . X X \n"
          + "X . X X X . . X . X . X . . . X . X . X X X . . . X X \n"
          + "X X X X X X X X . X . X X X X X . X . X . X . X X X . \n"
          + ". . . . . . . X . X . . . . . . . X X X X . . . X X X \n"
          + "X X . . X . . X . X X X X X X X X X X X X X . . X . X \n"
          + "X X X . X X X X . . X X X X . . X . . . . X . . X X X \n"
          + ". . X X X X X . X . . . . X X X X . . X X X . X . X . \n"
          + ". . X X . X . X . . . X . X X . X X . . . . X X . . . \n"
          + "X . . . X . X . X X X X X X . . X . X X X X X . X . . \n"
          + ". X . . . X X X . . . . . X . . . . . X X X X X . X . \n"
          + "X . . X . X X X X . X . X . . . . X . X X . X . . X . \n"
          + "X . . . X X . X . X X X X X X X X . X X X X . . X X . \n"
          + ". X X X X . . X . . X X X . X X . . X . . . . X X X . \n"
          + "X X . . . X X . . X . X . . . . X X . X . . X . X . X \n",
          "X ", ". ")
      val r = AztecDetectorResult(matrix, NO_POINTS, true, 16, 4)
      Decoder().decode(r)
    }
  }

  @Test
  fun testRawBytes() {
    val bool0 = booleanArrayOf()
    val bool1 = booleanArrayOf( true )
    val bool7 = booleanArrayOf( true, false, true, false, true, false, true )
    val bool8 = booleanArrayOf( true, false, true, false, true, false, true, false )
    val bool9 = booleanArrayOf( true, false, true, false, true, false, true, false,
                        true )
    val bool16 = booleanArrayOf( false, true, true, false, false, false, true, true,
                         true, true, false, false, false, false, false, true )
    val byte0 = byteArrayOf()
    val byte1 = byteArrayOf( -128 )
    val byte7 = byteArrayOf( -86 )
    val byte8 = byteArrayOf( -86 )
    val byte9 = byteArrayOf( -86, -128 )
    val byte16 = byteArrayOf( 99, -63 )

    assertContentEquals(byte0, Decoder.convertBoolArrayToByteArray(bool0))
    assertContentEquals(byte1, Decoder.convertBoolArrayToByteArray(bool1))
    assertContentEquals(byte7, Decoder.convertBoolArrayToByteArray(bool7))
    assertContentEquals(byte8, Decoder.convertBoolArrayToByteArray(bool8))
    assertContentEquals(byte9, Decoder.convertBoolArrayToByteArray(bool9))
    assertContentEquals(byte16, Decoder.convertBoolArrayToByteArray(bool16))
  }
}
