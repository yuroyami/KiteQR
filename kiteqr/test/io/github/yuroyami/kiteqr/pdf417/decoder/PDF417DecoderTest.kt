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

package io.github.yuroyami.kiteqr.pdf417.decoder

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.JavaRandom
import io.github.yuroyami.kiteqr.WriterException
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import io.github.yuroyami.kiteqr.pdf417.PDF417ResultMetadata
import io.github.yuroyami.kiteqr.pdf417.encoder.Compaction
import io.github.yuroyami.kiteqr.pdf417.encoder.PDF417HighLevelEncoderTestAdapter
import kotlin.math.pow
import kotlin.test.*

/**
 * Tests [DecodedBitStreamParser].
 */
class PDF417DecoderTest {

  /**
   * Tests the first sample given in ISO/IEC 15438:2015(E) - Annex H.4
   */
  @Test
  fun testStandardSample1() {
    val resultMetadata = PDF417ResultMetadata()
    val sampleCodes = intArrayOf(20, 928, 111, 100, 17, 53, 923, 1, 111, 104, 923, 3, 64, 416, 34, 923, 4, 258, 446, 67,
      // we should never reach these
      1000, 1000, 1000)

    DecodedBitStreamParser.decodeMacroBlock(sampleCodes, 2, resultMetadata)

    assertEquals(0, resultMetadata.getSegmentIndex())
    assertEquals("017053", resultMetadata.getFileId())
    assertFalse(resultMetadata.isLastSegment())
    assertEquals(4, resultMetadata.getSegmentCount())
    assertEquals("CEN BE", resultMetadata.getSender())
    assertEquals("ISO CH", resultMetadata.getAddressee())

    val optionalData = resultMetadata.getOptionalData()
    assertEquals(1, optionalData!![0], "first element of optional array should be the first field identifier")
    assertEquals(67, optionalData!![optionalData!!.size - 1], "last element of optional array should be the last codeword of the last field")
  }

  /**
   * The numeric file ID is built with three-digit groups; this must use Latin digits regardless of
   * the JVM default locale.
   */
  @Test
  fun testFileIdLocaleIndependent() {
    val sampleCodes = intArrayOf(20, 928, 111, 100, 17, 53, 923, 1, 111, 104, 923, 3, 64, 416, 34, 923, 4, 258, 446, 67,
      1000, 1000, 1000)
    // The original switches the default locale of the JVM. Common code has none to switch.
    val resultMetadata = PDF417ResultMetadata()
    DecodedBitStreamParser.decodeMacroBlock(sampleCodes, 2, resultMetadata)
    assertEquals("017053", resultMetadata.getFileId())
  }

  /**
   * Tests the second given in ISO/IEC 15438:2015(E) - Annex H.4
   */
  @Test
  fun testStandardSample2() {
    val resultMetadata = PDF417ResultMetadata()
    val sampleCodes = intArrayOf(11, 928, 111, 103, 17, 53, 923, 1, 111, 104, 922,
      // we should never reach these
      1000, 1000, 1000)

    DecodedBitStreamParser.decodeMacroBlock(sampleCodes, 2, resultMetadata)

    assertEquals(3, resultMetadata.getSegmentIndex())
    assertEquals("017053", resultMetadata.getFileId())
    assertTrue(resultMetadata.isLastSegment())
    assertEquals(4, resultMetadata.getSegmentCount())
    assertNull(resultMetadata.getAddressee())
    assertNull(resultMetadata.getSender())

    val optionalData = resultMetadata.getOptionalData()
    assertEquals(1, optionalData!![0], "first element of optional array should be the first field identifier")
    assertEquals(104, optionalData!![optionalData!!.size - 1], "last element of optional array should be the last codeword of the last field")
  }

