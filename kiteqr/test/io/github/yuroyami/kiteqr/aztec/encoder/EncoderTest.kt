/*
 * Copyright 2013 ZXing authors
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

package io.github.yuroyami.kiteqr.aztec.encoder

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.EncodeHintType
import io.github.yuroyami.kiteqr.JavaRandom
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.aztec.AztecDetectorResult
import io.github.yuroyami.kiteqr.aztec.AztecWriter
import io.github.yuroyami.kiteqr.aztec.decoder.Decoder
import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import io.github.yuroyami.kiteqr.toBytes
import kotlin.test.*

/**
 * Aztec 2D generator unit tests.
 *
 * @author Rustam Abdullaev
 * @author Frank Yellin
 */
class EncoderTest {

  private val ISO_8859_1 = KiteCharsets.ISO_8859_1
  private val UTF_8 = KiteCharsets.UTF_8
  private val SHIFT_JIS = KiteCharsets.forName("Shift_JIS")!!
  private val ISO_8859_15 = KiteCharsets.forName("ISO-8859-15")!!
  private val WINDOWS_1252 = KiteCharsets.forName("Windows-1252")!!

  private val NO_POINTS = emptyArray<ResultPoint>()

  // real life tests

  @Test
  fun testEncode1() {
    testEncode("This is an example Aztec symbol for Wikipedia.", true, 3,
        "X     X X       X     X X     X     X         \n" +
        "X         X     X X     X   X X   X X       X \n" +
        "X X   X X X X X   X X X                 X     \n" +
        "X X                 X X   X       X X X X X X \n" +
        "    X X X   X   X     X X X X         X X     \n" +
        "  X X X   X X X X   X     X   X     X X   X   \n" +
        "        X X X X X     X X X X   X   X     X   \n" +
        "X       X   X X X X X X X X X X X     X   X X \n" +
        "X   X     X X X               X X X X   X X   \n" +
        "X     X X   X X   X X X X X   X X   X   X X X \n" +
        "X   X         X   X       X   X X X X       X \n" +
        "X       X     X   X   X   X   X   X X   X     \n" +
        "      X   X X X   X       X   X     X X X     \n" +
        "    X X X X X X   X X X X X   X X X X X X   X \n" +
        "  X X   X   X X               X X X   X X X X \n" +
        "  X   X       X X X X X X X X X X X X   X X   \n" +
        "  X X   X       X X X   X X X       X X       \n" +
        "  X               X   X X     X     X X X     \n" +
        "  X   X X X   X X   X   X X X X   X   X X X X \n" +
        "    X   X   X X X   X   X   X X X X     X     \n" +
        "        X               X                 X   \n" +
        "        X X     X   X X   X   X   X       X X \n" +
        "  X   X   X X       X   X         X X X     X \n")
  }

