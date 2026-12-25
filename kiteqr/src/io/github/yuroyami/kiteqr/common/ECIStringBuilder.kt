/*
 * Copyright 2022 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../ECIStringBuilder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets

/**
 * Class that converts a sequence of ECIs and bytes into a string
 *
 */
class ECIStringBuilder {
  private var currentBytes: StringBuilder
  private var result: StringBuilder? = null
  private var currentCharset: KiteCharset = KiteCharsets.ISO_8859_1

  constructor() {
    currentBytes = StringBuilder()
  }

  constructor(initialCapacity: Int) {
    currentBytes = StringBuilder(initialCapacity)
  }

  /**
   * Appends `value` as a byte value
   *
   * @param value character whose lowest byte is to be appended
   */
  fun append(value: Char) {
    currentBytes.append((value.code and 0xff).toChar())
  }

  /**
   * Appends `value` as a byte value
   *
   * @param value byte to append
   */
  fun append(value: Byte) {
    currentBytes.append((value.toInt() and 0xff).toChar())
  }

  /**
   * Appends the characters in `value` as bytes values
   *
   * @param value string to append
   */
  fun append(value: String) {
    currentBytes.append(value)
  }

  /**
   * Append the string repesentation of `value` (short for `append(String.valueOf(value))`)
   *
   * @param value int to append as a string
   */
  fun append(value: Int) {
    append(value.toString())
  }

  /**
   * Appends ECI value to output.
   *
   * @param value ECI value to append, as an int
   * @throws FormatException on invalid ECI value
   */
  fun appendECI(value: Int) {
    encodeCurrentBytesIfAny()
    val characterSetECI = CharacterSetECI.getCharacterSetECIByValue(value)
      ?: throw FormatException.getFormatInstance()
    currentCharset = characterSetECI.getCharset()!!
  }

  private fun encodeCurrentBytesIfAny() {
    if (currentCharset == KiteCharsets.ISO_8859_1) {
      if (currentBytes.isNotEmpty()) {
        val r = result
        if (r == null) {
          result = currentBytes
          currentBytes = StringBuilder()
        } else {
          r.append(currentBytes)
          currentBytes = StringBuilder()
        }
      }
    } else if (currentBytes.isNotEmpty()) {
      val bytes = KiteCharsets.ISO_8859_1.encode(currentBytes.toString())
      currentBytes = StringBuilder()
      val r = result
      if (r == null) {
        result = StringBuilder(currentCharset.decode(bytes))
      } else {
        r.append(currentCharset.decode(bytes))
      }
    }
  }

  /**
   * Appends the characters from `value` (unlike all other append methods of this class who append bytes)
   *
   * @param value characters to append
   */
  fun appendCharacters(value: StringBuilder) {
    encodeCurrentBytesIfAny()
    val r = result ?: StringBuilder().also { result = it }
    r.append(value)
  }

  /**
   * Short for `toString().length()` (if possible, use [isEmpty] instead)
   *
   * @return length of string representation in characters
   */
  fun length(): Int {
    return toString().length
  }

  /**
   * @return true iff nothing has been appended
   */
  fun isEmpty(): Boolean {
    return currentBytes.isEmpty() && (result == null || result!!.isEmpty())
  }

  override fun toString(): String {
    encodeCurrentBytesIfAny()
    return result?.toString() ?: ""
  }
}
