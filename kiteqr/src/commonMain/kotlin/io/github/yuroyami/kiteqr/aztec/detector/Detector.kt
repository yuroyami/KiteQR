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
// Ported to Kotlin for KiteQR from ZXing core/.../Detector.java (Apache-2.0).

package io.github.yuroyami.kiteqr.aztec.detector

import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.aztec.AztecDetectorResult
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.GridSampler
import io.github.yuroyami.kiteqr.common.detector.MathUtils
import io.github.yuroyami.kiteqr.common.detector.WhiteRectangleDetector
import io.github.yuroyami.kiteqr.common.reedsolomon.GenericGF
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonDecoder
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonException
import kotlin.math.floor

/**
 * Encapsulates logic that can detect an Aztec Code in an image, even if the Aztec Code
 * is rotated or skewed, or partially obscured.
 *
 * @author David Olivier
 * @author Frank Yellin
 */
class Detector(private val image: BitMatrix) {

  private var compact = false
  private var readerInit = false
  private var nbLayers = 0
  private var nbDataBlocks = 0
  private var nbCenterLayers = 0
  private var shift = 0

  fun detect(): AztecDetectorResult {
    return detect(false)
  }

  /**
   * Detects an Aztec Code in an image.
   *
   * @param isMirror if true, image is a mirror-image of original
   * @return [AztecDetectorResult] encapsulating results of detecting an Aztec Code
   * @throws NotFoundException if no Aztec Code can be found
   */
  fun detect(isMirror: Boolean): AztecDetectorResult {

    // 1. Get the center of the aztec matrix
    val pCenter = getMatrixCenter()

    // 2. Get the center points of the four diagonal points just outside the bull's eye
    //  [topRight, bottomRight, bottomLeft, topLeft]
    val bullsEyeCorners = getBullsEyeCorners(pCenter)

    if (isMirror) {
      val temp = bullsEyeCorners[0]
      bullsEyeCorners[0] = bullsEyeCorners[2]
      bullsEyeCorners[2] = temp
    }

    // 3. Get the size of the matrix and other parameters from the bull's eye
    val errorsCorrected = extractParameters(bullsEyeCorners)

    // 4. Sample the grid
    val bits = sampleGrid(image,
                          bullsEyeCorners[shift % 4],
                          bullsEyeCorners[(shift + 1) % 4],
                          bullsEyeCorners[(shift + 2) % 4],
                          bullsEyeCorners[(shift + 3) % 4])

    // 5. Get the corners of the matrix.
    val corners = getMatrixCornerPoints(bullsEyeCorners)

    return AztecDetectorResult(bits, corners, compact, nbDataBlocks, nbLayers, errorsCorrected, readerInit)
  }

  /**
   * Extracts the number of data layers and data blocks from the layer around the bull's eye.
   *
   * @param bullsEyeCorners the array of bull's eye corners
   * @return the number of errors corrected during parameter extraction
   * @throws NotFoundException in case of too many errors or invalid parameters
   */
  private fun extractParameters(bullsEyeCorners: Array<ResultPoint>): Int {
    if (!isValid(bullsEyeCorners[0]) || !isValid(bullsEyeCorners[1]) ||
        !isValid(bullsEyeCorners[2]) || !isValid(bullsEyeCorners[3])) {
      throw NotFoundException.getNotFoundInstance()
    }
    val length = 2 * nbCenterLayers
    // Get the bits around the bull's eye
    val sides = intArrayOf(
        sampleLine(bullsEyeCorners[0], bullsEyeCorners[1], length), // Right side
        sampleLine(bullsEyeCorners[1], bullsEyeCorners[2], length), // Bottom
        sampleLine(bullsEyeCorners[2], bullsEyeCorners[3], length), // Left side
        sampleLine(bullsEyeCorners[3], bullsEyeCorners[0], length)  // Top
    )

    // bullsEyeCorners[shift] is the corner of the bulls'eye that has three
    // orientation marks.
    // sides[shift] is the row/column that goes from the corner with three
    // orientation marks to the corner with two.
    shift = getRotation(sides, length)

    // Flatten the parameter bits into a single 28- or 40-bit long
    var parameterData = 0L
    for (i in 0 until 4) {
      val side = sides[(shift + i) % 4]
      if (compact) {
        // Each side of the form ..XXXXXXX. where Xs are parameter data
        parameterData = parameterData shl 7
        parameterData += ((side shr 1) and 0x7F).toLong()
      } else {
        // Each side of the form ..XXXXX.XXXXX. where Xs are parameter data
        parameterData = parameterData shl 10
        parameterData += (((side shr 2) and (0x1f shl 5)) + ((side shr 1) and 0x1F)).toLong()
      }
    }

    // Corrects parameter data using RS.  Returns just the data portion
    // without the error correction.
    val correctedParam = getCorrectedParameterData(parameterData, compact)
    val correctedData = correctedParam.getData()

    val dataMsb: Int
    if (compact) {
      // 8 bits:  2 bits layers and 6 bits data blocks
      nbLayers = (correctedData shr 6) + 1
      nbDataBlocks = (correctedData and 0x3F) + 1
      dataMsb = (correctedData and 0x3F) shr 5
    } else {
      // 16 bits:  5 bits layers and 11 bits data blocks
      nbLayers = (correctedData shr 11) + 1
      nbDataBlocks = (correctedData and 0x7FF) + 1
      dataMsb = (correctedData and 0x7FF) shr 10
    }

    // If the most significant bit of D is set and D exceeds the capacity of L data layers,
    // this symbols is identified as a reader initialization symbol and the most significant
    // bit of D is cleared.
    if (dataMsb == 1) {
      val codewordSize: Int
      if (nbLayers <= 2) {
        codewordSize = 6
      } else if (nbLayers <= 8) {
        codewordSize = 8
      } else if (nbLayers <= 22) {
        codewordSize = 10
      } else {
        codewordSize = 12
      }
      val layersBitCapacity = ((if (compact) 88 else 112) + 16 * nbLayers) * nbLayers
      val dataBits = nbDataBlocks * codewordSize
      if (dataBits > layersBitCapacity) {
        val mask = (if (compact) 0x1F else 0x3FF)
        nbDataBlocks = ((nbDataBlocks - 1) and mask) + 1 // clear data MSB
        readerInit = true
      }
    }

    return correctedParam.getErrorsCorrected()
  }

