/*
 * Copyright (C) 2010 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../StringUtils.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common

import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets

/**
 * Common string-related functions.
 *
 */
object StringUtils {

  // In a pure-common port there is no platform default encoding; ISO-8859-1 is used as a
  // deterministic fallback (matching ZXing's "wild guess with platform encoding" behavior on a
  // Latin-1 default platform).
  private val PLATFORM_DEFAULT_ENCODING: KiteCharset = KiteCharsets.ISO_8859_1

  val SHIFT_JIS_CHARSET: KiteCharset? = KiteCharsets.forName("SJIS")
  val GB2312_CHARSET: KiteCharset? = KiteCharsets.forName("GB2312")
  private val EUC_JP: KiteCharset? = KiteCharsets.forName("EUC_JP")
  private val ASSUME_SHIFT_JIS: Boolean =
    (SHIFT_JIS_CHARSET != null && SHIFT_JIS_CHARSET == PLATFORM_DEFAULT_ENCODING) ||
      (EUC_JP != null && EUC_JP == PLATFORM_DEFAULT_ENCODING)

  // Retained for ABI compatibility with earlier versions
  const val SHIFT_JIS = "SJIS"
  const val GB2312 = "GB2312"

  /**
   * @return the character set of the hint [DecodeHintType.CHARACTER_SET], or null without that hint
   * @throws IllegalArgumentException if there is no character set with the name in the hint
   */
  internal fun hintedCharset(hints: Map<DecodeHintType, *>?): KiteCharset? {
    if (hints == null || !hints.containsKey(DecodeHintType.CHARACTER_SET)) {
      return null
    }
    val name = hints[DecodeHintType.CHARACTER_SET].toString()
    return if (name.equals("UTF-16", ignoreCase = true)) KiteCharsets.UTF_16 else requireCharset(name)
  }

  /** @throws IllegalArgumentException if there is no character set with this name */
  internal fun requireCharset(name: Any?): KiteCharset {
    return KiteCharsets.forName(name.toString())
      ?: throw IllegalArgumentException("Unsupported character set: $name")
  }

  /**
   * @param bytes bytes encoding a string, whose encoding should be guessed
   * @param hints decode hints if applicable
   * @return name of guessed encoding; at the moment will only guess one of:
   *  "SJIS", "UTF8", "ISO8859_1", or the platform default encoding if none
   *  of these can possibly be correct
   */
  fun guessEncoding(bytes: ByteArray, hints: Map<DecodeHintType, *>?): String {
    val c = guessCharset(bytes, hints)
    if (c == SHIFT_JIS_CHARSET) {
      return "SJIS"
    }
    if (c == KiteCharsets.UTF_8) {
      return "UTF8"
    }
    if (c == KiteCharsets.ISO_8859_1) {
      return "ISO8859_1"
    }
    return c.name
  }

