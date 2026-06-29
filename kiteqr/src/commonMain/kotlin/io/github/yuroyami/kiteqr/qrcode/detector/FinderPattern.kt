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
// Ported to Kotlin for KiteQR from ZXing core/.../FinderPattern.java (Apache-2.0).

package io.github.yuroyami.kiteqr.qrcode.detector

import io.github.yuroyami.kiteqr.ResultPoint
import kotlin.math.abs

/**
 * <p>Encapsulates a finder pattern, which are the three square patterns found in
 * the corners of QR Codes. It also encapsulates a count of similar finder patterns,
 * as a convenience to the finder's bookkeeping.</p>
 *
 * @author Sean Owen
 */
class FinderPattern private constructor(
    posX: Float,
    posY: Float,
    private val estimatedModuleSize: Float,
    private val count: Int
) : ResultPoint(posX, posY) {

  internal constructor(posX: Float, posY: Float, estimatedModuleSize: Float) :
      this(posX, posY, estimatedModuleSize, 1)

  fun getEstimatedModuleSize(): Float {
    return estimatedModuleSize
  }

  fun getCount(): Int {
    return count
  }

  /**
   * <p>Determines if this finder pattern "about equals" a finder pattern at the stated
   * position and size -- meaning, it is at nearly the same center with nearly the same size.</p>
   */
  internal fun aboutEquals(moduleSize: Float, i: Float, j: Float): Boolean {
    if (abs(i - getY()) <= moduleSize && abs(j - getX()) <= moduleSize) {
      val moduleSizeDiff = abs(moduleSize - estimatedModuleSize)
      return moduleSizeDiff <= 1.0f || moduleSizeDiff <= estimatedModuleSize
    }
    return false
  }

  /**
   * Combines this object's current estimate of a finder pattern position and module size
   * with a new estimate. It returns a new {@code FinderPattern} containing a weighted average
   * based on count.
   */
  internal fun combineEstimate(i: Float, j: Float, newModuleSize: Float): FinderPattern {
    val combinedCount = count + 1
    val combinedX = (count * getX() + j) / combinedCount
    val combinedY = (count * getY() + i) / combinedCount
    val combinedModuleSize = (count * estimatedModuleSize + newModuleSize) / combinedCount
    return FinderPattern(combinedX, combinedY, combinedModuleSize, combinedCount)
  }

}
