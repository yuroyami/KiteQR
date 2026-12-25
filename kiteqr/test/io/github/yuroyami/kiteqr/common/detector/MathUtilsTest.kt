/*
 * Copyright 2014 ZXing authors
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

package io.github.yuroyami.kiteqr.common.detector

import kotlin.test.*

/**
 * Tests [MathUtils].
 */
class MathUtilsTest {

  private val EPSILON: Float = 1.0E-8f

  @Test
  fun testRound() {
    assertEquals(-1, MathUtils.round(-1.0f))
    assertEquals(0, MathUtils.round(0.0f))
    assertEquals(1, MathUtils.round(1.0f))

    assertEquals(2, MathUtils.round(1.9f))
    assertEquals(2, MathUtils.round(2.1f))

    assertEquals(3, MathUtils.round(2.5f))

    assertEquals(-2, MathUtils.round(-1.9f))
    assertEquals(-2, MathUtils.round(-2.1f))

    assertEquals(-3, MathUtils.round(-2.5f)) // This differs from Math.round()

    assertEquals(Int.MAX_VALUE, MathUtils.round(Int.MAX_VALUE.toFloat()))
    assertEquals(Int.MIN_VALUE, MathUtils.round(Int.MIN_VALUE.toFloat()))

    assertEquals(Int.MAX_VALUE, MathUtils.round(Float.POSITIVE_INFINITY))
    assertEquals(Int.MIN_VALUE, MathUtils.round(Float.NEGATIVE_INFINITY))

    assertEquals(0, MathUtils.round(Float.NaN))
  }

  @Test
  fun testDistance() {
    assertEquals(kotlin.math.sqrt(8.0).toFloat(), MathUtils.distance(1.0f, 2.0f, 3.0f, 4.0f), EPSILON)
    assertEquals(0.0f, MathUtils.distance(1.0f, 2.0f, 1.0f, 2.0f), EPSILON)

    assertEquals(kotlin.math.sqrt(8.0).toFloat(), MathUtils.distance(1, 2, 3, 4), EPSILON)
    assertEquals(0.0f, MathUtils.distance(1, 2, 1, 2), EPSILON)
  }

  @Test
  fun testSum() {
    assertEquals(0, MathUtils.sum(intArrayOf()))
    assertEquals(1, MathUtils.sum(intArrayOf(1)))
    assertEquals(4, MathUtils.sum(intArrayOf(1, 3)))
    assertEquals(0, MathUtils.sum(intArrayOf(-1, 1)))
  }

}
