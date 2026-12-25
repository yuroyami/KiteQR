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
// Ported to Kotlin for KiteQR from ZXing core/.../BitArray.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common

import kotlin.math.ceil
import kotlin.math.min

/**
 * A simple, fast array of bits, represented compactly by an array of ints internally.
 *
 */
class BitArray {

  private var bits: IntArray
  private var size: Int

  constructor() {
    this.size = 0
    this.bits = EMPTY_BITS
  }

  constructor(size: Int) {
    this.size = size
    this.bits = makeArray(size)
  }

  // For testing only
  internal constructor(bits: IntArray, size: Int) {
    this.bits = bits
    this.size = size
  }

  fun getSize(): Int {
    return size
  }

  /** The number of ints that hold bits. The array can have more of them, as room to grow. */
  private fun usedInts(): Int {
    return (size + 31) / 32
  }

  fun getSizeInBytes(): Int {
    return (size + 7) / 8
  }

  /** The index of the int with bit [i]. JavaScript does not check array indices, so this does. */
  private fun intIndex(i: Int): Int {
    val index = i / 32
    if (index < 0 || index >= bits.size) {
      throw IndexOutOfBoundsException("Bit $i is outside an array of $size bits")
    }
    return index
  }

  private fun ensureCapacity(newSize: Int) {
    if (newSize > bits.size * 32) {
      val newBits = makeArray(ceil(newSize / LOAD_FACTOR).toInt())
      bits.copyInto(newBits, 0, 0, bits.size)
      this.bits = newBits
    }
  }

  /**
   * @param i bit to get
   * @return true iff bit i is set
   */
  fun get(i: Int): Boolean {
    return (bits[intIndex(i)] and (1 shl (i and 0x1F))) != 0
  }

  /**
   * Sets bit i.
   *
   * @param i bit to set
   */
  fun set(i: Int) {
    val index = intIndex(i)
    bits[index] = bits[index] or (1 shl (i and 0x1F))
  }

  /**
   * Flips bit i.
   *
   * @param i bit to set
   */
  fun flip(i: Int) {
    val index = intIndex(i)
    bits[index] = bits[index] xor (1 shl (i and 0x1F))
  }

  /**
   * @param from first bit to check
   * @return index of first bit that is set, starting from the given index, or size if none are set
   *  at or beyond this given index
   * @see .getNextUnset
   */
  fun getNextSet(from: Int): Int {
    if (from >= size) {
      return size
    }
    var bitsOffset = from / 32
    var currentBits = bits[bitsOffset]
    // mask off lesser bits first
    currentBits = currentBits and -(1 shl (from and 0x1F))
    while (currentBits == 0) {
      if (++bitsOffset == bits.size) {
        return size
      }
      currentBits = bits[bitsOffset]
    }
    val result = (bitsOffset * 32) + currentBits.countTrailingZeroBits()
    return min(result, size)
  }

  /**
   * @param from index to start looking for unset bit
   * @return index of next unset bit, or `size` if none are unset until the end
   * @see .getNextSet
   */
  fun getNextUnset(from: Int): Int {
    if (from >= size) {
      return size
    }
    var bitsOffset = from / 32
    var currentBits = bits[bitsOffset].inv()
    // mask off lesser bits first
    currentBits = currentBits and -(1 shl (from and 0x1F))
    while (currentBits == 0) {
      if (++bitsOffset == bits.size) {
        return size
      }
      currentBits = bits[bitsOffset].inv()
    }
    val result = (bitsOffset * 32) + currentBits.countTrailingZeroBits()
    return min(result, size)
  }

  /**
   * Sets a block of 32 bits, starting at bit i.
   *
   * @param i first bit to set
   * @param newBits the new value of the next 32 bits. Note again that the least-significant bit
   * corresponds to bit i, the next-least-significant to i+1, and so on.
   */
  fun setBulk(i: Int, newBits: Int) {
    bits[intIndex(i)] = newBits
  }

  /**
   * Sets a range of bits.
   *
   * @param start start of range, inclusive.
   * @param end end of range, exclusive
   */
  fun setRange(start: Int, end: Int) {
    var endInclusive = end
    if (endInclusive < start || start < 0 || endInclusive > size) {
      throw IllegalArgumentException()
    }
    if (endInclusive == start) {
      return
    }
    endInclusive-- // will be easier to treat this as the last actually set bit -- inclusive
    val firstInt = start / 32
    val lastInt = endInclusive / 32
    for (i in firstInt..lastInt) {
      val firstBit = if (i > firstInt) 0 else start and 0x1F
      val lastBit = if (i < lastInt) 31 else endInclusive and 0x1F
      // Ones from firstBit to lastBit, inclusive
      val mask = (2 shl lastBit) - (1 shl firstBit)
      bits[i] = bits[i] or mask
    }
  }

  /**
   * Clears all bits (sets to false).
   */
  fun clear() {
    val max = bits.size
    for (i in 0 until max) {
      bits[i] = 0
    }
  }

  /**
   * Efficient method to check if a range of bits is set, or not set.
   *
   * @param start start of range, inclusive.
   * @param end end of range, exclusive
   * @param value if true, checks that bits in range are set, otherwise checks that they are not set
   * @return true iff all bits are set or not set in range, according to value argument
   * @throws IllegalArgumentException if end is less than start or the range is not contained in the array
   */
  fun isRange(start: Int, end: Int, value: Boolean): Boolean {
    var endInclusive = end
    if (endInclusive < start || start < 0 || endInclusive > size) {
      throw IllegalArgumentException()
    }
    if (endInclusive == start) {
      return true // empty range matches
    }
    endInclusive-- // will be easier to treat this as the last actually set bit -- inclusive
    val firstInt = start / 32
    val lastInt = endInclusive / 32
    for (i in firstInt..lastInt) {
      val firstBit = if (i > firstInt) 0 else start and 0x1F
      val lastBit = if (i < lastInt) 31 else endInclusive and 0x1F
      // Ones from firstBit to lastBit, inclusive
      val mask = (2 shl lastBit) - (1 shl firstBit)

      // Return false if we're looking for 1s and the masked bits[i] isn't all 1s (that is,
      // equals the mask, or we're looking for 0s and the masked portion is not all 0s
      if ((bits[i] and mask) != (if (value) mask else 0)) {
        return false
      }
    }
    return true
  }

