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
// Ported to Kotlin for KiteQR from ZXing core/.../multi/GenericMultipleBarcodeReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.multi

import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Reader
import io.github.yuroyami.kiteqr.ReaderException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.withOwnStackTrace

/**
 * Attempts to locate multiple barcodes in an image by repeatedly decoding portion of the image.
 * After one barcode is found, the areas left, above, right and below the barcode's
 * [ResultPoint]s are scanned, recursively.
 *
 * A caller may want to also employ [ByQuadrantReader] when attempting to find multiple
 * 2D barcodes, like QR Codes, in an image, where the presence of multiple barcodes might prevent
 * detecting any one of them.
 *
 * That is, instead of passing a [Reader] a caller might pass
 * `ByQuadrantReader(reader)`.
 *
 */
class GenericMultipleBarcodeReader(private val delegate: Reader) : MultipleBarcodeReader {

    override fun decodeMultiple(image: BinaryBitmap): Array<Result> {
        return decodeMultiple(image, null)
    }

    override fun decodeMultiple(image: BinaryBitmap, hints: Map<DecodeHintType, *>?): Array<Result> = withOwnStackTrace {
        val results: MutableList<Result> = ArrayList()
        doDecodeMultiple(image, hints, results, 0, 0, 0)
        if (results.isEmpty()) {
            throw NotFoundException.getNotFoundInstance()
        }
        return results.toTypedArray()
    }

    private fun doDecodeMultiple(
        image: BinaryBitmap,
        hints: Map<DecodeHintType, *>?,
        results: MutableList<Result>,
        xOffset: Int,
        yOffset: Int,
        currentDepth: Int
    ) {
        if (currentDepth > MAX_DEPTH) {
            return
        }

        val result: Result
        try {
            result = delegate.decode(image, hints)
        } catch (ignored: ReaderException) {
            return
        }
        var alreadyFound = false
        for (existingResult in results) {
            if (existingResult.getText() == result.getText()) {
                alreadyFound = true
                break
            }
        }
        if (!alreadyFound) {
            results.add(translateResultPoints(result, xOffset, yOffset))
        }
        val resultPoints = result.getResultPoints()
        if (resultPoints == null || resultPoints.isEmpty()) {
            return
        }
        val width = image.getWidth()
        val height = image.getHeight()
        var minX = width.toFloat()
        var minY = height.toFloat()
        var maxX = 0.0f
        var maxY = 0.0f
        for (point in resultPoints) {
            if (point == null) {
                continue
            }
            val x = point.getX()
            val y = point.getY()
            if (x < minX) {
                minX = x
            }
            if (y < minY) {
                minY = y
            }
            if (x > maxX) {
                maxX = x
            }
            if (y > maxY) {
                maxY = y
            }
        }

        // Decode left of barcode
        if (minX > MIN_DIMENSION_TO_RECUR) {
            doDecodeMultiple(
                image.crop(0, 0, minX.toInt(), height),
                hints, results,
                xOffset, yOffset,
                currentDepth + 1
            )
        }
        // Decode above barcode
        if (minY > MIN_DIMENSION_TO_RECUR) {
            doDecodeMultiple(
                image.crop(0, 0, width, minY.toInt()),
                hints, results,
                xOffset, yOffset,
                currentDepth + 1
            )
        }
        // Decode right of barcode
        if (maxX < width - MIN_DIMENSION_TO_RECUR) {
            doDecodeMultiple(
                image.crop(maxX.toInt(), 0, width - maxX.toInt(), height),
                hints, results,
                xOffset + maxX.toInt(), yOffset,
                currentDepth + 1
            )
        }
        // Decode below barcode
        if (maxY < height - MIN_DIMENSION_TO_RECUR) {
            doDecodeMultiple(
                image.crop(0, maxY.toInt(), width, height - maxY.toInt()),
                hints, results,
                xOffset, yOffset + maxY.toInt(),
                currentDepth + 1
            )
        }
    }

    companion object {
        private const val MIN_DIMENSION_TO_RECUR = 100
        private const val MAX_DEPTH = 4

        @Suppress("UNCHECKED_CAST")
        private fun translateResultPoints(result: Result, xOffset: Int, yOffset: Int): Result {
            val oldResultPoints = result.getResultPoints() ?: return result
            val newResultPoints = arrayOfNulls<ResultPoint>(oldResultPoints.size)
            for (i in oldResultPoints.indices) {
                val oldPoint: ResultPoint? = oldResultPoints[i]
                if (oldPoint != null) {
                    newResultPoints[i] = ResultPoint(oldPoint.getX() + xOffset, oldPoint.getY() + yOffset)
                }
            }
            val newResult = Result(
                result.getText(),
                result.getRawBytes(),
                result.getNumBits(),
                newResultPoints as Array<ResultPoint>,
                result.getBarcodeFormat(),
                result.getTimestamp()
            )
            newResult.putAllMetadata(result.getResultMetadata())
            return newResult
        }
    }
}
