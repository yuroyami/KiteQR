/*
 * Copyright 2021 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../MinimalECIInput.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common

import io.github.yuroyami.kiteqr.common.charset.KiteCharset

/**
 * Class that converts a character string into a sequence of ECIs and bytes
 *
 * The implementation uses the Dijkstra algorithm to produce minimal encodings
 *
 */
open class MinimalECIInput : ECIInput {

  private val bytes: IntArray
  private val fnc1: Int

  /**
   * Constructs a minimal input
   *
   * @param stringToEncode the character string to encode
   * @param priorityCharset The preferred [KiteCharset]. When the value of the argument is null, the algorithm
   *   chooses charsets that leads to a minimal representation. Otherwise the algorithm will use the priority
   *   charset to encode any character in the input that can be encoded by it if the charset is among the
   *   supported charsets.
   * @param fnc1 denotes the character in the input that represents the FNC1 character or -1 if this is not GS1
   *   input.
   */
  constructor(stringToEncode: String, priorityCharset: KiteCharset?, fnc1: Int) {
    this.fnc1 = fnc1
    val encoderSet = ECIEncoderSet(stringToEncode, priorityCharset, fnc1)
    bytes = if (encoderSet.length() == 1) {
      //optimization for the case when all can be encoded without ECI in ISO-8859-1
      val arr = IntArray(stringToEncode.length)
      for (i in arr.indices) {
        val c = stringToEncode[i]
        arr[i] = if (c.code == fnc1) 1000 else c.code
      }
      arr
    } else {
      encodeMinimally(stringToEncode, encoderSet, fnc1)
    }
  }

  fun getFNC1Character(): Int {
    return fnc1
  }

  /**
   * Returns the length of this input.  The length is the number
   * of `byte`s, FNC1 characters or ECIs in the sequence.
   *
   * @return  the number of `char`s in this sequence
   */
  override fun length(): Int {
    return bytes.size
  }

  override fun haveNCharacters(index: Int, n: Int): Boolean {
    if (index + n - 1 >= bytes.size) {
      return false
    }
    for (i in 0 until n) {
      if (isECI(index + i)) {
        return false
      }
    }
    return true
  }

  /**
   * Returns the `byte` value at the specified index.  An index ranges from zero
   * to `length() - 1`.  The first `byte` value of the sequence is at
   * index zero, the next at index one, and so on, as for array
   * indexing.
   *
   * @param   index the index of the `byte` value to be returned
   *
   * @return  the specified `byte` value as character or the FNC1 character
   *
   * @throws  IndexOutOfBoundsException
   *          if the `index` argument is negative or not less than
   *          `length()`
   * @throws  IllegalArgumentException
   *          if the value at the `index` argument is an ECI (@see #isECI)
   */
  override fun charAt(index: Int): Char {
    if (index < 0 || index >= length()) {
      throw IndexOutOfBoundsException(index.toString())
    }
    if (isECI(index)) {
      throw IllegalArgumentException("value at $index is not a character but an ECI")
    }
    return if (isFNC1(index)) fnc1.toChar() else bytes[index].toChar()
  }

  /**
   * Returns a `CharSequence` that is a subsequence of this sequence.
   * The subsequence starts with the `char` value at the specified index and
   * ends with the `char` value at index `end - 1`.  The length
   * (in `char`s) of the
   * returned sequence is `end - start`, so if `start == end`
   * then an empty sequence is returned.
   *
   * @param   start   the start index, inclusive
   * @param   end     the end index, exclusive
   *
   * @return  the specified subsequence
   *
   * @throws  IndexOutOfBoundsException
   *          if `start` or `end` are negative,
   *          if `end` is greater than `length()`,
   *          or if `start` is greater than `end`
   * @throws  IllegalArgumentException
   *          if a value in the range `start`-`end` is an ECI (@see #isECI)
   */
  override fun subSequence(start: Int, end: Int): CharSequence {
    if (start < 0 || start > end || end > length()) {
      throw IndexOutOfBoundsException(start.toString())
    }
    val result = StringBuilder()
    for (i in start until end) {
      if (isECI(i)) {
        throw IllegalArgumentException("value at $i is not a character but an ECI")
      }
      result.append(charAt(i))
    }
    return result
  }

  /**
   * Determines if a value is an ECI
   *
   * @param   index the index of the value
   *
   * @return  true if the value at position `index` is an ECI
   *
   * @throws  IndexOutOfBoundsException
   *          if the `index` argument is negative or not less than
   *          `length()`
   */
  override fun isECI(index: Int): Boolean {
    if (index < 0 || index >= length()) {
      throw IndexOutOfBoundsException(index.toString())
    }
    return bytes[index] > 255 && bytes[index] <= 999
  }

  /**
   * Determines if a value is the FNC1 character
   *
   * @param   index the index of the value
   *
   * @return  true if the value at position `index` is the FNC1 character
   *
   * @throws  IndexOutOfBoundsException
   *          if the `index` argument is negative or not less than
   *          `length()`
   */
  fun isFNC1(index: Int): Boolean {
    if (index < 0 || index >= length()) {
      throw IndexOutOfBoundsException(index.toString())
    }
    return bytes[index] == 1000
  }

