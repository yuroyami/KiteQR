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
// Ported to Kotlin for KiteQR from ZXing core/.../Detector.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.detector

import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DetectorResult
import io.github.yuroyami.kiteqr.common.GridSampler
import io.github.yuroyami.kiteqr.common.detector.WhiteRectangleDetector
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * <p>Encapsulates logic that can detect a Data Matrix Code in an image, even if the Data Matrix Code
 * is rotated or skewed, or partially obscured.</p>
 *
 * @author Sean Owen
 */
class Detector(private val image: BitMatrix) {

  private val rectangleDetector: WhiteRectangleDetector = WhiteRectangleDetector(image)

  /**
   * <p>Detects a Data Matrix Code in an image.</p>
   *
   * @return {@link DetectorResult} encapsulating results of detecting a Data Matrix Code
   * @throws NotFoundException if no Data Matrix Code can be found
   */
  fun detect(): DetectorResult {

    val cornerPoints = rectangleDetector.detect()

    var points = detectSolid1(cornerPoints)
    points = detectSolid2(points)
    val correctedTopRight = correctTopRight(points)
      ?: throw NotFoundException.getNotFoundInstance()
    points[3] = correctedTopRight
    points = shiftToModuleCenter(points)

    val topLeft = points[0]
    val bottomLeft = points[1]
    val bottomRight = points[2]
    val topRight = points[3]

    var dimensionTop = transitionsBetween(topLeft, topRight) + 1
    var dimensionRight = transitionsBetween(bottomRight, topRight) + 1
    if ((dimensionTop and 0x01) == 1) {
      dimensionTop += 1
    }
    if ((dimensionRight and 0x01) == 1) {
      dimensionRight += 1
    }

    if (4 * dimensionTop < 6 * dimensionRight && 4 * dimensionRight < 6 * dimensionTop) {
      // The matrix is square
      dimensionTop = max(dimensionTop, dimensionRight)
      dimensionRight = dimensionTop
    }

    val bits = sampleGrid(image,
                          topLeft,
                          bottomLeft,
                          bottomRight,
                          topRight,
                          dimensionTop,
                          dimensionRight)

    return DetectorResult(bits, arrayOf(topLeft, bottomLeft, bottomRight, topRight))
  }

  /**
   * Detect a solid side which has minimum transition.
   */
  private fun detectSolid1(cornerPoints: Array<ResultPoint>): Array<ResultPoint> {
    // 0  2
    // 1  3
    val pointA = cornerPoints[0]
    val pointB = cornerPoints[1]
    val pointC = cornerPoints[3]
    val pointD = cornerPoints[2]

    val trAB = transitionsBetween(pointA, pointB)
    val trBC = transitionsBetween(pointB, pointC)
    val trCD = transitionsBetween(pointC, pointD)
    val trDA = transitionsBetween(pointD, pointA)

    // 0..3
    // :  :
    // 1--2
    var min = trAB
    val points = arrayOf(pointD, pointA, pointB, pointC)
    if (min > trBC) {
      min = trBC
      points[0] = pointA
      points[1] = pointB
      points[2] = pointC
      points[3] = pointD
    }
    if (min > trCD) {
      min = trCD
      points[0] = pointB
      points[1] = pointC
      points[2] = pointD
      points[3] = pointA
    }
    if (min > trDA) {
      points[0] = pointC
      points[1] = pointD
      points[2] = pointA
      points[3] = pointB
    }

    return points
  }

  /**
   * Detect a second solid side next to first solid side.
   */
  private fun detectSolid2(points: Array<ResultPoint>): Array<ResultPoint> {
    // A..D
    // :  :
    // B--C
    val pointA = points[0]
    val pointB = points[1]
    val pointC = points[2]
    val pointD = points[3]

    // Transition detection on the edge is not stable.
    // To safely detect, shift the points to the module center.
    val tr = transitionsBetween(pointA, pointD)
    val pointBs = shiftPoint(pointB, pointC, (tr + 1) * 4)
    val pointCs = shiftPoint(pointC, pointB, (tr + 1) * 4)
    val trBA = transitionsBetween(pointBs, pointA)
    val trCD = transitionsBetween(pointCs, pointD)

    // 0..3
    // |  :
    // 1--2
    if (trBA < trCD) {
      // solid sides: A-B-C
      points[0] = pointA
      points[1] = pointB
      points[2] = pointC
      points[3] = pointD
    } else {
      // solid sides: B-C-D
      points[0] = pointB
      points[1] = pointC
      points[2] = pointD
      points[3] = pointA
    }

    return points
  }

  /**
   * Calculates the corner position of the white top right module.
   */
  private fun correctTopRight(points: Array<ResultPoint>): ResultPoint? {
    // A..D
    // |  :
    // B--C
    val pointA = points[0]
    val pointB = points[1]
    val pointC = points[2]
    val pointD = points[3]

    // shift points for safe transition detection.
    var trTop = transitionsBetween(pointA, pointD)
    var trRight = transitionsBetween(pointB, pointD)
    val pointAs = shiftPoint(pointA, pointB, (trRight + 1) * 4)
    val pointCs = shiftPoint(pointC, pointB, (trTop + 1) * 4)

    trTop = transitionsBetween(pointAs, pointD)
    trRight = transitionsBetween(pointCs, pointD)

    val candidate1 = ResultPoint(
        pointD.getX() + (pointC.getX() - pointB.getX()) / (trTop + 1),
        pointD.getY() + (pointC.getY() - pointB.getY()) / (trTop + 1))
    val candidate2 = ResultPoint(
        pointD.getX() + (pointA.getX() - pointB.getX()) / (trRight + 1),
        pointD.getY() + (pointA.getY() - pointB.getY()) / (trRight + 1))

    if (!isValid(candidate1)) {
      if (isValid(candidate2)) {
        return candidate2
      }
      return null
    }
    if (!isValid(candidate2)) {
      return candidate1
    }

    val sumc1 = transitionsBetween(pointAs, candidate1) + transitionsBetween(pointCs, candidate1)
    val sumc2 = transitionsBetween(pointAs, candidate2) + transitionsBetween(pointCs, candidate2)

    return if (sumc1 > sumc2) {
      candidate1
    } else {
      candidate2
    }
  }

