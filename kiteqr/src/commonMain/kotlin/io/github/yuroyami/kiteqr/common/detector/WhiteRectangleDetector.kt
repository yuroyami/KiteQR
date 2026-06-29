/*
 * Copyright 2010 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../WhiteRectangleDetector.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common.detector

import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitMatrix

/**
 * Detects a candidate barcode-like rectangular region within an image. It
 * starts around the center of the image, increases the size of the candidate
 * region until it finds a white rectangular region. By keeping track of the
 * last black points it encountered, it determines the corners of the barcode.
 *
 * @author David Olivier
 */
class WhiteRectangleDetector {

  private val image: BitMatrix
  private val height: Int
  private val width: Int
  private val leftInit: Int
  private val rightInit: Int
  private val downInit: Int
  private val upInit: Int

  constructor(image: BitMatrix) : this(image, INIT_SIZE, image.getWidth() / 2, image.getHeight() / 2)

  /**
   * @param image barcode image to find a rectangle in
   * @param initSize initial size of search area around center
   * @param x x position of search center
   * @param y y position of search center
   * @throws NotFoundException if image is too small to accommodate [initSize]
   */
  constructor(image: BitMatrix, initSize: Int, x: Int, y: Int) {
    this.image = image
    height = image.getHeight()
    width = image.getWidth()
    val halfsize = initSize / 2
    leftInit = x - halfsize
    rightInit = x + halfsize
    upInit = y - halfsize
    downInit = y + halfsize
    if (upInit < 0 || leftInit < 0 || downInit >= height || rightInit >= width) {
      throw NotFoundException.getNotFoundInstance()
    }
  }

  /**
   * Detects a candidate barcode-like rectangular region within an image. It
   * starts around the center of the image, increases the size of the candidate
   * region until it finds a white rectangular region.
   *
   * @return [ResultPoint] array describing the corners of the rectangular
   *         region. The first and last points are opposed on the diagonal, as
   *         are the second and third. The first point will be the topmost
   *         point and the last, the bottommost. The second point will be
   *         leftmost and the third, the rightmost
   * @throws NotFoundException if no Data Matrix Code can be found
   */
  fun detect(): Array<ResultPoint> {

    var left = leftInit
    var right = rightInit
    var up = upInit
    var down = downInit
    var sizeExceeded = false
    var aBlackPointFoundOnBorder = true

    var atLeastOneBlackPointFoundOnRight = false
    var atLeastOneBlackPointFoundOnBottom = false
    var atLeastOneBlackPointFoundOnLeft = false
    var atLeastOneBlackPointFoundOnTop = false

    while (aBlackPointFoundOnBorder) {

      aBlackPointFoundOnBorder = false

      // .....
      // .   |
      // .....
      var rightBorderNotWhite = true
      while ((rightBorderNotWhite || !atLeastOneBlackPointFoundOnRight) && right < width) {
        rightBorderNotWhite = containsBlackPoint(up, down, right, false)
        if (rightBorderNotWhite) {
          right++
          aBlackPointFoundOnBorder = true
          atLeastOneBlackPointFoundOnRight = true
        } else if (!atLeastOneBlackPointFoundOnRight) {
          right++
        }
      }

      if (right >= width) {
        sizeExceeded = true
        break
      }

      // .....
      // .   .
      // .___.
      var bottomBorderNotWhite = true
      while ((bottomBorderNotWhite || !atLeastOneBlackPointFoundOnBottom) && down < height) {
        bottomBorderNotWhite = containsBlackPoint(left, right, down, true)
        if (bottomBorderNotWhite) {
          down++
          aBlackPointFoundOnBorder = true
          atLeastOneBlackPointFoundOnBottom = true
        } else if (!atLeastOneBlackPointFoundOnBottom) {
          down++
        }
      }

      if (down >= height) {
        sizeExceeded = true
        break
      }

      // .....
      // |   .
      // .....
      var leftBorderNotWhite = true
      while ((leftBorderNotWhite || !atLeastOneBlackPointFoundOnLeft) && left >= 0) {
        leftBorderNotWhite = containsBlackPoint(up, down, left, false)
        if (leftBorderNotWhite) {
          left--
          aBlackPointFoundOnBorder = true
          atLeastOneBlackPointFoundOnLeft = true
        } else if (!atLeastOneBlackPointFoundOnLeft) {
          left--
        }
      }

      if (left < 0) {
        sizeExceeded = true
        break
      }

      // .___.
      // .   .
      // .....
      var topBorderNotWhite = true
      while ((topBorderNotWhite || !atLeastOneBlackPointFoundOnTop) && up >= 0) {
        topBorderNotWhite = containsBlackPoint(left, right, up, true)
        if (topBorderNotWhite) {
          up--
          aBlackPointFoundOnBorder = true
          atLeastOneBlackPointFoundOnTop = true
        } else if (!atLeastOneBlackPointFoundOnTop) {
          up--
        }
      }

      if (up < 0) {
        sizeExceeded = true
        break
      }

    }

    if (!sizeExceeded) {

      val maxSize = right - left

      var z: ResultPoint? = null
      var i = 1
      while (z == null && i < maxSize) {
        z = getBlackPointOnSegment(left.toFloat(), (down - i).toFloat(), (left + i).toFloat(), down.toFloat())
        i++
      }

      if (z == null) {
        throw NotFoundException.getNotFoundInstance()
      }

      var t: ResultPoint? = null
      //go down right
      i = 1
      while (t == null && i < maxSize) {
        t = getBlackPointOnSegment(left.toFloat(), (up + i).toFloat(), (left + i).toFloat(), up.toFloat())
        i++
      }

      if (t == null) {
        throw NotFoundException.getNotFoundInstance()
      }

      var x: ResultPoint? = null
      //go down left
      i = 1
      while (x == null && i < maxSize) {
        x = getBlackPointOnSegment(right.toFloat(), (up + i).toFloat(), (right - i).toFloat(), up.toFloat())
        i++
      }

      if (x == null) {
        throw NotFoundException.getNotFoundInstance()
      }

      var y: ResultPoint? = null
      //go up left
      i = 1
      while (y == null && i < maxSize) {
        y = getBlackPointOnSegment(right.toFloat(), (down - i).toFloat(), (right - i).toFloat(), down.toFloat())
        i++
      }

      if (y == null) {
        throw NotFoundException.getNotFoundInstance()
      }

      return centerEdges(y, z, x, t)

    } else {
      throw NotFoundException.getNotFoundInstance()
    }
  }

