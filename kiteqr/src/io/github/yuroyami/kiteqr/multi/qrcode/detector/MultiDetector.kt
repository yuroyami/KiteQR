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
// Ported to Kotlin for KiteQR from ZXing core/.../MultiDetector.java (Apache-2.0).

package io.github.yuroyami.kiteqr.multi.qrcode.detector

import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ReaderException
import io.github.yuroyami.kiteqr.ResultPointCallback
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DetectorResult
import io.github.yuroyami.kiteqr.qrcode.detector.Detector
import io.github.yuroyami.kiteqr.qrcode.detector.FinderPatternInfo

/**
 * Encapsulates logic that can detect one or more QR Codes in an image, even if the QR Code
 * is rotated or skewed, or partially obscured.
 *
 */
class MultiDetector(image: BitMatrix) : Detector(image) {

  /** The triples of finder patterns that could belong to a QR Code, the smallest first. */
  @Throws(NotFoundException::class)
  internal fun findCandidates(hints: Map<DecodeHintType, Any?>?): Array<FinderPatternInfo> {
    val image = getImage()
    val resultPointCallback =
        if (hints == null) null else hints[DecodeHintType.NEED_RESULT_POINT_CALLBACK] as ResultPointCallback?
    val finder = MultiFinderPatternFinder(image, resultPointCallback)
    return finder.findMulti(hints)
  }

  /** Samples the QR Code that has these finder patterns. */
  internal fun detect(candidate: FinderPatternInfo): DetectorResult = processFinderPatternInfo(candidate)

  @Throws(NotFoundException::class)
  fun detectMulti(hints: Map<DecodeHintType, Any?>?): Array<DetectorResult> {
    val infos = findCandidates(hints)

    if (infos.isEmpty()) {
      throw NotFoundException.getNotFoundInstance()
    }

    val result = ArrayList<DetectorResult>()
    for (info in infos) {
      try {
        result.add(detect(info))
      } catch (e: ReaderException) {
        // ignore
      }
    }
    return if (result.isEmpty()) {
      EMPTY_DETECTOR_RESULTS
    } else {
      result.toTypedArray()
    }
  }

  companion object {
    private val EMPTY_DETECTOR_RESULTS = arrayOf<DetectorResult>()
  }

}
