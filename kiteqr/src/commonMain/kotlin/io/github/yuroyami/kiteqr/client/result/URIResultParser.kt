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
// Ported to Kotlin for KiteQR from ZXing core/.../URIResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.Result

/**
 * Tries to parse results that are a URI of some kind.
 *
 * @author Sean Owen
 */
class URIResultParser : ResultParser() {

    override fun parse(result: Result): URIParsedResult? {
        var rawText = getMassagedText(result)
        // We specifically handle the odd "URL" scheme here for simplicity and add "URI" for fun
        // Assume anything starting this way really means to be a URI
        if (rawText.startsWith("URL:") || rawText.startsWith("URI:")) {
            return URIParsedResult(rawText.substring(4).trim(), null)
        }
        rawText = rawText.trim()
        if (!isBasicallyValidURI(rawText) || isPossiblyMaliciousURI(rawText)) {
            return null
        }
        return URIParsedResult(rawText, null)
    }

    companion object {
        private val ALLOWED_URI_CHARS_PATTERN =
            Regex("[-._~:/?#\\[\\]@!$&'()*+,;=%A-Za-z0-9]+")
        private val USER_IN_HOST = Regex(":/*([^/@]+)@[^/]+")
        // See http://www.ietf.org/rfc/rfc2396.txt
        private val URL_WITH_PROTOCOL_PATTERN = Regex("[a-zA-Z][a-zA-Z0-9+-.]+:")
        private val URL_WITHOUT_PROTOCOL_PATTERN = Regex(
            "([a-zA-Z0-9\\-]+\\.){1,6}[a-zA-Z]{2,}" + // host name elements; allow up to say 6 domain elements
                "(:\\d{1,5})?" + // maybe port
                "(/|\\?|$)" // query, path or nothing
        )

        /**
         * @return true if the URI contains suspicious patterns that may suggest it intends to
         *  mislead the user about its true nature. At the moment this looks for the presence
         *  of user/password syntax in the host/authority portion of a URI which may be used
         *  in attempts to make the URI's host appear to be other than it is. Example:
         *  http://yourbank.com@phisher.com  This URI connects to phisher.com but may appear
         *  to connect to yourbank.com at first glance.
         */
        fun isPossiblyMaliciousURI(uri: String): Boolean {
            return !ALLOWED_URI_CHARS_PATTERN.matches(uri) || USER_IN_HOST.containsMatchIn(uri)
        }

        fun isBasicallyValidURI(uri: String): Boolean {
            if (uri.contains(" ")) {
                // Quick hack check for a common case
                return false
            }
            var m = URL_WITH_PROTOCOL_PATTERN.find(uri)
            if (m != null && m.range.first == 0) { // match at start only
                return true
            }
            m = URL_WITHOUT_PROTOCOL_PATTERN.find(uri)
            return m != null && m.range.first == 0
        }
    }

}