  /**
   * Corrects the parameter bits using Reed-Solomon algorithm.
   *
   * @param parameterData parameter bits
   * @param compact true if this is a compact Aztec code
   * @return the corrected parameter
   * @throws NotFoundException if the array contains too many errors
   */
  private fun getCorrectedParameterData(parameterData: Long,
                                        compact: Boolean): CorrectedParameter {
    var parameterData = parameterData
    val numCodewords: Int
    val numDataCodewords: Int

    if (compact) {
      numCodewords = 7
      numDataCodewords = 2
    } else {
      numCodewords = 10
      numDataCodewords = 4
    }

    val numECCodewords = numCodewords - numDataCodewords
    val parameterWords = IntArray(numCodewords)
    for (i in numCodewords - 1 downTo 0) {
      parameterWords[i] = parameterData.toInt() and 0xF
      parameterData = parameterData shr 4
    }

    var errorsCorrected = 0
    try {
      val rsDecoder = ReedSolomonDecoder(GenericGF.AZTEC_PARAM)
      errorsCorrected = rsDecoder.decodeWithECCount(parameterWords, numECCodewords)
    } catch (ignored: ReedSolomonException) {
      throw NotFoundException.getNotFoundInstance()
    }

    // Toss the error correction.  Just return the data as an integer
    var result = 0
    for (i in 0 until numDataCodewords) {
      result = (result shl 4) + parameterWords[i]
    }
    return CorrectedParameter(result, errorsCorrected)
  }

  /**
   * Finds the corners of a bull-eye centered on the passed point.
   * This returns the centers of the diagonal points just outside the bull's eye
   * Returns [topRight, bottomRight, bottomLeft, topLeft]
   *
   * @param pCenter Center point
   * @return The corners of the bull-eye
   * @throws NotFoundException If no valid bull-eye can be found
   */
  private fun getBullsEyeCorners(pCenter: Point): Array<ResultPoint> {

    var pina = pCenter
    var pinb = pCenter
    var pinc = pCenter
    var pind = pCenter

    var color = true

    nbCenterLayers = 1
    while (nbCenterLayers < 9) {
      val pouta = getFirstDifferent(pina, color, 1, -1)
      val poutb = getFirstDifferent(pinb, color, 1, 1)
      val poutc = getFirstDifferent(pinc, color, -1, 1)
      val poutd = getFirstDifferent(pind, color, -1, -1)

      //d      a
      //
      //c      b

      if (nbCenterLayers > 2) {
        val q = distance(poutd, pouta) * nbCenterLayers / (distance(pind, pina) * (nbCenterLayers + 2))
        if (q < 0.75 || q > 1.25 || !isWhiteOrBlackRectangle(pouta, poutb, poutc, poutd)) {
          break
        }
      }

      pina = pouta
      pinb = poutb
      pinc = poutc
      pind = poutd

      color = !color
      nbCenterLayers++
    }

    if (nbCenterLayers != 5 && nbCenterLayers != 7) {
      throw NotFoundException.getNotFoundInstance()
    }

    compact = nbCenterLayers == 5

    // Expand the square by .5 pixel in each direction so that we're on the border
    // between the white square and the black square
    val pinax = ResultPoint(pina.getX() + 0.5f, pina.getY() - 0.5f)
    val pinbx = ResultPoint(pinb.getX() + 0.5f, pinb.getY() + 0.5f)
    val pincx = ResultPoint(pinc.getX() - 0.5f, pinc.getY() + 0.5f)
    val pindx = ResultPoint(pind.getX() - 0.5f, pind.getY() - 0.5f)

    // Expand the square so that its corners are the centers of the points
    // just outside the bull's eye.
    return expandSquare(arrayOf(pinax, pinbx, pincx, pindx),
                        2 * nbCenterLayers - 3,
                        2 * nbCenterLayers)
  }

