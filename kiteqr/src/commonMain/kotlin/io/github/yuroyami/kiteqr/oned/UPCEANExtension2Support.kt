/*
 * Copyright (C) 2012 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../UPCEANExtension2Support.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitArray

/**
 * @see UPCEANExtension5Support
 */
internal class UPCEANExtension2Support {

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

        var checkParity = 0

        var x = 0
        while (x < 2 && rowOffset < end) {
            val bestMatch = UPCEANReader.decodeDigit(row, counters, rowOffset, UPCEANReader.L_AND_G_PATTERNS)
            resultString.append(('0'.code + bestMatch % 10).toChar())
            for (counter in counters) {
                rowOffset += counter
            }
            if (bestMatch >= 10) {
                checkParity = checkParity or (1 shl (1 - x))
            }
            if (x != 1) {
                // Read off separator if not last
                rowOffset = row.getNextSet(rowOffset)
                rowOffset = row.getNextUnset(rowOffset)
            }
            x++
        }

        if (resultString.length != 2) {
            throw NotFoundException.getNotFoundInstance()
        }

        if (resultString.toString().toInt() % 4 != checkParity) {
            throw NotFoundException.getNotFoundInstance()
        }

        return rowOffset
    }

    companion object {

        /**
         * @param raw raw content of extension
         * @return formatted interpretation of raw content as a [Map] mapping
         *  one [ResultMetadataType] to appropriate value, or `null` if not known
         */
        private fun parseExtensionString(raw: String): MutableMap<ResultMetadataType, Any>? {
            if (raw.length != 2) {
                return null
            }
            val result = HashMap<ResultMetadataType, Any>()
            result[ResultMetadataType.ISSUE_NUMBER] = raw.toInt()
            return result
        }
    }
}
