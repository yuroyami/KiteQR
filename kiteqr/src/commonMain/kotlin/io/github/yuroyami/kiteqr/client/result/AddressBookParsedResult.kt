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
// Ported to Kotlin for KiteQR from ZXing core/.../AddressBookParsedResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * Represents a parsed result that encodes contact information, like that in an address book
 * entry.
 *
 * @author Sean Owen
 */
class AddressBookParsedResult(
    private val names: Array<String?>?,
    private val nicknames: Array<String?>?,
    private val pronunciation: String?,
    private val phoneNumbers: Array<String?>?,
    private val phoneTypes: Array<String?>?,
    private val emails: Array<String?>?,
    private val emailTypes: Array<String?>?,
    private val instantMessenger: String?,
    private val note: String?,
    private val addresses: Array<String?>?,
    private val addressTypes: Array<String?>?,
    private val org: String?,
    private val birthday: String?,
    private val title: String?,
    private val urls: Array<String?>?,
    private val geo: Array<String?>?
) : ParsedResult(ParsedResultType.ADDRESSBOOK) {

    constructor(
        names: Array<String?>?,
        phoneNumbers: Array<String?>?,
        phoneTypes: Array<String?>?,
        emails: Array<String?>?,
        emailTypes: Array<String?>?,
        addresses: Array<String?>?,
        addressTypes: Array<String?>?
    ) : this(
        names,
        null,
        null,
        phoneNumbers,
        phoneTypes,
        emails,
        emailTypes,
        null,
        null,
        addresses,
        addressTypes,
        null,
        null,
        null,
        null,
        null
    )

    init {
        if (phoneNumbers != null && phoneTypes != null && phoneNumbers.size != phoneTypes.size) {
            throw IllegalArgumentException("Phone numbers and types lengths differ")
        }
        if (emails != null && emailTypes != null && emails.size != emailTypes.size) {
            throw IllegalArgumentException("Emails and types lengths differ")
        }
        if (addresses != null && addressTypes != null && addresses.size != addressTypes.size) {
            throw IllegalArgumentException("Addresses and types lengths differ")
        }
    }

    fun getNames(): Array<String?>? = names

    fun getNicknames(): Array<String?>? = nicknames

    /**
     * In Japanese, the name is written in kanji, which can have multiple readings. Therefore a hint
     * is often provided, called furigana, which spells the name phonetically.
     *
     * @return The pronunciation of the getNames() field, often in hiragana or katakana.
     */
    fun getPronunciation(): String? = pronunciation

    fun getPhoneNumbers(): Array<String?>? = phoneNumbers

    /**
     * @return optional descriptions of the type of each phone number. It could be like "HOME", but,
     *  there is no guaranteed or standard format.
     */
    fun getPhoneTypes(): Array<String?>? = phoneTypes

    fun getEmails(): Array<String?>? = emails

    /**
     * @return optional descriptions of the type of each e-mail. It could be like "WORK", but,
     *  there is no guaranteed or standard format.
     */
    fun getEmailTypes(): Array<String?>? = emailTypes

    fun getInstantMessenger(): String? = instantMessenger

    fun getNote(): String? = note

    fun getAddresses(): Array<String?>? = addresses

    /**
     * @return optional descriptions of the type of each e-mail. It could be like "WORK", but,
     *  there is no guaranteed or standard format.
     */
    fun getAddressTypes(): Array<String?>? = addressTypes

    fun getTitle(): String? = title

    fun getOrg(): String? = org

    fun getURLs(): Array<String?>? = urls

    /**
     * @return birthday formatted as yyyyMMdd (e.g. 19780917)
     */
    fun getBirthday(): String? = birthday

    /**
     * @return a location as a latitude/longitude pair
     */
    fun getGeo(): Array<String?>? = geo

    override fun getDisplayResult(): String {
        val result = StringBuilder(100)
        maybeAppend(names, result)
        maybeAppend(nicknames, result)
        maybeAppend(pronunciation, result)
        maybeAppend(title, result)
        maybeAppend(org, result)
        maybeAppend(addresses, result)
        maybeAppend(phoneNumbers, result)
        maybeAppend(emails, result)
        maybeAppend(instantMessenger, result)
        maybeAppend(urls, result)
        maybeAppend(birthday, result)
        maybeAppend(geo, result)
        maybeAppend(note, result)
        return result.toString()
    }

}
