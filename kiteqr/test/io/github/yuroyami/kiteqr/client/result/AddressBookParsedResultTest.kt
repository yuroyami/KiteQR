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

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.Result
import kotlin.test.*

/**
 * Tests [AddressBookParsedResult].
 *
 * @author Sean Owen
 */
class AddressBookParsedResultTest {

  @Test
  fun testAddressBookDocomo() {
    doTest("MECARD:N:Sean Owen;;", null, arrayOf("Sean Owen"),
        null, null, null, null, null, null, null, null, null)
    doTest("MECARD:NOTE:ZXing Team;N:Sean Owen;URL:google.com;EMAIL:srowen@example.org;;",
        null, arrayOf("Sean Owen"), null, null, arrayOf("srowen@example.org"), null, null, null,
        arrayOf("google.com"), null, "ZXing Team")
  }

  @Test
  fun testAddressBookAU() {
    doTest("MEMORY:foo\r\nNAME1:Sean\r\nTEL1:+12125551212\r\n",
        null, arrayOf("Sean"), null, null, null, arrayOf("+12125551212"), null, null, null, null, "foo")
  }

  @Test
  fun testVCard() {
    doTest("BEGIN:VCARD\r\nADR;HOME:123 Main St\r\nVERSION:2.1\r\nN:Owen;Sean\r\nEND:VCARD",
           null, arrayOf("Sean Owen"), null, arrayOf("123 Main St"),
           null, null, null, null, null, null, null)
  }

  @Test
  fun testVCardFullN() {
    doTest("BEGIN:VCARD\r\nVERSION:2.1\r\nN:Owen;Sean;T;Mr.;Esq.\r\nEND:VCARD",
           null, arrayOf("Mr. Sean T Owen Esq."), null, null, null, null, null, null, null, null, null)
  }

  @Test
  fun testVCardFullN2() {
    doTest("BEGIN:VCARD\r\nVERSION:2.1\r\nN:Owen;Sean;;;\r\nEND:VCARD",
           null, arrayOf("Sean Owen"), null, null, null, null, null, null, null, null, null)
  }

  @Test
  fun testVCardFullN3() {
    doTest("BEGIN:VCARD\r\nVERSION:2.1\r\nN:;Sean;;;\r\nEND:VCARD",
           null, arrayOf("Sean"), null, null, null, null, null, null, null, null, null)
  }

  @Test
  fun testVCardCaseInsensitive() {
    doTest("begin:vcard\r\nadr;HOME:123 Main St\r\nVersion:2.1\r\nn:Owen;Sean\r\nEND:VCARD",
           null, arrayOf("Sean Owen"), null, arrayOf("123 Main St"),
           null, null, null, null, null, null, null)
  }

  @Test
  fun testEscapedVCard() {
    doTest("BEGIN:VCARD\r\nADR;HOME:123\\;\\\\ Main\\, St\\nHome\r\nVERSION:2.1\r\nN:Owen;Sean\r\nEND:VCARD",
           null, arrayOf("Sean Owen"), null, arrayOf("123;\\ Main, St\nHome"),
           null, null, null, null, null, null, null)
  }

  @Test
  fun testBizcard() {
    doTest("BIZCARD:N:Sean;X:Owen;C:Google;A:123 Main St;M:+12125551212;E:srowen@example.org;",
        null, arrayOf("Sean Owen"), null, arrayOf("123 Main St"), arrayOf("srowen@example.org"),
        arrayOf("+12125551212"), null, "Google", null, null, null)
  }

  @Test
  fun testSeveralAddresses() {
    doTest("MECARD:N:Foo Bar;ORG:Company;TEL:5555555555;EMAIL:foo.bar@xyz.com;ADR:City, 10001;" +
           "ADR:City, 10001;NOTE:This is the memo.;;",
           null, arrayOf("Foo Bar"), null, arrayOf("City, 10001", "City, 10001"),
           arrayOf("foo.bar@xyz.com"),
           arrayOf("5555555555" ), null, "Company", null, null, "This is the memo.")
  }

  @Test
  fun testQuotedPrintable() {
    doTest("BEGIN:VCARD\r\nADR;HOME;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:;;" +
           "=38=38=20=4C=79=6E=62=72=6F=6F=6B=0D=0A=43=\r\n" +
           "=4F=20=36=39=39=\r\n" +
           "=39=39;;;\r\nEND:VCARD",
           null, null, null, arrayOf("88 Lynbrook\r\nCO 69999"),
           null, null, null, null, null, null, null)
  }

  @Test
  fun testVCardEscape() {
    doTest("BEGIN:VCARD\r\nNOTE:foo\\nbar\r\nEND:VCARD",
           null, null, null, null, null, null, null, null, null, null, "foo\nbar")
    doTest("BEGIN:VCARD\r\nNOTE:foo\\;bar\r\nEND:VCARD",
               null, null, null, null, null, null, null, null, null, null, "foo;bar")
    doTest("BEGIN:VCARD\r\nNOTE:foo\\\\bar\r\nEND:VCARD",
                   null, null, null, null, null, null, null, null, null, null, "foo\\bar")
    doTest("BEGIN:VCARD\r\nNOTE:foo\\,bar\r\nEND:VCARD",
                       null, null, null, null, null, null, null, null, null, null, "foo,bar")
  }

  @Test
  fun testVCardValueURI() {
    doTest("BEGIN:VCARD\r\nTEL;VALUE=uri:tel:+1-555-555-1212\r\nEND:VCARD",
        null, null, null, null, null, arrayOf( "+1-555-555-1212" ), arrayOf<String?>( null ),
        null, null, null, null)

    doTest("BEGIN:VCARD\r\nN;VALUE=text:Owen;Sean\r\nEND:VCARD",
        null, arrayOf("Sean Owen"), null, null, null, null, null, null, null, null, null)
  }

  @Test
  fun testVCardTypes() {
    doTest("BEGIN:VCARD\r\nTEL;HOME:\r\nTEL;WORK:10\r\nTEL:20\r\nTEL;CELL:30\r\nEND:VCARD",
           null, null, null, null, null, arrayOf( "10", "20", "30" ),
           arrayOf( "WORK", null, "CELL" ), null, null, null, null)
  }

  private fun doTest(
      contents: String,
      title: String?,
      names: Array<out String?>?,
      pronunciation: String?,
      addresses: Array<out String?>?,
      emails: Array<out String?>?,
      phoneNumbers: Array<out String?>?,
      phoneTypes: Array<out String?>?,
      org: String?,
      urls: Array<out String?>?,
      birthday: String?,
      note: String?,
  ) {
    val fakeResult = Result(contents, null, null, BarcodeFormat.QR_CODE)
    val result = ResultParser.parseResult(fakeResult)
    assertSame(ParsedResultType.ADDRESSBOOK, result.getType())
    val addressResult = result as AddressBookParsedResult
    assertEquals(title, addressResult.getTitle())
    assertEquals(names?.toList(), addressResult.getNames()?.toList())
    assertEquals(pronunciation, addressResult.getPronunciation())
    assertEquals(addresses?.toList(), addressResult.getAddresses()?.toList())
    assertEquals(emails?.toList(), addressResult.getEmails()?.toList())
    assertEquals(phoneNumbers?.toList(), addressResult.getPhoneNumbers()?.toList())
    assertEquals(phoneTypes?.toList(), addressResult.getPhoneTypes()?.toList())
    assertEquals(org, addressResult.getOrg())
    assertEquals(urls?.toList(), addressResult.getURLs()?.toList())
    assertEquals(birthday, addressResult.getBirthday())
    assertEquals(note, addressResult.getNote())
  }

}
