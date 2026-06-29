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
// Ported to Kotlin for KiteQR from ZXing core/.../UPCEANExtension5Support.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitArray

/**
 * @see UPCEANExtension2Support
 */
internal class UPCEANExtension5Support {

    private val decodeMiddleCounters = IntArray(4)
    private val decodeRowStringBuffer = StringBuilder()

    fun decodeRow(rowNumber: Int, row: BitArray, extensionStartRange: IntArray): Result {

        val result = decodeRowStringBuffer
        result.setLength(0)
        val end = decodeMiddle(row, extensionStartRange, result)

        val resultString = result.toString()
        val extensionData = parseExtensionString(resultString)

        val extensionResult = Result(
            resultString,
            null,
            arrayOf(
                ResultPoint((extensionStartRange[0] + extensionStartRange[1]) / 2.0f, rowNumber.toFloat()),
                ResultPoint(end.toFloat(), rowNumber.toFloat())
            ),
            BarcodeFormat.UPC_EAN_EXTENSION
        )
        if (extensionData != null) {
            extensionResult.putAllMetadata(extensionData)
        }
        return extensionResult
    }

    private fun decodeMiddle(row: BitArray, startRange: IntArray, resultString: StringBuilder): Int {
        val counters = decodeMiddleCounters
        counters[0] = 0
        counters[1] = 0
        counters[2] = 0
        counters[3] = 0
        val end = row.getSize()
        var rowOffset = startRange[1]

        var lgPatternFound = 0

        var x = 0
        while (x < 5 && rowOffset < end) {
            val bestMatch = UPCEANReader.decodeDigit(row, counters, rowOffset, UPCEANReader.L_AND_G_PATTERNS)
            resultString.append(('0'.code + bestMatch % 10).toChar())
            for (counter in counters) {
                rowOffset += counter
            }
            if (bestMatch >= 10) {
                lgPatternFound = lgPatternFound or (1 shl (4 - x))
            }
            if (x != 4) {
                // Read off separator if not last
                rowOffset = row.getNextSet(rowOffset)
                rowOffset = row.getNextUnset(rowOffset)
            }
            x++
        }

        if (resultString.length != 5) {
            throw NotFoundException.getNotFoundInstance()
        }

        val checkDigit = determineCheckDigit(lgPatternFound)
        if (extensionChecksum(resultString.toString()) != checkDigit) {
            throw NotFoundException.getNotFoundInstance()
        }

        return rowOffset
    }

    companion object {

        private val CHECK_DIGIT_ENCODINGS = intArrayOf(
            0x18, 0x14, 0x12, 0x11, 0x0C, 0x06, 0x03, 0x0A, 0x09, 0x05
        )

        private fun extensionChecksum(s: CharSequence): Int {
            val length = s.length
            var sum = 0
            var i = length - 2
            while (i >= 0) {
                sum += s[i].code - '0'.code
                i -= 2
            }
            sum *= 3
            i = length - 1
            while (i >= 0) {
                sum += s[i].code - '0'.code
                i -= 2
            }
            sum *= 3
            return sum % 10
        }

        private fun determineCheckDigit(lgPatternFound: Int): Int {
            for (d in 0 until 10) {
                if (lgPatternFound == CHECK_DIGIT_ENCODINGS[d]) {
                    return d
                }
            }
            throw NotFoundException.getNotFoundInstance()
        }

        /**
         * @param raw raw content of extension
         * @return formatted interpretation of raw content as a [Map] mapping
         *  one [ResultMetadataType] to appropriate value, or `null` if not known
         */
        private fun parseExtensionString(raw: String): MutableMap<ResultMetadataType, Any>? {
            if (raw.length != 5) {
                return null
            }
            val value = parseExtension5String(raw) ?: return null
            val result = HashMap<ResultMetadataType, Any>()
            result[ResultMetadataType.SUGGESTED_PRICE] = value
            return result
        }

        private fun parseExtension5String(raw: String): String? {
            val currency: String
            when (raw[0]) {
                '0' -> currency = "£"
                '5' -> currency = "$"
                '9' -> {
                    // Reference: http://www.jollytech.com
                    when (raw) {
                        "90000" ->
                            // No suggested retail price
                            return null
                        "99991" ->
                            // Complementary
                            return "0.00"
                        "99990" ->
                            return "Used"
                    }
                    // Otherwise... unknown currency?
                    currency = ""
                }
                else -> currency = ""
            }
            val rawAmount = raw.substring(1).toInt()
            val unitsString = (rawAmount / 100).toString()
            val hundredths = rawAmount % 100
            val hundredthsString = if (hundredths < 10) "0" + hundredths else hundredths.toString()
            return currency + unitsString + '.' + hundredthsString
        }
    }
}
