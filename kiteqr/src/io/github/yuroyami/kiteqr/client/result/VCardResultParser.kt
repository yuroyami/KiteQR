/*
 * Copyright 2008 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../VCardResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets

/**
 * Parses contact information formatted according to the VCard (2.1) format. This is not a complete
 * implementation but should parse information as commonly encoded in 2D barcodes.
 *
 */
class VCardResultParser : ResultParser() {

    override fun parse(result: Result): AddressBookParsedResult? {
        // Although we should insist on the raw text ending with "END:VCARD", there's no reason
        // to throw out everything else we parsed just because this was omitted. In fact, Eclair
        // is doing just that, and we can't parse its contacts without this leniency.
        val rawText = getMassagedText(result)
        val m = BEGIN_VCARD.find(rawText)
        if (m == null || m.range.first != 0) {
            return null
        }
        var names = matchVCardPrefixedField("FN", rawText, true, false)
        if (names == null) {
            // If no display names found, look for regular name fields and format them
            names = matchVCardPrefixedField("N", rawText, true, false)
            formatNames(names)
        }
        val nicknameString = matchSingleVCardPrefixedField("NICKNAME", rawText, true, false)
        val nicknames: Array<String?>? = if (nicknameString == null) null else splitComma(nicknameString[0]!!)
        val phoneNumbers = matchVCardPrefixedField("TEL", rawText, true, false)
        val emails = matchVCardPrefixedField("EMAIL", rawText, true, false)
        val note = matchSingleVCardPrefixedField("NOTE", rawText, false, false)
        val addresses = matchVCardPrefixedField("ADR", rawText, true, true)
        val org = matchSingleVCardPrefixedField("ORG", rawText, true, true)
        var birthday = matchSingleVCardPrefixedField("BDAY", rawText, true, false)
        if (birthday != null && !isLikeVCardDate(birthday[0])) {
            birthday = null
        }
        val title = matchSingleVCardPrefixedField("TITLE", rawText, true, false)
        val urls = matchVCardPrefixedField("URL", rawText, true, false)
        val instantMessenger = matchSingleVCardPrefixedField("IMPP", rawText, true, false)
        val geoString = matchSingleVCardPrefixedField("GEO", rawText, true, false)
        var geo: Array<String?>? = if (geoString == null) null else splitGeo(geoString[0])
        if (geo != null && geo.size != 2) {
            geo = null
        }
        return AddressBookParsedResult(
            toPrimaryValues(names),
            nicknames,
            null,
            toPrimaryValues(phoneNumbers),
            toTypes(phoneNumbers),
            toPrimaryValues(emails),
            toTypes(emails),
            toPrimaryValue(instantMessenger),
            toPrimaryValue(note),
            toPrimaryValues(addresses),
            toTypes(addresses),
            toPrimaryValue(org),
            toPrimaryValue(birthday),
            toPrimaryValue(title),
            toPrimaryValues(urls),
            geo
        )
    }

