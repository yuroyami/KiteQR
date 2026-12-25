/*
 * Copyright 2009 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../DecodedBitStreamParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.decoder

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.common.ECIStringBuilder
import io.github.yuroyami.kiteqr.pdf417.PDF417Common
import io.github.yuroyami.kiteqr.pdf417.PDF417ResultMetadata

/**
 * This class contains the methods for decoding the PDF417 codewords.
 *
 */
internal object DecodedBitStreamParser {

  private enum class Mode {
    ALPHA,
    LOWER,
    MIXED,
    PUNCT,
    ALPHA_SHIFT,
    PUNCT_SHIFT
  }

  private const val TEXT_COMPACTION_MODE_LATCH = 900
  private const val BYTE_COMPACTION_MODE_LATCH = 901
  private const val NUMERIC_COMPACTION_MODE_LATCH = 902
  private const val BYTE_COMPACTION_MODE_LATCH_6 = 924
  private const val ECI_USER_DEFINED = 925
  private const val ECI_GENERAL_PURPOSE = 926
  private const val ECI_CHARSET = 927
  private const val BEGIN_MACRO_PDF417_CONTROL_BLOCK = 928
  private const val BEGIN_MACRO_PDF417_OPTIONAL_FIELD = 923
  private const val MACRO_PDF417_TERMINATOR = 922
  private const val READER_INITIALIZATION = 921
  private const val MODE_SHIFT_TO_BYTE_COMPACTION_MODE = 913
  private const val MAX_NUMERIC_CODEWORDS = 15

  private const val MACRO_PDF417_OPTIONAL_FIELD_FILE_NAME = 0
  private const val MACRO_PDF417_OPTIONAL_FIELD_SEGMENT_COUNT = 1
  private const val MACRO_PDF417_OPTIONAL_FIELD_TIME_STAMP = 2
  private const val MACRO_PDF417_OPTIONAL_FIELD_SENDER = 3
  private const val MACRO_PDF417_OPTIONAL_FIELD_ADDRESSEE = 4
  private const val MACRO_PDF417_OPTIONAL_FIELD_FILE_SIZE = 5
  private const val MACRO_PDF417_OPTIONAL_FIELD_CHECKSUM = 6

  private const val PL = 25
  private const val LL = 27
  private const val AS = 27
  private const val ML = 28
  private const val AL = 28
  private const val PS = 29
  private const val PAL = 29

  private val PUNCT_CHARS =
    ";<>@[\\]_`~!\r\t,:\n-.$/\"|*()?{}'".toCharArray()

  private val MIXED_CHARS =
    "0123456789&\r\t,:#-.$/+%*=^".toCharArray()

  /**
   * Table containing values for the exponent of 900.
   * This is used in the numeric compaction decode algorithm.
   */
  private val EXP900: Array<BigInt>

  init {
    EXP900 = Array(16) { BigInt.ZERO }
    EXP900[0] = BigInt.ONE
    val nineHundred = BigInt.valueOf(900)
    EXP900[1] = nineHundred
    for (i in 2 until EXP900.size) {
      EXP900[i] = EXP900[i - 1].multiply(nineHundred)
    }
  }

  private const val NUMBER_OF_SEQUENCE_CODEWORDS = 2

