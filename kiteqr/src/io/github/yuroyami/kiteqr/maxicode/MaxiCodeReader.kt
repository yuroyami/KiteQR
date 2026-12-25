/*
 * Copyright 2011 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../MaxiCodeReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.maxicode

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Reader
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.maxicode.decoder.Decoder
import io.github.yuroyami.kiteqr.withOwnStackTrace
import kotlin.math.min

/**
 * This implementation can detect and decode a MaxiCode in an image.
 */
class MaxiCodeReader : Reader {

  private val decoder = Decoder()

  /**
   * Locates and decodes a MaxiCode in an image.
   *
   * @return a String representing the content encoded by the MaxiCode
   * @throws NotFoundException if a MaxiCode cannot be found
   * @throws FormatException if a MaxiCode cannot be decoded
   * @throws ChecksumException if error correction fails
   */
  override fun decode(image: BinaryBitmap): Result {
    return decode(image, null)
  }

  override fun decode(image: BinaryBitmap, hints: Map<DecodeHintType, *>?): Result = withOwnStackTrace {
    // Note that MaxiCode reader effectively always assumes PURE_BARCODE mode
    // and can't detect it in an image
    val bits = extractPureBits(image.getBlackMatrix())
    val decoderResult = decoder.decode(bits, hints)
    val result = Result(decoderResult.getText(), decoderResult.getRawBytes(), NO_POINTS, BarcodeFormat.MAXICODE)
    decoderResult.getErrorsCorrected()?.let {
      result.putMetadata(ResultMetadataType.ERRORS_CORRECTED, it)
    }
    val ecLevel = decoderResult.getECLevel()
    if (ecLevel != null) {
      result.putMetadata(ResultMetadataType.ERROR_CORRECTION_LEVEL, ecLevel)
    }
    return result
  }

  override fun reset() {
    // do nothing
  }

  companion object {
    private val NO_POINTS = arrayOf<ResultPoint>()
    private const val MATRIX_WIDTH = 30
    private const val MATRIX_HEIGHT = 33

    /**
     * This method detects a code in a "pure" image -- that is, pure monochrome image
     * which contains only an unrotated, unskewed, image of a code, with some white border
     * around it. This is a specialized method that works exceptionally fast in this special
     * case.
     */
    private fun extractPureBits(image: BitMatrix): BitMatrix {

      val enclosingRectangle = image.getEnclosingRectangle()
        ?: throw NotFoundException.getNotFoundInstance()

      val left = enclosingRectangle[0]
      val top = enclosingRectangle[1]
      val width = enclosingRectangle[2]
      val height = enclosingRectangle[3]

      // Now just read off the bits
      val bits = BitMatrix(MATRIX_WIDTH, MATRIX_HEIGHT)
      for (y in 0 until MATRIX_HEIGHT) {
        val iy = top + min((y * height + height / 2) / MATRIX_HEIGHT, height - 1)
        for (x in 0 until MATRIX_WIDTH) {
          // srowen: I don't quite understand why the formula below is necessary, but it
          // can walk off the image if left + width = the right boundary. So cap it.
          val ix = left + min(
            (x * width + width / 2 + (y and 0x01) * width / 2) / MATRIX_WIDTH,
            width - 1
          )
          if (image.get(ix, iy)) {
            bits.set(x, y)
          }
        }
      }
      return bits
    }
  }
}
