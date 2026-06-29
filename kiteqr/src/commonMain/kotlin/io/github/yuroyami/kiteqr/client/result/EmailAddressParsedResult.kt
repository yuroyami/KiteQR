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
// Ported to Kotlin for KiteQR from ZXing core/.../EmailAddressParsedResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * Represents a parsed result that encodes an email message including recipients, subject
 * and body text.
 *
 * @author Sean Owen
 */
class EmailAddressParsedResult : ParsedResult {

    private val tos: Array<String?>?
    private val ccs: Array<String?>?
    private val bccs: Array<String?>?
    private val subject: String?
    private val body: String?

    internal constructor(to: String?) : this(arrayOf(to), null, null, null, null)

    internal constructor(
        tos: Array<String?>?,
        ccs: Array<String?>?,
        bccs: Array<String?>?,
        subject: String?,
        body: String?
    ) : super(ParsedResultType.EMAIL_ADDRESS) {
        this.tos = tos
        this.ccs = ccs
        this.bccs = bccs
        this.subject = subject
        this.body = body
    }

    /**
     * @return first elements of [getTos] or `null` if none
     */
    @Deprecated("use getTos()")
    fun getEmailAddress(): String? =
        if (tos == null || tos.isEmpty()) null else tos[0]

    fun getTos(): Array<String?>? = tos

    fun getCCs(): Array<String?>? = ccs

    fun getBCCs(): Array<String?>? = bccs

    fun getSubject(): String? = subject

    fun getBody(): String? = body

    /**
     * @return "mailto:"
     */
    @Deprecated("without replacement")
    fun getMailtoURI(): String = "mailto:"

    override fun getDisplayResult(): String {
        val result = StringBuilder(30)
        maybeAppend(tos, result)
        maybeAppend(ccs, result)
        maybeAppend(bccs, result)
        maybeAppend(subject, result)
        maybeAppend(body, result)
        return result.toString()
    }

}