  fun appendBit(bit: Boolean) {
    ensureCapacity(size + 1)
    if (bit) {
      bits[size / 32] = bits[size / 32] or (1 shl (size and 0x1F))
    }
    size++
  }

  /**
   * Appends the least-significant bits, from value, in order from most-significant to
   * least-significant. For example, appending 6 bits from 0x000001E will append the bits
   * 0, 1, 1, 1, 1, 0 in that order.
   *
   * @param value `int` containing bits to append
   * @param numBits bits from value to append
   */
  fun appendBits(value: Int, numBits: Int) {
    if (numBits < 0 || numBits > 32) {
      throw IllegalArgumentException("Num bits must be between 0 and 32")
    }
    var nextSize = size
    ensureCapacity(nextSize + numBits)
    var numBitsLeft = numBits - 1
    while (numBitsLeft >= 0) {
      if ((value and (1 shl numBitsLeft)) != 0) {
        bits[nextSize / 32] = bits[nextSize / 32] or (1 shl (nextSize and 0x1F))
      }
      nextSize++
      numBitsLeft--
    }
    size = nextSize
  }

  fun appendBitArray(other: BitArray) {
    val otherSize = other.size
    ensureCapacity(size + otherSize)
    for (i in 0 until otherSize) {
      appendBit(other.get(i))
    }
  }

  fun xor(other: BitArray) {
    if (size != other.size) {
      throw IllegalArgumentException("Sizes don't match")
    }
    for (i in 0 until usedInts()) {
      // The last int could be incomplete (i.e. not have 32 bits in
      // it) but there is no problem since 0 XOR 0 == 0.
      bits[i] = bits[i] xor other.bits[i]
    }
  }

  /**
   *
   * @param bitOffset first bit to start writing
   * @param array array to write into. Bytes are written most-significant byte first. This is the opposite
   *  of the internal representation, which is exposed by [.getBitArray]
   * @param offset position in array to start writing
   * @param numBytes how many bytes to write
   */
  fun toBytes(bitOffset: Int, array: ByteArray, offset: Int, numBytes: Int) {
    var bitOff = bitOffset
    for (i in 0 until numBytes) {
      var theByte = 0
      for (j in 0 until 8) {
        if (get(bitOff)) {
          theByte = theByte or (1 shl (7 - j))
        }
        bitOff++
      }
      array[offset + i] = theByte.toByte()
    }
  }

  /**
   * @return underlying array of ints. The first element holds the first 32 bits, and the least
   *         significant bit is bit 0.
   */
  fun getBitArray(): IntArray {
    return bits
  }

  /**
   * Reverses all bits in the array.
   */
  fun reverse() {
    if (size == 0) {
      return
    }
    val newBits = IntArray(bits.size)
    // reverse all int's first
    val len = (size - 1) / 32
    val oldBitsLen = len + 1
    for (i in 0 until oldBitsLen) {
      newBits[len - i] = reverseInt(bits[i])
    }
    // now correct the int's if the bit size isn't a multiple of 32
    if (size != oldBitsLen * 32) {
      val leftOffset = oldBitsLen * 32 - size
      var currentInt = newBits[0] ushr leftOffset
      for (i in 1 until oldBitsLen) {
        val nextInt = newBits[i]
        currentInt = currentInt or (nextInt shl (32 - leftOffset))
        newBits[i - 1] = currentInt
        currentInt = nextInt ushr leftOffset
      }
      newBits[oldBitsLen - 1] = currentInt
    }
    bits = newBits
  }

  override fun equals(other: Any?): Boolean {
    if (other !is BitArray) {
      return false
    }
    if (size != other.size) {
      return false
    }
    for (i in 0 until usedInts()) {
      if (bits[i] != other.bits[i]) {
        return false
      }
    }
    return true
  }

  override fun hashCode(): Int {
    var hash = 1
    for (i in 0 until usedInts()) {
      hash = 31 * hash + bits[i]
    }
    return 31 * size + hash
  }

  override fun toString(): String {
    val result = StringBuilder(size + (size / 8) + 1)
    for (i in 0 until size) {
      if ((i and 0x07) == 0) {
        result.append(' ')
      }
      result.append(if (get(i)) 'X' else '.')
    }
    return result.toString()
  }

  fun clone(): BitArray {
    return BitArray(bits.copyOf(), size)
  }

  companion object {
    private val EMPTY_BITS = IntArray(0)
    private const val LOAD_FACTOR = 0.75f

    private fun makeArray(size: Int): IntArray {
      return IntArray((size + 31) / 32)
    }

    // Equivalent of Integer.reverse(int): reverse the order of the 32 bits.
    private fun reverseInt(value: Int): Int {
      var i = value
      i = ((i and 0x55555555) shl 1) or ((i ushr 1) and 0x55555555)
      i = ((i and 0x33333333) shl 2) or ((i ushr 2) and 0x33333333)
      i = ((i and 0x0f0f0f0f) shl 4) or ((i ushr 4) and 0x0f0f0f0f)
      i = (i shl 24) or ((i and 0xff00) shl 8) or ((i ushr 8) and 0xff00) or (i ushr 24)
      return i
    }
  }
}