  /**
   * Tests the example given in ISO/IEC 15438:2015(E) - Annex H.6
   */
  @Test
  fun testStandardSample3() {
    val resultMetadata = PDF417ResultMetadata()
    val sampleCodes = intArrayOf(7, 928, 111, 100, 100, 200, 300,
      0) // Final dummy ECC codeword required to avoid ArrayIndexOutOfBounds

    DecodedBitStreamParser.decodeMacroBlock(sampleCodes, 2, resultMetadata)

    assertEquals(0, resultMetadata.getSegmentIndex())
    assertEquals("100200300", resultMetadata.getFileId())
    assertFalse(resultMetadata.isLastSegment())
    assertEquals(-1, resultMetadata.getSegmentCount())
    assertNull(resultMetadata.getAddressee())
    assertNull(resultMetadata.getSender())
    assertNull(resultMetadata.getOptionalData())

    // Check that symbol containing no data except Macro is accepted (see note in Annex H.2)
    val decoderResult = DecodedBitStreamParser.decode(sampleCodes, "0")
    assertEquals("", decoderResult.getText())
    assertNotNull(decoderResult.getOther())
  }

  @Test
  fun testSampleWithFilename() {
    val sampleCodes = intArrayOf(23, 477, 928, 111, 100, 0, 252, 21, 86, 923, 0, 815, 251, 133, 12, 148, 537, 593,
        599, 923, 1, 111, 102, 98, 311, 355, 522, 920, 779, 40, 628, 33, 749, 267, 506, 213, 928, 465, 248,
        493, 72, 780, 699, 780, 493, 755, 84, 198, 628, 368, 156, 198, 809, 19, 113)
    val resultMetadata = PDF417ResultMetadata()

    DecodedBitStreamParser.decodeMacroBlock(sampleCodes, 3, resultMetadata)

    assertEquals(0, resultMetadata.getSegmentIndex())
    assertEquals("000252021086", resultMetadata.getFileId())
    assertFalse(resultMetadata.isLastSegment())
    assertEquals(2, resultMetadata.getSegmentCount())
    assertNull(resultMetadata.getAddressee())
    assertNull(resultMetadata.getSender())
    assertEquals("filename.txt", resultMetadata.getFileName())
  }

  @Test
  fun testSampleWithNumericValues() {
    val sampleCodes = intArrayOf(25, 477, 928, 111, 100, 0, 252, 21, 86, 923, 2, 2, 0, 1, 0, 0, 0, 923, 5, 130, 923,
        6, 1, 500, 13, 0)
    val resultMetadata = PDF417ResultMetadata()

    DecodedBitStreamParser.decodeMacroBlock(sampleCodes, 3, resultMetadata)

    assertEquals(0, resultMetadata.getSegmentIndex())
    assertEquals("000252021086", resultMetadata.getFileId())
    assertFalse(resultMetadata.isLastSegment())

    assertEquals(180980729000000L, resultMetadata.getTimestamp())
    assertEquals(30, resultMetadata.getFileSize())
    assertEquals(260013, resultMetadata.getChecksum())
  }

  @Test
  fun testSampleWithMacroTerminatorOnly() {
    val sampleCodes = intArrayOf(7, 477, 928, 222, 198, 0, 922)
    val resultMetadata = PDF417ResultMetadata()

    DecodedBitStreamParser.decodeMacroBlock(sampleCodes, 3, resultMetadata)

    assertEquals(99998, resultMetadata.getSegmentIndex())
    assertEquals("000", resultMetadata.getFileId())
    assertTrue(resultMetadata.isLastSegment())
    assertEquals(-1, resultMetadata.getSegmentCount())
    assertNull(resultMetadata.getOptionalData())
  }

  @Test
  fun testSampleWithBadSequenceIndexMacro() {
    assertFailsWith<FormatException> {
      val sampleCodes = intArrayOf(3, 928, 222, 0)
      val resultMetadata = PDF417ResultMetadata()
      DecodedBitStreamParser.decodeMacroBlock(sampleCodes, 2, resultMetadata)
    }
  }

  @Test
  fun testSampleWithNoFileIdMacro() {
    assertFailsWith<FormatException> {
      val sampleCodes = intArrayOf(4, 928, 222, 198, 0)
      val resultMetadata = PDF417ResultMetadata()
      DecodedBitStreamParser.decodeMacroBlock(sampleCodes, 2, resultMetadata)
    }
  }

