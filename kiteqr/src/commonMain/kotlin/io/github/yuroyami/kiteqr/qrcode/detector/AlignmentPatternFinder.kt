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
// Ported to Kotlin for KiteQR from ZXing core/.../AlignmentPatternFinder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.qrcode.detector

import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ResultPointCallback
import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.math.abs

/**
 * <p>This class attempts to find alignment patterns in a QR Code. Alignment patterns look like finder
 * patterns but are smaller and appear at regular intervals throughout the image.</p>
 *
 * <p>At the moment this only looks for the bottom-right alignment pattern.</p>
 *
 * <p>This is mostly a simplified copy of {@link FinderPatternFinder}. It is copied,
 * pasted and stripped down here for maximum performance but does unfortunately duplicate
 * some code.</p>
 *
 * <p>This class is thread-safe but not reentrant. Each thread must allocate its own object.</p>
 *
 * @author Sean Owen
 */
internal class AlignmentPatternFinder
/**
 * <p>Creates a finder that will look in a portion of the whole image.</p>
 *
 * @param image image to search
 * @param startX left column from which to start searching
 * @param startY top row from which to start searching
 * @param width width of region to search
 * @param height height of region to search
 * @param moduleSize estimated module size so far
 */
(
    private val image: BitMatrix,
    private val startX: Int,
    private val startY: Int,
    private val width: Int,
    private val height: Int,
    private val moduleSize: Float,
    private val resultPointCallback: ResultPointCallback?
) {

  private val possibleCenters: MutableList<AlignmentPattern> = ArrayList(5)
  private val crossCheckStateCount: IntArray = IntArray(3)

  /**
   * <p>This method attempts to find the bottom-right alignment pattern in the image. It is a bit messy since
   * it's pretty performance-critical and so is written to be fast foremost.</p>
   *
   * @return {@link AlignmentPattern} if found
   * @throws NotFoundException if not found
   */
  fun find(): AlignmentPattern {
    val startX = this.startX
    val height = this.height
    val maxJ = startX + width
    val middleI = startY + (height / 2)
    // We are looking for black/white/black modules in 1:1:1 ratio;
    // this tracks the number of black/white/black modules seen so far
    val stateCount = IntArray(3)
    for (iGen in 0 until height) {
      // Search from middle outwards
      val i = middleI + (if ((iGen and 0x01) == 0) (iGen + 1) / 2 else -((iGen + 1) / 2))
      stateCount[0] = 0
      stateCount[1] = 0
      stateCount[2] = 0
      var j = startX
      // Burn off leading white pixels before anything else; if we start in the middle of
      // a white run, it doesn't make sense to count its length, since we don't know if the
      // white run continued to the left of the start point
      while (j < maxJ && !image.get(j, i)) {
        j++
      }
      var currentState = 0
      while (j < maxJ) {
        if (image.get(j, i)) {
          // Black pixel
          if (currentState == 1) { // Counting black pixels
            stateCount[1]++
          } else { // Counting white pixels
            if (currentState == 2) { // A winner?
              if (foundPatternCross(stateCount)) { // Yes
                val confirmed = handlePossibleCenter(stateCount, i, j)
                if (confirmed != null) {
                  return confirmed
                }
              }
              stateCount[0] = stateCount[2]
              stateCount[1] = 1
              stateCount[2] = 0
              currentState = 1
            } else {
              stateCount[++currentState]++
            }
          }
        } else { // White pixel
          if (currentState == 1) { // Counting black pixels
            currentState++
          }
          stateCount[currentState]++
        }
        j++
      }
      if (foundPatternCross(stateCount)) {
        val confirmed = handlePossibleCenter(stateCount, i, maxJ)
        if (confirmed != null) {
          return confirmed
        }
      }

    }

    // Hmm, nothing we saw was observed and confirmed twice. If we had
    // any guess at all, return it.
    if (!possibleCenters.isEmpty()) {
      return possibleCenters[0]
    }

    throw NotFoundException.getNotFoundInstance()
  }

  /**
   * @param stateCount count of black/white/black pixels just read
   * @return true iff the proportions of the counts is close enough to the 1/1/1 ratios
   *         used by alignment patterns to be considered a match
   */
  private fun foundPatternCross(stateCount: IntArray): Boolean {
    val moduleSize = this.moduleSize
    val maxVariance = moduleSize / 2.0f
    for (i in 0 until 3) {
      if (abs(moduleSize - stateCount[i]) >= maxVariance) {
        return false
      }
    }
    return true
  }

  /**
   * <p>After a horizontal scan finds a potential alignment pattern, this method
   * "cross-checks" by scanning down vertically through the center of the possible
   * alignment pattern to see if the same proportion is detected.</p>
   *
   * @param startI row where an alignment pattern was detected
   * @param centerJ center of the section that appears to cross an alignment pattern
   * @param maxCount maximum reasonable number of modules that should be
   * observed in any reading state, based on the results of the horizontal scan
   * @return vertical center of alignment pattern, or {@link Float#NaN} if not found
   */
  private fun crossCheckVertical(
      startI: Int,
      centerJ: Int,
      maxCount: Int,
      originalStateCountTotal: Int
  ): Float {
    val image = this.image

    val maxI = image.getHeight()
    val stateCount = crossCheckStateCount
    stateCount[0] = 0
    stateCount[1] = 0
    stateCount[2] = 0

    // Start counting up from center
    var i = startI
    while (i >= 0 && image.get(centerJ, i) && stateCount[1] <= maxCount) {
      stateCount[1]++
      i--
    }
    // If already too many modules in this state or ran off the edge:
    if (i < 0 || stateCount[1] > maxCount) {
      return Float.NaN
    }
    while (i >= 0 && !image.get(centerJ, i) && stateCount[0] <= maxCount) {
      stateCount[0]++
      i--
    }
    if (stateCount[0] > maxCount) {
      return Float.NaN
    }

    // Now also count down from center
    i = startI + 1
    while (i < maxI && image.get(centerJ, i) && stateCount[1] <= maxCount) {
      stateCount[1]++
      i++
    }
    if (i == maxI || stateCount[1] > maxCount) {
      return Float.NaN
    }
    while (i < maxI && !image.get(centerJ, i) && stateCount[2] <= maxCount) {
      stateCount[2]++
      i++
    }
    if (stateCount[2] > maxCount) {
      return Float.NaN
    }

    val stateCountTotal = stateCount[0] + stateCount[1] + stateCount[2]
    if (5 * abs(stateCountTotal - originalStateCountTotal) >= 2 * originalStateCountTotal) {
      return Float.NaN
    }

    return if (foundPatternCross(stateCount)) centerFromEnd(stateCount, i) else Float.NaN
  }

  /**
   * <p>This is called when a horizontal scan finds a possible alignment pattern. It will
   * cross check with a vertical scan, and if successful, will see if this pattern had been
   * found on a previous horizontal scan. If so, we consider it confirmed and conclude we have
   * found the alignment pattern.</p>
   *
   * @param stateCount reading state module counts from horizontal scan
   * @param i row where alignment pattern may be found
   * @param j end of possible alignment pattern in row
   * @return {@link AlignmentPattern} if we have found the same pattern twice, or null if not
   */
  private fun handlePossibleCenter(stateCount: IntArray, i: Int, j: Int): AlignmentPattern? {
    val stateCountTotal = stateCount[0] + stateCount[1] + stateCount[2]
    val centerJ = centerFromEnd(stateCount, j)
    val centerI = crossCheckVertical(i, centerJ.toInt(), 2 * stateCount[1], stateCountTotal)
    if (!centerI.isNaN()) {
      val estimatedModuleSize = (stateCount[0] + stateCount[1] + stateCount[2]) / 3.0f
      for (center in possibleCenters) {
        // Look for about the same center and module size:
        if (center.aboutEquals(estimatedModuleSize, centerI, centerJ)) {
          return center.combineEstimate(centerI, centerJ, estimatedModuleSize)
        }
      }
      // Hadn't found this before; save it
      val point = AlignmentPattern(centerJ, centerI, estimatedModuleSize)
      possibleCenters.add(point)
      resultPointCallback?.foundPossibleResultPoint(point)
    }
    return null
  }

  companion object {
    /**
     * Given a count of black/white/black pixels just seen and an end position,
     * figures the location of the center of this black/white/black run.
     */
    private fun centerFromEnd(stateCount: IntArray, end: Int): Float {
      return (end - stateCount[2]) - stateCount[1] / 2.0f
    }
  }

}