  /**
   * Returns the `int` ECI value at the specified index.  An index ranges from zero
   * to `length() - 1`.  The first `byte` value of the sequence is at
   * index zero, the next at index one, and so on, as for array
   * indexing.
   *
   * @param   index the index of the `int` value to be returned
   *
   * @return  the specified `int` ECI value.
   *          The ECI specified the encoding of all bytes with a higher index until the
   *          next ECI or until the end of the input if no other ECI follows.
   *
   * @throws  IndexOutOfBoundsException
   *          if the `index` argument is negative or not less than
   *          `length()`
   * @throws  IllegalArgumentException
   *          if the value at the `index` argument is not an ECI (@see #isECI)
   */
  override fun getECIValue(index: Int): Int {
    if (index < 0 || index >= length()) {
      throw IndexOutOfBoundsException(index.toString())
    }
    if (!isECI(index)) {
      throw IllegalArgumentException("value at $index is not an ECI but a character")
    }
    return bytes[index] - 256
  }

  override fun toString(): String {
    val result = StringBuilder()
    for (i in 0 until length()) {
      if (i > 0) {
        result.append(", ")
      }
      if (isECI(i)) {
        result.append("ECI(")
        result.append(getECIValue(i))
        result.append(')')
      } else if (charAt(i).code < 128) {
        result.append('\'')
        result.append(charAt(i))
        result.append('\'')
      } else {
        result.append(charAt(i).code)
      }
    }
    return result.toString()
  }

  companion object {
    private const val COST_PER_ECI = 3 // approximated (latch + 2 codewords)

    fun addEdge(edges: Array<Array<InputEdge?>>, to: Int, edge: InputEdge) {
      if (edges[to][edge.encoderIndex] == null ||
        edges[to][edge.encoderIndex]!!.cachedTotalSize > edge.cachedTotalSize
      ) {
        edges[to][edge.encoderIndex] = edge
      }
    }

    fun addEdges(
      stringToEncode: String,
      encoderSet: ECIEncoderSet,
      edges: Array<Array<InputEdge?>>,
      from: Int,
      previous: InputEdge?,
      fnc1: Int,
    ) {
      // A surrogate pair is one character: its halves cannot be encoded on their own
      val ch = stringToEncode.substring(from, from + ECIEncoderSet.characterLengthAt(stringToEncode, from))
      val isFNC1 = ch[0].code == fnc1

      var start = 0
      var end = encoderSet.length()
      if (encoderSet.getPriorityEncoderIndex() >= 0 && (isFNC1 || encoderSet.canEncode(
          ch,
          encoderSet.getPriorityEncoderIndex(),
        ))
      ) {
        start = encoderSet.getPriorityEncoderIndex()
        end = start + 1
      }

      for (i in start until end) {
        if (isFNC1 || encoderSet.canEncode(ch, i)) {
          addEdge(edges, from + ch.length, InputEdge(ch, encoderSet, i, previous, fnc1))
        }
      }
    }

    fun encodeMinimally(stringToEncode: String, encoderSet: ECIEncoderSet, fnc1: Int): IntArray {
      val inputLength = stringToEncode.length

      // Array that represents vertices. There is a vertex for every character and encoding.
      val edges = Array(inputLength + 1) { arrayOfNulls<InputEdge>(encoderSet.length()) }
      addEdges(stringToEncode, encoderSet, edges, 0, null, fnc1)

      for (i in 1..inputLength) {
        for (j in 0 until encoderSet.length()) {
          if (edges[i][j] != null && i < inputLength) {
            addEdges(stringToEncode, encoderSet, edges, i, edges[i][j], fnc1)
          }
        }
        //optimize memory by removing edges that have been passed.
        for (j in 0 until encoderSet.length()) {
          edges[i - 1][j] = null
        }
      }
      var minimalJ = -1
      var minimalSize = Int.MAX_VALUE
      for (j in 0 until encoderSet.length()) {
        if (edges[inputLength][j] != null) {
          val edge = edges[inputLength][j]!!
          if (edge.cachedTotalSize < minimalSize) {
            minimalSize = edge.cachedTotalSize
            minimalJ = j
          }
        }
      }
      if (minimalJ < 0) {
        throw IllegalStateException("Failed to encode \"$stringToEncode\"")
      }
      val intsAL = ArrayList<Int>()
      var current = edges[inputLength][minimalJ]
      while (current != null) {
        if (current.isFNC1()) {
          intsAL.add(0, 1000)
        } else {
          val bytes = encoderSet.encode(current.c, current.encoderIndex)
          for (i in bytes.indices.reversed()) {
            intsAL.add(0, (bytes[i].toInt() and 0xFF))
          }
        }
        val previousEncoderIndex = if (current.previous == null) 0 else current.previous!!.encoderIndex
        if (previousEncoderIndex != current.encoderIndex) {
          intsAL.add(0, 256 + encoderSet.getECIValue(current.encoderIndex))
        }
        current = current.previous
      }
      val ints = IntArray(intsAL.size)
      for (i in ints.indices) {
        ints[i] = intsAL[i]
      }
      return ints
    }

    class InputEdge(
      val c: String, //one character, which is two chars for a surrogate pair
      encoderSet: ECIEncoderSet,
      val encoderIndex: Int, //the encoding of this edge
      val previous: InputEdge?,
      fnc1: Int,
    ) {
      private val fnc1: Boolean = c[0].code == fnc1
      val cachedTotalSize: Int

      init {
        var size = if (this.fnc1) 1 else encoderSet.encode(c, encoderIndex).size
        val previousEncoderIndex = previous?.encoderIndex ?: 0
        if (previousEncoderIndex != encoderIndex) {
          size += COST_PER_ECI
        }
        if (previous != null) {
          size += previous.cachedTotalSize
        }
        this.cachedTotalSize = size
      }

      fun isFNC1(): Boolean {
        return fnc1
      }
    }
  }
}
