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

/*
 * These authors would like to acknowledge the Spanish Ministry of Industry,
 * Tourism and Trade, for the support in the project TSI020301-2008-2
 * "PIRAmIDE: Personalizable Interactions with Resources on AmI-enabled
 * Mobile Dynamic Environments", led by Treelogic
 * ( http://www.treelogic.com/ ):
 *
 *   http://www.piramidepse.com/
 */

// Ported to Kotlin for KiteQR from ZXing core/.../GeneralAppIdDecoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded.decoders

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.common.BitArray

internal class GeneralAppIdDecoder internal constructor(private val information: BitArray) {

  private val current = CurrentParsingState()
  private val buffer = StringBuilder()

  @Throws(NotFoundException::class, FormatException::class)
  fun decodeAllCodes(buff: StringBuilder, initialPosition: Int): String {
    return decodeAllCodes(buff, initialPosition, null)
  }

  /** Appends the fields that follow [previous], a value without its own AI. */
  @Throws(NotFoundException::class, FormatException::class)
  fun decodeAllCodesAfter(buff: StringBuilder, previous: DecodedInformation): String {
    val remaining = if (previous.isRemaining()) previous.getRemainingValue().toString() else null
    return decodeAllCodes(buff, previous.getNewPosition(), remaining)
  }

  private fun decodeAllCodes(buff: StringBuilder, initialPosition: Int, initialRemaining: String?): String {
    var currentPosition = initialPosition
    var remaining = initialRemaining
    do {
      val info = this.decodeGeneralPurposeField(currentPosition, remaining)
      val parsedFields = FieldParser.parseFieldsInGeneralPurpose(info.getNewString())
      if (parsedFields != null) {
        buff.append(parsedFields)
      }
      remaining = if (info.isRemaining()) {
        info.getRemainingValue().toString()
      } else {
        null
      }

      if (currentPosition == info.getNewPosition()) { // No step forward!
        break
      }
      currentPosition = info.getNewPosition()
    } while (true)

    return buff.toString()
  }

  private fun isStillNumeric(pos: Int): Boolean {
    // It's numeric if it still has 7 positions
    // and one of the first 4 bits is "1".
    if (pos + 7 > this.information.getSize()) {
      return pos + 4 <= this.information.getSize()
    }

    for (i in pos until pos + 3) {
      if (this.information.get(i)) {
        return true
      }
    }

    return this.information.get(pos + 3)
  }

  @Throws(FormatException::class)
  private fun decodeNumeric(pos: Int): DecodedNumeric {
    if (pos + 7 > this.information.getSize()) {
      val numeric = extractNumericValueFromBitArray(pos, 4)
      if (numeric == 0) {
        return DecodedNumeric(this.information.getSize(), DecodedNumeric.FNC1, DecodedNumeric.FNC1)
      }
      return DecodedNumeric(this.information.getSize(), numeric - 1, DecodedNumeric.FNC1)
    }
    val numeric = extractNumericValueFromBitArray(pos, 7)

    val digit1 = (numeric - 8) / 11
    val digit2 = (numeric - 8) % 11

    return DecodedNumeric(pos + 7, digit1, digit2)
  }

  fun extractNumericValueFromBitArray(pos: Int, bits: Int): Int {
    return extractNumericValueFromBitArray(this.information, pos, bits)
  }

  @Throws(FormatException::class)
  fun decodeGeneralPurposeField(pos: Int, remaining: String?): DecodedInformation {
    this.buffer.setLength(0)

    if (remaining != null) {
      this.buffer.append(remaining)
    }

    this.current.setPosition(pos)

    val lastDecoded = parseBlocks()
    if (lastDecoded != null && lastDecoded.isRemaining()) {
      return DecodedInformation(this.current.getPosition(),
        this.buffer.toString(), lastDecoded.getRemainingValue())
    }
    return DecodedInformation(this.current.getPosition(), this.buffer.toString())
  }

  @Throws(FormatException::class)
  private fun parseBlocks(): DecodedInformation? {
    var isFinished: Boolean
    var result: BlockParsedResult
    do {
      val initialPosition = current.getPosition()

      if (current.isAlpha()) {
        result = parseAlphaBlock()
        isFinished = result.isFinished()
      } else if (current.isIsoIec646()) {
        result = parseIsoIec646Block()
        isFinished = result.isFinished()
      } else { // it must be numeric
        result = parseNumericBlock()
        isFinished = result.isFinished()
      }

      val positionChanged = initialPosition != current.getPosition()
      if (!positionChanged && !isFinished) {
        break
      }
    } while (!isFinished)

    return result.getDecodedInformation()
  }

