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
// Ported to Kotlin for KiteQR from ZXing core/.../ResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets

/**
 * Abstract class representing the result of decoding a barcode, as more than
 * a String -- as some type of structured data. This might be a subclass which represents
 * a URL, or an e-mail address. [parseResult] will turn a raw
 * decoded string into the most appropriate type of structured representation.
 *
 * Thanks to Jeff Griffin for proposing rewrite of these classes that relies less
 * on exception-based mechanisms during parsing.
 *
 */
abstract class ResultParser {

    /**
     * Attempts to parse the raw [Result]'s contents as a particular type
     * of information (email, URL, etc.) and return a [ParsedResult] encapsulating
     * the result of parsing.
     *
     * @param theResult the raw [Result] to parse
     * @return [ParsedResult] encapsulating the parsing result
     */
    abstract fun parse(theResult: Result): ParsedResult?

    companion object {

        // Lazy, because creating the subclasses while this class is being initialised can deadlock with a thread that
        // is initialising one of them.
        private val PARSERS: Array<ResultParser> by lazy {
            arrayOf(
                BookmarkDoCoMoResultParser(),
                AddressBookDoCoMoResultParser(),
                EmailDoCoMoResultParser(),
                VCardResultParser(),
                BizcardResultParser(),
                VEventResultParser(),
                AddressBookAUResultParser(),
                EmailAddressResultParser(),
                SMTPResultParser(),
                TelResultParser(),
                SMSMMSResultParser(),
                SMSTOMMSTOResultParser(),
                GeoResultParser(),
                WifiResultParser(),
                URLTOResultParser(),
                URIResultParser(),
                ISBNResultParser(),
                ProductResultParser(),
                ExpandedProductResultParser(),
                VINResultParser(),
            )
        }

        private val DIGITS = Regex("\\d+")
        private val AMPERSAND = Regex("&")
        private val EQUALS = Regex("=")
        private const val BYTE_ORDER_MARK = "\uFEFF"

        val EMPTY_STR_ARRAY: Array<String?> = arrayOfNulls(0)

        fun getMassagedText(result: Result): String {
            var text = result.getText() ?: ""
            if (text.startsWith(BYTE_ORDER_MARK)) {
                text = text.substring(1)
            }
            return text
        }

        fun parseResult(theResult: Result): ParsedResult {
            for (parser in PARSERS) {
                val result = parser.parse(theResult)
                if (result != null) {
                    return result
                }
            }
            return TextParsedResult(theResult.getText(), null)
        }

        fun maybeAppend(value: String?, result: StringBuilder) {
            if (value != null) {
                result.append('\n')
                result.append(value)
            }
        }

        fun maybeAppend(value: Array<String?>?, result: StringBuilder) {
            if (value != null) {
                for (s in value) {
                    result.append('\n')
                    result.append(s)
                }
            }
        }

        fun maybeWrap(value: String?): Array<String?>? {
            return if (value == null) null else arrayOf(value)
        }

        fun unescapeBackslash(escaped: String): String {
            val backslash = escaped.indexOf('\\')
            if (backslash < 0) {
                return escaped
            }
            val max = escaped.length
            val unescaped = StringBuilder(max - 1)
            unescaped.appendRange(escaped.toCharArray(), 0, backslash)
            var nextIsEscaped = false
            for (i in backslash until max) {
                val c = escaped[i]
                if (nextIsEscaped || c != '\\') {
                    unescaped.append(c)
                    nextIsEscaped = false
                } else {
                    nextIsEscaped = true
                }
            }
            return unescaped.toString()
        }

        fun parseHexDigit(c: Char): Int {
            if (c in '0'..'9') {
                return c - '0'
            }
            if (c in 'a'..'f') {
                return 10 + (c - 'a')
            }
            if (c in 'A'..'F') {
                return 10 + (c - 'A')
            }
            return -1
        }

        fun isStringOfDigits(value: CharSequence?, length: Int): Boolean {
            return value != null && length > 0 && length == value.length && DIGITS.matches(value)
        }

        fun isSubstringOfDigits(value: CharSequence?, offset: Int, length: Int): Boolean {
            if (value == null || length <= 0) {
                return false
            }
            val max = offset + length
            return value.length >= max && DIGITS.matches(value.subSequence(offset, max))
        }

        fun parseNameValuePairs(uri: String): MutableMap<String, String>? {
            val paramStart = uri.indexOf('?')
            if (paramStart < 0) {
                return null
            }
            val result = HashMap<String, String>(3)
            for (keyValue in javaSplit(AMPERSAND, uri.substring(paramStart + 1))) {
                appendKeyValue(keyValue, result)
            }
            return result
        }

        private fun appendKeyValue(keyValue: CharSequence, result: MutableMap<String, String>) {
            val keyValueTokens = EQUALS.split(keyValue, 2)
            if (keyValueTokens.size == 2) {
                val key = keyValueTokens[0]
                var value = keyValueTokens[1]
                try {
                    value = urlDecode(value)
                    result[key] = value
                } catch (iae: IllegalArgumentException) {
                    // continue; invalid data such as an escape like %0t
                }
            }
        }

        fun urlDecode(encoded: String): String {
            // Pure-Kotlin equivalent of URLDecoder.decode(encoded, "UTF-8").
            // Decodes '+' to space and %XX escapes as UTF-8 bytes; throws
            // IllegalArgumentException on malformed escapes (matching the JVM).
            val length = encoded.length
            if (encoded.indexOf('%') < 0 && encoded.indexOf('+') < 0) {
                return encoded
            }
            val result = StringBuilder(length)
            val bytes = ArrayList<Byte>()
            var i = 0
            while (i < length) {
                val c = encoded[i]
                when (c) {
                    '+' -> {
                        result.append(' ')
                        i++
                    }
                    '%' -> {
                        bytes.clear()
                        while (i < length && encoded[i] == '%') {
                            if (i + 2 >= length) {
                                throw IllegalArgumentException(
                                    "Incomplete trailing escape (%) pattern"
                                )
                            }
                            val firstDigit = hexValue(encoded[i + 1])
                            val secondDigit = hexValue(encoded[i + 2])
                            if (firstDigit < 0 || secondDigit < 0) {
                                throw IllegalArgumentException(
                                    "Illegal hex characters in escape (%) pattern"
                                )
                            }
                            bytes.add(((firstDigit shl 4) + secondDigit).toByte())
                            i += 3
                        }
                        val byteArray = ByteArray(bytes.size)
                        for (b in bytes.indices) {
                            byteArray[b] = bytes[b]
                        }
                        result.append(KiteCharsets.UTF_8.decode(byteArray, 0, byteArray.size))
                    }
                    else -> {
                        result.append(c)
                        i++
                    }
                }
            }
            return result.toString()
        }

        // Java Pattern.split(input) (limit 0): split fully, then drop trailing empty strings.
        private fun javaSplit(pattern: Regex, input: CharSequence): List<String> {
            val parts = pattern.split(input)
            var end = parts.size
            while (end > 0 && parts[end - 1].isEmpty()) {
                end--
            }
            return if (end == parts.size) parts else parts.subList(0, end)
        }

        private fun hexValue(c: Char): Int {
            if (c in '0'..'9') {
                return c - '0'
            }
            if (c in 'a'..'f') {
                return 10 + (c - 'a')
            }
            if (c in 'A'..'F') {
                return 10 + (c - 'A')
            }
            return -1
        }

        fun matchPrefixedField(
            prefix: String,
            rawText: String,
            endChar: Char,
            trim: Boolean
        ): Array<String?>? {
            var matches: ArrayList<String>? = null
            var i = 0
            val max = rawText.length
            while (i < max) {
                i = rawText.indexOf(prefix, i)
                if (i < 0) {
                    break
                }
                if (!isFieldStart(rawText, i, endChar)) {
                    // The prefix is inside another field's value, like "P:" in "S:SHOP:2G"
                    i++
                    continue
                }
                i += prefix.length // Skip past this prefix we found to start
                val start = i // Found the start of a match here
                var more = true
                while (more) {
                    i = rawText.indexOf(endChar, i)
                    if (i < 0) {
                        // No terminating end character? uh, done. Set i such that loop terminates and break
                        i = rawText.length
                        more = false
                    } else if (countPrecedingBackslashes(rawText, i) % 2 != 0) {
                        // semicolon was escaped (odd count of preceding backslashes) so continue
                        i++
                    } else {
                        // found a match
                        if (matches == null) {
                            matches = ArrayList(3) // lazy init
                        }
                        var element = unescapeBackslash(rawText.substring(start, i))
                        if (trim) {
                            element = element.javaTrim()
                        }
                        if (element.isNotEmpty()) {
                            matches.add(element)
                        }
                        i++
                        more = false
                    }
                }
            }
            if (matches == null || matches.isEmpty()) {
                return null
            }
            return matches.toTypedArray()
        }

        /** A field starts the text, or follows an unescaped end character. White space between the two is tolerated. */
        private fun isFieldStart(s: CharSequence, pos: Int, endChar: Char): Boolean {
            var previous = pos - 1
            while (previous >= 0 && s[previous] != endChar && s[previous].isWhitespace()) {
                previous--
            }
            return previous < 0 || (s[previous] == endChar && countPrecedingBackslashes(s, previous) % 2 == 0)
        }

        private fun countPrecedingBackslashes(s: CharSequence, pos: Int): Int {
            var count = 0
            for (i in pos - 1 downTo 0) {
                if (s[i] == '\\') {
                    count++
                } else {
                    break
                }
            }
            return count
        }

        fun matchSinglePrefixedField(
            prefix: String,
            rawText: String,
            endChar: Char,
            trim: Boolean
        ): String? {
            val matches = matchPrefixedField(prefix, rawText, endChar, trim)
            return if (matches == null) null else matches[0]
        }
    }

}

/** Java's `String.trim()`: also removes control characters, such as a trailing NUL, but no Unicode spaces. */
internal fun String.javaTrim(): String = trim { it <= ' ' }
