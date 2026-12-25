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
 * Tests [GrayscaleLuminanceSource].
 */
class GrayscaleLuminanceSourceTest {

  private val SOURCE =
      GrayscaleLuminanceSource(3, 3, byteArrayOf(
        0x00, 0x7F, 0xFF.toByte(),
        0x3F, 0x7F, 0x3F,
        0x3F, 0x7F, 0x3F))

  @Test
  fun testCrop() {
    assertTrue(SOURCE.isCropSupported())
    val cropped = SOURCE.crop(1, 1, 1, 1)
    assertEquals(1, cropped.getHeight())
    assertEquals(1, cropped.getWidth())
    assertContentEquals(byteArrayOf( 0x7F ), cropped.getRow(0, null))
  }

  @Test
  fun testRotate() {
    assertTrue(SOURCE.isRotateSupported())
    assertContentEquals(byteArrayOf( 0x00, 0x7F, 0xFF.toByte()), SOURCE.getRow(0, null))
    assertContentEquals(byteArrayOf( 0x3F, 0x7F, 0x3F), SOURCE.getRow(1, null))
    assertContentEquals(byteArrayOf( 0x3F, 0x7F, 0x3F), SOURCE.getRow(2, null))
    val rot90 = SOURCE.rotateCounterClockwise()
    assertContentEquals(byteArrayOf( 0xFF.toByte(), 0x3F, 0x3F), rot90.getRow(0, null))
    assertContentEquals(byteArrayOf( 0x7F, 0x7F, 0x7F), rot90.getRow(1, null))
    assertContentEquals(byteArrayOf( 0x00, 0x3F, 0x3F), rot90.getRow(2, null))
    val rot180 = rot90.rotateCounterClockwise()
    assertContentEquals(byteArrayOf( 0x3F, 0x7F, 0x3F), rot180.getRow(0, null))
    assertContentEquals(byteArrayOf( 0x3F, 0x7F, 0x3F), rot180.getRow(1, null))
    assertContentEquals(byteArrayOf( 0xFF.toByte(), 0x7F, 0x00), rot180.getRow(2, null))
    val rot270 = rot180.rotateCounterClockwise()
    assertContentEquals(byteArrayOf( 0x3F, 0x3F, 0x00), rot270.getRow(0, null))
    assertContentEquals(byteArrayOf( 0x7F, 0x7F, 0x7F), rot270.getRow(1, null))
    assertContentEquals(byteArrayOf( 0x3F, 0x3F, 0xFF.toByte()), rot270.getRow(2, null))
    val rot360 = rot270.rotateCounterClockwise()
    assertContentEquals(byteArrayOf( 0x00, 0x7F, 0xFF.toByte()), rot360.getRow(0, null))
    assertContentEquals(byteArrayOf( 0x3F, 0x7F, 0x3F), rot360.getRow(1, null))
    assertContentEquals(byteArrayOf( 0x3F, 0x7F, 0x3F), rot360.getRow(2, null))
    assertContentEquals(SOURCE.getMatrix(), rot360.getMatrix())
  }

  @Test
  fun testRotateCropped() {
    assertTrue(SOURCE.isCropSupported())
    assertTrue(SOURCE.isRotateSupported())
    val cropped = SOURCE.crop(1, 1, 2, 2)
    assertContentEquals(byteArrayOf( 0x7F, 0x3F), cropped.getRow(0, null))
    assertContentEquals(byteArrayOf( 0x7F, 0x3F), cropped.getRow(1, null))
    val rot90 = cropped.rotateCounterClockwise()
    assertContentEquals(byteArrayOf( 0x3F, 0x3F), rot90.getRow(0, null))
    assertContentEquals(byteArrayOf( 0x7F, 0x7F), rot90.getRow(1, null))
    val rot180 = rot90.rotateCounterClockwise()
    assertContentEquals(byteArrayOf( 0x3F, 0x7F), rot180.getRow(0, null))
    assertContentEquals(byteArrayOf( 0x3F, 0x7F), rot180.getRow(1, null))
    val rot270 = rot180.rotateCounterClockwise()
    assertContentEquals(byteArrayOf( 0x7F, 0x7F), rot270.getRow(0, null))
    assertContentEquals(byteArrayOf( 0x3F, 0x3F), rot270.getRow(1, null))
    val rot360 = rot270.rotateCounterClockwise()
    assertContentEquals(byteArrayOf( 0x7F, 0x3F), rot360.getRow(0, null))
    assertContentEquals(byteArrayOf( 0x7F, 0x3F), rot360.getRow(1, null))
    assertContentEquals(cropped.getMatrix(), rot360.getMatrix())
  }

  @Test
  fun testMatrix() {
    assertContentEquals(byteArrayOf( 0x00, 0x7F, 0xFF.toByte(), 0x3F, 0x7F, 0x3F, 0x3F, 0x7F, 0x3F ),
                      SOURCE.getMatrix())
    val croppedFullWidth = SOURCE.crop(0, 1, 3, 2)
    assertContentEquals(byteArrayOf( 0x3F, 0x7F, 0x3F, 0x3F, 0x7F, 0x3F ),
                      croppedFullWidth.getMatrix())
    val croppedCorner = SOURCE.crop(1, 1, 2, 2)
    assertContentEquals(byteArrayOf( 0x7F, 0x3F, 0x7F, 0x3F ),
                      croppedCorner.getMatrix())
  }

  @Test
  fun testGetRow() {
    assertContentEquals(byteArrayOf( 0x3F, 0x7F, 0x3F ), SOURCE.getRow(2, ByteArray(3)))
  }

  @Test
  fun testToString() {
    assertEquals("#+ \n#+#\n#+#\n", SOURCE.toString())
  }

  @Test
  fun testNegativeCrop() {
    assertFailsWith<IllegalArgumentException> {
      SOURCE.crop(-1, 0, 3, 3)
    }
  }

  @Test
  fun testOverflowCrop() {
    assertFailsWith<IllegalArgumentException> {
      SOURCE.crop(1, 0, Int.MAX_VALUE, 3)
    }
  }

  @Test
  fun testNullPixelArray() {
    assertFailsWith<IllegalArgumentException> {
      // Test regression: null pixel array should throw IllegalArgumentException
      RGBLuminanceSource(3, 3, null)
    }
  }

  @Test
  fun testPixelArrayTooSmall() {
    assertFailsWith<IllegalArgumentException> {
      // Test regression: pixel array smaller than width * height should throw IllegalArgumentException
      val width = 3
      val height = 3
      val pixels = IntArray(width * height - 1) // One pixel short
      RGBLuminanceSource(width, height, pixels)
    }
  }

}
