/*
 * Copyright 2010 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../aztec/decoder/Decoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.aztec.decoder

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.aztec.AztecDetectorResult
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.CharacterSetECI
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import io.github.yuroyami.kiteqr.common.reedsolomon.GenericGF
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonDecoder
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonException
import kotlin.math.max

/**
 * The main class which implements Aztec Code decoding -- as opposed to locating and extracting
 * the Aztec Code from an image.
 *
 */
class Decoder {

  private enum class Table {
    UPPER,
    LOWER,
    MIXED,
    DIGIT,
    PUNCT,
    BINARY
  }

  private var ddata: AztecDetectorResult? = null

  @Throws(FormatException::class)
  fun decode(detectorResult: AztecDetectorResult): DecoderResult {
    ddata = detectorResult
    val matrix = detectorResult.getBits()
    val rawbits = extractBits(matrix)
    val correctedBits = correctBits(rawbits)
    val rawBytes = convertBoolArrayToByteArray(correctedBits.correctBits)
    val result = getEncodedData(correctedBits.correctBits)
    val decoderResult =
        DecoderResult(rawBytes, result, null, "${correctedBits.ecLevel}%")
    decoderResult.setNumBits(correctedBits.correctBits.size)
    decoderResult.setErrorsCorrected(correctedBits.errorsCorrected)
    return decoderResult
  }

  // This method is used for testing the high-level encoder
  // (companion at bottom of class)

  internal class CorrectedBitsResult(
      val correctBits: BooleanArray,
      val errorsCorrected: Int,
      val ecLevel: Int
  )

  /**
   * Performs RS error correction on an array of bits.
   *
   * @return the corrected array
   * @throws FormatException if the input contains too many errors
   */
  @Throws(FormatException::class)
  private fun correctBits(rawbits: BooleanArray): CorrectedBitsResult {
    val gf: GenericGF
    val codewordSize: Int

    if (ddata!!.getNbLayers() <= 2) {
      codewordSize = 6
      gf = GenericGF.AZTEC_DATA_6
    } else if (ddata!!.getNbLayers() <= 8) {
      codewordSize = 8
      gf = GenericGF.AZTEC_DATA_8
    } else if (ddata!!.getNbLayers() <= 22) {
      codewordSize = 10
      gf = GenericGF.AZTEC_DATA_10
    } else {
      codewordSize = 12
      gf = GenericGF.AZTEC_DATA_12
    }

    val numDataCodewords = ddata!!.getNbDatablocks()
    val numCodewords = rawbits.size / codewordSize
    if (numDataCodewords < 1 || numCodewords < numDataCodewords) {
      throw FormatException.getFormatInstance()
    }
    var offset = rawbits.size % codewordSize

    val dataWords = IntArray(numCodewords)
    var i = 0
    while (i < numCodewords) {
      dataWords[i] = readCode(rawbits, offset, codewordSize)
      i++
      offset += codewordSize
    }

    var errorsCorrected = 0
    try {
      val rsDecoder = ReedSolomonDecoder(gf)
      errorsCorrected = rsDecoder.decodeWithECCount(dataWords, numCodewords - numDataCodewords)
    } catch (ex: ReedSolomonException) {
      throw FormatException.getFormatInstance(ex)
    }

    // Now perform the unstuffing operation.
    // First, count how many bits are going to be thrown out as stuffing
    val mask = (1 shl codewordSize) - 1
    var stuffedBits = 0
    for (j in 0 until numDataCodewords) {
      val dataWord = dataWords[j]
      if (dataWord == 0 || dataWord == mask) {
        throw FormatException.getFormatInstance()
      } else if (dataWord == 1 || dataWord == mask - 1) {
        stuffedBits++
      }
    }
    // Now, actually unpack the bits and remove the stuffing
    val correctedBits = BooleanArray(numDataCodewords * codewordSize - stuffedBits)
    var index = 0
    for (j in 0 until numDataCodewords) {
      val dataWord = dataWords[j]
      if (dataWord == 1 || dataWord == mask - 1) {
        // next codewordSize-1 bits are all zeros or all ones
        correctedBits.fill(dataWord > 1, index, index + codewordSize - 1)
        index += codewordSize - 1
      } else {
        for (bit in codewordSize - 1 downTo 0) {
          correctedBits[index++] = (dataWord and (1 shl bit)) != 0
        }
      }
    }

    val ecLevel = 100 * (numCodewords - numDataCodewords) / numCodewords
    return CorrectedBitsResult(correctedBits, errorsCorrected, ecLevel)
  }

