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
 * Tests [ISBNParsedResult].
 *
 * @author Sean Owen
 */
class ISBNParsedResultTest {

  @Test
  fun testISBN() {
    doTest("9784567890123")
  }

  private fun doTest(contents: String) {
    val fakeResult = Result(contents, null, null, BarcodeFormat.EAN_13)
    val result = ResultParser.parseResult(fakeResult)
    assertSame(ParsedResultType.ISBN, result.getType())
    val isbnResult = result as ISBNParsedResult
    assertEquals(contents, isbnResult.getISBN())
  }

}
