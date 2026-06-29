/*
 * Copyright 2010 ZXing authors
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
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Ported to Kotlin for KiteQR from ZXing core/.../ITFWriter.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat

/**
 * <p>This object renders a ITF code as a [io.github.yuroyami.kiteqr.common.BitMatrix].</p>
 *
 * @author erik.barbara@gmail.com (Erik Barbara)
 */
class ITFWriter : OneDimensionalCodeWriter() {

    override fun getSupportedWriteFormats(): Collection<BarcodeFormat>? {
        return setOf(BarcodeFormat.ITF)
    }

    override fun encode(contents: String): BooleanArray {
        val length = contents.length
        if (length % 2 != 0) {
            throw IllegalArgumentException("The length of the input should be even")
        }
        if (length > 80) {
            throw IllegalArgumentException(
                "Requested contents should be less than 80 digits long, but got " + length
            )
        }

        checkNumeric(contents)

        val result = BooleanArray(9 + 9 * length)
        var pos = appendPattern(result, 0, START_PATTERN, true)
        var i = 0
        while (i < length) {
            val one = contents[i].digitToInt(10)
            val two = contents[i + 1].digitToInt(10)
            val encoding = IntArray(10)
            for (j in 0 until 5) {
                encoding[2 * j] = PATTERNS[one][j]
                encoding[2 * j + 1] = PATTERNS[two][j]
            }
            pos += appendPattern(result, pos, encoding, true)
            i += 2
        }
        appendPattern(result, pos, END_PATTERN, true)

        return result
    }

    companion object {

        private val START_PATTERN = intArrayOf(1, 1, 1, 1)
        private val END_PATTERN = intArrayOf(3, 1, 1)

        private const val W = 3 // Pixel width of a 3x wide line
        private const val N = 1 // Pixed width of a narrow line

        // See ITFReader.PATTERNS

        private val PATTERNS = arrayOf(
            intArrayOf(N, N, W, W, N), // 0
            intArrayOf(W, N, N, N, W), // 1
            intArrayOf(N, W, N, N, W), // 2
            intArrayOf(W, W, N, N, N), // 3
            intArrayOf(N, N, W, N, W), // 4
            intArrayOf(W, N, W, N, N), // 5
            intArrayOf(N, W, W, N, N), // 6
            intArrayOf(N, N, N, W, W), // 7
            intArrayOf(W, N, N, W, N), // 8
            intArrayOf(N, W, N, W, N)  // 9
        )
    }
}