  fun decode(codewords: IntArray, ecLevel: String?): DecoderResult {
    val count = checkCodewords(codewords, 1)
    val readerInit = count > 1 && codewords[1] == READER_INITIALIZATION
    val result = ECIStringBuilder(codewords.size * 2)
    var codeIndex = textCompaction(codewords, 1, result)
    val resultMetadata = PDF417ResultMetadata()
    while (codeIndex < count) {
      val code = codewords[codeIndex++]
      when (code) {
        TEXT_COMPACTION_MODE_LATCH ->
          codeIndex = textCompaction(codewords, codeIndex, result)
        BYTE_COMPACTION_MODE_LATCH, BYTE_COMPACTION_MODE_LATCH_6 ->
          codeIndex = byteCompaction(code, codewords, codeIndex, result)
        MODE_SHIFT_TO_BYTE_COMPACTION_MODE -> {
          if (codeIndex >= count || codewords[codeIndex] > 255) {
            throw FormatException.getFormatInstance()
          }
          result.append(codewords[codeIndex++].toChar())
        }
        NUMERIC_COMPACTION_MODE_LATCH ->
          codeIndex = numericCompaction(codewords, codeIndex, result)
        ECI_CHARSET, ECI_GENERAL_PURPOSE, ECI_USER_DEFINED ->
          codeIndex = processECI(code, codewords, codeIndex, result)
        BEGIN_MACRO_PDF417_CONTROL_BLOCK ->
          codeIndex = decodeMacroBlock(codewords, codeIndex, resultMetadata)
        BEGIN_MACRO_PDF417_OPTIONAL_FIELD, MACRO_PDF417_TERMINATOR ->
          // Should not see these outside a macro block
          throw FormatException.getFormatInstance()
        else -> {
          // Default to text compaction. During testing numerous barcodes
          // appeared to be missing the starting mode. In these cases defaulting
          // to text compaction seems to work.
          codeIndex--
          codeIndex = textCompaction(codewords, codeIndex, result)
        }
      }
    }
    if (result.isEmpty() && resultMetadata.getFileId() == null) {
      throw FormatException.getFormatInstance()
    }
    val decoderResult = DecoderResult(null, result.toString(), null, ecLevel)
    decoderResult.setOther(resultMetadata)
    decoderResult.setReaderInit(readerInit)
    return decoderResult
  }

  /**
   * Checks the codewords from [startIndex] on.
   *
   * @return the number of codewords, which the first one gives
   */
  private fun checkCodewords(codewords: IntArray, startIndex: Int): Int {
    if (codewords.isEmpty() || codewords[0] < 1 || codewords[0] > codewords.size) {
      throw FormatException.getFormatInstance()
    }
    for (i in startIndex until codewords[0]) {
      if (codewords[i] < 0 || codewords[i] >= PDF417Common.NUMBER_OF_CODEWORDS) {
        throw FormatException.getFormatInstance()
      }
    }
    return codewords[0]
  }

  private fun isECI(code: Int): Boolean {
    return code == ECI_CHARSET || code == ECI_GENERAL_PURPOSE || code == ECI_USER_DEFINED
  }

  /**
   * Reads the values of an ECI. An ECI does not change the compaction mode.
   *
   * @param code      The ECI codeword: 925, 926 or 927
   * @param codeIndex The index of the codeword after it
   * @return The next index into the codeword array.
   */
  private fun processECI(code: Int, codewords: IntArray, codeIndex: Int, result: ECIStringBuilder): Int {
    val next = codeIndex + if (code == ECI_GENERAL_PURPOSE) 2 else 1
    if (next > codewords[0]) {
      throw FormatException.getFormatInstance()
    }
    for (i in codeIndex until next) {
      if (codewords[i] >= TEXT_COMPACTION_MODE_LATCH) {
        throw FormatException.getFormatInstance()
      }
    }
    if (code == ECI_CHARSET) {
      result.appendECI(codewords[codeIndex])
    } // else a general purpose or user defined ECI: can't do anything with it
    return next
  }

