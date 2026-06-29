/*
 * Copyright 2008 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../DataMatrixWriter.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.EncodeHintType
import io.github.yuroyami.kiteqr.Writer
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.datamatrix.encoder.DefaultPlacement
import io.github.yuroyami.kiteqr.Dimension
import io.github.yuroyami.kiteqr.datamatrix.encoder.ErrorCorrection
import io.github.yuroyami.kiteqr.datamatrix.encoder.HighLevelEncoder
import io.github.yuroyami.kiteqr.datamatrix.encoder.MinimalEncoder
import io.github.yuroyami.kiteqr.datamatrix.encoder.SymbolInfo
import io.github.yuroyami.kiteqr.datamatrix.encoder.SymbolShapeHint
import io.github.yuroyami.kiteqr.qrcode.encoder.ByteMatrix
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import kotlin.math.max
import kotlin.math.min

/**
 * This object renders a Data Matrix code as a BitMatrix 2D array of greyscale values.
 *
 * @author dswitkin@google.com (Daniel Switkin)
 * @author Guillaume Le Biller Added to zxing lib.
 */
class DataMatrixWriter : Writer {

    override fun encode(contents: String, format: BarcodeFormat, width: Int, height: Int): BitMatrix {
        return encode(contents, format, width, height, null)
    }

    override fun encode(
        contents: String,
        format: BarcodeFormat,
        width: Int,
        height: Int,
        hints: Map<EncodeHintType, Any?>?
    ): BitMatrix {

        if (contents.isEmpty()) {
            throw IllegalArgumentException("Found empty contents")
        }

        if (format != BarcodeFormat.DATA_MATRIX) {
            throw IllegalArgumentException("Can only encode DATA_MATRIX, but got $format")
        }

        if (width < 0 || height < 0) {
            throw IllegalArgumentException("Requested dimensions can't be negative: " + width + 'x' + height)
        }

        // Try to get force shape & min / max size
        var shape = SymbolShapeHint.FORCE_NONE
        var minSize: Dimension? = null
        var maxSize: Dimension? = null
        if (hints != null) {
            val requestedShape = hints[EncodeHintType.DATA_MATRIX_SHAPE] as SymbolShapeHint?
            if (requestedShape != null) {
                shape = requestedShape
            }
            val requestedMinSize = hints[EncodeHintType.MIN_SIZE] as Dimension?
            if (requestedMinSize != null) {
                minSize = requestedMinSize
            }
            val requestedMaxSize = hints[EncodeHintType.MAX_SIZE] as Dimension?
            if (requestedMaxSize != null) {
                maxSize = requestedMaxSize
            }
        }


        //1. step: Data encodation
        val encoded: String

        val hasCompactionHint = hints != null && hints.containsKey(EncodeHintType.DATA_MATRIX_COMPACT) &&
            hints[EncodeHintType.DATA_MATRIX_COMPACT].toString().toBoolean()
        if (hasCompactionHint) {

            val hasGS1FormatHint = hints!!.containsKey(EncodeHintType.GS1_FORMAT) &&
                hints[EncodeHintType.GS1_FORMAT].toString().toBoolean()

            var charset: KiteCharset? = null
            val hasEncodingHint = hints.containsKey(EncodeHintType.CHARACTER_SET)
            if (hasEncodingHint) {
                charset = KiteCharsets.forName(hints[EncodeHintType.CHARACTER_SET].toString())
            }
            encoded = MinimalEncoder.encodeHighLevel(contents, charset, if (hasGS1FormatHint) 0x1D else -1, shape)
        } else {
            val hasForceC40Hint = hints != null && hints.containsKey(EncodeHintType.FORCE_C40) &&
                hints[EncodeHintType.FORCE_C40].toString().toBoolean()
            encoded = HighLevelEncoder.encodeHighLevel(contents, shape, minSize, maxSize, hasForceC40Hint)
        }

        val symbolInfo = SymbolInfo.lookup(encoded.length, shape, minSize, maxSize, true)

        //2. step: ECC generation
        val codewords = ErrorCorrection.encodeECC200(encoded, symbolInfo!!)

        //3. step: Module placement in Matrix
        val placement =
            DefaultPlacement(codewords, symbolInfo.getSymbolDataWidth(), symbolInfo.getSymbolDataHeight())
        placement.place()

        //4. step: low-level encoding
        return encodeLowLevel(placement, symbolInfo, width, height)
    }

