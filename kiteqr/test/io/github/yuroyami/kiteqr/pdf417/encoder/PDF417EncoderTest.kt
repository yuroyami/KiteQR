/*
 * Copyright (C) 2014 ZXing authors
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

package io.github.yuroyami.kiteqr.pdf417.encoder

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.EncodeHintType
import io.github.yuroyami.kiteqr.MultiFormatWriter
import io.github.yuroyami.kiteqr.WriterException
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import io.github.yuroyami.kiteqr.pdf417.PDF417Writer
import kotlin.test.*

/**
 * Tests [PDF417HighLevelEncoder].
 */
class PDF417EncoderTest {

  private val PDF417PFX = "\u039f\u001A\u0385"

  @Test
  fun testEncodeAuto() {
    val input = "ABCD"
    assertEquals(PDF417PFX + input, checkEncodeAutoWithSpecialChars(input, Compaction.AUTO))
  }
  
  @Test
  fun testEncodeAutoWithSpecialChars() {
    // Just check if this does not throw an exception
    checkEncodeAutoWithSpecialChars("1%§s ?aG\$", Compaction.AUTO)
    checkEncodeAutoWithSpecialChars("日本語", Compaction.AUTO)
    checkEncodeAutoWithSpecialChars("₸ 5555", Compaction.AUTO)
    checkEncodeAutoWithSpecialChars("€ 123,45", Compaction.AUTO)
    checkEncodeAutoWithSpecialChars("€ 123,45", Compaction.BYTE)
    checkEncodeAutoWithSpecialChars("123,45", Compaction.TEXT)

    // Greek alphabet
    val cp437 = KiteCharsets.forName("IBM437")!!
    val cp437Array = byteArrayOf(224.toByte(),225.toByte(),226.toByte(),227.toByte(),228.toByte()) //αßΓπΣ
    val greek = cp437.decode(cp437Array)
    assertEquals("αßΓπΣ", greek)
    checkEncodeAutoWithSpecialChars(greek, Compaction.AUTO)
    checkEncodeAutoWithSpecialChars(greek, Compaction.BYTE)
    PDF417HighLevelEncoder.encodeHighLevel(greek, Compaction.AUTO, cp437, true)
    PDF417HighLevelEncoder.encodeHighLevel(greek, Compaction.AUTO, cp437, false)
    
    try {
      // detect when a TEXT Compaction is applied to a non text input
      checkEncodeAutoWithSpecialChars("€ 123,45", Compaction.TEXT)
    } catch (e: WriterException) {
      assertNotNull(e.message)
      assertTrue(e.message!!.contains("8364"))
      assertTrue(e.message!!.contains("Compaction.TEXT"))
      assertTrue(e.message!!.contains("Compaction.AUTO"))
    }
    
    try {
      // detect when a TEXT Compaction is applied to a non text input
      val input = "Hello! " + 128.toChar()
      checkEncodeAutoWithSpecialChars(input, Compaction.TEXT)
    } catch (e: WriterException) {
      assertNotNull(e.message)
      assertTrue(e.message!!.contains("128"))
      assertTrue(e.message!!.contains("Compaction.TEXT"))
      assertTrue(e.message!!.contains("Compaction.AUTO"))
    }

    try {
      // detect when a TEXT Compaction is applied to a non text input
      // https://github.com/zxing/zxing/issues/1761
      val content = "€ 123,45"
      val hints = HashMap<EncodeHintType, Any>()
      hints.put(EncodeHintType.ERROR_CORRECTION, 4)
      hints.put(EncodeHintType.PDF417_DIMENSIONS, Dimensions(7, 7, 1, 300))
      hints.put(EncodeHintType.MARGIN, 0)
      hints.put(EncodeHintType.CHARACTER_SET, "ISO-8859-15")
      hints.put(EncodeHintType.PDF417_COMPACTION, Compaction.TEXT)
      
      MultiFormatWriter().encode(content, BarcodeFormat.PDF_417, 200, 100, hints)
    } catch (e: WriterException) {
      assertNotNull(e.message)
      assertTrue(e.message!!.contains("8364"))
      assertTrue(e.message!!.contains("Compaction.TEXT"))
      assertTrue(e.message!!.contains("Compaction.AUTO"))
    }
  }
  
