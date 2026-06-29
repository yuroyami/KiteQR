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
// Ported to Kotlin for KiteQR from ZXing core/.../BizcardResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.Result

/**
 * Implements the "BIZCARD" address book entry format, though this has been
 * largely reverse-engineered from examples observed in the wild -- still
 * looking for a definitive reference.
 *
 * @author Sean Owen
 */
internal class BizcardResultParser : AbstractDoCoMoResultParser() {

    // Yes, we extend AbstractDoCoMoResultParser since the format is very much
    // like the DoCoMo MECARD format, but this is not technically one of
    // DoCoMo's proposed formats

    override fun parse(result: Result): AddressBookParsedResult? {
        val rawText = getMassagedText(result)
        if (!rawText.startsWith("BIZCARD:")) {
            return null
        }
        val firstName = matchSingleDoCoMoPrefixedField("N:", rawText, true)
        val lastName = matchSingleDoCoMoPrefixedField("X:", rawText, true)
        val fullName = buildName(firstName, lastName)
        val title = matchSingleDoCoMoPrefixedField("T:", rawText, true)
        val org = matchSingleDoCoMoPrefixedField("C:", rawText, true)
        val addresses = matchDoCoMoPrefixedField("A:", rawText)
        val phoneNumber1 = matchSingleDoCoMoPrefixedField("B:", rawText, true)
        val phoneNumber2 = matchSingleDoCoMoPrefixedField("M:", rawText, true)
        val phoneNumber3 = matchSingleDoCoMoPrefixedField("F:", rawText, true)
        val email = matchSingleDoCoMoPrefixedField("E:", rawText, true)

        return AddressBookParsedResult(
            maybeWrap(fullName),
            null,
            null,
            buildPhoneNumbers(phoneNumber1, phoneNumber2, phoneNumber3),
            null,
            maybeWrap(email),
            null,
            null,
            null,
            addresses,
            null,
            org,
            null,
            title,
            null,
            null
        )
    }

    companion object {
        private fun buildPhoneNumbers(
            number1: String?,
            number2: String?,
            number3: String?
        ): Array<String?>? {
            val numbers = ArrayList<String?>(3)
            if (number1 != null) {
                numbers.add(number1)
            }
            if (number2 != null) {
                numbers.add(number2)
            }
            if (number3 != null) {
                numbers.add(number3)
            }
            val size = numbers.size
            if (size == 0) {
                return null
            }
            return numbers.toTypedArray()
        }

        private fun buildName(firstName: String?, lastName: String?): String? {
            return if (firstName == null) {
                lastName
            } else {
                if (lastName == null) firstName else "$firstName ${lastName}"
            }
        }
    }

}