  @Throws(FormatException::class)
  private fun parseNumericBlock(): BlockParsedResult {
    while (isStillNumeric(current.getPosition())) {
      val numeric = decodeNumeric(current.getPosition())
      current.setPosition(numeric.getNewPosition())

      if (numeric.isFirstDigitFNC1()) {
        val information: DecodedInformation = if (numeric.isSecondDigitFNC1()) {
          DecodedInformation(current.getPosition(), buffer.toString())
        } else {
          DecodedInformation(current.getPosition(), buffer.toString(), numeric.getSecondDigit())
        }
        return BlockParsedResult(information, true)
      }
      buffer.append(numeric.getFirstDigit())

      if (numeric.isSecondDigitFNC1()) {
        val information = DecodedInformation(current.getPosition(), buffer.toString())
        return BlockParsedResult(information, true)
      }
      buffer.append(numeric.getSecondDigit())
    }

    if (isNumericToAlphaNumericLatch(current.getPosition())) {
      current.setAlpha()
      current.incrementPosition(4)
    }
    return BlockParsedResult()
  }

  @Throws(FormatException::class)
  private fun parseIsoIec646Block(): BlockParsedResult {
    while (isStillIsoIec646(current.getPosition())) {
      val iso = decodeIsoIec646(current.getPosition())
      current.setPosition(iso.getNewPosition())

      if (iso.isFNC1()) {
        latchToNumericAfterFNC1()
        val information = DecodedInformation(current.getPosition(), buffer.toString())
        return BlockParsedResult(information, true)
      }
      buffer.append(iso.getValue())
    }

    if (isAlphaOr646ToNumericLatch(current.getPosition())) {
      current.incrementPosition(3)
      current.setNumeric()
    } else if (isAlphaTo646ToAlphaLatch(current.getPosition())) {
      if (current.getPosition() + 5 < this.information.getSize()) {
        current.incrementPosition(5)
      } else {
        current.setPosition(this.information.getSize())
      }

      current.setAlpha()
    }
    return BlockParsedResult()
  }

  private fun parseAlphaBlock(): BlockParsedResult {
    while (isStillAlpha(current.getPosition())) {
      val alpha = decodeAlphanumeric(current.getPosition())
      current.setPosition(alpha.getNewPosition())

      if (alpha.isFNC1()) {
        latchToNumericAfterFNC1()
        val information = DecodedInformation(current.getPosition(), buffer.toString())
        return BlockParsedResult(information, true) //end of the char block
      }

      buffer.append(alpha.getValue())
    }

    if (isAlphaOr646ToNumericLatch(current.getPosition())) {
      current.incrementPosition(3)
      current.setNumeric()
    } else if (isAlphaTo646ToAlphaLatch(current.getPosition())) {
      if (current.getPosition() + 5 < this.information.getSize()) {
        current.incrementPosition(5)
      } else {
        current.setPosition(this.information.getSize())
      }

      current.setIsoIec646()
    }
    return BlockParsedResult()
  }

  /**
   * FNC1 in the alphanumeric and ISO 646 modes also switches to numeric mode (ISO/IEC 24724, 7.2.5.5.2 and 7.2.5.5.3).
   * Some encoders write a numeric latch ("000") after it anyway. It is skipped: the next field starts with a digit, so
   * its first four bits cannot all be zero.
   */
  private fun latchToNumericAfterFNC1() {
    current.setNumeric()
    val pos = current.getPosition()
    if (pos + 4 <= this.information.getSize() && extractNumericValueFromBitArray(pos, 4) == 0) {
      current.incrementPosition(3)
    }
  }

  private fun isStillIsoIec646(pos: Int): Boolean {
    if (pos + 5 > this.information.getSize()) {
      return false
    }

    val fiveBitValue = extractNumericValueFromBitArray(pos, 5)
    if (fiveBitValue >= 5 && fiveBitValue < 16) {
      return true
    }

    if (pos + 7 > this.information.getSize()) {
      return false
    }

    val sevenBitValue = extractNumericValueFromBitArray(pos, 7)
    if (sevenBitValue >= 64 && sevenBitValue < 116) {
      return true
    }

    if (pos + 8 > this.information.getSize()) {
      return false
    }

    val eightBitValue = extractNumericValueFromBitArray(pos, 8)
    return eightBitValue >= 232 && eightBitValue < 253

  }

