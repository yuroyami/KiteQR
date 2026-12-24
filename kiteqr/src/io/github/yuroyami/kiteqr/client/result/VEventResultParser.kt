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
// Ported to Kotlin for KiteQR from ZXing core/.../VEventResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.Result

/**
 * Partially implements the iCalendar format's "VEVENT" format for specifying a
 * calendar event. See RFC 2445. This supports SUMMARY, LOCATION, GEO, DTSTART and DTEND fields.
 *
 */
class VEventResultParser : ResultParser() {

    override fun parse(result: Result): CalendarParsedResult? {
        val rawText = getMassagedText(result)
        val vEventStart = rawText.indexOf("BEGIN:VEVENT")
        if (vEventStart < 0) {
            return null
        }

        // Only the event itself. A VTIMEZONE before it has its own DTSTART, and a VALARM in it its own DESCRIPTION.
        val vEventEnd = rawText.indexOf("END:VEVENT", vEventStart)
        val eventText = stripAlarms(
            if (vEventEnd < 0) rawText.substring(vEventStart) else rawText.substring(vEventStart, vEventEnd)
        )

        val summary = matchSingleVCardPrefixedField("SUMMARY", eventText)
        val start = matchSingleVCardPrefixedField("DTSTART", eventText)
        if (start == null) {
            return null
        }
        val end = matchSingleVCardPrefixedField("DTEND", eventText)
        val duration = matchSingleVCardPrefixedField("DURATION", eventText)
        val location = matchSingleVCardPrefixedField("LOCATION", eventText)
        val organizer = stripMailto(matchSingleVCardPrefixedField("ORGANIZER", eventText))

        val attendees = matchVCardPrefixedField("ATTENDEE", eventText)
        if (attendees != null) {
            for (i in attendees.indices) {
                attendees[i] = stripMailto(attendees[i])
            }
        }
        val description = matchSingleVCardPrefixedField("DESCRIPTION", eventText)

        val geoString = matchSingleVCardPrefixedField("GEO", eventText)
        val latitude: Double
        val longitude: Double
        if (geoString == null) {
            latitude = Double.NaN
            longitude = Double.NaN
        } else {
            val semicolon = geoString.indexOf(';')
            if (semicolon < 0) {
                return null
            }
            try {
                latitude = geoString.substring(0, semicolon).toDouble()
                longitude = geoString.substring(semicolon + 1).toDouble()
            } catch (ignored: NumberFormatException) {
                return null
            }
        }

        return try {
            CalendarParsedResult(
                summary,
                start,
                end,
                duration,
                location,
                organizer,
                attendees,
                description,
                latitude,
                longitude
            )
        } catch (ignored: IllegalArgumentException) {
            null
        }
    }

    companion object {
        private fun matchSingleVCardPrefixedField(prefix: CharSequence, rawText: String): String? {
            val values = VCardResultParser.matchSingleVCardPrefixedField(prefix, rawText, true, false)
            return if (values == null || values.isEmpty()) null else values[0]
        }

        private fun matchVCardPrefixedField(prefix: CharSequence, rawText: String): Array<String?>? {
            val values = VCardResultParser.matchVCardPrefixedField(prefix, rawText, true, false)
            if (values == null || values.isEmpty()) {
                return null
            }
            val size = values.size
            val result = arrayOfNulls<String>(size)
            for (i in 0 until size) {
                result[i] = values[i][0]
            }
            return result
        }

        private fun stripAlarms(text: String): String {
            val result = StringBuilder(text.length)
            var pos = 0
            var alarmStart = text.indexOf("BEGIN:VALARM")
            while (alarmStart >= 0) {
                result.append(text, pos, alarmStart)
                val alarmEnd = text.indexOf("END:VALARM", alarmStart)
                if (alarmEnd < 0) {
                    return result.toString()
                }
                pos = alarmEnd + "END:VALARM".length
                alarmStart = text.indexOf("BEGIN:VALARM", pos)
            }
            return result.append(text, pos, text.length).toString()
        }

        private fun stripMailto(s: String?): String? {
            var v = s
            if (v != null && (v.startsWith("mailto:") || v.startsWith("MAILTO:"))) {
                v = v.substring(7)
            }
            return v
        }
    }

}