  @Test
  fun testEncode2() {
    testEncode("Aztec Code is a public domain 2D matrix barcode symbology" +
                " of nominally square symbols built on a square grid with a " +
                "distinctive square bullseye pattern at their center.", false, 6,
          "        X X     X X     X     X     X   X X X         X   X         X   X X       \n" +
          "  X       X X     X   X X   X X       X             X     X   X X   X           X \n" +
          "  X   X X X     X   X   X X     X X X   X   X X               X X       X X     X \n" +
          "X X X             X   X         X         X     X     X   X     X X       X   X   \n" +
          "X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X \n" +
          "    X X   X   X   X X X               X       X       X X     X X   X X       X   \n" +
          "X X     X       X       X X X X   X   X X       X   X X   X       X X   X X   X   \n" +
          "  X       X   X     X X   X   X X   X X   X X X X X X   X X           X   X   X X \n" +
          "X X   X X   X   X X X X   X X X X X X X X   X   X       X X   X X X X   X X X     \n" +
          "  X       X   X     X       X X     X X   X   X   X     X X   X X X   X     X X X \n" +
          "  X   X X X   X X       X X X         X X           X   X   X   X X X   X X     X \n" +
          "    X     X   X X     X X X X     X   X     X X X X   X X   X X   X X X     X   X \n" +
          "X X X   X             X         X X X X X   X   X X   X   X   X X   X   X   X   X \n" +
          "          X       X X X   X X     X   X           X   X X X X   X X               \n" +
          "  X     X X   X   X       X X X X X X X X X X X X X X X   X   X X   X   X X X     \n" +
          "    X X                 X   X                       X X   X       X         X X X \n" +
          "        X   X X   X X X X X X   X X X X X X X X X   X     X X           X X X X   \n" +
          "          X X X   X     X   X   X               X   X X     X X X   X X           \n" +
          "X X     X     X   X   X   X X   X   X X X X X   X   X X X X X X X       X   X X X \n" +
          "X X X X       X       X   X X   X   X       X   X   X     X X X     X X       X X \n" +
          "X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X \n" +
          "    X     X       X         X   X   X       X   X   X     X   X X                 \n" +
          "        X X     X X X X X   X   X   X X X X X   X   X X X     X X X X   X         \n" +
          "X     X   X   X         X   X   X               X   X X   X X   X X X     X   X   \n" +
          "  X   X X X   X   X X   X X X   X X X X X X X X X   X X         X X     X X X X   \n" +
          "    X X   X   X   X X X     X                       X X X   X X   X   X     X     \n" +
          "    X X X X   X         X   X X X X X X X X X X X X X X   X       X X   X X   X X \n" +
          "            X   X   X X       X X X X X     X X X       X       X X X         X   \n" +
          "X       X         X   X X X X   X     X X     X X     X X           X   X       X \n" +
          "X     X       X X X X X     X   X X X X   X X X     X       X X X X   X   X X   X \n" +
          "  X X X X X               X     X X X   X       X X   X X   X X X X     X X       \n" +
          "X             X         X   X X   X X     X     X     X   X   X X X X             \n" +
          "    X   X X       X     X       X   X X X X X X   X X   X X X X X X X X X   X   X \n" +
          "    X         X X   X       X     X   X   X       X     X X X     X       X X X X \n" +
          "X     X X     X X X X X X             X X X   X               X   X     X     X X \n" +
          "X   X X     X               X X X X X     X X     X X X X X X X X     X   X   X X \n" +
          "X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X   X \n" +
          "X           X     X X X X     X     X         X         X   X       X X   X X X   \n" +
          "X   X   X X   X X X   X         X X     X X X X     X X   X   X     X   X       X \n" +
          "      X     X     X     X X     X   X X   X X   X         X X       X       X   X \n" +
          "X       X           X   X   X     X X   X               X     X     X X X         \n")
  }

  @Test
  fun testAztecWriter() {
    testWriter("Espa\u00F1ol", null, 25, true, 1)                   // Without ECI (implicit ISO-8859-1)
    testWriter("Espa\u00F1ol", ISO_8859_1, 25, true, 1)             // Explicit ISO-8859-1
    testWriter("\u20AC 1 sample data.", WINDOWS_1252, 25, true, 2)  // ISO-8859-1 can't encode Euro; Windows-1252 can
    testWriter("\u20AC 1 sample data.", ISO_8859_15, 25, true, 2)
    testWriter("\u20AC 1 sample data.", UTF_8, 25, true, 2)
    testWriter("\u20AC 1 sample data.", UTF_8, 100, true, 3)
    testWriter("\u20AC 1 sample data.", UTF_8, 300, true, 4)
    testWriter("\u20AC 1 sample data.", UTF_8, 500, false, 5)
    testWriter("The capital of Japan is named \u6771\u4EAC.", SHIFT_JIS, 25, true, 3)
    // Test AztecWriter defaults
    val data = "In ut magna vel mauris malesuada"
    val writer = AztecWriter()
    val matrix = writer.encode(data, BarcodeFormat.AZTEC, 0, 0)
    val aztec = Encoder.encode(data,
        Encoder.DEFAULT_EC_PERCENT, Encoder.DEFAULT_AZTEC_LAYERS)
    val expectedMatrix = aztec.getMatrix()
    assertEquals(matrix, expectedMatrix)
  }

  // synthetic tests (encode-decode round-trip)

  @Test
  fun testEncodeDecode1() {
    testEncodeDecode("Abc123!", true, 1)
  }

  @Test
  fun testEncodeDecode2() {
    testEncodeDecode("Lorem ipsum. http://test/", true, 2)
  }

  @Test
  fun testEncodeDecode3() {
    testEncodeDecode("AAAANAAAANAAAANAAAANAAAANAAAANAAAANAAAANAAAANAAAAN", true, 3)
  }

  @Test
  fun testEncodeDecode4() {
    testEncodeDecode("http://test/~!@#*^%&)__ ;:'\"[]{}\\|-+-=`1029384", true, 4)
  }

