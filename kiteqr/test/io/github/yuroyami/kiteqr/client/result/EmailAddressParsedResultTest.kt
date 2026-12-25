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
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Tests [EmailAddressParsedResult].
 *
 * @author Sean Owen
 */
class EmailAddressParsedResultTest {

  @Test
  fun testEmailAddresses() {
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress(null))
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress(""))
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("123.365.com"))
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("abc.def.com"))
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("123@abcd.c"))
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("123@abcd"))
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("123@ab,cd.com"))
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("123@ab#cd.com"))
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("123@ab!#cd.com"))
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("123@ab_cd.com"))
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("123@-abcd.com"))
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("123@abcd-.com"))
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("123@abcd.c-m"))
    assertTrue(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("123@abcd.com"))
    assertTrue(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("123@ab-cd.com"))
    assertTrue(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("abc.456@ab-cd.com"))
    assertTrue(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("abc.456@ab-cd.BB-EZ-12.com"))
    assertTrue(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("建設省.456@ab-cd.com"))
    assertTrue(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("abc.Z456@ab-Cd9Z.co"))
    assertTrue(EmailDoCoMoResultParser.isBasicallyValidEmailAddress("建設省.aZ456@Ab-cd9Z.co"))
  }

  // A long run of address characters that never completes a valid domain must be rejected
  // quickly; the previous pattern backtracked super-linearly on such input.
  @Test
  fun testNoCatastrophicBacktracking() {
    val start = TimeSource.Monotonic.markNow()
    val sb = StringBuilder("x@")
    for (i in 0 until 5000) {
      sb.append('a')
    }
    assertFalse(EmailDoCoMoResultParser.isBasicallyValidEmailAddress(sb.toString()))
    assertTrue(start.elapsedNow() < 5.seconds)
  }

  @Test
  fun testEmailAddress() {
    doTest("srowen@example.org", "srowen@example.org", null, null)
    doTest("mailto:srowen@example.org", "srowen@example.org", null, null)
  }

  
  @Test
  fun testTos() {
    doTest("mailto:srowen@example.org,bob@example.org",
           arrayOf("srowen@example.org", "bob@example.org"),
           null, null, null, null)
    doTest("mailto:?to=srowen@example.org,bob@example.org",
           arrayOf("srowen@example.org", "bob@example.org"),
           null, null, null, null)
  }

  @Test
  fun testCCs() {
    doTest("mailto:?cc=srowen@example.org",
           null,
           arrayOf("srowen@example.org"),
           null, null, null)
    doTest("mailto:?cc=srowen@example.org,bob@example.org",
           null,
           arrayOf("srowen@example.org", "bob@example.org"),
           null, null, null)
  }

  @Test
  fun testBCCs() {
    doTest("mailto:?bcc=srowen@example.org",
           null, null,
           arrayOf("srowen@example.org"),
           null, null)
    doTest("mailto:?bcc=srowen@example.org,bob@example.org",
           null, null,
           arrayOf("srowen@example.org", "bob@example.org"),
           null, null)
  }

  @Test
  fun testAll() {
    doTest("mailto:bob@example.org?cc=foo@example.org&bcc=srowen@example.org&subject=baz&body=buzz",
           arrayOf("bob@example.org"),
           arrayOf("foo@example.org"),
           arrayOf("srowen@example.org"),
           "baz",
           "buzz")
  }

  @Test
  fun testEmailDocomo() {
    doTest("MATMSG:TO:srowen@example.org;;", "srowen@example.org", null, null)
    doTest("MATMSG:TO:srowen@example.org;SUB:Stuff;;", "srowen@example.org", "Stuff", null)
    doTest("MATMSG:TO:srowen@example.org;SUB:Stuff;BODY:This is some text;;", "srowen@example.org",
        "Stuff", "This is some text")
  }

  @Test
  fun testSMTP() {
    doTest("smtp:srowen@example.org", "srowen@example.org", null, null)
    doTest("SMTP:srowen@example.org", "srowen@example.org", null, null)
    doTest("smtp:srowen@example.org:foo", "srowen@example.org", "foo", null)
    doTest("smtp:srowen@example.org:foo:bar", "srowen@example.org", "foo", "bar")
  }

  private fun doTest(contents: String, to: String?, subject: String?, body: String?) {
    doTest(contents, arrayOf(to), null, null, subject, body)
  }

  private fun doTest(
      contents: String,
      tos: Array<out String?>?,
      ccs: Array<out String?>?,
      bccs: Array<out String?>?,
      subject: String?,
      body: String?,
  ) {
    val fakeResult = Result(contents, null, null, BarcodeFormat.QR_CODE)
    val result = ResultParser.parseResult(fakeResult)
    assertSame(ParsedResultType.EMAIL_ADDRESS, result.getType())
    val emailResult = result as EmailAddressParsedResult
    assertEquals(tos?.toList(), emailResult.getTos()?.toList())
    assertEquals(ccs?.toList(), emailResult.getCCs()?.toList())
    assertEquals(bccs?.toList(), emailResult.getBCCs()?.toList())
    assertEquals(subject, emailResult.getSubject())
    assertEquals(body, emailResult.getBody())
  }

}
