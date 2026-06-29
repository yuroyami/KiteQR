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
// Ported to Kotlin for KiteQR from ZXing core/.../EmailDoCoMoResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.Result

/**
 * Implements the "MATMSG" email message entry format.
 *
 * Supported keys: TO, SUB, BODY
 *
 * @author Sean Owen
 */
internal class EmailDoCoMoResultParser : AbstractDoCoMoResultParser() {

    override fun parse(result: Result): EmailAddressParsedResult? {
        val rawText = getMassagedText(result)
        if (!rawText.startsWith("MATMSG:")) {
            return null
        }
        val tos = matchDoCoMoPrefixedField("TO:", rawText) ?: return null
        for (to in tos) {
            if (!isBasicallyValidEmailAddress(to)) {
                return null
            }
        }
        val subject = matchSingleDoCoMoPrefixedField("SUB:", rawText, false)
        val body = matchSingleDoCoMoPrefixedField("BODY:", rawText, false)
        return EmailAddressParsedResult(tos, null, null, subject, body)
    }

    companion object {
        private const val EMAIL_LOCAL = "[^:]+"
        private const val EMAIL_DOMAIN = "([0-9a-zA-Z]+(-+[0-9a-zA-Z]+)*\\.)+[a-zA-Z]{2,}"
        private val EMAIL = Regex("^$EMAIL_LOCAL@$EMAIL_DOMAIN$")

        /**
         * This implements only the most basic checking for an email address's validity -- that it contains
         * an '@' and contains no characters disallowed by RFC 2822. This is an overly lenient definition of
         * validity. We want to generally be lenient here since this class is only intended to encapsulate what's
         * in a barcode, not "judge" it.
         */
        fun isBasicallyValidEmailAddress(email: String?): Boolean {
            return email != null && EMAIL.matches(email)
        }
    }

}