  /**
   * @param bytes bytes encoding a string, whose encoding should be guessed
   * @param hints decode hints if applicable
   * @return Charset of guessed encoding; at the moment will only guess one of:
   *  [SHIFT_JIS_CHARSET], [KiteCharsets.UTF_8], [KiteCharsets.ISO_8859_1], UTF-16,
   *  or the platform default encoding if none of these can possibly be correct
   */
  fun guessCharset(bytes: ByteArray, hints: Map<DecodeHintType, *>?): KiteCharset {
    val hinted = hintedCharset(hints)
    if (hinted != null) {
      return hinted
    }

    // First try UTF-16, assuming anything with its BOM is UTF-16
    if (bytes.size > 2 &&
      ((bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) ||
        (bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()))
    ) {
      return KiteCharsets.UTF_16
    }

    // For now, merely tries to distinguish ISO-8859-1, UTF-8 and Shift_JIS,
    // which should be by far the most common encodings.
    val length = bytes.size
    var canBeISO88591 = true
    var canBeShiftJIS = SHIFT_JIS_CHARSET != null
    var canBeUTF8 = true
    var utf8BytesLeft = 0
    var utf2BytesChars = 0
    var utf3BytesChars = 0
    var utf4BytesChars = 0
    var sjisBytesLeft = 0
    var sjisKatakanaChars = 0
    var sjisCurKatakanaWordLength = 0
    var sjisCurDoubleBytesWordLength = 0
    var sjisMaxKatakanaWordLength = 0
    var sjisMaxDoubleBytesWordLength = 0
    var isoHighOther = 0

    val utf8bom = bytes.size > 3 &&
      bytes[0] == 0xEF.toByte() &&
      bytes[1] == 0xBB.toByte() &&
      bytes[2] == 0xBF.toByte()

    var i = 0
    while (i < length && (canBeISO88591 || canBeShiftJIS || canBeUTF8)) {
      val value = bytes[i].toInt() and 0xFF

      // UTF-8 stuff
      if (canBeUTF8) {
        if (utf8BytesLeft > 0) {
          // continuation bytes look like 10xxxxxx
          if ((value and 0xC0) != 0x80) {
            canBeUTF8 = false
          } else {
            utf8BytesLeft--
          }
        } else if ((value and 0x80) != 0) {
          if ((value and 0x40) == 0) {
            canBeUTF8 = false
          } else {
            utf8BytesLeft++
            if ((value and 0x20) == 0) {
              utf2BytesChars++
            } else {
              utf8BytesLeft++
              if ((value and 0x10) == 0) {
                utf3BytesChars++
              } else {
                utf8BytesLeft++
                if ((value and 0x08) == 0) {
                  utf4BytesChars++
                } else {
                  canBeUTF8 = false
                }
              }
            }
          }
        }
      }

      // ISO-8859-1 stuff
      if (canBeISO88591) {
        if (value > 0x7F && value < 0xA0) {
          canBeISO88591 = false
        } else if (value > 0x9F && (value < 0xC0 || value == 0xD7 || value == 0xF7)) {
          isoHighOther++
        }
      }

      // Shift_JIS stuff
      if (canBeShiftJIS) {
        if (sjisBytesLeft > 0) {
          if (value < 0x40 || value == 0x7F || value > 0xFC) {
            canBeShiftJIS = false
          } else {
            sjisBytesLeft--
          }
        } else if (value == 0x80 || value == 0xA0 || value > 0xEF) {
          canBeShiftJIS = false
        } else if (value > 0xA0 && value < 0xE0) {
          sjisKatakanaChars++
          sjisCurDoubleBytesWordLength = 0
          sjisCurKatakanaWordLength++
          if (sjisCurKatakanaWordLength > sjisMaxKatakanaWordLength) {
            sjisMaxKatakanaWordLength = sjisCurKatakanaWordLength
          }
        } else if (value > 0x7F) {
          sjisBytesLeft++
          //sjisDoubleBytesChars++
          sjisCurKatakanaWordLength = 0
          sjisCurDoubleBytesWordLength++
          if (sjisCurDoubleBytesWordLength > sjisMaxDoubleBytesWordLength) {
            sjisMaxDoubleBytesWordLength = sjisCurDoubleBytesWordLength
          }
        } else {
          //sjisLowChars++
          sjisCurKatakanaWordLength = 0
          sjisCurDoubleBytesWordLength = 0
        }
      }
      i++
    }

    if (canBeUTF8 && utf8BytesLeft > 0) {
      canBeUTF8 = false
    }
    if (canBeShiftJIS && sjisBytesLeft > 0) {
      canBeShiftJIS = false
    }

    // Easy -- if there is BOM or at least 1 valid not-single byte character (and no evidence it can't be UTF-8), done
    if (canBeUTF8 && (utf8bom || utf2BytesChars + utf3BytesChars + utf4BytesChars > 0)) {
      return KiteCharsets.UTF_8
    }
    // Easy -- if assuming Shift_JIS or >= 3 valid consecutive not-ascii characters (and no evidence it can't be), done
    if (canBeShiftJIS && (ASSUME_SHIFT_JIS || sjisMaxKatakanaWordLength >= 3 || sjisMaxDoubleBytesWordLength >= 3)) {
      return SHIFT_JIS_CHARSET!!
    }
    // Distinguishing Shift_JIS and ISO-8859-1 can be a little tough for short words. The crude heuristic is:
    // - If we saw
    //   - only two consecutive katakana chars in the whole text, or
    //   - at least 10% of bytes that could be "upper" not-alphanumeric Latin1,
    // - then we conclude Shift_JIS, else ISO-8859-1
    if (canBeISO88591 && canBeShiftJIS) {
      return if ((sjisMaxKatakanaWordLength == 2 && sjisKatakanaChars == 2) || isoHighOther * 10 >= length) {
        SHIFT_JIS_CHARSET!!
      } else {
        KiteCharsets.ISO_8859_1
      }
    }

    // Otherwise, try in order ISO-8859-1, Shift JIS, UTF-8 and fall back to default platform encoding
    if (canBeISO88591) {
      return KiteCharsets.ISO_8859_1
    }
    if (canBeShiftJIS) {
      return SHIFT_JIS_CHARSET!!
    }
    if (canBeUTF8) {
      return KiteCharsets.UTF_8
    }
    // Otherwise, we take a wild guess with platform encoding
    return PLATFORM_DEFAULT_ENCODING
  }
}
