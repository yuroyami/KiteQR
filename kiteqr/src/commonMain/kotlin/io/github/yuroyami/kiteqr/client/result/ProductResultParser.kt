/*
 * Copyright 2007 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../ProductResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.Result

/**
 * Parses strings of digits that represent a UPC code.
 *
 * @author dswitkin@google.com (Daniel Switkin)
 */
class ProductResultParser : ResultParser() {

    // Treat all UPC and EAN variants as UPCs, in the sense that they are all product barcodes.
    override fun parse(result: Result): ProductParsedResult? {
        val format = result.getBarcodeFormat()
        if (!(format == BarcodeFormat.UPC_A || format == BarcodeFormat.UPC_E ||
                format == BarcodeFormat.EAN_8 || format == BarcodeFormat.EAN_13)
        ) {
            return null
        }
        val rawText = getMassagedText(result)
        if (!isStringOfDigits(rawText, rawText.length)) {
            return null
        }
        // Not actually checking the checksum again here

        val normalizedProductID: String
        // Expand UPC-E for purposes of searching
        if (format == BarcodeFormat.UPC_E && rawText.length == 8) {
            normalizedProductID = convertUPCEtoUPCA(rawText)
        } else {
            normalizedProductID = rawText
        }

        return ProductParsedResult(rawText, normalizedProductID)
    }

    companion object {
        // Inlined from ZXing oned.UPCEReader.convertUPCEtoUPCA, since the oned package
        // is not (yet) part of the KiteQR port. Algorithm unchanged.
        private fun convertUPCEtoUPCA(upce: String): String {
            val upceChars = CharArray(6)
            upce.toCharArray(upceChars, 0, 1, 7)
            val result = StringBuilder(12)
            result.append(upce[0])
            val lastChar = upceChars[5]
            when (lastChar) {
                '0', '1', '2' -> {
                    result.appendRange(upceChars, 0, 2)
                    result.append(lastChar)
                    result.append("0000")
                    result.appendRange(upceChars, 2, 5)
                }
                '3' -> {
                    result.appendRange(upceChars, 0, 3)
                    result.append("00000")
                    result.appendRange(upceChars, 3, 5)
                }
                '4' -> {
                    result.appendRange(upceChars, 0, 4)
                    result.append("00000")
                    result.append(upceChars[4])
                }
                else -> {
                    result.appendRange(upceChars, 0, 5)
                    result.append("0000")
                    result.append(lastChar)
                }
            }
            // Only append check digit in conversion if supplied
            if (upce.length >= 8) {
                result.append(upce[7])
            }
            return result.toString()
        }
    }

}
