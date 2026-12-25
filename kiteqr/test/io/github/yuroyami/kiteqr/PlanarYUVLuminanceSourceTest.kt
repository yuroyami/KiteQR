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

package io.github.yuroyami.kiteqr

import kotlin.test.*

/**
 * Tests [PlanarYUVLuminanceSource].
 */
class PlanarYUVLuminanceSourceTest {

  private val YUV = byteArrayOf(
      0,  1,  1,  2,  3,  5,
      8, 13, 21, 34, 55, 89,
      0,  -1,  -1,  -2,  -3,  -5,
      -8, -13, -21, -34, -55, -89,
      127, 127, 127, 127, 127, 127,
      127, 127, 127, 127, 127, 127,
  )
  private val COLS = 6
  private val ROWS = 4
  private val Y = ByteArray(COLS * ROWS)
  init {
    YUV.copyInto(Y, 0, 0, Y.size)
  }

  @Test
  fun testNoCrop() {
    val source =
        PlanarYUVLuminanceSource(YUV, COLS, ROWS, 0, 0, COLS, ROWS, false)
    assertEquals(Y, 0, source.getMatrix(), 0, Y.size)
    for (r in 0 until ROWS) {
      assertEquals(Y, r * COLS, source.getRow(r, null), 0, COLS)
    }
  }

  @Test
  fun testCrop() {
    val source =
        PlanarYUVLuminanceSource(YUV, COLS, ROWS, 1, 1, COLS - 2, ROWS - 2, false)
    assertTrue(source.isCropSupported())
    val cropMatrix = source.getMatrix()
    for (r in 0 until ROWS - 2) {
      assertEquals(Y, (r + 1) * COLS + 1, cropMatrix, r * (COLS - 2), COLS - 2)
    }
    for (r in 0 until ROWS - 2) {
      assertEquals(Y, (r + 1) * COLS + 1, source.getRow(r, null), 0, COLS - 2)
    }
  }

  @Test
  fun testThumbnail() {
    val source =
        PlanarYUVLuminanceSource(YUV, COLS, ROWS, 0, 0, COLS, ROWS, false)
    assertContentEquals(
        intArrayOf( 0xFF000000.toInt(), 0xFF010101.toInt(), 0xFF030303.toInt(), 0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFFDFDFD.toInt() ),
        source.renderThumbnail())
  }

  @Test
  fun testNegativeCrop() {
    assertFailsWith<IllegalArgumentException> {
      PlanarYUVLuminanceSource(YUV, COLS, ROWS, -1, 0, COLS, ROWS, false)
    }
  }

  @Test
  fun testOverflowCrop() {
    assertFailsWith<IllegalArgumentException> {
      PlanarYUVLuminanceSource(YUV, COLS, ROWS, 1, 0, Int.MAX_VALUE, ROWS, false)
    }
  }

  private fun assertEquals(expected: ByteArray, expectedFrom: Int, actual: ByteArray, actualFrom: Int, length: Int) {
    for (i in 0 until length) {
      assertEquals(expected[expectedFrom + i], actual[actualFrom + i])
    }
  }

}
