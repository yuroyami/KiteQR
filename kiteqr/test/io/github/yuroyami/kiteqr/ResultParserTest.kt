/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.client.result.AddressBookParsedResult
import io.github.yuroyami.kiteqr.client.result.CalendarParsedResult
import io.github.yuroyami.kiteqr.client.result.EmailAddressParsedResult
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
}