  fun decodeMacroBlock(codewords: IntArray, codeIndex: Int, resultMetadata: PDF417ResultMetadata): Int {
    var codeIndexLocal = codeIndex
    if (codeIndex < 0) {
      throw FormatException.getFormatInstance()
    }
    val maxLength = checkCodewords(codewords, codeIndex)
    if (codeIndexLocal > maxLength - NUMBER_OF_SEQUENCE_CODEWORDS) {
      // we must have at least two codewords left for the segment index
      throw FormatException.getFormatInstance()
    }
    val segmentIndexArray = IntArray(NUMBER_OF_SEQUENCE_CODEWORDS)
    var i = 0
    while (i < NUMBER_OF_SEQUENCE_CODEWORDS) {
      if (codewords[codeIndexLocal] >= TEXT_COMPACTION_MODE_LATCH) {
        throw FormatException.getFormatInstance()
      }
      segmentIndexArray[i] = codewords[codeIndexLocal]
      i++
      codeIndexLocal++
    }
    val segmentIndexString = decodeBase900toBase10(segmentIndexArray, NUMBER_OF_SEQUENCE_CODEWORDS)
    if (segmentIndexString.isEmpty()) {
      resultMetadata.setSegmentIndex(0)
    } else {
      try {
        resultMetadata.setSegmentIndex(segmentIndexString.toInt())
      } catch (nfe: NumberFormatException) {
        // too large; bad input?
        throw FormatException.getFormatInstance()
      }
    }

    // Decoding the fileId codewords as 0-899 numbers, each 0-filled to width 3. This follows the spec
    // (See ISO/IEC 15438:2015 Annex H.6) and preserves all info, but some generators (e.g. TEC-IT) write
    // the fileId using text compaction, so in those cases the fileId will appear mangled.
    val fileId = StringBuilder()
    while (codeIndexLocal < maxLength && codewords[codeIndexLocal] < TEXT_COMPACTION_MODE_LATCH) {
      fileId.append(format03d(codewords[codeIndexLocal]))
      codeIndexLocal++
    }
    if (fileId.length == 0) {
      // at least one fileId codeword is required (Annex H.2)
      throw FormatException.getFormatInstance()
    }
    resultMetadata.setFileId(fileId.toString())

    var optionalFieldsStart = -1
    var optionalFieldsEnd = -1
    if (codeIndexLocal < maxLength && codewords[codeIndexLocal] == BEGIN_MACRO_PDF417_OPTIONAL_FIELD) {
      optionalFieldsStart = codeIndexLocal + 1
    }

    while (codeIndexLocal < maxLength) {
      when (codewords[codeIndexLocal]) {
        BEGIN_MACRO_PDF417_OPTIONAL_FIELD -> {
          codeIndexLocal++
          if (codeIndexLocal >= maxLength) {
            throw FormatException.getFormatInstance()
          }
          when (codewords[codeIndexLocal]) {
            MACRO_PDF417_OPTIONAL_FIELD_FILE_NAME -> {
              val fileName = ECIStringBuilder()
              codeIndexLocal = textCompaction(codewords, codeIndexLocal + 1, fileName)
              resultMetadata.setFileName(fileName.toString())
            }
            MACRO_PDF417_OPTIONAL_FIELD_SENDER -> {
              val sender = ECIStringBuilder()
              codeIndexLocal = textCompaction(codewords, codeIndexLocal + 1, sender)
              resultMetadata.setSender(sender.toString())
            }
            MACRO_PDF417_OPTIONAL_FIELD_ADDRESSEE -> {
              val addressee = ECIStringBuilder()
              codeIndexLocal = textCompaction(codewords, codeIndexLocal + 1, addressee)
              resultMetadata.setAddressee(addressee.toString())
            }
            MACRO_PDF417_OPTIONAL_FIELD_SEGMENT_COUNT -> {
              val segmentCount = ECIStringBuilder()
              codeIndexLocal = numericCompaction(codewords, codeIndexLocal + 1, segmentCount)
              try {
                resultMetadata.setSegmentCount(segmentCount.toString().toInt())
              } catch (nfe: NumberFormatException) {
                throw FormatException.getFormatInstance()
              }
            }
            MACRO_PDF417_OPTIONAL_FIELD_TIME_STAMP -> {
              val timestamp = ECIStringBuilder()
              codeIndexLocal = numericCompaction(codewords, codeIndexLocal + 1, timestamp)
              try {
                resultMetadata.setTimestamp(timestamp.toString().toLong())
              } catch (nfe: NumberFormatException) {
                throw FormatException.getFormatInstance()
              }
            }
            MACRO_PDF417_OPTIONAL_FIELD_CHECKSUM -> {
              val checksum = ECIStringBuilder()
              codeIndexLocal = numericCompaction(codewords, codeIndexLocal + 1, checksum)
              try {
                resultMetadata.setChecksum(checksum.toString().toInt())
              } catch (nfe: NumberFormatException) {
                throw FormatException.getFormatInstance()
              }
            }
            MACRO_PDF417_OPTIONAL_FIELD_FILE_SIZE -> {
              val fileSize = ECIStringBuilder()
              codeIndexLocal = numericCompaction(codewords, codeIndexLocal + 1, fileSize)
              try {
                resultMetadata.setFileSize(fileSize.toString().toLong())
              } catch (nfe: NumberFormatException) {
                throw FormatException.getFormatInstance()
              }
            }
            else ->
              throw FormatException.getFormatInstance()
          }
          optionalFieldsEnd = codeIndexLocal
        }
        MACRO_PDF417_TERMINATOR -> {
          codeIndexLocal = skipPadCodewords(codewords, codeIndexLocal + 1)
          resultMetadata.setLastSegment(true)
        }
        TEXT_COMPACTION_MODE_LATCH ->
          codeIndexLocal = skipPadCodewords(codewords, codeIndexLocal)
        else ->
          throw FormatException.getFormatInstance()
      }
    }

    // copy optional fields to additional options
    if (optionalFieldsStart != -1 && optionalFieldsEnd > optionalFieldsStart) {
      resultMetadata.setOptionalData(codewords.copyOfRange(optionalFieldsStart, optionalFieldsEnd))
    }

    return codeIndexLocal
  }

