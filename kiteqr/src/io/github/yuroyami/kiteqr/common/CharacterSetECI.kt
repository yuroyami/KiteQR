/*
 * Copyright 2008 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../CharacterSetECI.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets

/**
 * Encapsulates a Character Set ECI, according to "Extended Channel Interpretations" 5.3.1.1
 * of ISO 18004.
 *
 */
enum class CharacterSetECI(
  val values: IntArray,
  private val standardCharset: KiteCharset?,
  vararg val otherEncodingNames: String,
) {

  // Enum name is a Java encoding valid for java.lang and java.io
  // The first value is the one that is written. 2 always means Cp437, 0 only does in old symbols.
  Cp437(intArrayOf(2, 0), "IBM437"),
  ISO8859_1(intArrayOf(1, 3), KiteCharsets.ISO_8859_1, "ISO-8859-1"),
  ISO8859_2(4, "ISO-8859-2"),
  ISO8859_3(5, "ISO-8859-3"),
  ISO8859_4(6, "ISO-8859-4"),
  ISO8859_5(7, "ISO-8859-5"),
  ISO8859_6(8, "ISO-8859-6"),
  ISO8859_7(9, "ISO-8859-7"),
  ISO8859_8(10, "ISO-8859-8"),
  ISO8859_9(11, "ISO-8859-9"),
  ISO8859_10(12, "ISO-8859-10"),
  ISO8859_11(13, "ISO-8859-11"),
  ISO8859_13(15, "ISO-8859-13"),
  ISO8859_14(16, "ISO-8859-14"),
  ISO8859_15(17, "ISO-8859-15"),
  ISO8859_16(18, "ISO-8859-16"),
  SJIS(20, "Shift_JIS"),
  Cp1250(21, "windows-1250"),
  Cp1251(22, "windows-1251"),
  Cp1252(23, "windows-1252"),
  Cp1256(24, "windows-1256"),
  UnicodeBigUnmarked(25, KiteCharsets.UTF_16BE, "UTF-16BE", "UnicodeBig"),
  UTF8(26, KiteCharsets.UTF_8, "UTF-8"),
  ASCII(intArrayOf(27, 170), KiteCharsets.US_ASCII, "US-ASCII"),
  Big5(28),
  GB18030(29, "GB2312", "EUC_CN", "GBK"),
  EUC_KR(30, "EUC-KR"),
  ;

  constructor(value: Int) : this(intArrayOf(value), null)

  constructor(value: Int, vararg otherEncodingNames: String) :
    this(intArrayOf(value), null, *otherEncodingNames)

  constructor(value: Int, standardCharset: KiteCharset, vararg otherEncodingNames: String) :
    this(intArrayOf(value), standardCharset, *otherEncodingNames)

  constructor(values: IntArray, vararg otherEncodingNames: String) :
    this(values, null, *otherEncodingNames)

  fun getValue(): Int {
    return values[0]
  }

  fun getCharset(): KiteCharset? {
    if (standardCharset != null) {
      return standardCharset
    }
    return KiteCharsets.forName(name)
  }

  private fun isCharsetSupported(): Boolean {
    return standardCharset != null || KiteCharsets.forName(name) != null
  }

  companion object {
    private val VALUE_TO_ECI = HashMap<Int, CharacterSetECI>()
    private val NAME_TO_ECI = HashMap<String, CharacterSetECI>()

    init {
      for (eci in entries) {
        for (value in eci.values) {
          VALUE_TO_ECI[value] = eci
        }
        NAME_TO_ECI[eci.name] = eci
        for (name in eci.otherEncodingNames) {
          NAME_TO_ECI[name] = eci
        }
      }
    }

    /**
     * @param charset character set object
     * @return CharacterSetECI representing ECI for character encoding, or null if it is legal
     *   but unsupported
     */
    fun getCharacterSetECI(charset: KiteCharset): CharacterSetECI? {
      val eci = NAME_TO_ECI[charset.name]
      return if (eci == null || eci.isCharsetSupported()) eci else null
    }

    /**
     * @param value character set ECI value
     * @return `CharacterSetECI` representing ECI of given value, or null if it is legal but
     *   unsupported
     * @throws FormatException if ECI value is invalid
     */
    fun getCharacterSetECIByValue(value: Int): CharacterSetECI? {
      if (value < 0 || value >= 900) {
        throw FormatException.getFormatInstance()
      }
      val eci = VALUE_TO_ECI[value]
      return if (eci == null || eci.isCharsetSupported()) eci else null
    }

    /**
     * @param name character set ECI encoding name
     * @return CharacterSetECI representing ECI for character encoding, or null if it is legal
     *   but unsupported
     */
    fun getCharacterSetECIByName(name: String): CharacterSetECI? {
      val eci = NAME_TO_ECI[name]
      return if (eci == null || eci.isCharsetSupported()) eci else null
    }
  }
}