  private fun getBlackPointOnSegment(aX: Float, aY: Float, bX: Float, bY: Float): ResultPoint? {
    val dist = MathUtils.round(MathUtils.distance(aX, aY, bX, bY))
    val xStep = (bX - aX) / dist
    val yStep = (bY - aY) / dist

    for (i in 0 until dist) {
      val x = MathUtils.round(aX + i * xStep)
      val y = MathUtils.round(aY + i * yStep)
      if (image.get(x, y)) {
        return ResultPoint(x.toFloat(), y.toFloat())
      }
    }
    return null
  }

  /**
   * recenters the points of a constant distance towards the center
   *
   * @param y bottom most point
   * @param z left most point
   * @param x right most point
   * @param t top most point
   * @return [ResultPoint] array describing the corners of the rectangular
   *         region. The first and last points are opposed on the diagonal, as
   *         are the second and third. The first point will be the topmost
   *         point and the last, the bottommost. The second point will be
   *         leftmost and the third, the rightmost
   */
  private fun centerEdges(y: ResultPoint, z: ResultPoint,
                          x: ResultPoint, t: ResultPoint): Array<ResultPoint> {

    //
    //       t            t
    //  z                      x
    //        x    OR    z
    //   y                    y
    //

    val yi = y.getX()
    val yj = y.getY()
    val zi = z.getX()
    val zj = z.getY()
    val xi = x.getX()
    val xj = x.getY()
    val ti = t.getX()
    val tj = t.getY()

    return if (yi < width / 2.0f) {
      arrayOf(
          ResultPoint(ti - CORR, tj + CORR),
          ResultPoint(zi + CORR, zj + CORR),
          ResultPoint(xi - CORR, xj - CORR),
          ResultPoint(yi + CORR, yj - CORR))
    } else {
      arrayOf(
          ResultPoint(ti + CORR, tj + CORR),
          ResultPoint(zi + CORR, zj - CORR),
          ResultPoint(xi - CORR, xj + CORR),
          ResultPoint(yi - CORR, yj - CORR))
    }
  }

  /**
   * Determines whether a segment contains a black point
   *
   * @param a          min value of the scanned coordinate
   * @param b          max value of the scanned coordinate
   * @param fixed      value of fixed coordinate
   * @param horizontal set to true if scan must be horizontal, false if vertical
   * @return true if a black point has been found, else false.
   */
  private fun containsBlackPoint(a: Int, b: Int, fixed: Int, horizontal: Boolean): Boolean {

    if (horizontal) {
      for (x in a..b) {
        if (image.get(x, fixed)) {
          return true
        }
      }
    } else {
      for (y in a..b) {
        if (image.get(fixed, y)) {
          return true
        }
      }
    }

    return false
  }

  companion object {
    private const val INIT_SIZE = 10
    private const val CORR = 1
  }

}