  @Throws(FormatException::class)
  private fun decodeIsoIec646(pos: Int): DecodedChar {
    val fiveBitValue = extractNumericValueFromBitArray(pos, 5)
    if (fiveBitValue == 15) {
      return DecodedChar(pos + 5, DecodedChar.FNC1)
    }

    if (fiveBitValue >= 5 && fiveBitValue < 15) {
      return DecodedChar(pos + 5, ('0'.code + fiveBitValue - 5).toChar())
    }

    val sevenBitValue = extractNumericValueFromBitArray(pos, 7)

    if (sevenBitValue >= 64 && sevenBitValue < 90) {
      return DecodedChar(pos + 7, (sevenBitValue + 1).toChar())
    }

    if (sevenBitValue >= 90 && sevenBitValue < 116) {
      return DecodedChar(pos + 7, (sevenBitValue + 7).toChar())
    }

    val eightBitValue = extractNumericValueFromBitArray(pos, 8)
    val c: Char
    when (eightBitValue) {
      232 -> c = '!'
      233 -> c = '"'
      234 -> c = '%'
      235 -> c = '&'
      236 -> c = '\''
      237 -> c = '('
      238 -> c = ')'
      239 -> c = '*'
      240 -> c = '+'
      241 -> c = ','
      242 -> c = '-'
      243 -> c = '.'
      244 -> c = '/'
      245 -> c = ':'
      246 -> c = ';'
      247 -> c = '<'
      248 -> c = '='
      249 -> c = '>'
      250 -> c = '?'
      251 -> c = '_'
      252 -> c = ' '
      else -> throw FormatException.getFormatInstance()
    }
    return DecodedChar(pos + 8, c)
  }

  private fun isStillAlpha(pos: Int): Boolean {
    if (pos + 5 > this.information.getSize()) {
      return false
    }

    // We now check if it's a valid 5-bit value (0..9 and FNC1)
    val fiveBitValue = extractNumericValueFromBitArray(pos, 5)
    if (fiveBitValue >= 5 && fiveBitValue < 16) {
      return true
    }

    if (pos + 6 > this.information.getSize()) {
      return false
    }

    val sixBitValue = extractNumericValueFromBitArray(pos, 6)
    return sixBitValue >= 16 && sixBitValue < 63 // 63 not included
  }

  private fun decodeAlphanumeric(pos: Int): DecodedChar {
    val fiveBitValue = extractNumericValueFromBitArray(pos, 5)
    if (fiveBitValue == 15) {
      return DecodedChar(pos + 5, DecodedChar.FNC1)
    }

    if (fiveBitValue >= 5 && fiveBitValue < 15) {
      return DecodedChar(pos + 5, ('0'.code + fiveBitValue - 5).toChar())
    }

    val sixBitValue = extractNumericValueFromBitArray(pos, 6)

    if (sixBitValue >= 32 && sixBitValue < 58) {
      return DecodedChar(pos + 6, (sixBitValue + 33).toChar())
    }

    val c: Char
    when (sixBitValue) {
      58 -> c = '*'
      59 -> c = ','
      60 -> c = '-'
      61 -> c = '.'
      62 -> c = '/'
      else -> throw IllegalStateException("Decoding invalid alphanumeric value: $sixBitValue")
    }
    return DecodedChar(pos + 6, c)
  }

  private fun isAlphaTo646ToAlphaLatch(pos: Int): Boolean {
    if (pos + 1 > this.information.getSize()) {
      return false
    }

    var i = 0
    while (i < 5 && i + pos < this.information.getSize()) {
      if (i == 2) {
        if (!this.information.get(pos + 2)) {
          return false
        }
      } else if (this.information.get(pos + i)) {
        return false
      }
      ++i
    }

    return true
  }

  private fun isAlphaOr646ToNumericLatch(pos: Int): Boolean {
    // Next is alphanumeric if there are 3 positions and they are all zeros
    if (pos + 3 > this.information.getSize()) {
      return false
    }

    for (i in pos until pos + 3) {
      if (this.information.get(i)) {
        return false
      }
    }
    return true
  }

  private fun isNumericToAlphaNumericLatch(pos: Int): Boolean {
    // Next is alphanumeric if there are 4 positions and they are all zeros, or
    // if there is a subset of this just before the end of the symbol
    if (pos + 1 > this.information.getSize()) {
      return false
    }

    var i = 0
    while (i < 4 && i + pos < this.information.getSize()) {
      if (this.information.get(pos + i)) {
        return false
      }
      ++i
    }
    return true
  }

  companion object {
    fun extractNumericValueFromBitArray(information: BitArray, pos: Int, bits: Int): Int {
      var value = 0
      for (i in 0 until bits) {
        if (information.get(pos + i)) {
          value = value or (1 shl (bits - i - 1))
        }
      }

      return value
    }
  }
}
