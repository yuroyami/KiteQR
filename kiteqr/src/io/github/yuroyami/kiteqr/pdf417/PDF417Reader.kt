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
// Ported to Kotlin for KiteQR from ZXing core/.../pdf417/PDF417Reader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417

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
import io.github.yuroyami.kiteqr.multi.MultipleBarcodeReader
import io.github.yuroyami.kiteqr.pdf417.decoder.PDF417ScanningDecoder
import io.github.yuroyami.kiteqr.pdf417.detector.Detector
import io.github.yuroyami.kiteqr.pdf417.detector.PDF417DetectorResult
import io.github.yuroyami.kiteqr.withOwnStackTrace
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * This implementation can detect and decode PDF417 codes in an image.
 *
 */
class PDF417Reader : Reader, MultipleBarcodeReader {

  /**
   * Locates and decodes a PDF417 code in an image.
   *
   * @return a String representing the content encoded by the PDF417 code
   * @throws NotFoundException if a PDF417 code cannot be found,
   * @throws FormatException if a PDF417 cannot be decoded
   */
  override fun decode(image: BinaryBitmap): Result {
    return decode(image, null)
  }

  override fun decode(image: BinaryBitmap, hints: Map<DecodeHintType, *>?): Result = withOwnStackTrace {
    val result = try {
      decode(image, hints, false)
    } catch (e: ReaderException) {
      // The first symbol cannot be read, perhaps because the image cuts it off. There may be more.
      try {
        decode(image, hints, true)
      } catch (ignored: ReaderException) {
        throw e
      }
    }
    if (result.isEmpty()) {
      throw NotFoundException.getNotFoundInstance()
    }
    return result[0]
  }

  override fun decodeMultiple(image: BinaryBitmap): Array<Result> {
    return decodeMultiple(image, null)
  }

  override fun decodeMultiple(image: BinaryBitmap, hints: Map<DecodeHintType, *>?): Array<Result> = withOwnStackTrace {
    val results = try {
      decode(image, hints, true)
    } catch (ignored: FormatException) {
      throw NotFoundException.getNotFoundInstance()
    } catch (ignored: ChecksumException) {
      throw NotFoundException.getNotFoundInstance()
    }
    if (results.isEmpty()) {
      throw NotFoundException.getNotFoundInstance()
    }
    return results
  }

  override fun reset() {
    // nothing needs to be reset
  }

  companion object {

    private val EMPTY_RESULT_ARRAY = arrayOf<Result>()

    private fun decode(image: BinaryBitmap, hints: Map<DecodeHintType, *>?, multiple: Boolean): Array<Result> {
      val results = ArrayList<Result>()
      val detectorResult = Detector.detect(image, hints, multiple)
      for (points in detectorResult.getPoints()) {
        val decoderResult = try {
          PDF417ScanningDecoder.decode(detectorResult.getBits(), points[4], points[5],
              points[6], points[7], getMinCodewordWidth(points), getMaxCodewordWidth(points))
        } catch (e: ReaderException) {
          if (!multiple) {
            throw e
          }
          continue // the other symbols can still be good
        }
        // A symbol with only a start or only a stop pattern has only 4 of the 8 points. Leave out the others:
        // the result's array has a non-null element type.
        val result = Result(decoderResult.getText(), decoderResult.getRawBytes(),
            imagePoints(detectorResult, points), BarcodeFormat.PDF_417)
        decoderResult.getECLevel()?.let {
          result.putMetadata(ResultMetadataType.ERROR_CORRECTION_LEVEL, it)
        }
        decoderResult.getErrorsCorrected()?.let {
          result.putMetadata(ResultMetadataType.ERRORS_CORRECTED, it)
        }
        decoderResult.getErasures()?.let {
          result.putMetadata(ResultMetadataType.ERASURES_CORRECTED, it)
        }
        val pdf417ResultMetadata = decoderResult.getOther() as? PDF417ResultMetadata
        if (pdf417ResultMetadata != null) {
          result.putMetadata(ResultMetadataType.PDF417_EXTRA_METADATA, pdf417ResultMetadata)
        }
        result.putMetadata(ResultMetadataType.ORIENTATION, detectorResult.getRotation())
        decoderResult.getReaderInit()?.let {
          result.putMetadata(ResultMetadataType.READER_INIT, it)
        }
        result.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]L" + decoderResult.getSymbologyModifier())
        results.add(result)
      }
      if (results.isEmpty() && detectorResult.getPoints().isNotEmpty()) {
        throw NotFoundException.getNotFoundInstance()
      }
      return results.toTypedArray<Result>().ifEmpty { EMPTY_RESULT_ARRAY }
    }

    /** The points in the original image. The detector gives them in the image as it turned it. */
    private fun imagePoints(detectorResult: PDF417DetectorResult, points: Array<ResultPoint?>): Array<ResultPoint> {
      val maxX = detectorResult.getBits().getWidth() - 1
      val maxY = detectorResult.getBits().getHeight() - 1
      return points.filterNotNull().map {
        when (detectorResult.getRotation()) {
          90 -> ResultPoint(maxY - it.getY(), it.getX())
          180 -> ResultPoint(maxX - it.getX(), maxY - it.getY())
          270 -> ResultPoint(it.getY(), maxX - it.getX())
          else -> it
        }
      }.toTypedArray()
    }

    private fun getMaxWidth(p1: ResultPoint?, p2: ResultPoint?): Int {
      if (p1 == null || p2 == null) {
        return 0
      }
      return abs(p1.getX() - p2.getX()).toInt()
    }

    private fun getMinWidth(p1: ResultPoint?, p2: ResultPoint?): Int {
      if (p1 == null || p2 == null) {
        return Int.MAX_VALUE
      }
      return abs(p1.getX() - p2.getX()).toInt()
    }

    private fun getMaxCodewordWidth(p: Array<ResultPoint?>): Int {
      return max(
          max(getMaxWidth(p[0], p[4]), getMaxWidth(p[6], p[2]) * PDF417Common.MODULES_IN_CODEWORD /
              PDF417Common.MODULES_IN_STOP_PATTERN),
          max(getMaxWidth(p[1], p[5]), getMaxWidth(p[7], p[3]) * PDF417Common.MODULES_IN_CODEWORD /
              PDF417Common.MODULES_IN_STOP_PATTERN))
    }

    private fun getMinCodewordWidth(p: Array<ResultPoint?>): Int {
      return min(
          min(getMinWidth(p[0], p[4]), getMinWidth(p[6], p[2]) * PDF417Common.MODULES_IN_CODEWORD /
              PDF417Common.MODULES_IN_STOP_PATTERN),
          min(getMinWidth(p[1], p[5]), getMinWidth(p[7], p[3]) * PDF417Common.MODULES_IN_CODEWORD /
              PDF417Common.MODULES_IN_STOP_PATTERN))
    }
  }

}
