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

import io.github.yuroyami.kiteqr.RGBLuminanceSource

/**
 * The pixels of a decoded PNG file, see [decodePng].
 *
 * @property width width in pixels.
 * @property height height in pixels.
 * @property argb the pixels row by row as 0xAARRGGBB. The colour is not multiplied by the alpha.
 */
class PngImage(val width: Int, val height: Int, val argb: IntArray) {
    init {
        require(width > 0 && height > 0) { "Both dimensions must be greater than 0: ${width}x$height" }
        require(argb.size.toLong() == width.toLong() * height) { "argb must have width * height pixels" }
    }
}

/**
 * The input for a reader or `Qr.decode`. Transparent pixels count as white paper behind the code.
 */
fun PngImage.toLuminanceSource(): RGBLuminanceSource =
    RGBLuminanceSource(width, height, IntArray(argb.size) { overWhite(argb[it]) })

private fun overWhite(argb: Int): Int {
    val alpha = argb ushr 24
    if (alpha == 255) return argb
    fun channel(shift: Int) = ((((argb ushr shift) and 0xFF) * alpha + 255 * (255 - alpha)) + 127) / 255 shl shift
    return (0xFF shl 24) or channel(16) or channel(8) or channel(0)
}

/**
 * Decodes a PNG file: every colour type, bit depth and filter, palettes, transparency and Adam7
 * interlacing. Samples of 16 bits are rounded to 8. Colour profiles and gamma are ignored.
 *
 * Pure common Kotlin, like the rest of KiteQR, so it works on every target.
 *
 * @throws IllegalArgumentException if [bytes] is not a PNG file, or a truncated or damaged one.
 */
@Throws(IllegalArgumentException::class)
fun decodePng(bytes: ByteArray): PngImage = PngDecoder(bytes).decode()

private fun damaged(what: String): Nothing = throw IllegalArgumentException("Cannot decode the PNG: $what")

private class PngDecoder(private val file: ByteArray) {

    private var width = 0
    private var height = 0
    private var depth = 0
    private var colourType = 0
    private var interlaced = false
    private var palette: IntArray? = null
    private var transparent: IntArray? = null // the raw samples of the transparent colour

    fun decode(): PngImage {
        val signature = Png.SIGNATURE
        if (file.size < signature.size || signature.indices.any { file[it] != signature[it] }) {
            damaged("it does not start with the PNG signature")
        }
        val idat = readChunks()

        val passes = if (interlaced) ADAM7 else WHOLE_IMAGE
        var size = 0L
        for (pass in passes) {
            if (pass.width(width) > 0) size += (1 + rowBytes(pass.width(width))) * pass.height(height)
        }
        // DEFLATE cannot shrink data to less than 1/1032. This stops a small file from asking for a lot of memory.
        if (size > idat.size * 1032L) damaged("the image data is too short for $width x $height pixels")
        if (size > Int.MAX_VALUE || width.toLong() * height > Int.MAX_VALUE) damaged("$width x $height pixels are too many")

        val raw = Inflater(idat).inflate(size.toInt())
        val argb = IntArray(width * height)
        var pos = 0
        for (pass in passes) {
            pos = readPass(raw, pos, pass, argb)
        }
        return PngImage(width, height, argb)
    }

    // -- chunks ---------------------------------------------------------------

