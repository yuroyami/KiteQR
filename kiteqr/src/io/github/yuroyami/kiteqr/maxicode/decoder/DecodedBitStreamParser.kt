/*
 * Copyright 2011 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../maxicode/decoder/DecodedBitStreamParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.maxicode.decoder

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.common.CharacterSetECI
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import kotlin.math.abs

/**
 * MaxiCodes can encode text or structured information as bits in one of several modes,
 * with multiple character sets in one code. This class decodes the bits back into text.
 *
 */
internal object DecodedBitStreamParser {

  private const val SHIFTA = '\uFFF0'
  private const val SHIFTB = '\uFFF1'
  private const val SHIFTC = '\uFFF2'
  private const val SHIFTD = '\uFFF3'
  private const val SHIFTE = '\uFFF4'
  private const val TWOSHIFTA = '\uFFF5'
  private const val THREESHIFTA = '\uFFF6'
  private const val LATCHA = '\uFFF7'
  private const val LATCHB = '\uFFF8'
  private const val LOCK = '\uFFF9'
  private const val ECI = '\uFFFA'
  private const val NS = '\uFFFB'
  private const val PAD = '\uFFFC'
  private const val FS = '\u001C'
  private const val GS = '\u001D'
  private const val RS = '\u001E'

  private val COUNTRY_BYTES = byteArrayOf(53, 54, 43, 44, 45, 46, 47, 48, 37, 38)
  private val SERVICE_CLASS_BYTES = byteArrayOf(55, 56, 57, 58, 59, 60, 49, 50, 51, 52)
  private val POSTCODE_2_LENGTH_BYTES = byteArrayOf(39, 40, 41, 42, 31, 32)
  private val POSTCODE_2_BYTES = byteArrayOf(
    33, 34, 35, 36, 25, 26, 27, 28, 29, 30, 19,
    20, 21, 22, 23, 24, 13, 14, 15, 16, 17, 18, 7, 8, 9, 10, 11, 12, 1, 2
  )
  private val POSTCODE_3_BYTES = arrayOf(
    byteArrayOf(39, 40, 41, 42, 31, 32),
    byteArrayOf(33, 34, 35, 36, 25, 26),
    byteArrayOf(27, 28, 29, 30, 19, 20),
    byteArrayOf(21, 22, 23, 24, 13, 14),
    byteArrayOf(15, 16, 17, 18, 7, 8),
    byteArrayOf(9, 10, 11, 12, 1, 2)
  )

