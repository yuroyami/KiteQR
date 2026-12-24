/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.aztec.encoder.Encoder as AztecEncoder
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.CharacterSetECI
import io.github.yuroyami.kiteqr.common.HybridBinarizer
import io.github.yuroyami.kiteqr.common.StringUtils
import io.github.yuroyami.kiteqr.common.reedsolomon.GenericGF
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonDecoder
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonEncoder
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonException
import io.github.yuroyami.kiteqr.multi.qrcode.QRCodeMultiReader
import io.github.yuroyami.kiteqr.qrcode.QRCodeReader
import io.github.yuroyami.kiteqr.qrcode.QRCodeWriter
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Character sets, inversion, error correction and structured append, which several formats share. */
class SharedCodeTest {

    private fun tight(text: String, format: BarcodeFormat, vararg hints: Pair<EncodeHintType, Any>): BitMatrix =
        MultiFormatWriter().encode(text, format, 0, 0, mapOf(*hints, EncodeHintType.MARGIN to 0))

    @Test
    fun every_character_set_finds_its_own_eci() {
        for (eci in CharacterSetECI.entries) assertEquals(eci, CharacterSetECI.getCharacterSetECI(eci.getCharset()!!))
        assertEquals(2, CharacterSetECI.Cp437.getValue())
        val text = "\u00C7\u00FC\u00E9 \u2591\u2592 caf\u00E9"
        assertEquals(text, Qr.decode(luminanceOf(Qr.encode(text, characterSet = "Cp437"))).getText())
        val pdf = tight(text, BarcodeFormat.PDF_417, EncodeHintType.CHARACTER_SET to "Cp437")
        assertEquals(text, MultiFormatReader().decode(bitmapOf(pdf, scale = 3)).getText())
    }

    @Test
    fun unknown_character_sets_are_named_in_the_exception() {
        for (format in listOf(
            BarcodeFormat.QR_CODE, BarcodeFormat.AZTEC, BarcodeFormat.PDF_417, BarcodeFormat.DATA_MATRIX,
        )) {
            val e = assertFailsWith<IllegalArgumentException>("$format") {
                tight("caf\u00E9", format, EncodeHintType.CHARACTER_SET to "KOI8-R", EncodeHintType.DATA_MATRIX_COMPACT to true)
            }
            assertTrue(e.message!!.contains("KOI8-R"))
        }
        val e = assertFailsWith<IllegalArgumentException> {
            MultiFormatReader().decode(bitmapOf(Qr.encode("hello")), mapOf(DecodeHintType.CHARACTER_SET to "KOI8-R"))
        }
        assertTrue(e.message!!.contains("KOI8-R"))
        val utf16 = mapOf(DecodeHintType.CHARACTER_SET to "UTF-16")
        assertEquals("hi", StringUtils.guessCharset(byteArrayOf(0, 104, 0, 105), utf16).decode(byteArrayOf(0, 104, 0, 105)))
    }

    @Test
    fun compact_qr_codes_name_the_character_set_of_latin1_text() {
        for (text in listOf(
            "\u00DF\u00DF", "\u00A3", "\u65E5\u672C\u00A5100", "PROMO\u00C7\u00C3O", "plain text 12345678 ABC",
            "INVOICE 20261224-000123456789 TOTAL DUE BEFORE 2027-01-31: \u00A3 1250",
            "\u6771\u4EAC\u30BF\u30EF\u30FC \u00A9 2026", "\u041F\u0440\u0438\u0432\u0435\u0442 \u00A3 5 \u20AC",
        )) {
            for (gs1 in listOf(false, true)) {
                val m = tight(text, BarcodeFormat.QR_CODE, EncodeHintType.QR_COMPACT to true, EncodeHintType.GS1_FORMAT to gs1)
                assertEquals(text, QRCodeReader().decode(bitmapOf(m)).getText())
            }
        }
    }

