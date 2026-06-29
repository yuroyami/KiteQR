/*
 * Copyright 2013 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../InvertedLuminanceSource.java (Apache-2.0).

package io.github.yuroyami.kiteqr

/**
 * A wrapper implementation of [LuminanceSource] which inverts the luminances it returns -- black becomes
 * white and vice versa, and each value becomes (255-value).
 *
 * @author Sean Owen
 */
class InvertedLuminanceSource(
    private val delegate: LuminanceSource
) : LuminanceSource(delegate.getWidth(), delegate.getHeight()) {

    override fun getRow(y: Int, row: ByteArray?): ByteArray {
        val result = delegate.getRow(y, row)
        val width = getWidth()
        for (i in 0 until width) {
            result[i] = (255 - (result[i].toInt() and 0xFF)).toByte()
        }
        return result
    }

    override fun getMatrix(): ByteArray {
        val matrix = delegate.getMatrix()
        val length = getWidth() * getHeight()
        val invertedMatrix = ByteArray(length)
        for (i in 0 until length) {
            invertedMatrix[i] = (255 - (matrix[i].toInt() and 0xFF)).toByte()
        }
        return invertedMatrix
    }

    override fun isCropSupported(): Boolean = delegate.isCropSupported()

    override fun crop(left: Int, top: Int, width: Int, height: Int): LuminanceSource {
        return InvertedLuminanceSource(delegate.crop(left, top, width, height))
    }

    override fun isRotateSupported(): Boolean = delegate.isRotateSupported()

    /**
     * @return original delegate [LuminanceSource] since invert undoes itself
     */
    override fun invert(): LuminanceSource = delegate

    override fun rotateCounterClockwise(): LuminanceSource {
        return InvertedLuminanceSource(delegate.rotateCounterClockwise())
    }

    override fun rotateCounterClockwise45(): LuminanceSource {
        return InvertedLuminanceSource(delegate.rotateCounterClockwise45())
    }
}
