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
// Ported to Kotlin for KiteQR from ZXing core/.../Detector.java (Apache-2.0).

package io.github.yuroyami.kiteqr.qrcode.detector

import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.ResultPointCallback
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DetectorResult
import io.github.yuroyami.kiteqr.common.GridSampler
import io.github.yuroyami.kiteqr.common.PerspectiveTransform
import io.github.yuroyami.kiteqr.common.detector.MathUtils
import io.github.yuroyami.kiteqr.qrcode.decoder.Version
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Encapsulates logic that can detect a QR Code in an image, even if the QR Code
 * is rotated or skewed, or partially obscured.
 *
 */
open class Detector(private val image: BitMatrix) {

  private var resultPointCallback: ResultPointCallback? = null

  protected fun getImage(): BitMatrix {
    return image
  }

  protected fun getResultPointCallback(): ResultPointCallback? {
    return resultPointCallback
  }

  /**
   * Detects a QR Code in an image.
   *
   * @return [DetectorResult] encapsulating results of detecting a QR Code
   * @throws NotFoundException if QR Code cannot be found
   * @throws FormatException if a QR Code cannot be decoded
   */
  fun detect(): DetectorResult {
    return detect(null)
  }

  /**
   * Detects a QR Code in an image.
   *
   * @param hints optional hints to detector
   * @return [DetectorResult] encapsulating results of detecting a QR Code
   * @throws NotFoundException if QR Code cannot be found
   * @throws FormatException if a QR Code cannot be decoded
   */
  fun detect(hints: Map<DecodeHintType, Any?>?): DetectorResult {
    return detect(hints, false)
  }

  /** True if the last [detect] did not look at the whole image for finder patterns. */
  internal var stoppedEarly = false
    private set

  internal fun detect(hints: Map<DecodeHintType, Any?>?, fullScan: Boolean): DetectorResult {

    resultPointCallback = if (hints == null) null
        else hints[DecodeHintType.NEED_RESULT_POINT_CALLBACK] as ResultPointCallback?

    val finder = FinderPatternFinder(image, resultPointCallback)
    stoppedEarly = false
    val info = try {
      finder.find(hints, fullScan)
    } finally {
      stoppedEarly = finder.stoppedEarly
    }

    return processFinderPatternInfo(info)
  }

  protected fun processFinderPatternInfo(info: FinderPatternInfo): DetectorResult {

    val topLeft = info.getTopLeft()
    val topRight = info.getTopRight()
    val bottomLeft = info.getBottomLeft()

    val moduleSize = calculateModuleSize(topLeft, topRight, bottomLeft)
    if (moduleSize < 1.0f) {
      throw NotFoundException.getNotFoundInstance()
    }
    val dimension = computeDimension(topLeft, topRight, bottomLeft, moduleSize)
    val provisionalVersion = Version.getProvisionalVersionForDimension(dimension)
    val modulesBetweenFPCenters = provisionalVersion.getDimensionForVersion() - 7

    var alignmentPattern: AlignmentPattern? = null
    // Anything above version 1 has an alignment pattern
    if (provisionalVersion.getAlignmentPatternCenters().size > 0) {

      // Guess where a "bottom right" finder pattern would have been
      val bottomRightX = topRight.getX() - topLeft.getX() + bottomLeft.getX()
      val bottomRightY = topRight.getY() - topLeft.getY() + bottomLeft.getY()

      // Estimate that alignment pattern is closer by 3 modules
      // from "bottom right" to known top left location
      val correctionToTopLeft = 1.0f - 3.0f / modulesBetweenFPCenters
      val estAlignmentX = (topLeft.getX() + correctionToTopLeft * (bottomRightX - topLeft.getX())).toInt()
      val estAlignmentY = (topLeft.getY() + correctionToTopLeft * (bottomRightY - topLeft.getY())).toInt()

      // Kind of arbitrary -- expand search radius before giving up
      var i = 4
      while (i <= 16) {
        try {
          alignmentPattern = findAlignmentInRegion(moduleSize,
              estAlignmentX,
              estAlignmentY,
              i.toFloat())
          break
        } catch (re: NotFoundException) {
          // try next round
        }
        i = i shl 1
      }
      // If we didn't find alignment pattern... well try anyway without it
    }

    val transform =
        createTransform(topLeft, topRight, bottomLeft, alignmentPattern, dimension)

    val bits = sampleGrid(image, transform, dimension)

    val points: Array<ResultPoint>
    points = if (alignmentPattern == null) {
      arrayOf(bottomLeft, topLeft, topRight)
    } else {
      arrayOf(bottomLeft, topLeft, topRight, alignmentPattern)
    }
    return DetectorResult(bits, points)
  }

  /**
   * Computes an average estimated module size based on estimated derived from the positions
   * of the three finder patterns.
   *
   * @param topLeft detected top-left finder pattern center
   * @param topRight detected top-right finder pattern center
   * @param bottomLeft detected bottom-left finder pattern center
   * @return estimated module size
   */
  protected fun calculateModuleSize(
      topLeft: ResultPoint,
      topRight: ResultPoint,
      bottomLeft: ResultPoint
  ): Float {
    // Take the average
    return (calculateModuleSizeOneWay(topLeft, topRight) +
        calculateModuleSizeOneWay(topLeft, bottomLeft)) / 2.0f
  }