  /**
   * Finds a candidate center point of an Aztec code from an image
   *
   * @return the center point
   */
  private fun getMatrixCenter(): Point {

    var pointA: ResultPoint
    var pointB: ResultPoint
    var pointC: ResultPoint
    var pointD: ResultPoint

    //Get a white rectangle that can be the border of the matrix in center bull's eye or
    try {

      val cornerPoints = WhiteRectangleDetector(image).detect()
      pointA = cornerPoints[0]
      pointB = cornerPoints[1]
      pointC = cornerPoints[2]
      pointD = cornerPoints[3]

    } catch (e: NotFoundException) {

      // This exception can be in case the initial rectangle is white
      // In that case, surely in the bull's eye, we try to expand the rectangle.
      val cx = image.getWidth() / 2
      val cy = image.getHeight() / 2
      pointA = getFirstDifferent(Point(cx + 7, cy - 7), false, 1, -1).toResultPoint()
      pointB = getFirstDifferent(Point(cx + 7, cy + 7), false, 1, 1).toResultPoint()
      pointC = getFirstDifferent(Point(cx - 7, cy + 7), false, -1, 1).toResultPoint()
      pointD = getFirstDifferent(Point(cx - 7, cy - 7), false, -1, -1).toResultPoint()

    }

    //Compute the center of the rectangle
    var cx = MathUtils.round((pointA.getX() + pointD.getX() + pointB.getX() + pointC.getX()) / 4.0f)
    var cy = MathUtils.round((pointA.getY() + pointD.getY() + pointB.getY() + pointC.getY()) / 4.0f)

    // Redetermine the white rectangle starting from previously computed center.
    // This will ensure that we end up with a white rectangle in center bull's eye
    // in order to compute a more accurate center.
    try {
      val cornerPoints = WhiteRectangleDetector(image, 15, cx, cy).detect()
      pointA = cornerPoints[0]
      pointB = cornerPoints[1]
      pointC = cornerPoints[2]
      pointD = cornerPoints[3]
    } catch (e: NotFoundException) {
      // This exception can be in case the initial rectangle is white
      // In that case we try to expand the rectangle.
      pointA = getFirstDifferent(Point(cx + 7, cy - 7), false, 1, -1).toResultPoint()
      pointB = getFirstDifferent(Point(cx + 7, cy + 7), false, 1, 1).toResultPoint()
      pointC = getFirstDifferent(Point(cx - 7, cy + 7), false, -1, 1).toResultPoint()
      pointD = getFirstDifferent(Point(cx - 7, cy - 7), false, -1, -1).toResultPoint()
    }

    // Recompute the center of the rectangle
    cx = MathUtils.round((pointA.getX() + pointD.getX() + pointB.getX() + pointC.getX()) / 4.0f)
    cy = MathUtils.round((pointA.getY() + pointD.getY() + pointB.getY() + pointC.getY()) / 4.0f)

    return Point(cx, cy)
  }

  /**
   * Gets the Aztec code corners from the bull's eye corners and the parameters.
   *
   * @param bullsEyeCorners the array of bull's eye corners
   * @return the array of aztec code corners
   */
  private fun getMatrixCornerPoints(bullsEyeCorners: Array<ResultPoint>): Array<ResultPoint> {
    return expandSquare(bullsEyeCorners, 2 * nbCenterLayers, getDimension())
  }

