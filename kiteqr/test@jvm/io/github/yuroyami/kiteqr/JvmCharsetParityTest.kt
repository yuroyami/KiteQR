/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.CharacterSetECI
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Pins KiteQR's pure-Kotlin codecs to the JVM's own, which is what upstream
 * ZXing runs on, so "byte-identical to ZXing" is checked rather than assumed.
 *
 * The generated tables were built from this same source, so any drift means
 * either the generator or a hand-edit broke them. This test only runs on the
 * JVM target; the tables it validates are shared by every other target.
 */
class JvmCharsetParityTest {

    private fun jvmEncode(cs: Charset, cp: Int): ByteArray? {
        val enc = cs.newEncoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            val buf = enc.encode(CharBuffer.wrap(String(Character.toChars(cp))))
            ByteArray(buf.remaining()).also { buf.get(it) }
        } catch (e: CharacterCodingException) {
            null
        }
    }

    private fun ByteArray.hex() = joinToString(" ") { "%02X".format(it) }

    /** KiteQR name -> JVM name (identical except where the JDK differs). */
    private val charsets = listOf(
        "UTF-8" to "UTF-8",
        "ISO-8859-1" to "ISO-8859-1",
        "US-ASCII" to "US-ASCII",
        "UTF-16BE" to "UTF-16BE",
        "ISO-8859-2" to "ISO-8859-2",
        "ISO-8859-3" to "ISO-8859-3",
        "ISO-8859-4" to "ISO-8859-4",
        "ISO-8859-5" to "ISO-8859-5",
        "ISO-8859-6" to "ISO-8859-6",
        "ISO-8859-7" to "ISO-8859-7",
        "ISO-8859-8" to "ISO-8859-8",
        "ISO-8859-9" to "ISO-8859-9",
        "ISO-8859-11" to "ISO-8859-11",
        "ISO-8859-13" to "ISO-8859-13",
        "ISO-8859-15" to "ISO-8859-15",
        "ISO-8859-16" to "ISO-8859-16",
        "windows-1250" to "windows-1250",
        "windows-1251" to "windows-1251",
        "windows-1252" to "windows-1252",
        "windows-1256" to "windows-1256",
        "IBM437" to "IBM437",
        "Shift_JIS" to "SJIS",
        "Big5" to "Big5",
        "EUC-KR" to "EUC-KR",
        "GB18030" to "GB18030",
    )
    // ISO-8859-10 and -14 are omitted: this JDK ships no provider for them, so
    // there is nothing to compare against. Their tables come from the Unicode
    // mapping files, and CharsetCodecTest compares them with a written-out copy.

    @Test
    fun encode_matches_the_jvm_across_the_bmp() {
        val problems = mutableListOf<String>()
        for ((kiteName, jvmName) in charsets) {
            val cs = Charset.forName(jvmName)
            val kite = assertNotNull(KiteCharsets.forName(kiteName), "no KiteQR charset $kiteName")
            for (cp in 0..0xFFFF) {
                if (cp in 0xD800..0xDFFF) continue
                val expected = jvmEncode(cs, cp) ?: continue
                val actual = kite.encode(String(Character.toChars(cp)))
                if (!kite.canEncode(String(Character.toChars(cp)))) problems += "$kiteName canEncode U+%04X".format(cp)
                if (!expected.contentEquals(actual)) {
                    problems += "$kiteName U+%04X: jvm=%s kite=%s".format(cp, expected.hex(), actual.hex())
                }
            }
        }
        assertTrue(problems.isEmpty(), "encode drift (${problems.size}):\n" + problems.take(20).joinToString("\n"))
    }

    /** Includes the broken sequences, which `String(bytes, charset)` replaces with U+FFFD. */
    @Test
    fun decode_matches_the_jvm_for_every_one_and_two_byte_sequence() {
        val problems = mutableListOf<String>()
        for ((kiteName, jvmName) in charsets) {
            val cs = Charset.forName(jvmName)
            val kite = assertNotNull(KiteCharsets.forName(kiteName), "no KiteQR charset $kiteName")
            fun check(raw: ByteArray) {
                val expected = String(raw, cs)
                val actual = kite.decode(raw)
                if (expected != actual) problems += "$kiteName ${raw.hex()}: jvm=$expected kite=$actual"
            }
            for (b in 0..255) check(byteArrayOf(b.toByte()))
            for (b in 0..0xFFFF) check(byteArrayOf((b shr 8).toByte(), b.toByte()))
        }
        assertTrue(problems.isEmpty(), "decode drift (${problems.size}):\n" + problems.take(20).joinToString("\n"))
    }

    @Test
    fun random_bytes_decode_like_the_jvm() {
        val random = Random(1)
        // Bytes with a meaning in UTF-8 or GB18030 are frequent, so that long sequences come up
        val frequent = intArrayOf(0x20, 0x30, 0x39, 0x41, 0x80, 0x81, 0x90, 0x9F, 0xA0, 0xBF, 0xC3, 0xE0, 0xE2, 0xED, 0xF0, 0xF4, 0xFE)
        val problems = mutableListOf<String>()
        for ((kiteName, jvmName) in charsets) {
            if (kiteName == "UTF-16BE") continue // the JVM also drops the character after a lone high surrogate
            val cs = Charset.forName(jvmName)
            val kite = assertNotNull(KiteCharsets.forName(kiteName))
            repeat(20_000) {
                val raw = ByteArray(random.nextInt(12)) {
                    (if (random.nextBoolean()) frequent[random.nextInt(frequent.size)] else random.nextInt(256)).toByte()
                }
                val expected = String(raw, cs)
                val actual = kite.decode(raw)
                if (expected != actual) problems += "$kiteName ${raw.hex()}: jvm=$expected kite=$actual"
            }
        }
        assertTrue(problems.isEmpty(), "decode drift (${problems.size}):\n" + problems.take(20).joinToString("\n"))
    }

    @Test
    fun random_text_encodes_like_the_jvm() {
        val random = Random(2)
        val problems = mutableListOf<String>()
        for ((kiteName, jvmName) in charsets) {
            val cs = Charset.forName(jvmName)
            val kite = assertNotNull(KiteCharsets.forName(kiteName))
            repeat(5_000) {
                val text = String(CharArray(random.nextInt(6)) {
                    when (random.nextInt(4)) {
                        0 -> random.nextInt(0xD800, 0xE000).toChar()
                        1 -> random.nextInt(0x10000).toChar()
                        else -> random.nextInt(0x180).toChar()
                    }
                })
                val expected = text.toByteArray(cs)
                val actual = kite.encode(text)
                if (!expected.contentEquals(actual)) {
                    problems += "$kiteName ${text.map { "%04X".format(it.code) }}: jvm=${expected.hex()} kite=${actual.hex()}"
                }
                if (cs.newEncoder().canEncode(text) != kite.canEncode(text)) problems += "$kiteName canEncode ${text.map { it.code }}"
            }
        }
        assertTrue(problems.isEmpty(), "encode drift (${problems.size}):\n" + problems.take(20).joinToString("\n"))
    }

    @Test
    fun gb18030_four_byte_forms_match_the_jvm() {
        val cs = Charset.forName("GB18030")
        val kite = assertNotNull(KiteCharsets.forName("GB18030"))
        val problems = mutableListOf<String>()

        // Every BMP code point the JVM encodes as 4 bytes.
        var fourByteCount = 0
        for (cp in 0..0xFFFF) {
            if (cp in 0xD800..0xDFFF) continue
            val expected = jvmEncode(cs, cp) ?: continue
            if (expected.size != 4) continue
            fourByteCount++
            val s = String(Character.toChars(cp))
            val actual = kite.encode(s)
            if (!expected.contentEquals(actual)) {
                problems += "encode U+%04X: jvm=%s kite=%s".format(cp, expected.hex(), actual.hex())
            }
            if (kite.decode(expected) != s) {
                problems += "decode %s: expected U+%04X got %s".format(expected.hex(), cp, kite.decode(expected))
            }
        }
        assertTrue(fourByteCount > 30_000, "expected the JVM to use 4-byte forms widely, saw $fourByteCount")

        // A spread of supplementary-plane code points.
        for (cp in 0x10000..0x10FFFF step 337) {
            val expected = jvmEncode(cs, cp) ?: continue
            val s = String(Character.toChars(cp))
            val actual = kite.encode(s)
            if (!expected.contentEquals(actual)) {
                problems += "encode U+%05X: jvm=%s kite=%s".format(cp, expected.hex(), actual.hex())
            }
            if (kite.decode(expected) != s) {
                problems += "decode %s: expected U+%05X".format(expected.hex(), cp)
            }
        }
        assertTrue(problems.isEmpty(), "GB18030 4-byte drift (${problems.size}):\n" + problems.take(20).joinToString("\n"))
    }

    @Test
    fun every_charset_name_the_jvm_knows_also_resolves_here() {
        // CharacterSetECI resolves charsets by its enum constant name, so every
        // alias the JVM accepts must resolve in KiteQR too.
        val problems = mutableListOf<String>()
        val covered = charsets.map { KiteCharsets.forName(it.first) } + listOf("ISO-8859-10", "ISO-8859-14").map(KiteCharsets::forName)
        for (eci in CharacterSetECI.entries) assertTrue(KiteCharsets.forName(eci.name) in covered, eci.name)
        for ((kiteName, jvmName) in charsets) {
            val cs = Charset.forName(jvmName)
            val expected = KiteCharsets.forName(kiteName)
            for (alias in cs.aliases() + cs.name()) {
                val got = KiteCharsets.forName(alias)
                if (got !== expected) problems += "$kiteName: alias \"$alias\" -> ${got?.name}"
            }
        }
        assertTrue(problems.isEmpty(), "alias gaps (${problems.size}):\n" + problems.take(20).joinToString("\n"))
    }
}