  /** The symbol is filled up with codeword 900. Nothing else can come after a macro block. */
  private fun skipPadCodewords(codewords: IntArray, codeIndex: Int): Int {
    for (i in codeIndex until codewords[0]) {
      if (codewords[i] != TEXT_COMPACTION_MODE_LATCH) {
        throw FormatException.getFormatInstance()
      }
    }
    return codewords[0]
  }

  /**
   * Text Compaction mode (see 5.4.1.5) permits all printable ASCII characters to be
   * encoded, i.e. values 32 - 126 inclusive in accordance with ISO/IEC 646 (IRV), as
   * well as selected control characters.
   *
   * @param codewords The array of codewords (data + error)
   * @param codeIndex The current index into the codeword array.
   * @param result    The decoded data is appended to the result.
   * @return The next index into the codeword array.
   */
  private fun textCompaction(codewords: IntArray, codeIndex: Int, result: ECIStringBuilder): Int {
    var codeIndexLocal = codeIndex
    // 2 character per codeword
    val textCompactionData = IntArray((codewords[0] - codeIndexLocal) * 2)
    // Used to hold the byte compaction value if there is a mode shift
    val byteCompactionData = IntArray((codewords[0] - codeIndexLocal) * 2)

    var index = 0
    var end = false
    var subMode = Mode.ALPHA
    while ((codeIndexLocal < codewords[0]) && !end) {
      var code = codewords[codeIndexLocal++]
      if (code < TEXT_COMPACTION_MODE_LATCH) {
        textCompactionData[index] = code / 30
        textCompactionData[index + 1] = code % 30
        index += 2
      } else {
        when (code) {
          TEXT_COMPACTION_MODE_LATCH ->
            // reinitialize text compaction mode to alpha sub mode
            textCompactionData[index++] = TEXT_COMPACTION_MODE_LATCH
          BYTE_COMPACTION_MODE_LATCH,
          BYTE_COMPACTION_MODE_LATCH_6,
          NUMERIC_COMPACTION_MODE_LATCH,
          BEGIN_MACRO_PDF417_CONTROL_BLOCK,
          BEGIN_MACRO_PDF417_OPTIONAL_FIELD,
          MACRO_PDF417_TERMINATOR -> {
            codeIndexLocal--
            end = true
          }
          MODE_SHIFT_TO_BYTE_COMPACTION_MODE -> {
            // The Mode Shift codeword 913 shall cause a temporary
            // switch from Text Compaction mode to Byte Compaction mode.
            // This switch shall be in effect for only the next codeword,
            // after which the mode shall revert to the prevailing sub-mode
            // of the Text Compaction mode. Codeword 913 is only available
            // in Text Compaction mode; its use is described in 5.4.2.4.
            textCompactionData[index] = MODE_SHIFT_TO_BYTE_COMPACTION_MODE
            if (codeIndexLocal >= codewords[0]) {
              throw FormatException.getFormatInstance()
            }
            code = codewords[codeIndexLocal++]
            if (code > 255) {
              throw FormatException.getFormatInstance()
            }
            byteCompactionData[index] = code
            index++
          }
          ECI_CHARSET, ECI_GENERAL_PURPOSE, ECI_USER_DEFINED -> {
            subMode = decodeTextCompaction(textCompactionData, byteCompactionData, index, result, subMode)
            codeIndexLocal = processECI(code, codewords, codeIndexLocal, result)
            index = 0
          }
        }
      }
    }
    decodeTextCompaction(textCompactionData, byteCompactionData, index, result, subMode)
    return codeIndexLocal
  }