  // SETS transcribed from the Java source as explicit code points; each set is exactly 64 chars.
  private val SETS = arrayOf(
    "\u000D\u0041\u0042\u0043\u0044\u0045\u0046\u0047\u0048\u0049\u004A\u004B\u004C\u004D\u004E\u004F\u0050\u0051\u0052\u0053\u0054\u0055\u0056\u0057\u0058\u0059\u005A\uFFFA\u001C\u001D\u001E\uFFFB\u0020\uFFFC\u0022\u0023\u0024\u0025\u0026\u0027\u0028\u0029\u002A\u002B\u002C\u002D\u002E\u002F\u0030\u0031\u0032\u0033\u0034\u0035\u0036\u0037\u0038\u0039\u003A\uFFF1\uFFF2\uFFF3\uFFF4\uFFF8",
    "\u0060\u0061\u0062\u0063\u0064\u0065\u0066\u0067\u0068\u0069\u006A\u006B\u006C\u006D\u006E\u006F\u0070\u0071\u0072\u0073\u0074\u0075\u0076\u0077\u0078\u0079\u007A\uFFFA\u001C\u001D\u001E\uFFFB\u007B\uFFFC\u007D\u007E\u007F\u003B\u003C\u003D\u003E\u003F\u005B\u005C\u005D\u005E\u005F\u0020\u002C\u002E\u002F\u003A\u0040\u0021\u007C\uFFFC\uFFF5\uFFF6\uFFFC\uFFF0\uFFF2\uFFF3\uFFF4\uFFF7",
    "\u00C0\u00C1\u00C2\u00C3\u00C4\u00C5\u00C6\u00C7\u00C8\u00C9\u00CA\u00CB\u00CC\u00CD\u00CE\u00CF\u00D0\u00D1\u00D2\u00D3\u00D4\u00D5\u00D6\u00D7\u00D8\u00D9\u00DA\uFFFA\u001C\u001D\u001E\uFFFB\u00DB\u00DC\u00DD\u00DE\u00DF\u00AA\u00AC\u00B1\u00B2\u00B3\u00B5\u00B9\u00BA\u00BC\u00BD\u00BE\u0080\u0081\u0082\u0083\u0084\u0085\u0086\u0087\u0088\u0089\uFFF7\u0020\uFFF9\uFFF3\uFFF4\uFFF8",
    "\u00E0\u00E1\u00E2\u00E3\u00E4\u00E5\u00E6\u00E7\u00E8\u00E9\u00EA\u00EB\u00EC\u00ED\u00EE\u00EF\u00F0\u00F1\u00F2\u00F3\u00F4\u00F5\u00F6\u00F7\u00F8\u00F9\u00FA\uFFFA\u001C\u001D\u001E\uFFFB\u00FB\u00FC\u00FD\u00FE\u00FF\u00A1\u00A8\u00AB\u00AF\u00B0\u00B4\u00B7\u00B8\u00BB\u00BF\u008A\u008B\u008C\u008D\u008E\u008F\u0090\u0091\u0092\u0093\u0094\uFFF7\u0020\uFFF2\uFFF9\uFFF4\uFFF8",
    "\u0000\u0001\u0002\u0003\u0004\u0005\u0006\u0007\u0008\u0009\u000A\u000B\u000C\u000D\u000E\u000F\u0010\u0011\u0012\u0013\u0014\u0015\u0016\u0017\u0018\u0019\u001A\uFFFA\uFFFC\uFFFC\u001B\uFFFB\u001C\u001D\u001E\u001F\u009F\u00A0\u00A2\u00A3\u00A4\u00A5\u00A6\u00A7\u00A9\u00AD\u00AE\u00B6\u0095\u0096\u0097\u0098\u0099\u009A\u009B\u009C\u009D\u009E\uFFF7\u0020\uFFF2\uFFF3\uFFF9\uFFF8"
  )

  fun decode(bytes: ByteArray, mode: Int): DecoderResult {
    val result = StringBuilder(144)
    when (mode) {
      2, 3 -> {
        val postcode: String
        if (mode == 2) {
          val pc = getPostCode2(bytes)
          val ps2Length = getPostCode2Length(bytes)
          if (ps2Length > 10) {
            throw FormatException.getFormatInstance()
          }
          postcode = formatZeroPadded(pc, ps2Length)
        } else {
          postcode = getPostCode3(bytes)
        }
        val country = formatZeroPadded(getCountry(bytes), 3)
        val service = formatZeroPadded(getServiceClass(bytes), 3)
        result.append(getMessage(bytes, 10, 84))
        if (result.toString().startsWith("[)>" + RS + "01" + GS)) {
          if (result.length < 9) {
            throw FormatException.getFormatInstance()
          }
          result.insert(9, postcode + GS + country + GS + service + GS)
        } else {
          result.insert(0, postcode + GS + country + GS + service + GS)
        }
      }
      4 -> {
        result.append(getMessage(bytes, 1, 93))
      }
      5 -> {
        result.append(getMessage(bytes, 1, 77))
      }
    }
    return DecoderResult(bytes, result.toString(), null, mode.toString())
  }

  /**
   * Replicates java.text.DecimalFormat with a "0...0" pattern of [width] digits in Locale.ROOT:
   * zero-pads the magnitude of [value] to at least [width] digits, prefixing '-' if negative.
   */
  private fun formatZeroPadded(value: Int, width: Int): String {
    val digits = abs(value.toLong()).toString()
    val padded = if (digits.length < width) "0".repeat(width - digits.length) + digits else digits
    return if (value < 0) "-$padded" else padded
  }

  private fun getBit(bit: Int, bytes: ByteArray): Int {
    val b = bit - 1
    return if ((bytes[b / 6].toInt() and (1 shl (5 - (b % 6)))) == 0) 0 else 1
  }

