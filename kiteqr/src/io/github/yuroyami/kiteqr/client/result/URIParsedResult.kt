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
// Ported to Kotlin for KiteQR from ZXing core/.../URIParsedResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * A simple result type encapsulating a URI that has no further interpretation.
 *
 */
class URIParsedResult(
    uri: String,
    private val title: String?
) : ParsedResult(ParsedResultType.URI) {

    private val uri: String = massageURI(uri)

    fun getURI(): String = uri

    fun getTitle(): String? = title

    /**
     * @return true if the URI contains suspicious patterns that may suggest it intends to
     *  mislead the user about its true nature
     */
    @Deprecated("see URIResultParser.isPossiblyMaliciousURI(String)")
    fun isPossiblyMaliciousURI(): Boolean {
        return URIResultParser.isPossiblyMaliciousURI(uri)
    }

    override fun getDisplayResult(): String {
        val result = StringBuilder(30)
        maybeAppend(title, result)
        maybeAppend(uri, result)
        return result.toString()
    }

    companion object {
        /**
         * Transforms a string that represents a URI into something more proper, by adding or canonicalizing
         * the protocol.
         */
        private fun massageURI(uri: String): String {
            var u = uri.javaTrim()
            // A scheme contains no '/', '?' or '#', so a colon after one of them is in the path, query or fragment
            val protocolEnd = u.indexOfAny(charArrayOf(':', '/', '?', '#'))
            if (protocolEnd < 0 || u[protocolEnd] != ':' || isColonFollowedByPortNumber(u, protocolEnd)) {
                // No protocol, or found a colon, but it looks like it is after the host, so the protocol is still missing,
                // so assume http
                u = "http://$u"
            }
            return u
        }

        private fun isColonFollowedByPortNumber(uri: String, protocolEnd: Int): Boolean {
            val start = protocolEnd + 1
            var nextDelimiter = uri.indexOfAny(charArrayOf('/', '?', '#'), start)
            if (nextDelimiter < 0) {
                nextDelimiter = uri.length
            }
            return ResultParser.isSubstringOfDigits(uri, start, nextDelimiter - start)
        }
    }

}