  /**
   * The Text Compaction mode includes all the printable ASCII characters
   * (i.e. values from 32 to 126) and three ASCII control characters: HT or tab
   * (ASCII value 9), LF or line feed (ASCII value 10), and CR or carriage
   * return (ASCII value 13). The Text Compaction mode also includes various latch
   * and shift characters which are used exclusively within the mode. The Text
   * Compaction mode encodes up to 2 characters per codeword. The compaction rules
   * for converting data into PDF417 codewords are defined in 5.4.2.2. The sub-mode
   * switches are defined in 5.4.2.3.
   *
   * @param textCompactionData The text compaction data.
   * @param byteCompactionData The byte compaction data if there
   *                           was a mode shift.
   * @param length             The size of the text compaction and byte compaction data.
   * @param result             The decoded data is appended to the result.
   * @param startMode          The mode in which decoding starts
   * @return The mode in which decoding ended
   */
  private fun decodeTextCompaction(
    textCompactionData: IntArray,
    byteCompactionData: IntArray,
    length: Int,
    result: ECIStringBuilder,
    startMode: Mode,
  ): Mode {
    // Beginning from an initial state
    // The default compaction mode for PDF417 in effect at the start of each symbol shall always be Text
    // Compaction mode Alpha sub-mode (uppercase alphabetic). A latch codeword from another mode to the Text
    // Compaction mode shall always switch to the Text Compaction Alpha sub-mode.
    var subMode = startMode
    var priorToShiftMode = startMode
    var latchedMode = startMode
    var i = 0
    while (i < length) {
      val subModeCh = textCompactionData[i]
      var ch = 0.toChar()
      when (subMode) {
        Mode.ALPHA ->
          // Alpha (uppercase alphabetic)
          if (subModeCh < 26) {
            // Upper case Alpha Character
            ch = ('A'.code + subModeCh).toChar()
          } else {
            when (subModeCh) {
              26 ->
                ch = ' '
              LL -> {
                subMode = Mode.LOWER
                latchedMode = subMode
              }
              ML -> {
                subMode = Mode.MIXED
                latchedMode = subMode
              }
              PS -> {
                // Shift to punctuation
                priorToShiftMode = subMode
                subMode = Mode.PUNCT_SHIFT
              }
              MODE_SHIFT_TO_BYTE_COMPACTION_MODE ->
                result.append(byteCompactionData[i].toChar())
              TEXT_COMPACTION_MODE_LATCH -> {
                subMode = Mode.ALPHA
                latchedMode = subMode
              }
            }
          }

        Mode.LOWER ->
          // Lower (lowercase alphabetic)
          if (subModeCh < 26) {
            ch = ('a'.code + subModeCh).toChar()
          } else {
            when (subModeCh) {
              26 ->
                ch = ' '
              AS -> {
                // Shift to alpha
                priorToShiftMode = subMode
                subMode = Mode.ALPHA_SHIFT
              }
              ML -> {
                subMode = Mode.MIXED
                latchedMode = subMode
              }
              PS -> {
                // Shift to punctuation
                priorToShiftMode = subMode
                subMode = Mode.PUNCT_SHIFT
              }
              MODE_SHIFT_TO_BYTE_COMPACTION_MODE ->
                result.append(byteCompactionData[i].toChar())
              TEXT_COMPACTION_MODE_LATCH -> {
                subMode = Mode.ALPHA
                latchedMode = subMode
              }
            }
          }

        Mode.MIXED ->
          // Mixed (numeric and some punctuation)
          if (subModeCh < PL) {
            ch = MIXED_CHARS[subModeCh]
          } else {
            when (subModeCh) {
              PL -> {
                subMode = Mode.PUNCT
                latchedMode = subMode
              }
              26 ->
                ch = ' '
              LL -> {
                subMode = Mode.LOWER
                latchedMode = subMode
              }
              AL, TEXT_COMPACTION_MODE_LATCH -> {
                subMode = Mode.ALPHA
                latchedMode = subMode
              }
              PS -> {
                // Shift to punctuation
                priorToShiftMode = subMode
                subMode = Mode.PUNCT_SHIFT
              }
              MODE_SHIFT_TO_BYTE_COMPACTION_MODE ->
                result.append(byteCompactionData[i].toChar())
            }
          }

        Mode.PUNCT ->
          // Punctuation
          if (subModeCh < PAL) {
            ch = PUNCT_CHARS[subModeCh]
          } else {
            when (subModeCh) {
              PAL, TEXT_COMPACTION_MODE_LATCH -> {
                subMode = Mode.ALPHA
                latchedMode = subMode
              }
              MODE_SHIFT_TO_BYTE_COMPACTION_MODE ->
                result.append(byteCompactionData[i].toChar())
            }
          }

        Mode.ALPHA_SHIFT -> {
          // Restore sub-mode
          subMode = priorToShiftMode
          if (subModeCh < 26) {
            ch = ('A'.code + subModeCh).toChar()
          } else {
            when (subModeCh) {
              26 ->
                ch = ' '
              MODE_SHIFT_TO_BYTE_COMPACTION_MODE ->
                result.append(byteCompactionData[i].toChar())
              TEXT_COMPACTION_MODE_LATCH -> {
                subMode = Mode.ALPHA
                latchedMode = subMode
              }
            }
          }
        }

        Mode.PUNCT_SHIFT -> {
          // Restore sub-mode
          subMode = priorToShiftMode
          if (subModeCh < PAL) {
            ch = PUNCT_CHARS[subModeCh]
          } else {
            when (subModeCh) {
              PAL, TEXT_COMPACTION_MODE_LATCH -> {
                subMode = Mode.ALPHA
                latchedMode = subMode
              }
              MODE_SHIFT_TO_BYTE_COMPACTION_MODE ->
                // PS before Shift-to-Byte is used as a padding character,
                // see 5.4.2.4 of the specification
                result.append(byteCompactionData[i].toChar())
            }
          }
        }
      }
      if (ch.code != 0) {
        // Append decoded character to result
        result.append(ch)
      }
      i++
    }
    return latchedMode
  }

