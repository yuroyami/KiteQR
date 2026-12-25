/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DefaultGridSampler
import io.github.yuroyami.kiteqr.common.PerspectiveTransform
import io.github.yuroyami.kiteqr.oned.Code128Writer
import io.github.yuroyami.kiteqr.pdf417.PDF417Writer
import io.github.yuroyami.kiteqr.qrcode.QRCodeWriter
import io.github.yuroyami.kiteqr.render.toPng
import io.github.yuroyami.kiteqr.render.toSvg
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

class CoreApiTest {

    @Test
    fun crop_outside_the_image() {
        val bytes = ByteArray(16) { it.toByte() }
        val sources = listOf(
            GrayscaleLuminanceSource(4, 4, bytes),
            RGBLuminanceSource(4, 4, IntArray(16) { it * 0x010101 }),
            PlanarYUVLuminanceSource(bytes, 4, 4, 0, 0, 4, 4, false),
        )
        for (source in sources) {
            assertContentEquals(byteArrayOf(5, 6), source.crop(1, 1, 2, 1).getMatrix())
            for ((left, top, width, height) in listOf(
                listOf(-1, 1, 3, 1), listOf(0, -1, 4, 2), listOf(Int.MAX_VALUE, 0, 2, 2),
                listOf(0, 0, -1, 1), listOf(0, 0, 5, 1), listOf(0, 3, 1, 2), listOf(1, 0, Int.MAX_VALUE, 1),
            )) {
                assertFailsWith<IllegalArgumentException> { source.crop(left, top, width, height) }
            }
        }
    }

    @Test
    fun image_sizes_that_do_not_fit() {
        assertFailsWith<IllegalArgumentException> { RGBLuminanceSource(-3, -3, IntArray(9)) }
        assertFailsWith<IllegalArgumentException> { RGBLuminanceSource(65536, 65536, IntArray(0)) }
        assertFailsWith<IllegalArgumentException> { GrayscaleLuminanceSource(65536, 65536, ByteArray(0)) }
        assertFailsWith<IllegalArgumentException> { BitMatrix(Int.MAX_VALUE, 1) }
        assertFailsWith<IllegalArgumentException> { BitMatrix(1 shl 20, 1 shl 20) }
    }

    /** The last row of an Android camera plane has no padding behind it. */
    @Test
    fun camera_plane_without_the_last_padding() {
        val source = PlanarYUVLuminanceSource(ByteArray(3 * 8 + 5) { it.toByte() }, 8, 4, 0, 0, 5, 4, false)
        assertContentEquals(byteArrayOf(24, 25, 26, 27, 28), source.getRow(3, null))
    }

    @Test
    fun bit_array_ignores_spare_room() {
        val grown = BitArray()
        repeat(97) { grown.appendBit(it % 3 == 0) }
        val fixed = BitArray(97)
        for (i in 0 until 97 step 3) fixed.set(i)
        assertEquals(fixed, grown)
        assertEquals(fixed.hashCode(), grown.hashCode())
        fixed.set(1)
        assertNotEquals(fixed, grown)
        grown.xor(fixed)
        assertEquals(1, grown.getNextSet(0))
        assertEquals(97, grown.getNextSet(2))
        BitArray().reverse()
    }

    @Test
    fun bits_outside_fail_on_every_target() {
        assertFailsWith<IndexOutOfBoundsException> { BitMatrix(10).get(0, 10) }
        assertFailsWith<IndexOutOfBoundsException> { BitMatrix(10).set(0, 10) }
        assertFailsWith<IndexOutOfBoundsException> { BitMatrix(10).getRow(10, null) }
        assertFailsWith<IndexOutOfBoundsException> { BitArray(10).set(64) }
    }

    /** The ends of the row are in the picture, the points between them are not. */
    @Test
    fun grid_sampler_with_points_outside() {
        val image = BitMatrix(40)
        val twisted = PerspectiveTransform.quadrilateralToQuadrilateral(
            0f, 0f, 21f, 0f, 21f, 21f, 0f, 21f,
            1f, 38f, 38f, 38f, 20f, 20f, 21f, 20f,
        )
        assertFailsWith<NotFoundException> { DefaultGridSampler().sampleGrid(image, 21, 21, twisted) }
    }

    @Test
    fun negative_and_huge_margins() {
        for (margin in listOf(-1, Int.MAX_VALUE)) {
            val hints = mapOf(EncodeHintType.MARGIN to margin)
            assertFailsWith<IllegalArgumentException> { PDF417Writer().encode("A", BarcodeFormat.PDF_417, 0, 0, hints) }
            assertFailsWith<IllegalArgumentException> { QRCodeWriter().encode("A", BarcodeFormat.QR_CODE, 0, 0, hints) }
            assertFailsWith<IllegalArgumentException> { Code128Writer().encode("A", BarcodeFormat.CODE_128, 0, 0, hints) }
        }
    }

    @Test
    fun each_failed_read_has_its_own_exception() {
        val blank = BitMatrix(100)
        val first = assertFailsWith<NotFoundException> { Qr.decode(luminanceOf(blank)) }
        val second = assertFailsWith<NotFoundException> { Qr.decode(luminanceOf(blank)) }
        val third = assertFailsWith<NotFoundException> { MultiFormatReader().decode(bitmapOf(blank)) }
        assertNotSame(first, second)
        assertNotSame(second, third)
    }

    @Test
    fun images_that_are_too_large() {
        val matrix = BitMatrix(21)
        for (scale in listOf(2260, 148102321, Int.MAX_VALUE)) {
            assertFailsWith<IllegalArgumentException> { matrix.toPng(scale = scale) }
        }
        assertFailsWith<IllegalArgumentException> { matrix.toPng(quietZone = Int.MAX_VALUE) }
        assertFailsWith<IllegalArgumentException> { BitMatrix(3, 2).toSvg(300000000) }
        assertFailsWith<IllegalArgumentException> { BitMatrix(3, 2).toSvg(1, Int.MAX_VALUE) }
    }

    @Test
    fun svg_colours_are_escaped() {
        val svg = BitMatrix(1).toSvg(dark = "red\"/><script>x</script>", light = "a&b")
        assertFalse("<script" in svg)
        assertTrue("fill=\"red&quot;/&gt;&lt;script&gt;x&lt;/script&gt;\"" in svg)
        assertTrue("fill=\"a&amp;b\"" in svg)
    }
}