  @Test
  fun testEncodeDecode5() {
    testEncodeDecode("http://test/~!@#*^%&)__ ;:'\"[]{}\\|-+-=`1029384756<>/?abc"
        + "Four score and seven our forefathers brought forth", false, 5)
  }

  @Test
  fun testEncodeDecode10() {
    testEncodeDecode("In ut magna vel mauris malesuada dictum. Nulla ullamcorper metus quis diam" +
        " cursus facilisis. Sed mollis quam id justo rutrum sagittis. Donec laoreet rutrum" +
        " est, nec convallis mauris condimentum sit amet. Phasellus gravida, justo et congue" +
        " auctor, nisi ipsum viverra erat, eget hendrerit felis turpis nec lorem. Nulla" +
        " ultrices, elit pellentesque aliquet laoreet, justo erat pulvinar nisi, id" +
        " elementum sapien dolor et diam.", false, 10)
  }

  @Test
  fun testEncodeDecode23() {
    testEncodeDecode("In ut magna vel mauris malesuada dictum. Nulla ullamcorper metus quis diam" +
        " cursus facilisis. Sed mollis quam id justo rutrum sagittis. Donec laoreet rutrum" +
        " est, nec convallis mauris condimentum sit amet. Phasellus gravida, justo et congue" +
        " auctor, nisi ipsum viverra erat, eget hendrerit felis turpis nec lorem. Nulla" +
        " ultrices, elit pellentesque aliquet laoreet, justo erat pulvinar nisi, id" +
        " elementum sapien dolor et diam. Donec ac nunc sodales elit placerat eleifend." +
        " Sed ornare luctus ornare. Vestibulum vehicula, massa at pharetra fringilla, risus" +
        " justo faucibus erat, nec porttitor nibh tellus sed est. Ut justo diam, lobortis eu" +
        " tristique ac, p.In ut magna vel mauris malesuada dictum. Nulla ullamcorper metus" +
        " quis diam cursus facilisis. Sed mollis quam id justo rutrum sagittis. Donec" +
        " laoreet rutrum est, nec convallis mauris condimentum sit amet. Phasellus gravida," +
        " justo et congue auctor, nisi ipsum viverra erat, eget hendrerit felis turpis nec" +
        " lorem. Nulla ultrices, elit pellentesque aliquet laoreet, justo erat pulvinar" +
        " nisi, id elementum sapien dolor et diam. Donec ac nunc sodales elit placerat" +
        " eleifend. Sed ornare luctus ornare. Vestibulum vehicula, massa at pharetra" +
        " fringilla, risus justo faucibus erat, nec porttitor nibh tellus sed est. Ut justo" +
        " diam, lobortis eu tristique ac, p. In ut magna vel mauris malesuada dictum. Nulla" +
        " ullamcorper metus quis diam cursus facilisis. Sed mollis quam id justo rutrum" +
        " sagittis. Donec laoreet rutrum est, nec convallis mauris condimentum sit amet." +
        " Phasellus gravida, justo et congue auctor, nisi ipsum viverra erat, eget hendrerit" +
        " felis turpis nec lorem. Nulla ultrices, elit pellentesque aliquet laoreet, justo" +
        " erat pulvinar nisi, id elementum sapien dolor et diam.", false, 23)
  }

