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
// Ported to Kotlin for KiteQR from ZXing core/.../CalendarParsedResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * Represents a parsed result that encodes a calendar event at a certain time, optionally
 * with attendees and a location.
 *
 */
class CalendarParsedResult(
    private val summary: String?,
    startString: String?,
    endString: String?,
    durationString: String?,
    private val location: String?,
    private val organizer: String?,
    private val attendees: Array<String?>?,
    private val description: String?,
    private val latitude: Double,
    private val longitude: Double
) : ParsedResult(ParsedResultType.CALENDAR) {

    private val start: Long
    private val startAllDay: Boolean
    private val end: Long
    private val endAllDay: Boolean

    init {
        try {
            this.start = parseDate(startString!!)
        } catch (pe: ParseException) {
            throw IllegalArgumentException(pe.toString())
        }

        if (endString == null) {
            val durationMS = parseDurationMS(durationString)
            end = if (durationMS < 0L) -1L else start + durationMS
            endAllDay = startString.length == 8 && durationMS >= 0L && durationMS % MILLIS_PER_DAY == 0L
        } else {
            try {
                this.end = parseDate(endString)
            } catch (pe: ParseException) {
                throw IllegalArgumentException(pe.toString())
            }
            endAllDay = endString.length == 8
        }

        this.startAllDay = startString.length == 8
    }

    fun getSummary(): String? = summary

    /**
     * @return start time
     * @see getEndTimestamp
     */
    fun getStartTimestamp(): Long = start

    /**
     * @return true if start time was specified as a whole day
     */
    fun isStartAllDay(): Boolean = startAllDay

    /**
     * @return event end, or -1 if event has no duration
     * @see getStartTimestamp
     */
    fun getEndTimestamp(): Long = end

    /**
     * @return true if end time was specified as a whole day
     */
    fun isEndAllDay(): Boolean = endAllDay

    fun getLocation(): String? = location

    fun getOrganizer(): String? = organizer

    fun getAttendees(): Array<String?>? = attendees

    fun getDescription(): String? = description

    fun getLatitude(): Double = latitude

    fun getLongitude(): Double = longitude

    override fun getDisplayResult(): String {
        val result = StringBuilder(100)
        maybeAppend(summary, result)
        maybeAppend(format(startAllDay, start), result)
        maybeAppend(format(endAllDay, end), result)
        maybeAppend(location, result)
        maybeAppend(organizer, result)
        maybeAppend(attendees, result)
        maybeAppend(description, result)
        return result.toString()
    }

    companion object {

        private val RFC2445_DURATION =
            Regex("P(?:(\\d+)W)?(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?")
        private val RFC2445_DURATION_FIELD_UNITS = longArrayOf(
            7 * 24 * 60 * 60 * 1000L, // 1 week
            24 * 60 * 60 * 1000L, // 1 day
            60 * 60 * 1000L, // 1 hour
            60 * 1000L, // 1 minute
            1000L, // 1 second
        )

        private val DATE_TIME = Regex("[0-9]{8}(T[0-9]{6}Z?)?")

        private const val MILLIS_PER_DAY = 24 * 60 * 60 * 1000L

        /**
         * Parses a string as a date. RFC 2445 allows the start and end fields to be of type DATE (e.g. 20081021)
         * or DATE-TIME (e.g. 20081021T123000 for local time, or 20081021T123000Z for UTC).
         *
         * Pure-Kotlin port: the original JVM code used java.text.SimpleDateFormat together
         * with the JVM default TimeZone to apply a local-time correction for the trailing-Z
         * (UTC) form. Common Kotlin has no access to a host TimeZone, so all timestamps are
         * computed against GMT/UTC. For the all-day (length 8) and trailing-Z forms this
         * matches the JVM exactly; for bare local-time DATE-TIME strings the result is the
         * UTC interpretation rather than the host-local one.
         *
         * @param when The string to parse
         * @throws ParseException if not able to parse as a date
         */
        private fun parseDate(`when`: String): Long {
            if (!DATE_TIME.matches(`when`)) {
                throw ParseException(`when`, 0)
            }
            if (`when`.length == 8) {
                // Show only year/month/day. For dates without a time, for purposes of interacting
                // with Android, the resulting timestamp needs to be midnight of that day in GMT.
                return parseYyyyMMdd(`when`)
            }
            // The when string can be local time, or UTC if it ends with a Z
            if (`when`.length == 16 && `when`[15] == 'Z') {
                return parseDateTimeString(`when`.substring(0, 15))
            }
            return parseDateTimeString(`when`)
        }

        private fun format(allDay: Boolean, date: Long): String? {
            if (date < 0L) {
                return null
            }
            // Original used java.text.DateFormat MEDIUM (locale-dependent). Common Kotlin has no
            // locale-aware DateFormat; render a deterministic, locale-independent representation.
            return formatTimestamp(date, allDay)
        }

        private fun parseDurationMS(durationString: CharSequence?): Long {
            if (durationString == null) {
                return -1L
            }
            val m = RFC2445_DURATION.matchEntire(durationString)
            if (m == null) {
                return -1L
            }
            var durationMS = 0L
            for (i in RFC2445_DURATION_FIELD_UNITS.indices) {
                val fieldValue = m.groupValues.getOrNull(i + 1)
                if (fieldValue != null && fieldValue.isNotEmpty()) {
                    durationMS += RFC2445_DURATION_FIELD_UNITS[i] * fieldValue.toInt()
                }
            }
            return durationMS
        }

        private fun parseDateTimeString(dateTimeString: String): Long {
            // Expects "yyyyMMdd'T'HHmmss" (15 chars). Interpreted as UTC (see parseDate note).
            try {
                val year = dateTimeString.substring(0, 4).toInt()
                val month = dateTimeString.substring(4, 6).toInt()
                val day = dateTimeString.substring(6, 8).toInt()
                // dateTimeString[8] == 'T'
                val hour = dateTimeString.substring(9, 11).toInt()
                val minute = dateTimeString.substring(11, 13).toInt()
                val second = dateTimeString.substring(13, 15).toInt()
                if (!isDate(year, month, day) || hour > 23 || minute > 59 || second > 60) { // 60 is a leap second
                    throw ParseException(dateTimeString, 0)
                }
                val days = daysFromCivil(year, month, day)
                return days * MILLIS_PER_DAY +
                    hour * 60L * 60L * 1000L +
                    minute * 60L * 1000L +
                    second * 1000L
            } catch (e: NumberFormatException) {
                throw ParseException(dateTimeString, 0)
            }
        }

        private fun parseYyyyMMdd(value: String): Long {
            try {
                val year = value.substring(0, 4).toInt()
                val month = value.substring(4, 6).toInt()
                val day = value.substring(6, 8).toInt()
                if (!isDate(year, month, day)) {
                    throw ParseException(value, 0)
                }
                return daysFromCivil(year, month, day) * MILLIS_PER_DAY
            } catch (e: NumberFormatException) {
                throw ParseException(value, 0)
            }
        }

        private fun isDate(year: Int, month: Int, day: Int): Boolean {
            val days = when (month) {
                1, 3, 5, 7, 8, 10, 12 -> 31
                4, 6, 9, 11 -> 30
                2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
                else -> 0
            }
            return day in 1..days
        }

        // Howard Hinnant's days-from-civil algorithm: days since 1970-01-01 (UTC).
        private fun daysFromCivil(y: Int, m: Int, d: Int): Long {
            val yy = if (m <= 2) y - 1 else y
            val era = (if (yy >= 0) yy else yy - 399) / 400
            val yoe = (yy - era * 400).toLong() // [0, 399]
            val doy = ((153 * (if (m > 2) m - 3 else m + 9) + 2) / 5 + d - 1).toLong() // [0, 365]
            val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy // [0, 146096]
            return era * 146097L + doe - 719468L
        }

        private fun formatTimestamp(date: Long, allDay: Boolean): String {
            var days = date / MILLIS_PER_DAY
            var rem = date % MILLIS_PER_DAY
            if (rem < 0) {
                rem += MILLIS_PER_DAY
                days -= 1
            }
            val civil = civilFromDays(days)
            val year = civil[0]
            val month = civil[1]
            val day = civil[2]
            if (allDay) {
                return pad4(year) + '-' + pad2(month) + '-' + pad2(day)
            }
            val totalSeconds = rem / 1000L
            val hour = (totalSeconds / 3600L).toInt()
            val minute = ((totalSeconds % 3600L) / 60L).toInt()
            val second = (totalSeconds % 60L).toInt()
            return pad4(year) + '-' + pad2(month) + '-' + pad2(day) + ' ' +
                pad2(hour) + ':' + pad2(minute) + ':' + pad2(second)
        }

        // Inverse of daysFromCivil: returns [year, month, day].
        private fun civilFromDays(z0: Long): IntArray {
            val z = z0 + 719468L
            val era = (if (z >= 0) z else z - 146096) / 146097
            val doe = z - era * 146097 // [0, 146096]
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365 // [0, 399]
            val y = yoe + era * 400
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100) // [0, 365]
            val mp = (5 * doy + 2) / 153 // [0, 11]
            val d = (doy - (153 * mp + 2) / 5 + 1).toInt() // [1, 31]
            val m = (if (mp < 10) mp + 3 else mp - 9).toInt() // [1, 12]
            val year = (if (m <= 2) y + 1 else y).toInt()
            return intArrayOf(year, m, d)
        }

        private fun pad2(v: Int): String {
            return if (v < 10) "0$v" else v.toString()
        }

        private fun pad4(v: Int): String {
            val s = v.toString()
            return when (s.length) {
                1 -> "000$s"
                2 -> "00$s"
                3 -> "0$s"
                else -> s
            }
        }
    }

}

/**
 * Pure-Kotlin stand-in for java.text.ParseException, used internally to mirror the
 * exception-based control flow of the original CalendarParsedResult.
 */
internal class ParseException(message: String, val errorOffset: Int) : Exception(message)