    @Test
    fun utf8_continuation_bytes_are_checked() {
        for (text in listOf("\u00C4\u00E4nekoski", "\u00C4\u00E4ni", "\u00D6\u00F6bik")) {
            val bytes = ByteArray(text.length) { text[it].code.toByte() }
            assertEquals(text, StringUtils.guessCharset(bytes, null).decode(bytes))
            val utf8 = text.encodeToByteArray()
            assertEquals(text, StringUtils.guessCharset(utf8, null).decode(utf8))
        }
    }

    @Test
    fun pure_images_of_odd_sizes() {
        for ((text, sizes) in listOf("HELLO 1" to listOf(41, 42, 82, 105), "A".repeat(30) to listOf(49, 63, 70, 77))) {
            val code = tight(text, BarcodeFormat.QR_CODE)
            for (size in sizes) {
                val picture = BitMatrix(size + 20, size + 20)
                for (y in 0 until size) for (x in 0 until size) {
                    if (code.get(x * code.getWidth() / size, y * code.getHeight() / size)) picture.set(x + 10, y + 10)
                }
                val hints = mapOf(DecodeHintType.PURE_BARCODE to true)
                assertEquals(text, QRCodeReader().decode(bitmapOf(picture, scale = 1, quiet = 0), hints).getText(), "$size px")
            }
        }
    }

    /** White bars on black. */
    private fun inverted(matrix: BitMatrix, scale: Int, quiet: Int) =
        BinaryBitmap(HybridBinarizer(luminanceOf(matrix, scale, quiet).invert()))

    @Test
    fun light_on_dark_codes() {
        for ((format, text) in listOf(
            BarcodeFormat.EAN_13 to "9780201379624", BarcodeFormat.EAN_8 to "96385074", BarcodeFormat.UPC_A to "036000291452",
            BarcodeFormat.UPC_E to "01234565", BarcodeFormat.CODE_128 to "Hello-128", BarcodeFormat.CODE_39 to "CODE39",
            BarcodeFormat.CODE_93 to "CODE93", BarcodeFormat.ITF to "30712345000010", BarcodeFormat.QR_CODE to "qr",
        )) {
            val linear = format != BarcodeFormat.QR_CODE
            val matrix = MultiFormatWriter().encode(text, format, 0, if (linear) 30 else 0)
            val formats = DecodeHintType.POSSIBLE_FORMATS to listOf(format)
            val bitmap = inverted(matrix, 3, 10)
            val before = bitmap.getBlackMatrix().clone()
            assertFailsWith<NotFoundException> { MultiFormatReader().decode(bitmap, mapOf(formats)) }
            val result = MultiFormatReader().decode(bitmap, mapOf(formats, DecodeHintType.ALSO_INVERTED to true))
            assertEquals(text, result.getText())
            assertEquals(format, result.getBarcodeFormat())
            assertEquals(before, bitmap.getBlackMatrix(), "the bitmap of the caller changed")
        }
    }

    @Test
    fun flipped_matrix_has_no_bits_outside() {
        for (width in listOf(1, 21, 31, 32, 33, 64, 65)) {
            val flipped = BitMatrix(width, 3).also { it.set(0, 1); it.flip() }
            val drawn = BitMatrix(width, 3)
            for (y in 0 until 3) for (x in 0 until width) if (x != 0 || y != 1) drawn.set(x, y)
            assertEquals(drawn, flipped)
            assertContentEquals(intArrayOf(0, 0, width, 3), flipped.getEnclosingRectangle())
            assertContentEquals(intArrayOf(width - 1, 2), flipped.getBottomRightOnBit())
        }
    }

    @Test
    fun aztec_reference_grid_is_complete() {
        for (layers in listOf(4, 5, 11, 12, 13, 19, 20, 27, 28, 32)) {
            val matrix = AztecEncoder.encode("a1", 25, layers).getMatrix()!!
            val size = matrix.getWidth()
            val center = size / 2
            for (line in center % 16 until size step 16) for (i in 0 until size) {
                // The bull's eye covers the middle
                if (kotlin.math.abs(line - center) <= 7 && kotlin.math.abs(i - center) <= 7) continue
                assertEquals((i - center) % 2 == 0, matrix.get(line, i), "$layers layers, column $line, row $i")
                assertEquals((i - center) % 2 == 0, matrix.get(i, line), "$layers layers, row $line, column $i")
            }
        }
    }

