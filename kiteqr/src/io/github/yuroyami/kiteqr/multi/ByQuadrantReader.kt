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
// Ported to Kotlin for KiteQR from ZXing core/.../multi/ByQuadrantReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.multi

import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Reader
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.withOwnStackTrace

/**
 * This class attempts to decode a barcode from an image, not by scanning the whole image,
 * but by scanning subsets of the image. This is important when there may be multiple barcodes in
 * an image, and detecting a barcode may find parts of multiple barcode and fail to decode
 * (e.g. QR Codes). Instead this scans the four quadrants of the image -- and also the center
 * 'quadrant' to cover the case where a barcode is found in the center.
 *
 * @see GenericMultipleBarcodeReader
 */
class ByQuadrantReader(private val delegate: Reader) : Reader {

    override fun decode(image: BinaryBitmap): Result {
        return decode(image, null)
    }

    override fun decode(image: BinaryBitmap, hints: Map<DecodeHintType, *>?): Result = withOwnStackTrace {

        val width = image.getWidth()
        val height = image.getHeight()
        val halfWidth = width / 2
        val halfHeight = height / 2

        try {
            // No need to call makeAbsolute as results will be relative to original top left here
            return delegate.decode(image.crop(0, 0, halfWidth, halfHeight), hints)
        } catch (re: NotFoundException) {
            // continue
        }

        try {
            val result = delegate.decode(image.crop(halfWidth, 0, halfWidth, halfHeight), hints)
            makeAbsolute(result.getResultPoints(), halfWidth, 0)
            return result
        } catch (re: NotFoundException) {
            // continue
        }

        try {
            val result = delegate.decode(image.crop(0, halfHeight, halfWidth, halfHeight), hints)
            makeAbsolute(result.getResultPoints(), 0, halfHeight)
            return result
        } catch (re: NotFoundException) {
            // continue
        }

        try {
            val result = delegate.decode(image.crop(halfWidth, halfHeight, halfWidth, halfHeight), hints)
            makeAbsolute(result.getResultPoints(), halfWidth, halfHeight)
            return result
        } catch (re: NotFoundException) {
            // continue
        }

        val quarterWidth = halfWidth / 2
        val quarterHeight = halfHeight / 2
        val center = image.crop(quarterWidth, quarterHeight, halfWidth, halfHeight)
        val result = delegate.decode(center, hints)
        makeAbsolute(result.getResultPoints(), quarterWidth, quarterHeight)
        return result
    }

    override fun reset() {
        delegate.reset()
    }

    companion object {
        private fun makeAbsolute(points: Array<ResultPoint>?, leftOffset: Int, topOffset: Int) {
            if (points != null) {
                for (i in points.indices) {
                    val relative: ResultPoint? = points[i]
                    if (relative != null) {
                        points[i] = ResultPoint(relative.getX() + leftOffset, relative.getY() + topOffset)
                    }
                }
            }
        }
    }
}