    companion object {

        /**
         * Encode the given symbol info to a bit matrix.
         *
         * @param placement  The DataMatrix placement.
         * @param symbolInfo The symbol info to encode.
         * @return The bit matrix generated.
         */
        private fun encodeLowLevel(
            placement: DefaultPlacement,
            symbolInfo: SymbolInfo,
            width: Int,
            height: Int
        ): BitMatrix {
            val symbolWidth = symbolInfo.getSymbolDataWidth()
            val symbolHeight = symbolInfo.getSymbolDataHeight()

            val matrix = ByteMatrix(symbolInfo.getSymbolWidth(), symbolInfo.getSymbolHeight())

            var matrixY = 0

            for (y in 0 until symbolHeight) {
                // Fill the top edge with alternate 0 / 1
                var matrixX: Int
                if ((y % symbolInfo.matrixHeight) == 0) {
                    matrixX = 0
                    for (x in 0 until symbolInfo.getSymbolWidth()) {
                        matrix.set(matrixX, matrixY, (x % 2) == 0)
                        matrixX++
                    }
                    matrixY++
                }
                matrixX = 0
                for (x in 0 until symbolWidth) {
                    // Fill the right edge with full 1
                    if ((x % symbolInfo.matrixWidth) == 0) {
                        matrix.set(matrixX, matrixY, true)
                        matrixX++
                    }
                    matrix.set(matrixX, matrixY, placement.getBit(x, y))
                    matrixX++
                    // Fill the right edge with alternate 0 / 1
                    if ((x % symbolInfo.matrixWidth) == symbolInfo.matrixWidth - 1) {
                        matrix.set(matrixX, matrixY, (y % 2) == 0)
                        matrixX++
                    }
                }
                matrixY++
                // Fill the bottom edge with full 1
                if ((y % symbolInfo.matrixHeight) == symbolInfo.matrixHeight - 1) {
                    matrixX = 0
                    for (x in 0 until symbolInfo.getSymbolWidth()) {
                        matrix.set(matrixX, matrixY, true)
                        matrixX++
                    }
                    matrixY++
                }
            }

            return convertByteMatrixToBitMatrix(matrix, width, height)
        }

        /**
         * Convert the ByteMatrix to BitMatrix.
         *
         * @param reqHeight The requested height of the image (in pixels) with the Datamatrix code
         * @param reqWidth The requested width of the image (in pixels) with the Datamatrix code
         * @param matrix The input matrix.
         * @return The output matrix.
         */
        private fun convertByteMatrixToBitMatrix(matrix: ByteMatrix, reqWidth: Int, reqHeight: Int): BitMatrix {
            val matrixWidth = matrix.getWidth()
            val matrixHeight = matrix.getHeight()
            val outputWidth = max(reqWidth, matrixWidth)
            val outputHeight = max(reqHeight, matrixHeight)

            val multiple = min(outputWidth / matrixWidth, outputHeight / matrixHeight)

            var leftPadding = (outputWidth - (matrixWidth * multiple)) / 2
            var topPadding = (outputHeight - (matrixHeight * multiple)) / 2

            val output: BitMatrix

            // remove padding if requested width and height are too small
            if (reqHeight < matrixHeight || reqWidth < matrixWidth) {
                leftPadding = 0
                topPadding = 0
                output = BitMatrix(matrixWidth, matrixHeight)
            } else {
                output = BitMatrix(reqWidth, reqHeight)
            }

            output.clear()
            var inputY = 0
            var outputY = topPadding
            while (inputY < matrixHeight) {
                // Write the contents of this row of the bytematrix
                var inputX = 0
                var outputX = leftPadding
                while (inputX < matrixWidth) {
                    if (matrix.get(inputX, inputY).toInt() == 1) {
                        output.setRegion(outputX, outputY, multiple, multiple)
                    }
                    inputX++
                    outputX += multiple
                }
                inputY++
                outputY += multiple
            }

            return output
        }
    }
}