  /**
   * Creates a BitMatrix by sampling the provided image.
   * topLeft, topRight, bottomRight, and bottomLeft are the centers of the squares on the
   * diagonal just outside the bull's eye.
   */
  private fun sampleGrid(image: BitMatrix,
                         topLeft: ResultPoint,
                         topRight: ResultPoint,
                         bottomRight: ResultPoint,
                         bottomLeft: ResultPoint): BitMatrix {

    val sampler = GridSampler.getInstance()
    val dimension = getDimension()

    val low = dimension / 2.0f - nbCenterLayers
    val high = dimension / 2.0f + nbCenterLayers

    return sampler.sampleGrid(image,
                              dimension,
                              dimension,
                              low, low,   // topleft
                              high, low,  // topright
                              high, high, // bottomright
                              low, high,  // bottomleft
                              topLeft.getX(), topLeft.getY(),
                              topRight.getX(), topRight.getY(),
                              bottomRight.getX(), bottomRight.getY(),
                              bottomLeft.getX(), bottomLeft.getY())
  }

  /**
   * Samples a line.
   *
   * @param p1   start point (inclusive)
   * @param p2   end point (exclusive)
   * @param size number of bits
   * @return the array of bits as an int (first bit is high-order bit of result)
   */
  private fun sampleLine(p1: ResultPoint, p2: ResultPoint, size: Int): Int {
    var result = 0

    val d = distance(p1, p2)
    val moduleSize = d / size
    val px = p1.getX()
    val py = p1.getY()
    val dx = moduleSize * (p2.getX() - p1.getX()) / d
    val dy = moduleSize * (p2.getY() - p1.getY()) / d
    for (i in 0 until size) {
      if (image.get(MathUtils.round(px + i * dx), MathUtils.round(py + i * dy))) {
        result = result or (1 shl (size - i - 1))
      }
    }
    return result
  }

  /**
   * @return true if the border of the rectangle passed in parameter is compound of white points only
   *         or black points only
   */
  private fun isWhiteOrBlackRectangle(p1: Point,
                                      p2: Point,
                                      p3: Point,
                                      p4: Point): Boolean {

    val corr = 3

    val q1 = Point(maxOf(0, p1.getX() - corr), minOf(image.getHeight() - 1, p1.getY() + corr))
    val q2 = Point(maxOf(0, p2.getX() - corr), maxOf(0, p2.getY() - corr))
    val q3 = Point(minOf(image.getWidth() - 1, p3.getX() + corr),
                   maxOf(0, minOf(image.getHeight() - 1, p3.getY() - corr)))
    val q4 = Point(minOf(image.getWidth() - 1, p4.getX() + corr),
                   minOf(image.getHeight() - 1, p4.getY() + corr))

    val cInit = getColor(q4, q1)

    if (cInit == 0) {
      return false
    }

    var c = getColor(q1, q2)

    if (c != cInit) {
      return false
    }

    c = getColor(q2, q3)

    if (c != cInit) {
      return false
    }

    c = getColor(q3, q4)

    return c == cInit

  }

  /**
   * Gets the color of a segment
   *
   * @return 1 if segment more than 90% black, -1 if segment is more than 90% white, 0 else
   */
  private fun getColor(p1: Point, p2: Point): Int {
    val d = distance(p1, p2)
    if (d == 0.0f) {
      return 0
    }
    val dx = (p2.getX() - p1.getX()) / d
    val dy = (p2.getY() - p1.getY()) / d
    var error = 0

    var px = p1.getX().toFloat()
    var py = p1.getY().toFloat()

    val colorModel = image.get(p1.getX(), p1.getY())

    val iMax = floor(d.toDouble()).toInt()
    for (i in 0 until iMax) {
      if (image.get(MathUtils.round(px), MathUtils.round(py)) != colorModel) {
        error++
      }
      px += dx
      py += dy
    }

    val errRatio = error / d

    if (errRatio > 0.1f && errRatio < 0.9f) {
      return 0
    }

    return if ((errRatio <= 0.1f) == colorModel) 1 else -1
  }

  /**
   * Gets the coordinate of the first point with a different color in the given direction
   */
  private fun getFirstDifferent(init: Point, color: Boolean, dx: Int, dy: Int): Point {
    var x = init.getX() + dx
    var y = init.getY() + dy

    while (isValid(x, y) && image.get(x, y) == color) {
      x += dx
      y += dy
    }

    x -= dx
    y -= dy

    while (isValid(x, y) && image.get(x, y) == color) {
      x += dx
    }
    x -= dx

    while (isValid(x, y) && image.get(x, y) == color) {
      y += dy
    }
    y -= dy

    return Point(x, y)
  }

  private fun isValid(x: Int, y: Int): Boolean {
    return x >= 0 && x < image.getWidth() && y >= 0 && y < image.getHeight()
  }

