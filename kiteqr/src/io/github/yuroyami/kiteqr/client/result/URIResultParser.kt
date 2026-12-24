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
 */
class URIResultParser : ResultParser() {

    override fun parse(result: Result): URIParsedResult? {
        var rawText = getMassagedText(result)
        // We specifically handle the odd "URL" scheme here for simplicity and add "URI" for fun
        // Assume anything starting this way really means to be a URI
        if (rawText.startsWith("URL:") || rawText.startsWith("URI:")) {
            return parsedUnlessMalicious(rawText.substring(4).javaTrim(), null)
        }
        rawText = rawText.javaTrim()
        if (!isBasicallyValidURI(rawText) || isPossiblyMaliciousURI(rawText)) {
            return null
        }
        return URIParsedResult(rawText, null)
    }

    companion object {
        /** The result for a [uri] that a parser found after a prefix, or null if it is malicious. */
        internal fun parsedUnlessMalicious(uri: String, title: String?): URIParsedResult? {
            val parsed = URIParsedResult(uri, title)
            return if (isPossiblyMaliciousURI(uri) || isPossiblyMaliciousURI(parsed.getURI())) null else parsed
        }

        private val ALLOWED_URI_CHARS_PATTERN =
            Regex("[-._~:/?#\\[\\]@!$&'()*+,;=%A-Za-z0-9]+")
        // See http://www.ietf.org/rfc/rfc2396.txt
        private val URL_WITH_PROTOCOL_PATTERN = Regex("[a-zA-Z][a-zA-Z0-9+.-]+:")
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
            return !ALLOWED_URI_CHARS_PATTERN.matches(uri) || containsUserInHost(uri)
        }

        /**
         * Linear equivalent of finding `:/ *([^/@]+)@[^/]+` (without the space) anywhere in the URI, i.e.
         * user/password syntax in the authority. A regex search takes quadratic time here, because it starts
         * again at every colon.
         */
        private fun containsUserInHost(uri: String): Boolean {
            var at = uri.indexOf('@')
            while (at >= 0) {
                // The host needs at least one character
                if (at + 1 < uri.length && uri[at + 1] != '/') {
                    // The user ends just before '@'. A ':' in it, with a character after it, can be the scheme's colon.
                    var schemeColon = false
                    var i = at - 1
                    while (i >= 0 && uri[i] != '/' && uri[i] != '@') {
                        if (uri[i] == ':' && i <= at - 2) {
                            schemeColon = true
                        }
                        i--
                    }
                    if (i + 1 < at) { // the user is not empty
                        // Otherwise the colon may stand before the user, separated by slashes
                        while (i >= 0 && uri[i] == '/') {
                            i--
                        }
                        if (schemeColon || (i >= 0 && uri[i] == ':')) {
                            return true
                        }
                    }
                }
                at = uri.indexOf('@', at + 1)
            }
            return false
        }

        fun isBasicallyValidURI(uri: String): Boolean {
            if (uri.contains(" ")) {
                // Quick hack check for a common case
                return false
            }
            // Match at the start only. find() would search again from every position, which takes quadratic time.
            return URL_WITH_PROTOCOL_PATTERN.matchesAt(uri, 0) || URL_WITHOUT_PROTOCOL_PATTERN.matchesAt(uri, 0)
        }
    }

}
