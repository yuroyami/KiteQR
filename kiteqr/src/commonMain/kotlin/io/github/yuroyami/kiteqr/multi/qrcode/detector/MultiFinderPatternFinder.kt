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
// Ported to Kotlin for KiteQR from ZXing core/.../MultiFinderPatternFinder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.multi.qrcode.detector

import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.ResultPointCallback
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.qrcode.detector.FinderPattern
import io.github.yuroyami.kiteqr.qrcode.detector.FinderPatternFinder
import io.github.yuroyami.kiteqr.qrcode.detector.FinderPatternInfo
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/**
 * <p>This class attempts to find finder patterns in a QR Code. Finder patterns are the square
 * markers at three corners of a QR Code.</p>
 *
 * <p>This class is thread-safe but not reentrant. Each thread must allocate its own object.
 *
 * <p>In contrast to {@link FinderPatternFinder}, this class will return an array of all possible
 * QR code locations in the image.</p>
 *
 * <p>Use the TRY_HARDER hint to ask for a more thorough detection.</p>
 *
 * @author Sean Owen
 * @author Hannes Erven
 */
class MultiFinderPatternFinder(
    image: BitMatrix,
    resultPointCallback: ResultPointCallback?
) : FinderPatternFinder(image, resultPointCallback) {

  /**
   * A comparator that orders FinderPatterns by their estimated module size.
   */
  private class ModuleSizeComparator : Comparator<FinderPattern> {
    override fun compare(center1: FinderPattern, center2: FinderPattern): Int {
      val value = center2.getEstimatedModuleSize() - center1.getEstimatedModuleSize()
      return if (value < 0.0) -1 else if (value > 0.0) 1 else 0
    }
  }

  /**
   * @return the 3 best {@link FinderPattern}s from our list of candidates. The "best" are
   *         those that have been detected at least 2 times, and whose module
   *         size differs from the average among those patterns the least
   * @throws NotFoundException if 3 such finder patterns do not exist
   */
  @Throws(NotFoundException::class)
  private fun selectMultipleBestPatterns(): Array<Array<FinderPattern>> {
    val possibleCenters = ArrayList<FinderPattern>()
    for (fp in getPossibleCenters()) {
      if (fp.getCount() >= 2) {
        possibleCenters.add(fp)
      }
    }
    val size = possibleCenters.size

    if (size < 3) {
      // Couldn't find enough finder patterns
      throw NotFoundException.getNotFoundInstance()
    }

    /*
     * Begin HE modifications to safely detect multiple codes of equal size
     */
    if (size == 3) {
      return arrayOf(possibleCenters.toTypedArray())
    }

    // Sort by estimated module size to speed up the upcoming checks
    possibleCenters.sortWith(ModuleSizeComparator())

    /*
     * Now lets start: build a list of tuples of three finder locations that
     *  - feature similar module sizes
     *  - are placed in a distance so the estimated module count is within the QR specification
     *  - have similar distance between upper left/right and left top/bottom finder patterns
     *  - form a triangle with 90° angle (checked by comparing top right/bottom left distance
     *    with pythagoras)
     *
     * Note: we allow each point to be used for more than one code region: this might seem
     * counterintuitive at first, but the performance penalty is not that big. At this point,
     * we cannot make a good quality decision whether the three finders actually represent
     * a QR code, or are just by chance laid out so it looks like there might be a QR code there.
     * So, if the layout seems right, lets have the decoder try to decode.
     */

    val results = ArrayList<Array<FinderPattern>>() // holder for the results

    for (i1 in 0 until (size - 2)) {
      val p1 = possibleCenters[i1]
      if (p1 == null) {
        continue
      }

      for (i2 in i1 + 1 until (size - 1)) {
        val p2 = possibleCenters[i2]
        if (p2 == null) {
          continue
        }

        // Compare the expected module sizes; if they are really off, skip
        val vModSize12 = (p1.getEstimatedModuleSize() - p2.getEstimatedModuleSize()) /
            min(p1.getEstimatedModuleSize(), p2.getEstimatedModuleSize())
        val vModSize12A = abs(p1.getEstimatedModuleSize() - p2.getEstimatedModuleSize())
        if (vModSize12A > DIFF_MODSIZE_CUTOFF && vModSize12 >= DIFF_MODSIZE_CUTOFF_PERCENT) {
          // break, since elements are ordered by the module size deviation there cannot be
          // any more interesting elements for the given p1.
          break
        }

        for (i3 in i2 + 1 until size) {
          val p3 = possibleCenters[i3]
          if (p3 == null) {
            continue
          }

          // Compare the expected module sizes; if they are really off, skip
          val vModSize23 = (p2.getEstimatedModuleSize() - p3.getEstimatedModuleSize()) /
              min(p2.getEstimatedModuleSize(), p3.getEstimatedModuleSize())
          val vModSize23A = abs(p2.getEstimatedModuleSize() - p3.getEstimatedModuleSize())
          if (vModSize23A > DIFF_MODSIZE_CUTOFF && vModSize23 >= DIFF_MODSIZE_CUTOFF_PERCENT) {
            // break, since elements are ordered by the module size deviation there cannot be
            // any more interesting elements for the given p1.
            break
          }

          val test = arrayOf(p1, p2, p3)
          @Suppress("UNCHECKED_CAST")
          ResultPoint.orderBestPatterns(test as Array<ResultPoint>)

          // Calculate the distances: a = topleft-bottomleft, b=topleft-topright, c = diagonal
          val info = FinderPatternInfo(test)
          val dA = ResultPoint.distance(info.getTopLeft(), info.getBottomLeft())
          val dC = ResultPoint.distance(info.getTopRight(), info.getBottomLeft())
          val dB = ResultPoint.distance(info.getTopLeft(), info.getTopRight())

          // Check the sizes
          val estimatedModuleCount = (dA + dB) / (p1.getEstimatedModuleSize() * 2.0f)
          if (estimatedModuleCount > MAX_MODULE_COUNT_PER_EDGE ||
              estimatedModuleCount < MIN_MODULE_COUNT_PER_EDGE) {
            continue
          }

          // Calculate the difference of the edge lengths in percent
          val vABBC = abs((dA - dB) / min(dA, dB))
          if (vABBC >= 0.1f) {
            continue
          }

          // Calculate the diagonal length by assuming a 90° angle at topleft
          val dCpy = sqrt(dA.toDouble() * dA + dB.toDouble() * dB).toFloat()
          // Compare to the real distance in %
          val vPyC = abs((dC - dCpy) / min(dC, dCpy))

          if (vPyC >= 0.1f) {
            continue
          }

          // All tests passed!
          results.add(test)
        }
      }
    }

    if (!results.isEmpty()) {
      return results.toTypedArray()
    }

    // Nothing found!
    throw NotFoundException.getNotFoundInstance()
  }

  @Throws(NotFoundException::class)
  fun findMulti(hints: Map<DecodeHintType, Any?>?): Array<FinderPatternInfo> {
    val tryHarder = hints != null && hints.containsKey(DecodeHintType.TRY_HARDER)
    val image = getImage()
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

    val stateCount = IntArray(5)
    var i = iSkip - 1
    while (i < maxI) {
      // Get a row of black/white values
      doClearCounts(stateCount)
      var currentState = 0
      for (j in 0 until maxJ) {
        if (image.get(j, i)) {
          // Black pixel
          if ((currentState and 1) == 1) { // Counting white pixels
            currentState++
          }
          stateCount[currentState]++
        } else { // White pixel
          if ((currentState and 1) == 0) { // Counting black pixels
            if (currentState == 4) { // A winner?
              if (foundPatternCross(stateCount) && handlePossibleCenter(stateCount, i, j)) { // Yes
                // Clear state to start looking again
                currentState = 0
                doClearCounts(stateCount)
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
      } // for j=...

      if (foundPatternCross(stateCount)) {
        handlePossibleCenter(stateCount, i, maxJ)
      }
      i += iSkip
    } // for i=iSkip-1 ...
    val patternInfo = selectMultipleBestPatterns()
    val result = ArrayList<FinderPatternInfo>()
    for (pattern in patternInfo) {
      @Suppress("UNCHECKED_CAST")
      ResultPoint.orderBestPatterns(pattern as Array<ResultPoint>)
      result.add(FinderPatternInfo(pattern))
    }

    return if (result.isEmpty()) {
      EMPTY_RESULT_ARRAY
    } else {
      result.toTypedArray()
    }
  }

  companion object {
    private val EMPTY_RESULT_ARRAY = arrayOf<FinderPatternInfo>()

    // TODO MIN_MODULE_COUNT and MAX_MODULE_COUNT would be great hints to ask the user for
    // since it limits the number of regions to decode

    // max. legal count of modules per QR code edge (177)
    private const val MAX_MODULE_COUNT_PER_EDGE = 180f
    // min. legal count per modules per QR code edge (11)
    private const val MIN_MODULE_COUNT_PER_EDGE = 9f

    /**
     * More or less arbitrary cutoff point for determining if two finder patterns might belong
     * to the same code if they differ less than DIFF_MODSIZE_CUTOFF_PERCENT percent in their
     * estimated modules sizes.
     */
    private const val DIFF_MODSIZE_CUTOFF_PERCENT = 0.05f

    /**
     * More or less arbitrary cutoff point for determining if two finder patterns might belong
     * to the same code if they differ less than DIFF_MODSIZE_CUTOFF pixels/module in their
     * estimated modules sizes.
     */
    private const val DIFF_MODSIZE_CUTOFF = 0.5f
  }

}