  /**
   * Estimates module size based on two finder patterns -- it uses
   * [sizeOfBlackWhiteBlackRunBothWays] to figure the
   * width of each, measuring along the axis between their centers.
   */
  private fun calculateModuleSizeOneWay(pattern: ResultPoint, otherPattern: ResultPoint): Float {
    val moduleSizeEst1 = sizeOfBlackWhiteBlackRunBothWays(
        pattern.getX().toInt(),
        pattern.getY().toInt(),
        otherPattern.getX().toInt(),
        otherPattern.getY().toInt())
    val moduleSizeEst2 = sizeOfBlackWhiteBlackRunBothWays(
        otherPattern.getX().toInt(),
        otherPattern.getY().toInt(),
        pattern.getX().toInt(),
        pattern.getY().toInt())
    if (moduleSizeEst1.isNaN()) {
      return moduleSizeEst2 / 7.0f
    }
    if (moduleSizeEst2.isNaN()) {
      return moduleSizeEst1 / 7.0f
    }
    // Average them, and divide by 7 since we've counted the width of 3 black modules,
    // and 1 white and 1 black module on either side. Ergo, divide sum by 14.
    return (moduleSizeEst1 + moduleSizeEst2) / 14.0f
  }

  /**
   * See [sizeOfBlackWhiteBlackRun]; computes the total width of
   * a finder pattern by looking for a black-white-black run from the center in the direction
   * of another point (another finder pattern center), and in the opposite direction too.
   */
  private fun sizeOfBlackWhiteBlackRunBothWays(fromX: Int, fromY: Int, toX: Int, toY: Int): Float {

    var result = sizeOfBlackWhiteBlackRun(fromX, fromY, toX, toY)

    // Now count other way -- don't run off image though of course
    var scale = 1.0f
    var otherToX = fromX - (toX - fromX)
    if (otherToX < 0) {
      scale = fromX / (fromX - otherToX).toFloat()
      otherToX = 0
    } else if (otherToX >= image.getWidth()) {
      scale = (image.getWidth() - 1 - fromX) / (otherToX - fromX).toFloat()
      otherToX = image.getWidth() - 1
    }
    var otherToY = (fromY - (toY - fromY) * scale).toInt()

    scale = 1.0f
    if (otherToY < 0) {
      scale = fromY / (fromY - otherToY).toFloat()
      otherToY = 0
    } else if (otherToY >= image.getHeight()) {
      scale = (image.getHeight() - 1 - fromY) / (otherToY - fromY).toFloat()
      otherToY = image.getHeight() - 1
    }
    otherToX = (fromX + (otherToX - fromX) * scale).toInt()

    result += sizeOfBlackWhiteBlackRun(fromX, fromY, otherToX, otherToY)

    // Middle pixel is double-counted this way; subtract 1
    return result - 1.0f
  }

  /**
   * This method traces a line from a point in the image, in the direction towards another point.
   * It begins in a black region, and keeps going until it finds white, then black, then white again.
   * It reports the distance from the start to this point.
   *
   * This is used when figuring out how wide a finder pattern is, when the finder pattern
   * may be skewed or rotated.
   */
  private fun sizeOfBlackWhiteBlackRun(fromX: Int, fromY: Int, toX: Int, toY: Int): Float {
    var fromX = fromX
    var fromY = fromY
    var toX = toX
    var toY = toY
    // Mild variant of Bresenham's algorithm;
    // see http://en.wikipedia.org/wiki/Bresenham's_line_algorithm
    val steep = abs(toY - fromY) > abs(toX - fromX)
    if (steep) {
      var temp = fromX
      fromX = fromY
      fromY = temp
      temp = toX
      toX = toY
      toY = temp
    }

    val dx = abs(toX - fromX)
    val dy = abs(toY - fromY)
    var error = -dx / 2
    val xstep = if (fromX < toX) 1 else -1
    val ystep = if (fromY < toY) 1 else -1

    // In black pixels, looking for white, first or second time.
    var state = 0
    // Loop up until x == toX, but not beyond
    val xLimit = toX + xstep
    var x = fromX
    var y = fromY
    while (x != xLimit) {
      val realX = if (steep) y else x
      val realY = if (steep) x else y

      // Does current pixel mean we have moved white to black or vice versa?
      // Scanning black in state 0,2 and white in state 1, so if we find the wrong
      // color, advance to next state or end if we are in state 2 already
      if ((state == 1) == image.get(realX, realY)) {
        if (state == 2) {
          return MathUtils.distance(x, y, fromX, fromY)
        }
        state++
      }

      error += dy
      if (error > 0) {
        if (y == toY) {
          break
        }
        y += ystep
        error -= dx
      }
      x += xstep
    }
    // Found black-white-black; give the benefit of the doubt that the next pixel outside the image
    // is "white" so this last point at (toX+xStep,toY) is the right ending. This is really a
    // small approximation; (toX+xStep,toY+yStep) might be really correct. Ignore this.
    if (state == 2) {
      return MathUtils.distance(toX + xstep, toY, fromX, fromY)
    }
    // else we didn't find even black-white-black; no estimate is really possible
    return Float.NaN
  }

