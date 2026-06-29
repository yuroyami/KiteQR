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
// Ported to Kotlin for KiteQR from ZXing core/.../ParsedResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * <p>Abstract class representing the result of decoding a barcode, as more than
 * a String -- as some type of structured data. This might be a subclass which represents
 * a URL, or an e-mail address. [ResultParser.parseResult] will turn a raw
 * decoded string into the most appropriate type of structured representation.</p>
 *
 * <p>Thanks to Jeff Griffin for proposing rewrite of these classes that relies less
 * on exception-based mechanisms during parsing.</p>
 *
 * @author Sean Owen
 */
abstract class ParsedResult protected constructor(private val type: ParsedResultType) {

    fun getType(): ParsedResultType = type

    abstract fun getDisplayResult(): String?

    override fun toString(): String = getDisplayResult() ?: ""

    companion object {
        fun maybeAppend(value: String?, result: StringBuilder) {
            if (value != null && value.isNotEmpty()) {
                // Don't add a newline before the first value
                if (result.length > 0) {
                    result.append('\n')
                }
                result.append(value)
            }
        }

        fun maybeAppend(values: Array<String?>?, result: StringBuilder) {
            if (values != null) {
                for (value in values) {
                    maybeAppend(value, result)
                }
            }
        }
    }

}
