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
// Ported to Kotlin for KiteQR from ZXing core/.../maxicode/decoder/Decoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.maxicode.decoder

import io.github.yuroyami.kiteqr.ChecksumException
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.common.reedsolomon.GenericGF
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonDecoder
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonException

/**
 * The main class which implements MaxiCode decoding -- as opposed to locating and extracting
 * the MaxiCode from an image.
 *
 * @author Manuel Kasten
 */
class Decoder {

  private val rsDecoder: ReedSolomonDecoder = ReedSolomonDecoder(GenericGF.MAXICODE_FIELD_64)

  fun decode(bits: BitMatrix): DecoderResult {
    return decode(bits, null)
  }

  fun decode(bits: BitMatrix, hints: Map<DecodeHintType, *>?): DecoderResult {
    val parser = BitMatrixParser(bits)
    val codewords = parser.readCodewords()

    var errorsCorrected = correctErrors(codewords, 0, 10, 10, ALL)
    val mode = codewords[0].toInt() and 0x0F
    val datawords: ByteArray
    when (mode) {
      2, 3, 4 -> {
        errorsCorrected += correctErrors(codewords, 20, 84, 40, EVEN)
        errorsCorrected += correctErrors(codewords, 20, 84, 40, ODD)
        datawords = ByteArray(94)
      }
      5 -> {
        errorsCorrected += correctErrors(codewords, 20, 68, 56, EVEN)
        errorsCorrected += correctErrors(codewords, 20, 68, 56, ODD)
        datawords = ByteArray(78)
      }
      else -> {
        throw FormatException.getFormatInstance()
      }
    }

    codewords.copyInto(datawords, 0, 0, 10)
    codewords.copyInto(datawords, 10, 20, 20 + (datawords.size - 10))

    val result = DecodedBitStreamParser.decode(datawords, mode)
    result.setErrorsCorrected(errorsCorrected)
    return result
  }

  private fun correctErrors(
    codewordBytes: ByteArray,
    start: Int,
    dataCodewords: Int,
    ecCodewords: Int,
    mode: Int,
  ): Int {
    val codewords = dataCodewords + ecCodewords

    // in EVEN or ODD mode only half the codewords
    val divisor = if (mode == ALL) 1 else 2

    // First read into an array of ints
    val codewordsInts = IntArray(codewords / divisor)
    for (i in 0 until codewords) {
      if ((mode == ALL) || (i % 2 == (mode - 1))) {
        codewordsInts[i / divisor] = codewordBytes[i + start].toInt() and 0xFF
      }
    }
    var errorsCorrected = 0
    try {
      errorsCorrected = rsDecoder.decodeWithECCount(codewordsInts, ecCodewords / divisor)
    } catch (ignored: ReedSolomonException) {
      throw ChecksumException.getChecksumInstance()
    }
    // Copy back into array of bytes -- only need to worry about the bytes that were data
    // We don't care about errors in the error-correction codewords
    for (i in 0 until dataCodewords) {
      if ((mode == ALL) || (i % 2 == (mode - 1))) {
        codewordBytes[i + start] = codewordsInts[i / divisor].toByte()
      }
    }
    return errorsCorrected
  }

  companion object {
    private const val ALL = 0
    private const val EVEN = 1
    private const val ODD = 2
  }
}