  /**
   * Byte Compaction mode (see 5.4.3) permits all 256 possible 8-bit byte values to be encoded.
   * This includes all ASCII characters value 0 to 127 inclusive and provides for international
   * character set support.
   *
   * @param mode      The byte compaction mode i.e. 901 or 924
   * @param codewords The array of codewords (data + error)
   * @param codeIndex The current index into the codeword array.
   * @param result    The decoded data is appended to the result.
   * @return The next index into the codeword array.
   */
  private fun byteCompaction(mode: Int, codewords: IntArray, codeIndex: Int, result: ECIStringBuilder): Int {
    var codeIndexLocal = codeIndex
    var end = false

    while (codeIndexLocal < codewords[0] && !end) {
      //handle leading ECIs
      while (codeIndexLocal < codewords[0] && isECI(codewords[codeIndexLocal])) {
        codeIndexLocal = processECI(codewords[codeIndexLocal], codewords, codeIndexLocal + 1, result)
      }

      if (codeIndexLocal >= codewords[0] || codewords[codeIndexLocal] >= TEXT_COMPACTION_MODE_LATCH) {
        end = true
      } else {
        //decode one block of 5 codewords to 6 bytes
        var value: Long = 0
        var count = 0
        do {
          value = 900 * value + codewords[codeIndexLocal++]
          count++
        } while (count < 5 &&
          codeIndexLocal < codewords[0] &&
          codewords[codeIndexLocal] < TEXT_COMPACTION_MODE_LATCH
        )
        if (count == 5 && (mode == BYTE_COMPACTION_MODE_LATCH_6 ||
            codeIndexLocal < codewords[0] &&
            codewords[codeIndexLocal] < TEXT_COMPACTION_MODE_LATCH)
        ) {
          for (i in 0 until 6) {
            result.append((value shr (8 * (5 - i))).toByte())
          }
        } else {
          codeIndexLocal -= count
          while ((codeIndexLocal < codewords[0]) && !end) {
            val code = codewords[codeIndexLocal++]
            if (code < TEXT_COMPACTION_MODE_LATCH) {
              if (code > 255) {
                throw FormatException.getFormatInstance()
              }
              result.append(code.toByte())
            } else if (isECI(code)) {
              codeIndexLocal = processECI(code, codewords, codeIndexLocal, result)
              break // groups of 5 codewords can follow
            } else {
              codeIndexLocal--
              end = true
            }
          }
        }
      }
    }
    return codeIndexLocal
  }

