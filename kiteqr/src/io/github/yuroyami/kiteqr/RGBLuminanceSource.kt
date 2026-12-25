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
// Ported to Kotlin for KiteQR from ZXing core/.../RGBLuminanceSource.java (Apache-2.0).

package io.github.yuroyami.kiteqr

/**
 * This class is used to help decode images from files which arrive as RGB data from
 * an ARGB pixel array.
 *
 */
class RGBLuminanceSource(width: Int, height: Int, pixels: IntArray?) :
    GrayscaleLuminanceSource(width, height, toGrayscale(width, height, pixels)) {

    companion object {
        private fun toGrayscale(width: Int, height: Int, pixels: IntArray?): ByteArray {
            require(width >= 0 && height >= 0) { "Negative dimensions are not allowed: ${width}x$height" }
            if (pixels == null || pixels.size < width.toLong() * height) {
                throw IllegalArgumentException("Pixel array length is less than width * height")
            }
            val size = width * height
            val luminances = ByteArray(size)
            for (offset in 0 until size) {
                val pixel = pixels[offset]
                val r = (pixel shr 16) and 0xff // red
                val g2 = (pixel shr 7) and 0x1fe // 2 * green
                val b = pixel and 0xff // blue
                // Calculate green-favouring average cheaply
                luminances[offset] = ((r + g2 + b) / 4).toByte()
            }
            return luminances
        }
    }
}
