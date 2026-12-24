/*
 * Copyright 2006 Jeremias Maerki in part, and ZXing Authors in part
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

/*
 * This file has been modified from its original form in Barcode4J.
 */
// Ported to Kotlin for KiteQR from ZXing core/.../PDF417HighLevelEncoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.encoder

import io.github.yuroyami.kiteqr.WriterException
import io.github.yuroyami.kiteqr.common.CharacterSetECI
import io.github.yuroyami.kiteqr.common.ECIInput
import io.github.yuroyami.kiteqr.common.MinimalECIInput
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import kotlin.math.min

/**
 * PDF417 high-level encoder following the algorithm described in ISO/IEC 15438:2001(E) in
 * annex P.
 */
internal object PDF417HighLevelEncoder {

  /**
   * code for Text compaction
   */
  private const val TEXT_COMPACTION = 0

  /**
   * code for Byte compaction
   */
  private const val BYTE_COMPACTION = 1

  /**
   * code for Numeric compaction
   */
  private const val NUMERIC_COMPACTION = 2

  /**
   * Text compaction submode Alpha
   */
  private const val SUBMODE_ALPHA = 0

  /**
   * Text compaction submode Lower
   */
  private const val SUBMODE_LOWER = 1

  /**
   * Text compaction submode Mixed
   */
  private const val SUBMODE_MIXED = 2

  /**
   * Text compaction submode Punctuation
   */
  private const val SUBMODE_PUNCTUATION = 3

  /**
   * mode latch to Text Compaction mode
   */
  private const val LATCH_TO_TEXT = 900

  /**
   * mode latch to Byte Compaction mode (number of characters NOT a multiple of 6)
   */
  private const val LATCH_TO_BYTE_PADDED = 901

  /**
   * mode latch to Numeric Compaction mode
   */
  private const val LATCH_TO_NUMERIC = 902

  /**
   * mode shift to Byte Compaction mode
   */
  private const val SHIFT_TO_BYTE = 913

  /**
   * mode latch to Byte Compaction mode (number of characters a multiple of 6)
   */
  private const val LATCH_TO_BYTE = 924

  /**
   * identifier for a user defined Extended Channel Interpretation (ECI)
   */
  private const val ECI_USER_DEFINED = 925

  /**
   * identifier for a general purpose ECO format
   */
  private const val ECI_GENERAL_PURPOSE = 926

  /**
   * identifier for an ECI of a character set of code page
   */
  private const val ECI_CHARSET = 927

  /**
   * Raw code table for text compaction Mixed sub-mode
   */
  private val TEXT_MIXED_RAW = byteArrayOf(
      48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 38, 13, 9, 44, 58,
      35, 45, 46, 36, 47, 43, 37, 42, 61, 94, 0, 32, 0, 0, 0)

  /**
   * Raw code table for text compaction: Punctuation sub-mode
   */
  private val TEXT_PUNCTUATION_RAW = byteArrayOf(
      59, 60, 62, 64, 91, 92, 93, 95, 96, 126, 33, 13, 9, 44, 58,
      10, 45, 46, 36, 47, 34, 124, 42, 40, 41, 63, 123, 125, 39, 0)

  private val MIXED = ByteArray(128)
  private val PUNCTUATION = ByteArray(128)

  private val DEFAULT_ENCODING: KiteCharset = KiteCharsets.ISO_8859_1

  init {
    //Construct inverse lookups
    MIXED.fill((-1).toByte())
    for (i in TEXT_MIXED_RAW.indices) {
      val b = TEXT_MIXED_RAW[i]
      if (b > 0) {
        MIXED[b.toInt()] = i.toByte()
      }
    }
    PUNCTUATION.fill((-1).toByte())
    for (i in TEXT_PUNCTUATION_RAW.indices) {
      val b = TEXT_PUNCTUATION_RAW[i]
      if (b > 0) {
        PUNCTUATION[b.toInt()] = i.toByte()
      }
    }
  }

