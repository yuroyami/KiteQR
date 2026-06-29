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
// Ported to Kotlin for KiteQR from ZXing core/.../Encoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.aztec.encoder

import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import io.github.yuroyami.kiteqr.common.reedsolomon.GenericGF
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonEncoder
import kotlin.math.abs

/**
 * Generates Aztec 2D barcodes.
 *
 * @author Rustam Abdullaev
 */
object Encoder {

  const val DEFAULT_EC_PERCENT = 33 // default minimal percentage of error check words
  const val DEFAULT_AZTEC_LAYERS = 0
  private const val MAX_NB_BITS = 32
  private const val MAX_NB_BITS_COMPACT = 4

  private val WORD_SIZE = intArrayOf(
    4, 6, 6, 8, 8, 8, 8, 8, 8, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10,
    12, 12, 12, 12, 12, 12, 12, 12, 12, 12
  )

  /**
   * Encodes the given string content as an Aztec symbol (without ECI code)
   *
   * @param data input data string; must be encodable as ISO/IEC 8859-1 (Latin-1)
   * @return Aztec symbol matrix with metadata
   */
  fun encode(data: String): AztecCode {
    return encode(KiteCharsets.ISO_8859_1.encode(data))
  }

  /**
   * Encodes the given string content as an Aztec symbol (without ECI code)
   *
   * @param data input data string; must be encodable as ISO/IEC 8859-1 (Latin-1)
   * @param minECCPercent minimal percentage of error check words (According to ISO/IEC 24778:2008,
   *                      a minimum of 23% + 3 words is recommended)
   * @param userSpecifiedLayers if non-zero, a user-specified value for the number of layers
   * @return Aztec symbol matrix with metadata
   */
  fun encode(data: String, minECCPercent: Int, userSpecifiedLayers: Int): AztecCode {
    return encode(KiteCharsets.ISO_8859_1.encode(data), minECCPercent, userSpecifiedLayers, null)
  }

  /**
   * Encodes the given string content as an Aztec symbol
   *
   * @param data input data string
   * @param minECCPercent minimal percentage of error check words (According to ISO/IEC 24778:2008,
   *                      a minimum of 23% + 3 words is recommended)
   * @param userSpecifiedLayers if non-zero, a user-specified value for the number of layers
   * @param charset character set in which to encode string using ECI; if null, no ECI code
   *                will be inserted, and the string must be encodable as ISO/IEC 8859-1
   *                (Latin-1), the default encoding of the symbol.
   * @return Aztec symbol matrix with metadata
   */
  fun encode(data: String, minECCPercent: Int, userSpecifiedLayers: Int, charset: KiteCharset?): AztecCode {
    val bytes = (charset ?: KiteCharsets.ISO_8859_1).encode(data)
    return encode(bytes, minECCPercent, userSpecifiedLayers, charset)
  }

  /**
   * Encodes the given binary content as an Aztec symbol (without ECI code)
   *
   * @param data input data string
   * @return Aztec symbol matrix with metadata
   */
  fun encode(data: ByteArray): AztecCode {
    return encode(data, DEFAULT_EC_PERCENT, DEFAULT_AZTEC_LAYERS, null)
  }

  /**
   * Encodes the given binary content as an Aztec symbol (without ECI code)
   *
   * @param data input data string
   * @param minECCPercent minimal percentage of error check words (According to ISO/IEC 24778:2008,
   *                      a minimum of 23% + 3 words is recommended)
   * @param userSpecifiedLayers if non-zero, a user-specified value for the number of layers
   * @return Aztec symbol matrix with metadata
   */
  fun encode(data: ByteArray, minECCPercent: Int, userSpecifiedLayers: Int): AztecCode {
    return encode(data, minECCPercent, userSpecifiedLayers, null)
  }

