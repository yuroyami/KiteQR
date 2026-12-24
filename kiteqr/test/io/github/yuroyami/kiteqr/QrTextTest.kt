/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.StringUtils
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel
import io.github.yuroyami.kiteqr.qrcode.encoder.Encoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Text that goes through [Qr.encode] and [Qr.decode] must come back unchanged. */
class QrTextTest {

    private fun readBack(text: String, scale: Int = 4) = Qr.decode(luminanceOf(Qr.encode(text), scale)).getText()

    @Test
    fun default_arguments_keep_every_character() {
        for (text in listOf(
            "Price: 5 €", "Привет", "漢字", "café ☕", "\uD83D\uDE00", // not in ISO-8859-1
            "PROMOÇÃO", "£5.00", "20°C", "GRÜßE", "Ääni", // in ISO-8859-1, but a reader guesses another charset
        )) {
            assertEquals(text, readBack(text))
        }
    }

    @Test
    fun ascii_text_still_has_no_eci() {
        val plain = Encoder.encode("https://example.com", ErrorCorrectionLevel.M, null).getMatrix()!!
        val matrix = Qr.encode("https://example.com")
        assertEquals(plain.getWidth(), matrix.getWidth())
        for (y in 0 until matrix.getHeight()) for (x in 0 until matrix.getWidth()) {
            assertEquals(plain.get(x, y).toInt() == 1, matrix.get(x, y))
        }
    }

    @Test
    fun unknown_character_set_is_rejected() {
        val e = assertFailsWith<IllegalArgumentException> { Qr.encode("Привет", characterSet = "utf8x") }
        assertTrue(e.message!!.contains("utf8x"))
    }

    @Test
    fun data_that_looks_like_a_finder_pattern_does_not_hide_a_corner() {
        // Clean images: the third "corner" that the finder confirmed first was inside the data
        assertEquals("29922870455", readBack("29922870455", scale = 8))
        for (text in listOf("6ywm", "GG]DW*27?zS8")) {
            val code = Encoder.encode(text, ErrorCorrectionLevel.L, null).getMatrix()!!
            val matrix = BitMatrix(code.getWidth(), code.getHeight())
            for (y in 0 until code.getHeight()) for (x in 0 until code.getWidth()) {
                if (code.get(x, y).toInt() == 1) matrix.set(x, y)
            }
            assertEquals(text, Qr.decode(luminanceOf(matrix)).getText())
        }
    }

    @Test
    fun clean_images_with_a_misjudged_grid() {
        assertEquals("T164", readBack("T164")) // only without the detector
        for (n in 0 until 20000 step 40) assertEquals("T$n", readBack("T$n"))
    }

    @Test
    fun a_damaged_code_is_a_reader_exception() {
        val matrix = Qr.encode("HELLO WORLD")
        for (y in 9 until 13) for (x in 5 until 17) matrix.flip(x, y)
        assertFailsWith<ReaderException> { Qr.decode(luminanceOf(matrix)) }
        val e: RuntimeException = assertFailsWith<NotFoundException> {
            Qr.decode(luminanceOf(BitMatrix(21, 21)))
        }
        assertTrue(e is ReaderException)
    }

    @Test
    fun sequential_links_are_all_readable() {
        for (n in 10000 until 10200) {
            val text = "https://tickets.example.net/code/$n"
            assertEquals(text, readBack(text))
        }
    }

    @Test
    fun utf16_byte_order_mark_picks_the_order_and_is_dropped() {
        val text = "Prix: 5 €"
        val big = KiteCharsets.UTF_16BE.encode(text)
        val little = ByteArray(big.size) { big[it xor 1] }
        for (bytes in listOf(
            byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + big,
            byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + little,
        )) {
            val charset = StringUtils.guessCharset(bytes, null)
            assertEquals("UTF-16", charset.name)
            assertEquals(text, charset.decode(bytes))
            assertEquals("<$text", "<" + charset.decode(byteArrayOf(1, 2, 3) + bytes, 3, bytes.size))
        }
        assertEquals(text, KiteCharsets.UTF_16.decode(big), "no mark means big endian")
        assertEquals(text, KiteCharsets.UTF_16.decode(KiteCharsets.UTF_16.encode(text)))
    }

    @Test
    fun compact_mode_counts_an_emoji_as_one_character() {
        // The smallest version by hand: one ECI and one byte segment in the shorter of UTF-8 and UTF-16
        for ((text, version) in listOf("漢\uD83D\uDE00".repeat(30) to 8, "a\uD83D\uDE00".repeat(30) to 7)) {
            val code = Encoder.encode(text, ErrorCorrectionLevel.L, mapOf(EncodeHintType.QR_COMPACT to true))
            assertEquals(version, code.getVersion()!!.getVersionNumber())
        }
        for (text in listOf("漢\uD83D\uDE00".repeat(480), "a\uD83D\uDE00".repeat(570))) {
            val code = Encoder.encode(text, ErrorCorrectionLevel.L, mapOf(EncodeHintType.QR_COMPACT to true))
            assertEquals(40, code.getVersion()!!.getVersionNumber())
        }
    }
}
