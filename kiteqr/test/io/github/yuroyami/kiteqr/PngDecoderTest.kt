/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.render.PngImage
import io.github.yuroyami.kiteqr.render.decodePng
import io.github.yuroyami.kiteqr.render.toLuminanceSource
import io.github.yuroyami.kiteqr.render.toPng
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PngDecoderTest {

    /** A file of 9 x 7 pixels with the samples of [sample]. Its rows use all five filters. */
    private class Fixture(val colourType: Int, val depth: Int, val interlaced: Boolean, val base64: String)

    private fun sample(x: Int, y: Int, channel: Int, depth: Int): Int =
        (x * 7 + y * 13 + channel * 29 + x * y) * (if (depth <= 8) 1 else 251) % (1 shl depth)

    private fun expected(f: Fixture, x: Int, y: Int): Int {
        val max = (1 shl f.depth) - 1
        fun raw(c: Int) = sample(x, y, c, f.depth)
        fun to8(c: Int) = if (f.depth == 16) (raw(c) * 255 + max / 2) / max else raw(c) * 255 / max
        fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
        return when (f.colourType) {
            0 -> argb(if (raw(0) == 1) 0 else 255, to8(0), to8(0), to8(0)) // tRNS: 1
            2 -> { // tRNS: the colour of the pixel at 2, 1
                val same = (0..2).all { raw(it) == sample(2, 1, it, f.depth) }
                argb(if (same) 0 else 255, to8(0), to8(1), to8(2))
            }
            3 -> { // tRNS: 0, 128
                val i = raw(0)
                argb(if (i == 0) 0 else if (i == 1) 128 else 255, i * 50 % 256, (i * 30 + 7) % 256, 255 - i)
            }
            4 -> argb(to8(1), to8(0), to8(0), to8(0))
            else -> argb(to8(3), to8(0), to8(1), to8(2))
        }
    }

    private fun check(expected: IntArray, image: PngImage, message: String) =
        assertContentEquals(expected.map { it.toHexString() }, image.argb.map { it.toHexString() }, message)

    @Test
    fun every_colour_type_and_bit_depth() {
        assertEquals(30, FIXTURES.size)
        for (f in FIXTURES) {
            val image = decodePng(Base64.decode(f.base64))
            assertEquals(9 to 7, image.width to image.height)
            check(IntArray(63) { expected(f, it % 9, it / 9) }, image,
                "colour type ${f.colourType}, depth ${f.depth}, interlaced ${f.interlaced}")
        }
    }

    @Test
    fun every_kind_of_compressed_block() {
        val rgb = Fixture(2, 8, false, "")
        for (file in listOf(STORED, FIXED)) {
            val pixels = IntArray(63) { expected(rgb, it % 9, it / 9) or (0xFF shl 24) }
            check(pixels, decodePng(Base64.decode(file)), "stored or fixed")
        }
        val pixels = IntArray(40 * 30) {
            val x = it % 40
            val y = it / 40
            fun channel(c: Int) = ((x / 5) * (y / 7) * (c + 1) * 11 + x * x * y % 97) % 256
            (0xFF shl 24) or (channel(0) shl 16) or (channel(1) shl 8) or channel(2)
        }
        check(pixels, decodePng(Base64.decode(DYNAMIC)), "dynamic, in several IDAT chunks")
    }

    @Test
    fun the_files_of_the_encoder() {
        val matrix = Qr.encode("HELLO WORLD")
        val size = matrix.getWidth()
        val image = decodePng(matrix.toPng(scale = 3, quietZone = 2, dark = 0x102030, light = 0xF0E0D0))
        assertEquals((size + 4) * 3, image.width)
        for (y in 0 until image.height) for (x in 0 until image.width) {
            val mx = x / 3 - 2
            val my = y / 3 - 2
            val dark = mx in 0 until size && my in 0 until size && matrix.get(mx, my)
            assertEquals(if (dark) 0xFF102030.toInt() else 0xFFF0E0D0.toInt(), image.argb[y * image.width + x])
        }
        // 16 pixels per module: more than one stored block
        assertEquals("HELLO WORLD", Qr.decode(decodePng(matrix.toPng(scale = 16)).toLuminanceSource()).getText())
    }

    @Test
    fun transparent_pixels_are_white_paper() {
        val image = PngImage(4, 1, intArrayOf(0, 0xFF000000.toInt(), 0x80000000.toInt(), 0x00FFFFFF))
        assertContentEquals(byteArrayOf(-1, 0, 127, -1), image.toLuminanceSource().getMatrix())
    }

    @Test
    fun damaged_files_are_refused() {
        for (base64 in listOf(FIXED, FIXTURES.last().base64)) {
            val file = Base64.decode(base64)
            for (length in file.indices) assertRefused(file.copyOf(length))
            for (i in file.indices) assertRefused(file.copyOf().also { it[i] = (it[i] + 1).toByte() })
        }
        assertRefused(ByteArray(0))
        assertRefused("GIF89a, not a PNG file at all".encodeToByteArray())
    }

    private fun assertRefused(file: ByteArray) {
        val message = assertFailsWith<IllegalArgumentException> { decodePng(file) }.message
        assertTrue(message!!.startsWith("Cannot decode the PNG: "), message)
    }

    private companion object {
        val FIXTURES = listOf(
            Fixture(0, 1, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHAQAAAADy4FrNAAAAAnRSTlMAAQGU/a4AAAAdSURBVHjaYwhlYPzfyBTWwHyVkSVsNcP/BsbQ1QBERQcNsImWJgAAAABJRU5ErkJggg=="),
            Fixture(0, 1, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHAQAAAAGF52pbAAAAAnRSTlMAAQGU/a4AAAAhSURBVHjaY2BgYGACYkYwZPjA+IGJgbmC4X8D4/9GoDgANDEFZuMakMQAAAAASUVORK5CYII="),
            Fixture(0, 2, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHAgAAAAC1QCAdAAAAAnRSTlMAAQGU/a4AAAAkSURBVHjaY7C0ZGAMZXjNFBPjwNwqJsQSw3CcITTUgXEjw3kAVlIG8Ch7mw8AAAAASUVORK5CYII="),
            Fixture(0, 2, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHAgAAAAHCRxCLAAAAAnRSTlMAAQGU/a4AAAArSURBVHjaY2BgYGBiYFjAuICx4wcQMdxlvMvEwJzPEBrqwHiX4TFTRUUDAKPvCpKdMrkQAAAAAElFTkSuQmCC"),
            Fixture(0, 4, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHBAAAAAA6ANW9AAAAAnRSTlMAAQGU/a4AAAA1SURBVHjaASoA1f8AB+XDoYAB1QAAAPsCzvASNFADIBorvEIE3vASVlAAHZUdlRAB65qqmpdGCA+9YCocGwAAAABJRU5ErkJggg=="),
            Fixture(0, 4, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHBAAAAAFNB+UrAAAAAnRSTlMAAQGU/a4AAAA5SURBVHjaY+BgOMDkcIDhFeMyxjUmDowvXEwYSg0ZTV2YDlgwW7sxXAWCC4yFLi4uxkxrHqhELAAAd/sQuwC5NzoAAAAASUVORK5CYII="),
            Fixture(0, 8, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHCAAAAAD/8Di8AAAAAnRSTlMAAQGU/a4AAAA9SURBVHjaY2Bg5xOVUdYytGDk5YACJl4+fgFBIWERUWYpHl5ePj5+fgEWXm4oYHD0jUwtrO2cupDRjxcKAMW2B4wBHzV3AAAAAElFTkSuQmCC"),
            Fixture(0, 8, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHCAAAAAGI9wgqAAAAAnRSTlMAAQGU/a4AAABLSURBVHjaY2CwYJBhMknoYeDTYvTSYZQSAgJGPykgYGAXVTZkVAbymWQUVDSYbWTlFRl4RWVVdU1tXX0Z1bmggElKRk5BSUVNQwsAT3UIcT3N81cAAAAASUVORK5CYII="),
            Fixture(0, 16, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHEAAAAACvYOT/AAAAAnRSTlMAAQGU/a4AAAB6SURBVHjaY2BgYLvLu0tkunSJUqCmngG32QtGnv0cNyCQHUoz8e7n28W/lX+DwGqhZcILReaITmeW+sdzhOcQUGIvUGoH31Z+Yxae/dwnubcC8UkuIOaew32SwX63d324czJ73umq/rbgSeJzbzP6VPHu59nPC4YQGgAI0DCp+nm+UQAAAABJRU5ErkJggg=="),
            Fixture(0, 16, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHEAAAAAHYZ9RpAAAAAnRSTlMAAQGU/a4AAACGSURBVHjaY2BgMHvBIF3CZPQnTqHThYF3l6Yeo0eftgqjZJ3QMsFlQkDI6FMlWSdVB8IMbHdFpisFGnAzKgVCJJmkSxQSlH3ULZitr8vky6cqRDPw7BeZLpOv4q4jb/zd+rzzcu96RjVbrnOc57igEMRikqyTLpHLUkhQDFP2UXXSsNDUAwDA0ShTjj9DVAAAAABJRU5ErkJggg=="),
            Fixture(2, 8, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHCAIAAABV+fA3AAAABnRSTlMAHQA6AFcqJfCzAAAAgUlEQVR42mNgkLViV3Hk0/YQNfKXsQxTdojVck8x9Mu2CC1i5NVy58ABmHh5efn4+Pj5+QUEBAQFBYWEhISFhUVERERFRZmlNM15eHh4wYAPDPjBAKiUBSjEjQMwOMZV+2a1R5ZNTm2aX9i3unbW9s5lh6duOr9w321Gv+wOXhwAAG1cHYTUZdmhAAAAAElFTkSuQmCC"),
            Fixture(2, 8, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHCAIAAAEi/sChAAAABnRSTlMAHQA6AFcqJfCzAAAAnUlEQVR42mNgkLWyCC1ikLEMYzIJzEuondWz8hgDn7aHlnsKo1d6i46ODqOUeYgQEmD0y+6QQgIM7CqOokb+yg6xhn7ZjEAKrpJJRkZGQUFBRUVFQ0OD2cYrUlZWVl5eXlFRkYFXyx2oR9YqXNUpXtcr3TQo3zaq3DWp3jernVHdJZELB2AC2gc0VE5ODmiukpIS0Gg1NTWg6VpaWgAUHiI2/keayQAAAABJRU5ErkJggg=="),
            Fixture(2, 16, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHEAIAAAAFaSx0AAAABnRSTlMcbzjeVU18+XmlAAABGklEQVR42mNgYJDJt7jHdlfZx3437y4tTbcZItMN2XxLpUvMH4cEKQXaHYjW19RznZvEY8DtU5Xx0uxFcHj+MUae/SBBjhsQyH6DAwmyo/ERaph49/Ps593Pt4t3F98u/q1guEFgAxCvFgRCoWUgKLxQaKHwQpE5wnNE5ohOF50uMp1Z6p+GmdlbniM8R7iP8BziPcTjxLsfBPn28u7l28u3i88KaNwO/h18O/hARpryGwtsFtjMArKLZz/3SSDcxb2V6yQ3Aq7mOonEX8g9B8FjsN8do1Ux07s+/V1LbLhz8aYJisns9WWzn+ad7rZavrKqf9q/zbltwYsO7TecJL6u7dTXubd3eV3byQgKndYIiMN4oBjBwyUOABtMmYywHYIDAAAAAElFTkSuQmCC"),
            Fixture(2, 16, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHEAIAAAFybhziAAAABnRSTlMcbzjeVU18+XmlAAABHElEQVR42mNgYJDJt7hn9iI4PP8Yg3SJ+eOQICajP/7Z2bfiFKr6p/3rdFm6+ZASA+8uLU23GZp6rnOTeBg9+lL+NuZoq+ioaKswStaZvg2KEVoGgoJIGMJn9KnKeNkaIVknVYcNM7DdVfax3y0y3ZDNt1Qp0O5AtL4BN0gLI4SDbBiExSRdIlMiXaKQIJ+gkKDsA4LqFiDIbH3doy/8mEy+bL5MvnyqXKp8qkK0YrRCNAPPfpC7IXaAPBvqq+LusC1WVUce5BHj7wFpOVetz0fYlax1Xp4gVtPqXZ/+riWWUc3WaU28NNc5rnOcQMiFBNF5yHwmiNekS0DulMuSzZLLArlVPkExTClMMQziYlUnVSc1Jw2wuzX1QBAAc56DJTRiiloAAAAASUVORK5CYII="),
            Fixture(3, 1, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHAQMAAADgVfUjAAAABlBMVEUAB/8yJf5cW10sAAAAAnRSTlMAgJsrThgAAAAdSURBVHjaYwhlYPzfyBTWwHyVkSVsNcP/BsbQ1QBERQcNsImWJgAAAABJRU5ErkJggg=="),
            Fixture(3, 1, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHAQMAAAGXUsW1AAAABlBMVEUAB/8yJf5cW10sAAAAAnRSTlMAgJsrThgAAAAhSURBVHjaY2BgYGACYkYwZPjA+IGJgbmC4X8D4/9GoDgANDEFZuMakMQAAAAASUVORK5CYII="),
            Fixture(3, 2, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHAgMAAACn9Y/zAAAADFBMVEUAB/8yJf5kQ/2WYfyxzLHfAAAAAnRSTlMAgJsrThgAAAAkSURBVHjaY7C0ZGAMZXjNFBPjwNwqJsQSw3CcITTUgXEjw3kAVlIG8Ch7mw8AAAAASUVORK5CYII="),
            Fixture(3, 2, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHAgMAAAHQ8r9lAAAADFBMVEUAB/8yJf5kQ/2WYfyxzLHfAAAAAnRSTlMAgJsrThgAAAArSURBVHjaY2BgYGBiYFjAuICx4wcQMdxlvMvEwJzPEBrqwHiX4TFTRUUDAKPvCpKdMrkQAAAAAElFTkSuQmCC"),
            Fixture(3, 4, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHBAMAAAAotXpTAAAAMFBMVEUAB/8yJf5kQ/2WYfzIf/v6nfosu/le2fiQ9/fCFfb0M/UmUfRYb/OKjfK8q/HuyfAxPYq2AAAAAnRSTlMAgJsrThgAAAA1SURBVHjaASoA1f8AB+XDoYAB1QAAAPsCzvASNFADIBorvEIE3vASVlAAHZUdlRAB65qqmpdGCA+9YCocGwAAAABJRU5ErkJggg=="),
            Fixture(3, 4, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHBAMAAAFfskrFAAAAMFBMVEUAB/8yJf5kQ/2WYfzIf/v6nfosu/le2fiQ9/fCFfb0M/UmUfRYb/OKjfK8q/HuyfAxPYq2AAAAAnRSTlMAgJsrThgAAAA5SURBVHjaY+BgOMDkcIDhFeMyxjUmDowvXEwYSg0ZTV2YDlgwW7sxXAWCC4yFLi4uxkxrHqhELAAAd/sQuwC5NzoAAAAASUVORK5CYII="),
            Fixture(3, 8, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHCAMAAADtRZdSAAADAFBMVEUAB/8yJf5kQ/2WYfzIf/v6nfosu/le2fiQ9/fCFfb0M/UmUfRYb/OKjfK8q/HuyfAg5+9SBe6EI+22QezoX+safepMm+l+ueiw1+fi9eYUE+VGMeR4T+OqbeLci+EOqeBAx99y5d6kA93WIdwIP9s6Xdpse9memdjQt9cC1dY089VmEdSYL9PKTdL8a9EuidBgp8+Sxc7E4832AcwoH8taPcqMW8m+ecjwl8citcZU08WG8cS4D8PqLcIcS8FOacCAh7+ypb7kw70W4bxI/7t6HbqsO7neWbgQd7dClbZ0s7Wm0bTY77MKDbI8K7FuSbCgZ6/Sha4Eo602waxo36ua/arMG6n+OagwV6didaaUk6XGsaT4z6Mq7aJcC6GOKaDAR5/yZZ4kg51WoZyIv5u63Zrs+5keGZhQN5eCVZa0c5XmkZQYr5NKzZJ865GuCZDgJ48SRY5EY412gYyon4vavYoM24k++YhwF4eiNYbUU4UGcYQ4j4NqrYKcy4HO6YAAB38yJX5kQ32WYXzIf3v6nXosu3le2XiQ93fCFXb0M3UmUXRYb3OKjXK8q3HuyXAg529SBW6EI222QWzoX2safWpMm2l+uWiw12fi9WYUE2VGMWR4T2OqbWLci2EOqWBAx19y5V6kA13WIVwIP1s6XVpse1memVjQt1cC1VY081VmEVSYL1PKTVL8a1EuiVBgp0+SxU7E4032AUwoH0taPUqMW0m+eUjwl0citUZU00WG8US4D0PqLUIcS0FOaUCAhz+ypT7kwz0W4TxI/zt6HTqsOzneWTgQdzdClTZ0szWm0TTY7zMKDTI8KzFuSTCgZy/ShS4Eoy02wSxo3yua/SrMGyn+OSgwVydidSaUkyXGsST4zyMq7SJcCyGOKSDARx/yZR4kgx1WoRyIvxu63Rrs+xkeGRhQNxeCVRa0cxXmkRQYrxNKzRJ86xGuCRDgJw8SRQ5EYw12gQyonwvavQoM2wk++QhwFweiNQbUUwUGcQQ4jwNqrQKcywHO6QAvR4DXAAAAAnRSTlMAgJsrThgAAAA9SURBVHjaY2Bg5xOVUdYytGDk5YACJl4+fgFBIWERUWYpHl5ePj5+fgEWXm4oYHD0jUwtrO2cupDRjxcKAMW2B4wBHzV3AAAAAElFTkSuQmCC"),
            Fixture(3, 8, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHCAMAAAGaQqfEAAADAFBMVEUAB/8yJf5kQ/2WYfzIf/v6nfosu/le2fiQ9/fCFfb0M/UmUfRYb/OKjfK8q/HuyfAg5+9SBe6EI+22QezoX+safepMm+l+ueiw1+fi9eYUE+VGMeR4T+OqbeLci+EOqeBAx99y5d6kA93WIdwIP9s6Xdpse9memdjQt9cC1dY089VmEdSYL9PKTdL8a9EuidBgp8+Sxc7E4832AcwoH8taPcqMW8m+ecjwl8citcZU08WG8cS4D8PqLcIcS8FOacCAh7+ypb7kw70W4bxI/7t6HbqsO7neWbgQd7dClbZ0s7Wm0bTY77MKDbI8K7FuSbCgZ6/Sha4Eo602waxo36ua/arMG6n+OagwV6didaaUk6XGsaT4z6Mq7aJcC6GOKaDAR5/yZZ4kg51WoZyIv5u63Zrs+5keGZhQN5eCVZa0c5XmkZQYr5NKzZJ865GuCZDgJ48SRY5EY412gYyon4vavYoM24k++YhwF4eiNYbUU4UGcYQ4j4NqrYKcy4HO6YAAB38yJX5kQ32WYXzIf3v6nXosu3le2XiQ93fCFXb0M3UmUXRYb3OKjXK8q3HuyXAg529SBW6EI222QWzoX2safWpMm2l+uWiw12fi9WYUE2VGMWR4T2OqbWLci2EOqWBAx19y5V6kA13WIVwIP1s6XVpse1memVjQt1cC1VY081VmEVSYL1PKTVL8a1EuiVBgp0+SxU7E4032AUwoH0taPUqMW0m+eUjwl0citUZU00WG8US4D0PqLUIcS0FOaUCAhz+ypT7kwz0W4TxI/zt6HTqsOzneWTgQdzdClTZ0szWm0TTY7zMKDTI8KzFuSTCgZy/ShS4Eoy02wSxo3yua/SrMGyn+OSgwVydidSaUkyXGsST4zyMq7SJcCyGOKSDARx/yZR4kgx1WoRyIvxu63Rrs+xkeGRhQNxeCVRa0cxXmkRQYrxNKzRJ86xGuCRDgJw8SRQ5EYw12gQyonwvavQoM2wk++QhwFweiNQbUUwUGcQQ4jwNqrQKcywHO6QAvR4DXAAAAAnRSTlMAgJsrThgAAABLSURBVHjaY2CwYJBhMknoYeDTYvTSYZQSAgJGPykgYGAXVTZkVAbymWQUVDSYbWTlFRl4RWVVdU1tXX0Z1bmggElKRk5BSUVNQwsAT3UIcT3N81cAAAAASUVORK5CYII="),
            Fixture(4, 8, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHCAQAAABwkq/rAAAAX0lEQVR42mNgkGVX4dMWNZKxVHbQcjf0swhl5NXiQANMvLx8fPz8AgKCgkJCwsIiIqKizFKaPDy8vCAJkBRIkoWXlxsNMDjG+WZFlqU2FfbVzupcNnXTwn2Mftm8aAAAmB8RX9cWuvcAAAAASUVORK5CYII="),
            Fixture(4, 8, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHCAQAAAEHlZ99AAAAd0lEQVR42mNgkLUIZZCxZDIJTKjtWcnAp63lzuiVrqPDKGUuBAWMftlSUMDAriJqpOxg6Meo7ACRZJKRUVBQUdHQYLbxkpWVl1dUZODVEjWStVJ10vUyDbKNck3yzWJUd+FCA0xSUjIycnIKCkpKKipqahoaWloA3dsT02kPhXcAAAAASUVORK5CYII="),
            Fixture(4, 16, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHEAQAAAAgAnOoAAAAz0lEQVR42mNgYJDJZ7ur7MO7S0tTZLohm3SJ+WOlQLsDmnqucw24farMXgSHM/Ls19TjuAGC7Dc4bqCzIDwm3v08+/l28e7i3wqEGwQ2CKwWXC20TGiZ8EKhhSJzhOeIThedziz1T8OM5wgQHuI9xLufdz/fXt69fLv4rPh38O/gA2k0FtjMwgOU4D4JhFu5TnJD4Go4aw6ExWC/O0bLuz79Xbhz8aZk9vqyvNPdVlX90/61BS86NEl8Xdvc27u8GH2qMl6CrAGZCIE8+9H5AHstY5KZ3M11AAAAAElFTkSuQmCC"),
            Fixture(4, 16, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHEAQAAAFXBUM+AAAA3UlEQVR42mNgYJDJN3sRHM4gXWL+mMnoj392nEJVf6fL0s0MvLu0NDX1XOcyevSl/NVW0VFhlKwzfSu0TGiZ4DIEyehTlfFSsk4KCCXrYDQD211lH5HphmxKgXYHDLh9qhhBDIgGiFYm6RKZEoUE+QRlH2UfdQt1C2br6x59Mvmy+fKpcqkK0YrRDDz7NfVAZsjkW9xTcXfYpiPv0Wf8PSDN+nyEnfPyBDHv+vR3jGq2Tmu4znGd4zzHBYWYLCaQs6RLpEvksmSzQHYqhimFgexVdVJ10gDaramnqQcAkfJUhdeeThIAAAAASUVORK5CYII="),
            Fixture(6, 8, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHCAYAAADam2dgAAAAkElEQVR42mNgkLUKZ1dxjOPT9kgVNfLPkbEMK1Z2iK3Sck9pNPTL7rAILepn5AXyOAgAJl4g4AMCfiAQAAJBIBACAmEgEAECUSBgltI0d+MBAl4o4IMCfigAaWQBSXATAAyOcdUzfLPal0SWTd6Q2jR/T2Hf6hO1s7Zf6Vx2+MHUTeffLNx3+wcj0ANLeQkAADwAK/ySJlQxAAAAAElFTkSuQmCC"),
            Fixture(6, 8, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHCAYAAAGtnFf2AAAArklEQVR42mNgkLUKtwgt6meQsQwrZjIJzOtOqJ21vWflsccMfNoeqVruKY2MXuktC3WAgFHKPKRQCA0w+mV3LJVCAwzsKo5xokb+OcoOsVWGQBWMIAayNiYZIFAAAhUg0AACZhuvyHRZIJAHAkUgYOAFWg4yA+jCElWn+BpdoDtMg/J7bKPKp7gm1c/xzWpfwqjukljHRQAwgZwEsk8OCEB2KgEByF41IADZrQUEAFoOM5kABSXyAAAAAElFTkSuQmCC"),
            Fixture(6, 16, false, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHEAYAAACKC7sjAAABT0lEQVR42mNgYJDJt7gX6st2V9nHfneMFu8uLU23GcnsItMN2XxLM59Il5g/DgkqOKgUaHcgWr98nqae69wknrpqA26fqoyXrRFmL4LD84/1mDLy7IdIcdwAQXYoRoXYRVFlmHj38+wHYb5dvLv4gJB/KxRuENgAwgKrBcFQaBkICi4TXii0EIRF5gjPEQFC0emi00WAmFnqn4aZ2VsXVZ4jPEe4gZjnEO8hHifeQ7z7eSEW7OXdC8S2QEuswBbt4N/BB8Igy0yB2Fhgs8Bm/s0sEPfw7uc+CYS7gHgrF5AFwmC4AYhXo4iA4EIgbw6KyHQGUABXzJzK4V2f/q4ldsGZcOfiTRMU10xIZq8vm/10R0je6W6r5SuPSFT1T/u3Off8nbbgRYf2G95eMEl8Xdupr89T5t7e5XVt52cNRkjYLzwO8QosxHiRIKoILnkAavrPHZDb46oAAAAASUVORK5CYII="),
            Fixture(6, 16, true, "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHEAYAAAH9DIu1AAABUklEQVR42mNgYJDJt7gX6mv2Ijg8/1iPKYN0ifnjkKCCg0xGf/yzs291eMYpVPVP+7c5t9Nl6eZDSvcmMvDu0tJ0m5HMrqnnOjeJp66a0aMv5W9jztzb2io6KtpAyChZZ/o2KCbvtNAyCBSEYnQWo09VxsvWiIXHJeuk6kAYQkrWofMZ2O4q+9jvjtESmW7I5lua+UQp0O5AtH75PANuiBGMMAGEBajWMUmXyJSAsEKCfAIIK/uAoIqPugUEMltf9+gLP5ZaK5Mvmw/C8qlyqSCsEK0YDcIMPPshPoa5ARJwhXtU3B22xapWTtGRhwSE8feAtJyrnS7W5yPsStZOlHFeniBW0zrji3d9+ruW2AVnGNVsndbES1d3cZ3jOscJxQiIKYJLHRMsmKRLIL6Ty5LNAmGQ/0C+VAxTCgNhiF+VfVSdVJ3UgFgD6mdNPRDU0gMAl7+0t5QBtbUAAAAASUVORK5CYII="),
        )

        const val DYNAMIC =
            "iVBORw0KGgoAAAANSUhEUgAAACgAAAAeCAIAAADRv8uKAAACvElEQVR42sWXeVzPeR7H1U833XeR7vtX6dCpdBC66Y5hmcEwxM5a" +
            "M1Yzs45l3NeMYVk8mFFN5Si1GvIo15KKlJD6FdHhSFt+6dznz28fOYb9d3+PRz1+1e/7eb9f1/v9adiw/9NLRvIlIyMQCOTk5BQU" +
            "FJSUlFRUVEaOHKmmpqahoXHy5EkdHR09PT0DA4MzZ86MGjXKxMTE1NS0uLjY0tLy0qVLtra29vb2paWlTk5OFRUVrq6ut27dqq6u" +
            "9vLyunv3rp+fX11dnUgkCgoKevjw4aNHj5qbm6dOnfrkyRNZaeHhw4dTUl1dnQIWFhYcUV9f397eTkP6+voc+vjxY1lZWarev39/" +
            "YGCA2k1NTSNGjKDM4OCgg4NDT08PHfT399+4cUNRUZFiRkZGYrG4qqpKV1e3u7u7trbW3NwcVF1dXQ0NDQIKcyJYOUVLS8vQ0BA0" +
            "HDRu3Dj+/OzZM97fuXOnpaXl1atXPj4+gOaR3NxcKtGojY0N369cucKzZWVlFKPqy5cvacvDw4M3IOFkHoEhONPU1FRWVq6srBz+" +
            "HuKCggIqgZhPDyHmUN5kZGScO3eOo2kcxLAKmSCGhvcQ0/2ECRMoM3bsWJoODAxsef3iQWqBmN9IdEZdbW1tR0fHqKgoY2PjadOm" +
            "cSjI0BilERghQ0JC6NTb25sm4uPjg4ODQe/r6ztp0qSUlBQqoSJuiImJ8fT0hAYzMzMrKys3N7ewsDAcg+SqqqoREREQaWdnZ21t" +
            "LTGXvLw8DIwePZpfIQkMP336NCkp6ciRI9SmAwqDDNnCw8NRC3pycnJokQKQFhAQ0NbWhpywQqMA5dybN2/6+/u3trbCNlJSleYu" +
            "XrwIB7gE9O+Yi+MsnLydvEN8J8W0dg1LmbfMwClEGJz0sEe9X8tWXxhcP8x0wCTAJGB24Jw18tahnnO3zd78T/v4Fw+a+gAAArxJ" +
            "REFU1WLzSKuYNBnPJW4LDy84eNt/edaKnEcz/tHgtfLsijN9CXtrvf9yznZ5SepZ5YSjHYFba7fW2gqkVNMRLujs7Ky6Jxo/fnxh" +
            "YWFvby8yd3T3Ozs7Qy8gsKWN0BXNoBFzwqSusSlBAgqGAvEocxu6v3r1KuQ1NjbWNs5D8s7OL+GsqenTptZUH59CXFxZOU1W9q/v" +
            "m0tFXqOkpMTFxYVzb9++LRAo5+fnIxIOksaJJojT+fPn0eVadSayEadr165hHMxFUiFTGievYCcyiXY1NXk6Ot1+fqHFxTWQP2NG" +
            "XFZWg8RcuAa1EBVVgiISo5I/UzeyColKdvQMcpsyKzgpdX7aLv/YhXYBcW6xyyfN37B46/HQBd97xK8IWrIvce2J1Tn3Zm0qiF6V" +
            "PntP+dcnmieuyv3bua6VJ1u2VGhO3nj9q8L+lAOiabtvLzgtWF9llvRL56FnPvua3SXmgjfiwbjBOyP1zYEoFAofPHhAcA0tnckf" +
            "sSFaeNB6rB9pCQ0NhUOgV9a1MJhiY2NpvaioaEJYPC6DP4KABE+7BYmJiVlZWUwkBEr+bCmaYj3ohBjZ3+dYOrnw6tuTi2JSqnGA" +
            "lGrp5HJ3d5dSTY5R9/eTizEyNLkYTe9MLgTnb/yMHsZm1oRHOj145oW4j8CAg2afP39e3ySJB6GniRcvXugZmxEbKKG5e/fujfMN" +
            "pBLOystzp281bUPwgEEozHZw+LW86q69fSaepTkXlxPvmAvGiFNZTQ32Br2uvIaBk7exQABQ2NZXMrEZPx0VSKGFnBygPed+49zd" +
            "ra19vby83Eq1Tcb1spu5OeT7e/Xo6paEzpTMg0ClvgtpKxlkYTYW+Vvyg9zcAABuiblIPTMIG3Po59/+ED7nq4i5X3+x+qfJn/wJ" +
            "7yzd/6+Jyw54fbp9yvLDW29orTw7uPayUtiWikBEmDcAAAK8SURBVB23dDMFyQtLjDJkk34eiPskXy3LaMNh9bQ88+1r/z37jw2R" +
            "uw32FwVd/tkuO9PpVFlM9YWZ3cUpL+tWaOZHt2WHNkrMBTjCSiN0wKyIjIzEETRBv+ZekYxSthjkI6SMniPNEhtSAT0BcYtAD1Us" +
            "CfbdaLcppIM9hnbkvk/TBj+CBzeg1N12eeYu1BJXJu4H1qI0x0NrEZOzdobWotRc0rWYmZk5tBaTk5OlS2Iox++tRXbz++aid4aL" +
            "NAaKWqPxDmGYOHGiRDkXX9rHPkwiCpNsYiYntxaIZO+JWJaVQGFuBGMOjrF09qEbDlXdooqHHy3towxvUJ2Z3967jhlXVOSfkJAA" +
            "kjfm4lxm9azlm7KzswkJiKOjo3tfx4nPYWa2AmtRQeG+o+PQRcAExLaDttK1SJxoAsStiq24qc1ITxonUgviUD8/fqyv/+3NWgQi" +
            "C5FtCG5Ln2iG1BiPMFv/2KTUdfN3nV+fK1qy73JaRvX0b3+dn/GEeYS/tt3UXpTdvq7O46TyH472x+Kswz0xxc4Hdsos2dQzH5ft" +
            "Fiwt9C/Zobt3u85PBb7nsdjNRfI5kx/kRjQ3rNSpWqIkMRd7lGGJMGTf2G8mxHLxACikOYQvBhOi4hqC6zsjjasTG4UxDk9hX2wh" +
            "eAQXB0Bmr7EfzOFKkBG2RZuzT506hScQizQb+c5gNGFYBMUBb8x17NixIXN97M4F1UN3LkzwP+5c0hsIcr5trqE7F1RLzMXzoORE" +
            "YFm4hXAQnDMxJGf5lKqobLx+/TpNQIyhfSHBE/9ZjL3Jj7lrMIuLODDnaf1B5xoaxR+kiOE8Wui/Q1Nzj74+7cLBtkMn7iQmckh7" +
            "anv/qlUfuHMBhbscmYMoDqJfEHNFgXnJLVN0X31AHSYJ/YjvJIghE8S419HensEJYm5F6SKRj9F+JbG4pqZGUVdrsqQBAAABqElE" +
            "QVQXafgA9x55FXlRl4ijJOaCXsHruQh0ZEPImd8cjF62c/mPBZvLNab/UBO+9QYXiS9Pd5dYbSi2XL+jK2GXOGneVcfNGrsvhJaW" +
            "Rt06apt13K0gK0ZcOEuu92BIZlTXs52e5i05imW7TJoyFa7vNH2c5ajd21KR72kiL6672Fx+WmIu4oXmyIZTJn++kTlOflCUJNhN" +
            "XUSnMEF8MYWKQzhWwmVIg2xPRgrRhZuhlFthZCquISMYgumh5hzNXQVF2Tp9fX3tGmOBB+j09HRI+ujkenstvj25pOb64Fr82OTK" +
            "y8sbMhd35Li4uP9OLtSiI3BT++EwozFW9o2Pn8qpqL8aHO6d3Gd41Fnj7794h1TIjtwT+ny347mIVxsMrfInda7R8V/4Y7fqEbuA" +
            "aofAmgHtjAOR3222uaAlnLLXPTpmsdKl/tzvM0svPlI4VPxAWN5uPefgc93fjlf3T5i3pWNP0Tvm4sWdjwkFblDSuHRWd5Z1kk7i" +
            "iD/pTxon1oDKiHQ47+joADFrQII4v1GC+OrV4SJRi/sZ1AExt7Ohf2FYRdI4/QdCOdISip8YPAAAAABJRU5ErkJggg=="

        const val STORED =
            "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHCAIAAABV+fA3AAAAz0lEQVR4AQHEADv/AAAdOgckQQ4rSBUyTxw5ViNAXSpHZDFOazhV" +
            "cgENKkcICAgICAgICAgICAgICAgICAgICAgICAgCDQ0NDg4ODw8PEBAQEREREhISExMTFBQUFRUVAxopNwwMDA0NDQ0NDQ4ODg4O" +
            "Dg8PDw8PDxAQEAQNDQ0LCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsAQV57TWqHWXaTZYKfcY6rfZq3iabDlbLPob7bAU5riA0NDQ0N" +
            "DQ0NDQ0NDQ0NDQ0NDQ0NDQ0NDW1cHYQaHltLAAAAAElFTkSuQmCC"

        const val FIXED =
            "iVBORw0KGgoAAAANSUhEUgAAAAkAAAAHCAIAAABV+fA3AAAAgUlEQVR4AWNgkLViV3Hk0/YQNfKXsQxTdojVck8x9Mu2CC1i5NVy" +
            "58ABmHh5efn4+Pj5+QUEBAQFBYWEhISFhUVERERFRZmlNM15eHh4wYAPDPjBAKiUBSjEjQMwOMZV+2a1R5ZNTm2aX9i3unbW9s5l" +
            "h6duOr9w321Gv+wOXhwAAG1cHYSX3KqCAAAAAElFTkSuQmCC"
    }
}
