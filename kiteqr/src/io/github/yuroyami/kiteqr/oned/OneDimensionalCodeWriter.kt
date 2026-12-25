/*
 * Copyright 2011 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../OneDimensionalCodeWriter.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.EncodeHintType
import io.github.yuroyami.kiteqr.Writer
import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.math.max

/**
 * Encapsulates functionality and implementation that is common to one-dimensional barcodes.
 *
 */
abstract class OneDimensionalCodeWriter : Writer {

    /**
     * Encode the contents to boolean array expression of one-dimensional barcode.
     * Start code and end code should be included in result, and side margins should not be included.
     *
     * @param contents barcode contents to encode
     * @return a `boolean[]` of horizontal pixels (false = white, true = black)
     */
    abstract fun encode(contents: String): BooleanArray

    /**
     * Can be overwritten if the encode requires to read the hints map. Otherwise it defaults to `encode`.
     * @param contents barcode contents to encode
     * @param hints encoding hints
     * @return a `boolean[]` of horizontal pixels (false = white, true = black)
     */
    open fun encode(contents: String, hints: Map<EncodeHintType, *>?): BooleanArray {
        return encode(contents)
    }

    final override fun encode(contents: String, format: BarcodeFormat, width: Int, height: Int): BitMatrix {
        return encode(contents, format, width, height, null)
    }

    /**
     * Encode the contents following specified format.
     * `width` and `height` are required size. This method may return bigger size
     * `BitMatrix` when specified size is too small. The user can set both `width` and
     * `height` to zero to get minimum size barcode. If negative value is set to `width`
     * or `height`, `IllegalArgumentException` is thrown.
     */
    override fun encode(
        contents: String,
        format: BarcodeFormat,
        width: Int,
        height: Int,
        hints: Map<EncodeHintType, *>?
    ): BitMatrix {
        if (contents.isEmpty()) {
            throw IllegalArgumentException("Found empty contents")
        }

        if (width < 0 || height < 0) {
            throw IllegalArgumentException(
                "Negative size is not allowed. Input: " + width + 'x' + height
            )
        }
        val supportedFormats = getSupportedWriteFormats()
        if (supportedFormats != null && !supportedFormats.contains(format)) {
            throw IllegalArgumentException(
                "Can only encode " + supportedFormats + ", but got " + format
            )
        }

        var sidesMargin = getDefaultMargin()
        if (hints != null && hints.containsKey(EncodeHintType.MARGIN)) {
            sidesMargin = hints[EncodeHintType.MARGIN].toString().toInt()
            require(sidesMargin >= 0) { "Negative margin is not allowed: $sidesMargin" }
        }

        val code = encode(contents, hints)
        return renderResult(code, width, height, sidesMargin)
    }

    protected open fun getSupportedWriteFormats(): Collection<BarcodeFormat>? {
        return null
    }

    open fun getDefaultMargin(): Int {
        // CodaBar spec requires a side margin to be more than ten times wider than narrow space.
        // This seems like a decent idea for a default for all formats.
        return 10
    }

    companion object {

        private val NUMERIC = Regex("[0-9]+")

        /**
         * @return a byte array of horizontal pixels (0 = white, 1 = black)
         */
        private fun renderResult(code: BooleanArray, width: Int, height: Int, sidesMargin: Int): BitMatrix {
            val inputWidth = code.size
            require(sidesMargin in 0..Int.MAX_VALUE - inputWidth) { "Invalid margin: $sidesMargin" }
            // Add quiet zone on both sides.
            val fullWidth = inputWidth + sidesMargin
            val outputWidth = max(width, fullWidth)
            val outputHeight = max(1, height)

            val multiple = outputWidth / fullWidth
            val leftPadding = (outputWidth - (inputWidth * multiple)) / 2

            val output = BitMatrix(outputWidth, outputHeight)
            var inputX = 0
            var outputX = leftPadding
            while (inputX < inputWidth) {
                if (code[inputX]) {
                    output.setRegion(outputX, 0, multiple, outputHeight)
                }
                inputX++
                outputX += multiple
            }
            return output
        }

        /**
         * @param contents string to check for numeric characters
         * @throws IllegalArgumentException if input contains characters other than digits 0-9.
         */
        fun checkNumeric(contents: String) {
            if (!NUMERIC.matches(contents)) {
                throw IllegalArgumentException("Input should only contain digits 0-9")
            }
        }

        /**
         * @param target encode black/white pattern into this array
         * @param pos position to start encoding at in `target`
         * @param pattern lengths of black/white runs to encode
         * @param startColor starting color - false for white, true for black
         * @return the number of elements added to target.
         */
        fun appendPattern(target: BooleanArray, pos: Int, pattern: IntArray, startColor: Boolean): Int {
            var pos = pos
            var color = startColor
            var numAdded = 0
            for (len in pattern) {
                for (j in 0 until len) {
                    target[pos++] = color
                }
                numAdded += len
                color = !color // flip color after each segment
            }
            return numAdded
        }
    }
}
