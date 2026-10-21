/*
 * Copyright 2013 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../State.java (Apache-2.0).

package io.github.yuroyami.kiteqr.aztec.encoder

import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets

/**
 * State represents all information about a sequence necessary to generate the current output.
 * Note that a state is immutable.
 */
internal class State private constructor(
  // The list of tokens that we output.  If we are in Binary Shift mode, this
  // token list does *not* yet included the token for those bytes
  private val token: Token,
  // The current mode of the encoding (or the mode to which we'll return if
  // we're in Binary Shift mode.
  private val mode: Int,
  // If non-zero, the number of most recent bytes that should be output
  // in Binary Shift mode.
  private val binaryShiftByteCount: Int,
  // The total number of bits generated (including Binary Shift).
  private val bitCount: Int
) {

  private val binaryShiftCost: Int = calculateBinaryShiftCost(binaryShiftByteCount)

  fun getMode(): Int {
    return mode
  }

  fun getToken(): Token {
    return token
  }

  fun getBinaryShiftByteCount(): Int {
    return binaryShiftByteCount
  }

  fun getBitCount(): Int {
    return bitCount
  }

  fun appendFLGn(eci: Int): State {
    val result = shiftAndAppend(HighLevelEncoder.MODE_PUNCT, 0) // 0: FLG(n)
    var token = result.token
    var bitsAdded = 3
    if (eci < 0) {
      token = token.add(0, 3) // 0: FNC1
    } else if (eci > 999999) {
      throw IllegalArgumentException("ECI code must be between 0 and 999999")
    } else {
      val eciDigits = KiteCharsets.ISO_8859_1.encode(eci.toString())
      token = token.add(eciDigits.size, 3) // 1-6: number of ECI digits
      for (eciDigit in eciDigits) {
        token = token.add(eciDigit - '0'.code.toByte() + 2, 4)
      }
      bitsAdded += eciDigits.size * 4
    }
    return State(token, mode, 0, bitCount + bitsAdded)
  }

  // Create a new state representing this state with a latch to a (not
  // necessary different) mode, and then a code.
  fun latchAndAppend(mode: Int, value: Int): State {
    var bitCount = this.bitCount
    var token = this.token
    if (mode != this.mode) {
      val latch = HighLevelEncoder.LATCH_TABLE[this.mode][mode]
      token = token.add(latch and 0xFFFF, latch shr 16)
      bitCount += latch shr 16
    }
    val latchModeBitCount = if (mode == HighLevelEncoder.MODE_DIGIT) 4 else 5
    token = token.add(value, latchModeBitCount)
    return State(token, mode, 0, bitCount + latchModeBitCount)
  }

  // Create a new state representing this state, with a temporary shift
  // to a different mode to output a single value.
  fun shiftAndAppend(mode: Int, value: Int): State {
    var token = this.token
    val thisModeBitCount = if (this.mode == HighLevelEncoder.MODE_DIGIT) 4 else 5
    // Shifts exist only to UPPER and PUNCT, both with tokens size 5.
    token = token.add(HighLevelEncoder.SHIFT_TABLE[this.mode][mode], thisModeBitCount)
    token = token.add(value, 5)
    return State(token, this.mode, 0, this.bitCount + thisModeBitCount + 5)
  }

  // Create a new state representing this state, but an additional character
  // output in Binary Shift mode.
  fun addBinaryShiftChar(index: Int): State {
    var token = this.token
    var mode = this.mode
    var bitCount = this.bitCount
    if (this.mode == HighLevelEncoder.MODE_PUNCT || this.mode == HighLevelEncoder.MODE_DIGIT) {
      val latch = HighLevelEncoder.LATCH_TABLE[mode][HighLevelEncoder.MODE_UPPER]
      token = token.add(latch and 0xFFFF, latch shr 16)
      bitCount += latch shr 16
      mode = HighLevelEncoder.MODE_UPPER
    }
    val deltaBitCount =
      if (binaryShiftByteCount == 0 || binaryShiftByteCount == 31) 18
      else if (binaryShiftByteCount == 62) 9 else 8
    var result = State(token, mode, binaryShiftByteCount + 1, bitCount + deltaBitCount)
    if (result.binaryShiftByteCount == 2047 + 31) {
      // The string is as long as it's allowed to be.  We should end it.
      result = result.endBinaryShift(index + 1)
    }
    return result
  }

  // Create the state identical to this one, but we are no longer in
  // Binary Shift mode.
  fun endBinaryShift(index: Int): State {
    if (binaryShiftByteCount == 0) {
      return this
    }
    var token = this.token
    token = token.addBinaryShift(index - binaryShiftByteCount, binaryShiftByteCount)
    return State(token, mode, 0, this.bitCount)
  }

  // Returns true if "this" state is better (or equal) to be in than "that"
  // state under all possible circumstances.
  fun isBetterThanOrEqualTo(other: State): Boolean {
    var newModeBitCount = this.bitCount + (HighLevelEncoder.LATCH_TABLE[this.mode][other.mode] shr 16)
    if (this.binaryShiftByteCount < other.binaryShiftByteCount) {
      // add additional B/S encoding cost of other, if any
      newModeBitCount += other.binaryShiftCost - this.binaryShiftCost
    } else if (this.binaryShiftByteCount > other.binaryShiftByteCount && other.binaryShiftByteCount > 0) {
      // maximum possible additional cost (we end up exceeding the 31 byte boundary and other state can stay beneath it)
      newModeBitCount += 10
    }
    return newModeBitCount <= other.bitCount
  }

  fun toBitArray(text: ByteArray): BitArray {
    val symbols = ArrayList<Token>()
    var token: Token? = endBinaryShift(text.size).token
    while (token != null) {
      symbols.add(token)
      token = token.getPrevious()
    }
    val bitArray = BitArray()
    // Add each token to the result in forward order
    for (i in symbols.size - 1 downTo 0) {
      symbols[i].appendTo(bitArray, text)
    }
    return bitArray
  }

  override fun toString(): String {
    return "${HighLevelEncoder.MODE_NAMES[mode]} bits=$bitCount bytes=$binaryShiftByteCount"
  }

  companion object {
    val INITIAL_STATE: State = State(Token.EMPTY, HighLevelEncoder.MODE_UPPER, 0, 0)

    private fun calculateBinaryShiftCost(binaryShiftByteCount: Int): Int {
      if (binaryShiftByteCount > 62) {
        return 21 // B/S with extended length
      }
      if (binaryShiftByteCount > 31) {
        return 20 // two B/S
      }
      if (binaryShiftByteCount > 0) {
        return 10 // one B/S
      }
      return 0
    }
  }

}