  /**
   * Encodes the given binary content as an Aztec symbol
   *
   * @param data input data string
   * @param minECCPercent minimal percentage of error check words (According to ISO/IEC 24778:2008,
   *                      a minimum of 23% + 3 words is recommended)
   * @param userSpecifiedLayers if non-zero, a user-specified value for the number of layers
   * @param charset character set to mark using ECI; if null, no ECI code will be inserted, and the
   *                default encoding of ISO/IEC 8859-1 will be assuming by readers.
   * @return Aztec symbol matrix with metadata
   */
  fun encode(data: ByteArray, minECCPercent: Int, userSpecifiedLayers: Int, charset: KiteCharset?): AztecCode {
    // High-level encode
    val bits = HighLevelEncoder(data, charset).encode()

    // stuff bits and choose symbol size
    val eccBits = bits.getSize() * minECCPercent / 100 + 11
    val totalSizeBits = bits.getSize() + eccBits
    val compact: Boolean
    val layers: Int
    var totalBitsInLayer: Int
    var wordSize: Int
    var stuffedBits: BitArray?
    if (userSpecifiedLayers != DEFAULT_AZTEC_LAYERS) {
      compact = userSpecifiedLayers < 0
      layers = abs(userSpecifiedLayers)
      if (layers > (if (compact) MAX_NB_BITS_COMPACT else MAX_NB_BITS)) {
        throw IllegalArgumentException("Illegal value $userSpecifiedLayers for layers")
      }
      totalBitsInLayer = totalBitsInLayer(layers, compact)
      wordSize = WORD_SIZE[layers]
      val usableBitsInLayers = totalBitsInLayer - (totalBitsInLayer % wordSize)
      stuffedBits = stuffBits(bits, wordSize)
      if (stuffedBits.getSize() + eccBits > usableBitsInLayers) {
        throw IllegalArgumentException("Data to large for user specified layer")
      }
      if (compact && stuffedBits.getSize() > wordSize * 64) {
        // Compact format only allows 64 data words, though C4 can hold more words than that
        throw IllegalArgumentException("Data to large for user specified layer")
      }
    } else {
      wordSize = 0
      stuffedBits = null
      // We look at the possible table sizes in the order Compact1, Compact2, Compact3,
      // Compact4, Normal4,...  Normal(i) for i < 4 isn't typically used since Compact(i+1)
      // is the same size, but has more data.
      var c: Boolean
      var l: Int
      var i = 0
      while (true) {
        if (i > MAX_NB_BITS) {
          throw IllegalArgumentException("Data too large for an Aztec code")
        }
        c = i <= 3
        l = if (c) i + 1 else i
        totalBitsInLayer = totalBitsInLayer(l, c)
        if (totalSizeBits > totalBitsInLayer) {
          i++
          continue
        }
        // [Re]stuff the bits if this is the first opportunity, or if the
        // wordSize has changed
        if (stuffedBits == null || wordSize != WORD_SIZE[l]) {
          wordSize = WORD_SIZE[l]
          stuffedBits = stuffBits(bits, wordSize)
        }
        val usableBitsInLayers = totalBitsInLayer - (totalBitsInLayer % wordSize)
        if (c && stuffedBits.getSize() > wordSize * 64) {
          // Compact format only allows 64 data words, though C4 can hold more words than that
          i++
          continue
        }
        if (stuffedBits.getSize() + eccBits <= usableBitsInLayers) {
          break
        }
        i++
      }
      compact = c
      layers = l
    }
    val finalStuffedBits = stuffedBits!!
    val messageBits = generateCheckWords(finalStuffedBits, totalBitsInLayer, wordSize)

    // generate mode message
    val messageSizeInWords = finalStuffedBits.getSize() / wordSize
    val modeMessage = generateModeMessage(compact, layers, messageSizeInWords)

    // allocate symbol
    val baseMatrixSize = (if (compact) 11 else 14) + layers * 4 // not including alignment lines
    val alignmentMap = IntArray(baseMatrixSize)
    val matrixSize: Int
    if (compact) {
      // no alignment marks in compact mode, alignmentMap is a no-op
      matrixSize = baseMatrixSize
      for (i in alignmentMap.indices) {
        alignmentMap[i] = i
      }
    } else {
      matrixSize = baseMatrixSize + 1 + 2 * ((baseMatrixSize / 2 - 1) / 15)
      val origCenter = baseMatrixSize / 2
      val center = matrixSize / 2
      for (i in 0 until origCenter) {
        val newOffset = i + i / 15
        alignmentMap[origCenter - i - 1] = center - newOffset - 1
        alignmentMap[origCenter + i] = center + newOffset + 1
      }
    }
    val matrix = BitMatrix(matrixSize)

    // draw data bits
    run {
      var i = 0
      var rowOffset = 0
      while (i < layers) {
        val rowSize = (layers - i) * 4 + (if (compact) 9 else 12)
        for (j in 0 until rowSize) {
          val columnOffset = j * 2
          for (k in 0 until 2) {
            if (messageBits.get(rowOffset + columnOffset + k)) {
              matrix.set(alignmentMap[i * 2 + k], alignmentMap[i * 2 + j])
            }
            if (messageBits.get(rowOffset + rowSize * 2 + columnOffset + k)) {
              matrix.set(alignmentMap[i * 2 + j], alignmentMap[baseMatrixSize - 1 - i * 2 - k])
            }
            if (messageBits.get(rowOffset + rowSize * 4 + columnOffset + k)) {
              matrix.set(alignmentMap[baseMatrixSize - 1 - i * 2 - k], alignmentMap[baseMatrixSize - 1 - i * 2 - j])
            }
            if (messageBits.get(rowOffset + rowSize * 6 + columnOffset + k)) {
              matrix.set(alignmentMap[baseMatrixSize - 1 - i * 2 - j], alignmentMap[i * 2 + k])
            }
          }
        }
        rowOffset += rowSize * 8
        i++
      }
    }

    // draw mode message
    drawModeMessage(matrix, compact, matrixSize, modeMessage)

    // draw alignment marks
    if (compact) {
      drawBullsEye(matrix, matrixSize / 2, 5)
    } else {
      drawBullsEye(matrix, matrixSize / 2, 7)
      var i = 0
      var j = 0
      while (i < baseMatrixSize / 2 - 1) {
        var k = (matrixSize / 2) and 1
        while (k < matrixSize) {
          matrix.set(matrixSize / 2 - j, k)
          matrix.set(matrixSize / 2 + j, k)
          matrix.set(k, matrixSize / 2 - j)
          matrix.set(k, matrixSize / 2 + j)
          k += 2
        }
        i += 15
        j += 16
      }
    }

    val aztec = AztecCode()
    aztec.setCompact(compact)
    aztec.setSize(matrixSize)
    aztec.setLayers(layers)
    aztec.setCodeWords(messageSizeInWords)
    aztec.setMatrix(matrix)
    return aztec
  }