    /** Reads the header, the palette and the transparency, and returns the joined image data. */
    private fun readChunks(): ByteArray {
        val idat = ArrayList<IntRange>()
        var pos = Png.SIGNATURE.size
        while (true) {
            if (file.size - pos < 12) damaged("the file is truncated")
            val length = int(pos)
            if (length < 0 || length > file.size - pos - 12) damaged("the file is truncated")
            val type = file.decodeToString(pos + 4, pos + 8)
            val start = pos + 8
            val end = start + length
            if (Png.crc32(file, pos + 4, end) != int(end)) damaged("the checksum of the $type chunk is wrong")
            if ((type == "IHDR") != (width == 0)) damaged("the IHDR chunk must come first, and once")
            when (type) {
                "IHDR" -> readHeader(start, length)
                "PLTE" -> readPalette(start, length)
                "tRNS" -> readTransparency(start, length)
                "IDAT" -> idat += start until end
                "IEND" -> break
                // The 6th bit of the first letter tells whether a decoder can skip a chunk that it does not know.
                else -> if (file[pos + 4].toInt() and 0x20 == 0) damaged("unknown chunk $type")
            }
            pos = end + 4
        }
        if (idat.isEmpty()) damaged("it has no image data")
        if (colourType == PALETTE && palette == null) damaged("it has no palette")
        val data = ByteArray(idat.sumOf { it.last - it.first + 1 })
        var at = 0
        for (range in idat) {
            file.copyInto(data, at, range.first, range.last + 1)
            at += range.last - range.first + 1
        }
        return data
    }

    private fun readHeader(start: Int, length: Int) {
        if (length != 13) damaged("the header is $length bytes long, not 13")
        width = int(start)
        height = int(start + 4)
        depth = byte(start + 8)
        colourType = byte(start + 9)
        if (width <= 0 || height <= 0) damaged("bad dimensions")
        val depths = when (colourType) {
            GREY -> listOf(1, 2, 4, 8, 16)
            PALETTE -> listOf(1, 2, 4, 8)
            RGB, GREY_ALPHA, RGB_ALPHA -> listOf(8, 16)
            else -> damaged("unknown colour type $colourType")
        }
        if (depth !in depths) damaged("bit depth $depth with colour type $colourType")
        if (byte(start + 10) != 0) damaged("unknown compression method")
        if (byte(start + 11) != 0) damaged("unknown filter method")
        interlaced = when (byte(start + 12)) {
            0 -> false
            1 -> true
            else -> damaged("unknown interlace method")
        }
    }

    private fun readPalette(start: Int, length: Int) {
        if (length == 0 || length % 3 != 0 || length > 256 * 3) damaged("the palette is $length bytes long")
        palette = IntArray(length / 3) {
            val at = start + 3 * it
            argb(255, byte(at), byte(at + 1), byte(at + 2))
        }
    }

    private fun readTransparency(start: Int, length: Int) {
        when (colourType) {
            PALETTE -> {
                val colours = palette ?: damaged("the tRNS chunk comes before the palette")
                if (length > colours.size) damaged("the tRNS chunk is longer than the palette")
                for (i in 0 until length) colours[i] = (colours[i] and 0xFFFFFF) or (byte(start + i) shl 24)
            }
            GREY, RGB -> {
                val samples = if (colourType == GREY) 1 else 3
                if (length != 2 * samples) damaged("the tRNS chunk is $length bytes long")
                transparent = IntArray(samples) { (byte(start + 2 * it) shl 8) or byte(start + 2 * it + 1) }
            }
            else -> damaged("a tRNS chunk with colour type $colourType")
        }
    }

    private fun byte(at: Int): Int = file[at].toInt() and 0xFF

    private fun int(at: Int): Int =
        (byte(at) shl 24) or (byte(at + 1) shl 16) or (byte(at + 2) shl 8) or byte(at + 3)

    // -- pixels ---------------------------------------------------------------

    private val channels: Int
        get() = when (colourType) {
            RGB -> 3
            GREY_ALPHA -> 2
            RGB_ALPHA -> 4
            else -> 1
        }

    private fun rowBytes(width: Int): Long = (width.toLong() * channels * depth + 7) / 8