  @Test
  fun testEncodeDecode31() {
    testEncodeDecode("In ut magna vel mauris malesuada dictum. Nulla ullamcorper metus quis diam" +
        " cursus facilisis. Sed mollis quam id justo rutrum sagittis. Donec laoreet rutrum" +
        " est, nec convallis mauris condimentum sit amet. Phasellus gravida, justo et congue" +
        " auctor, nisi ipsum viverra erat, eget hendrerit felis turpis nec lorem. Nulla" +
        " ultrices, elit pellentesque aliquet laoreet, justo erat pulvinar nisi, id" +
        " elementum sapien dolor et diam. Donec ac nunc sodales elit placerat eleifend." +
        " Sed ornare luctus ornare. Vestibulum vehicula, massa at pharetra fringilla, risus" +
        " justo faucibus erat, nec porttitor nibh tellus sed est. Ut justo diam, lobortis eu" +
        " tristique ac, p.In ut magna vel mauris malesuada dictum. Nulla ullamcorper metus" +
        " quis diam cursus facilisis. Sed mollis quam id justo rutrum sagittis. Donec" +
        " laoreet rutrum est, nec convallis mauris condimentum sit amet. Phasellus gravida," +
        " justo et congue auctor, nisi ipsum viverra erat, eget hendrerit felis turpis nec" +
        " lorem. Nulla ultrices, elit pellentesque aliquet laoreet, justo erat pulvinar" +
        " nisi, id elementum sapien dolor et diam. Donec ac nunc sodales elit placerat" +
        " eleifend. Sed ornare luctus ornare. Vestibulum vehicula, massa at pharetra" +
        " fringilla, risus justo faucibus erat, nec porttitor nibh tellus sed est. Ut justo" +
        " diam, lobortis eu tristique ac, p. In ut magna vel mauris malesuada dictum. Nulla" +
        " ullamcorper metus quis diam cursus facilisis. Sed mollis quam id justo rutrum" +
        " sagittis. Donec laoreet rutrum est, nec convallis mauris condimentum sit amet." +
        " Phasellus gravida, justo et congue auctor, nisi ipsum viverra erat, eget hendrerit" +
        " felis turpis nec lorem. Nulla ultrices, elit pellentesque aliquet laoreet, justo" +
        " erat pulvinar nisi, id elementum sapien dolor et diam. Donec ac nunc sodales elit" +
        " placerat eleifend. Sed ornare luctus ornare. Vestibulum vehicula, massa at" +
        " pharetra fringilla, risus justo faucibus erat, nec porttitor nibh tellus sed est." +
        " Ut justo diam, lobortis eu tristique ac, p.In ut magna vel mauris malesuada" +
        " dictum. Nulla ullamcorper metus quis diam cursus facilisis. Sed mollis quam id" +
        " justo rutrum sagittis. Donec laoreet rutrum est, nec convallis mauris condimentum" +
        " sit amet. Phasellus gravida, justo et congue auctor, nisi ipsum viverra erat," +
        " eget hendrerit felis turpis nec lorem. Nulla ultrices, elit pellentesque aliquet" +
        " laoreet, justo erat pulvinar nisi, id elementum sapien dolor et diam. Donec ac" +
        " nunc sodales elit placerat eleifend. Sed ornare luctus ornare. Vestibulum vehicula," +
        " massa at pharetra fringilla, risus justo faucibus erat, nec porttitor nibh tellus" +
        " sed est. Ut justo diam, lobortis eu tris. In ut magna vel mauris malesuada dictum." +
        " Nulla ullamcorper metus quis diam cursus facilisis. Sed mollis quam id justo rutrum" +
        " sagittis. Donec laoreet rutrum est, nec convallis mauris condimentum sit amet." +
        " Phasellus gravida, justo et congue auctor, nisi ipsum viverra erat, eget" +
        " hendrerit felis turpis nec lorem.", false, 31)
  }

  @Test
  fun testGenerateModeMessage() {
    testModeMessage(true, 2, 29, ".X .XXX.. ...X XX.. ..X .XX. .XX.X")
    testModeMessage(true, 4, 64, "XX XXXXXX .X.. ...X ..XX .X.. XX..")
    testModeMessage(false, 21, 660,  "X.X.. .X.X..X..XX .XXX ..X.. .XXX. .X... ..XXX")
    testModeMessage(false, 32, 4096, "XXXXX XXXXXXXXXXX X.X. ..... XXX.X ..X.. X.XXX")
  }

  @Test
  fun testStuffBits() {
    testStuffBits(5, ".X.X. X.X.X .X.X.",
        ".X.X. X.X.X .X.X.")
    testStuffBits(5, ".X.X. ..... .X.X",
        ".X.X. ....X ..X.X")
    testStuffBits(3, "XX. ... ... ..X XXX .X. ..",
        "XX. ..X ..X ..X ..X .XX XX. .X. ..X")
    testStuffBits(6, ".X.X.. ...... ..X.XX",
        ".X.X.. .....X. ..X.XX XXXX.")
    testStuffBits(6, ".X.X.. ...... ...... ..X.X.",
        ".X.X.. .....X .....X ....X. X.XXXX")
    testStuffBits(6, ".X.X.. XXXXXX ...... ..X.XX",
        ".X.X.. XXXXX. X..... ...X.X XXXXX.")
    testStuffBits(6,
        "...... ..XXXX X..XX. .X.... .X.X.X .....X .X.... ...X.X .....X ....XX ..X... ....X. X..XXX X.XX.X",
        ".....X ...XXX XX..XX ..X... ..X.X. X..... X.X... ....X. X..... X....X X..X.. .....X X.X..X XXX.XX .XXXXX")
  }

