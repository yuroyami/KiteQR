/*
 * Copyright 2026 yuroyami
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 */

package io.github.yuroyami.kiteqr.render

/**
 * A tiny, dependency-free PNG encoder.
 *
 * It writes a fully-valid PNG using only *stored* (uncompressed) DEFLATE blocks,
 * so there is no compressor to get wrong. The output is larger than an
 * optimised PNG but decodes everywhere. That trade-off is fine for barcodes,
 * which are small and mostly flat. 8-bit truecolour (RGB), no interlace.
 *
 * Pure common Kotlin: no `java.util.zip`, no platform image APIs.
 */
internal object Png {

    private const val MAX_STORED = 0xFFFF

    internal val SIGNATURE = byteArrayOf(
        137.toByte(), 80, 78, 71, 13, 10, 26, 10,
    )

    /** Encode a width×height truecolour image. [rgb] is row-major, 3 bytes (R,G,B) per pixel. */
    fun encodeRgb(width: Int, height: Int, rgb: ByteArray): ByteArray {
        require(width > 0 && height > 0) { "width/height must be positive" }
        require(rgb.size == width * height * 3) { "rgb must be width*height*3 bytes" }

        val sink = ByteSink(rgb.size + 1024)
        sink.bytes(SIGNATURE)

        // IHDR
        val ihdr = ByteSink(13)
        ihdr.u32be(width)
        ihdr.u32be(height)
        ihdr.u8(8)   // bit depth
        ihdr.u8(2)   // colour type 2 = truecolour RGB
        ihdr.u8(0)   // compression: DEFLATE
        ihdr.u8(0)   // filter method 0
        ihdr.u8(0)   // no interlace
        chunk(sink, "IHDR", ihdr.toByteArray())

        // raw image = per scanline: filter byte 0x00 then the RGB triples
        val stride = width * 3
        val raw = ByteArray(height * (stride + 1))
        var rp = 0
        var sp = 0
        for (y in 0 until height) {
            raw[rp++] = 0 // filter: none
            rgb.copyInto(raw, rp, sp, sp + stride)
            rp += stride
            sp += stride
        }

        chunk(sink, "IDAT", zlibStored(raw))
        chunk(sink, "IEND", ByteArray(0))
        return sink.toByteArray()
    }

    /** Wrap [raw] in a zlib stream whose DEFLATE payload is stored (uncompressed) blocks. */
    private fun zlibStored(raw: ByteArray): ByteArray {
        val out = ByteSink(raw.size + raw.size / MAX_STORED * 5 + 16)
        out.u8(0x78) // CMF: CM=8 (deflate), CINFO=7 (32K window)
        out.u8(0x01) // FLG: no preset dict, fastest level; (0x78,0x01) is a valid checksum pair

        var off = 0
        while (off < raw.size) {
            val len = minOf(MAX_STORED, raw.size - off)
            val last = off + len >= raw.size
            out.u8(if (last) 1 else 0)            // BFINAL bit, BTYPE=00 (stored)
            out.u16le(len)                        // LEN
            out.u16le(len.inv() and 0xFFFF)       // NLEN = ~LEN
            out.bytes(raw, off, len)
            off += len
        }
        out.u32be(adler32(raw))
        return out.toByteArray()
    }

    private fun chunk(sink: ByteSink, type: String, data: ByteArray) {
        sink.u32be(data.size)
        val typeBytes = type.encodeToByteArray() // ASCII
        sink.bytes(typeBytes)
        sink.bytes(data)
        sink.u32be(crc32(typeBytes, data))
    }

    // ── checksums ────────────────────────────────────────────────────────────

    private val CRC_TABLE = IntArray(256) { n ->
        var c = n
        repeat(8) { c = if ((c and 1) != 0) (0xEDB88320.toInt() xor (c ushr 1)) else (c ushr 1) }
        c
    }

    private fun crc32(type: ByteArray, data: ByteArray): Int =
        updateCrc(updateCrc(-1, type, 0, type.size), data, 0, data.size).inv()

    /** The CRC-32 of the bytes from [start] to before [end]. */
    internal fun crc32(data: ByteArray, start: Int, end: Int): Int = updateCrc(-1, data, start, end).inv()

    private fun updateCrc(crc: Int, data: ByteArray, start: Int, end: Int): Int {
        var c = crc
        for (i in start until end) c = CRC_TABLE[(c xor data[i].toInt()) and 0xFF] xor (c ushr 8)
        return c
    }

    internal fun adler32(data: ByteArray): Int {
        val mod = 65521
        var a = 1
        var b = 0
        // Process in chunks to bound the number of modulo ops. The sums are signed: 3854 is the
        // longest run for which b cannot pass Int.MAX_VALUE (zlib's 5552 needs unsigned sums).
        var i = 0
        while (i < data.size) {
            val end = minOf(i + 3854, data.size)
            while (i < end) {
                a += data[i].toInt() and 0xFF
                b += a
                i++
            }
            a %= mod
            b %= mod
        }
        return (b shl 16) or a
    }

    // ── growable big-endian byte writer ──────────────────────────────────────

    private class ByteSink(initial: Int) {
        private var buf = ByteArray(if (initial < 16) 16 else initial)
        private var size = 0

        private fun ensure(n: Int) {
            if (size + n > buf.size) {
                var ns = buf.size * 2
                while (ns < size + n) ns *= 2
                buf = buf.copyOf(ns)
            }
        }

        fun u8(v: Int) { ensure(1); buf[size++] = (v and 0xFF).toByte() }
        fun u16le(v: Int) { u8(v); u8(v ushr 8) }
        fun u32be(v: Int) { u8(v ushr 24); u8(v ushr 16); u8(v ushr 8); u8(v) }
        fun bytes(b: ByteArray, off: Int = 0, len: Int = b.size) {
            ensure(len); b.copyInto(buf, size, off, off + len); size += len
        }
        fun toByteArray(): ByteArray = buf.copyOf(size)
    }
}
