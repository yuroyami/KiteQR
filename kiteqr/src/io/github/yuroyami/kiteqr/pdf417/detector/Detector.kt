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
// Ported to Kotlin for KiteQR from ZXing core/.../Detector.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.detector

import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.math.abs
import kotlin.math.max

/**
 * Encapsulates logic that can detect a PDF417 Code in an image, even if the
 * PDF417 Code is rotated or skewed, or partially obscured.
 *
 */
object Detector {

  private val INDEXES_START_PATTERN = intArrayOf(0, 4, 1, 5)
  private val INDEXES_STOP_PATTERN = intArrayOf(6, 2, 7, 3)
  private const val MAX_AVG_VARIANCE = 0.42f
  private const val MAX_INDIVIDUAL_VARIANCE = 0.8f
  private const val MAX_STOP_PATTERN_HEIGHT_VARIANCE = 0.5f

  // B S B S B S B S Bar/Space pattern
  // 11111111 0 1 0 1 0 1 000
  private val START_PATTERN = intArrayOf(8, 1, 1, 1, 1, 1, 1, 3)
  // 1111111 0 1 000 1 0 1 00 1
  private val STOP_PATTERN = intArrayOf(7, 1, 1, 3, 1, 1, 1, 2, 1)
  private const val MAX_PIXEL_DRIFT = 3
  private const val MAX_PATTERN_DRIFT = 5
  // if we set the value too low, then we don't detect the correct height of the bar if the start patterns are damaged.
  // if we set the value too high, then we might detect the start pattern from a neighbor barcode.
  private const val SKIPPED_ROW_COUNT_MAX = 25
  // A PDF471 barcode should have at least 3 rows, with each row being >= 3 times the module width.
  // Therefore it should be at least 9 pixels tall. To be conservative, we use about half the size to
  // ensure we don't miss it.
  private const val ROW_STEP = 5
  private const val BARCODE_MIN_HEIGHT = 10
  private val ROTATIONS = intArrayOf(0, 180, 270, 90)

  /**
   * Detects a PDF417 Code in an image. Checks 0, 90, 180, and 270 degree rotations.
   *
   * @param image barcode image to decode
   * @param hints optional hints to detector
   * @param multiple if true, then the image is searched for multiple codes. If false, then at most one code will
   * be found and returned
   * @return [PDF417DetectorResult] encapsulating results of detecting a PDF417 code
   * @throws NotFoundException if no PDF417 Code can be found
   */
  fun detect(image: BinaryBitmap, hints: Map<DecodeHintType, Any?>?, multiple: Boolean): PDF417DetectorResult {
    // TODO detection improvement, tryHarder could try several different luminance thresholds/blackpoints or even
    // different binarizers
    //boolean tryHarder = hints != null && hints.containsKey(DecodeHintType.TRY_HARDER);

    val originalMatrix = image.getBlackMatrix()
    for (rotation in ROTATIONS) {
      val bitMatrix = applyRotation(originalMatrix, rotation)
      val barcodeCoordinates = detect(multiple, bitMatrix)
      if (!barcodeCoordinates.isEmpty()) {
        return PDF417DetectorResult(bitMatrix, barcodeCoordinates, rotation)
      }
    }
    return PDF417DetectorResult(originalMatrix, ArrayList(), 0)
  }

  /**
   * Applies a rotation to the supplied BitMatrix.
   * @param matrix bit matrix to apply rotation to
   * @param rotation the degrees of rotation to apply
   * @return BitMatrix with applied rotation
   */
  private fun applyRotation(matrix: BitMatrix, rotation: Int): BitMatrix {
    if (rotation % 360 == 0) {
      return matrix
    }

    val newMatrix = matrix.clone()
    newMatrix.rotate(rotation)
    return newMatrix
  }

  /**
   * Detects PDF417 codes in an image. Only checks 0 degree rotation
   * @param multiple if true, then the image is searched for multiple codes. If false, then at most one code will
   * be found and returned
   * @param bitMatrix bit matrix to detect barcodes in
   * @return List of ResultPoint arrays containing the coordinates of found barcodes
   */
  private fun detect(multiple: Boolean, bitMatrix: BitMatrix): List<Array<ResultPoint?>> {
    val barcodeCoordinates = ArrayList<Array<ResultPoint?>>()
    var row = 0
    var column = 0
    var foundBarcodeInRow = false
    while (row < bitMatrix.getHeight()) {
      val vertices = findVertices(bitMatrix, row, column)

      if (vertices[0] == null && vertices[3] == null) {
        if (!foundBarcodeInRow) {
          // we didn't find any barcode so that's the end of searching
          break
        }
        // we didn't find a barcode starting at the given column and row. Try again from the first column and slightly
        // below the lowest barcode we found so far.
        foundBarcodeInRow = false
        column = 0
        for (barcodeCoordinate in barcodeCoordinates) {
          if (barcodeCoordinate[1] != null) {
            row = max(row, barcodeCoordinate[1]!!.getY().toInt())
          }
          if (barcodeCoordinate[3] != null) {
            row = max(row, barcodeCoordinate[3]!!.getY().toInt())
          }
        }
        row += ROW_STEP
        continue
      }
      foundBarcodeInRow = true
      barcodeCoordinates.add(vertices)
      if (!multiple) {
        break
      }
      // if we didn't find a right row indicator column, then continue the search for the next barcode after the
      // start pattern of the barcode just found.
      if (vertices[2] != null) {
        column = vertices[2]!!.getX().toInt()
        row = vertices[2]!!.getY().toInt()
      } else {
        column = vertices[4]!!.getX().toInt()
        row = vertices[4]!!.getY().toInt()
      }
    }
    return barcodeCoordinates
  }