  fun checkEncodeAutoWithSpecialChars(input: String, compaction: Compaction): String {
    return PDF417HighLevelEncoder.encodeHighLevel(input, compaction, KiteCharsets.UTF_8, false)
  }

  @Test
  fun testCheckCharset() {
    val input = "Hello!"
    val errorMessage = "a message that only this test uses"
    
    // no exception
    PDF417HighLevelEncoder.checkCharset(input,255,errorMessage)
    PDF417HighLevelEncoder.checkCharset(input,1255,errorMessage)
    PDF417HighLevelEncoder.checkCharset(input,111,errorMessage)
    
    try {
      // should throw an exception for character 'o' because it exceeds upper limit 110
      PDF417HighLevelEncoder.checkCharset(input,110,errorMessage)
    } catch (e: WriterException) {
      assertNotNull(e.message)
      assertTrue(e.message!!.contains("111"))
      assertTrue(e.message!!.contains(errorMessage))
    }
  }
  
  @Test
  fun testEncodeIso88591WithSpecialChars() {
    // Just check if this does not throw an exception
    PDF417HighLevelEncoder.encodeHighLevel("asdfg§asd", Compaction.AUTO, KiteCharsets.ISO_8859_1, false)
  }

  @Test
  fun testEncodeText() {
    val encoded = PDF417HighLevelEncoder.encodeHighLevel(
        "ABCD", Compaction.TEXT, KiteCharsets.UTF_8, false)
    assertEquals("Ο\u001A\u0001?", encoded)
  }

  @Test
  fun testEncodeNumeric() {
    val encoded = PDF417HighLevelEncoder.encodeHighLevel(
        "1234", Compaction.NUMERIC, KiteCharsets.UTF_8, false)
    assertEquals("\u039f\u001A\u0386\u000C\u01b2", encoded)
  }

  @Test
  fun testEncodeByte() {
    val encoded = PDF417HighLevelEncoder.encodeHighLevel(
        "abcd", Compaction.BYTE, KiteCharsets.UTF_8, false)
    assertEquals("\u039f\u001A\u0385abcd", encoded)
  }

  @Test
  fun testEncodeEmptyString() {
    assertFailsWith<WriterException> {
      PDF417HighLevelEncoder.encodeHighLevel("", Compaction.AUTO, null, false)
    }
  }

  @Test
  fun testDimensions() {
    // test https://github.com/zxing/zxing/issues/1831
    val input = "0000000001000000022200000003330444400888888881010101010"
    testDimensions(input, Dimensions(1,  30,  7, 10))
    testDimensions(input, Dimensions(1,  40,  1,  7))
    testDimensions(input, Dimensions(10, 30,  1,  5))
    testDimensions(input, Dimensions(1,   3,  1, 15))
    testDimensions(input, Dimensions(5,  30,  7,  7))
    testDimensions(input, Dimensions(12, 12,  1, 17))
    testDimensions(input, Dimensions(1,  30,  7,  7))
  }

  fun testDimensions(input: String, dimensions: Dimensions) {
    val sourceCodeWords = 20
    val errorCorrectionCodeWords = 8
    
    val calculated = PDF417.determineDimensions(dimensions.getMinCols(), dimensions.getMaxCols(), 
          dimensions.getMinRows(), dimensions.getMaxRows(),
          sourceCodeWords, errorCorrectionCodeWords)
    
    assertNotNull(calculated)
    assertEquals(2,calculated.size)
    assertTrue(dimensions.getMinCols() <= calculated[0])
    assertTrue(dimensions.getMaxCols() >= calculated[0])
    assertTrue(dimensions.getMinRows() <= calculated[1])
    assertTrue(dimensions.getMaxRows() >= calculated[1])
    assertNotNull(generatePDF417BitMatrix(input, 371, null, dimensions))
  }

  fun generatePDF417BitMatrix(
      barcodeText: String,
      width: Int,
      heightRequested: Int?,
      dimensions: Dimensions,
  ): BitMatrix {
    val barcodeWriter = PDF417Writer()
    val height = heightRequested ?: (width / 4)
    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.MARGIN, 0)
    hints.put(EncodeHintType.PDF417_DIMENSIONS, dimensions)
    return barcodeWriter.encode(barcodeText, BarcodeFormat.PDF_417, width, height, hints)
  }
}
