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
// Ported to Kotlin for KiteQR from ZXing core/.../HighLevelEncoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.aztec.encoder

import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.common.CharacterSetECI
import io.github.yuroyami.kiteqr.common.charset.KiteCharset

/**
 * This produces nearly optimal encodings of text into the first-level of
 * encoding used by Aztec code.
 *
 * It uses a dynamic algorithm.  For each prefix of the string, it determines
 * a set of encodings that could lead to this prefix.  We repeatedly add a
 * character and generate a new set of optimal encodings until we have read
 * through the entire input.
 *
 * @author Frank Yellin
 * @author Rustam Abdullaev
 */
class HighLevelEncoder {

  private val text: ByteArray
  private val charset: KiteCharset?

  constructor(text: ByteArray) {
    this.text = text
    this.charset = null
  }

  constructor(text: ByteArray, charset: KiteCharset?) {
    this.text = text
    this.charset = charset
  }

  /**
   * @return text represented by this encoder encoded as a [BitArray]
   */
  fun encode(): BitArray {
    var initialState = State.INITIAL_STATE
    if (charset != null) {
      val eci = CharacterSetECI.getCharacterSetECI(charset)
        ?: throw IllegalArgumentException("No ECI code for character set $charset")
      initialState = initialState.appendFLGn(eci.getValue())
    }
    var states: Collection<State> = listOf(initialState)
    var index = 0
    while (index < text.size) {
      val pairCode: Int
      val nextChar = if (index + 1 < text.size) text[index + 1].toInt() else 0
      when (text[index].toInt()) {
        '\r'.code -> pairCode = if (nextChar == '\n'.code) 2 else 0
        '.'.code -> pairCode = if (nextChar == ' '.code) 3 else 0
        ','.code -> pairCode = if (nextChar == ' '.code) 4 else 0
        ':'.code -> pairCode = if (nextChar == ' '.code) 5 else 0
        else -> pairCode = 0
      }
      if (pairCode > 0) {
        // We have one of the four special PUNCT pairs.  Treat them specially.
        // Get a new set of states for the two new characters.
        states = updateStateListForPair(states, index, pairCode)
        index++
      } else {
        // Get a new set of states for the new character.
        states = updateStateListForChar(states, index)
      }
      index++
    }
    // We are left with a set of states.  Find the shortest one.
    val minState = requireNotNull(states.minWithOrNull { a, b -> a.getBitCount() - b.getBitCount() })
    // Convert it to a bit array, and return.
    return minState.toBitArray(text)
  }

  // We update a set of states for a new character by updating each state
  // for the new character, merging the results, and then removing the
  // non-optimal states.
  private fun updateStateListForChar(states: Iterable<State>, index: Int): Collection<State> {
    val result: MutableCollection<State> = ArrayList()
    for (state in states) {
      updateStateForChar(state, index, result)
    }
    return simplifyStates(result)
  }

  // Return a set of states that represent the possible ways of updating this
  // state for the next character.  The resulting set of states are added to
  // the "result" list.
  private fun updateStateForChar(state: State, index: Int, result: MutableCollection<State>) {
    val ch = (text[index].toInt() and 0xFF).toChar()
    val charInCurrentTable = CHAR_MAP[state.getMode()][ch.code] > 0
    var stateNoBinary: State? = null
    for (mode in 0..MODE_PUNCT) {
      val charInMode = CHAR_MAP[mode][ch.code]
      if (charInMode > 0) {
        if (stateNoBinary == null) {
          // Only create stateNoBinary the first time it's required.
          stateNoBinary = state.endBinaryShift(index)
        }
        // Try generating the character by latching to its mode
        if (!charInCurrentTable || mode == state.getMode() || mode == MODE_DIGIT) {
          // If the character is in the current table, we don't want to latch to
          // any other mode except possibly digit (which uses only 4 bits).  Any
          // other latch would be equally successful *after* this character, and
          // so wouldn't save any bits.
          val latchState = stateNoBinary.latchAndAppend(mode, charInMode)
          result.add(latchState)
        }
        // Try generating the character by switching to its mode.
        if (!charInCurrentTable && SHIFT_TABLE[state.getMode()][mode] >= 0) {
          // It never makes sense to temporarily shift to another mode if the
          // character exists in the current mode.  That can never save bits.
          val shiftState = stateNoBinary.shiftAndAppend(mode, charInMode)
          result.add(shiftState)
        }
      }
    }
    if (state.getBinaryShiftByteCount() > 0 || CHAR_MAP[state.getMode()][ch.code] == 0) {
      // It's never worthwhile to go into binary shift mode if you're not already
      // in binary shift mode, and the character exists in your current mode.
      // That can never save bits over just outputting the char in the current mode.
      val binaryState = state.addBinaryShiftChar(index)
      result.add(binaryState)
    }
  }