    companion object {

        private val BEGIN_VCARD = Regex("BEGIN:VCARD", RegexOption.IGNORE_CASE)
        private val VCARD_LIKE_DATE = Regex("\\d{4}-?\\d{2}-?\\d{2}")
        private val CR_LF_SPACE_TAB = Regex("\r\n[ \t]")
        private val VCARD_ESCAPES = Regex("\\\\([,;\\\\nN])")
        private val VCARD_ESCAPES_OR_SEMICOLONS = Regex("\\\\([,;\\\\nN])|;+")
        private val QP_ESCAPES_OR_SEMICOLONS = Regex("\\\\([;\\\\])|;+")
        private val EQUALS = Regex("=")
        private val SEMICOLON = Regex(";")
        private val COMMA = Regex(",")
        private val SEMICOLON_OR_COMMA = Regex("[;,]")

        fun matchVCardPrefixedField(
            prefix: CharSequence,
            rawText: String,
            trim: Boolean,
            parseFieldDivider: Boolean
        ): MutableList<MutableList<String>>? {
            var matches: MutableList<MutableList<String>>? = null
            var i = 0
            val max = rawText.length

            while (i < max) {

                // At start or after newline, match an optional group name ("item1."), the prefix, followed by optional metadata
                // (led by ;) ultimately ending in colon
                val fieldPattern = Regex(
                    "(?:^|\n)(?:[A-Za-z0-9-]+\\.)?$prefix(?:;([^:\r\n]*))?:",
                    RegexOption.IGNORE_CASE
                )
                if (i > 0) {
                    i-- // Find from i-1 not i since looking at the preceding character
                }
                val matcher = fieldPattern.find(rawText, i) ?: break
                i = matcher.range.last + 1 // group 0 = whole pattern; end(0) is past final colon

                val metadataString = matcher.groups[1]?.value // group 1 = metadata substring
                var metadata: MutableList<String>? = null
                var quotedPrintable = false
                var quotedPrintableCharset: String? = null
                var valueType: String? = null
                if (metadataString != null) {
                    for (metadatum in SEMICOLON.split(metadataString)) {
                        if (metadatum.isEmpty()) {
                            continue
                        }
                        if (metadata == null) {
                            metadata = ArrayList(1)
                        }
                        val metadatumTokens = EQUALS.split(metadatum, 2)
                        if (metadatumTokens.size < 2) {
                            metadata.add(metadatum)
                        } else {
                            val key = metadatumTokens[0]
                            val value = unquote(metadatumTokens[1])
                            metadata.add("$key=$value")
                            if ("ENCODING".equals(key, ignoreCase = true) &&
                                "QUOTED-PRINTABLE".equals(value, ignoreCase = true)
                            ) {
                                quotedPrintable = true
                            } else if ("CHARSET".equals(key, ignoreCase = true)) {
                                quotedPrintableCharset = value
                            } else if ("VALUE".equals(key, ignoreCase = true)) {
                                valueType = value
                            }
                        }
                    }
                }

                val matchStart = i // Found the start of a match here

                while (rawText.indexOf('\n', i).also { i = it } >= 0) { // Really, end in \r\n
                    if (i < rawText.length - 1 && // But if followed by tab or space,
                        (rawText[i + 1] == ' ' || // this is only a continuation
                            rawText[i + 1] == '\t')
                    ) {
                        i += 2 // Skip \n and continutation whitespace
                    } else if (quotedPrintable && // If preceded by = in quoted printable
                        ((i > matchStart && rawText[i - 1] == '=') || // this is a continuation
                            (i > matchStart + 1 && rawText[i - 1] == '\r' && rawText[i - 2] == '='))
                    ) {
                        i++ // Skip \n
                    } else {
                        break
                    }
                }

                if (i < 0) {
                    // No terminating end character? uh, done. Set i such that loop terminates and break
                    i = max
                } else if (i > matchStart) {
                    // found a match
                    if (matches == null) {
                        matches = ArrayList(1) // lazy init
                    }
                    if (i >= 1 && rawText[i - 1] == '\r') {
                        i-- // Back up over \r, which really should be there
                    }
                    var element = rawText.substring(matchStart, i)
                    if (trim) {
                        element = element.javaTrim()
                    }
                    if (quotedPrintable) {
                        element = decodeQuotedPrintable(element, quotedPrintableCharset)
                        if (parseFieldDivider) {
                            element = unescape(element, QP_ESCAPES_OR_SEMICOLONS).javaTrim()
                        }
                    } else {
                        element = CR_LF_SPACE_TAB.replace(element, "")
                        element = if (parseFieldDivider) {
                            unescape(element, VCARD_ESCAPES_OR_SEMICOLONS).javaTrim()
                        } else {
                            unescape(element, VCARD_ESCAPES)
                        }
                    }
                    // Only handle VALUE=uri specially
                    if ("uri".equals(valueType, ignoreCase = true)) {
                        // Don't actually support dereferencing URIs, but use scheme-specific part not URI
                        // as value, to support tel:, mailto: and geo:. Web addresses and messenger IDs stay whole.
                        val ssp = uriSchemeSpecificPart(element)
                        if (ssp != null && !ssp.startsWith("/") &&
                            !prefix.toString().equals("URL", ignoreCase = true) &&
                            !prefix.toString().equals("IMPP", ignoreCase = true)
                        ) {
                            element = ssp
                        }
                    }
                    if (metadata == null) {
                        val match = ArrayList<String>(1)
                        match.add(element)
                        matches.add(match)
                    } else {
                        metadata.add(0, element)
                        matches.add(metadata)
                    }
                    i++
                } else {
                    i++
                }

            }

            return matches
        }

        /**
         * Decodes escapes, and ";" field dividers if [pattern] has them, in one pass, so that an escaped backslash
         * followed by "n" or ";" is not misread.
         */
        private fun unescape(value: String, pattern: Regex): String = pattern.replace(value) {
            val escaped = it.groups[1]?.value
            if (escaped == null || escaped == "n" || escaped == "N") "\n" else escaped
        }

        private fun unquote(value: String): String =
            if (value.length >= 2 && value.startsWith('"') && value.endsWith('"')) value.substring(1, value.length - 1) else value

        private fun decodeQuotedPrintable(value: CharSequence, charset: String?): String {
            val length = value.length
            val result = StringBuilder(length)
            val fragmentBuffer = ByteAccumulator()
            var i = 0
            while (i < length) {
                val c = value[i]
                when (c) {
                    '\r', '\n' -> {
                    }
                    '=' -> {
                        if (i < length - 2) {
                            val nextChar = value[i + 1]
                            if (nextChar != '\r' && nextChar != '\n') {
                                val nextNextChar = value[i + 2]
                                val firstDigit = parseHexDigit(nextChar)
                                val secondDigit = parseHexDigit(nextNextChar)
                                if (firstDigit >= 0 && secondDigit >= 0) {
                                    fragmentBuffer.write((firstDigit shl 4) + secondDigit)
                                } // else ignore it, assume it was incorrectly encoded
                                i += 2
                            }
                        }
                    }
                    else -> {
                        maybeAppendFragment(fragmentBuffer, charset, result)
                        result.append(c)
                    }
                }
                i++
            }
            maybeAppendFragment(fragmentBuffer, charset, result)
            return result.toString()
        }

        private fun maybeAppendFragment(
            fragmentBuffer: ByteAccumulator,
            charset: String?,
            result: StringBuilder
        ) {
            if (fragmentBuffer.size() > 0) {
                val fragmentBytes = fragmentBuffer.toByteArray()
                val fragment: String
                if (charset == null) {
                    fragment = KiteCharsets.UTF_8.decode(fragmentBytes, 0, fragmentBytes.size)
                } else {
                    val cs = KiteCharsets.forName(charset)
                    fragment = if (cs != null) {
                        cs.decode(fragmentBytes, 0, fragmentBytes.size)
                    } else {
                        KiteCharsets.UTF_8.decode(fragmentBytes, 0, fragmentBytes.size)
                    }
                }
                fragmentBuffer.reset()
                result.append(fragment)
            }
        }

        fun matchSingleVCardPrefixedField(
            prefix: CharSequence,
            rawText: String,
            trim: Boolean,
            parseFieldDivider: Boolean
        ): MutableList<String>? {
            val values = matchVCardPrefixedField(prefix, rawText, trim, parseFieldDivider)
            return if (values == null || values.isEmpty()) null else values[0]
        }

        private fun toPrimaryValue(list: List<String>?): String? {
            return if (list == null || list.isEmpty()) null else list[0]
        }

        private fun toPrimaryValues(lists: Collection<List<String>>?): Array<String?>? {
            if (lists == null || lists.isEmpty()) {
                return null
            }
            val result = ArrayList<String?>(lists.size)
            for (list in lists) {
                val value = list[0]
                if (value.isNotEmpty()) {
                    result.add(value)
                }
            }
            return result.toTypedArray()
        }

        private fun toTypes(lists: Collection<List<String>>?): Array<String?>? {
            if (lists == null || lists.isEmpty()) {
                return null
            }
            val result = ArrayList<String?>(lists.size)
            for (list in lists) {
                val value = list[0]
                if (value.isNotEmpty()) {
                    var type: String? = null
                    for (i in 1 until list.size) {
                        val metadatum = list[i]
                        val equals = metadatum.indexOf('=')
                        if (equals < 0) {
                            // take the whole thing as a usable label
                            type = metadatum
                            break
                        }
                        if ("TYPE".equals(metadatum.substring(0, equals), ignoreCase = true)) {
                            type = metadatum.substring(equals + 1)
                            break
                        }
                    }
                    result.add(type)
                }
            }
            return result.toTypedArray()
        }

        private fun isLikeVCardDate(value: CharSequence?): Boolean {
            return value == null || VCARD_LIKE_DATE.matches(value)
        }

        /**
         * Formats name fields of the form "Public;John;Q.;Reverend;III" into a form like
         * "Reverend John Q. Public III".
         *
         * @param names name values to format, in place
         */
        private fun formatNames(names: Iterable<MutableList<String>>?) {
            if (names != null) {
                for (list in names) {
                    val name = list[0]
                    val components = arrayOfNulls<String>(5)
                    var start = 0
                    var end = 0
                    var componentIndex = 0
                    while (componentIndex < components.size - 1 &&
                        name.indexOf(';', start).also { end = it } >= 0
                    ) {
                        components[componentIndex] = name.substring(start, end)
                        componentIndex++
                        start = end + 1
                    }
                    components[componentIndex] = name.substring(start)
                    val newName = StringBuilder(100)
                    maybeAppendComponent(components, 3, newName)
                    maybeAppendComponent(components, 1, newName)
                    maybeAppendComponent(components, 2, newName)
                    maybeAppendComponent(components, 0, newName)
                    maybeAppendComponent(components, 4, newName)
                    list[0] = newName.toString().javaTrim()
                }
            }
        }

        private fun maybeAppendComponent(components: Array<String?>, i: Int, newName: StringBuilder) {
            if (components[i] != null && components[i]!!.isNotEmpty()) {
                if (newName.length > 0) {
                    newName.append(' ')
                }
                newName.append(components[i])
            }
        }

        // Java Pattern.split(value) (limit 0): split fully, then drop trailing empty strings.
        private fun javaSplit(pattern: Regex, value: String): Array<String?> {
            var parts = pattern.split(value)
            var end = parts.size
            while (end > 0 && parts[end - 1].isEmpty()) {
                end--
            }
            if (end != parts.size) {
                parts = parts.subList(0, end)
            }
            return Array(parts.size) { parts[it] }
        }

        private fun splitComma(value: String): Array<String?> = javaSplit(COMMA, value)

        /** Splits "latitude;longitude", or the "geo:latitude,longitude;parameters" of vCard 4.0. */
        private fun splitGeo(value: String): Array<String?> {
            var coordinates = if (value.startsWith("geo:", ignoreCase = true)) value.substring(4) else value
            val comma = coordinates.indexOf(',')
            val semicolon = coordinates.indexOf(';')
            if (comma in 0 until semicolon) {
                coordinates = coordinates.substring(0, semicolon)
            }
            return javaSplit(SEMICOLON_OR_COMMA, coordinates)
        }

        // Equivalent of java.net.URI.create(element).getSchemeSpecificPart(). Returns null when the
        // string is not a valid URI (the original swallowed IllegalArgumentException and left the
        // element unchanged). The scheme-specific part is everything after "scheme:" up to a '#'
        // fragment, with percent escapes decoded.
        private fun uriSchemeSpecificPart(uri: String): String? {
            val colon = uri.indexOf(':')
            if (colon < 1) {
                return null
            }
            // Scheme must start with a letter and contain only letters, digits, +, -, .
            if (!uri[0].isLetter()) {
                return null
            }
            for (j in 0 until colon) {
                val ch = uri[j]
                if (!(ch.isLetterOrDigit() || ch == '+' || ch == '-' || ch == '.')) {
                    return null
                }
            }
            var ssp = uri.substring(colon + 1)
            val hash = ssp.indexOf('#')
            if (hash >= 0) {
                ssp = ssp.substring(0, hash)
            }
            if (uri.any { it <= ' ' || it == '\u007F' || it in "\"<>\\^`{|}" }) {
                return null
            }
            return try {
                // urlDecode also turns "+" into a space, which is only right for a query
                ssp.split('+').joinToString("+") { urlDecode(it) }
            } catch (iae: IllegalArgumentException) {
                null
            }
        }
    }

}

/**
 * Minimal growable byte buffer standing in for java.io.ByteArrayOutputStream, scoped to the
 * single-byte writes VCardResultParser performs during quoted-printable decoding.
 */
private class ByteAccumulator {
    private var buffer = ByteArray(16)
    private var count = 0

    fun write(b: Int) {
        if (count == buffer.size) {
            buffer = buffer.copyOf(buffer.size * 2)
        }
        buffer[count++] = b.toByte()
    }

    fun size(): Int = count

    fun toByteArray(): ByteArray = buffer.copyOf(count)

    fun reset() {
        count = 0
    }
}
