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
// Ported to Kotlin for KiteQR from ZXing core/.../SMSParsedResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * Represents a parsed result that encodes an SMS message, including recipients, subject
 * and body text.
 *
 * @author Sean Owen
 */
class SMSParsedResult : ParsedResult {

    private val numbers: Array<String?>
    private val vias: Array<String?>?
    private val subject: String?
    private val body: String?

    constructor(
        number: String?,
        via: String?,
        subject: String?,
        body: String?
    ) : super(ParsedResultType.SMS) {
        this.numbers = arrayOf(number)
        this.vias = arrayOf(via)
        this.subject = subject
        this.body = body
    }

    constructor(
        numbers: Array<String?>,
        vias: Array<String?>?,
        subject: String?,
        body: String?
    ) : super(ParsedResultType.SMS) {
        this.numbers = numbers
        this.vias = vias
        this.subject = subject
        this.body = body
    }

    fun getSMSURI(): String {
        val result = StringBuilder()
        result.append("sms:")
        var first = true
        for (i in numbers.indices) {
            if (first) {
                first = false
            } else {
                result.append(',')
            }
            result.append(numbers[i])
            if (vias != null && vias[i] != null) {
                result.append(";via=")
                result.append(vias[i])
            }
        }
        val hasBody = body != null
        val hasSubject = subject != null
        if (hasBody || hasSubject) {
            result.append('?')
            if (hasBody) {
                result.append("body=")
                result.append(body)
            }
            if (hasSubject) {
                if (hasBody) {
                    result.append('&')
                }
                result.append("subject=")
                result.append(subject)
            }
        }
        return result.toString()
    }

    fun getNumbers(): Array<String?> = numbers

    fun getVias(): Array<String?>? = vias

    fun getSubject(): String? = subject

    fun getBody(): String? = body

    override fun getDisplayResult(): String {
        val result = StringBuilder(100)
        maybeAppend(numbers, result)
        maybeAppend(subject, result)
        maybeAppend(body, result)
        return result.toString()
    }

}
