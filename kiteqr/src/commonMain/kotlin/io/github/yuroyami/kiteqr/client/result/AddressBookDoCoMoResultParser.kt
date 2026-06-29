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
// Ported to Kotlin for KiteQR from ZXing core/.../AddressBookDoCoMoResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.Result

/**
 * Implements the "MECARD" address book entry format.
 *
 * Supported keys: N, SOUND, TEL, EMAIL, NOTE, ADR, BDAY, URL, plus ORG
 * Unsupported keys: TEL-AV, NICKNAME
 *
 * Except for TEL, multiple values for keys are also not supported;
 * the first one found takes precedence.
 *
 * Our understanding of the MECARD format is based on this document:
 *
 * http://www.mobicode.org.tw/files/OMIA%20Mobile%20Bar%20Code%20Standard%20v3.2.1.doc
 *
 * @author Sean Owen
 */
internal class AddressBookDoCoMoResultParser : AbstractDoCoMoResultParser() {

    override fun parse(result: Result): AddressBookParsedResult? {
        val rawText = getMassagedText(result)
        if (!rawText.startsWith("MECARD:")) {
            return null
        }
        val rawName = matchDoCoMoPrefixedField("N:", rawText) ?: return null
        val name = parseName(rawName[0]!!)
        val pronunciation = matchSingleDoCoMoPrefixedField("SOUND:", rawText, true)
        val phoneNumbers = matchDoCoMoPrefixedField("TEL:", rawText)
        val emails = matchDoCoMoPrefixedField("EMAIL:", rawText)
        val note = matchSingleDoCoMoPrefixedField("NOTE:", rawText, false)
        val addresses = matchDoCoMoPrefixedField("ADR:", rawText)
        var birthday = matchSingleDoCoMoPrefixedField("BDAY:", rawText, true)
        if (!isStringOfDigits(birthday, 8)) {
            // No reason to throw out the whole card because the birthday is formatted wrong.
            birthday = null
        }
        val urls = matchDoCoMoPrefixedField("URL:", rawText)

        // Although ORG may not be strictly legal in MECARD, it does exist in VCARD and we might as well
        // honor it when found in the wild.
        val org = matchSingleDoCoMoPrefixedField("ORG:", rawText, true)

        return AddressBookParsedResult(
            maybeWrap(name),
            null,
            pronunciation,
            phoneNumbers,
            null,
            emails,
            null,
            null,
            note,
            addresses,
            null,
            org,
            birthday,
            null,
            urls,
            null
        )
    }

    companion object {
        private fun parseName(name: String): String {
            val comma = name.indexOf(',')
            if (comma >= 0) {
                // Format may be last,first; switch it around
                return name.substring(comma + 1) + ' ' + name.substring(0, comma)
            }
            return name
        }
    }

}
