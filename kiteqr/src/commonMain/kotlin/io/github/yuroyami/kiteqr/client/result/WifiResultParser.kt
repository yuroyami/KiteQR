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
// Ported to Kotlin for KiteQR from ZXing core/.../WifiResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.Result

/**
 * <p>Parses a WIFI configuration string. Strings will be of the form:</p>
 *
 * <p>{@code WIFI:T:[network type];S:[network SSID];P:[network password];H:[hidden?];;}</p>
 *
 * <p>For WPA2 enterprise (EAP), strings will be of the form:</p>
 *
 * <p>{@code WIFI:T:WPA2-EAP;S:[network SSID];H:[hidden?];E:[EAP method];PH2:[Phase 2 method];A:[anonymous identity];I:[username];P:[password];;}</p>
 *
 * <p>"EAP method" can e.g. be "TTLS" or "PWD" and "Phase 2 method" can e.g. be "MSCHAPV2".</p>
 *
 * <p>The fields can appear in any order. Only "S:" is required.</p>
 *
 * @author Vikram Aggarwal
 * @author Sean Owen
 * @author Steffen Kieß
 */
class WifiResultParser : ResultParser() {

    override fun parse(result: Result): WifiParsedResult? {
        var rawText = getMassagedText(result)
        if (!rawText.startsWith("WIFI:")) {
            return null
        }
        rawText = rawText.substring("WIFI:".length)
        val ssid = matchSinglePrefixedField("S:", rawText, ';', false)
        if (ssid == null || ssid.isEmpty()) {
            return null
        }
        val pass = matchSinglePrefixedField("P:", rawText, ';', false)
        var type = matchSinglePrefixedField("T:", rawText, ';', false)
        if (type == null) {
            type = "nopass"
        }

        // Unfortunately, in the past, H: was not just used for boolean 'hidden', but 'phase 2 method'.
        // To try to retain backwards compatibility, we set one or the other based on whether the string
        // is 'true' or 'false':
        var hidden = false
        var phase2Method = matchSinglePrefixedField("PH2:", rawText, ';', false)
        val hValue = matchSinglePrefixedField("H:", rawText, ';', false)
        if (hValue != null) {
            // If PH2 was specified separately, or if the value is clearly boolean, interpret it as 'hidden'
            if (phase2Method != null || "true".equals(hValue, ignoreCase = true) ||
                "false".equals(hValue, ignoreCase = true)
            ) {
                hidden = hValue.toBoolean()
            } else {
                phase2Method = hValue
            }
        }

        val identity = matchSinglePrefixedField("I:", rawText, ';', false)
        val anonymousIdentity = matchSinglePrefixedField("A:", rawText, ';', false)
        val eapMethod = matchSinglePrefixedField("E:", rawText, ';', false)

        return WifiParsedResult(type, ssid, pass, hidden, identity, anonymousIdentity, eapMethod, phase2Method)
    }

}
