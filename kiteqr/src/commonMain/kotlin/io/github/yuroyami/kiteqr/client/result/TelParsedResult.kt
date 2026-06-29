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
// Ported to Kotlin for KiteQR from ZXing core/.../TelParsedResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * Represents a parsed result that encodes a telephone number.
 *
 * @author Sean Owen
 */
class TelParsedResult(
    private val number: String?,
    private val telURI: String?,
    private val title: String?
) : ParsedResult(ParsedResultType.TEL) {

    fun getNumber(): String? = number

    fun getTelURI(): String? = telURI

    fun getTitle(): String? = title

    override fun getDisplayResult(): String {
        val result = StringBuilder(20)
        maybeAppend(number, result)
        maybeAppend(title, result)
        return result.toString()
    }

}
