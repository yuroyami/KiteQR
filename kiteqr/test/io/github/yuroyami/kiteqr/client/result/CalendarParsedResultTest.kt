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
 * Tests [CalendarParsedResult].
 *
 * @author Sean Owen
 */
class CalendarParsedResultTest {

  private val EPSILON = 1.0E-10

  // The original formats with SimpleDateFormat, as yyyyMMdd'T'HHmmss'Z' in GMT.
  private fun formatGMT(timestamp: Long): String {
    val seconds = timestamp.floorDiv(1000L)
    val time = seconds.mod(86400L).toInt()
    // days since 0000-03-01
    val days = seconds.floorDiv(86400L) + 719468
    val era = days.floorDiv(146097L)
    val dayOfEra = days.mod(146097L)
    val yearOfEra = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36524 - dayOfEra / 146096) / 365
    val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
    val shifted = (5 * dayOfYear + 2) / 153
    val day = dayOfYear - (153 * shifted + 2) / 5 + 1
    val month = if (shifted < 10) shifted + 3 else shifted - 9
    val year = yearOfEra + era * 400 + (if (month <= 2) 1 else 0)
    fun two(value: Number) = value.toString().padStart(2, '0')
    return year.toString().padStart(4, '0') + two(month) + two(day) +
        'T' + two(time / 3600) + two(time / 60 % 60) + two(time % 60) + 'Z'
  }

  @Test
  fun testStartEnd() {
    doTest(
        "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" +
        "DTSTART:20080504T123456Z\r\n" +
        "DTEND:20080505T234555Z\r\n" +
        "END:VEVENT\r\nEND:VCALENDAR",
        null, null, null, "20080504T123456Z", "20080505T234555Z")
  }

  @Test
  fun testNoVCalendar() {
    doTest(
        "BEGIN:VEVENT\r\n" +
        "DTSTART:20080504T123456Z\r\n" +
        "DTEND:20080505T234555Z\r\n" +
        "END:VEVENT",
        null, null, null, "20080504T123456Z", "20080505T234555Z")
  }

  @Test
  fun testStart() {
    doTest(
        "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" +
        "DTSTART:20080504T123456Z\r\n" +
        "END:VEVENT\r\nEND:VCALENDAR",
        null, null, null, "20080504T123456Z", null)
  }

  @Test
  fun testDuration() {
    doTest(
        "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" +
        "DTSTART:20080504T123456Z\r\n" +
        "DURATION:P1D\r\n" +
        "END:VEVENT\r\nEND:VCALENDAR",
        null, null, null, "20080504T123456Z", "20080505T123456Z")
    doTest(
        "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" +
        "DTSTART:20080504T123456Z\r\n" +
        "DURATION:P1DT2H3M4S\r\n" +
        "END:VEVENT\r\nEND:VCALENDAR",
        null, null, null, "20080504T123456Z", "20080505T143800Z")
  }

  @Test
  fun testSummary() {
    doTest(
        "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" +
        "SUMMARY:foo\r\n" +
        "DTSTART:20080504T123456Z\r\n" +
        "END:VEVENT\r\nEND:VCALENDAR",
        null, "foo", null, "20080504T123456Z", null)
  }

  @Test
  fun testLocation() {
    doTest(
        "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" +
        "LOCATION:Miami\r\n" +
        "DTSTART:20080504T123456Z\r\n" +
        "END:VEVENT\r\nEND:VCALENDAR",
        null, null, "Miami", "20080504T123456Z", null)
  }

  @Test
  fun testDescription() {
    doTest(
        "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" +
        "DTSTART:20080504T123456Z\r\n" +
        "DESCRIPTION:This is a test\r\n" +
        "END:VEVENT\r\nEND:VCALENDAR",
        "This is a test", null, null, "20080504T123456Z", null)
    doTest(
        "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" +
        "DTSTART:20080504T123456Z\r\n" +
        "DESCRIPTION:This is a test\r\n\t with a continuation\r\n" +        
        "END:VEVENT\r\nEND:VCALENDAR",
        "This is a test with a continuation", null, null, "20080504T123456Z", null)
  }

  @Test
  fun testGeo() {
    doTest(
        "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" +
        "DTSTART:20080504T123456Z\r\n" +
        "GEO:-12.345;-45.678\r\n" +
        "END:VEVENT\r\nEND:VCALENDAR",
        null, null, null, "20080504T123456Z", null, null, null, -12.345, -45.678)
  }

  @Test
  fun testBadGeo() {
    // Not parsed as VEVENT
    val fakeResult = Result("BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" +
        "GEO:-12.345\r\n" +
        "END:VEVENT\r\nEND:VCALENDAR", null, null, BarcodeFormat.QR_CODE)
    val result = ResultParser.parseResult(fakeResult)
    assertSame(ParsedResultType.TEXT, result.getType())
  }

  @Test
  fun testOrganizer() {
    doTest(
        "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" +
        "DTSTART:20080504T123456Z\r\n" +
        "ORGANIZER:mailto:bob@example.org\r\n" +
        "END:VEVENT\r\nEND:VCALENDAR",
        null, null, null, "20080504T123456Z", null, "bob@example.org", null, Double.NaN, Double.NaN)
  }

  @Test
  fun testAttendees() {
    doTest(
        "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" +
        "DTSTART:20080504T123456Z\r\n" +
        "ATTENDEE:mailto:bob@example.org\r\n" +
        "ATTENDEE:mailto:alice@example.org\r\n" +
        "END:VEVENT\r\nEND:VCALENDAR",
        null, null, null, "20080504T123456Z", null, null,
        arrayOf("bob@example.org", "alice@example.org"), Double.NaN, Double.NaN)
  }

  @Test
  fun testVEventEscapes() {
    doTest("BEGIN:VEVENT\n" +
           "CREATED:20111109T110351Z\n" +
           "LAST-MODIFIED:20111109T170034Z\n" +
           "DTSTAMP:20111109T170034Z\n" +
           "UID:0f6d14ef-6cb7-4484-9080-61447ccdf9c2\n" +
           "SUMMARY:Summary line\n" +
           "CATEGORIES:Private\n" +
           "DTSTART;TZID=Europe/Vienna:20111110T110000\n" +
           "DTEND;TZID=Europe/Vienna:20111110T120000\n" +
           "LOCATION:Location\\, with\\, escaped\\, commas\n" +
           "DESCRIPTION:Meeting with a friend\\nlook at homepage first\\n\\n\n" +
           "  \\n\n" +
           "SEQUENCE:1\n" +
           "X-MOZ-GENERATION:1\n" +
           "END:VEVENT",
           "Meeting with a friend\nlook at homepage first\n\n\n  \n",
           "Summary line",
           "Location, with, escaped, commas",
           "20111110T110000Z",
           "20111110T120000Z")
  }

  @Test
  fun testAllDayValueDate() {
    doTest("BEGIN:VEVENT\n" +
           "DTSTART;VALUE=DATE:20111110\n" +
           "DTEND;VALUE=DATE:20111110\n" +
           "END:VEVENT",
           null, null, null, "20111110T000000Z", "20111110T000000Z")
  }

  private fun doTest(
      contents: String,
      description: String?,
      summary: String?,
      location: String?,
      startString: String,
      endString: String?,
  ) {
    doTest(contents, description, summary, location, startString, endString, null, null, Double.NaN, Double.NaN)
  }

  private fun doTest(
      contents: String,
      description: String?,
      summary: String?,
      location: String?,
      startString: String,
      endString: String?,
      organizer: String?,
      attendees: Array<out String?>?,
      latitude: Double,
      longitude: Double,
  ) {
    val fakeResult = Result(contents, null, null, BarcodeFormat.QR_CODE)
    val result = ResultParser.parseResult(fakeResult)
    assertSame(ParsedResultType.CALENDAR, result.getType())
    val calResult = result as CalendarParsedResult
    assertEquals(description, calResult.getDescription())
    assertEquals(summary, calResult.getSummary())
    assertEquals(location, calResult.getLocation())
    assertEquals(startString, formatGMT(calResult.getStartTimestamp()))
    assertEquals(endString, if (calResult.getEndTimestamp() < 0L) null else formatGMT(calResult.getEndTimestamp()))
    assertEquals(organizer, calResult.getOrganizer())
    assertEquals(attendees?.toList(), calResult.getAttendees()?.toList())
    assertEqualOrNaN(latitude, calResult.getLatitude())
    assertEqualOrNaN(longitude, calResult.getLongitude())
  }

  private fun assertEqualOrNaN(expected: Double, actual: Double) {
    if (expected.isNaN()) {
      assertTrue(actual.isNaN())
    } else {
      assertEquals(expected, actual, EPSILON)
    }
  }

}