  private fun isValid(point: ResultPoint): Boolean {
    val x = MathUtils.round(point.getX())
    val y = MathUtils.round(point.getY())
    return isValid(x, y)
  }

  private fun getDimension(): Int {
    if (compact) {
      return 4 * nbLayers + 11
    }
    return 4 * nbLayers + 2 * ((2 * nbLayers + 6) / 15) + 15
  }

  internal class Point(private val x: Int, private val y: Int) {

    fun toResultPoint(): ResultPoint {
      return ResultPoint(x.toFloat(), y.toFloat())
    }

    fun getX(): Int {
      return x
    }

    fun getY(): Int {
      return y
    }

    override fun toString(): String {
      return "<" + x + ' ' + y + '>'
    }
  }

  internal class CorrectedParameter(private val data: Int, private val errorsCorrected: Int) {

    fun getData(): Int {
      return data
    }

    fun getErrorsCorrected(): Int {
      return errorsCorrected
    }
  }

  companion object {
    private val EXPECTED_CORNER_BITS = intArrayOf(
        0xee0,  // 07340  XXX .XX X.. ...
        0x1dc,  // 00734  ... XXX .XX X..
        0x83b,  // 04073  X.. ... XXX .XX
        0x707,  // 03407 .XX X.. ... XXX
    )

    private fun getRotation(sides: IntArray, length: Int): Int {
      // In a normal pattern, we expect to See
      //   **    .*             D       A
      //   *      *
      //
      //   .      *
      //   ..    ..             C       B
      //
      // Grab the 3 bits from each of the sides the form the locator pattern and concatenate
      // into a 12-bit integer.  Start with the bit at A
      var cornerBits = 0
      for (side in sides) {
        // XX......X where X's are orientation marks
        val t = ((side shr (length - 2)) shl 1) + (side and 1)
        cornerBits = (cornerBits shl 3) + t
      }
      // Mov the bottom bit to the top, so that the three bits of the locator pattern at A are
      // together.  cornerBits is now:
      //  3 orientation bits at A || 3 orientation bits at B || ... || 3 orientation bits at D
      cornerBits = ((cornerBits and 1) shl 11) + (cornerBits shr 1)
      // The result shift indicates which element of BullsEyeCorners[] goes into the top-left
      // corner. Since the four rotation values have a Hamming distance of 8, we
      // can easily tolerate two errors.
      for (shift in 0 until 4) {
        if ((cornerBits xor EXPECTED_CORNER_BITS[shift]).countOneBits() <= 2) {
          return shift
        }
      }
      throw NotFoundException.getNotFoundInstance()
    }

    /**
     * Expand the square represented by the corner points by pushing out equally in all directions
     *
     * @param cornerPoints the corners of the square, which has the bull's eye at its center
     * @param oldSide the original length of the side of the square in the target bit matrix
     * @param newSide the new length of the size of the square in the target bit matrix
     * @return the corners of the expanded square
     */
    private fun expandSquare(cornerPoints: Array<ResultPoint>, oldSide: Int, newSide: Int): Array<ResultPoint> {
      val ratio = newSide / (2.0f * oldSide)
      var dx = cornerPoints[0].getX() - cornerPoints[2].getX()
      var dy = cornerPoints[0].getY() - cornerPoints[2].getY()
      var centerx = (cornerPoints[0].getX() + cornerPoints[2].getX()) / 2.0f
      var centery = (cornerPoints[0].getY() + cornerPoints[2].getY()) / 2.0f

      val result0 = ResultPoint(centerx + ratio * dx, centery + ratio * dy)
      val result2 = ResultPoint(centerx - ratio * dx, centery - ratio * dy)

      dx = cornerPoints[1].getX() - cornerPoints[3].getX()
      dy = cornerPoints[1].getY() - cornerPoints[3].getY()
      centerx = (cornerPoints[1].getX() + cornerPoints[3].getX()) / 2.0f
      centery = (cornerPoints[1].getY() + cornerPoints[3].getY()) / 2.0f
      val result1 = ResultPoint(centerx + ratio * dx, centery + ratio * dy)
      val result3 = ResultPoint(centerx - ratio * dx, centery - ratio * dy)

      return arrayOf(result0, result1, result2, result3)
    }

    private fun distance(a: Point, b: Point): Float {
      return MathUtils.distance(a.getX(), a.getY(), b.getX(), b.getY())
    }

    private fun distance(a: ResultPoint, b: ResultPoint): Float {
      return MathUtils.distance(a.getX(), a.getY(), b.getX(), b.getY())
    }
  }
}
