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
 * Tests [GeoParsedResult].
 *
 * @author Sean Owen
 */
class GeoParsedResultTest {

  private val EPSILON = 1.0E-10

  @Test
  fun testGeo() {
    doTest("geo:1,2", 1.0, 2.0, 0.0, null, "geo:1.0,2.0")
    doTest("geo:80.33,-32.3344,3.35", 80.33, -32.3344, 3.35, null, null)
    doTest("geo:-20.33,132.3344,0.01", -20.33, 132.3344, 0.01, null, null)
    doTest("geo:-20.33,132.3344,0.01?q=foobar", -20.33, 132.3344, 0.01, "q=foobar", null)
    doTest("GEO:-20.33,132.3344,0.01?q=foobar", -20.33, 132.3344, 0.01, "q=foobar", null)
  }

  private fun doTest(
      contents: String,
      latitude: Double,
      longitude: Double,
      altitude: Double,
      query: String?,
      uri: String?,
  ) {
    val fakeResult = Result(contents, null, null, BarcodeFormat.QR_CODE)
    val result = ResultParser.parseResult(fakeResult)
    assertSame(ParsedResultType.GEO, result.getType())
    val geoResult = result as GeoParsedResult
    assertEquals(latitude, geoResult.getLatitude(), EPSILON)
    assertEquals(longitude, geoResult.getLongitude(), EPSILON)
    assertEquals(altitude, geoResult.getAltitude(), EPSILON)
    assertEquals(query, geoResult.getQuery())
    assertEquals(uri ?: contents.lowercase(), geoResult.getGeoURI())
  }

}
