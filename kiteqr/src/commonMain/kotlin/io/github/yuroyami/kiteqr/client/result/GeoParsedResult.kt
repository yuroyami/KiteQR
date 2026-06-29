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
// Ported to Kotlin for KiteQR from ZXing core/.../GeoParsedResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * Represents a parsed result that encodes a geographic coordinate, with latitude,
 * longitude and altitude.
 *
 * @author Sean Owen
 */
class GeoParsedResult internal constructor(
    private val latitude: Double,
    private val longitude: Double,
    private val altitude: Double,
    private val query: String?
) : ParsedResult(ParsedResultType.GEO) {

    fun getGeoURI(): String {
        val result = StringBuilder()
        result.append("geo:")
        result.append(latitude)
        result.append(',')
        result.append(longitude)
        if (altitude > 0) {
            result.append(',')
            result.append(altitude)
        }
        if (query != null) {
            result.append('?')
            result.append(query)
        }
        return result.toString()
    }

    /**
     * @return latitude in degrees
     */
    fun getLatitude(): Double = latitude

    /**
     * @return longitude in degrees
     */
    fun getLongitude(): Double = longitude

    /**
     * @return altitude in meters. If not specified, in the geo URI, returns 0.0
     */
    fun getAltitude(): Double = altitude

    /**
     * @return query string associated with geo URI or null if none exists
     */
    fun getQuery(): String? = query

    override fun getDisplayResult(): String {
        val result = StringBuilder(20)
        result.append(latitude)
        result.append(", ")
        result.append(longitude)
        if (altitude > 0.0) {
            result.append(", ")
            result.append(altitude)
            result.append('m')
        }
        if (query != null) {
            result.append(" (")
            result.append(query)
            result.append(')')
        }
        return result.toString()
    }

}