  @Test
  fun testSampleWithNoDataNoMacro() {
    assertFailsWith<FormatException> {
      val sampleCodes = intArrayOf(3, 899, 899, 0)
      DecodedBitStreamParser.decode(sampleCodes, "0")
    }
  }

  @Test
  fun testTextCompactionModeShiftAtEnd() {
    assertFailsWith<FormatException> {
      // mode shift to byte compaction (913) as the final codeword, no value follows
      DecodedBitStreamParser.decode(intArrayOf(3, 65, 913), "0")
    }
  }

  @Test
  fun testTextCompactionEciAtEnd() {
    assertFailsWith<FormatException> {
      // ECI charset marker (927) as the final codeword, no charset value follows
      DecodedBitStreamParser.decode(intArrayOf(3, 65, 927), "0")
    }
  }

  @Test
  fun testByteCompactionLeadingEciAtEnd() {
    assertFailsWith<FormatException> {
      DecodedBitStreamParser.decode(intArrayOf(3, 901, 927), "0")
    }
  }

  @Test
  fun testByteCompactionEciAtEnd() {
    assertFailsWith<FormatException> {
      DecodedBitStreamParser.decode(intArrayOf(5, 901, 65, 66, 927), "0")
    }
  }

  @Test
  fun testModeShiftToByteAtEnd() {
    assertFailsWith<FormatException> {
      DecodedBitStreamParser.decode(intArrayOf(4, 901, 65, 913), "0")
    }
  }

  @Test
  fun testEciCharsetAtEnd() {
    assertFailsWith<FormatException> {
      DecodedBitStreamParser.decode(intArrayOf(5, 902, 1, 200, 927), "0")
    }
  }

  @Test
  fun testUppercase() {
    //encodeDecode("", 0);
    performEncodeTest('A', intArrayOf( 3, 4, 5, 6, 4, 4, 5, 5))
  }

  @Test
  fun testNumeric() {
    performEncodeTest('1', intArrayOf( 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 7, 7, 8, 8, 8, 9, 9, 9, 10, 10))
  }

  @Test
  fun testByte() {
    performEncodeTest('\u00c4', intArrayOf( 3, 4, 5, 6, 7, 7, 8))
  }

  @Test
  fun testUppercaseLowercaseMix1() {
    encodeDecode("aA", 4)
    encodeDecode("aAa", 5)
    encodeDecode("Aa", 4)
    encodeDecode("Aaa", 5)
    encodeDecode("AaA", 5)
    encodeDecode("AaaA", 6)
    encodeDecode("Aaaa", 6)
    encodeDecode("AaAaA", 5)
    encodeDecode("AaaAaaA", 6)
    encodeDecode("AaaAAaaA", 7)
  }

  @Test
  fun testPunctuation() {
    performEncodeTest(';', intArrayOf( 3, 4, 5, 6, 6, 7, 8))
    encodeDecode(";;;;;;;;;;;;;;;;", 17)
  }

  @Test
  fun testUppercaseLowercaseMix2() {
    performPermutationTest(charArrayOf('A', 'a'), 10, 8972)
  }

  @Test
  fun testUppercaseNumericMix() {
    performPermutationTest(charArrayOf('A', '1'), 14, 192510)
  }

  @Test
  fun testUppercaseMixedMix() {
    performPermutationTest(charArrayOf('A', '1', ' ', ';'), 7, 106060)
  }

  @Test
  fun testUppercasePunctuationMix() {
    performPermutationTest(charArrayOf('A', ';'), 10, 8967)
  }

  @Test
  fun testUppercaseByteMix() {
    performPermutationTest(charArrayOf('A', '\u00c4'), 10, 11222)
  }

  @Test
  fun testLowercaseByteMix() {
    performPermutationTest(charArrayOf('a', '\u00c4'), 10, 11233)
  }

  fun testUppercaseLowercaseNumericMix() {
    performPermutationTest(charArrayOf('A', 'a', '1'), 7, 15491)
  }

  @Test
  fun testUppercaseLowercasePunctuationMix() {
    performPermutationTest(charArrayOf('A', 'a', ';'), 7, 15491)
  }