  /**
   * Numeric Compaction mode (see 5.4.4) permits efficient encoding of numeric data strings.
   *
   * @param codewords The array of codewords (data + error)
   * @param codeIndex The current index into the codeword array.
   * @param result    The decoded data is appended to the result.
   * @return The next index into the codeword array.
   */
  private fun numericCompaction(codewords: IntArray, codeIndex: Int, result: ECIStringBuilder): Int {
    var codeIndexLocal = codeIndex
    var count = 0
    val numericCodewords = IntArray(MAX_NUMERIC_CODEWORDS)

    while (codeIndexLocal < codewords[0]) {
      val code = codewords[codeIndexLocal++]
      if (code < TEXT_COMPACTION_MODE_LATCH) {
        numericCodewords[count++] = code
      }
      // A group ends after 15 codewords, and at any codeword that is not a number. Codeword 902
      // in Numeric Compaction mode only starts a new group, as described in 5.4.4.2.
      if (count > 0 && (count == MAX_NUMERIC_CODEWORDS || code >= TEXT_COMPACTION_MODE_LATCH)) {
        result.append(decodeBase900toBase10(numericCodewords, count))
        count = 0
      }
      if (isECI(code)) {
        codeIndexLocal = processECI(code, codewords, codeIndexLocal, result)
      } else if (code >= TEXT_COMPACTION_MODE_LATCH && code != NUMERIC_COMPACTION_MODE_LATCH) {
        codeIndexLocal--
        break
      }
    }
    if (count > 0) {
      result.append(decodeBase900toBase10(numericCodewords, count))
    }
    return codeIndexLocal
  }

  /**
   * Convert a list of Numeric Compacted codewords from Base 900 to Base 10.
   *
   * @param codewords The array of codewords
   * @param count     The number of codewords
   * @return The decoded string representing the Numeric data.
   */
  /*
     EXAMPLE
     Encode the fifteen digit numeric string 000213298174000
     Prefix the numeric string with a 1 and set the initial value of
     t = 1 000 213 298 174 000
     Calculate codeword 0
     d0 = 1 000 213 298 174 000 mod 900 = 200

     t = 1 000 213 298 174 000 div 900 = 1 111 348 109 082
     Calculate codeword 1
     d1 = 1 111 348 109 082 mod 900 = 282

     t = 1 111 348 109 082 div 900 = 1 234 831 232
     Calculate codeword 2
     d2 = 1 234 831 232 mod 900 = 632

     t = 1 234 831 232 div 900 = 1 372 034
     Calculate codeword 3
     d3 = 1 372 034 mod 900 = 434

     t = 1 372 034 div 900 = 1 524
     Calculate codeword 4
     d4 = 1 524 mod 900 = 624

     t = 1 524 div 900 = 1
     Calculate codeword 5
     d5 = 1 mod 900 = 1
     t = 1 div 900 = 0
     Codeword sequence is: 1, 624, 434, 632, 282, 200

     Decode the above codewords involves
       1 x 900 power of 5 + 624 x 900 power of 4 + 434 x 900 power of 3 +
     632 x 900 power of 2 + 282 x 900 power of 1 + 200 x 900 power of 0 = 1000213298174000

     Remove leading 1 =>  Result is 000213298174000
   */
  private fun decodeBase900toBase10(codewords: IntArray, count: Int): String {
    var result = BigInt.ZERO
    for (i in 0 until count) {
      result = result.add(EXP900[count - i - 1].multiply(BigInt.valueOf(codewords[i].toLong())))
    }
    val resultString = result.toString()
    if (resultString[0] != '1') {
      throw FormatException.getFormatInstance()
    }
    return resultString.substring(1)
  }