  /**
   * Locate the vertices and the codewords area of a black blob using the Start
   * and Stop patterns as locators.
   *
   * @param matrix the scanned barcode image.
   * @return an array containing the vertices:
   *           vertices[0] x, y top left barcode
   *           vertices[1] x, y bottom left barcode
   *           vertices[2] x, y top right barcode
   *           vertices[3] x, y bottom right barcode
   *           vertices[4] x, y top left codeword area
   *           vertices[5] x, y bottom left codeword area
   *           vertices[6] x, y top right codeword area
   *           vertices[7] x, y bottom right codeword area
   */
  private fun findVertices(matrix: BitMatrix, startRow: Int, startColumn: Int): Array<ResultPoint?> {
    // The search for a pattern's first row never goes above this row. Otherwise detect() could go back up the
    // image and find the same symbol forever.
    val minRow = startRow
    var startRow = startRow
    var startColumn = startColumn
    val height = matrix.getHeight()
    val width = matrix.getWidth()

    val result = arrayOfNulls<ResultPoint>(8)
    var minHeight = BARCODE_MIN_HEIGHT
    copyToResult(result, findFirstStartPattern(matrix, height, width, startRow, startColumn, minHeight),
        INDEXES_START_PATTERN)

    if (result[4] != null) {
      startColumn = result[4]!!.getX().toInt()
      startRow = result[4]!!.getY().toInt()
      if (result[5] != null) {
        val endRow = result[5]!!.getY().toInt()
        val startPatternHeight = endRow - startRow
        minHeight = max(startPatternHeight * MAX_STOP_PATTERN_HEIGHT_VARIANCE, BARCODE_MIN_HEIGHT.toFloat()).toInt()
      }
    }
    val stopPattern = findRowsWithPattern(matrix, height, width, startRow, minRow, startColumn, minHeight, STOP_PATTERN)
    if (stopPattern[0] != null) {
      copyToResult(result, stopPattern, INDEXES_STOP_PATTERN)
    }
    return result
  }

  private fun copyToResult(result: Array<ResultPoint?>, tmpResult: Array<ResultPoint?>, destinationIndexes: IntArray) {
    for (i in destinationIndexes.indices) {
      result[destinationIndexes[i]] = tmpResult[i]
    }
  }

  /**
   * Finds the first start pattern that is high enough. A lower one, such as the rest of a cut-off symbol at the
   * image's edge, must not hide a symbol below it.
   */
  private fun findFirstStartPattern(matrix: BitMatrix,
                                    height: Int,
                                    width: Int,
                                    startRow: Int,
                                    startColumn: Int,
                                    minHeight: Int): Array<ResultPoint?> {
    var row = startRow
    while (true) {
      val rows = findRowsWithPattern(matrix, height, width, row, row, startColumn, minHeight, START_PATTERN)
      val lastRow = rows[2] ?: return rows // none in the rest of the image
      if (rows[0] != null) {
        return rows
      }
      row = lastRow.getY().toInt() + 1
    }
  }