    @Test
    fun reed_solomon_only_gives_codewords() {
        val random = Random(1)
        for ((field, size, ec) in listOf(
            Triple(GenericGF.AZTEC_PARAM, 7, 5), Triple(GenericGF.AZTEC_PARAM, 10, 6), Triple(GenericGF.DATA_MATRIX_FIELD_256, 8, 5),
        )) {
            repeat(4000) { round ->
                val word = IntArray(size) { if (it < size - ec) random.nextInt(field.getSize()) else 0 }
                ReedSolomonEncoder(field).encode(word, ec)
                val errors = round % 5
                val damaged = word.copyOf()
                for (i in (0 until size).shuffled(random).take(errors)) damaged[i] = damaged[i] xor random.nextInt(1, field.getSize())
                try {
                    val corrected = ReedSolomonDecoder(field).decodeWithECCount(damaged, ec)
                    if (errors <= ec / 2) {
                        assertContentEquals(word, damaged)
                        assertEquals(errors, corrected)
                    }
                    val again = damaged.copyOf().also { it.fill(0, size - ec) }
                    ReedSolomonEncoder(field).encode(again, ec)
                    assertContentEquals(again, damaged, "not a codeword")
                } catch (e: ReedSolomonException) {
                    assertTrue(errors > ec / 2, "$errors errors must be corrected")
                }
            }
        }
    }

    private fun part(text: String, index: Int, total: Int, parity: Int) =
        Result(text, byteArrayOf(index.toByte()), arrayOf(), BarcodeFormat.QR_CODE).also {
            it.putMetadata(ResultMetadataType.STRUCTURED_APPEND_SEQUENCE, (index shl 4) or (total - 1))
            it.putMetadata(ResultMetadataType.STRUCTURED_APPEND_PARITY, parity)
            it.putMetadata(ResultMetadataType.BYTE_SEGMENTS, listOf(text.encodeToByteArray()))
            it.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]Q1")
            it.putMetadata(ResultMetadataType.ERRORS_CORRECTED, 2)
        }

    private fun append(vararg parts: Result) = QRCodeMultiReader.processStructuredAppend(parts.toMutableList())

    @Test
    fun structured_append_joins_complete_sets_only() {
        val a = part("A1", 0, 2, 7)
        val b = part("A2", 1, 2, 7)
        val joined = append(b, a, a).single()
        assertEquals("A1A2", joined.getText())
        assertContentEquals(byteArrayOf(0, 1), joined.getRawBytes())
        val metadata = joined.getResultMetadata()!!
        assertEquals(7, metadata[ResultMetadataType.STRUCTURED_APPEND_PARITY])
        assertEquals("]Q1", metadata[ResultMetadataType.SYMBOLOGY_IDENTIFIER])
        assertEquals(4, metadata[ResultMetadataType.ERRORS_CORRECTED])
        assertTrue(ResultMetadataType.STRUCTURED_APPEND_SEQUENCE !in metadata)

        fun texts(vararg parts: Result) = append(*parts).map { it.getText() }
        assertEquals(listOf<String?>("A1A2", "B1B2"), texts(a, part("B1", 0, 2, 9), part("B2", 1, 2, 9), b))
        assertEquals(listOf<String?>("A1", "C2"), texts(a, part("C2", 1, 2, 9)))
        assertEquals(listOf<String?>("P1", "P3"), texts(part("P1", 0, 3, 5), part("P3", 2, 3, 5)))
        val plain = Result("plain", byteArrayOf(), arrayOf(), BarcodeFormat.QR_CODE)
        assertEquals(listOf<String?>("plain", "A1A2"), texts(a, plain, b))
    }
}