  @Test
  fun testHighLevelEncode() {
    testHighLevelEncodeString("A. b.",
        // 'A'  P/S   '. ' L/L    b    D/L    '.'
        "...X. ..... ...XX XXX.. ...XX XXXX. XX.X")
    testHighLevelEncodeString("Lorem ipsum.",
        // 'L'  L/L   'o'   'r'   'e'   'm'   ' '   'i'   'p'   's'   'u'   'm'   D/L   '.'
        ".XX.X XXX.. X.... X..XX ..XX. .XXX. ....X .X.X. X...X X.X.. X.XX. .XXX. XXXX. XX.X")
    testHighLevelEncodeString("Lo. Test 123.",
        // 'L'  L/L   'o'   P/S   '. '  U/S   'T'   'e'   's'   't'    D/L   ' '  '1'  '2'  '3'  '.'
        ".XX.X XXX.. X.... ..... ...XX XXX.. X.X.X ..XX. X.X.. X.X.X  XXXX. ...X ..XX .X.. .X.X XX.X")
    testHighLevelEncodeString("Lo...x",
        // 'L'  L/L   'o'   D/L   '.'  '.'  '.'  U/L  L/L   'x'
        ".XX.X XXX.. X.... XXXX. XX.X XX.X XX.X XXX. XXX.. XX..X")
    testHighLevelEncodeString(". x://abc/.",
        //P/S   '. '  L/L   'x'   P/S   ':'   P/S   '/'   P/S   '/'   'a'   'b'   'c'   P/S   '/'   D/L   '.'
        "..... ...XX XXX.. XX..X ..... X.X.X ..... X.X.. ..... X.X.. ...X. ...XX ..X.. ..... X.X.. XXXX. XX.X")
    // Uses Binary/Shift rather than Lower/Shift to save two bits.
    testHighLevelEncodeString("ABCdEFG",
        //'A'   'B'   'C'   B/S    =1    'd'     'E'   'F'   'G'
        "...X. ...XX ..X.. XXXXX ....X .XX..X.. ..XX. ..XXX .X...")

    testHighLevelEncodeString(
        // Found on an airline boarding pass.  Several stretches of Binary shift are
        // necessary to keep the bitcount so low.
        "09  UAG    ^160MEUCIQC0sYS/HpKxnBELR1uB85R20OoqqwFGa0q2uEi"
            + "Ygh6utAIgLl1aBVM4EOTQtMQQYH9M2Z3Dp4qnA/fwWuQ+M8L3V8U=",
        823)
  }