  /**
   * Performs high-level encoding of a PDF417 message using the algorithm described in annex P
   * of ISO/IEC 15438:2001(E). If byte compaction has been selected, then only byte compaction
   * is used.
   *
   * @param msg the message
   * @param compaction compaction mode to use
   * @param encoding character encoding used to encode in default or byte compaction
   *  or `null` for default / not applicable
   * @param autoECI encode input minimally using multiple ECIs if needed
   *   If autoECI encoding is specified and additionally `encoding` is specified, then the encoder
   *   will use the specified [KiteCharset] for any character that can be encoded by it, regardless
   *   if a different encoding would lead to a more compact encoding. When no `encoding` is specified
   *   then charsets will be chosen so that the byte representation is minimal.
   * @return the encoded message (the char values range from 0 to 928)
   */
  @Throws(WriterException::class)
  fun encodeHighLevel(msg: String, compaction: Compaction, encoding: KiteCharset?, autoECI: Boolean): String {

    if (msg.isEmpty()) {
      throw WriterException("Empty message not allowed")
    }

    if (Compaction.TEXT == compaction) {
      checkCharset(msg, 127, "Consider specifying Compaction.AUTO instead of Compaction.TEXT")
      checkCharacters(msg, "TEXT", ::isText)
    } else if (Compaction.NUMERIC == compaction) {
      checkCharacters(msg, "NUMERIC", ::isDigit)
    }

    if (encoding == null && !autoECI) {
      checkCharset(msg, 255, "Consider specifying EncodeHintType.PDF417_AUTO_ECI and/or EncodeTypeHint.CHARACTER_SET")
    }

    //the codewords 0..928 are encoded as Unicode characters
    val sb = StringBuilder(msg.length)

    var encoding = encoding
    var compaction = compaction
    val input: ECIInput
    // Text and digits need no ECI
    if (autoECI && compaction != Compaction.TEXT && compaction != Compaction.NUMERIC) {
      input = MinimalECIInput(msg, encoding, -1)
    } else {
      input = NoECIInput(msg)
      if (encoding == null) {
        encoding = DEFAULT_ENCODING
      } else if (DEFAULT_ENCODING.name != encoding.name) {
        val eci = CharacterSetECI.getCharacterSetECI(encoding)
        if (eci != null) {
          encodingECI(eci.getValue(), sb)
        }
        if (encoding.name == KiteCharsets.UTF_16BE.name) {
          // Text and numeric compaction stand for one byte per character, but this character set has two
          compaction = Compaction.BYTE
        }
      }
    }

    val len = input.length()
    var p = 0
    var textSubMode = SUBMODE_ALPHA

    // User selected encoding mode
    when (compaction) {
      Compaction.TEXT ->
        encodeText(input, p, len, sb, textSubMode)
      Compaction.BYTE ->
        if (autoECI) {
          encodeMultiECIBinary(input, 0, input.length(), TEXT_COMPACTION, sb)
        } else {
          if (!encoding!!.canEncode(msg)) {
            throw WriterException("The message has characters that are not in " + encoding.name +
                ". Consider another EncodeHintType.CHARACTER_SET")
          }
          val msgBytes = encoding.encode(msg)
          encodeBinary(msgBytes, p, msgBytes.size, BYTE_COMPACTION, sb)
        }
      Compaction.NUMERIC -> {
        sb.append(LATCH_TO_NUMERIC.toChar())
        encodeNumeric(input, p, len, sb)
      }
      else -> {
        var encodingMode = TEXT_COMPACTION //Default mode, see 4.4.2.1
        while (p < len) {
          while (p < len && input.isECI(p)) {
            encodingECI(input.getECIValue(p), sb)
            p++
          }
          if (p >= len) {
            break
          }
          val n = determineConsecutiveDigitCount(input, p)
          if (n >= 13) {
            sb.append(LATCH_TO_NUMERIC.toChar())
            encodingMode = NUMERIC_COMPACTION
            textSubMode = SUBMODE_ALPHA //Reset after latch
            encodeNumeric(input, p, n, sb)
            p += n
          } else {
            val t = determineConsecutiveTextCount(input, p)
            if (t >= 5 || n == len) {
              if (encodingMode != TEXT_COMPACTION) {
                sb.append(LATCH_TO_TEXT.toChar())
                encodingMode = TEXT_COMPACTION
                textSubMode = SUBMODE_ALPHA //start with submode alpha after latch
              }
              textSubMode = encodeText(input, p, t, sb, textSubMode)
              p += t
            } else {
              var b = determineConsecutiveBinaryCount(input, p, if (autoECI) null else encoding)
              if (b == 0) {
                b = 1
              }
              val bytes = if (autoECI) null else encoding!!.encode(input.subSequence(p, p + b).toString())
              if (((bytes == null && b == 1) || (bytes != null && bytes.size == 1))
                  && encodingMode == TEXT_COMPACTION) {
                //Switch for one byte (instead of latch)
                if (autoECI) {
                  encodeMultiECIBinary(input, p, 1, TEXT_COMPACTION, sb)
                } else {
                  encodeBinary(bytes!!, 0, 1, TEXT_COMPACTION, sb)
                }
              } else {
                //Mode latch performed by encodeBinary()
                if (autoECI) {
                  encodeMultiECIBinary(input, p, b, encodingMode, sb)
                } else {
                  encodeBinary(bytes!!, 0, bytes.size, encodingMode, sb)
                }
                encodingMode = BYTE_COMPACTION
                textSubMode = SUBMODE_ALPHA //Reset after latch
              }
              p += b
            }
          }
        }
      }
    }

    return sb.toString()
  }

