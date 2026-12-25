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
// Ported to Kotlin for KiteQR from ZXing core/.../FinderPatternFinder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.qrcode.detector

import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.ResultPointCallback
import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.math.abs

/**
 * This class attempts to find finder patterns in a QR Code. Finder patterns are the square
 * markers at three corners of a QR Code.
 *
 * This class is thread-safe but not reentrant. Each thread must allocate its own object.
 *
 */
open class FinderPatternFinder(
    private val image: BitMatrix,
    private val resultPointCallback: ResultPointCallback?
) {

  private val possibleCenters: MutableList<FinderPattern> = ArrayList()

  // A noisy image has thousands of candidates, so the scan must not walk the whole list for each new one.
  /** The indices of [possibleCenters], grouped by the rows that their Y coordinates are in. */
  private val centersByRow: Array<MutableList<Int>> =
      Array(image.getHeight() / ROWS_PER_GROUP + 1) { ArrayList() }

  /** How many of [possibleCenters] were seen at least [CENTER_QUORUM] times. */
  private var confirmedCenters: Int = 0
  private var hasSkipped: Boolean = false
  private val crossCheckStateCount: IntArray = IntArray(5)

  /**
   * Creates a finder that will search the image for three finder patterns.
   *
   * @param image image to search
   */
  constructor(image: BitMatrix) : this(image, null)

  protected fun getImage(): BitMatrix {
    return image
  }

  protected fun getPossibleCenters(): MutableList<FinderPattern> {
    return possibleCenters
  }

  /** True if the last [find] ended before the last row because three patterns were confirmed. */
  internal var stoppedEarly = false
    private set

  /**
   * @param fullScan look at all rows, even after three finder patterns were confirmed. A pattern inside the
   *   data can look like a finder pattern, and then the real third one is further down.
   */
  internal fun find(hints: Map<DecodeHintType, Any?>?, fullScan: Boolean = false): FinderPatternInfo {
    val tryHarder = hints != null && hints.containsKey(DecodeHintType.TRY_HARDER)
    val maxI = image.getHeight()
    val maxJ = image.getWidth()
    // We are looking for black/white/black/white/black modules in
    // 1:1:3:1:1 ratio; this tracks the number of such modules seen so far

    // Let's assume that the maximum version QR Code we support takes up 1/4 the height of the
    // image, and then account for the center being 3 modules in size. This gives the smallest
    // number of pixels the center could be, so skip this often. When trying harder, look for all
    // QR versions regardless of how dense they are.
    var iSkip = (3 * maxI) / (4 * MAX_MODULES)
    if (iSkip < MIN_SKIP || tryHarder) {
      iSkip = MIN_SKIP
    }

    var done = false
    val stateCount = IntArray(5)
    var i = iSkip - 1
    while (i < maxI && !done) {
      // Get a row of black/white values
      doClearCounts(stateCount)
      var currentState = 0
      var j = 0
      while (j < maxJ) {
        if (image.get(j, i)) {
          // Black pixel
          if ((currentState and 1) == 1) { // Counting white pixels
            currentState++
          }
          stateCount[currentState]++
        } else { // White pixel
          if ((currentState and 1) == 0) { // Counting black pixels
            if (currentState == 4) { // A winner?
              if (foundPatternCross(stateCount)) { // Yes
                val confirmed = handlePossibleCenter(stateCount, i, j)
                if (confirmed) {
                  // Start examining every other line. Checking each line turned out to be too
                  // expensive and didn't improve performance.
                  iSkip = 2
                  if (hasSkipped) {
                    done = !fullScan && haveMultiplyConfirmedCenters()
                  } else {
                    val rowSkip = findRowSkip()
                    if (rowSkip > stateCount[2]) {
                      // Skip rows between row of lower confirmed center
                      // and top of presumed third confirmed center
                      // but back up a bit to get a full chance of detecting
                      // it, entire width of center of finder pattern

                      // Skip by rowSkip, but back off by stateCount[2] (size of last center
                      // of pattern we saw) to be conservative, and also back off by iSkip which
                      // is about to be re-added
                      i += rowSkip - stateCount[2] - iSkip
                      j = maxJ - 1
                    }
                  }
                  // Clear state to start looking again
                  currentState = 0
                  doClearCounts(stateCount)
                } else {
                  doShiftCounts2(stateCount)
                  currentState = 3
                  j++
                  continue
                }
              } else { // No, shift counts back by two
                doShiftCounts2(stateCount)
                currentState = 3
              }
            } else {
              stateCount[++currentState]++
            }
          } else { // Counting white pixels
            stateCount[currentState]++
          }
        }
        j++
      }
      if (foundPatternCross(stateCount)) {
        val confirmed = handlePossibleCenter(stateCount, i, maxJ)
        if (confirmed) {
          iSkip = stateCount[0]
          if (hasSkipped) {
            // Found a third one
            done = !fullScan && haveMultiplyConfirmedCenters()
          }
        }
      }
      i += iSkip
    }

    stoppedEarly = done && i < maxI
    val patternInfo = selectBestPatterns()
    @Suppress("UNCHECKED_CAST")
    ResultPoint.orderBestPatterns(patternInfo as Array<ResultPoint>)

    return FinderPatternInfo(patternInfo)
  }

  private fun getCrossCheckStateCount(): IntArray {
    doClearCounts(crossCheckStateCount)
    return crossCheckStateCount
  }

  @Deprecated("only exists for backwards compatibility")
  protected fun clearCounts(counts: IntArray) {
    doClearCounts(counts)
  }

  @Deprecated("only exists for backwards compatibility")
  protected fun shiftCounts2(stateCount: IntArray) {
    doShiftCounts2(stateCount)
  }

  /**
   * After a vertical and horizontal scan finds a potential finder pattern, this method
   * "cross-cross-cross-checks" by scanning down diagonally through the center of the possible
   * finder pattern to see if the same proportion is detected.
   *
   * @param centerI row where a finder pattern was detected
   * @param centerJ center of the section that appears to cross a finder pattern
   * @return true if proportions are withing expected limits
   */
  private fun crossCheckDiagonal(centerI: Int, centerJ: Int): Boolean {
    val stateCount = getCrossCheckStateCount()

    // Start counting up, left from center finding black center mass
    var i = 0
    while (centerI >= i && centerJ >= i && image.get(centerJ - i, centerI - i)) {
      stateCount[2]++
      i++
    }
    if (stateCount[2] == 0) {
      return false
    }

    // Continue up, left finding white space
    while (centerI >= i && centerJ >= i && !image.get(centerJ - i, centerI - i)) {
      stateCount[1]++
      i++
    }
    if (stateCount[1] == 0) {
      return false
    }

    // Continue up, left finding black border
    while (centerI >= i && centerJ >= i && image.get(centerJ - i, centerI - i)) {
      stateCount[0]++
      i++
    }
    if (stateCount[0] == 0) {
      return false
    }

    val maxI = image.getHeight()
    val maxJ = image.getWidth()

    // Now also count down, right from center
    i = 1
    while (centerI + i < maxI && centerJ + i < maxJ && image.get(centerJ + i, centerI + i)) {
      stateCount[2]++
      i++
    }

    while (centerI + i < maxI && centerJ + i < maxJ && !image.get(centerJ + i, centerI + i)) {
      stateCount[3]++
      i++
    }
    if (stateCount[3] == 0) {
      return false
    }

    while (centerI + i < maxI && centerJ + i < maxJ && image.get(centerJ + i, centerI + i)) {
      stateCount[4]++
      i++
    }
    if (stateCount[4] == 0) {
      return false
    }

    return foundPatternDiagonal(stateCount)
  }

  /**
   * After a horizontal scan finds a potential finder pattern, this method
   * "cross-checks" by scanning down vertically through the center of the possible
   * finder pattern to see if the same proportion is detected.
   *
   * @param startI row where a finder pattern was detected
   * @param centerJ center of the section that appears to cross a finder pattern
   * @param maxCount maximum reasonable number of modules that should be
   * observed in any reading state, based on the results of the horizontal scan
   * @return vertical center of finder pattern, or [Float.NaN] if not found
   */
  private fun crossCheckVertical(
      startI: Int,
      centerJ: Int,
      maxCount: Int,
      originalStateCountTotal: Int
  ): Float {
    val image = this.image

    val maxI = image.getHeight()
    val stateCount = getCrossCheckStateCount()

    // Start counting up from center
    var i = startI
    while (i >= 0 && image.get(centerJ, i)) {
      stateCount[2]++
      i--
    }
    if (i < 0) {
      return Float.NaN
    }
    while (i >= 0 && !image.get(centerJ, i) && stateCount[1] <= maxCount) {
      stateCount[1]++
      i--
    }
    // If already too many modules in this state or ran off the edge:
    if (i < 0 || stateCount[1] > maxCount) {
      return Float.NaN
    }
    while (i >= 0 && image.get(centerJ, i) && stateCount[0] <= maxCount) {
      stateCount[0]++
      i--
    }
    if (stateCount[0] > maxCount) {
      return Float.NaN
    }

    // Now also count down from center
    i = startI + 1
    while (i < maxI && image.get(centerJ, i)) {
      stateCount[2]++
      i++
    }
    if (i == maxI) {
      return Float.NaN
    }
    while (i < maxI && !image.get(centerJ, i) && stateCount[3] < maxCount) {
      stateCount[3]++
      i++
    }
    if (i == maxI || stateCount[3] >= maxCount) {
      return Float.NaN
    }
    while (i < maxI && image.get(centerJ, i) && stateCount[4] < maxCount) {
      stateCount[4]++
      i++
    }
    if (stateCount[4] >= maxCount) {
      return Float.NaN
    }

    // If we found a finder-pattern-like section, but its size is more than 40% different than
    // the original, assume it's a false positive
    val stateCountTotal = stateCount[0] + stateCount[1] + stateCount[2] + stateCount[3] +
        stateCount[4]
    if (5 * abs(stateCountTotal - originalStateCountTotal) >= 2 * originalStateCountTotal) {
      return Float.NaN
    }

    return if (foundPatternCross(stateCount)) centerFromEnd(stateCount, i) else Float.NaN
  }

  /**
   * Like [crossCheckVertical], and in fact is basically identical,
   * except it reads horizontally instead of vertically. This is used to cross-cross
   * check a vertical cross check and locate the real center of the alignment pattern.
   */
  private fun crossCheckHorizontal(
      startJ: Int,
      centerI: Int,
      maxCount: Int,
      originalStateCountTotal: Int
  ): Float {
    val image = this.image

    val maxJ = image.getWidth()
    val stateCount = getCrossCheckStateCount()

    var j = startJ
    while (j >= 0 && image.get(j, centerI)) {
      stateCount[2]++
      j--
    }
    if (j < 0) {
      return Float.NaN
    }
    while (j >= 0 && !image.get(j, centerI) && stateCount[1] <= maxCount) {
      stateCount[1]++
      j--
    }
    if (j < 0 || stateCount[1] > maxCount) {
      return Float.NaN
    }
    while (j >= 0 && image.get(j, centerI) && stateCount[0] <= maxCount) {
      stateCount[0]++
      j--
    }
    if (stateCount[0] > maxCount) {
      return Float.NaN
    }

    j = startJ + 1
    while (j < maxJ && image.get(j, centerI)) {
      stateCount[2]++
      j++
    }
    if (j == maxJ) {
      return Float.NaN
    }
    while (j < maxJ && !image.get(j, centerI) && stateCount[3] < maxCount) {
      stateCount[3]++
      j++
    }
    if (j == maxJ || stateCount[3] >= maxCount) {
      return Float.NaN
    }
    while (j < maxJ && image.get(j, centerI) && stateCount[4] < maxCount) {
      stateCount[4]++
      j++
    }
    if (stateCount[4] >= maxCount) {
      return Float.NaN
    }

    // If we found a finder-pattern-like section, but its size is significantly different than
    // the original, assume it's a false positive
    val stateCountTotal = stateCount[0] + stateCount[1] + stateCount[2] + stateCount[3] +
        stateCount[4]
    if (5 * abs(stateCountTotal - originalStateCountTotal) >= originalStateCountTotal) {
      return Float.NaN
    }

    return if (foundPatternCross(stateCount)) centerFromEnd(stateCount, j) else Float.NaN
  }

  /**
   * @param stateCount reading state module counts from horizontal scan
   * @param i row where finder pattern may be found
   * @param j end of possible finder pattern in row
   * @param pureBarcode ignored
   * @return true if a finder pattern candidate was found this time
   * @deprecated only exists for backwards compatibility
   * @see #handlePossibleCenter(int[], int, int)
   */
  @Deprecated("only exists for backwards compatibility")
  protected fun handlePossibleCenter(stateCount: IntArray, i: Int, j: Int, pureBarcode: Boolean): Boolean {
    return handlePossibleCenter(stateCount, i, j)
  }

  /**
   * This is called when a horizontal scan finds a possible alignment pattern. It will
   * cross check with a vertical scan, and if successful, will, ah, cross-cross-check
   * with another horizontal scan. This is needed primarily to locate the real horizontal
   * center of the pattern in cases of extreme skew.
   * And then we cross-cross-cross check with another diagonal scan.
   *
   * If that succeeds the finder pattern location is added to a list that tracks
   * the number of times each location has been nearly-matched as a finder pattern.
   * Each additional find is more evidence that the location is in fact a finder
   * pattern center
   *
   * @param stateCount reading state module counts from horizontal scan
   * @param i row where finder pattern may be found
   * @param j end of possible finder pattern in row
   * @return true if a finder pattern candidate was found this time
   */
  protected fun handlePossibleCenter(stateCount: IntArray, i: Int, j: Int): Boolean {
    val stateCountTotal = stateCount[0] + stateCount[1] + stateCount[2] + stateCount[3] +
        stateCount[4]
    var centerJ = centerFromEnd(stateCount, j)
    val centerI = crossCheckVertical(i, centerJ.toInt(), stateCount[2], stateCountTotal)
    if (!centerI.isNaN()) {
      // Re-cross check
      centerJ = crossCheckHorizontal(centerJ.toInt(), centerI.toInt(), stateCount[2], stateCountTotal)
      if (!centerJ.isNaN() && crossCheckDiagonal(centerI.toInt(), centerJ.toInt())) {
        val estimatedModuleSize = stateCountTotal / 7.0f
        // Look for about the same center and module size:
        val index = findCenter(estimatedModuleSize, centerI, centerJ)
        if (index >= 0) {
          val center = possibleCenters[index]
          val combined = center.combineEstimate(centerI, centerJ, estimatedModuleSize)
          possibleCenters[index] = combined
          if (combined.getCount() == CENTER_QUORUM) {
            confirmedCenters++
          }
          val oldGroup = rowGroup(center.getY())
          val newGroup = rowGroup(combined.getY())
          if (newGroup != oldGroup) {
            centersByRow[oldGroup].remove(index)
            centersByRow[newGroup].add(index)
          }
        } else {
          val point = FinderPattern(centerJ, centerI, estimatedModuleSize)
          centersByRow[rowGroup(centerI)].add(possibleCenters.size)
          possibleCenters.add(point)
          resultPointCallback?.foundPossibleResultPoint(point)
        }
        return true
      }
    }
    return false
  }

  /**
   * @return index of the first of [possibleCenters] with about this center and module size, or -1
   */
  private fun findCenter(moduleSize: Float, centerI: Float, centerJ: Float): Int {
    var first = -1
    // One row more on both sides makes up for the rounding of the sums
    for (group in rowGroup(centerI - moduleSize - 1)..rowGroup(centerI + moduleSize + 1)) {
      for (index in centersByRow[group]) {
        if ((first < 0 || index < first) && possibleCenters[index].aboutEquals(moduleSize, centerI, centerJ)) {
          first = index
        }
      }
    }
    return first
  }

  private fun rowGroup(y: Float): Int = (y.toInt() / ROWS_PER_GROUP).coerceIn(0, centersByRow.size - 1)

  /**
   * @return number of rows we could safely skip during scanning, based on the first
   *         two finder patterns that have been located. In some cases their position will
   *         allow us to infer that the third pattern must lie below a certain point farther
   *         down in the image.
   */
  private fun findRowSkip(): Int {
    if (confirmedCenters < 2) {
      return 0
    }
    var firstConfirmedCenter: ResultPoint? = null
    for (center in possibleCenters) {
      if (center.getCount() >= CENTER_QUORUM) {
        if (firstConfirmedCenter == null) {
          firstConfirmedCenter = center
        } else {
          // We have two confirmed centers
          // How far down can we skip before resuming looking for the next
          // pattern? In the worst case, only the difference between the
          // difference in the x / y coordinates of the two centers.
          // This is the case where you find top left last.
          hasSkipped = true
          return (abs(firstConfirmedCenter.getX() - center.getX()) -
              abs(firstConfirmedCenter.getY() - center.getY())).toInt() / 2
        }
      }
    }
    return 0
  }

  /**
   * @return true iff we have found at least 3 finder patterns that have been detected
   *         at least [CENTER_QUORUM] times each, and, the estimated module size of the
   *         candidates is "pretty similar"
   */
  private fun haveMultiplyConfirmedCenters(): Boolean {
    if (confirmedCenters < 3) {
      return false
    }
    var totalModuleSize = 0.0f
    val max = possibleCenters.size
    for (pattern in possibleCenters) {
      if (pattern.getCount() >= CENTER_QUORUM) {
        totalModuleSize += pattern.getEstimatedModuleSize()
      }
    }
    // OK, we have at least 3 confirmed centers, but, it's possible that one is a "false positive"
    // and that we need to keep looking. We detect this by asking if the estimated module sizes
    // vary too much. We arbitrarily say that when the total deviation from average exceeds
    // 5% of the total module size estimates, it's too much.
    val average = totalModuleSize / max
    var totalDeviation = 0.0f
    for (pattern in possibleCenters) {
      totalDeviation += abs(pattern.getEstimatedModuleSize() - average)
    }
    return totalDeviation <= 0.05f * totalModuleSize
  }

  /**
   * @return the 3 best [FinderPattern]s from our list of candidates. The "best" are
   *         those have similar module size and form a shape closer to a isosceles right triangle.
   * @throws NotFoundException if 3 such finder patterns do not exist
   */
  private fun selectBestPatterns(): Array<FinderPattern> {

    val startSize = possibleCenters.size
    if (startSize < 3) {
      // Couldn't find enough finder patterns
      throw NotFoundException.getNotFoundInstance()
    }

    var confirmedCount = 0
    for (pattern in possibleCenters) {
      if (pattern.getCount() >= CENTER_QUORUM) {
        confirmedCount++
      }
    }
    if (confirmedCount >= 3 || startSize > MAX_FINDER_PATTERN_CANDIDATES) {
      possibleCenters.removeAll { it.getCount() < CENTER_QUORUM }
    }

    // A more up-to-date version would be "possibleCenters.sort(moduleComparator);"
    // But we need this old syntax for android API 23 (Marshmallow) and below
    // cf. https://github.com/zxing/zxing/issues/1358
    possibleCenters.sortWith(moduleComparator)

    var distortion = Double.MAX_VALUE
    val bestPatterns = arrayOfNulls<FinderPattern>(3)

    for (i in 0 until possibleCenters.size - 2) {
      val fpi = possibleCenters[i]
      val minModuleSize = fpi.getEstimatedModuleSize()

      for (j in i + 1 until possibleCenters.size - 1) {
        val fpj = possibleCenters[j]
        val squares0 = squaredDistance(fpi, fpj)

        for (k in j + 1 until possibleCenters.size) {
          val fpk = possibleCenters[k]
          val maxModuleSize = fpk.getEstimatedModuleSize()
          if (maxModuleSize > minModuleSize * 1.4f) {
            // module size is not similar, and those that follow are larger still
            break
          }

          var a = squares0
          var b = squaredDistance(fpj, fpk)
          var c = squaredDistance(fpi, fpk)

          // sorts ascending - inlined
          if (a < b) {
            if (b > c) {
              if (a < c) {
                val temp = b
                b = c
                c = temp
              } else {
                val temp = a
                a = c
                c = b
                b = temp
              }
            }
          } else {
            if (b < c) {
              if (a < c) {
                val temp = a
                a = b
                b = temp
              } else {
                val temp = a
                a = b
                b = c
                c = temp
              }
            } else {
              val temp = a
              a = c
              c = temp
            }
          }

          // a^2 + b^2 = c^2 (Pythagorean theorem), and a = b (isosceles triangle).
          // Since any right triangle satisfies the formula c^2 - b^2 - a^2 = 0,
          // we need to check both two equal sides separately.
          // The value of |c^2 - 2 * b^2| + |c^2 - 2 * a^2| increases as dissimilarity
          // from isosceles right triangle.
          // Heuristically it seems that the following formula works better (although it's
          // not clear any more why...)
          val d = abs(c - 2 * b) + abs(c - 2 * a)
          if (d < distortion) {
            distortion = d
            bestPatterns[0] = fpi
            bestPatterns[1] = fpj
            bestPatterns[2] = fpk
          }
        }
      }
    }

    if (distortion == Double.MAX_VALUE) {
      throw NotFoundException.getNotFoundInstance()
    }

    return arrayOf(bestPatterns[0]!!, bestPatterns[1]!!, bestPatterns[2]!!)
  }

  companion object {
    private const val CENTER_QUORUM = 2
    private const val ROWS_PER_GROUP = 16
    private const val MAX_FINDER_PATTERN_CANDIDATES = 25
    private val moduleComparator = EstimatedModuleComparator()
    internal const val MIN_SKIP = 3 // 1 pixel/module times 3 modules/center
    internal const val MAX_MODULES = 97 // support up to version 20 for mobile clients

    /**
     * Given a count of black/white/black/white/black pixels just seen and an end position,
     * figures the location of the center of this run.
     */
    private fun centerFromEnd(stateCount: IntArray, end: Int): Float {
      return (end - stateCount[4] - stateCount[3]) - stateCount[2] / 2.0f
    }

    /**
     * @param stateCount count of black/white/black/white/black pixels just read
     * @return true iff the proportions of the counts is close enough to the 1/1/3/1/1 ratios
     *         used by finder patterns to be considered a match
     */
    internal fun foundPatternCross(stateCount: IntArray): Boolean {
      var totalModuleSize = 0
      for (i in 0 until 5) {
        val count = stateCount[i]
        if (count == 0) {
          return false
        }
        totalModuleSize += count
      }
      if (totalModuleSize < 7) {
        return false
      }
      val moduleSize = totalModuleSize / 7.0f
      val maxVariance = moduleSize / 2.0f
      // Allow less than 50% variance from 1-1-3-1-1 proportions
      return abs(moduleSize - stateCount[0]) < maxVariance &&
          abs(moduleSize - stateCount[1]) < maxVariance &&
          abs(3.0f * moduleSize - stateCount[2]) < 3 * maxVariance &&
          abs(moduleSize - stateCount[3]) < maxVariance &&
          abs(moduleSize - stateCount[4]) < maxVariance
    }

    /**
     * @param stateCount count of black/white/black/white/black pixels just read
     * @return true iff the proportions of the counts is close enough to the 1/1/3/1/1 ratios
     *         used by finder patterns to be considered a match
     */
    internal fun foundPatternDiagonal(stateCount: IntArray): Boolean {
      var totalModuleSize = 0
      for (i in 0 until 5) {
        val count = stateCount[i]
        if (count == 0) {
          return false
        }
        totalModuleSize += count
      }
      if (totalModuleSize < 7) {
        return false
      }
      val moduleSize = totalModuleSize / 7.0f
      val maxVariance = moduleSize / 1.333f
      // Allow less than 75% variance from 1-1-3-1-1 proportions
      return abs(moduleSize - stateCount[0]) < maxVariance &&
          abs(moduleSize - stateCount[1]) < maxVariance &&
          abs(3.0f * moduleSize - stateCount[2]) < 3 * maxVariance &&
          abs(moduleSize - stateCount[3]) < maxVariance &&
          abs(moduleSize - stateCount[4]) < maxVariance
    }

    internal fun doClearCounts(counts: IntArray) {
      counts.fill(0)
    }

    internal fun doShiftCounts2(stateCount: IntArray) {
      stateCount[0] = stateCount[2]
      stateCount[1] = stateCount[3]
      stateCount[2] = stateCount[4]
      stateCount[3] = 1
      stateCount[4] = 0
    }

    /**
     * Get square of distance between a and b.
     */
    private fun squaredDistance(a: FinderPattern, b: FinderPattern): Double {
      val x = (a.getX() - b.getX()).toDouble()
      val y = (a.getY() - b.getY()).toDouble()
      return x * x + y * y
    }
  }

  /**
   * Orders by [FinderPattern.getEstimatedModuleSize]
   */
  private class EstimatedModuleComparator : Comparator<FinderPattern> {
    override fun compare(center1: FinderPattern, center2: FinderPattern): Int {
      return center1.getEstimatedModuleSize().compareTo(center2.getEstimatedModuleSize())
    }
  }

}