    /** Undoes the filters of one pass, in place, and writes its pixels. Returns where the next pass starts. */
    private fun readPass(raw: ByteArray, start: Int, pass: Pass, argb: IntArray): Int {
        val passWidth = pass.width(width)
        if (passWidth == 0) return start
        val rowBytes = rowBytes(passWidth).toInt()
        val pixelBytes = maxOf(1, channels * depth / 8)
        val samples = IntArray(channels)
        var row = start
        for (y in 0 until pass.height(height)) {
            val filter = raw[row++].toInt()
            unfilter(raw, filter, row, if (y == 0) -1 else row - rowBytes - 1, rowBytes, pixelBytes)
            val out = (pass.top + y * pass.stepY) * width + pass.left
            for (x in 0 until passWidth) {
                for (c in samples.indices) samples[c] = sample(raw, row, x * samples.size + c)
                argb[out + x * pass.stepX] = colour(samples)
            }
            row += rowBytes
        }
        return row
    }

    private fun sample(raw: ByteArray, row: Int, index: Int): Int = when (depth) {
        8 -> raw[row + index].toInt() and 0xFF
        16 -> ((raw[row + 2 * index].toInt() and 0xFF) shl 8) or (raw[row + 2 * index + 1].toInt() and 0xFF)
        else -> {
            val bit = index * depth
            (raw[row + bit / 8].toInt() ushr (8 - depth - bit % 8)) and ((1 shl depth) - 1)
        }
    }

    private fun colour(s: IntArray): Int {
        if (colourType == PALETTE) {
            val colours = palette!!
            if (s[0] >= colours.size) damaged("a pixel has colour ${s[0]} of a palette with ${colours.size}")
            return colours[s[0]]
        }
        val alpha = when {
            colourType == GREY_ALPHA -> to8Bits(s[1])
            colourType == RGB_ALPHA -> to8Bits(s[3])
            transparent?.contentEquals(s) == true -> 0
            else -> 255
        }
        val red = to8Bits(s[0])
        return if (s.size < 3) argb(alpha, red, red, red) else argb(alpha, red, to8Bits(s[1]), to8Bits(s[2]))
    }

    private fun to8Bits(sample: Int): Int = when (depth) {
        8 -> sample
        16 -> (sample * 255 + 32767) / 65535
        else -> sample * 255 / ((1 shl depth) - 1)
    }

    private fun argb(a: Int, r: Int, g: Int, b: Int): Int = (a shl 24) or (r shl 16) or (g shl 8) or b

    private fun unfilter(raw: ByteArray, filter: Int, row: Int, above: Int, rowBytes: Int, pixelBytes: Int) {
        if (filter !in 0..4) damaged("unknown filter $filter")
        if (filter == 0) return
        for (i in 0 until rowBytes) {
            val a = if (i >= pixelBytes) raw[row + i - pixelBytes].toInt() and 0xFF else 0
            val b = if (above >= 0) raw[above + i].toInt() and 0xFF else 0
            val predicted = when (filter) {
                1 -> a
                2 -> b
                3 -> (a + b) / 2
                else -> paeth(a, b, if (above >= 0 && i >= pixelBytes) raw[above + i - pixelBytes].toInt() and 0xFF else 0)
            }
            raw[row + i] = (raw[row + i] + predicted).toByte()
        }
    }

    private fun paeth(a: Int, b: Int, c: Int): Int {
        val pa = abs(b - c)
        val pb = abs(a - c)
        val pc = abs(a + b - 2 * c)
        return if (pa <= pb && pa <= pc) a else if (pb <= pc) b else c
    }

    private fun abs(x: Int): Int = if (x < 0) -x else x

    /** The pixels at [left] + n * [stepX], [top] + n * [stepY] of the image. */
    private class Pass(val left: Int, val top: Int, val stepX: Int, val stepY: Int) {
        fun width(imageWidth: Int): Int = count(imageWidth, left, stepX)
        fun height(imageHeight: Int): Int = count(imageHeight, top, stepY)

        private fun count(size: Int, first: Int, step: Int) = if (size <= first) 0 else (size - first - 1) / step + 1
    }

