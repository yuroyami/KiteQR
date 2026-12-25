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

package io.github.yuroyami.kiteqr.common

import kotlin.test.*

/**
 * @author Sean Owen
 * @author dswitkin@google.com (Daniel Switkin)
 */
class BitMatrixTest {

  private val BIT_MATRIX_POINTS = intArrayOf( 1, 2, 2, 0, 3, 1 )

  @Test
  fun testGetSet() {
    val matrix = BitMatrix(33)
    assertEquals(33, matrix.getHeight())
    for (y in 0 until 33) {
      for (x in 0 until 33) {
        if (y * x % 3 == 0) {
          matrix.set(x, y)
        }
      }
    }
    for (y in 0 until 33) {
      for (x in 0 until 33) {
        assertEquals(y * x % 3 == 0, matrix.get(x, y))
      }
    }
  }

  @Test
  fun testSetRegion() {
    val matrix = BitMatrix(5)
    matrix.setRegion(1, 1, 3, 3)
    for (y in 0 until 5) {
      for (x in 0 until 5) {
        assertEquals(y >= 1 && y <= 3 && x >= 1 && x <= 3, matrix.get(x, y))
      }
    }
  }

  @Test
  fun testEnclosing() {
    val matrix = BitMatrix(5)
    assertNull(matrix.getEnclosingRectangle())
    matrix.setRegion(1, 1, 1, 1)
    assertContentEquals(intArrayOf( 1, 1, 1, 1 ), matrix.getEnclosingRectangle())
    matrix.setRegion(1, 1, 3, 2)
    assertContentEquals(intArrayOf( 1, 1, 3, 2 ), matrix.getEnclosingRectangle())
    matrix.setRegion(0, 0, 5, 5)
    assertContentEquals(intArrayOf( 0, 0, 5, 5 ), matrix.getEnclosingRectangle())
  }

  @Test
  fun testOnBit() {
    val matrix = BitMatrix(5)
    assertNull(matrix.getTopLeftOnBit())
    assertNull(matrix.getBottomRightOnBit())
    matrix.setRegion(1, 1, 1, 1)
    assertContentEquals(intArrayOf( 1, 1 ), matrix.getTopLeftOnBit())
    assertContentEquals(intArrayOf( 1, 1 ), matrix.getBottomRightOnBit())
    matrix.setRegion(1, 1, 3, 2)
    assertContentEquals(intArrayOf( 1, 1 ), matrix.getTopLeftOnBit())
    assertContentEquals(intArrayOf( 3, 2 ), matrix.getBottomRightOnBit())
    matrix.setRegion(0, 0, 5, 5)
    assertContentEquals(intArrayOf( 0, 0 ), matrix.getTopLeftOnBit())
    assertContentEquals(intArrayOf( 4, 4 ), matrix.getBottomRightOnBit())
  }

  @Test
  fun testRectangularMatrix() {
    val matrix = BitMatrix(75, 20)
    assertEquals(75, matrix.getWidth())
    assertEquals(20, matrix.getHeight())
    matrix.set(10, 0)
    matrix.set(11, 1)
    matrix.set(50, 2)
    matrix.set(51, 3)
    matrix.flip(74, 4)
    matrix.flip(0, 5)

    // Should all be on
    assertTrue(matrix.get(10, 0))
    assertTrue(matrix.get(11, 1))
    assertTrue(matrix.get(50, 2))
    assertTrue(matrix.get(51, 3))
    assertTrue(matrix.get(74, 4))
    assertTrue(matrix.get(0, 5))

    // Flip a couple back off
    matrix.flip(50, 2)
    matrix.flip(51, 3)
    assertFalse(matrix.get(50, 2))
    assertFalse(matrix.get(51, 3))
  }

  @Test
  fun testRectangularSetRegion() {
    val matrix = BitMatrix(320, 240)
    assertEquals(320, matrix.getWidth())
    assertEquals(240, matrix.getHeight())
    matrix.setRegion(105, 22, 80, 12)

    // Only bits in the region should be on
    for (y in 0 until 240) {
      for (x in 0 until 320) {
        assertEquals(y >= 22 && y < 34 && x >= 105 && x < 185, matrix.get(x, y))
      }
    }
  }

