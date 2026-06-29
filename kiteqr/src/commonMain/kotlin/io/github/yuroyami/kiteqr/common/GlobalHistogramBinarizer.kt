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
// Ported to Kotlin for KiteQR from ZXing core/.../GlobalHistogramBinarizer.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common

import io.github.yuroyami.kiteqr.Binarizer
import io.github.yuroyami.kiteqr.LuminanceSource
import io.github.yuroyami.kiteqr.NotFoundException

/**
 * This Binarizer implementation uses the old ZXing global histogram approach. It is suitable
 * for low-end mobile devices which don't have enough CPU or memory to use a local thresholding
 * algorithm. However, because it picks a global black point, it cannot handle difficult shadows
 * and gradients.
 *
 * Faster mobile devices and all desktop applications should probably use HybridBinarizer instead.
 *
 * @author dswitkin@google.com (Daniel Switkin)
 * @author Sean Owen
 */
open class GlobalHistogramBinarizer(source: LuminanceSource) : Binarizer(source) {

  private var luminances: ByteArray = EMPTY
  private val buckets: IntArray = IntArray(LUMINANCE_BUCKETS)

  // Applies simple sharpening to the row data to improve performance of the 1D Readers.
  override fun getBlackRow(y: Int, row: BitArray?): BitArray {
    val source = getLuminanceSource()
    val width = source.getWidth()
    val result: BitArray = if (row == null || row.getSize() < width) {
      BitArray(width)
    } else {
      row.clear()
      row
    }

    initArrays(width)
    val localLuminances = source.getRow(y, luminances)
    val localBuckets = buckets
    for (x in 0 until width) {
      localBuckets[(localLuminances[x].toInt() and 0xff) shr LUMINANCE_SHIFT]++
    }
    val blackPoint = estimateBlackPoint(localBuckets)

    if (width < 3) {
      // Special case for very small images
      for (x in 0 until width) {
        if ((localLuminances[x].toInt() and 0xff) < blackPoint) {
          result.set(x)
        }
      }
    } else {
      var left = localLuminances[0].toInt() and 0xff
      var center = localLuminances[1].toInt() and 0xff
      for (x in 1 until width - 1) {
        val right = localLuminances[x + 1].toInt() and 0xff
        // A simple -1 4 -1 box filter with a weight of 2.
        if (((center * 4) - left - right) / 2 < blackPoint) {
          result.set(x)
        }
        left = center
        center = right
      }
    }
    return result
  }

  // Does not sharpen the data, as this call is intended to only be used by 2D Readers.
  override fun getBlackMatrix(): BitMatrix {
    val source = getLuminanceSource()
    val width = source.getWidth()
    val height = source.getHeight()
    val matrix = BitMatrix(width, height)

    // Quickly calculates the histogram by sampling four rows from the image. This proved to be
    // more robust on the blackbox tests than sampling a diagonal as we used to do.
    initArrays(width)
    val localBuckets = buckets
    for (y in 1 until 5) {
      val row = height * y / 5
      val localLuminances = source.getRow(row, luminances)
      val right = (width * 4) / 5
      for (x in width / 5 until right) {
        val pixel = localLuminances[x].toInt() and 0xff
        localBuckets[pixel shr LUMINANCE_SHIFT]++
      }
    }
    val blackPoint = estimateBlackPoint(localBuckets)

    // We delay reading the entire image luminance until the black point estimation succeeds.
    // Although we end up reading four rows twice, it is consistent with our motto of
    // "fail quickly" which is necessary for continuous scanning.
    val localLuminances = source.getMatrix()
    for (y in 0 until height) {
      val offset = y * width
      for (x in 0 until width) {
        val pixel = localLuminances[offset + x].toInt() and 0xff
        if (pixel < blackPoint) {
          matrix.set(x, y)
        }
      }
    }

    return matrix
  }

  override fun createBinarizer(source: LuminanceSource): Binarizer {
    return GlobalHistogramBinarizer(source)
  }

  private fun initArrays(luminanceSize: Int) {
    if (luminances.size < luminanceSize) {
      luminances = ByteArray(luminanceSize)
    }
    for (x in 0 until LUMINANCE_BUCKETS) {
      buckets[x] = 0
    }
  }

  companion object {
    private const val LUMINANCE_BITS = 5
    private const val LUMINANCE_SHIFT = 8 - LUMINANCE_BITS
    private const val LUMINANCE_BUCKETS = 1 shl LUMINANCE_BITS
    private val EMPTY = ByteArray(0)

    private fun estimateBlackPoint(buckets: IntArray): Int {
      // Find the tallest peak in the histogram.
      val numBuckets = buckets.size
      var maxBucketCount = 0
      var firstPeak = 0
      var firstPeakSize = 0
      for (x in 0 until numBuckets) {
        if (buckets[x] > firstPeakSize) {
          firstPeak = x
          firstPeakSize = buckets[x]
        }
        if (buckets[x] > maxBucketCount) {
          maxBucketCount = buckets[x]
        }
      }

      // Find the second-tallest peak which is somewhat far from the tallest peak.
      var secondPeak = 0
      var secondPeakScore = 0
      for (x in 0 until numBuckets) {
        val distanceToBiggest = x - firstPeak
        // Encourage more distant second peaks by multiplying by square of distance.
        val score = buckets[x] * distanceToBiggest * distanceToBiggest
        if (score > secondPeakScore) {
          secondPeak = x
          secondPeakScore = score
        }
      }

      // Make sure firstPeak corresponds to the black peak.
      if (firstPeak > secondPeak) {
        val temp = firstPeak
        firstPeak = secondPeak
        secondPeak = temp
      }

      // If there is too little contrast in the image to pick a meaningful black point, throw rather
      // than waste time trying to decode the image, and risk false positives.
      if (secondPeak - firstPeak <= numBuckets / 16) {
        throw NotFoundException.getNotFoundInstance()
      }

      // Find a valley between them that is low and closer to the white peak.
      var bestValley = secondPeak - 1
      var bestValleyScore = -1
      for (x in secondPeak - 1 downTo firstPeak + 1) {
        val fromFirst = x - firstPeak
        val score = fromFirst * fromFirst * (secondPeak - x) * (maxBucketCount - buckets[x])
        if (score > bestValleyScore) {
          bestValley = x
          bestValleyScore = score
        }
      }

      return bestValley shl LUMINANCE_SHIFT
    }
  }
}
