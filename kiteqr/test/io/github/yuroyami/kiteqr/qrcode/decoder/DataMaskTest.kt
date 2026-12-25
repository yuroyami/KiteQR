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

package io.github.yuroyami.kiteqr.qrcode.decoder

import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.test.*

/**
 * @author Sean Owen
 */
class DataMaskTest {

  @Test
  fun testMask0() {
    testMaskAcrossDimensions(0, { i, j -> (i + j) % 2 == 0 })
  }

  @Test
  fun testMask1() {
    testMaskAcrossDimensions(1, { i, j -> i % 2 == 0 })
  }

  @Test
  fun testMask2() {
    testMaskAcrossDimensions(2, { i, j -> j % 3 == 0 })
  }

  @Test
  fun testMask3() {
    testMaskAcrossDimensions(3, { i, j -> (i + j) % 3 == 0 })
  }

  @Test
  fun testMask4() {
    testMaskAcrossDimensions(4, { i, j -> (i / 2 + j / 3) % 2 == 0 })
  }

  @Test
  fun testMask5() {
    testMaskAcrossDimensions(5, { i, j -> (i * j) % 2 + (i * j) % 3 == 0 })
  }

  @Test
  fun testMask6() {
    testMaskAcrossDimensions(6, { i, j -> ((i * j) % 2 + (i * j) % 3) % 2 == 0 })
  }

  @Test
  fun testMask7() {
    testMaskAcrossDimensions(7, { i, j -> ((i + j) % 2 + (i * j) % 3) % 2 == 0 })
  }

  private fun testMaskAcrossDimensions(reference: Int, condition: (Int, Int) -> Boolean) {
    val mask = DataMask.values()[reference]
    for (version in 1..40) {
      val dimension = 17 + 4 * version
      testMask(mask, dimension, condition)
    }
  }

  private fun testMask(mask: DataMask, dimension: Int, condition: (Int, Int) -> Boolean) {
    val bits = BitMatrix(dimension)
    mask.unmaskBitMatrix(bits, dimension)
    for (i in 0 until dimension) {
      for (j in 0 until dimension) {
        assertEquals(condition(i, j), bits.get(j, i), "(" + i + ',' + j + ')')
      }
    }
  }

}
