/*
 * Copyright 2007 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../QRCodeReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.qrcode

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.ChecksumException
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Reader
import io.github.yuroyami.kiteqr.ReaderException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.common.DetectorResult
import io.github.yuroyami.kiteqr.common.detector.MathUtils
import io.github.yuroyami.kiteqr.qrcode.decoder.Decoder
import io.github.yuroyami.kiteqr.qrcode.decoder.QRCodeDecoderMetaData
import io.github.yuroyami.kiteqr.qrcode.detector.Detector
import io.github.yuroyami.kiteqr.withOwnStackTrace

/**
 * This implementation can detect and decode QR Codes in an image.
 *
 */
open class QRCodeReader : Reader {

  private val decoder = Decoder()

  protected fun getDecoder(): Decoder {
    return decoder
  }

  /**
   * Locates and decodes a QR code in an image.
   *
   * @return a String representing the content encoded by the QR code
   * @throws NotFoundException if a QR code cannot be found
   * @throws FormatException if a QR code cannot be decoded
   * @throws ChecksumException if error correction fails
   */
  override fun decode(image: BinaryBitmap): Result {
    return decode(image, null)
  }

  final override fun decode(image: BinaryBitmap, hints: Map<DecodeHintType, *>?): Result = withOwnStackTrace {
    var decoderResult: DecoderResult
    var points: Array<ResultPoint>
    if (hints != null && hints.containsKey(DecodeHintType.PURE_BARCODE)) {
      val bits = extractPureBits(image.getBlackMatrix())
      decoderResult = decoder.decode(bits, hints)
      points = NO_POINTS
    } else {
      val detector = Detector(image.getBlackMatrix())
      try {
        val detectorResult = detector.detect(hints)
        decoderResult = decoder.decode(detectorResult.getBits(), hints)
        points = detectorResult.getPoints()
      } catch (e: ReaderException) {
        if (!detector.stoppedEarly) {
          throw e
        }
        // One of the three patterns that ended the search may be data that looks like a finder pattern.
        // Look at the rest of the image as well.
        try {
          val detectorResult = detector.detect(hints, true)
          decoderResult = decoder.decode(detectorResult.getBits(), hints)
          points = detectorResult.getPoints()
        } catch (ignored: ReaderException) {
          throw e
        }
      }
    }

    // If the code was mirrored: swap the bottom-left and the top-right points.
    if (decoderResult.getOther() is QRCodeDecoderMetaData) {
      (decoderResult.getOther() as QRCodeDecoderMetaData).applyMirroredCorrection(points)
    }

    val result = Result(decoderResult.getText(), decoderResult.getRawBytes(), points, BarcodeFormat.QR_CODE)
    val byteSegments = decoderResult.getByteSegments()
    if (byteSegments != null) {
      result.putMetadata(ResultMetadataType.BYTE_SEGMENTS, byteSegments)
    }
    val ecLevel = decoderResult.getECLevel()
    if (ecLevel != null) {
      result.putMetadata(ResultMetadataType.ERROR_CORRECTION_LEVEL, ecLevel)
    }
    if (decoderResult.hasStructuredAppend()) {
      result.putMetadata(ResultMetadataType.STRUCTURED_APPEND_SEQUENCE,
                         decoderResult.getStructuredAppendSequenceNumber())
      result.putMetadata(ResultMetadataType.STRUCTURED_APPEND_PARITY,
                         decoderResult.getStructuredAppendParity())
    }
    decoderResult.getErrorsCorrected()?.let {
      result.putMetadata(ResultMetadataType.ERRORS_CORRECTED, it)
    }
    result.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]Q" + decoderResult.getSymbologyModifier())
    return result
  }

  override fun reset() {
    // do nothing
  }

  companion object {

    private val NO_POINTS = arrayOf<ResultPoint>()

    /**
     * This method detects a code in a "pure" image -- that is, pure monochrome image
     * which contains only an unrotated, unskewed, image of a code, with some white border
     * around it. This is a specialized method that works exceptionally fast in this special
     * case.
     */
    private fun extractPureBits(image: BitMatrix): BitMatrix {

      val leftTopBlack = image.getTopLeftOnBit()
      val rightBottomBlack = image.getBottomRightOnBit()
      if (leftTopBlack == null || rightBottomBlack == null) {
        throw NotFoundException.getNotFoundInstance()
      }

      val moduleSize = moduleSize(leftTopBlack, image)

      var top = leftTopBlack[1]
      val bottom = rightBottomBlack[1]
      var left = leftTopBlack[0]
      var right = rightBottomBlack[0]

      // Sanity check!
      if (left >= right || top >= bottom) {
        throw NotFoundException.getNotFoundInstance()
      }

      if (bottom - top != right - left) {
        // Special case, where bottom-right module wasn't black so we found something else in the last row
        // Assume it's a square, so use height as the width
        right = left + (bottom - top)
        if (right >= image.getWidth()) {
          // Abort if that would not make sense -- off image
          throw NotFoundException.getNotFoundInstance()
        }
      }

      // Halves are common here and must be rounded up. JS computes Floats as Doubles, which puts some of them just
      // below the half, so add a little.
      val matrixWidth = MathUtils.round((right - left + 1) / moduleSize + 1e-4f)
      val matrixHeight = MathUtils.round((bottom - top + 1) / moduleSize + 1e-4f)
      if (matrixWidth <= 0 || matrixHeight <= 0) {
        throw NotFoundException.getNotFoundInstance()
      }
      if (matrixHeight != matrixWidth) {
        // Only possibly decode square regions
        throw NotFoundException.getNotFoundInstance()
      }

      // Push in the "border" by half the module width so that we start
      // sampling in the middle of the module. Just in case the image is a
      // little off, this will help recover.
      val nudge = (moduleSize / 2.0f).toInt()
      top += nudge
      left += nudge

      // But careful that this does not sample off the edge
      // "right" is the farthest-right valid pixel location -- right+1 is not necessarily
      // This is positive by how much the inner x loop below would be too large
      val nudgedTooFarRight = left + ((matrixWidth - 1) * moduleSize).toInt() - right
      if (nudgedTooFarRight > 0) {
        if (nudgedTooFarRight > nudge) {
          // Neither way fits; abort
          throw NotFoundException.getNotFoundInstance()
        }
        left -= nudgedTooFarRight
      }
      // See logic above
      val nudgedTooFarDown = top + ((matrixHeight - 1) * moduleSize).toInt() - bottom
      if (nudgedTooFarDown > 0) {
        if (nudgedTooFarDown > nudge) {
          // Neither way fits; abort
          throw NotFoundException.getNotFoundInstance()
        }
        top -= nudgedTooFarDown
      }

      // Now just read off the bits
      val bits = BitMatrix(matrixWidth, matrixHeight)
      for (y in 0 until matrixHeight) {
        val iOffset = top + (y * moduleSize).toInt()
        for (x in 0 until matrixWidth) {
          if (image.get(left + (x * moduleSize).toInt(), iOffset)) {
            bits.set(x, y)
          }
        }
      }
      return bits
    }

    private fun moduleSize(leftTopBlack: IntArray, image: BitMatrix): Float {
      val height = image.getHeight()
      val width = image.getWidth()
      var x = leftTopBlack[0]
      var y = leftTopBlack[1]
      var inBlack = true
      var transitions = 0
      while (x < width && y < height) {
        if (inBlack != image.get(x, y)) {
          if (++transitions == 5) {
            break
          }
          inBlack = !inBlack
        }
        x++
        y++
      }
      if (x == width || y == height) {
        throw NotFoundException.getNotFoundInstance()
      }
      return (x - leftTopBlack[0]) / 7.0f
    }
  }

}