  private fun drawBullsEye(matrix: BitMatrix, center: Int, size: Int) {
    var i = 0
    while (i < size) {
      for (j in center - i..center + i) {
        matrix.set(j, center - i)
        matrix.set(j, center + i)
        matrix.set(center - i, j)
        matrix.set(center + i, j)
      }
      i += 2
    }
    matrix.set(center - size, center - size)
    matrix.set(center - size + 1, center - size)
    matrix.set(center - size, center - size + 1)
    matrix.set(center + size, center - size)
    matrix.set(center + size, center - size + 1)
    matrix.set(center + size, center + size - 1)
  }

  fun generateModeMessage(compact: Boolean, layers: Int, messageSizeInWords: Int): BitArray {
    var modeMessage = BitArray()
    if (compact) {
      modeMessage.appendBits(layers - 1, 2)
      modeMessage.appendBits(messageSizeInWords - 1, 6)
      modeMessage = generateCheckWords(modeMessage, 28, 4)
    } else {
      modeMessage.appendBits(layers - 1, 5)
      modeMessage.appendBits(messageSizeInWords - 1, 11)
      modeMessage = generateCheckWords(modeMessage, 40, 4)
    }
    return modeMessage
  }

  private fun drawModeMessage(matrix: BitMatrix, compact: Boolean, matrixSize: Int, modeMessage: BitArray) {
    val center = matrixSize / 2
    if (compact) {
      for (i in 0 until 7) {
        val offset = center - 3 + i
        if (modeMessage.get(i)) {
          matrix.set(offset, center - 5)
        }
        if (modeMessage.get(i + 7)) {
          matrix.set(center + 5, offset)
        }
        if (modeMessage.get(20 - i)) {
          matrix.set(offset, center + 5)
        }
        if (modeMessage.get(27 - i)) {
          matrix.set(center - 5, offset)
        }
      }
    } else {
      for (i in 0 until 10) {
        val offset = center - 5 + i + i / 5
        if (modeMessage.get(i)) {
          matrix.set(offset, center - 7)
        }
        if (modeMessage.get(i + 10)) {
          matrix.set(center + 7, offset)
        }
        if (modeMessage.get(29 - i)) {
          matrix.set(offset, center + 7)
        }
        if (modeMessage.get(39 - i)) {
          matrix.set(center - 7, offset)
        }
      }
    }
  }

