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
// Ported to Kotlin for KiteQR from ZXing core/.../ECIEncoderSet.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common

import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets

/**
 * Set of CharsetEncoders for a given input string
 *
 * Invariants:
 * - The list contains only encoders from CharacterSetECI (list is shorter then the list of encoders available on
 *   the platform for which ECI values are defined).
 * - The list contains encoders at least one encoder for every character in the input.
 * - The first encoder in the list is always the ISO-8859-1 encoder even of no character in the input can be encoded
 *       by it.
 * - If the input contains a character that is not in ISO-8859-1 then the last two entries in the list will be the
 *   UTF-8 encoder and the UTF-16BE encoder.
 *
 */
class ECIEncoderSet(stringToEncode: String, priorityCharset: KiteCharset?, fnc1: Int) {

  private val encoders: Array<KiteCharset?>
  private val priorityEncoderIndex: Int

  init {
    val neededEncoders = ArrayList<KiteCharset>()

    //we always need the ISO-8859-1 encoder. It is the default encoding
    neededEncoders.add(KiteCharsets.ISO_8859_1)
    var needUnicodeEncoder = priorityCharset != null && priorityCharset.name.startsWith("UTF")

    //Walk over the input string and see if all characters can be encoded with the list of encoders
    var i = 0
    while (i < stringToEncode.length) {
      var canEncode = false
      // A surrogate pair is one character: its halves cannot be encoded on their own
      val length = characterLengthAt(stringToEncode, i)
      val c = stringToEncode.substring(i, i + length)
      for (encoder in neededEncoders) {
        if (c[0].code == fnc1 || canEncode(encoder, c)) {
          canEncode = true
          break
        }
      }

      if (!canEncode) {
        //for the character at position i we don't yet have an encoder in the list
        for (encoder in ENCODERS) {
          if (canEncode(encoder, c)) {
            //Good, we found an encoder that can encode the character. We add him to the list and continue scanning
            //the input
            neededEncoders.add(encoder)
            canEncode = true
            break
          }
        }
      }

      if (!canEncode) {
        //The character is not encodeable by any of the single byte encoders so we remember that we will need a
        //Unicode encoder.
        needUnicodeEncoder = true
      }
      i += length
    }

    if (neededEncoders.size == 1 && !needUnicodeEncoder) {
      //the entire input can be encoded by the ISO-8859-1 encoder
      encoders = arrayOf(neededEncoders[0])
    } else {
      // we need more than one single byte encoder or we need a Unicode encoder.
      // In this case we append a UTF-8 and UTF-16 encoder to the list
      encoders = arrayOfNulls(neededEncoders.size + 2)
      var index = 0
      for (encoder in neededEncoders) {
        encoders[index++] = encoder
      }

      encoders[index] = KiteCharsets.UTF_8
      encoders[index + 1] = KiteCharsets.UTF_16BE
    }

    //Compute priorityEncoderIndex by looking up priorityCharset in encoders
    var priorityEncoderIndexValue = -1
    if (priorityCharset != null) {
      for (j in encoders.indices) {
        if (encoders[j] != null && priorityCharset.name == encoders[j]!!.name) {
          priorityEncoderIndexValue = j
          break
        }
      }
    }
    priorityEncoderIndex = priorityEncoderIndexValue
  }

  fun length(): Int {
    return encoders.size
  }

  fun getCharsetName(index: Int): String {
    return encoders[index]!!.name
  }

  fun getCharset(index: Int): KiteCharset {
    return encoders[index]!!
  }

  fun getECIValue(encoderIndex: Int): Int {
    return CharacterSetECI.getCharacterSetECI(encoders[encoderIndex]!!)!!.getValue()
  }

  /*
   *  returns -1 if no priority charset was defined
   */
  fun getPriorityEncoderIndex(): Int {
    return priorityEncoderIndex
  }

  fun canEncode(c: Char, encoderIndex: Int): Boolean {
    return canEncode(encoders[encoderIndex]!!, c.toString())
  }

  fun canEncode(s: String, encoderIndex: Int): Boolean {
    return canEncode(encoders[encoderIndex]!!, s)
  }

  /**
   * Whether [s] can be encoded and the bytes also stand for [s]. UTF-8 and UTF-16 count for everything, because
   * they have to take what no other charset can: half a surrogate pair becomes "?" or U+FFFD. Shift_JIS maps two characters one way only:
   * the yen sign U+00A5 becomes 0x5C, which reads as a backslash, and the overline U+203E 0x7E, a tilde.
   */
  private fun canEncode(encoder: KiteCharset, s: String): Boolean {
    return encoder == KiteCharsets.UTF_8 || encoder == KiteCharsets.UTF_16BE || encoder.canEncode(s) &&
        (encoder != StringUtils.SHIFT_JIS_CHARSET || encoder.decode(encoder.encode(s)) == s)
  }

  fun encode(c: Char, encoderIndex: Int): ByteArray {
    val encoder = encoders[encoderIndex]!!
    return encoder.encode(c.toString())
  }

  fun encode(s: String, encoderIndex: Int): ByteArray {
    val encoder = encoders[encoderIndex]!!
    return encoder.encode(s)
  }

  companion object {
    /** @return 2 if a surrogate pair starts at [index], otherwise 1 */
    internal fun characterLengthAt(s: String, index: Int): Int {
      return if (s[index].isHighSurrogate() && index + 1 < s.length && s[index + 1].isLowSurrogate()) 2 else 1
    }

    // List of encoders that potentially encode characters not in ISO-8859-1 in one byte. ISO-8859-10 and -14 are left
    // out, because the JVM does not have them, so ZXing could not read the symbol there.
    private val ENCODERS: List<KiteCharset> = run {
      val names = arrayOf(
        "IBM437",
        "ISO-8859-2",
        "ISO-8859-3",
        "ISO-8859-4",
        "ISO-8859-5",
        "ISO-8859-6",
        "ISO-8859-7",
        "ISO-8859-8",
        "ISO-8859-9",
        "ISO-8859-11",
        "ISO-8859-13",
        "ISO-8859-15",
        "ISO-8859-16",
        "windows-1250",
        "windows-1251",
        "windows-1252",
        "windows-1256",
        "Shift_JIS",
      )
      val list = ArrayList<KiteCharset>()
      for (name in names) {
        if (CharacterSetECI.getCharacterSetECIByName(name) != null) {
          val cs = KiteCharsets.forName(name)
          if (cs != null) {
            list.add(cs)
          }
        }
      }
      list
    }
  }
}