  /**
   * Check if input is only made of characters between 0 and the upper limit
   * @param input          the input
   * @param max            the upper limit for charset
   * @param errorMessage   the message to explain the error
   * @throws WriterException exception highlighting the offending character and a suggestion to avoid the error
   */
  @Throws(WriterException::class)
  fun checkCharset(input: String, max: Int, errorMessage: String) {
    for (i in 0 until input.length) {
      if (input[i].code > max) {
        throw WriterException("Non-encodable character detected: " + input[i] + " (Unicode: " +
            input[i].code + ") at position #" + i + " - " + errorMessage)
      }
    }
  }

  private fun checkCharacters(input: String, compaction: String, allowed: (Char) -> Boolean) {
    for (i in input.indices) {
      if (!allowed(input[i])) {
        throw WriterException("Non-encodable character detected: " + input[i] + " (Unicode: " + input[i].code +
            ") at position #" + i + " - Consider specifying Compaction.AUTO instead of Compaction." + compaction)
      }
    }
  }

  /**
   * Encode parts of the message using Text Compaction as described in ISO/IEC 15438:2001(E),
   * chapter 4.4.2.
   *
   * @param input          the input
   * @param startpos       the start position within the message
   * @param count          the number of characters to encode
   * @param sb             receives the encoded codewords
   * @param initialSubmode should normally be SUBMODE_ALPHA
   * @return the text submode in which this method ends
   */
  @Throws(WriterException::class)
  private fun encodeText(input: ECIInput,
                         startpos: Int,
                         count: Int,
                         sb: StringBuilder,
                         initialSubmode: Int): Int {
    val tmp = StringBuilder(count)
    var submode = initialSubmode
    var idx = 0
    while (true) {
      if (input.isECI(startpos + idx)) {
        encodingECI(input.getECIValue(startpos + idx), sb)
        idx++
      } else {
        val ch = input.charAt(startpos + idx)
        when (submode) {
          SUBMODE_ALPHA ->
            if (isAlphaUpper(ch)) {
              if (ch == ' ') {
                tmp.append(26.toChar()) //space
              } else {
                tmp.append((ch.code - 65).toChar())
              }
            } else {
              if (isAlphaLower(ch)) {
                submode = SUBMODE_LOWER
                tmp.append(27.toChar()) //ll
                continue
              } else if (isMixed(ch)) {
                submode = SUBMODE_MIXED
                tmp.append(28.toChar()) //ml
                continue
              } else {
                tmp.append(29.toChar()) //ps
                tmp.append(PUNCTUATION[ch.code].toInt().toChar())
              }
            }
          SUBMODE_LOWER ->
            if (isAlphaLower(ch)) {
              if (ch == ' ') {
                tmp.append(26.toChar()) //space
              } else {
                tmp.append((ch.code - 97).toChar())
              }
            } else {
              if (isAlphaUpper(ch)) {
                tmp.append(27.toChar()) //as
                tmp.append((ch.code - 65).toChar())
                //space cannot happen here, it is also in "Lower"
              } else if (isMixed(ch)) {
                submode = SUBMODE_MIXED
                tmp.append(28.toChar()) //ml
                continue
              } else {
                tmp.append(29.toChar()) //ps
                tmp.append(PUNCTUATION[ch.code].toInt().toChar())
              }
            }
          SUBMODE_MIXED ->
            if (isMixed(ch)) {
              tmp.append(MIXED[ch.code].toInt().toChar())
            } else {
              if (isAlphaUpper(ch)) {
                submode = SUBMODE_ALPHA
                tmp.append(28.toChar()) //al
                continue
              } else if (isAlphaLower(ch)) {
                submode = SUBMODE_LOWER
                tmp.append(27.toChar()) //ll
                continue
              } else {
                if (startpos + idx + 1 < count &&
                    !input.isECI(startpos + idx + 1) &&
                    isPunctuation(input.charAt(startpos + idx + 1))) {
                  submode = SUBMODE_PUNCTUATION
                  tmp.append(25.toChar()) //pl
                  continue
                }
                tmp.append(29.toChar()) //ps
                tmp.append(PUNCTUATION[ch.code].toInt().toChar())
              }
            }
          else -> //SUBMODE_PUNCTUATION
            if (isPunctuation(ch)) {
              tmp.append(PUNCTUATION[ch.code].toInt().toChar())
            } else {
              submode = SUBMODE_ALPHA
              tmp.append(29.toChar()) //al
              continue
            }
        }
        idx++
        if (idx >= count) {
          break
        }
      }
    }
    var h = 0.toChar()
    val len = tmp.length
    for (i in 0 until len) {
      val odd = (i % 2) != 0
      if (odd) {
        h = ((h.code * 30) + tmp[i].code).toChar()
        sb.append(h)
      } else {
        h = tmp[i]
      }
    }
    if ((len % 2) != 0) {
      sb.append(((h.code * 30) + 29).toChar()) //ps
      if (submode == SUBMODE_PUNCTUATION) {
        // Here 29 is not a shift without effect, but the latch to alpha
        submode = SUBMODE_ALPHA
      }
    }
    return submode
  }