  /**
   * @return the ends of the pattern in its first and last row. If the pattern is lower than minHeight, only the
   *   last row is given, and if there is no pattern, nothing.
   */
  private fun findRowsWithPattern(matrix: BitMatrix,
                                  height: Int,
                                  width: Int,
                                  startRow: Int,
                                  minRow: Int,
                                  startColumn: Int,
                                  minHeight: Int,
                                  pattern: IntArray): Array<ResultPoint?> {
    var startRow = startRow
    val result = arrayOfNulls<ResultPoint>(4)
    var found = false
    val counters = IntArray(pattern.size)
    while (startRow < height) {
      var loc = findGuardPattern(matrix, startColumn, startRow, width, pattern, counters)
      if (loc != null) {
        while (startRow > minRow) {
          val previousRowLoc = findGuardPattern(matrix, startColumn, --startRow, width, pattern, counters)
          if (previousRowLoc != null) {
            loc = previousRowLoc
          } else {
            startRow++
            break
          }
        }
        result[0] = ResultPoint(loc[0].toFloat(), startRow.toFloat())
        result[1] = ResultPoint(loc[1].toFloat(), startRow.toFloat())
        found = true
        break
      }
      startRow += ROW_STEP
    }
    var stopRow = startRow + 1
    // Last row of the current symbol that contains pattern
    if (found) {
      var skippedRowCount = 0
      var previousRowLoc = intArrayOf(result[0]!!.getX().toInt(), result[1]!!.getX().toInt())
      while (stopRow < height) {
        val loc = findGuardPattern(matrix, previousRowLoc[0], stopRow, width, pattern, counters)
        // a found pattern is only considered to belong to the same barcode if the start and end positions
        // don't differ too much. Pattern drift should be not bigger than two for consecutive rows. With
        // a higher number of skipped rows drift could be larger. To keep it simple for now, we allow a slightly
        // larger drift and don't check for skipped rows.
        if (loc != null &&
            abs(previousRowLoc[0] - loc[0]) < MAX_PATTERN_DRIFT &&
            abs(previousRowLoc[1] - loc[1]) < MAX_PATTERN_DRIFT) {
          previousRowLoc = loc
          skippedRowCount = 0
        } else {
          if (skippedRowCount > SKIPPED_ROW_COUNT_MAX) {
            break
          } else {
            skippedRowCount++
          }
        }
        stopRow++
      }
      stopRow -= skippedRowCount + 1
      result[2] = ResultPoint(previousRowLoc[0].toFloat(), stopRow.toFloat())
      result[3] = ResultPoint(previousRowLoc[1].toFloat(), stopRow.toFloat())
    }
    if (stopRow - startRow < minHeight) {
      result[0] = null
      result[1] = null
    }
    return result
  }

  /**
   * @param matrix row of black/white values to search
   * @param column x position to start search
   * @param row y position to start search
   * @param width the number of pixels to search on this row
   * @param pattern pattern of counts of number of black and white pixels that are
   *                 being searched for as a pattern
   * @param counters array of counters, as long as pattern, to re-use
   * @return start/end horizontal offset of guard pattern, as an array of two ints.
   */
  private fun findGuardPattern(matrix: BitMatrix,
                               column: Int,
                               row: Int,
                               width: Int,
                               pattern: IntArray,
                               counters: IntArray): IntArray? {
    counters.fill(0, 0, counters.size)
    var patternStart = column
    var pixelDrift = 0

    // if there are black pixels left of the current pixel shift to the left, but only for MAX_PIXEL_DRIFT pixels
    while (matrix.get(patternStart, row) && patternStart > 0 && pixelDrift++ < MAX_PIXEL_DRIFT) {
      patternStart--
    }
    var x = patternStart
    var counterPosition = 0
    val patternLength = pattern.size
    var isWhite = false
    while (x < width) {
      val pixel = matrix.get(x, row)
      if (pixel != isWhite) {
        counters[counterPosition]++
      } else {
        if (counterPosition == patternLength - 1) {
          if (patternMatchVariance(counters, pattern) < MAX_AVG_VARIANCE) {
            return intArrayOf(patternStart, x)
          }
          patternStart += counters[0] + counters[1]
          counters.copyInto(counters, 0, 2, 2 + (counterPosition - 1))
          counters[counterPosition - 1] = 0
          counters[counterPosition] = 0
          counterPosition--
        } else {
          counterPosition++
        }
        counters[counterPosition] = 1
        isWhite = !isWhite
      }
      x++
    }
    if (counterPosition == patternLength - 1 &&
        patternMatchVariance(counters, pattern) < MAX_AVG_VARIANCE) {
      return intArrayOf(patternStart, x - 1)
    }
    return null
  }

  /**
   * Determines how closely a set of observed counts of runs of black/white
   * values matches a given target pattern. This is reported as the ratio of
   * the total variance from the expected pattern proportions across all
   * pattern elements, to the length of the pattern.
   *
   * @param counters observed counters
   * @param pattern expected pattern
   * @return ratio of total variance between counters and pattern compared to total pattern size
   */
  private fun patternMatchVariance(counters: IntArray, pattern: IntArray): Float {
    val numCounters = counters.size
    var total = 0
    var patternLength = 0
    for (i in 0 until numCounters) {
      total += counters[i]
      patternLength += pattern[i]
    }
    if (total < patternLength) {
      // If we don't even have one pixel per unit of bar width, assume this
      // is too small to reliably match, so fail:
      return Float.POSITIVE_INFINITY
    }
    // We're going to fake floating-point math in integers. We just need to use more bits.
    // Scale up patternLength so that intermediate values below like scaledCounter will have
    // more "significant digits".
    val unitBarWidth = total.toFloat() / patternLength
    val maxIndividualVariance = MAX_INDIVIDUAL_VARIANCE * unitBarWidth

    var totalVariance = 0.0f
    for (x in 0 until numCounters) {
      val counter = counters[x]
      val scaledPattern = pattern[x] * unitBarWidth
      val variance = if (counter > scaledPattern) counter - scaledPattern else scaledPattern - counter
      if (variance > maxIndividualVariance) {
        return Float.POSITIVE_INFINITY
      }
      totalVariance += variance
    }
    return totalVariance / total
  }
}
