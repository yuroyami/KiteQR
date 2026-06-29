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
// Ported to Kotlin for KiteQR from ZXing core/.../PDF417CodewordDecoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.decoder

import io.github.yuroyami.kiteqr.common.detector.MathUtils
import io.github.yuroyami.kiteqr.pdf417.PDF417Common

/**
 * @author Guenther Grau
 * @author creatale GmbH (christoph.schulz@creatale.de)
 */
internal object PDF417CodewordDecoder {

  private val RATIOS_TABLE: Array<FloatArray> =
    Array(PDF417Common.SYMBOL_TABLE.size) { FloatArray(PDF417Common.BARS_IN_MODULE) }

  init {
    // Pre-computes the symbol ratio table.
    for (i in PDF417Common.SYMBOL_TABLE.indices) {
      var currentSymbol = PDF417Common.SYMBOL_TABLE[i]
      var currentBit = currentSymbol and 0x1
      for (j in 0 until PDF417Common.BARS_IN_MODULE) {
        var size = 0.0f
        while ((currentSymbol and 0x1) == currentBit) {
          size += 1.0f
          currentSymbol = currentSymbol shr 1
        }
        currentBit = currentSymbol and 0x1
        RATIOS_TABLE[i][PDF417Common.BARS_IN_MODULE - j - 1] = size / PDF417Common.MODULES_IN_CODEWORD
      }
    }
  }

  fun getDecodedValue(moduleBitCount: IntArray): Int {
    val decodedValue = getDecodedCodewordValue(sampleBitCounts(moduleBitCount))
    if (decodedValue != -1) {
      return decodedValue
    }
    return getClosestDecodedValue(moduleBitCount)
  }

  private fun sampleBitCounts(moduleBitCount: IntArray): IntArray {
    val bitCountSum = MathUtils.sum(moduleBitCount).toFloat()
    val result = IntArray(PDF417Common.BARS_IN_MODULE)
    var bitCountIndex = 0
    var sumPreviousBits = 0
    for (i in 0 until PDF417Common.MODULES_IN_CODEWORD) {
      val sampleIndex =
        bitCountSum / (2 * PDF417Common.MODULES_IN_CODEWORD) +
          (i * bitCountSum) / PDF417Common.MODULES_IN_CODEWORD
      if (sumPreviousBits + moduleBitCount[bitCountIndex] <= sampleIndex) {
        sumPreviousBits += moduleBitCount[bitCountIndex]
        bitCountIndex++
      }
      result[bitCountIndex]++
    }
    return result
  }

  private fun getDecodedCodewordValue(moduleBitCount: IntArray): Int {
    val decodedValue = getBitValue(moduleBitCount)
    return if (PDF417Common.getCodeword(decodedValue) == -1) -1 else decodedValue
  }

  private fun getBitValue(moduleBitCount: IntArray): Int {
    var result: Long = 0
    for (i in moduleBitCount.indices) {
      for (bit in 0 until moduleBitCount[i]) {
        result = (result shl 1) or (if (i % 2 == 0) 1L else 0L)
      }
    }
    return result.toInt()
  }

  private fun getClosestDecodedValue(moduleBitCount: IntArray): Int {
    val bitCountSum = MathUtils.sum(moduleBitCount)
    val bitCountRatios = FloatArray(PDF417Common.BARS_IN_MODULE)
    if (bitCountSum > 1) {
      for (i in bitCountRatios.indices) {
        bitCountRatios[i] = moduleBitCount[i] / bitCountSum.toFloat()
      }
    }
    var bestMatchError = Float.MAX_VALUE
    var bestMatch = -1
    for (j in RATIOS_TABLE.indices) {
      var error = 0.0f
      val ratioTableRow = RATIOS_TABLE[j]
      for (k in 0 until PDF417Common.BARS_IN_MODULE) {
        val diff = ratioTableRow[k] - bitCountRatios[k]
        error += diff * diff
        if (error >= bestMatchError) {
          break
        }
      }
      if (error < bestMatchError) {
        bestMatchError = error
        bestMatch = PDF417Common.SYMBOL_TABLE[j]
      }
    }
    return bestMatch
  }

}