  private fun getInt(bytes: ByteArray, x: ByteArray): Int {
    var `val` = 0
    for (i in x.indices) {
      `val` += getBit(x[i].toInt(), bytes) shl (x.size - i - 1)
    }
    return `val`
  }

  private fun getCountry(bytes: ByteArray): Int {
    return getInt(bytes, COUNTRY_BYTES)
  }

  private fun getServiceClass(bytes: ByteArray): Int {
    return getInt(bytes, SERVICE_CLASS_BYTES)
  }

  private fun getPostCode2Length(bytes: ByteArray): Int {
    return getInt(bytes, POSTCODE_2_LENGTH_BYTES)
  }

  private fun getPostCode2(bytes: ByteArray): Int {
    return getInt(bytes, POSTCODE_2_BYTES)
  }

  private fun getPostCode3(bytes: ByteArray): String {
    val sb = StringBuilder(POSTCODE_3_BYTES.size)
    for (p3bytes in POSTCODE_3_BYTES) {
      sb.append(SETS[0][getInt(bytes, p3bytes)])
    }
    return sb.toString()
  }

  private fun getMessage(bytes: ByteArray, start: Int, len: Int): String {
    val result = StringBuilder()
    val sb = StringBuilder() // the text since the last ECI
    var charset = KiteCharsets.ISO_8859_1
    var shift = -1
    var set = 0
    var lastset = 0
    var i = start
    while (i < start + len) {
      val c = SETS[set][bytes[i].toInt()]
      when (c) {
        LATCHA -> {
          set = 0
          shift = -1
        }
        LATCHB -> {
          set = 1
          shift = -1
        }
        SHIFTA, SHIFTB, SHIFTC, SHIFTD, SHIFTE -> {
          lastset = set
          set = c.code - SHIFTA.code
          shift = 1
        }
        TWOSHIFTA -> {
          lastset = set
          set = 0
          shift = 2
        }
        THREESHIFTA -> {
          lastset = set
          set = 0
          shift = 3
        }
        NS -> {
          if (i + 5 >= start + len) {
            throw FormatException.getFormatInstance()
          }
          val nsval = (bytes[++i].toInt() shl 24) + (bytes[++i].toInt() shl 18) +
              (bytes[++i].toInt() shl 12) + (bytes[++i].toInt() shl 6) + bytes[++i].toInt()
          sb.append(formatZeroPadded(nsval, 9))
        }
        ECI -> {
          result.append(decodeText(sb, charset))
          sb.clear()
          val first = if (i + 1 < start + len) bytes[i + 1].toInt() else throw FormatException.getFormatInstance()
          // The first codeword is 0xxxxx, 10xxxx, 110xxx or 1110xx, and 0 to 3 more follow it.
          val more = when {
            first < 0x20 -> 0
            first < 0x30 -> 1
            first < 0x38 -> 2
            first < 0x3C -> 3
            else -> throw FormatException.getFormatInstance()
          }
          i += 1 + more
          if (i >= start + len) {
            throw FormatException.getFormatInstance()
          }
          var eci = first and (0x1F shr more)
          for (j in i - more + 1..i) {
            eci = (eci shl 6) or bytes[j].toInt()
          }
          charset = CharacterSetECI.getCharacterSetECIByValue(eci)?.getCharset()
            ?: throw FormatException.getFormatInstance()
        }
        LOCK -> {
          shift = -1
        }
        else -> {
          sb.append(c)
        }
      }
      if (shift-- == 0) {
        set = lastset
      }
      i++
    }
    while (sb.isNotEmpty() && sb[sb.length - 1] == PAD) {
      sb.setLength(sb.length - 1)
    }
    return result.append(decodeText(sb, charset)).toString()
  }

  /** The code sets give each byte as its ISO-8859-1 character. An ECI can give the bytes another meaning. */
  private fun decodeText(text: StringBuilder, charset: KiteCharset): String {
    if (charset == KiteCharsets.ISO_8859_1) {
      return text.toString()
    }
    return charset.decode(KiteCharsets.ISO_8859_1.encode(text.filter { it != PAD }.toString()))
  }
}
