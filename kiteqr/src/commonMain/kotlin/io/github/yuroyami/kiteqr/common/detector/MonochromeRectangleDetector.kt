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
// Ported to Kotlin for KiteQR from ZXing core/.../MonochromeRectangleDetector.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common.detector

import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.math.max

/**
 * A somewhat generic detector that looks for a barcode-like rectangular region within an image.
 * It looks within a mostly white region of an image for a region of black and white, but mostly
 * black. It returns the four corners of the region, as best it can determine.
 *
 * @author Sean Owen
 */
@Deprecated("without replacement since 3.3.0")
class MonochromeRectangleDetector(private val image: BitMatrix) {

  /**
   * Detects a rectangular region of black and white -- mostly black -- with a region of mostly
   * white, in an image.
   *
   * @return [ResultPoint] array describing the corners of the rectangular region. The first and
   *  last points are opposed on the diagonal, as are the second and third. The first point will be
   *  the topmost point and the last, the bottommost. The second point will be leftmost and the
   *  third, the rightmost
   * @throws NotFoundException if no Data Matrix Code can be found
   */
  fun detect(): Array<ResultPoint> {
    val height = image.getHeight()
    val width = image.getWidth()
    val halfHeight = height / 2
    val halfWidth = width / 2
    val deltaY = max(1, height / (MAX_MODULES * 8))
    val deltaX = max(1, width / (MAX_MODULES * 8))

    var top = 0
    val bottom = height
    var left = 0
    var right = width
    var pointA = findCornerFromCenter(halfWidth, 0, left, right,
        halfHeight, -deltaY, top, bottom, halfWidth / 2)
    top = pointA.getY().toInt() - 1
    val pointB = findCornerFromCenter(halfWidth, -deltaX, left, right,
        halfHeight, 0, top, bottom, halfHeight / 2)
    left = pointB.getX().toInt() - 1
    val pointC = findCornerFromCenter(halfWidth, deltaX, left, right,
        halfHeight, 0, top, bottom, halfHeight / 2)
    right = pointC.getX().toInt() + 1
    val pointD = findCornerFromCenter(halfWidth, 0, left, right,
        halfHeight, deltaY, top, bottom, halfWidth / 2)
    val bottomD = pointD.getY().toInt() + 1

    // Go try to find point A again with better information -- might have been off at first.
    pointA = findCornerFromCenter(halfWidth, 0, left, right,
        halfHeight, -deltaY, top, bottomD, halfWidth / 4)

    return arrayOf(pointA, pointB, pointC, pointD)
  }

  /**
   * Attempts to locate a corner of the barcode by scanning up, down, left or right from a center
   * point which should be within the barcode.
   *
   * @param centerX center's x component (horizontal)
   * @param deltaX same as deltaY but change in x per step instead
   * @param left minimum value of x
   * @param right maximum value of x
   * @param centerY center's y component (vertical)
   * @param deltaY change in y per step. If scanning up this is negative; down, positive;
   *  left or right, 0
   * @param top minimum value of y to search through (meaningless when di == 0)
   * @param bottom maximum value of y
   * @param maxWhiteRun maximum run of white pixels that can still be considered to be within
   *  the barcode
   * @return a [ResultPoint] encapsulating the corner that was found
   * @throws NotFoundException if such a point cannot be found
   */
  private fun findCornerFromCenter(centerX: Int,
                                   deltaX: Int,
                                   left: Int,
                                   right: Int,
                                   centerY: Int,
                                   deltaY: Int,
                                   top: Int,
                                   bottom: Int,
                                   maxWhiteRun: Int): ResultPoint {
    var lastRange: IntArray? = null
    var y = centerY
    var x = centerX
    while (y < bottom && y >= top && x < right && x >= left) {
      val range: IntArray? = if (deltaX == 0) {
        // horizontal slices, up and down
        blackWhiteRange(y, maxWhiteRun, left, right, true)
      } else {
        // vertical slices, left and right
        blackWhiteRange(x, maxWhiteRun, top, bottom, false)
      }
      if (range == null) {
        val lr = lastRange ?: throw NotFoundException.getNotFoundInstance()
        // lastRange was found
        if (deltaX == 0) {
          val lastY = y - deltaY
          if (lr[0] < centerX) {
            if (lr[1] > centerX) {
              // straddle, choose one or the other based on direction
              return ResultPoint(lr[if (deltaY > 0) 0 else 1].toFloat(), lastY.toFloat())
            }
            return ResultPoint(lr[0].toFloat(), lastY.toFloat())
          } else {
            return ResultPoint(lr[1].toFloat(), lastY.toFloat())
          }
        } else {
          val lastX = x - deltaX
          if (lr[0] < centerY) {
            if (lr[1] > centerY) {
              return ResultPoint(lastX.toFloat(), lr[if (deltaX < 0) 0 else 1].toFloat())
            }
            return ResultPoint(lastX.toFloat(), lr[0].toFloat())
          } else {
            return ResultPoint(lastX.toFloat(), lr[1].toFloat())
          }
        }
      }
      lastRange = range
      y += deltaY
      x += deltaX
    }
    throw NotFoundException.getNotFoundInstance()
  }

  /**
   * Computes the start and end of a region of pixels, either horizontally or vertically, that could
   * be part of a Data Matrix barcode.
   *
   * @param fixedDimension if scanning horizontally, this is the row (the fixed vertical location)
   *  where we are scanning. If scanning vertically it's the column, the fixed horizontal location
   * @param maxWhiteRun largest run of white pixels that can still be considered part of the
   *  barcode region
   * @param minDim minimum pixel location, horizontally or vertically, to consider
   * @param maxDim maximum pixel location, horizontally or vertically, to consider
   * @param horizontal if true, we're scanning left-right, instead of up-down
   * @return int array with start and end of found range, or null if no such range is found
   *  (e.g. only white was found)
   */
  private fun blackWhiteRange(fixedDimension: Int, maxWhiteRun: Int, minDim: Int, maxDim: Int, horizontal: Boolean): IntArray? {

    val center = (minDim + maxDim) / 2

    // Scan left/up first
    var start = center
    while (start >= minDim) {
      if (if (horizontal) image.get(start, fixedDimension) else image.get(fixedDimension, start)) {
        start--
      } else {
        val whiteRunStart = start
        do {
          start--
        } while (start >= minDim && !(if (horizontal) image.get(start, fixedDimension) else
            image.get(fixedDimension, start)))
        val whiteRunSize = whiteRunStart - start
        if (start < minDim || whiteRunSize > maxWhiteRun) {
          start = whiteRunStart
          break
        }
      }
    }
    start++

    // Then try right/down
    var end = center
    while (end < maxDim) {
      if (if (horizontal) image.get(end, fixedDimension) else image.get(fixedDimension, end)) {
        end++
      } else {
        val whiteRunStart = end
        do {
          end++
        } while (end < maxDim && !(if (horizontal) image.get(end, fixedDimension) else
            image.get(fixedDimension, end)))
        val whiteRunSize = end - whiteRunStart
        if (end >= maxDim || whiteRunSize > maxWhiteRun) {
          end = whiteRunStart
          break
        }
      }
    }
    end--

    return if (end > start) intArrayOf(start, end) else null
  }

  companion object {
    private const val MAX_MODULES = 32
  }

}