  /**
   * Encode all of the message using Byte Compaction as described in ISO/IEC 15438:2001(E)
   *
   * @param input     the input
   * @param startpos  the start position within the message
   * @param count     the number of bytes to encode
   * @param startmode the mode from which this method starts
   * @param sb        receives the encoded codewords
   */
  @Throws(WriterException::class)
  private fun encodeMultiECIBinary(input: ECIInput,
                                   startpos: Int,
                                   count: Int,
                                   startmode: Int,
                                   sb: StringBuilder) {
    val end = min(startpos + count, input.length())
    var localStart = startpos
    while (true) {
      //encode all leading ECIs and advance localStart
      while (localStart < end && input.isECI(localStart)) {
        encodingECI(input.getECIValue(localStart), sb)
        localStart++
      }
      var localEnd = localStart
      //advance end until before the next ECI
      while (localEnd < end && !input.isECI(localEnd)) {
        localEnd++
      }

      val localCount = localEnd - localStart
      if (localCount <= 0) {
        //done
        break
      } else {
        //encode the segment
        encodeBinary(subBytes(input, localStart, localEnd),
            0, localCount, if (localStart == startpos) startmode else BYTE_COMPACTION, sb)
        localStart = localEnd
      }
    }
  }

  fun subBytes(input: ECIInput, start: Int, end: Int): ByteArray {
    val count = end - start
    val result = ByteArray(count)
    for (i in start until end) {
      result[i - start] = (input.charAt(i).code and 0xff).toByte()
    }
    return result
  }