  @Test
  fun testHighLevelEncodeBinary() {
    // binary short form single byte
    testHighLevelEncodeString("N\u0000N",
        // 'N'  B/S    =1   '\0'      N
        ".XXXX XXXXX ....X ........ .XXXX")   // Encode "N" in UPPER

    testHighLevelEncodeString("N\u0000n",
        // 'N'  B/S    =2   '\0'       'n'
        ".XXXX XXXXX ...X. ........ .XX.XXX.")   // Encode "n" in BINARY

    // binary short form consecutive bytes
    testHighLevelEncodeString("N\u0000\u0080 A",
        // 'N'  B/S    =2    '\0'    \u0080   ' '  'A'
        ".XXXX XXXXX ...X. ........ X....... ....X ...X.")

    // binary skipping over single character
    testHighLevelEncodeString("\u0000a\u00FF\u0080 A",
        // B/S  =4    '\0'      'a'     '\3ff'   '\200'   ' '   'A'
        "XXXXX ..X.. ........ .XX....X XXXXXXXX X....... ....X ...X.")

    // getting into binary mode from digit mode
    testHighLevelEncodeString("1234\u0000",
        //D/L   '1'  '2'  '3'  '4'  U/L  B/S    =1    \0
        "XXXX. ..XX .X.. .X.X .XX. XXX. XXXXX ....X ........"
    )

    // Create a string in which every character requires binary
    var sb = StringBuilder()
    for (i in 0..3000) {
      sb.append((128 + (i % 30)).toChar())
    }
    // Test the output generated by Binary/Switch, particularly near the
    // places where the encoding changes: 31, 62, and 2047+31=2078
    for (i in intArrayOf( 1, 2, 3, 10, 29, 30, 31, 32, 33,
                             60, 61, 62, 63, 64, 2076, 2077, 2078, 2079, 2080, 2100 )) {
      // This is the expected length of a binary string of length "i"
      val expectedLength = (8 * i) +
          (if (i <= 31) 10 else if (i <= 62) 20 else if (i <= 2078) 21 else 31)
      // Verify that we are correct about the length.
      testHighLevelEncodeString(sb.substring(0, i), expectedLength)
      if (i != 1 && i != 32 && i != 2079) {
        // The addition of an 'a' at the beginning or end gets merged into the binary code
        // in those cases where adding another binary character only adds 8 or 9 bits to the result.
        // So we exclude the border cases i=1,32,2079
        // A lower case letter at the beginning will be merged into binary mode
        testHighLevelEncodeString('a' + sb.substring(0, i - 1), expectedLength)
        // A lower case letter at the end will also be merged into binary mode
        testHighLevelEncodeString(sb.substring(0, i - 1) + 'a', expectedLength)
      }
      // A lower case letter at both ends will enough to latch us into LOWER.
      testHighLevelEncodeString('a' + sb.substring(0, i) + 'b', expectedLength + 15)
    }

    sb = StringBuilder()
    for (i in 0 until 32) {
      sb.append('§') // § forces binary encoding
    }
    sb[1] = 'A'
    // expect B/S(1) A B/S(30)
    testHighLevelEncodeString(sb.toString(), 5 + 20 + 31 * 8)

    sb = StringBuilder()
    for (i in 0 until 31) {
      sb.append('§')
    }
    sb[1] = 'A'
    // expect B/S(31)
    testHighLevelEncodeString(sb.toString(), 10 + 31 * 8)

    sb = StringBuilder()
    for (i in 0 until 34) {
      sb.append('§')
    }
    sb[1] = 'A'
    // expect B/S(31) B/S(3)
    testHighLevelEncodeString(sb.toString(), 20 + 34 * 8)

    sb = StringBuilder()
    for (i in 0 until 64) {
      sb.append('§')
    }
    sb[30] = 'A'
    // expect B/S(64)
    testHighLevelEncodeString(sb.toString(), 21 + 64 * 8)
  }

  @Test
  fun testHighLevelEncodePairs() {
    // Typical usage
    testHighLevelEncodeString("ABC. DEF\r\n",
        //  A     B    C    P/S   .<sp>   D    E     F    P/S   \r\n
        "...X. ...XX ..X.. ..... ...XX ..X.X ..XX. ..XXX ..... ...X.")

    // We should latch to PUNCT mode, rather than shift.  Also check all pairs
    testHighLevelEncodeString("A. : , \r\n",
        // 'A'    M/L   P/L   ". "  ": "   ", " "\r\n"
        "...X. XXX.X XXXX. ...XX ..X.X  ..X.. ...X.")

    // Latch to DIGIT rather than shift to PUNCT
    testHighLevelEncodeString("A. 1234",
        // 'A'  D/L   '.'  ' '  '1' '2'   '3'  '4'
        "...X. XXXX. XX.X ...X ..XX .X.. .X.X .X X.")
    // Don't bother leaving Binary Shift.
    testHighLevelEncodeString("A\u0080. \u0080",
        // 'A'  B/S    =2    \200      "."     " "     \200
        "...X. XXXXX ..X.. X....... ..X.XXX. ..X..... X.......")
  }

  @Test
  fun testUserSpecifiedLayers() {
    assertFailsWith<IllegalArgumentException> {
      doTestUserSpecifiedLayers(33)
    }
  }

  @Test
  fun testUserSpecifiedLayers2() {
    assertFailsWith<IllegalArgumentException> {
      doTestUserSpecifiedLayers(-1)
    }
  }

  private fun doTestUserSpecifiedLayers(userSpecifiedLayers: Int) {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    var aztec = Encoder.encode(alphabet, 25, -2)
    assertEquals(2, aztec.getLayers())
    assertTrue(aztec.isCompact())

    aztec = Encoder.encode(alphabet, 25, 32)
    assertEquals(32, aztec.getLayers())
    assertFalse(aztec.isCompact())

    Encoder.encode(alphabet, 25, userSpecifiedLayers)
  }

  @Test
  fun testBorderCompact4CaseFailed() {
    assertFailsWith<IllegalArgumentException> {
      // Compact(4) con hold 608 bits of information, but at most 504 can be data.  Rest must
      // be error correction
      val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
      // encodes as 26 * 5 * 4 = 520 bits of data
      val alphabet4 = alphabet + alphabet + alphabet + alphabet
      Encoder.encode(alphabet4, 0, -4)
    }
  }

