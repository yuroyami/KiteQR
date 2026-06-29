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
// Ported to Kotlin for KiteQR from ZXing core/.../GeoResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.Result

/**
 * Parses a "geo:" URI result, which specifies a location on the surface of
 * the Earth as well as an optional altitude above the surface. See
 * <a href="http://tools.ietf.org/html/draft-mayrhofer-geo-uri-00">
 * http://tools.ietf.org/html/draft-mayrhofer-geo-uri-00</a>.
 *
 * @author Sean Owen
 */
class GeoResultParser : ResultParser() {

    override fun parse(result: Result): GeoParsedResult? {
        val rawText: CharSequence = getMassagedText(result)
        val matcher = GEO_URL_PATTERN.matchEntire(rawText) ?: return null

        val query = group(matcher, 4)

        val latitude: Double
        val longitude: Double
        val altitude: Double
        try {
            latitude = group(matcher, 1)!!.toDouble()
            if (latitude > 90.0 || latitude < -90.0) {
                return null
            }
            longitude = group(matcher, 2)!!.toDouble()
            if (longitude > 180.0 || longitude < -180.0) {
                return null
            }
            if (group(matcher, 3) == null) {
                altitude = 0.0
            } else {
                altitude = group(matcher, 3)!!.toDouble()
                if (altitude < 0.0) {
                    return null
                }
            }
        } catch (ignored: NumberFormatException) {
            return null
        }
        return GeoParsedResult(latitude, longitude, altitude, query)
    }

    companion object {
        private val GEO_URL_PATTERN = Regex(
            "geo:([\\-0-9.]+),([\\-0-9.]+)(?:,([\\-0-9.]+))?(?:\\?(.*))?",
            RegexOption.IGNORE_CASE
        )

        // Mirrors Java's Matcher.group(n): null when the optional group did not participate.
        private fun group(match: MatchResult, index: Int): String? {
            val g = match.groups[index] ?: return null
            return g.value
        }
    }

}