  /**
   * Shift the edge points to the module center.
   */
  private fun shiftToModuleCenter(points: Array<ResultPoint>): Array<ResultPoint> {
    // A..D
    // |  :
    // B--C
    var pointA = points[0]
    var pointB = points[1]
    var pointC = points[2]
    var pointD = points[3]

    // calculate pseudo dimensions
    var dimH = transitionsBetween(pointA, pointD) + 1
    var dimV = transitionsBetween(pointC, pointD) + 1

    // shift points for safe dimension detection
    var pointAs = shiftPoint(pointA, pointB, dimV * 4)
    var pointCs = shiftPoint(pointC, pointB, dimH * 4)

    //  calculate more precise dimensions
    dimH = transitionsBetween(pointAs, pointD) + 1
    dimV = transitionsBetween(pointCs, pointD) + 1
    if ((dimH and 0x01) == 1) {
      dimH += 1
    }
    if ((dimV and 0x01) == 1) {
      dimV += 1
    }

    // WhiteRectangleDetector returns points inside of the rectangle.
    // I want points on the edges.
    val centerX = (pointA.getX() + pointB.getX() + pointC.getX() + pointD.getX()) / 4
    val centerY = (pointA.getY() + pointB.getY() + pointC.getY() + pointD.getY()) / 4
    pointA = moveAway(pointA, centerX, centerY)
    pointB = moveAway(pointB, centerX, centerY)
    pointC = moveAway(pointC, centerX, centerY)
    pointD = moveAway(pointD, centerX, centerY)

    val pointBs: ResultPoint
    val pointDs: ResultPoint

    // shift points to the center of each modules
    pointAs = shiftPoint(pointA, pointB, dimV * 4)
    pointAs = shiftPoint(pointAs, pointD, dimH * 4)
    pointBs = shiftPoint(pointB, pointA, dimV * 4)
    val pointBs2 = shiftPoint(pointBs, pointC, dimH * 4)
    pointCs = shiftPoint(pointC, pointD, dimV * 4)
    pointCs = shiftPoint(pointCs, pointB, dimH * 4)
    pointDs = shiftPoint(pointD, pointC, dimV * 4)
    val pointDs2 = shiftPoint(pointDs, pointA, dimH * 4)

    return arrayOf(pointAs, pointBs2, pointCs, pointDs2)
  }

  private fun isValid(p: ResultPoint): Boolean {
    return p.getX() >= 0 && p.getX() <= image.getWidth() - 1 && p.getY() > 0 && p.getY() <= image.getHeight() - 1
  }

  /**
   * Counts the number of black/white transitions between two points, using something like Bresenham's algorithm.
   */
  private fun transitionsBetween(from: ResultPoint, to: ResultPoint): Int {
    // See QR Code Detector, sizeOfBlackWhiteBlackRun()
    var fromX = from.getX().toInt()
    var fromY = from.getY().toInt()
    var toX = to.getX().toInt()
    var toY = min(image.getHeight() - 1, to.getY().toInt())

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
    val ystep = if (fromY < toY) 1 else -1
    val xstep = if (fromX < toX) 1 else -1
    var transitions = 0
    var inBlack = image.get(if (steep) fromY else fromX, if (steep) fromX else fromY)
    var x = fromX
    var y = fromY
    while (x != toX) {
      val isBlack = image.get(if (steep) y else x, if (steep) x else y)
      if (isBlack != inBlack) {
        transitions++
        inBlack = isBlack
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
    return transitions
  }

  companion object {

    private fun shiftPoint(point: ResultPoint, to: ResultPoint, div: Int): ResultPoint {
      val x = (to.getX() - point.getX()) / (div + 1)
      val y = (to.getY() - point.getY()) / (div + 1)
      return ResultPoint(point.getX() + x, point.getY() + y)
    }

    private fun moveAway(point: ResultPoint, fromX: Float, fromY: Float): ResultPoint {
      var x = point.getX()
      var y = point.getY()

      if (x < fromX) {
        x -= 1
      } else {
        x += 1
      }

      if (y < fromY) {
        y -= 1
      } else {
        y += 1
      }

      return ResultPoint(x, y)
    }

    private fun sampleGrid(image: BitMatrix,
                           topLeft: ResultPoint,
                           bottomLeft: ResultPoint,
                           bottomRight: ResultPoint,
                           topRight: ResultPoint,
                           dimensionX: Int,
                           dimensionY: Int): BitMatrix {

      val sampler = GridSampler.getInstance()

      return sampler.sampleGrid(image,
                                dimensionX,
                                dimensionY,
                                0.5f,
                                0.5f,
                                dimensionX - 0.5f,
                                0.5f,
                                dimensionX - 0.5f,
                                dimensionY - 0.5f,
                                0.5f,
                                dimensionY - 0.5f,
                                topLeft.getX(),
                                topLeft.getY(),
                                topRight.getX(),
                                topRight.getY(),
                                bottomRight.getX(),
                                bottomRight.getY(),
                                bottomLeft.getX(),
                                bottomLeft.getY())
    }

  }

}