  @Test
  fun testUppercaseLowercaseByteMix() {
    performPermutationTest(charArrayOf('A', 'a', '\u00c4'), 7, 17288)
  }

  @Test
  fun testLowercasePunctuationByteMix() {
    performPermutationTest(charArrayOf('a', ';', '\u00c4'), 7, 17427)
  }

  @Test
  fun testUppercaseLowercaseNumericPunctuationMix() {
    performPermutationTest(charArrayOf('A', 'a', '1', ';'), 7, 120479)
  }

  @Test
  fun testBinaryData() {
    val bytes = ByteArray(500)
    val random = JavaRandom(0)
    var total = 0
    for (i in 0 until 10000) {
      random.nextBytes(bytes)
      total += encodeDecode(KiteCharsets.ISO_8859_1.decode(bytes))
    }
    assertEquals(4190044, total)
  }

  @Test
  fun testECIEnglishHiragana() {
    //multi ECI UTF-8, UTF-16 and ISO-8859-1
    performECITest(charArrayOf('a', '1', '\u3040'), floatArrayOf(20f, 1f, 10f), 105825, 110914)
  }

  @Test
  fun testECIEnglishKatakana() {
    //multi ECI UTF-8, UTF-16 and ISO-8859-1
    performECITest(charArrayOf('a', '1', '\u30a0'), floatArrayOf(20f, 1f, 10f), 109177, 110914)
  }

  @Test
  fun testECIEnglishHalfWidthKatakana() {
    //single ECI
    performECITest(charArrayOf('a', '1', '\uff80'), floatArrayOf(20f, 1f, 10f), 80617, 110914)
  }

  @Test
  fun testECIEnglishChinese() {
    //single ECI
    performECITest(charArrayOf('a', '1', '\u4e00'), floatArrayOf(20f, 1f, 10f), 95797, 110914)
  }

  @Test
  fun testECIGermanCyrillic() {
    //single ECI since the German Umlaut is in ISO-8859-1
    performECITest(charArrayOf('a', '1', '\u00c4', '\u042f'), floatArrayOf(20f, 1f, 1f, 10f), 80755, 96007)
  }

  @Test
  fun testECIEnglishCzechCyrillic1() {
    //multi ECI between ISO-8859-2 and ISO-8859-5
    performECITest(charArrayOf('a', '1', '\u010c', '\u042f'), floatArrayOf(10f, 1f, 10f, 10f), 102824, 124525)
  }

  @Test
  fun testECIEnglishCzechCyrillic2() {
    //multi ECI between ISO-8859-2 and ISO-8859-5
    performECITest(charArrayOf('a', '1', '\u010c', '\u042f'), floatArrayOf(40f, 1f, 10f, 10f), 81321, 88236)
  }

  @Test
  fun testECIEnglishArabicCyrillic() {
    //multi ECI between UTF-8 (ISO-8859-6 is excluded in CharacterSetECI) and ISO-8859-5
    performECITest(charArrayOf('a', '1', '\u0620', '\u042f'), floatArrayOf(10f, 1f, 10f, 10f), 118510, 124525)
  }

  @Test
  fun testBinaryMultiECI() {
    //Test the cases described in 5.5.5.3 "ECI and Byte Compaction mode using latch 924 and 901"
    performDecodeTest(intArrayOf(5, 927, 4, 913, 200), "\u010c")
    performDecodeTest(intArrayOf(9, 927, 4, 913, 200, 927, 7, 913, 207), "\u010c\u042f")
    performDecodeTest(intArrayOf(9, 927, 4, 901, 200, 927, 7, 901, 207), "\u010c\u042f")
    performDecodeTest(intArrayOf(8, 927, 4, 901, 200, 927, 7, 207), "\u010c\u042f")
    performDecodeTest(intArrayOf(14, 927, 4, 901, 200, 927, 7, 207, 927, 4, 200, 927, 7, 207),
         "\u010c\u042f\u010c\u042f")
    performDecodeTest(intArrayOf(16, 927, 4, 924, 336, 432, 197, 51, 300, 927, 7, 348, 231, 311, 858, 567),
        "\u010c\u010c\u010c\u010c\u010c\u010c\u042f\u042f\u042f\u042f\u042f\u042f")
  }

