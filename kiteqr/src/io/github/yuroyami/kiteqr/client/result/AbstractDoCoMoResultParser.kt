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
// Ported to Kotlin for KiteQR from ZXing core/.../AbstractDoCoMoResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * See
 * <a href="http://www.nttdocomo.co.jp/english/service/imode/make/content/barcode/about/s2.html">
 * DoCoMo's documentation</a> about the result types represented by subclasses of this class.
 *
 * Thanks to Jeff Griffin for proposing rewrite of these classes that relies less
 * on exception-based mechanisms during parsing.
 *
 */
internal abstract class AbstractDoCoMoResultParser : ResultParser() {

    companion object {
        fun matchDoCoMoPrefixedField(prefix: String, rawText: String): Array<String?>? {
            return matchPrefixedField(prefix, stripScheme(rawText), ';', true)
        }

        fun matchSingleDoCoMoPrefixedField(
            prefix: String,
            rawText: String,
            trim: Boolean
        ): String? {
            return matchSinglePrefixedField(prefix, stripScheme(rawText), ';', trim)
        }

        /** Drops the leading "MECARD:", "MATMSG:" etc. so that the first field starts at index 0. */
        private fun stripScheme(rawText: String): String {
            return rawText.substring(rawText.indexOf(':') + 1)
        }
    }

}
