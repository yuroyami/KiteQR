/*
 * Copyright 2009 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../GrayscaleLuminanceSource.java (Apache-2.0).

package io.github.yuroyami.kiteqr

/**
 * This class is used to help decode images from files which arrive as a grayscale
 * pixel array.
 *
 */
open class GrayscaleLuminanceSource : LuminanceSource {

    private val luminances: ByteArray
    private val dataWidth: Int
    private val dataHeight: Int
    private val left: Int
    private val top: Int

    constructor(width: Int, height: Int, pixels: ByteArray) : super(width, height) {
        require(width >= 0 && height >= 0) { "Negative dimensions are not allowed: ${width}x$height" }
        require(pixels.size >= width.toLong() * height) { "Pixel array length is less than width * height" }
        luminances = pixels
        dataWidth = width
        dataHeight = height
        left = 0
        top = 0
    }

    private constructor(
        pixels: ByteArray,
        dataWidth: Int,
        dataHeight: Int,
        left: Int,
        top: Int,
        width: Int,
        height: Int
    ) : super(width, height) {
        if (left < 0 || top < 0 || width < 0 || height < 0 ||
            width > dataWidth - left || height > dataHeight - top
        ) {
            throw IllegalArgumentException("Crop rectangle does not fit within image data.")
        }
        this.luminances = pixels
        this.dataWidth = dataWidth
        this.dataHeight = dataHeight
        this.left = left
        this.top = top
    }

    override fun getRow(y: Int, row: ByteArray?): ByteArray {
        if (y < 0 || y >= getHeight()) {
            throw IllegalArgumentException("Requested row is outside the image: $y")
        }
        val width = getWidth()
        var result = row
        if (result == null || result.size < width) {
            result = ByteArray(width)
        }
        val offset = (y + top) * dataWidth + left
        luminances.copyInto(result, 0, offset, offset + width)
        return result
    }

    override fun getMatrix(): ByteArray {
        val width = getWidth()
        val height = getHeight()

        // If the caller asks for the entire underlying image, save the copy and give them the
        // original data. The docs specifically warn that result.length must be ignored.
        if (width == dataWidth && height == dataHeight) {
            return luminances
        }

        val area = width * height
        val matrix = ByteArray(area)
        var inputOffset = top * dataWidth + left

        // If the width matches the full width of the underlying data, perform a single copy.
        if (width == dataWidth) {
            luminances.copyInto(matrix, 0, inputOffset, inputOffset + area)
            return matrix
        }

        // Otherwise copy one cropped row at a time.
        for (y in 0 until height) {
            val outputOffset = y * width
            luminances.copyInto(matrix, outputOffset, inputOffset, inputOffset + width)
            inputOffset += dataWidth
        }
        return matrix
    }

    override fun isCropSupported(): Boolean = true

    override fun crop(left: Int, top: Int, width: Int, height: Int): LuminanceSource {
        return GrayscaleLuminanceSource(
            luminances,
            dataWidth,
            dataHeight,
            this.left + left,
            this.top + top,
            width,
            height
        )
    }

    override fun isRotateSupported(): Boolean = true

    override fun rotateCounterClockwise(): LuminanceSource {
        val rotated = ByteArray(dataWidth * dataHeight)
        for (y in 0 until dataHeight) {
            for (x in 0 until dataWidth) {
                val i = (y * dataWidth) + x
                val x2 = y
                val y2 = dataWidth - 1 - x
                val j = (y2 * dataHeight) + x2
                rotated[j] = luminances[i]
            }
        }
        val newWidth = getHeight()
        val newHeight = getWidth()
        val newLeft = top
        val newTop = dataWidth - (left + getWidth())
        return GrayscaleLuminanceSource(rotated, dataHeight, dataWidth, newLeft, newTop, newWidth, newHeight)
    }
}
