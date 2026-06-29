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
// Ported to Kotlin for KiteQR from ZXing core/.../BitSource.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common

import kotlin.math.min

/**
 * This provides an easy abstraction to read bits at a time from a sequence of bytes, where the
 * number of bits read is not often a multiple of 8.
 *
 * This class is thread-safe but not reentrant -- unless the caller modifies the bytes array
 * it passed in, in which case all bets are off.
 *
 * @author Sean Owen
 *
 * @param bytes bytes from which this will read bits. Bits will be read from the first byte first.
 * Bits are read within a byte from most-significant to least-significant bit.
 */
class BitSource(private val bytes: ByteArray) {

  private var byteOffset = 0
  private var bitOffset = 0

  /**
   * @return index of next bit in current byte which would be read by the next call to [readBits].
   */
  fun getBitOffset(): Int {
    return bitOffset
  }

  /**
   * @return index of next byte in input byte array which would be read by the next call to [readBits].
   */
  fun getByteOffset(): Int {
    return byteOffset
  }

  /**
   * @param numBits number of bits to read
   * @return int representing the bits read. The bits will appear as the least-significant
   *         bits of the int
   * @throws IllegalArgumentException if numBits isn't in [1,32] or more than is available
   */
  fun readBits(numBits: Int): Int {
    var bitsToRead = numBits
    if (bitsToRead < 1 || bitsToRead > 32 || bitsToRead > available()) {
      throw IllegalArgumentException(bitsToRead.toString())
    }

    var result = 0

    // First, read remainder from current byte
    if (bitOffset > 0) {
      val bitsLeft = 8 - bitOffset
      val toRead = min(bitsToRead, bitsLeft)
      val bitsToNotRead = bitsLeft - toRead
      val mask = (0xFF shr (8 - toRead)) shl bitsToNotRead
      result = (bytes[byteOffset].toInt() and mask) shr bitsToNotRead
      bitsToRead -= toRead
      bitOffset += toRead
      if (bitOffset == 8) {
        bitOffset = 0
        byteOffset++
      }
    }

    // Next read whole bytes
    if (bitsToRead > 0) {
      while (bitsToRead >= 8) {
        result = (result shl 8) or (bytes[byteOffset].toInt() and 0xFF)
        byteOffset++
        bitsToRead -= 8
      }

      // Finally read a partial byte
      if (bitsToRead > 0) {
        val bitsToNotRead = 8 - bitsToRead
        val mask = (0xFF shr bitsToNotRead) shl bitsToNotRead
        result = (result shl bitsToRead) or ((bytes[byteOffset].toInt() and mask) shr bitsToNotRead)
        bitOffset += bitsToRead
      }
    }

    return result
  }

  /**
   * @return number of bits that can be read successfully
   */
  fun available(): Int {
    return 8 * (bytes.size - byteOffset) - bitOffset
  }
}