  /**
   * Gets the array of bits from an Aztec Code matrix
   *
   * @return the array of bits
   */
  @Throws(FormatException::class)
  private fun extractBits(matrix: BitMatrix): BooleanArray {
    val compact = ddata!!.isCompact()
    val layers = ddata!!.getNbLayers()
    val baseMatrixSize = (if (compact) 11 else 14) + layers * 4 // not including alignment lines
    val matrixSize = if (compact) baseMatrixSize else baseMatrixSize + 1 + 2 * ((baseMatrixSize / 2 - 1) / 15)
    if (matrix.getHeight() != matrixSize || matrix.getWidth() != matrixSize) {
      // The layer count fixes the size of the matrix
      throw FormatException.getFormatInstance()
    }
    val alignmentMap = IntArray(baseMatrixSize)
    val rawbits = BooleanArray(totalBitsInLayer(layers, compact))

    if (compact) {
      for (i in alignmentMap.indices) {
        alignmentMap[i] = i
      }
    } else {
      val origCenter = baseMatrixSize / 2
      val center = matrixSize / 2
      for (i in 0 until origCenter) {
        val newOffset = i + i / 15
        alignmentMap[origCenter - i - 1] = center - newOffset - 1
        alignmentMap[origCenter + i] = center + newOffset + 1
      }
    }
    var rowOffset = 0
    for (i in 0 until layers) {
      val rowSize = (layers - i) * 4 + (if (compact) 9 else 12)
      // The top-left most point of this layer is <low, low> (not including alignment lines)
      val low = i * 2
      // The bottom-right most point of this layer is <high, high> (not including alignment lines)
      val high = baseMatrixSize - 1 - low
      // We pull bits from the two 2 x rowSize columns and two rowSize x 2 rows
      for (j in 0 until rowSize) {
        val columnOffset = j * 2
        for (k in 0 until 2) {
          // left column
          rawbits[rowOffset + columnOffset + k] =
              matrix.get(alignmentMap[low + k], alignmentMap[low + j])
          // bottom row
          rawbits[rowOffset + 2 * rowSize + columnOffset + k] =
              matrix.get(alignmentMap[low + j], alignmentMap[high - k])
          // right column
          rawbits[rowOffset + 4 * rowSize + columnOffset + k] =
              matrix.get(alignmentMap[high - k], alignmentMap[high - j])
          // top row
          rawbits[rowOffset + 6 * rowSize + columnOffset + k] =
              matrix.get(alignmentMap[high - j], alignmentMap[low + k])
        }
      }
      rowOffset += rowSize * 8
    }
    return rawbits
  }