  private fun format03d(value: Int): String {
    val s = value.toString()
    return if (s.length >= 3) s else "0".repeat(3 - s.length) + s
  }
}

/**
 * Minimal non-negative arbitrary-precision integer supporting only the operations needed by
 * [DecodedBitStreamParser] (replacement for java.math.BigInteger in pure-common Kotlin).
 *
 * The magnitude is stored as base-1_000_000_000 little-endian unsigned 32-bit limbs.
 */
private class BigInt private constructor(private val mag: IntArray) {

  fun add(other: BigInt): BigInt {
    val a = this.mag
    val b = other.mag
    val n = maxOf(a.size, b.size)
    val out = IntArray(n + 1)
    var carry = 0L
    for (i in 0 until n) {
      var sum = carry
      if (i < a.size) sum += a[i].toLong()
      if (i < b.size) sum += b[i].toLong()
      out[i] = (sum % BASE).toInt()
      carry = sum / BASE
    }
    out[n] = carry.toInt()
    return BigInt(trim(out))
  }

  fun multiply(other: BigInt): BigInt {
    val a = this.mag
    val b = other.mag
    if (isZeroMag(a) || isZeroMag(b)) {
      return ZERO
    }
    val out = IntArray(a.size + b.size)
    for (i in a.indices) {
      var carry = 0L
      val av = a[i].toLong()
      for (j in b.indices) {
        val cur = out[i + j].toLong() + av * b[j].toLong() + carry
        out[i + j] = (cur % BASE).toInt()
        carry = cur / BASE
      }
      var k = i + b.size
      while (carry != 0L) {
        val cur = out[k].toLong() + carry
        out[k] = (cur % BASE).toInt()
        carry = cur / BASE
        k++
      }
    }
    return BigInt(trim(out))
  }

  override fun toString(): String {
    if (isZeroMag(mag)) {
      return "0"
    }
    val sb = StringBuilder()
    sb.append(mag[mag.size - 1].toString())
    for (i in mag.size - 2 downTo 0) {
      val limb = mag[i].toString()
      sb.append("0".repeat(9 - limb.length)).append(limb)
    }
    return sb.toString()
  }

  companion object {
    private const val BASE = 1_000_000_000L

    val ZERO = BigInt(IntArray(1))
    val ONE = BigInt(intArrayOf(1))

    fun valueOf(value: Long): BigInt {
      if (value == 0L) {
        return ZERO
      }
      var v = value
      val limbs = ArrayList<Int>()
      while (v != 0L) {
        limbs.add((v % BASE).toInt())
        v /= BASE
      }
      return BigInt(limbs.toIntArray())
    }

    private fun isZeroMag(mag: IntArray): Boolean {
      for (limb in mag) {
        if (limb != 0) {
          return false
        }
      }
      return true
    }

    private fun trim(mag: IntArray): IntArray {
      var size = mag.size
      while (size > 1 && mag[size - 1] == 0) {
        size--
      }
      return if (size == mag.size) mag else mag.copyOf(size)
    }
  }
}
