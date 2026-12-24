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
        /**
         * This implements only the most basic checking for an email address's validity -- that it contains
         * an '@' and contains no characters disallowed by RFC 2822. This is an overly lenient definition of
         * validity. We want to generally be lenient here since this class is only intended to encapsulate what's
         * in a barcode, not "judge" it.
         */
        fun isBasicallyValidEmailAddress(email: String?): Boolean {
            if (email == null) {
                return false
            }
            val at = email.lastIndexOf('@')
            return at > 0 && email.lastIndexOf(':', at) < 0 && isBasicallyValidDomain(email, at + 1)
        }

        /**
         * Labels of ASCII letters, digits and inner hyphens, separated by dots; the last one has two or more
         * letters only. This is a loop because a regex recurses once per label, and a long text overflows the stack.
         */
        private fun isBasicallyValidDomain(email: String, start: Int): Boolean {
            var labelStart = start
            for (i in start until email.length) {
                val c = email[i]
                if (c == '.' || c == '-') {
                    // A label is not empty, and has no hyphen at either end
                    if (i == labelStart || (c == '.' && email[i - 1] == '-')) {
                        return false
                    }
                    if (c == '.') {
                        labelStart = i + 1
                    }
                } else if (!(c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9')) {
                    return false
                }
            }
            if (labelStart == start || email.length - labelStart < 2) {
                return false
            }
            for (i in labelStart until email.length) {
                if (!(email[i] in 'a'..'z' || email[i] in 'A'..'Z')) {
                    return false
                }
            }
            return true
        }
    }

}
