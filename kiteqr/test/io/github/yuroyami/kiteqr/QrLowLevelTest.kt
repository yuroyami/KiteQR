/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.aztec.AztecDetectorResult
import io.github.yuroyami.kiteqr.aztec.decoder.Decoder
import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.HybridBinarizer
import io.github.yuroyami.kiteqr.multi.qrcode.QRCodeMultiReader
import io.github.yuroyami.kiteqr.multi.qrcode.detector.MultiDetector
import io.github.yuroyami.kiteqr.qrcode.decoder.DecodedBitStreamParser
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel
import io.github.yuroyami.kiteqr.qrcode.decoder.Version
import io.github.yuroyami.kiteqr.qrcode.encoder.Encoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class QrLowLevelTest {

    private fun qr(text: String, vararg hints: Pair<EncodeHintType, Any>): BitMatrix =
        MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0) + hints)

    private fun read(matrix: BitMatrix): String? = MultiFormatReader().decode(bitmapOf(matrix)).getText()

    @Test
    fun requested_version_in_compact_mode() {
        for (version in listOf(1, 5, 9, 10, 26, 27, 40)) {
            val m = qr("hello", EncodeHintType.QR_COMPACT to true, EncodeHintType.QR_VERSION to version)
            assertEquals(17 + 4 * version, m.getWidth())
            assertEquals("hello", read(m))
        }
        for (compact in listOf(false, true)) for (version in listOf(1, 3, 12)) {
            assertFailsWith<WriterException> {
                qr("x".repeat(400), EncodeHintType.QR_COMPACT to compact, EncodeHintType.QR_VERSION to version)
            }
        }
    }

    @Test
    fun percent_signs_in_gs1_codes() {
        for (compact in listOf(false, true)) {
            for (text in listOf("10AB5%A", "10AB5%%A", "%", "10100%", "%%%", "10%5ab%C", "10AB%\u001D17271231", "ABCDEFGHIJKLMNOPQ%RSTUVWXYZ%")) {
                val m = qr(text, EncodeHintType.GS1_FORMAT to true, EncodeHintType.QR_COMPACT to compact)
                assertEquals(text, read(m), "compact: $compact")
            }
            assertEquals("AB5%A", read(qr("AB5%A", EncodeHintType.QR_COMPACT to compact)))
        }
    }

    @Test
    fun application_indicators() {
        fun read(indicator: Int): String? {
            val bits = BitArray()
            bits.appendBits(9, 4) // FNC1 in second position
            bits.appendBits(indicator, 8)
            bits.appendBits(2, 4) // alphanumeric
            bits.appendBits(3, 9)
            Encoder.appendAlphanumericBytes("AB1", bits)
            bits.appendBits(0, 4)
            val bytes = ByteArray(bits.getSizeInBytes())
            bits.toBytes(0, bytes, 0, bytes.size)
            val r = DecodedBitStreamParser.decode(bytes, Version.getVersionForNumber(1), ErrorCorrectionLevel.L, null)
            assertEquals(5, r.getSymbologyModifier())
            return r.getText()
        }
        for (n in 0..99) assertEquals("${n / 10}${n % 10}AB1", read(n))
        for (c in ('A'..'Z') + ('a'..'z')) assertEquals("${c}AB1", read(c.code + 100))
        for (n in listOf(100, 164, 191, 196, 223, 255)) assertFailsWith<FormatException> { read(n) }
    }

    @Test
    fun text_that_cannot_fit_is_rejected_at_once() {
        for (text in listOf("caf\u00E9 \u20AC12 ".repeat(100_000), "1".repeat(7090), "A".repeat(4297), "a".repeat(2954))) {
            val e = assertFailsWith<WriterException> { qr(text, EncodeHintType.QR_COMPACT to true) }
            assertEquals("Data too big for any version", e.message)
        }
        for (text in listOf("1".repeat(7089), "A".repeat(4296))) {
            assertEquals(177, qr(text, EncodeHintType.QR_COMPACT to true, EncodeHintType.ERROR_CORRECTION to "L").getWidth())
        }
    }

    /** Every matrix in a grid, [gap] modules apart. */
    private fun sheet(codes: List<BitMatrix>, columns: Int, gap: Int): BitMatrix {
        val pitch = codes.maxOf { it.getWidth() } + gap
        val sheet = BitMatrix(columns * pitch, (codes.size + columns - 1) / columns * pitch)
        codes.forEachIndexed { i, code ->
            for (y in 0 until code.getHeight()) for (x in 0 until code.getWidth()) {
                if (code.get(x, y)) sheet.set(i % columns * pitch + x, i / columns * pitch + y)
            }
        }
        return sheet
    }

    @Test
    fun sheet_of_labels() {
        val texts = List(36) { "LABEL ${100 + it}" }
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)
        val image = bitmapOf(sheet(texts.map { qr(it) }, 6, 8), 3)
        assertEquals(texts, QRCodeMultiReader().decodeMultiple(image, hints).map { it.getText() }.sortedBy { it })
    }

    @Test
    fun codes_of_different_sizes() {
        val texts = listOf("1", "x".repeat(100), "2", "y".repeat(400), "3", "z".repeat(900))
        val image = bitmapOf(sheet(texts.map { qr(it) }, 3, 8), 3)
        val found = QRCodeMultiReader().decodeMultiple(image, mapOf(DecodeHintType.TRY_HARDER to true))
        assertEquals(texts.sorted(), found.map { it.getText()!! }.sorted())
    }

    /** The number of triples would grow with the third power of the number of patterns. */
    @Test
    fun many_finder_patterns() {
        val pattern = BitMatrix(7, 7)
        for (y in 0 until 7) for (x in 0 until 7) {
            val ring = maxOf(x, 6 - x, y, 6 - y)
            if (ring != 5) pattern.set(x, y)
        }
        for (side in listOf(6, 14)) {
            val matrix = luminanceOf(sheet(List(side * side) { pattern }, side, 2), 3).let { source ->
                BinaryBitmap(HybridBinarizer(source)).getBlackMatrix()
            }
            val candidates = MultiDetector(matrix).findCandidates(mapOf(DecodeHintType.TRY_HARDER to true))
            assertTrue(candidates.size in side..40 * side * side, "${side * side} patterns: ${candidates.size} candidates")
        }
    }

    @Test
    fun aztec_detector_results_that_do_not_fit() {
        fun decode(size: Int, compact: Boolean, blocks: Int, layers: Int) = Decoder()
            .decode(AztecDetectorResult(BitMatrix(size), arrayOf(), compact, blocks, layers))
        for ((size, blocks, layers) in listOf(
            Triple(15, 0, 1), Triple(15, -1, 1), Triple(15, 10, 2), Triple(19, 10, 1), Triple(15, 1000, 1),
        )) {
            assertFailsWith<FormatException>("$size $blocks $layers") { decode(size, true, blocks, layers) }
        }
        assertFailsWith<FormatException> { decode(23, false, 10, 5) }
    }
}