  @Test
  fun testBorderCompact4Case() {
    // Compact(4) con hold 608 bits of information, but at most 504 can be data.  Rest must
    // be error correction
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    // encodes as 26 * 5 * 4 = 520 bits of data
    val alphabet4 = alphabet + alphabet + alphabet + alphabet

    // If we just try to encode it normally, it will go to a non-compact 4 layer
    var aztecCode = Encoder.encode(alphabet4, 0, Encoder.DEFAULT_AZTEC_LAYERS)
    assertFalse(aztecCode.isCompact())
    assertEquals(4, aztecCode.getLayers())

    // But shortening the string to 100 bytes (500 bits of data), compact works fine, even if we
    // include more error checking.
    aztecCode = Encoder.encode(alphabet4.substring(0, 100), 10, Encoder.DEFAULT_AZTEC_LAYERS)
    assertTrue(aztecCode.isCompact())
    assertEquals(4, aztecCode.getLayers())
  }

  @Test
  fun testEncodeReferenceGridComplete() {
    // Regression test for https://github.com/zxing/zxing/issues/2115
    // A 12-layer full Aztec symbol is 67x67 modules and, per ISO/IEC 24778, must carry a
    // complete reference grid with lines every 16 modules. Previously the outermost grid
    // lines (one module in from each edge) were dropped because the drawing loop stopped one
    // iteration short whenever (baseMatrixSize / 2 - 1) was an exact multiple of 15.
    val aztec = Encoder.encode("Hello world", Encoder.DEFAULT_EC_PERCENT, 12)
    assertFalse(aztec.isCompact(), "Expected a full (non-compact) symbol")
    assertEquals(12, aztec.getLayers(), "Unexpected nr. of layers")
    val matrix = aztec.getMatrix()!!
    val size = matrix.getWidth()
    assertEquals(67, size, "Unexpected symbol size")

    // The outermost reference grid lines lie at coordinate 1 and size - 2. Along a grid line
    // the encoder draws dark modules on every other position (matching the parity of the
    // symbol centre); the interleaving positions stay light. A grid line is an exclusive
    // reference column/row, so no data modules land on it.
    val parity = (size / 2) and 1
    for (coord in intArrayOf(1, size - 2)) {
      for (k in 0 until size) {
        val expectedDark = (k and 1) == parity
        assertEquals(expectedDark, matrix.get(coord, k), "reference grid column x=" + coord + ", y=" + k)
        assertEquals(expectedDark, matrix.get(k, coord), "reference grid row y=" + coord + ", x=" + k)
      }
    }
  }

  // Helper routines

  private fun testEncode(data: String, compact: Boolean, layers: Int, expected: String) {
    val aztec = Encoder.encode(data, 33, Encoder.DEFAULT_AZTEC_LAYERS)
    assertEquals(compact, aztec.isCompact(), "Unexpected symbol format (compact)")
    assertEquals(layers, aztec.getLayers(), "Unexpected nr. of layers")
    val matrix = aztec.getMatrix()!!
    assertEquals(expected, matrix.toString(), "encode() failed")
  }

  private fun testEncodeDecode(data: String, compact: Boolean, layers: Int) {
    val aztec = Encoder.encode(data, 25, Encoder.DEFAULT_AZTEC_LAYERS)
    assertEquals(compact, aztec.isCompact(), "Unexpected symbol format (compact)")
    assertEquals(layers, aztec.getLayers(), "Unexpected nr. of layers")
    val matrix = aztec.getMatrix()!!
    var r =
        AztecDetectorResult(matrix, NO_POINTS, aztec.isCompact(), aztec.getCodeWords(), aztec.getLayers(), 0)
    var res = Decoder().decode(r)
    assertEquals(data, res.getText())
    // Check error correction by introducing a few minor errors
    val random = getPseudoRandom()
    matrix.flip(random.nextInt(matrix.getWidth()), random.nextInt(2))
    matrix.flip(random.nextInt(matrix.getWidth()), matrix.getHeight() - 2 + random.nextInt(2))
    matrix.flip(random.nextInt(2), random.nextInt(matrix.getHeight()))
    matrix.flip(matrix.getWidth() - 2 + random.nextInt(2), random.nextInt(matrix.getHeight()))
    r = AztecDetectorResult(matrix, NO_POINTS, aztec.isCompact(), aztec.getCodeWords(), aztec.getLayers(), 0)
    res = Decoder().decode(r)
    assertEquals(data, res.getText())
  }

