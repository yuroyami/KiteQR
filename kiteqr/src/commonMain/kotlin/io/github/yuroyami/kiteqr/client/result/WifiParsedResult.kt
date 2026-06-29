/*
 * Copyright 2010 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../WifiParsedResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * Represents a parsed result that encodes wifi network information, like SSID and password.
 *
 * @author Vikram Aggarwal
 */
class WifiParsedResult(
    private val networkEncryption: String?,
    private val ssid: String?,
    private val password: String?,
    private val hidden: Boolean,
    private val identity: String?,
    private val anonymousIdentity: String?,
    private val eapMethod: String?,
    private val phase2Method: String?
) : ParsedResult(ParsedResultType.WIFI) {

    constructor(
        networkEncryption: String?,
        ssid: String?,
        password: String?
    ) : this(networkEncryption, ssid, password, false)

    constructor(
        networkEncryption: String?,
        ssid: String?,
        password: String?,
        hidden: Boolean
    ) : this(networkEncryption, ssid, password, hidden, null, null, null, null)

    fun getSsid(): String? = ssid

    fun getNetworkEncryption(): String? = networkEncryption

    fun getPassword(): String? = password

    fun isHidden(): Boolean = hidden

    fun getIdentity(): String? = identity

    fun getAnonymousIdentity(): String? = anonymousIdentity

    fun getEapMethod(): String? = eapMethod

    fun getPhase2Method(): String? = phase2Method

    override fun getDisplayResult(): String {
        val result = StringBuilder(80)
        maybeAppend(ssid, result)
        maybeAppend(networkEncryption, result)
        maybeAppend(password, result)
        maybeAppend(hidden.toString(), result)
        return result.toString()
    }

}