  private fun encodeDecode(input: String, expectedLength: Int?) {
    assertEquals(expectedLength, encodeDecode(input))
  }

  private fun encodeDecode(input: String): Int {
    return encodeDecode(input, null, false, true)
  }

  private fun encodeDecode(input: String, charset: KiteCharset?, autoECI: Boolean, decode: Boolean): Int {
    val s = PDF417HighLevelEncoderTestAdapter.encodeHighLevel(input, Compaction.AUTO, charset, autoECI)
    if (decode) {
      val codewords = IntArray(s.length + 1)
      codewords[0] = codewords.size
      for (i in 1 until codewords.size) {
        codewords[i] = s[i - 1].code
      }
      performDecodeTest(codewords, input)
    }
    return s.length + 1
  }

  private fun getEndIndex(length: Int, chars: CharArray): Int {
    val decimalLength = kotlin.math.log10(chars.size.toDouble())
    return kotlin.math.ceil(10.0.pow(decimalLength * length)).toInt()
  }

  private fun generatePermutation(index: Int, length: Int, chars: CharArray): String {
    val N = chars.size
    var baseNNumber = index.toString(N)
    while (baseNNumber.length < length) {
      baseNNumber = "0" + baseNNumber
    }
    var prefix = ""
    for (i in 0 until baseNNumber.length) {
      prefix += chars[baseNNumber[i] - '0']
    }
    return prefix
  }

  private fun performPermutationTest(chars: CharArray, length: Int, expectedTotal: Int) {
    val endIndex = getEndIndex(length, chars)
    var total = 0
    for (i in 0 until endIndex) {
      total += encodeDecode(generatePermutation(i, length, chars))
    }
    assertEquals(expectedTotal, total)
  }

  private fun performEncodeTest(c: Char, expectedLengths: IntArray) {
    for (i in 0 until expectedLengths.size) {
      val sb = StringBuilder()
      for (j in 0..i) {
        sb.append(c)
      }
      encodeDecode(sb.toString(), expectedLengths[i])
    }
  }

  private fun performDecodeTest(codewords: IntArray, expectedResult: String) {
    val result = DecodedBitStreamParser.decode(codewords, "0")
    assertEquals(expectedResult, result.getText())
  }

  private fun performECITest(chars: CharArray, weights: FloatArray, expectedMinLength: Int, expectedUTFLength: Int) {
    val random = JavaRandom(0)
    var minLength = 0
    var utfLength = 0
    for (i in 0 until 1000) {
      val s = generateText(random, 100, chars, weights)
      minLength += encodeDecode(s, null, true, true)
      utfLength += encodeDecode(s, KiteCharsets.UTF_8, false, true)
    }
    assertEquals(expectedMinLength, minLength)
    assertEquals(expectedUTFLength, utfLength)
  }

  private fun generateText(random: JavaRandom, maxWidth: Int, chars: CharArray, weights: FloatArray): String {
    val result = StringBuilder()
    val maxWordWidth = 7
    var total = 0f
    for (i in 0 until weights.size) {
      total += weights[i]
    }
    for (i in 0 until weights.size) {
      weights[i] /= total
    }
    var cnt = 0
    do {
      var maxValue = 0f
      var maxIndex = 0
      for (j in 0 until weights.size) {
        val value: Float = random.nextFloat() * weights[j]
        if (value > maxValue) {
          maxValue = value
          maxIndex = j
        }
      }
      val wordLength: Float = maxWordWidth * random.nextFloat()
      if (wordLength > 0 && result.length > 0) {
        result.append(' ')
      }
      for (j in 0 until kotlin.math.ceil(wordLength).toInt()) {
        var c: Char = chars[maxIndex]
        if (j == 0 && c >= 'a' && c <= 'z' && random.nextBoolean()) {
          c = 'A' + (c - 'a')
        }
        result.append(c)
      }
      if (cnt % 2 != 0 && random.nextBoolean()) {
        result.append('.')
      }
      cnt++
    } while (result.length < maxWidth - maxWordWidth)
    return result.toString()
  }
}