  private fun testWriter(data: String, charset: KiteCharset?, eccPercent: Int, compact: Boolean, layers: Int) {
    // Perform an encode-decode round-trip because it can be lossy.
    val hints = HashMap<EncodeHintType, Any>()
    if (null != charset) {
      hints.put(EncodeHintType.CHARACTER_SET, charset.name)
    }
    hints.put(EncodeHintType.ERROR_CORRECTION, eccPercent)
    val writer = AztecWriter()
    val matrix = writer.encode(data, BarcodeFormat.AZTEC, 0, 0, hints)
    val aztec = Encoder.encode(data, eccPercent,
        Encoder.DEFAULT_AZTEC_LAYERS, charset)
    assertEquals(compact, aztec.isCompact(), "Unexpected symbol format (compact)")
    assertEquals(layers, aztec.getLayers(), "Unexpected nr. of layers")
    val matrix2 = aztec.getMatrix()
    assertEquals(matrix, matrix2)
    var r =
        AztecDetectorResult(matrix, NO_POINTS, aztec.isCompact(), aztec.getCodeWords(), aztec.getLayers(), 0)
    var res = Decoder().decode(r)
    assertEquals(data, res.getText())
    // Check error correction by introducing up to eccPercent/2 errors
    val ecWords = aztec.getCodeWords() * eccPercent / 100 / 2
    val random = getPseudoRandom()
    for (i in 0 until ecWords) {
      // don't touch the core
      val x = if (random.nextBoolean()) random.nextInt(aztec.getLayers() * 2)
              else matrix.getWidth() - 1 - random.nextInt(aztec.getLayers() * 2)
      val y = if (random.nextBoolean()) random.nextInt(aztec.getLayers() * 2)
              else matrix.getHeight() - 1 - random.nextInt(aztec.getLayers() * 2)
      matrix.flip(x, y)
    }
    r = AztecDetectorResult(matrix, NO_POINTS, aztec.isCompact(), aztec.getCodeWords(), aztec.getLayers(), 0)
    res = Decoder().decode(r)
    assertEquals(data, res.getText())
  }

  private fun getPseudoRandom(): JavaRandom {
    return JavaRandom(0xDEADBEEF.toInt())
  }

  private fun testModeMessage(compact: Boolean, layers: Int, words: Int, expected: String) {
    val input = Encoder.generateModeMessage(compact, layers, words)
    assertEquals(stripSpace(expected), stripSpace(input.toString()), "generateModeMessage() failed")
  }

  private fun testStuffBits(wordSize: Int, bits: String, expected: String) {
    val input = toBitArray(bits)
    val stuffed = Encoder.stuffBits(input, wordSize)
    assertEquals(stripSpace(expected), stripSpace(stuffed.toString()), "stuffBits() failed for input string: " + bits)
  }


  private fun testHighLevelEncodeString(s: String, expectedBits: String) {
    val bits = HighLevelEncoder(s.toBytes(KiteCharsets.ISO_8859_1)).encode()
    val receivedBits = stripSpace(bits.toString())
    assertEquals(stripSpace(expectedBits), receivedBits, "highLevelEncode() failed for input string: " + s)
    assertEquals(s, Decoder.highLevelDecode(toBooleanArray(bits)))
  }

  private fun testHighLevelEncodeString(s: String, expectedReceivedBits: Int) {
    val bits = HighLevelEncoder(s.toBytes(KiteCharsets.ISO_8859_1)).encode()
    val receivedBitCount = stripSpace(bits.toString()).length
    assertEquals(expectedReceivedBits, receivedBitCount, "highLevelEncode() failed for input string: " + s)
    assertEquals(s, Decoder.highLevelDecode(toBooleanArray(bits)))
  }

  companion object {
    fun toBitArray(bits: CharSequence): BitArray {
      val input = BitArray()
      val str = bits.filter { it == '.' || it == 'X' }
      for (aStr in str) {
        input.appendBit(aStr == 'X')
      }
      return input
    }

    fun stripSpace(s: String): String {
      return s.filterNot { it.isWhitespace() }
    }

    fun toBooleanArray(bitArray: BitArray): BooleanArray {
      val result = BooleanArray(bitArray.getSize())
      for (i in 0 until result.size) {
        result[i] = bitArray.get(i)
      }
      return result
    }
  }
}
