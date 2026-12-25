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

package io.github.yuroyami.kiteqr.qrcode

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.EncodeHintType
import io.github.yuroyami.kiteqr.TestFiles
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel
import io.github.yuroyami.kiteqr.qrcode.encoder.ByteMatrix
import io.github.yuroyami.kiteqr.qrcode.encoder.QRCode
import io.github.yuroyami.kiteqr.render.PngImage
import kotlin.test.*

/**
 * @author satorux@google.com (Satoru Takabayashi) - creator
 * @author dswitkin@google.com (Daniel Switkin) - ported and expanded from C++
 */
class QRCodeWriterTest {

  private fun loadImage(fileName: String): PngImage = TestFiles.readImage("golden/qrcode/$fileName")

  // In case the golden images are not monochromatic, convert the RGB values to greyscale.
  private fun createMatrixFromImage(image: PngImage): BitMatrix {
    val width = image.width
    val height = image.height
    val pixels = image.argb

    val matrix = BitMatrix(width, height)
    for (y in 0 until height) {
      for (x in 0 until width) {
        val pixel = pixels[y * width + x]
        val luminance = (306 * ((pixel shr 16) and 0xFF) +
            601 * ((pixel shr 8) and 0xFF) +
            117 * (pixel and 0xFF)) shr 10
        if (luminance <= 0x7F) {
          matrix.set(x, y)
        }
      }
    }
    return matrix
  }

  @Test
  fun testQRCodeWriter() {
    // The QR should be multiplied up to fit, with extra padding if necessary
    val bigEnough = 256
    val writer = QRCodeWriter()
    var matrix = writer.encode("http://www.google.com/", BarcodeFormat.QR_CODE, bigEnough,
        bigEnough, null)
    assertNotNull(matrix)
    assertEquals(bigEnough, matrix.getWidth())
    assertEquals(bigEnough, matrix.getHeight())

    // The QR will not fit in this size, so the matrix should come back bigger
    val tooSmall = 20
    matrix = writer.encode("http://www.google.com/", BarcodeFormat.QR_CODE, tooSmall,
        tooSmall, null)
    assertNotNull(matrix)
    assertTrue(tooSmall < matrix.getWidth())
    assertTrue(tooSmall < matrix.getHeight())

    // We should also be able to handle non-square requests by padding them
    val strangeWidth = 500
    val strangeHeight = 100
    matrix = writer.encode("http://www.google.com/", BarcodeFormat.QR_CODE, strangeWidth,
        strangeHeight, null)
    assertNotNull(matrix)
    assertEquals(strangeWidth, matrix.getWidth())
    assertEquals(strangeHeight, matrix.getHeight())
  }

  private fun compareToGoldenFile(contents: String, ecLevel: ErrorCorrectionLevel, resolution: Int, fileName: String) {

    val image = loadImage(fileName)
    assertNotNull(image)
    val goldenResult = createMatrixFromImage(image)
    assertNotNull(goldenResult)

    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.ERROR_CORRECTION, ecLevel)
    val writer = QRCodeWriter()
    val generatedResult = writer.encode(contents, BarcodeFormat.QR_CODE, resolution,
        resolution, hints)

    assertEquals(resolution, generatedResult.getWidth())
    assertEquals(resolution, generatedResult.getHeight())
    assertEquals(goldenResult, generatedResult)
  }

  // Golden images are generated with "qrcode_sample.cc". The images are checked with both eye balls
  // and cell phones. We expect pixel-perfect results, because the error correction level is known,
  // and the pixel dimensions matches exactly. 
  @Test
  fun testRegressionTest() {
    if (!TestFiles.available) {
      return
    }
    compareToGoldenFile("http://www.google.com/", ErrorCorrectionLevel.M, 99,
        "renderer-test-01.png")
  }

  @Test
  fun renderResultScalesNothing() {
    val expectedSize = 33           // Original Size (25) + quietZone
    // QR Version 2! It's all white
    // but it doesn't matter here
    val matrix = ByteMatrix(25, 25)

    val code = QRCode()
    code.setMatrix(matrix)

    // Test:
    val result = QRCodeWriter.renderResult(code, -1, -1, 4)

    assertNotNull(result)
    assertEquals(result.getHeight(), expectedSize)
    assertEquals(result.getWidth(), expectedSize)
  }

  @Test
  fun renderResultScalesWhenRequired() {
    val expectedSize = 66
    // QR Version 2! It's all white
    // but it doesn't matter here
    val matrix = ByteMatrix(25, 25)

    val code = QRCode()
    code.setMatrix(matrix)

    // Test:
    val result = QRCodeWriter.renderResult(code, 66, 66, 4)

    assertNotNull(result)
    assertEquals(result.getHeight(), expectedSize)
    assertEquals(result.getWidth(), expectedSize)
  }

  // The original also passes null for the code, which does not compile in Kotlin.

  @Test
  fun renderResultThrowsExIfCodeIsIncomplete() {
    assertFailsWith<IllegalStateException> {
      QRCodeWriter.renderResult(QRCode(), 0, 0, 0)
    }
  }
}