  companion object {

    private val UPPER_TABLE = arrayOf(
        "CTRL_PS", " ", "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M", "N", "O", "P",
        "Q", "R", "S", "T", "U", "V", "W", "X", "Y", "Z", "CTRL_LL", "CTRL_ML", "CTRL_DL", "CTRL_BS"
    )

    private val LOWER_TABLE = arrayOf(
        "CTRL_PS", " ", "a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k", "l", "m", "n", "o", "p",
        "q", "r", "s", "t", "u", "v", "w", "x", "y", "z", "CTRL_US", "CTRL_ML", "CTRL_DL", "CTRL_BS"
    )

    private val MIXED_TABLE = arrayOf(
        // Java escapes "\1".."\7", "\b", "\t", "\n", "\13", "\f", "\r", "\33".."\37", and "\177".
        "CTRL_PS", " ", "\u0001", "\u0002", "\u0003", "\u0004", "\u0005", "\u0006", "\u0007", "\u0008", "\u0009", "\u000A",
        "\u000B", "\u000C", "\u000D", "\u001B", "\u001C", "\u001D", "\u001E", "\u001F", "@", "\\", "^", "_",
        "`", "|", "~", "\u007F", "CTRL_LL", "CTRL_UL", "CTRL_PL", "CTRL_BS"
    )

    private val PUNCT_TABLE = arrayOf(
        "FLG(n)", "\r", "\r\n", ". ", ", ", ": ", "!", "\"", "#", "$", "%", "&", "'", "(", ")",
        "*", "+", ",", "-", ".", "/", ":", ";", "<", "=", ">", "?", "[", "]", "{", "}", "CTRL_UL"
    )

    private val DIGIT_TABLE = arrayOf(
        "CTRL_PS", " ", "0", "1", "2", "3", "4", "5", "6", "7", "8", "9", ",", ".", "CTRL_UL", "CTRL_US"
    )

    private val DEFAULT_ENCODING: KiteCharset = KiteCharsets.ISO_8859_1

    // This method is used for testing the high-level encoder
    @Throws(FormatException::class)
    fun highLevelDecode(correctedBits: BooleanArray): String {
      return getEncodedData(correctedBits)
    }

    /**
     * Gets the string encoded in the aztec code bits
     *
     * @return the decoded string
     */
    @Throws(FormatException::class)
    private fun getEncodedData(correctedBits: BooleanArray): String {
      val endIndex = correctedBits.size
      var latchTable = Table.UPPER // table most recently latched to
      var shiftTable = Table.UPPER // table to use for the next read

      // Final decoded string result
      // (correctedBits-5) / 4 is an upper bound on the size (all-digit result)
      val result = StringBuilder(max(0, (correctedBits.size - 5) / 4))

      // Intermediary buffer of decoded bytes, which is decoded into a string and flushed
      // when character encoding changes (ECI) or input ends.
      val decodedBytes = ArrayList<Byte>()
      var encoding = DEFAULT_ENCODING

      var index = 0
      while (index < endIndex) {
        if (shiftTable == Table.BINARY) {
          if (endIndex - index < 5) {
            break
          }
          var length = readCode(correctedBits, index, 5)
          index += 5
          if (length == 0) {
            if (endIndex - index < 11) {
              break
            }
            length = readCode(correctedBits, index, 11) + 31
            index += 11
          }
          var charCount = 0
          while (charCount < length) {
            if (endIndex - index < 8) {
              index = endIndex // Force outer loop to exit
              break
            }
            val code = readCode(correctedBits, index, 8)
            decodedBytes.add(code.toByte())
            index += 8
            charCount++
          }
          // Go back to whatever mode we had been in
          shiftTable = latchTable
        } else {
          val size = if (shiftTable == Table.DIGIT) 4 else 5
          if (endIndex - index < size) {
            break
          }
          val code = readCode(correctedBits, index, size)
          index += size
          val str = getCharacter(shiftTable, code)
          if ("FLG(n)" == str) {
            if (endIndex - index < 3) {
              break
            }
            var n = readCode(correctedBits, index, 3)
            index += 3
            //  flush bytes, FLG changes state
            result.append(encoding.decode(toByteArray(decodedBytes)))
            decodedBytes.clear()
            when (n) {
              0 ->
                result.append(29.toChar()) // translate FNC1 as ASCII 29
              7 ->
                throw FormatException.getFormatInstance() // FLG(7) is reserved and illegal
              else -> {
                // ECI is decimal integer encoded as 1-6 codes in DIGIT mode
                var eci = 0
                if (endIndex - index < 4 * n) {
                  break
                }
                while (n-- > 0) {
                  val nextDigit = readCode(correctedBits, index, 4)
                  index += 4
                  if (nextDigit < 2 || nextDigit > 11) {
                    throw FormatException.getFormatInstance() // Not a decimal digit
                  }
                  eci = eci * 10 + (nextDigit - 2)
                }
                val charsetECI = CharacterSetECI.getCharacterSetECIByValue(eci)
                    ?: throw FormatException.getFormatInstance()
                encoding = charsetECI.getCharset()!!
              }
            }
            // Go back to whatever mode we had been in
            shiftTable = latchTable
          } else if (str.startsWith("CTRL_")) {
            // Table changes
            // ISO/IEC 24778:2008 prescribes ending a shift sequence in the mode from which it was invoked.
            // That's including when that mode is a shift.
            // Our test case dlusbs.png for issue #642 exercises that.
            latchTable = shiftTable // Latch the current mode, so as to return to Upper after U/S B/S
            shiftTable = getTable(str[5])
            if (str[6] == 'L') {
              latchTable = shiftTable
            }
          } else {
            // Though stored as a table of strings for convenience, codes actually represent 1 or 2 *bytes*.
            val b = KiteCharsets.US_ASCII.encode(str)
            for (bb in b) {
              decodedBytes.add(bb)
            }
            // Go back to whatever mode we had been in
            shiftTable = latchTable
          }
        }
      }
      result.append(encoding.decode(toByteArray(decodedBytes)))
      return result.toString()
    }

    /**
     * gets the table corresponding to the char passed
     */
    private fun getTable(t: Char): Table {
      return when (t) {
        'L' -> Table.LOWER
        'P' -> Table.PUNCT
        'M' -> Table.MIXED
        'D' -> Table.DIGIT
        'B' -> Table.BINARY
        'U' -> Table.UPPER
        else -> Table.UPPER
      }
    }

    /**
     * Gets the character (or string) corresponding to the passed code in the given table
     *
     * @param table the table used
     * @param code the code of the character
     */
    private fun getCharacter(table: Table, code: Int): String {
      return when (table) {
        Table.UPPER -> UPPER_TABLE[code]
        Table.LOWER -> LOWER_TABLE[code]
        Table.MIXED -> MIXED_TABLE[code]
        Table.PUNCT -> PUNCT_TABLE[code]
        Table.DIGIT -> DIGIT_TABLE[code]
        else ->
          // Should not reach here.
          throw IllegalStateException("Bad table")
      }
    }

    /**
     * Reads a code of given length and at given index in an array of bits
     */
    private fun readCode(rawbits: BooleanArray, startIndex: Int, length: Int): Int {
      var res = 0
      for (i in startIndex until startIndex + length) {
        res = res shl 1
        if (rawbits[i]) {
          res = res or 0x01
        }
      }
      return res
    }

    /**
     * Reads a code of length 8 in an array of bits, padding with zeros
     */
    private fun readByte(rawbits: BooleanArray, startIndex: Int): Byte {
      val n = rawbits.size - startIndex
      if (n >= 8) {
        return readCode(rawbits, startIndex, 8).toByte()
      }
      return (readCode(rawbits, startIndex, n) shl (8 - n)).toByte()
    }

    /**
     * Packs a bit array into bytes, most significant bit first
     */
    fun convertBoolArrayToByteArray(boolArr: BooleanArray): ByteArray {
      val byteArr = ByteArray((boolArr.size + 7) / 8)
      for (i in byteArr.indices) {
        byteArr[i] = readByte(boolArr, 8 * i)
      }
      return byteArr
    }

    private fun totalBitsInLayer(layers: Int, compact: Boolean): Int {
      return ((if (compact) 88 else 112) + 16 * layers) * layers
    }

    private fun toByteArray(list: ArrayList<Byte>): ByteArray {
      val arr = ByteArray(list.size)
      for (i in list.indices) {
        arr[i] = list[i]
      }
      return arr
    }
  }
}