  companion object {
    val MODE_NAMES = arrayOf("UPPER", "LOWER", "DIGIT", "MIXED", "PUNCT")

    const val MODE_UPPER = 0 // 5 bits
    const val MODE_LOWER = 1 // 5 bits
    const val MODE_DIGIT = 2 // 4 bits
    const val MODE_MIXED = 3 // 5 bits
    const val MODE_PUNCT = 4 // 5 bits

    // The Latch Table shows, for each pair of Modes, the optimal method for
    // getting from one mode to another.  In the worst possible case, this can
    // be up to 14 bits.  In the best possible case, we are already there!
    // The high half-word of each entry gives the number of bits.
    // The low half-word of each entry are the actual bits necessary to change
    val LATCH_TABLE = arrayOf(
      intArrayOf(
        0,
        (5 shl 16) + 28,              // UPPER -> LOWER
        (5 shl 16) + 30,              // UPPER -> DIGIT
        (5 shl 16) + 29,              // UPPER -> MIXED
        (10 shl 16) + (29 shl 5) + 30 // UPPER -> MIXED -> PUNCT
      ),
      intArrayOf(
        (9 shl 16) + (30 shl 4) + 14, // LOWER -> DIGIT -> UPPER
        0,
        (5 shl 16) + 30,              // LOWER -> DIGIT
        (5 shl 16) + 29,              // LOWER -> MIXED
        (10 shl 16) + (29 shl 5) + 30 // LOWER -> MIXED -> PUNCT
      ),
      intArrayOf(
        (4 shl 16) + 14,              // DIGIT -> UPPER
        (9 shl 16) + (14 shl 5) + 28, // DIGIT -> UPPER -> LOWER
        0,
        (9 shl 16) + (14 shl 5) + 29, // DIGIT -> UPPER -> MIXED
        (14 shl 16) + (14 shl 10) + (29 shl 5) + 30
                                      // DIGIT -> UPPER -> MIXED -> PUNCT
      ),
      intArrayOf(
        (5 shl 16) + 29,              // MIXED -> UPPER
        (5 shl 16) + 28,              // MIXED -> LOWER
        (10 shl 16) + (29 shl 5) + 30, // MIXED -> UPPER -> DIGIT
        0,
        (5 shl 16) + 30               // MIXED -> PUNCT
      ),
      intArrayOf(
        (5 shl 16) + 31,              // PUNCT -> UPPER
        (10 shl 16) + (31 shl 5) + 28, // PUNCT -> UPPER -> LOWER
        (10 shl 16) + (31 shl 5) + 30, // PUNCT -> UPPER -> DIGIT
        (10 shl 16) + (31 shl 5) + 29, // PUNCT -> UPPER -> MIXED
        0
      )
    )

    // A reverse mapping from [mode][char] to the encoding for that character
    // in that mode.  An entry of 0 indicates no mapping exists.
    private val CHAR_MAP = Array(5) { IntArray(256) }

    // A map showing the available shift codes.  (The shifts to BINARY are not
    // shown
    val SHIFT_TABLE = Array(6) { IntArray(6) } // mode shift codes, per table

    init {
      CHAR_MAP[MODE_UPPER][' '.code] = 1
      for (c in 'A'.code..'Z'.code) {
        CHAR_MAP[MODE_UPPER][c] = c - 'A'.code + 2
      }
      CHAR_MAP[MODE_LOWER][' '.code] = 1
      for (c in 'a'.code..'z'.code) {
        CHAR_MAP[MODE_LOWER][c] = c - 'a'.code + 2
      }
      CHAR_MAP[MODE_DIGIT][' '.code] = 1
      for (c in '0'.code..'9'.code) {
        CHAR_MAP[MODE_DIGIT][c] = c - '0'.code + 2
      }
      CHAR_MAP[MODE_DIGIT][','.code] = 12
      CHAR_MAP[MODE_DIGIT]['.'.code] = 13
      val mixedTable = intArrayOf(
        0, ' '.code, 1, 2, 3, 4, 5, 6, 7, '\b'.code, '\t'.code, '\n'.code,
        11, 12, '\r'.code, 27, 28, 29, 30, 31, '@'.code, '\\'.code, '^'.code,
        '_'.code, '`'.code, '|'.code, '~'.code, 127
      )
      for (i in mixedTable.indices) {
        CHAR_MAP[MODE_MIXED][mixedTable[i]] = i
      }
      val punctTable = intArrayOf(
        0, '\r'.code, 0, 0, 0, 0, '!'.code, '\''.code, '#'.code, '$'.code, '%'.code, '&'.code, '\''.code,
        '('.code, ')'.code, '*'.code, '+'.code, ','.code, '-'.code, '.'.code, '/'.code, ':'.code, ';'.code, '<'.code, '='.code, '>'.code, '?'.code,
        '['.code, ']'.code, '{'.code, '}'.code
      )
      for (i in punctTable.indices) {
        if (punctTable[i] > 0) {
          CHAR_MAP[MODE_PUNCT][punctTable[i]] = i
        }
      }

      for (table in SHIFT_TABLE) {
        table.fill(-1)
      }
      SHIFT_TABLE[MODE_UPPER][MODE_PUNCT] = 0

      SHIFT_TABLE[MODE_LOWER][MODE_PUNCT] = 0
      SHIFT_TABLE[MODE_LOWER][MODE_UPPER] = 28

      SHIFT_TABLE[MODE_MIXED][MODE_PUNCT] = 0

      SHIFT_TABLE[MODE_DIGIT][MODE_PUNCT] = 0
      SHIFT_TABLE[MODE_DIGIT][MODE_UPPER] = 15
    }

    private fun updateStateListForPair(states: Iterable<State>, index: Int, pairCode: Int): Collection<State> {
      val result: MutableCollection<State> = ArrayList()
      for (state in states) {
        updateStateForPair(state, index, pairCode, result)
      }
      return simplifyStates(result)
    }

    private fun updateStateForPair(state: State, index: Int, pairCode: Int, result: MutableCollection<State>) {
      val stateNoBinary = state.endBinaryShift(index)
      // Possibility 1.  Latch to MODE_PUNCT, and then append this code
      result.add(stateNoBinary.latchAndAppend(MODE_PUNCT, pairCode))
      if (state.getMode() != MODE_PUNCT) {
        // Possibility 2.  Shift to MODE_PUNCT, and then append this code.
        // Every state except MODE_PUNCT (handled above) can shift
        result.add(stateNoBinary.shiftAndAppend(MODE_PUNCT, pairCode))
      }
      if (pairCode == 3 || pairCode == 4) {
        // both characters are in DIGITS.  Sometimes better to just add two digits
        val digitState = stateNoBinary
          .latchAndAppend(MODE_DIGIT, 16 - pairCode)  // period or comma in DIGIT
          .latchAndAppend(MODE_DIGIT, 1)              // space in DIGIT
        result.add(digitState)
      }
      if (state.getBinaryShiftByteCount() > 0) {
        // It only makes sense to do the characters as binary if we're already
        // in binary mode.
        val binaryState = state.addBinaryShiftChar(index).addBinaryShiftChar(index + 1)
        result.add(binaryState)
      }
    }

    private fun simplifyStates(states: Iterable<State>): Collection<State> {
      val result = ArrayDeque<State>()
      for (newState in states) {
        var add = true
        val iterator = result.iterator()
        while (iterator.hasNext()) {
          val oldState = iterator.next()
          if (oldState.isBetterThanOrEqualTo(newState)) {
            add = false
            break
          }
          if (newState.isBetterThanOrEqualTo(oldState)) {
            iterator.remove()
          }
        }
        if (add) {
          result.addFirst(newState)
        }
      }
      return result
    }

  }

}
