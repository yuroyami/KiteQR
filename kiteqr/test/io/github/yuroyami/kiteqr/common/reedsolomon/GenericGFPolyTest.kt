/*
 * Copyright 2018 ZXing authors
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

package io.github.yuroyami.kiteqr.common.reedsolomon

import kotlin.test.*

/**
 * Tests [GenericGFPoly].
 */
class GenericGFPolyTest {

  private val FIELD = GenericGF.QR_CODE_FIELD_256

  @Test
  fun testPolynomialString() {
    assertEquals("0", FIELD.getZero().toString())
    assertEquals("-1", FIELD.buildMonomial(0, -1).toString())
    var p = GenericGFPoly(FIELD, intArrayOf(3, 0, -2, 1, 1))
    assertEquals("a^25x^4 - ax^2 + x + 1", p.toString())
    p = GenericGFPoly(FIELD, intArrayOf(3))
    assertEquals("a^25", p.toString())
  }

  @Test
  fun testZero() {
    assertEquals(FIELD.getZero(),FIELD.buildMonomial(1, 0))
    assertEquals(FIELD.getZero(), FIELD.buildMonomial(1, 2).multiply(0))
  }

  @Test
  fun testEvaluate() {
    assertEquals(3, FIELD.buildMonomial(0, 3).evaluateAt(0))
  }

}
