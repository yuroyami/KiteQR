/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.client.result.AddressBookParsedResult
import io.github.yuroyami.kiteqr.client.result.CalendarParsedResult
import io.github.yuroyami.kiteqr.client.result.EmailAddressParsedResult
import io.github.yuroyami.kiteqr.client.result.ExpandedProductParsedResult
import io.github.yuroyami.kiteqr.client.result.GeoParsedResult
import io.github.yuroyami.kiteqr.client.result.ParsedResult
import io.github.yuroyami.kiteqr.client.result.ParsedResultType
import io.github.yuroyami.kiteqr.client.result.ResultParser
import io.github.yuroyami.kiteqr.client.result.URIParsedResult
import io.github.yuroyami.kiteqr.client.result.VINParsedResult
import io.github.yuroyami.kiteqr.client.result.WifiParsedResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class ResultParserTest {

    private fun parse(text: String, format: BarcodeFormat = BarcodeFormat.QR_CODE): ParsedResult =
        ResultParser.parseResult(Result(text, null, null, format))

    @Test
    fun wifi_field_names_inside_a_value() {
        for ((text, ssid) in listOf(
            "WIFI:T:WPA;S:SHOP:2G;P:secret;;" to "SHOP:2G",
            "WIFI:T:WPA;S:Guest HP:3;P:secret;;" to "Guest HP:3",
            "WIFI:T:WPA;S:Cafe\\;P:guest;P:secret;;" to "Cafe;P:guest",
            "WIFI:S:NET:1;T:WPA;P:secret;;" to "NET:1",
            "WIFI:S:Home;T:WPA; P:secret;;" to "Home",
        )) {
            val wifi = parse(text) as WifiParsedResult
            assertEquals(ssid, wifi.getSsid())
            assertEquals("secret", wifi.getPassword())
            assertEquals("WPA", wifi.getNetworkEncryption())
        }
    }

    @Test
    fun mecard_field_names_inside_a_value() {
        val pin = parse("MECARD:NOTE:Door PIN:1234;N:Sean Owen;TEL:5551212;;") as AddressBookParsedResult
        assertEquals(listOf<String?>("Sean Owen"), pin.getNames()?.toList())
        val hotel = parse("MECARD:N:Owen;NOTE:HOTEL:12 rooms;TEL:5551212;;") as AddressBookParsedResult
        assertEquals(listOf<String?>("5551212"), hotel.getPhoneNumbers()?.toList())
        val au = parse("MEMORY:foo\r\nNAME1:Sean\r\nTEL1:5551212\r\n") as AddressBookParsedResult
        assertEquals(listOf<String?>("Sean"), au.getNames()?.toList())
        assertEquals(listOf<String?>("5551212"), au.getPhoneNumbers()?.toList())
    }

    @Test
    fun calendar_uses_the_event_only() {
        val zone = "BEGIN:VTIMEZONE\nTZID:Europe/Berlin\nBEGIN:DAYLIGHT\nDTSTART:19700329T020000\nEND:DAYLIGHT\nEND:VTIMEZONE\n"
        val event = "BEGIN:VEVENT\nSUMMARY:Team meeting\nDTSTART:20270610T090000Z\n"
        val alarm = "BEGIN:VALARM\nTRIGGER:-PT15M\nDURATION:PT5M\nDESCRIPTION:Reminder\nEND:VALARM\n"
        val r = parse("BEGIN:VCALENDAR\n$zone${event}${alarm}LOCATION:Room 1\nEND:VEVENT\nEND:VCALENDAR") as CalendarParsedResult
        assertEquals(1812618000000L, r.getStartTimestamp()) // 2027-06-10T09:00:00Z
        assertTrue(r.getEndTimestamp() < 0)
        assertNull(r.getDescription())
        assertEquals("Room 1", r.getLocation())
    }

    @Test
    fun mailto_keeps_the_plus_sign_in_addresses() {
        val r = parse("mailto:bill+ietf@example.org?cc=bob+list@example.org&subject=hello+world") as EmailAddressParsedResult
        assertEquals(listOf<String?>("bill+ietf@example.org"), r.getTos()?.toList())
        assertEquals(listOf<String?>("bob+list@example.org"), r.getCCs()?.toList())
        assertEquals("hello world", r.getSubject())
        val to = parse("mailto:?to=a+b@example.org") as EmailAddressParsedResult
        assertEquals(listOf<String?>("a+b@example.org"), to.getTos()?.toList())
    }

    @Test
    fun vcard_group_names_and_uris() {
        fun card(vararg lines: String) =
            parse("BEGIN:VCARD\nVERSION:4.0\nN:Doe;Jane;;;\n${lines.joinToString("\n")}\nEND:VCARD") as AddressBookParsedResult

        val grouped = card(
            "item1.TEL;TYPE=CELL:+15555550126", "item2.ADR;TYPE=HOME:;;1 Example Street;Springfield;CA;95014;USA",
            "item3.URL:https://example.com", "item4.EMAIL:jane@example.com",
        )
        assertEquals(listOf<String?>("+15555550126"), grouped.getPhoneNumbers()?.toList())
        assertEquals(listOf<String?>("1 Example Street\nSpringfield\nCA\n95014\nUSA"), grouped.getAddresses()?.toList())
        assertEquals(listOf<String?>("https://example.com"), grouped.getURLs()?.toList())
        assertEquals(listOf<String?>("jane@example.com"), grouped.getEmails()?.toList())

        val uris = card("URL;VALUE=uri:http://example.com/", "TEL;VALUE=uri:tel:+1-555-555-0126", "GEO;VALUE=uri:geo:46.7,8.2")
        assertEquals(listOf<String?>("http://example.com/"), uris.getURLs()?.toList())
        assertEquals(listOf<String?>("+1-555-555-0126"), uris.getPhoneNumbers()?.toList())
        assertEquals(listOf<String?>("46.7", "8.2"), uris.getGeo()?.toList())
    }

    @Test
    fun vin_model_years() {
        for ((vin, year) in listOf(
            "1HGCM82693A000001" to 2003, "5YJSA1DG8DF000001" to 2013, "5YJSA1E22EF000001" to 2014,
            "5YJ3E1EA6LF000001" to 2020, "1FTFW1ED2PF000001" to 2023, "1HGCY1F36SA000001" to 2025,
            "1M8GDM9AXKP042788" to 1989, "LJCPCBLCX11000237" to 2001,
        )) {
            assertEquals(year, (parse(vin, BarcodeFormat.CODE_39) as VINParsedResult).getModelYear(), vin)
        }
    }

    @Test
    fun email_addresses() {
        for (text in listOf("a@b.co", "first.last@sub-domain.example.org", "a@b@example.org", "x@a--b.de")) {
            assertEquals(ParsedResultType.EMAIL_ADDRESS, parse(text).getType(), text)
        }
        for (text in listOf("a@b", "a@b.c", "a@.de", "a@-b.de", "a@b-.de", "a@b..de", "a@b.d1", "a@b.co.", "@b.co", "a@ü.de")) {
            assertTrue(parse(text).getType() != ParsedResultType.EMAIL_ADDRESS, text)
        }
    }

    /** One regex step per label overflowed the stack, which nothing can catch on Kotlin/Native. */
    @Test
    fun email_domain_with_very_many_labels() {
        assertEquals(ParsedResultType.TEXT, parse("a@" + "a.".repeat(100_000)).getType())
    }

    @Test
    fun user_in_host() {
        for (uri in listOf("http://yourbank.com@phisher.com", "http://yourbank.com:80@phisher.com/a", "http:foo@bar.com", "a.com:x@b/")) {
            assertTrue(parse(uri) !is URIParsedResult, uri)
        }
        for (uri in listOf("http://example.com/@user", "http://example.com/a@b", "https://example.com/?q=a@b.c/d", "http://@/x")) {
            assertTrue(parse(uri) is URIParsedResult, uri)
        }
    }

    @Test
    fun long_texts_do_not_take_quadratic_time() {
        for (unit in listOf("1234567890", "abcdefghij", "a::::::::")) {
            val time = measureTime { parse(unit.repeat(20_000)) }
            assertTrue(time < 5.seconds, "$unit: $time")
        }
    }

    private fun contact(vararg lines: String, end: String = "\n") =
        parse((listOf("BEGIN:VCARD", "N:Doe;Jane") + lines + "END:VCARD").joinToString(end)) as AddressBookParsedResult

    @Test
    fun vcard_escapes_are_read_in_one_pass() {
        assertEquals("Login CORP\\nina", contact("NOTE:Login CORP\\\\nina").getNote())
        assertEquals("C:\\new, two\nlines; $1", contact("NOTE:C:\\\\new\\, two\\nlines\\; $1").getNote())
        assertEquals("C:\\\nSales", contact("ORG:C:\\\\;Sales").getOrg())
        for (parameters in listOf("", ";ENCODING=QUOTED-PRINTABLE", ";ENCODING=\"QUOTED-PRINTABLE\"")) {
            val r = contact("ADR$parameters:;;Hill House\\; Gate 2;Springfield;;;")
            assertEquals("Hill House; Gate 2\nSpringfield", r.getAddresses()!![0])
        }
    }

    @Test
    fun vcard_lines_do_not_run_into_each_other() {
        for (end in listOf("\n", "\r\n")) {
            val soft = contact("NOTE;ENCODING=QUOTED-PRINTABLE:First floor=", "", "TEL:555", end = end)
            assertEquals("First floor", soft.getNote())
            assertEquals(listOf<String?>("555"), soft.getPhoneNumbers()?.toList())
            assertEquals("ab", contact("NOTE;ENCODING=QUOTED-PRINTABLE:a=", "b", end = end).getNote())
            val noColon = contact("TEL;HOME", "EMAIL:foo@example.com", end = end)
            assertNull(noColon.getPhoneNumbers())
            assertEquals(listOf<String?>("foo@example.com"), noColon.getEmails()?.toList())
        }
    }

    @Test
    fun vcard_parameters() {
        fun type(line: String) = contact(line).getPhoneTypes()!!.toList()
        assertEquals(listOf<String?>(null), type("TEL;PREF=1;:+15551234"))
        assertEquals(listOf<String?>(null), type("TEL;:+15551234"))
        assertEquals(listOf<String?>("HOME"), type("TEL;;HOME:+15551234"))
        assertEquals(listOf<String?>("cell"), type("TEL;TYPE=\"cell\":+15551234"))
        assertEquals(listOf<String?>("voice,home"), type("TEL;VALUE=uri;TYPE=\"voice,home\":tel:+1-555"))
        fun phone(value: String) = contact("TEL;VALUE=URI:$value").getPhoneNumbers()!!.single()
        assertEquals("+1-555", phone("tel:+1-555"))
        assertEquals("+15551234", phone("tel:%2B15551234"))
        assertEquals("sip:john doe@example.com", phone("sip:john doe@example.com"))
        assertEquals("tel:%2", phone("tel:%2"))
        for (line in listOf(
            "GEO:37.38;-122.08", "GEO:geo:37.38,-122.08", "GEO;VALUE=uri:geo:37.38,-122.08", "GEO:GEO:37.38,-122.08;u=35",
        )) {
            assertEquals(listOf<String?>("37.38", "-122.08"), contact(line).getGeo()?.toList(), line)
        }
    }

    @Test
    fun memory_in_a_text_is_no_contact() {
        assertEquals("FLASH MEMORY GmbH", contact("ORG:FLASH MEMORY GmbH", end = "\r\n").getOrg())
        assertEquals("a", (parse("BEGIN:VCARD\r\nN:a\r\nNOTE:x\r\nMEMORY:y\r\nEND:VCARD") as AddressBookParsedResult).getNames()!![0])
        assertEquals(ParsedResultType.CALENDAR, parse("BEGIN:VEVENT\r\nSUMMARY:MEMORY\r\nDTSTART:20270610T090000Z\r\nEND:VEVENT").getType())
        assertEquals(ParsedResultType.TEXT, parse("IN MEMORY OF\r\nJOHN DOE").getType())
    }

    private fun event(start: String, vararg more: String) =
        parse((listOf("BEGIN:VEVENT", "DTSTART:$start") + more + "END:VEVENT").joinToString("\n"))

    @Test
    fun impossible_dates_are_no_event() {
        for (date in listOf("20270610", "20280229", "20000229", "20270610T235959Z", "20161231T235960Z")) {
            assertEquals(ParsedResultType.CALENDAR, event(date).getType(), date)
        }
        for (date in listOf(
            "20271310", "20270010", "20270229", "21000229", "20270600", "20270431", "20270610T250000Z", "20270610T126000", "99999999T999999Z",
        )) {
            assertEquals(ParsedResultType.TEXT, event(date).getType(), date)
        }
    }

    @Test
    fun all_day_events_with_a_duration_end_all_day() {
        fun endAllDay(start: String, duration: String) = (event(start, "DURATION:$duration") as CalendarParsedResult).isEndAllDay()
        assertTrue(endAllDay("20270610", "P1D") && endAllDay("20270610", "P2W"))
        assertTrue(!endAllDay("20270610", "PT90M") && !endAllDay("20270610T090000Z", "P1D"))
        assertTrue(!(event("20270610") as CalendarParsedResult).isEndAllDay())
    }

    private fun uri(text: String) = (parse(text) as? URIParsedResult)?.getURI()

    @Test
    fun missing_http_and_control_characters() {
        for (text in listOf(
            "example.com/page", "example.com:8080/x", "en.wikipedia.org/wiki/Help:Contents", "example.com/search?q=a:b",
            "example.com:8080?x=1",
        )) {
            assertEquals("http://$text", uri(text))
            assertEquals("http://$text", uri("URLTO:Menu:$text"))
        }
        assertEquals("http://example.com:8080#top", uri("URL:example.com:8080#top"))
        assertEquals("mailbox:a/b?c#d", uri("mailbox:a/b?c#d"))
        for (text in listOf("https://example.com/\u0000", "\u0002https://example.com/", "URL:https://example.com/\u0004")) {
            assertEquals("https://example.com/", uri(text))
        }
        assertNull(uri("https://example.com/\u00A0"))
        for (text in listOf("Smith,John:42", "Total,EUR:100")) assertEquals(ParsedResultType.TEXT, parse(text).getType())
    }

    @Test
    fun misleading_links_stay_text() {
        for (text in listOf(
            "http://google.com@evil.example/", "URL:http://google.com@evil.example/", "URLTO:Google:http://google.com@evil.example/",
            "MEBKM:TITLE:Google;URL:http\\://google.com@evil.example/;;", "URL:google.com@evil.example/",
        )) {
            assertEquals(ParsedResultType.TEXT, parse(text).getType(), text)
        }
        val bookmark = parse("\uFEFFMEBKM:TITLE:Google;URL:google.com;;") as URIParsedResult
        assertEquals("Google" to "http://google.com", bookmark.getTitle() to bookmark.getURI())
    }

    @Test
    fun geo_uris() {
        val low = parse("geo:31.5,35.25,-430.5?q=Dead") as GeoParsedResult
        assertEquals(-430.5, low.getAltitude())
        assertEquals("geo:31.5,35.25,-430.5?q=Dead", low.getGeoURI())
        assertEquals("31.5, 35.25, -430.5m (q=Dead)", low.getDisplayResult())
        for (text in listOf("geo:51.4779,-0.0005", "geo:0.00001,9.45", "geo:-0.00000123,9.45", "geo:1.5,2.5,123456789.5")) {
            val uri = (parse(text) as GeoParsedResult).getGeoURI()
            assertEquals(text, uri)
        }
        assertTrue('E' !in (parse("geo:1.5,2.5,120000000") as GeoParsedResult).getGeoURI().uppercase().drop(3))
    }

    @Test
    fun vin_countries_are_iso_codes() {
        for ((vin, country) in listOf("KNDJ23AU7P7000001" to "KR", "SALWR2SE5RA000001" to "GB")) {
            assertEquals(country, (parse(vin, BarcodeFormat.CODE_39) as VINParsedResult).getCountryCode())
        }
    }

    @Test
    fun expanded_products() {
        fun product(text: String) = parse("(01)90614141000015$text", BarcodeFormat.RSS_EXPANDED) as ExpandedProductParsedResult
        for (n in 0..9) {
            assertEquals("12990" to "$n", product("(392$n)12990").run { getPrice() to getPriceIncrement() })
            val r = product("(393$n)97812990")
            assertEquals(Triple<String?, String?, String?>("12990", "$n", "978"), Triple(r.getPrice(), r.getPriceIncrement(), r.getPriceCurrency()))
        }
        for (ai in listOf("11", "13", "15", "17")) {
            assertTrue(product("($ai)261224") != product("($ai)261225"))
            assertEquals(product("($ai)261224").hashCode(), product("($ai)261224").hashCode())
        }
    }
}