    private companion object {
        const val GREY = 0
        const val RGB = 2
        const val PALETTE = 3
        const val GREY_ALPHA = 4
        const val RGB_ALPHA = 6

        val WHOLE_IMAGE = listOf(Pass(0, 0, 1, 1))
        val ADAM7 = listOf(
            Pass(0, 0, 8, 8), Pass(4, 0, 8, 8), Pass(0, 4, 4, 8), Pass(2, 0, 4, 4),
            Pass(0, 2, 2, 4), Pass(1, 0, 2, 2), Pass(0, 1, 1, 2),
        )
    }
}

/** Unpacks a zlib stream (RFC 1950) with DEFLATE data (RFC 1951). */
private class Inflater(private val data: ByteArray) {

    private var pos = 0
    private var bits = 0 // read, but not used yet; the next bit is the lowest one
    private var bitCount = 0
    private var out = ByteArray(0)
    private var outPos = 0

    /** Returns exactly [size] bytes. More data than that is ignored. */
    fun inflate(size: Int): ByteArray {
        val header = if (data.size < 2) damaged(TRUNCATED) else (byte(0) shl 8) or byte(1)
        if (byte(0) and 0x0F != 8 || byte(0) ushr 4 > 7 || header % 31 != 0 || byte(1) and 0x20 != 0) {
            damaged("the image data is not a zlib stream")
        }
        pos = 2
        out = ByteArray(size)
        var last = false
        var complete = true
        while (!last && complete) {
            last = readBits(1) == 1
            complete = when (readBits(2)) {
                0 -> storedBlock()
                1 -> compressedBlock(FIXED_LITERALS, FIXED_DISTANCES)
                2 -> dynamicBlock()
                else -> damaged("unknown type of compressed block")
            }
        }
        if (outPos < size) damaged("the image data ends after $outPos of $size bytes")
        if (complete) {
            alignToByte()
            if (data.size - pos < 4) damaged(TRUNCATED)
            val adler = (byte(pos) shl 24) or (byte(pos + 1) shl 16) or (byte(pos + 2) shl 8) or byte(pos + 3)
            if (Png.adler32(out) != adler) damaged("the checksum of the image data is wrong")
        }
        return out
    }

    private fun byte(at: Int): Int = data[at].toInt() and 0xFF

    // The functions for a block return false when the block has more data than there is room for.

    private fun storedBlock(): Boolean {
        alignToByte()
        if (data.size - pos < 4) damaged(TRUNCATED)
        val length = byte(pos) or (byte(pos + 1) shl 8)
        if (length != (byte(pos + 2) or (byte(pos + 3) shl 8)) xor 0xFFFF) damaged("bad length of a stored block")
        pos += 4
        if (length > data.size - pos) damaged(TRUNCATED)
        val copied = minOf(length, out.size - outPos)
        data.copyInto(out, outPos, pos, pos + copied)
        outPos += copied
        pos += length
        return copied == length
    }

    private fun dynamicBlock(): Boolean {
        val literals = readBits(5) + 257
        val distances = readBits(5) + 1
        val lengthCodes = readBits(4) + 4
        if (literals > 286 || distances > 30) damaged("too many codes in a compressed block")
        val codeLengths = IntArray(19)
        for (i in 0 until lengthCodes) codeLengths[CODE_LENGTH_ORDER[i]] = readBits(3)
        val codeLengthCode = Huffman(codeLengths)

        val lengths = IntArray(literals + distances)
        var i = 0
        while (i < lengths.size) {
            val symbol = decode(codeLengthCode)
            if (symbol < 16) {
                lengths[i++] = symbol
                continue
            }
            if (symbol == 16 && i == 0) damaged("a repeated code length without one before it")
            val value = if (symbol == 16) lengths[i - 1] else 0
            val repeat = when (symbol) {
                16 -> 3 + readBits(2)
                17 -> 3 + readBits(3)
                else -> 11 + readBits(7)
            }
            if (repeat > lengths.size - i) damaged("too many code lengths")
            lengths.fill(value, i, i + repeat)
            i += repeat
        }
        if (lengths[256] == 0) damaged("a compressed block without an end")
        return compressedBlock(
            Huffman(lengths.copyOfRange(0, literals)),
            Huffman(lengths.copyOfRange(literals, lengths.size)),
        )
    }

