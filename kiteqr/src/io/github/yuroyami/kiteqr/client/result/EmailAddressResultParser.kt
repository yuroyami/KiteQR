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
// Ported to Kotlin for KiteQR from ZXing core/.../EmailAddressResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.Result

/**
 * Represents a result that encodes an e-mail address, either as a plain address
 * like "joe@example.org" or a mailto: URL like "mailto:joe@example.org".
 *
 */
class EmailAddressResultParser : ResultParser() {

    override fun parse(result: Result): EmailAddressParsedResult? {
        val rawText = getMassagedText(result)
        if (rawText.startsWith("mailto:") || rawText.startsWith("MAILTO:")) {
            // If it starts with mailto:, assume it is definitely trying to be an email address
            var hostEmail = rawText.substring(7)
            val queryStart = hostEmail.indexOf('?')
            if (queryStart >= 0) {
                hostEmail = hostEmail.substring(0, queryStart)
            }
            try {
                // A '+' in a mailto address is a plus sign, not an encoded space (RFC 6068)
                hostEmail = urlDecode(hostEmail.replace("+", "%2B"))
            } catch (iae: IllegalArgumentException) {
                return null
            }
            var tos: Array<String?>? = null
            if (hostEmail.isNotEmpty()) {
                tos = splitComma(hostEmail)
            }
            val nameValues = parseNameValuePairs(rawText)
            var ccs: Array<String?>? = null
            var bccs: Array<String?>? = null
            var subject: String? = null
            var body: String? = null
            if (nameValues != null) {
                // The same is true for the addresses in the query
                val addressValues = parseNameValuePairs(rawText.replace("+", "%2B"))!!
                if (tos == null) {
                    val tosString = addressValues["to"]
                    if (tosString != null) {
                        tos = splitComma(tosString)
                    }
                }
                val ccString = addressValues["cc"]
                if (ccString != null) {
                    ccs = splitComma(ccString)
                }
                val bccString = addressValues["bcc"]
                if (bccString != null) {
                    bccs = splitComma(bccString)
                }
                // Subject and body keep the form rules: many generators write '+' for a space there
                subject = nameValues["subject"]
                body = nameValues["body"]
            }
            return EmailAddressParsedResult(tos, ccs, bccs, subject, body)
        } else {
            if (!EmailDoCoMoResultParser.isBasicallyValidEmailAddress(rawText)) {
                return null
            }
            return EmailAddressParsedResult(rawText)
        }
    }

    companion object {
        private val COMMA = Regex(",")

        // Java Pattern.split(value) (limit 0) returns a non-null String[] with trailing
        // empty strings removed. Reproduce that as Array<String?>.
        private fun splitComma(value: String): Array<String?> {
            var parts = COMMA.split(value)
            var end = parts.size
            while (end > 0 && parts[end - 1].isEmpty()) {
                end--
            }
            if (end != parts.size) {
                parts = parts.subList(0, end)
            }
            return Array(parts.size) { parts[it] }
        }
    }

}