  /**
   * Attempts to locate an alignment pattern in a limited region of the image, which is
   * guessed to contain it. This method uses [AlignmentPattern].
   *
   * @param overallEstModuleSize estimated module size so far
   * @param estAlignmentX x coordinate of center of area probably containing alignment pattern
   * @param estAlignmentY y coordinate of above
   * @param allowanceFactor number of pixels in all directions to search from the center
   * @return [AlignmentPattern] if found, or null otherwise
   * @throws NotFoundException if an unexpected error occurs during detection
   */
  protected fun findAlignmentInRegion(
      overallEstModuleSize: Float,
      estAlignmentX: Int,
      estAlignmentY: Int,
      allowanceFactor: Float
  ): AlignmentPattern {
    // Look for an alignment pattern (3 modules in size) around where it
    // should be
    val allowance = (allowanceFactor * overallEstModuleSize).toInt()
    val alignmentAreaLeftX = max(0, estAlignmentX - allowance)
    val alignmentAreaRightX = min(image.getWidth() - 1, estAlignmentX + allowance)
    if (alignmentAreaRightX - alignmentAreaLeftX < overallEstModuleSize * 3) {
      throw NotFoundException.getNotFoundInstance()
    }

    val alignmentAreaTopY = max(0, estAlignmentY - allowance)
    val alignmentAreaBottomY = min(image.getHeight() - 1, estAlignmentY + allowance)
    if (alignmentAreaBottomY - alignmentAreaTopY < overallEstModuleSize * 3) {
      throw NotFoundException.getNotFoundInstance()
    }

    val alignmentFinder =
        AlignmentPatternFinder(
            image,
            alignmentAreaLeftX,
            alignmentAreaTopY,
            alignmentAreaRightX - alignmentAreaLeftX,
            alignmentAreaBottomY - alignmentAreaTopY,
            overallEstModuleSize,
            resultPointCallback)
    return alignmentFinder.find()
  }

  companion object {

    private fun createTransform(
        topLeft: ResultPoint,
        topRight: ResultPoint,
        bottomLeft: ResultPoint,
        alignmentPattern: ResultPoint?,
        dimension: Int
    ): PerspectiveTransform {
      val dimMinusThree = dimension - 3.5f
      val bottomRightX: Float
      val bottomRightY: Float
      val sourceBottomRightX: Float
      val sourceBottomRightY: Float
      if (alignmentPattern != null) {
        bottomRightX = alignmentPattern.getX()
        bottomRightY = alignmentPattern.getY()
        sourceBottomRightX = dimMinusThree - 3.0f
        sourceBottomRightY = sourceBottomRightX
      } else {
        // Don't have an alignment pattern, just make up the bottom-right point
        bottomRightX = (topRight.getX() - topLeft.getX()) + bottomLeft.getX()
        bottomRightY = (topRight.getY() - topLeft.getY()) + bottomLeft.getY()
        sourceBottomRightX = dimMinusThree
        sourceBottomRightY = dimMinusThree
      }

      return PerspectiveTransform.quadrilateralToQuadrilateral(
          3.5f,
          3.5f,
          dimMinusThree,
          3.5f,
          sourceBottomRightX,
          sourceBottomRightY,
          3.5f,
          dimMinusThree,
          topLeft.getX(),
          topLeft.getY(),
          topRight.getX(),
          topRight.getY(),
          bottomRightX,
          bottomRightY,
          bottomLeft.getX(),
          bottomLeft.getY())
    }

    private fun sampleGrid(
        image: BitMatrix,
        transform: PerspectiveTransform,
        dimension: Int
    ): BitMatrix {
      val sampler = GridSampler.getInstance()
      return sampler.sampleGrid(image, dimension, dimension, transform)
    }

    /**
     * Computes the dimension (number of modules on a size) of the QR Code based on the position
     * of the finder patterns and estimated module size.
     */
    private fun computeDimension(
        topLeft: ResultPoint,
        topRight: ResultPoint,
        bottomLeft: ResultPoint,
        moduleSize: Float
    ): Int {
      val tltrCentersDimension = MathUtils.round(ResultPoint.distance(topLeft, topRight) / moduleSize)
      val tlblCentersDimension = MathUtils.round(ResultPoint.distance(topLeft, bottomLeft) / moduleSize)
      var dimension = ((tltrCentersDimension + tlblCentersDimension) / 2) + 7
      when (dimension and 0x03) { // mod 4
        0 -> dimension++
        // 1? do nothing
        2 -> dimension--
        3 -> dimension -= 2
      }
      return dimension
    }
  }

}