  /**
   * Encode parts of the message using Byte Compaction as described in ISO/IEC 15438:2001(E),
   * chapter 4.4.3. The Unicode characters will be converted to binary using the cp437
   * codepage.
   *
   * @param bytes     the message converted to a byte array
   * @param startpos  the start position within the message
   * @param count     the number of bytes to encode
   * @param startmode the mode from which this method starts
   * @param sb        receives the encoded codewords
   */
  private fun encodeBinary(bytes: ByteArray,
                           startpos: Int,
                           count: Int,
                           startmode: Int,
                           sb: StringBuilder) {
    if (count == 1 && startmode == TEXT_COMPACTION) {
      sb.append(SHIFT_TO_BYTE.toChar())
    } else {
      if ((count % 6) == 0) {
        sb.append(LATCH_TO_BYTE.toChar())
      } else {
        sb.append(LATCH_TO_BYTE_PADDED.toChar())
      }
    }

    var idx = startpos
    // Encode sixpacks
    if (count >= 6) {
      val chars = CharArray(5)
      while ((startpos + count - idx) >= 6) {
        var t = 0L
        for (i in 0 until 6) {
          t = t shl 8
          t += (bytes[idx + i].toInt() and 0xff).toLong()
        }
        for (i in 0 until 5) {
          chars[i] = (t % 900).toInt().toChar()
          t /= 900
        }
        for (i in chars.size - 1 downTo 0) {
          sb.append(chars[i])
        }
        idx += 6
      }
    }
    //Encode rest (remaining n<5 bytes if any)
    for (i in idx until startpos + count) {
      val ch = bytes[i].toInt() and 0xff
      sb.append(ch.toChar())
    }
  }

  private fun encodeNumeric(input: ECIInput, startpos: Int, count: Int, sb: StringBuilder) {
    var idx = 0
    val tmp = StringBuilder(count / 3 + 1)
    while (idx < count) {
      tmp.setLength(0)
      val len = min(44, count - idx)
      val part = "1" + input.subSequence(startpos + idx, startpos + idx + len)
      // Replaces BigInteger arithmetic: repeatedly take mod 900 and divide by 900
      // over the decimal value represented by 'part' until the quotient is zero.
      var digits = part
      do {
        val (quotient, remainder) = divModBy900(digits)
        tmp.append(remainder.toChar())
        digits = quotient
      } while (digits != "0")

      //Reverse temporary string
      for (i in tmp.length - 1 downTo 0) {
        sb.append(tmp[i])
      }
      idx += len
    }
  }

  /**
   * Divides the non-negative decimal number represented by [digits] by 900, returning the
   * quotient as a normalized decimal string ("0" if the quotient is zero) and the remainder
   * (0..899). This reproduces `BigInteger.divide`/`BigInteger.mod` for the arbitrary-precision
   * values that occur in numeric compaction without requiring a BigInteger type.
   */
  private fun divModBy900(digits: String): Pair<String, Int> {
    val out = StringBuilder(digits.length)
    var remainder = 0
    for (i in 0 until digits.length) {
      val cur = remainder * 10 + (digits[i].code - '0'.code)
      out.append(('0'.code + (cur / 900)).toChar())
      remainder = cur % 900
    }
    // Strip leading zeros from the quotient.
    var start = 0
    while (start < out.length - 1 && out[start] == '0') {
      start++
    }
    return Pair(out.substring(start), remainder)
  }


  private fun isDigit(ch: Char): Boolean {
    return ch >= '0' && ch <= '9'
  }

  private fun isAlphaUpper(ch: Char): Boolean {
    return ch == ' ' || (ch >= 'A' && ch <= 'Z')
  }

  private fun isAlphaLower(ch: Char): Boolean {
    return ch == ' ' || (ch >= 'a' && ch <= 'z')
  }

  private fun isMixed(ch: Char): Boolean {
    return MIXED[ch.code].toInt() != -1
  }

