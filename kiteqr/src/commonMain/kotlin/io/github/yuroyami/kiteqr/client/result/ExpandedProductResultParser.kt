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
// Ported to Kotlin for KiteQR from ZXing core/.../ExpandedProductResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.Result

/**
 * Parses strings of digits that represent a RSS Extended code.
 *
 * @author Antonio Manuel Benjumea Conde, Servinform, S.A.
 * @author Agustín Delgado, Servinform, S.A.
 */
class ExpandedProductResultParser : ResultParser() {

    override fun parse(result: Result): ExpandedProductParsedResult? {
        val format = result.getBarcodeFormat()
        if (format != BarcodeFormat.RSS_EXPANDED) {
            // ExtendedProductParsedResult NOT created. Not a RSS Expanded barcode
            return null
        }
        val rawText = getMassagedText(result)

        var productID: String? = null
        var sscc: String? = null
        var lotNumber: String? = null
        var productionDate: String? = null
        var packagingDate: String? = null
        var bestBeforeDate: String? = null
        var expirationDate: String? = null
        var weight: String? = null
        var weightType: String? = null
        var weightIncrement: String? = null
        var price: String? = null
        var priceIncrement: String? = null
        var priceCurrency: String? = null
        val uncommonAIs = HashMap<String, String>()

        var i = 0

        while (i < rawText.length) {
            val ai = findAIvalue(i, rawText)
            if (ai == null) {
                // Error. Code doesn't match with RSS expanded pattern
                // ExtendedProductParsedResult NOT created. Not match with RSS Expanded pattern
                return null
            }
            i += ai.length + 2
            val value = findValue(i, rawText)
            i += value.length

            when (ai) {
                "00" -> sscc = value
                "01" -> productID = value
                "10" -> lotNumber = value
                "11" -> productionDate = value
                "13" -> packagingDate = value
                "15" -> bestBeforeDate = value
                "17" -> expirationDate = value
                "3100", "3101", "3102", "3103", "3104", "3105", "3106", "3107", "3108", "3109" -> {
                    weight = value
                    weightType = ExpandedProductParsedResult.KILOGRAM
                    weightIncrement = ai.substring(3)
                }
                "3200", "3201", "3202", "3203", "3204", "3205", "3206", "3207", "3208", "3209" -> {
                    weight = value
                    weightType = ExpandedProductParsedResult.POUND
                    weightIncrement = ai.substring(3)
                }
                "3920", "3921", "3922", "3923" -> {
                    price = value
                    priceIncrement = ai.substring(3)
                }
                "3930", "3931", "3932", "3933" -> {
                    if (value.length < 4) {
                        // The value must have more of 3 symbols (3 for currency and
                        // 1 at least for the price)
                        // ExtendedProductParsedResult NOT created. Not match with RSS Expanded pattern
                        return null
                    }
                    price = value.substring(3)
                    priceCurrency = value.substring(0, 3)
                    priceIncrement = ai.substring(3)
                }
                else -> {
                    // No match with common AIs
                    uncommonAIs[ai] = value
                }
            }
        }

        return ExpandedProductParsedResult(
            rawText,
            productID,
            sscc,
            lotNumber,
            productionDate,
            packagingDate,
            bestBeforeDate,
            expirationDate,
            weight,
            weightType,
            weightIncrement,
            price,
            priceIncrement,
            priceCurrency,
            uncommonAIs
        )
    }

    companion object {
        private fun findAIvalue(i: Int, rawText: String): String? {
            val c = rawText[i]
            // First character must be a open parenthesis.If not, ERROR
            if (c != '(') {
                return null
            }

            val rawTextAux: CharSequence = rawText.substring(i + 1)

            val buf = StringBuilder()
            for (index in 0 until rawTextAux.length) {
                val currentChar = rawTextAux[index]
                if (currentChar == ')') {
                    return buf.toString()
                }
                if (currentChar < '0' || currentChar > '9') {
                    return null
                }
                buf.append(currentChar)
            }
            // no closing parenthesis, so this is not a valid AI
            return null
        }

        private fun findValue(i: Int, rawText: String): String {
            val buf = StringBuilder()
            val rawTextAux = rawText.substring(i)

            for (index in 0 until rawTextAux.length) {
                val c = rawTextAux[index]
                if (c == '(') {
                    // We look for a new AI. If it doesn't exist (ERROR), we continue
                    // with the iteration
                    if (findAIvalue(index, rawTextAux) != null) {
                        break
                    }
                    buf.append('(')
                } else {
                    buf.append(c)
                }
            }
            return buf.toString()
        }
    }

}