    private fun compressedBlock(literals: Huffman, distances: Huffman): Boolean {
        while (true) {
            val symbol = decode(literals)
            if (symbol == 256) return true
            if (outPos == out.size) return false
            if (symbol < 256) {
                out[outPos++] = symbol.toByte()
                continue
            }
            if (symbol > 285) damaged("a bad length in the image data")
            val length = LENGTH_BASE[symbol - 257] + readBits(LENGTH_BITS[symbol - 257])
            val code = decode(distances)
            if (code > 29) damaged("a bad distance in the image data")
            val distance = DISTANCE_BASE[code] + readBits(DISTANCE_BITS[code])
            if (distance > outPos) damaged("a distance to before the start of the image data")
            val end = minOf(outPos + length, out.size)
            val fits = outPos + length <= out.size
            while (outPos < end) {
                out[outPos] = out[outPos - distance]
                outPos++
            }
            if (!fits) return false
        }
    }

    private fun decode(code: Huffman): Int {
        while (bitCount < code.maxLength && pos < data.size) {
            bits = bits or (byte(pos++) shl bitCount)
            bitCount += 8
        }
        val entry = code.table[bits and (code.table.size - 1)]
        val length = entry and 15
        if (length == 0) damaged("an unknown code in the image data")
        if (length > bitCount) damaged(TRUNCATED)
        bits = bits ushr length
        bitCount -= length
        return entry ushr 4
    }

    private fun readBits(count: Int): Int {
        while (bitCount < count) {
            if (pos == data.size) damaged(TRUNCATED)
            bits = bits or (byte(pos++) shl bitCount)
            bitCount += 8
        }
        val result = bits and ((1 shl count) - 1)
        bits = bits ushr count
        bitCount -= count
        return result
    }

    /** Drops the rest of the byte that was begun, and gives back whole bytes that were read ahead. */
    private fun alignToByte() {
        pos -= bitCount / 8
        bits = 0
        bitCount = 0
    }

    /** [table] has, for the next bits of the stream, the symbol * 16 + the length of its code. 0 is no code. */
    private class Huffman(lengths: IntArray) {
        val maxLength = maxOf(1, lengths.max())
        val table = IntArray(1 shl maxLength)

        init {
            val counts = IntArray(16)
            for (length in lengths) if (length > 0) counts[length]++
            var left = 1
            for (length in 1..15) {
                left = 2 * left - counts[length]
                if (left < 0) damaged("bad code lengths in the image data")
            }
            val next = IntArray(16)
            for (length in 2..15) next[length] = (next[length - 1] + counts[length - 1]) shl 1
            for ((symbol, length) in lengths.withIndex()) {
                if (length == 0) continue
                var reversed = 0
                val code = next[length]++
                for (i in 0 until length) reversed = (reversed shl 1) or ((code ushr i) and 1)
                for (i in reversed until table.size step (1 shl length)) table[i] = (symbol shl 4) or length
            }
        }
    }

    private companion object {
        const val TRUNCATED = "the image data is truncated"

        val CODE_LENGTH_ORDER = intArrayOf(16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15)
        val LENGTH_BASE = intArrayOf(
            3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258,
        )
        val LENGTH_BITS = intArrayOf(
            0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0,
        )
        val DISTANCE_BASE = intArrayOf(
            1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073,
            4097, 6145, 8193, 12289, 16385, 24577,
        )
        val DISTANCE_BITS = intArrayOf(
            0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13,
        )
        val FIXED_LITERALS = Huffman(IntArray(288) { if (it < 144) 8 else if (it < 256) 9 else if (it < 280) 7 else 8 })
        val FIXED_DISTANCES = Huffman(IntArray(30) { 5 })
    }
}