  private fun isPunctuation(ch: Char): Boolean {
    return PUNCTUATION[ch.code].toInt() != -1
  }

  private fun isText(ch: Char): Boolean {
    return ch == '\t' || ch == '\n' || ch == '\r' || (ch >= ' ' && ch <= '~')
  }

  /**
   * Determines the number of consecutive characters that are encodable using numeric compaction.
   *
   * @param input      the input
   * @param startpos the start position within the input
   * @return the requested character count
   */
  private fun determineConsecutiveDigitCount(input: ECIInput, startpos: Int): Int {
    var count = 0
    val len = input.length()
    var idx = startpos
    if (idx < len) {
      while (idx < len && !input.isECI(idx) && isDigit(input.charAt(idx))) {
        count++
        idx++
      }
    }
    return count
  }

  /**
   * Determines the number of consecutive characters that are encodable using text compaction.
   *
   * @param input      the input
   * @param startpos the start position within the input
   * @return the requested character count
   */
  private fun determineConsecutiveTextCount(input: ECIInput, startpos: Int): Int {
    val len = input.length()
    var idx = startpos
    while (idx < len) {
      var numericCount = 0
      while (numericCount < 13 && idx < len && !input.isECI(idx) && isDigit(input.charAt(idx))) {
        numericCount++
        idx++
      }
      if (numericCount >= 13) {
        return idx - startpos - numericCount
      }
      if (numericCount > 0) {
        //Heuristic: All text-encodable chars or digits are binary encodable
        continue
      }

      //Check if character is encodable
      if (input.isECI(idx) || !isText(input.charAt(idx))) {
        break
      }
      idx++
    }
    return idx - startpos
  }

  /**
   * Determines the number of consecutive characters that are encodable using binary compaction.
   *
   * @param input    the input
   * @param startpos the start position within the message
   * @param encoding the charset used to convert the message to a byte array
   * @return the requested character count
   */
  @Throws(WriterException::class)
  private fun determineConsecutiveBinaryCount(input: ECIInput, startpos: Int, encoding: KiteCharset?): Int {
    val len = input.length()
    var idx = startpos
    while (idx < len) {
      var numericCount = 0

      var i = idx
      while (numericCount < 13 && !input.isECI(i) && isDigit(input.charAt(i))) {
        numericCount++
        //textCount++
        i = idx + numericCount
        if (i >= len) {
          break
        }
      }
      if (numericCount >= 13) {
        return idx - startpos
      }

      if (encoding != null && !encoding.canEncode(input.charAt(idx).toString())) {
        // assert input is NoECIInput
        val ch = input.charAt(idx)
        throw WriterException("Non-encodable character detected: " + ch + " (Unicode: " + ch.code + ')')
      }
      idx++
    }
    return idx - startpos
  }

  @Throws(WriterException::class)
  private fun encodingECI(eci: Int, sb: StringBuilder) {
    if (eci >= 0 && eci < 900) {
      sb.append(ECI_CHARSET.toChar())
      sb.append(eci.toChar())
    } else if (eci < 810900) {
      sb.append(ECI_GENERAL_PURPOSE.toChar())
      sb.append((eci / 900 - 1).toChar())
      sb.append((eci % 900).toChar())
    } else if (eci < 811800) {
      sb.append(ECI_USER_DEFINED.toChar())
      sb.append((810900 - eci).toChar())
    } else {
      throw WriterException("ECI number not in valid range from 0..811799, but was $eci")
    }
  }

  private class NoECIInput(var input: String) : ECIInput {

    override fun length(): Int {
      return input.length
    }

    override fun charAt(index: Int): Char {
      return input[index]
    }

    override fun isECI(index: Int): Boolean {
      return false
    }

    override fun getECIValue(index: Int): Int {
      return -1
    }

    override fun haveNCharacters(index: Int, n: Int): Boolean {
      return index + n <= input.length
    }

    override fun subSequence(start: Int, end: Int): CharSequence {
      return input.subSequence(start, end)
    }

    override fun toString(): String {
      return input
    }
  }
}
