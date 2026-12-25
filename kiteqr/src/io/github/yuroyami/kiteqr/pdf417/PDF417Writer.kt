/*
 * Copyright 2012 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../pdf417/PDF417Writer.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417

import io.github.yuroyami.kiteqr.common.StringUtils
import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.EncodeHintType
import io.github.yuroyami.kiteqr.Writer
import io.github.yuroyami.kiteqr.WriterException
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.pdf417.encoder.Compaction
import io.github.yuroyami.kiteqr.pdf417.encoder.Dimensions
import io.github.yuroyami.kiteqr.pdf417.encoder.PDF417
import kotlin.math.max
import kotlin.math.min

class PDF417Writer : Writer {

  override fun encode(contents: String,
                      format: BarcodeFormat,
                      width: Int,
                      height: Int,
                      hints: Map<EncodeHintType, *>?): BitMatrix {
    require(format == BarcodeFormat.PDF_417) { "Can only encode PDF_417, but got $format" }

    val encoder = PDF417()
    var margin = WHITE_SPACE
    var errorCorrectionLevel = DEFAULT_ERROR_CORRECTION_LEVEL
    var autoECI = false

    if (hints != null) {
      if (hints.containsKey(EncodeHintType.PDF417_COMPACT)) {
        encoder.setCompact(hints[EncodeHintType.PDF417_COMPACT].toString().toBoolean())
      }
      if (hints.containsKey(EncodeHintType.PDF417_COMPACTION)) {
        encoder.setCompaction(Compaction.valueOf(hints[EncodeHintType.PDF417_COMPACTION].toString()))
      }
      if (hints.containsKey(EncodeHintType.PDF417_DIMENSIONS)) {
        val dimensions = hints[EncodeHintType.PDF417_DIMENSIONS] as Dimensions
        encoder.setDimensions(dimensions.getMaxCols(),
                              dimensions.getMinCols(),
                              dimensions.getMaxRows(),
                              dimensions.getMinRows())
      }
      if (hints.containsKey(EncodeHintType.MARGIN)) {
        margin = hints[EncodeHintType.MARGIN].toString().toInt()
        require(margin >= 0) { "Negative margin is not allowed: $margin" }
      }
      if (hints.containsKey(EncodeHintType.ERROR_CORRECTION)) {
        errorCorrectionLevel = hints[EncodeHintType.ERROR_CORRECTION].toString().toInt()
      }
      if (hints.containsKey(EncodeHintType.CHARACTER_SET)) {
        encoder.setEncoding(StringUtils.requireCharset(hints[EncodeHintType.CHARACTER_SET]))
      }
      autoECI = hints.containsKey(EncodeHintType.PDF417_AUTO_ECI) &&
          hints[EncodeHintType.PDF417_AUTO_ECI].toString().toBoolean()
    }

    return bitMatrixFromEncoder(encoder, contents, errorCorrectionLevel, width, height, margin, autoECI)
  }

  override fun encode(contents: String,
                      format: BarcodeFormat,
                      width: Int,
                      height: Int): BitMatrix {
    return encode(contents, format, width, height, null)
  }

  companion object {

    /**
     * default white space (margin) around the code
     */
    private const val WHITE_SPACE = 30

    /**
     * default error correction level
     */
    private const val DEFAULT_ERROR_CORRECTION_LEVEL = 2

    /**
     * Takes encoder, accounts for width/height, and retrieves bit matrix
     */
    private fun bitMatrixFromEncoder(encoder: PDF417,
                                     contents: String,
                                     errorCorrectionLevel: Int,
                                     width: Int,
                                     height: Int,
                                     margin: Int,
                                     autoECI: Boolean): BitMatrix {
      encoder.generateBarcodeLogic(contents, errorCorrectionLevel, autoECI)

      val aspectRatio = 4
      var originalScale = encoder.getBarcodeMatrix().getScaledMatrix(1, aspectRatio)
      var rotated = false
      if ((height > width) != (originalScale[0].size < originalScale.size)) {
        originalScale = rotateArray(originalScale)
        rotated = true
      }

      val scaleX = width / originalScale[0].size
      val scaleY = height / originalScale.size
      val scale = min(scaleX, scaleY)

      if (scale > 1) {
        var scaledMatrix =
            encoder.getBarcodeMatrix().getScaledMatrix(scale, scale * aspectRatio)
        if (rotated) {
          scaledMatrix = rotateArray(scaledMatrix)
        }
        return bitMatrixFromBitArray(scaledMatrix, margin)
      }
      return bitMatrixFromBitArray(originalScale, margin)
    }

    /**
     * This takes an array holding the values of the PDF 417
     *
     * @param input a byte array of information with 0 is black, and 1 is white
     * @param margin border around the barcode
     * @return BitMatrix of the input
     */
    private fun bitMatrixFromBitArray(input: Array<ByteArray>, margin: Int): BitMatrix {
      // Creates the bit matrix with extra space for whitespace
      require(margin <= (Int.MAX_VALUE - max(input[0].size, input.size)) / 2) { "Margin too large: $margin" }
      val output = BitMatrix(input[0].size + 2 * margin, input.size + 2 * margin)
      output.clear()
      var y = 0
      var yOutput = output.getHeight() - margin - 1
      while (y < input.size) {
        val inputY = input[y]
        for (x in 0 until input[0].size) {
          // Zero is white in the byte matrix
          if (inputY[x].toInt() == 1) {
            output.set(x + margin, yOutput)
          }
        }
        y++
        yOutput--
      }
      return output
    }

    /**
     * Takes and rotates the it 90 degrees
     */
    private fun rotateArray(bitarray: Array<ByteArray>): Array<ByteArray> {
      val temp = Array(bitarray[0].size) { ByteArray(bitarray.size) }
      for (ii in bitarray.indices) {
        // This makes the direction consistent on screen when rotating the
        // screen;
        val inverseii = bitarray.size - ii - 1
        for (jj in 0 until bitarray[0].size) {
          temp[jj][inverseii] = bitarray[ii][jj]
        }
      }
      return temp
    }
  }

}
