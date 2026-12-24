/*
 * Copyright 2014 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../VINResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.Result

/**
 * Detects a result that is likely a vehicle identification number.
 *
 */
class VINResultParser : ResultParser() {

    override fun parse(result: Result): VINParsedResult? {
        if (result.getBarcodeFormat() != BarcodeFormat.CODE_39) {
            return null
        }
        var rawText = result.getText() ?: ""
        rawText = IOQ.replace(rawText, "").javaTrim()
        if (!AZ09.matches(rawText)) {
            return null
        }
        try {
            if (!checkChecksum(rawText)) {
                return null
            }
            val wmi = rawText.substring(0, 3)
            return VINParsedResult(
                rawText,
                wmi,
                rawText.substring(3, 9),
                rawText.substring(9, 17),
                countryCode(wmi),
                rawText.substring(3, 8),
                modelYear(rawText[9], rawText[6]),
                rawText[10],
                rawText.substring(11)
            )
        } catch (iae: IllegalArgumentException) {
            return null
        }
    }

    companion object {
        private val IOQ = Regex("[IOQ]")
        private val AZ09 = Regex("[A-Z0-9]{17}")

        private fun checkChecksum(vin: CharSequence): Boolean {
            var sum = 0
            for (i in 0 until vin.length) {
                sum += vinPositionWeight(i + 1) * vinCharValue(vin[i])
            }
            val checkChar = vin[8]
            val expectedCheckChar = checkChar(sum % 11)
            return checkChar == expectedCheckChar
        }

        private fun vinCharValue(c: Char): Int {
            if (c in 'A'..'I') {
                return (c - 'A') + 1
            }
            if (c in 'J'..'R') {
                return (c - 'J') + 1
            }
            if (c in 'S'..'Z') {
                return (c - 'S') + 2
            }
            if (c in '0'..'9') {
                return c - '0'
            }
            throw IllegalArgumentException()
        }

        private fun vinPositionWeight(position: Int): Int {
            if (position in 1..7) {
                return 9 - position
            }
            if (position == 8) {
                return 10
            }
            if (position == 9) {
                return 0
            }
            if (position in 10..17) {
                return 19 - position
            }
            throw IllegalArgumentException()
        }

        private fun checkChar(remainder: Int): Char {
            if (remainder < 10) {
                return ('0'.code + remainder).toChar()
            }
            if (remainder == 10) {
                return 'X'
            }
            throw IllegalArgumentException()
        }

        /**
         * The letter in position 10 repeats every 30 years. Position 7 tells the two cycles apart (49 CFR 565.15):
         * a digit stands for 1980 to 2009, a letter for 2010 to 2039.
         */
        private fun modelYear(c: Char, position7: Char): Int {
            val year = modelYear(c)
            // The rule is North American. The digits (2001 to 2009) stay as they are, because VINs from elsewhere
            // can have a letter in position 7.
            return if (position7 in 'A'..'Z' && year in 1984..2000) year + 30 else year
        }

        private fun modelYear(c: Char): Int {
            if (c in 'E'..'H') {
                return (c - 'E') + 1984
            }
            if (c in 'J'..'N') {
                return (c - 'J') + 1988
            }
            if (c == 'P') {
                return 1993
            }
            if (c in 'R'..'T') {
                return (c - 'R') + 1994
            }
            if (c in 'V'..'Y') {
                return (c - 'V') + 1997
            }
            if (c in '1'..'9') {
                return (c - '1') + 2001
            }
            if (c in 'A'..'D') {
                return (c - 'A') + 2010
            }
            throw IllegalArgumentException()
        }

        private fun countryCode(wmi: CharSequence): String? {
            val c1 = wmi[0]
            val c2 = wmi[1]
            when (c1) {
                '1', '4', '5' -> return "US"
                '2' -> return "CA"
                '3' -> if (c2 in 'A'..'W') {
                    return "MX"
                }
                '9' -> if ((c2 in 'A'..'E') || (c2 in '3'..'9')) {
                    return "BR"
                }
                'J' -> if (c2 in 'A'..'T') {
                    return "JP"
                }
                'K' -> if (c2 in 'L'..'R') {
                    return "KR"
                }
                'L' -> return "CN"
                'M' -> if (c2 in 'A'..'E') {
                    return "IN"
                }
                'S' -> {
                    if (c2 in 'A'..'M') {
                        return "GB"
                    }
                    if (c2 in 'N'..'T') {
                        return "DE"
                    }
                }
                'V' -> {
                    if (c2 in 'F'..'R') {
                        return "FR"
                    }
                    if (c2 in 'S'..'W') {
                        return "ES"
                    }
                }
                'W' -> return "DE"
                'X' -> if (c2 == '0' || (c2 in '3'..'9')) {
                    return "RU"
                }
                'Z' -> if (c2 in 'A'..'R') {
                    return "IT"
                }
            }
            return null
        }
    }

}
