/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Byte-level checks on the generated charset tables, using values taken from
 * the JVM's own codecs (which is what upstream ZXing runs on).
 */
class CharsetCodecTest {

    private fun cs(name: String) = assertNotNull(KiteCharsets.forName(name), "no charset $name")

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test
    fun big5_decodes_duplicate_only_mappings() {
        // Big5 has code points reachable by two byte pairs. Only one of them is
        // produced when encoding, so a decode table derived by inverting the
        // encoder silently lost these. They decoded to U+FFFD instead.
        val big5 = cs("Big5")
        val expected = listOf(
            bytes(0xA1, 0x5A) to '＿',
            bytes(0xA1, 0xFE) to '╱',
            bytes(0xA2, 0x40) to '╲',
            bytes(0xA2, 0xCC) to '十', // 十
            bytes(0xA2, 0xCE) to '卅', // 卅
        )
        for ((raw, ch) in expected) {
            assertEquals(ch.toString(), big5.decode(raw), "Big5 decode of ${raw.hex()}")
        }
    }

    @Test
    fun big5_encode_still_matches_the_jvm() {
        // The duplicates above must NOT become the encoder's choice; the JVM
        // encodes these characters to the other pair.
        val big5 = cs("Big5")
        assertContentEquals(bytes(0xA1, 0xC4), big5.encode("＿"))
        assertContentEquals(bytes(0xA2, 0xAC), big5.encode("╱"))
        assertContentEquals(bytes(0xA2, 0xAD), big5.encode("╲"))
        assertContentEquals(bytes(0xA4, 0x51), big5.encode("十"))
        assertContentEquals(bytes(0xA4, 0xCA), big5.encode("卅"))
    }

    @Test
    fun shift_jis_keeps_its_asymmetric_aliases() {
        val sjis = cs("Shift_JIS")
        assertContentEquals(bytes(0x5C), sjis.encode("¥"))
        assertContentEquals(bytes(0x7E), sjis.encode("‾"))
        // and the byte still decodes to the primary code point
        assertEquals("\\", sjis.decode(bytes(0x5C)))
    }

    @Test
    fun gb18030_handles_four_byte_sequences() {
        val gb = cs("GB18030")
        // BMP code point with no 2-byte form: U+E7C7 -> 81 35 F4 37
        assertContentEquals(bytes(0x81, 0x35, 0xF4, 0x37), gb.encode("\uE7C7"))
        assertEquals("\uE7C7", gb.decode(bytes(0x81, 0x35, 0xF4, 0x37)))
        // U+9FA6 -> 82 35 8F 33
        assertContentEquals(bytes(0x82, 0x35, 0x8F, 0x33), gb.encode("龦"))
        assertEquals("龦", gb.decode(bytes(0x82, 0x35, 0x8F, 0x33)))
        // Supplementary plane: U+1D11E -> 94 32 BE 34
        val musicalG = "\uD834\uDD1E"   // U+1D11E, a surrogate pair
        assertContentEquals(bytes(0x94, 0x32, 0xBE, 0x34), gb.encode(musicalG))
        assertEquals(musicalG, gb.decode(bytes(0x94, 0x32, 0xBE, 0x34)))
        // 2-byte forms are untouched: the euro sign stays A2 E3
        assertContentEquals(bytes(0xA2, 0xE3), gb.encode("€"))
    }

    @Test
    fun gb18030_can_encode_reports_four_byte_coverage() {
        val gb = cs("GB18030")
        assertTrue(gb.canEncode("\uE7C7"), "4-byte BMP char should be encodable")
        assertTrue(gb.canEncode("\uD834\uDD1E"), "supplementary char should be encodable")
    }

    @Test
    fun gb18030_roundtrips_mixed_text() {
        val gb = cs("GB18030")
        val text = "汉字 ABC \uE7C7 \uD834\uDD1E 123"
        assertEquals(text, gb.decode(gb.encode(text)))
    }

    @Test
    fun unmappable_astral_char_yields_one_substitute() {
        // Sizing output from UTF-16 length rather than code points produced two
        // '?' bytes for a surrogate pair; the JVM produces one.
        for (name in listOf("ISO-8859-2", "ISO-8859-1", "US-ASCII", "Shift_JIS")) {
            val charset = cs(name)
            assertContentEquals(bytes(0x3F), charset.encode("\uD834\uDD1E"))
            assertContentEquals(bytes('A'.code, 0x3F, 'B'.code), charset.encode("A\uD834\uDD1EB"))
            assertFalse(charset.canEncode("\uD834\uDD1E"))
        }
    }

