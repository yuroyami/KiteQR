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

import io.github.yuroyami.kiteqr.JavaRandom
import kotlin.test.*

/**
 * @author Sean Owen
 */
class BitArrayTest {

  @Test
  fun testGetSet() {
    val array = BitArray(33)
    for (i in 0 until 33) {
      assertFalse(array.get(i))
      array.set(i)
      assertTrue(array.get(i))
    }
  }

  @Test
  fun testGetNextSet1() {
    var array = BitArray(32)
    for (i in 0 until array.getSize()) {
      assertEquals(32, array.getNextSet(i), i.toString())
    }
    array = BitArray(33)
    for (i in 0 until array.getSize()) {
      assertEquals(33, array.getNextSet(i), i.toString())
    }
  }
  
  @Test
  fun testGetNextSet2() {
    var array = BitArray(33)
    array.set(31)
    for (i in 0 until array.getSize()) {
      assertEquals(if (i <= 31) 31 else 33, array.getNextSet(i), i.toString())
    }
    array = BitArray(33)
    array.set(32)
    for (i in 0 until array.getSize()) {
      assertEquals(32, array.getNextSet(i), i.toString())
    }
  }
  
  @Test
  fun testGetNextSet3() {
    val array = BitArray(63)
    array.set(31)
    array.set(32)
    for (i in 0 until array.getSize()) {
      var expected: Int
      if (i <= 31) {
        expected = 31
      } else if (i == 32) {
        expected = 32
      } else {
        expected = 63
      }
      assertEquals(expected, array.getNextSet(i), i.toString())
    }
  }

  @Test
  fun testGetNextSet4() {
    val array = BitArray(63)
    array.set(33)
    array.set(40)
    for (i in 0 until array.getSize()) {
      var expected: Int
      if (i <= 33) {
        expected = 33
      } else if (i <= 40) {
        expected = 40
      } else {
        expected = 63
      }
      assertEquals(expected, array.getNextSet(i), i.toString())
    }
  }
  
  @Test
  fun testGetNextSet5() {
    val r = JavaRandom(0xDEADBEEF.toInt())
    for (i in 0 until 10) {
      val array = BitArray(1 + r.nextInt(100))
      val numSet = r.nextInt(20)
      for (j in 0 until numSet) {
        array.set(r.nextInt(array.getSize()))
      }
      val numQueries = r.nextInt(20)
      for (j in 0 until numQueries) {
        val query = r.nextInt(array.getSize())
        var expected = query
        while (expected < array.getSize() && !array.get(expected)) {
          expected++
        }
        val actual = array.getNextSet(query)
        assertEquals(expected, actual)
      }
    }
  }

  @Test
  fun testSetBulk() {
    val array = BitArray(64)
    array.setBulk(32, 0xFFFF0000.toInt())
    for (i in 0 until 48) {
      assertFalse(array.get(i))
    }
    for (i in 48 until 64) {
      assertTrue(array.get(i))
    }
  }

  @Test
  fun testSetRange() {
    val array = BitArray(64)
    array.setRange(28, 36)
    assertFalse(array.get(27))
    for (i in 28 until 36) {
      assertTrue(array.get(i))
    }
    assertFalse(array.get(36))
  }

  @Test
  fun testClear() {
    val array = BitArray(32)
    for (i in 0 until 32) {
      array.set(i)
    }
    array.clear()
    for (i in 0 until 32) {
      assertFalse(array.get(i))
    }
  }

  @Test
  fun testFlip() {
    val array = BitArray(32)
    assertFalse(array.get(5))
    array.flip(5)
    assertTrue(array.get(5))
    array.flip(5)
    assertFalse(array.get(5))
  }

  @Test
  fun testGetArray() {
    val array = BitArray(64)
    array.set(0)
    array.set(63)
    val ints = array.getBitArray()
    assertEquals(1, ints[0])
    assertEquals(Int.MIN_VALUE, ints[1])
  }

  @Test
  fun testIsRange() {
    val array = BitArray(64)
    assertTrue(array.isRange(0, 64, false))
    assertFalse(array.isRange(0, 64, true))
    array.set(32)
    assertTrue(array.isRange(32, 33, true))
    array.set(31)
    assertTrue(array.isRange(31, 33, true))
    array.set(34)
    assertFalse(array.isRange(31, 35, true))
    for (i in 0 until 31) {
      array.set(i)
    }
    assertTrue(array.isRange(0, 33, true))
    for (i in 33 until 64) {
      array.set(i)
    }
    assertTrue(array.isRange(0, 64, true))
    assertFalse(array.isRange(0, 64, false))
  }

  @Test
  fun reverseAlgorithmTest() {
    val oldBits = intArrayOf(128, 256, 512, 6453324, 50934953)
    for (size in 1 until 160) {
      val newBitsOriginal = reverseOriginal(oldBits.copyOf(), size)
      val newBitArray = BitArray(oldBits.copyOf(), size)
      newBitArray.reverse()
      val newBitsNew = newBitArray.getBitArray()
      assertTrue(arraysAreEqual(newBitsOriginal, newBitsNew, size / 32 + 1))
    }
  }

  @Test
  fun testClone() {
    val array = BitArray(32)
    array.clone().set(0)
    assertFalse(array.get(0))
  }

  @Test
  fun testEquals() {
    val a = BitArray(32)
    val b = BitArray(32)
    assertEquals(a, b)
    assertEquals(a.hashCode(), b.hashCode())
    assertNotEquals(a, BitArray(31))
    a.set(16)
    assertNotEquals(a, b)
    assertNotEquals(a.hashCode(), b.hashCode())
    b.set(16)
    assertEquals(a, b)
    assertEquals(a.hashCode(), b.hashCode())
  }

  private fun reverseOriginal(oldBits: IntArray, size: Int): IntArray {
    val newBits = IntArray(oldBits.size)
    for (i in 0 until size) {
      if (bitSet(oldBits, size - i - 1)) {
        newBits[i / 32] = newBits[i / 32] or (1 shl (i and 0x1F))
      }
    }
    return newBits
  }

  private fun bitSet(bits: IntArray, i: Int): Boolean {
    return (bits[i / 32] and (1 shl (i and 0x1F))) != 0
  }

  private fun arraysAreEqual(left: IntArray, right: IntArray, size: Int): Boolean {
    for (i in 0 until size) {
      if (left[i] != right[i]) {
        return false
      }
    }
    return true
  }

}