  @Test
  fun testGetRow() {
    val matrix = BitMatrix(102, 5)
    for (x in 0 until 102) {
      if ((x and 0x03) == 0) {
        matrix.set(x, 2)
      }
    }

    // Should allocate
    val array = matrix.getRow(2, null)
    assertEquals(102, array.getSize())

    // Should reallocate
    var array2 = BitArray(60)
    array2 = matrix.getRow(2, array2)
    assertEquals(102, array2.getSize())

    // Should use provided object, with original BitArray size
    var array3 = BitArray(200)
    array3 = matrix.getRow(2, array3)
    assertEquals(200, array3.getSize())

    for (x in 0 until 102) {
      val on = (x and 0x03) == 0
      assertEquals(on, array.get(x))
      assertEquals(on, array2.get(x))
      assertEquals(on, array3.get(x))
    }
  }

  @Test
  fun testRotate90Simple() {
    val matrix = BitMatrix(3, 3)
    matrix.set(0, 0)
    matrix.set(0, 1)
    matrix.set(1, 2)
    matrix.set(2, 1)

    matrix.rotate90()

    assertTrue(matrix.get(0, 2))
    assertTrue(matrix.get(1, 2))
    assertTrue(matrix.get(2, 1))
    assertTrue(matrix.get(1, 0))
  }

  @Test
  fun testRotate180Simple() {
    val matrix = BitMatrix(3, 3)
    matrix.set(0, 0)
    matrix.set(0, 1)
    matrix.set(1, 2)
    matrix.set(2, 1)

    matrix.rotate180()

    assertTrue(matrix.get(2, 2))
    assertTrue(matrix.get(2, 1))
    assertTrue(matrix.get(1, 0))
    assertTrue(matrix.get(0, 1))
  }

  @Test
  fun testRotate180() {
    testRotate180(7, 4)
    testRotate180(7, 5)
    testRotate180(8, 4)
    testRotate180(8, 5)
  }

  @Test
  fun testParse() {
    val emptyMatrix = BitMatrix(3, 3)
    val fullMatrix = BitMatrix(3, 3)
    fullMatrix.setRegion(0, 0, 3, 3)
    val centerMatrix = BitMatrix(3, 3)
    centerMatrix.setRegion(1, 1, 1, 1)
    val emptyMatrix24 = BitMatrix(2, 4)

    assertEquals(emptyMatrix, BitMatrix.parse("   \n   \n   \n", "x", " "))
    assertEquals(emptyMatrix, BitMatrix.parse("   \n   \r\r\n   \n\r", "x", " "))
    assertEquals(emptyMatrix, BitMatrix.parse("   \n   \n   ", "x", " "))

    assertEquals(fullMatrix, BitMatrix.parse("xxx\nxxx\nxxx\n", "x", " "))

    assertEquals(centerMatrix, BitMatrix.parse("   \n x \n   \n", "x", " "))
    assertEquals(centerMatrix, BitMatrix.parse("      \n  x   \n      \n", "x ", "  "))
    try {
      assertEquals(centerMatrix, BitMatrix.parse("   \n xy\n   \n", "x", " "))
      fail()
    } catch (ex: IllegalArgumentException) {
      // good
    }

    assertEquals(emptyMatrix24, BitMatrix.parse("  \n  \n  \n  \n", "x", " "))

    assertEquals(centerMatrix, BitMatrix.parse(centerMatrix.toString("x", "."), "x", "."))
  }

  @Test
  fun testParseBoolean() {
    val emptyMatrix = BitMatrix(3, 3)
    val fullMatrix = BitMatrix(3, 3)
    fullMatrix.setRegion(0, 0, 3, 3)
    val centerMatrix = BitMatrix(3, 3)
    centerMatrix.setRegion(1, 1, 1, 1)

    val matrix = Array(3) { BooleanArray(3) }
    assertEquals(emptyMatrix, BitMatrix.parse(matrix))
    matrix[1][1] = true
    assertEquals(centerMatrix, BitMatrix.parse(matrix))
    for (arr in matrix) {
      arr.fill(true)
    }
    assertEquals(fullMatrix, BitMatrix.parse(matrix))
  }

  @Test
  fun testUnset() {
    val emptyMatrix = BitMatrix(3, 3)
    val matrix = emptyMatrix.clone()
    matrix.set(1, 1)
    assertNotEquals(emptyMatrix, matrix)
    matrix.unset(1, 1)
    assertEquals(emptyMatrix, matrix)
    matrix.unset(1, 1)
    assertEquals(emptyMatrix, matrix)
  }