    @Test
    fun single_byte_tables_roundtrip_every_defined_byte() {
        for (name in listOf(
            "ISO-8859-2", "ISO-8859-3", "ISO-8859-4", "ISO-8859-5", "ISO-8859-6",
            "ISO-8859-7", "ISO-8859-8", "ISO-8859-9", "ISO-8859-10", "ISO-8859-11",
            "ISO-8859-13", "ISO-8859-14", "ISO-8859-15", "ISO-8859-16",
            "windows-1250", "windows-1251", "windows-1252", "windows-1256", "IBM437",
        )) {
            val charset = cs(name)
            for (b in 0..255) {
                val decoded = charset.decode(bytes(b))
                if (decoded == "�") continue          // undefined slot
                val reencoded = charset.encode(decoded)
                assertEquals(1, reencoded.size, "$name: byte $b re-encoded to ${reencoded.size} bytes")
                // Duplicates are allowed to collapse onto the primary byte, but
                // the result must decode back to the same character.
                assertEquals(
                    decoded,
                    charset.decode(reencoded),
                    "$name: byte $b did not survive decode->encode->decode",
                )
            }
        }
    }

    /** The JVM does not have these two, so the parity test cannot check them. */
    @Test
    fun iso_8859_10_and_14_match_the_standard() {
        val upperHalf = mapOf(
            "ISO-8859-10" to "\u00A0ĄĒĢĪĨĶ§ĻĐŠŦŽ\u00ADŪŊ°ąēģīĩķ·ļđšŧž―ūŋĀÁÂÃÄÅÆĮČÉĘËĖÍÎÏÐŅŌÓÔÕÖŨØŲÚÛÜÝÞßāáâãäåæįčéęëėíîïðņōóôõöũøųúûüýþĸ",
            "ISO-8859-14" to "\u00A0Ḃḃ£ĊċḊ§Ẁ©ẂḋỲ\u00AD®ŸḞḟĠġṀṁ¶ṖẁṗẃṠỳẄẅṡÀÁÂÃÄÅÆÇÈÉÊËÌÍÎÏŴÑÒÓÔÕÖṪØÙÚÛÜÝŶßàáâãäåæçèéêëìíîïŵñòóôõöṫøùúûüýŷÿ",
        )
        for ((name, chars) in upperHalf) {
            val all = ByteArray(256) { it.toByte() }
            assertEquals((0 until 0xA0).map { it.toChar() }.toCharArray().concatToString() + chars, cs(name).decode(all))
            assertContentEquals(all, cs(name).encode(cs(name).decode(all)))
        }
    }

    @Test
    fun text_after_a_broken_byte_is_kept() {
        for ((name, lead) in listOf("Shift_JIS" to 0x82, "EUC-KR" to 0xB0, "Big5" to 0xA4)) {
            assertEquals("N\uFFFD 5", cs(name).decode(bytes(0x4E, lead, 0x20, 0x35)), name)
        }
        assertEquals("\uFFFDA", cs("GB18030").decode(bytes(0x81, 0x30, 0x20, 0x41)))
        assertEquals("\uFFFD\n", cs("GB18030").decode(bytes(0x81, 0x0A)))
    }

    @Test
    fun half_an_emoji_becomes_a_replacement() {
        for (half in listOf("\uD83D", "\uDE00")) {
            for (name in listOf("UTF-8", "UTF-16BE")) {
                assertFalse(cs(name).canEncode("Hi $half!"))
                assertTrue(cs(name).canEncode("Hi \uD83D\uDE00!"))
            }
            assertContentEquals("Hi ?!".encodeToByteArray(), cs("UTF-8").encode("Hi $half!"))
            assertContentEquals(bytes(0xFF, 0xFD, 0, 0x21), cs("UTF-16BE").encode("$half!"))
            assertEquals("\uFFFD!", cs("UTF-16BE").decode(bytes(half[0].code shr 8, half[0].code and 0xFF, 0, 0x21)))
        }
        assertEquals("a\uFFFDb\uD83D\uDE00", cs("UTF-8").decode(bytes(0x61, 0xED, 0xA0, 0x80, 0x62, 0xF0, 0x9F, 0x98, 0x80)))
        assertEquals("\uFFFDb\uFFFD", cs("UTF-8").decode(bytes(0xED, 0xA0, 0x62, 0xED, 0xBF)))
        assertEquals("\uD7FF", cs("UTF-8").decode(bytes(0xED, 0x9F, 0xBF)))
    }

    private fun ByteArray.hex(): String =
        joinToString(" ") { b ->
            val v = b.toInt() and 0xFF
            val digits = "0123456789ABCDEF"
            "${digits[v ushr 4]}${digits[v and 0xF]}"
        }
}
