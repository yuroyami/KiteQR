/*
 * Copyright 2012 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../MathUtils.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common.detector

import kotlin.math.sqrt

/**
 * General math-related and numeric utility functions.
 */
object MathUtils {

  /**
   * Ends up being a bit faster than [kotlin.math.round]. This merely rounds its
   * argument to the nearest int, where x.5 rounds up to x+1. Semantics of this shortcut
   * differ slightly in that half rounds down for negative
   * values. -2.5 rounds to -3, not -2. For purposes here it makes no difference.
   *
   * @param d real value to round
   * @return nearest [Int]
   */
  fun round(d: Float): Int {
    return (d + (if (d < 0.0f) -0.5f else 0.5f)).toInt()
  }

  /**
   * @param aX point A x coordinate
   * @param aY point A y coordinate
   * @param bX point B x coordinate
   * @param bY point B y coordinate
   * @return Euclidean distance between points A and B
   */
  fun distance(aX: Float, aY: Float, bX: Float, bY: Float): Float {
    val xDiff = (aX - bX).toDouble()
    val yDiff = (aY - bY).toDouble()
    return sqrt(xDiff * xDiff + yDiff * yDiff).toFloat()
  }

  /**
   * @param aX point A x coordinate
   * @param aY point A y coordinate
   * @param bX point B x coordinate
   * @param bY point B y coordinate
   * @return Euclidean distance between points A and B
   */
  fun distance(aX: Int, aY: Int, bX: Int, bY: Int): Float {
    val xDiff = (aX - bX).toDouble()
    val yDiff = (aY - bY).toDouble()
    return sqrt(xDiff * xDiff + yDiff * yDiff).toFloat()
  }

  /**
   * @param array values to sum
   * @return sum of values in array
   */
  fun sum(array: IntArray): Int {
    var count = 0
    for (a in array) {
      count += a
    }
    return count
  }

}