  @Test
  fun testXOR() {
    val emptyMatrix = BitMatrix(3, 3)
    val fullMatrix = BitMatrix(3, 3)
    fullMatrix.setRegion(0, 0, 3, 3)
    val centerMatrix = BitMatrix(3, 3)
    centerMatrix.setRegion(1, 1, 1, 1)
    val invertedCenterMatrix = fullMatrix.clone()
    invertedCenterMatrix.unset(1, 1)
    val badMatrix = BitMatrix(4, 4)

    testXOR(emptyMatrix, emptyMatrix, emptyMatrix)
    testXOR(emptyMatrix, centerMatrix, centerMatrix)
    testXOR(emptyMatrix, fullMatrix, fullMatrix)

    testXOR(centerMatrix, emptyMatrix, centerMatrix)
    testXOR(centerMatrix, centerMatrix, emptyMatrix)
    testXOR(centerMatrix, fullMatrix, invertedCenterMatrix)

    testXOR(invertedCenterMatrix, emptyMatrix, invertedCenterMatrix)
    testXOR(invertedCenterMatrix, centerMatrix, fullMatrix)
    testXOR(invertedCenterMatrix, fullMatrix, centerMatrix)

    testXOR(fullMatrix, emptyMatrix, fullMatrix)
    testXOR(fullMatrix, centerMatrix, invertedCenterMatrix)
    testXOR(fullMatrix, fullMatrix, emptyMatrix)

    try {
      emptyMatrix.clone().xor(badMatrix)
      fail()
    } catch (ex: IllegalArgumentException) {
      // good
    }

    try {
      badMatrix.clone().xor(emptyMatrix)
      fail()
    } catch (ex: IllegalArgumentException) {
      // good
    }
  }


  private fun testXOR(dataMatrix: BitMatrix, flipMatrix: BitMatrix, expectedMatrix: BitMatrix) {
    val matrix = dataMatrix.clone()
    matrix.xor(flipMatrix)
    assertEquals(expectedMatrix, matrix)
  }

  private fun testRotate180(width: Int, height: Int) {
    val input = getInput(width, height)
    input.rotate180()
    val expected = getExpected(width, height)

    for (y in 0 until height) {
      for (x in 0 until width) {
        assertEquals(expected.get(x, y), input.get(x, y), "(" + x + ',' + y + ')')
      }
    }
  }

  private fun getExpected(width: Int, height: Int): BitMatrix {
    val result = BitMatrix(width, height)
    for (i in 0 until BIT_MATRIX_POINTS.size step 2) {
      result.set(width - 1 - BIT_MATRIX_POINTS[i], height - 1 - BIT_MATRIX_POINTS[i + 1])
    }
    return result
  }

  private fun getInput(width: Int, height: Int): BitMatrix {
    val result = BitMatrix(width, height)
    for (i in 0 until BIT_MATRIX_POINTS.size step 2) {
      result.set(BIT_MATRIX_POINTS[i], BIT_MATRIX_POINTS[i + 1])
    }
    return result
  }

  @Test
  fun testFlipDoesNotCorruptPaddingBits() {
    // Width 5 means rowSize = 1, so last int has 27 padding bits
    val matrix = BitMatrix(5, 5)
    // Flip all bits in empty matrix
    matrix.flip()

    // All logical bits should be true
    for (y in 0 until 5) {
      for (x in 0 until 5) {
        assertTrue(matrix.get(x, y), "Bit (" + x + "," + y + ") should be true after flip()")
      }
    }

    // getTopLeftOnBit should return (0, 0), not something beyond width due to padding bits
    val topLeft = matrix.getTopLeftOnBit()
    assertNotNull(topLeft)
    assertContentEquals(intArrayOf( 0, 0 ), topLeft)

    // getBottomRightOnBit should return (4, 4), not (31, 4) or worse due to padding
    val bottomRight = matrix.getBottomRightOnBit()
    assertNotNull(bottomRight)
    assertContentEquals(intArrayOf( 4, 4 ), bottomRight)

    // getEnclosingRectangle should return (0, 0, 5, 5), not (0, 0, 32, 5) due to padding
    val enclosing = matrix.getEnclosingRectangle()
    assertNotNull(enclosing)
    assertContentEquals(intArrayOf( 0, 0, 5, 5 ), enclosing)

    // Double flip should restore the matrix to all-zeros, equal to a fresh matrix
    matrix.flip()
    assertEquals(BitMatrix(5, 5), matrix)
  }

  companion object {
    fun matrixToString(result: BitMatrix): String {
      assertEquals(1, result.getHeight())
      val builder = StringBuilder(result.getWidth())
      for (i in 0 until result.getWidth()) {
        builder.append(if (result.get(i, 0)) '1' else '0')
      }
      return builder.toString()
    }
  }
}
