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
 * Tests [SMSParsedResult].
 *
 * @author Sean Owen
 */
class SMSMMSParsedResultTest {

  @Test
  fun testSMS() {
    doTest("sms:+15551212", "+15551212", null, null, null, "sms:+15551212")
    doTest("sms:+15551212?subject=foo&body=bar", "+15551212", "foo", "bar", null,
           "sms:+15551212?body=bar&subject=foo")
    doTest("sms:+15551212;via=999333", "+15551212", null, null, "999333",
           "sms:+15551212;via=999333")
  }

  @Test
  fun testMMS() {
    doTest("mms:+15551212", "+15551212", null, null, null, "sms:+15551212")
    doTest("mms:+15551212?subject=foo&body=bar", "+15551212", "foo", "bar", null,
           "sms:+15551212?body=bar&subject=foo")
    doTest("mms:+15551212;via=999333", "+15551212", null, null, "999333",
           "sms:+15551212;via=999333")
  }

  private fun doTest(
      contents: String,
      number: String,
      subject: String?,
      body: String?,
      via: String?,
      parsedURI: String,
  ) {
    val fakeResult = Result(contents, null, null, BarcodeFormat.QR_CODE)
    val result = ResultParser.parseResult(fakeResult)
    assertSame(ParsedResultType.SMS, result.getType())
    val smsResult = result as SMSParsedResult
    assertContentEquals(arrayOf( number ), smsResult.getNumbers())
    assertEquals(subject, smsResult.getSubject())
    assertEquals(body, smsResult.getBody())
    assertContentEquals(arrayOf( via ), smsResult.getVias())
    assertEquals(parsedURI, smsResult.getSMSURI())
  }

}
