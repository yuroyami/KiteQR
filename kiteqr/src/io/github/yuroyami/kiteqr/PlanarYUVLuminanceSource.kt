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
// Ported to Kotlin for KiteQR from ZXing core/.../PlanarYUVLuminanceSource.java (Apache-2.0).

package io.github.yuroyami.kiteqr

/**
 * This object extends LuminanceSource around an array of YUV data returned from the camera driver,
 * with the option to crop to a rectangle within the full data. This can be used to exclude
 * superfluous pixels around the perimeter and speed up decoding.
 *
 * It works for any pixel format where the Y channel is planar and appears first, including
 * YCbCr_420_SP and YCbCr_422_SP.
 *
 */
class PlanarYUVLuminanceSource(
    private val yuvData: ByteArray,
    private val dataWidth: Int,
    private val dataHeight: Int,
    private val left: Int,
    private val top: Int,
    width: Int,
    height: Int,
    reverseHorizontal: Boolean
) : LuminanceSource(width, height) {

    init {
        if (left < 0 || top < 0 || width < 0 || height < 0 ||
            width > dataWidth - left || height > dataHeight - top
        ) {
            throw IllegalArgumentException("Crop rectangle does not fit within image data.")
        }
        if (reverseHorizontal) {
            reverseHorizontal(width, height)
        }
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
        yuvData.copyInto(result, 0, offset, offset + width)
        return result
    }

    override fun getMatrix(): ByteArray {
        val width = getWidth()
        val height = getHeight()

        // If the caller asks for the entire underlying image, save the copy and give them the
        // original data. The docs specifically warn that result.length must be ignored.
        if (width == dataWidth && height == dataHeight) {
            return yuvData
        }

        val area = width * height
        val matrix = ByteArray(area)
        var inputOffset = top * dataWidth + left

        // If the width matches the full width of the underlying data, perform a single copy.
        if (width == dataWidth) {
            yuvData.copyInto(matrix, 0, inputOffset, inputOffset + area)
            return matrix
        }

        // Otherwise copy one cropped row at a time.
        for (y in 0 until height) {
            val outputOffset = y * width
            yuvData.copyInto(matrix, outputOffset, inputOffset, inputOffset + width)
            inputOffset += dataWidth
        }
        return matrix
    }

    override fun isCropSupported(): Boolean = true

    override fun crop(left: Int, top: Int, width: Int, height: Int): LuminanceSource {
        return PlanarYUVLuminanceSource(
            yuvData,
            dataWidth,
            dataHeight,
            this.left + left,
            this.top + top,
            width,
            height,
            false
        )
    }

    fun renderThumbnail(): IntArray {
        val width = getWidth() / THUMBNAIL_SCALE_FACTOR
        val height = getHeight() / THUMBNAIL_SCALE_FACTOR
        val pixels = IntArray(width * height)
        val yuv = yuvData
        var inputOffset = top * dataWidth + left

        for (y in 0 until height) {
            val outputOffset = y * width
            for (x in 0 until width) {
                val grey = yuv[inputOffset + x * THUMBNAIL_SCALE_FACTOR].toInt() and 0xff
                pixels[outputOffset + x] = (0xFF000000.toInt()) or (grey * 0x00010101)
            }
            inputOffset += dataWidth * THUMBNAIL_SCALE_FACTOR
        }
        return pixels
    }

    /**
     * @return width of image from [renderThumbnail]
     */
    fun getThumbnailWidth(): Int = getWidth() / THUMBNAIL_SCALE_FACTOR

    /**
     * @return height of image from [renderThumbnail]
     */
    fun getThumbnailHeight(): Int = getHeight() / THUMBNAIL_SCALE_FACTOR

    private fun reverseHorizontal(width: Int, height: Int) {
        val yuvData = this.yuvData
        var y = 0
        var rowStart = top * dataWidth + left
        while (y < height) {
            val middle = rowStart + width / 2
            var x1 = rowStart
            var x2 = rowStart + width - 1
            while (x1 < middle) {
                val temp = yuvData[x1]
                yuvData[x1] = yuvData[x2]
                yuvData[x2] = temp
                x1++
                x2--
            }
            y++
            rowStart += dataWidth
        }
    }

    companion object {
        private const val THUMBNAIL_SCALE_FACTOR = 2
    }
}
