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
        result.append(plain(latitude))
        result.append(',')
        result.append(plain(longitude))
        if (altitude != 0.0) {
            result.append(',')
            result.append(plain(altitude))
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
        result.append(plain(latitude))
        result.append(", ")
        result.append(plain(longitude))
        if (altitude != 0.0) {
            result.append(", ")
            result.append(plain(altitude))
            result.append('m')
        }
        if (query != null) {
            result.append(" (")
            result.append(query)
            result.append(')')
        }
        return result.toString()
    }

    private companion object {
        /**
         * [value] without an exponent, which a geo URI cannot have, and always with a decimal point:
         * JavaScript writes 1.0 as "1", the other targets do not.
         */
        fun plain(value: Double): String {
            val text = withoutExponent(value.toString())
            return if ('.' in text) text else "$text.0"
        }

        private fun withoutExponent(text: String): String {
            val e = text.indexOfFirst { it == 'e' || it == 'E' }
            if (e < 0) {
                return text
            }
            val sign = if (text[0] == '-') "-" else ""
            val mantissa = text.substring(sign.length, e)
            val point = mantissa.indexOf('.')
            val digits = mantissa.replace(".", "")
            // Where the point goes, counted in digits
            val position = (if (point < 0) mantissa.length else point) + text.substring(e + 1).toInt()
            return sign + when {
                position <= 0 -> "0." + "0".repeat(-position) + digits.trimEnd('0').ifEmpty { "0" }
                position >= digits.length -> digits + "0".repeat(position - digits.length)
                else -> digits.substring(0, position) + "." + digits.substring(position)
            }
        }
    }

}