  private fun generateCheckWords(bitArray: BitArray, totalBits: Int, wordSize: Int): BitArray {
    // bitArray is guaranteed to be a multiple of the wordSize, so no padding needed
    val messageSizeInWords = bitArray.getSize() / wordSize
    val rs = ReedSolomonEncoder(getGF(wordSize))
    val totalWords = totalBits / wordSize
    val messageWords = bitsToWords(bitArray, wordSize, totalWords)
    rs.encode(messageWords, totalWords - messageSizeInWords)
    val startPad = totalBits % wordSize
    val messageBits = BitArray()
    messageBits.appendBits(0, startPad)
    for (messageWord in messageWords) {
      messageBits.appendBits(messageWord, wordSize)
    }
    return messageBits
  }

  private fun bitsToWords(stuffedBits: BitArray, wordSize: Int, totalWords: Int): IntArray {
    val message = IntArray(totalWords)
    val n = stuffedBits.getSize() / wordSize
    for (i in 0 until n) {
      var value = 0
      for (j in 0 until wordSize) {
        value = value or (if (stuffedBits.get(i * wordSize + j)) (1 shl (wordSize - j - 1)) else 0)
      }
      message[i] = value
    }
    return message
  }

  private fun getGF(wordSize: Int): GenericGF {
    return when (wordSize) {
      4 -> GenericGF.AZTEC_PARAM
      6 -> GenericGF.AZTEC_DATA_6
      8 -> GenericGF.AZTEC_DATA_8
      10 -> GenericGF.AZTEC_DATA_10
      12 -> GenericGF.AZTEC_DATA_12
      else -> throw IllegalArgumentException("Unsupported word size $wordSize")
    }
  }

  fun stuffBits(bits: BitArray, wordSize: Int): BitArray {
    val out = BitArray()

    val n = bits.getSize()
    val mask = (1 shl wordSize) - 2
    var i = 0
    while (i < n) {
      var word = 0
      for (j in 0 until wordSize) {
        if (i + j >= n || bits.get(i + j)) {
          word = word or (1 shl (wordSize - 1 - j))
        }
      }
      if ((word and mask) == mask) {
        out.appendBits(word and mask, wordSize)
        i--
      } else if ((word and mask) == 0) {
        out.appendBits(word or 1, wordSize)
        i--
      } else {
        out.appendBits(word, wordSize)
      }
      i += wordSize
    }
    return out
  }

  private fun totalBitsInLayer(layers: Int, compact: Boolean): Int {
    return ((if (compact) 88 else 112) + 16 * layers) * layers
  }
}
