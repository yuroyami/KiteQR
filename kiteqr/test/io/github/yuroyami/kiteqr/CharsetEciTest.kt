/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.CharacterSetECI
import io.github.yuroyami.kiteqr.common.ECIEncoderSet
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Guards the ECI <-> charset wiring.
 *
 * Regression: `CharacterSetECI` resolves charsets by its own enum constant name
 * ("ISO8859_2"), which is spelled differently from the canonical charset name
 * ("ISO-8859-2"). When the generated alias lists were empty, every ISO-8859-x
 * ECI reported itself unsupported and the decoders (which turn a null ECI into
 * a FormatException) refused to read those symbols at all.
 */
class CharsetEciTest {

    @Test
    fun every_eci_resolves_to_a_charset() {
        val unresolved = CharacterSetECI.entries.filter { it.getCharset() == null }
        assertTrue(
            unresolved.isEmpty(),
            "these ECIs resolve to no charset: ${unresolved.map { it.name }}",
        )
    }

    @Test
    fun every_eci_value_is_supported() {
        // Every ECI value ZXing's CharacterSetECI declares must map back to an
        // entry; a null here is what the decoders convert into FormatException.
        for (eci in CharacterSetECI.entries) {
            for (value in eci.values) {
                val found = CharacterSetECI.getCharacterSetECIByValue(value)
                assertNotNull(found, "ECI value $value (${eci.name}) resolved to null")
                assertEquals(eci, found, "ECI value $value resolved to the wrong entry")
            }
        }
    }

    @Test
    fun iso8859_ecis_are_supported() {
        // The exact set that regressed: ECI 4..18 minus the unassigned 14 and 19.
        val isoEciValues = intArrayOf(4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 15, 16, 17, 18)
        for (v in isoEciValues) {
            val eci = CharacterSetECI.getCharacterSetECIByValue(v)
            assertNotNull(eci, "ISO-8859 ECI $v is unsupported")
            assertNotNull(eci.getCharset(), "ISO-8859 ECI $v has no charset")
        }
    }

    @Test
    fun charsets_resolve_under_every_spelling() {
        // Canonical, JDK underscore alias, and mixed case must all agree.
        for ((a, b) in listOf(
            "ISO-8859-2" to "ISO8859_2",
            "ISO-8859-5" to "ISO8859_5",
            "ISO-8859-15" to "ISO8859_15",
            "EUC-KR" to "EUC_KR",
            "Shift_JIS" to "SJIS",
            "windows-1250" to "Cp1250",
            "IBM437" to "Cp437",
        )) {
            val first = KiteCharsets.forName(a)
            val second = KiteCharsets.forName(b)
            assertNotNull(first, "forName(\"$a\") returned null")
            assertNotNull(second, "forName(\"$b\") returned null")
            assertSame(first, second, "\"$a\" and \"$b\" resolved to different charsets")
            assertSame(first, KiteCharsets.forName(a.lowercase()), "case sensitivity in \"$a\"")
        }
    }

    @Test
    fun qr_roundtrips_through_an_iso8859_eci() {
        // End-to-end: this is the scenario that used to throw FormatException.
        // Polish/Czech text that is representable in ISO-8859-2 but not Latin-1.
        val text = "Zażółć gęślą jaźń"
        val matrix = Qr.encode(text, ErrorCorrectionLevel.Q, characterSet = "ISO-8859-2")

        val w = matrix.getWidth()
        val h = matrix.getHeight()
        val scale = 8
        val quiet = 4
        val pxW = (w + 2 * quiet) * scale
        val pxH = (h + 2 * quiet) * scale
        val px = IntArray(pxW * pxH)
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        var i = 0
        for (py in 0 until pxH) {
            val my = py / scale - quiet
            for (pxx in 0 until pxW) {
                val mx = pxx / scale - quiet
                val dark = mx in 0 until w && my in 0 until h && matrix.get(mx, my)
                px[i++] = if (dark) black else white
            }
        }

        assertEquals(text, Qr.decode(RGBLuminanceSource(pxW, pxH, px)).getText())
    }

    /** ZXing cannot read ISO-8859-10 and ISO-8859-14 on the JVM. */
    @Test
    fun writers_do_not_choose_charsets_that_zxing_lacks() {
        for (text in listOf("d\u0175r a th\u0177", "\u1E02\u1E1F", "\u0112\u0136\u014A\u0168")) {
            val set = ECIEncoderSet(text, null, -1)
            for (i in 0 until set.length()) assertTrue(set.getCharsetName(i) !in listOf("ISO-8859-10", "ISO-8859-14"))
            val m = MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.QR_COMPACT to true, EncodeHintType.MARGIN to 0))
            assertEquals(text, MultiFormatReader().decode(bitmapOf(m)).getText())
        }
    }

    /** Text can be cut in the middle of an emoji. */
    @Test
    fun half_an_emoji_does_not_break_a_writer() {
        for ((format, hints) in listOf(
            BarcodeFormat.QR_CODE to mapOf(EncodeHintType.CHARACTER_SET to "UTF-8"),
            BarcodeFormat.QR_CODE to mapOf(EncodeHintType.CHARACTER_SET to "UTF-16BE"),
            BarcodeFormat.QR_CODE to mapOf(EncodeHintType.QR_COMPACT to true),
            BarcodeFormat.DATA_MATRIX to mapOf(EncodeHintType.DATA_MATRIX_COMPACT to true),
            BarcodeFormat.PDF_417 to mapOf(EncodeHintType.PDF417_AUTO_ECI to true),
            BarcodeFormat.AZTEC to mapOf(EncodeHintType.CHARACTER_SET to "UTF-8"),
        )) {
            for (half in listOf("\uD83D", "\uDE00")) {
                val m = MultiFormatWriter().encode("Hello $half you", format, 0, 0, hints)
                val text = MultiFormatReader().decode(bitmapOf(m), mapOf(DecodeHintType.TRY_HARDER to true)).getText()!!
                assertTrue(text == "Hello ? you" || text == "Hello \uFFFD you", "$format $hints: $text")
            }
        }
    }
}
