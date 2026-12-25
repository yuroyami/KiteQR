/*
 * Copyright 2007 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../DataMatrixReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Reader
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.common.DetectorResult
import io.github.yuroyami.kiteqr.datamatrix.decoder.Decoder
import io.github.yuroyami.kiteqr.datamatrix.detector.Detector
import io.github.yuroyami.kiteqr.withOwnStackTrace

/**
 * This implementation can detect and decode Data Matrix codes in an image.
 *
 */
class DataMatrixReader : Reader {

    private val decoder = Decoder()

    /**
     * Locates and decodes a Data Matrix code in an image.
     *
     * @return a String representing the content encoded by the Data Matrix code
     * @throws NotFoundException if a Data Matrix code cannot be found
     * @throws FormatException if a Data Matrix code cannot be decoded
     * @throws ChecksumException if error correction fails
     */
    override fun decode(image: BinaryBitmap): Result {
        return decode(image, null)
    }

    override fun decode(image: BinaryBitmap, hints: Map<DecodeHintType, Any?>?): Result = withOwnStackTrace {
        val decoderResult: DecoderResult
        val points: Array<ResultPoint>
        if (hints != null && hints.containsKey(DecodeHintType.PURE_BARCODE)) {
            val bits = extractPureBits(image.getBlackMatrix())
            decoderResult = decoder.decode(bits)
            points = NO_POINTS
        } else {
            val detectorResult = Detector(image.getBlackMatrix()).detect()
            decoderResult = decoder.decode(detectorResult.getBits())
            points = detectorResult.getPoints()
        }
        val result = Result(
            decoderResult.getText(), decoderResult.getRawBytes(), points,
            BarcodeFormat.DATA_MATRIX
        )
        val byteSegments = decoderResult.getByteSegments()
        if (byteSegments != null) {
            result.putMetadata(ResultMetadataType.BYTE_SEGMENTS, byteSegments)
        }
        val ecLevel = decoderResult.getECLevel()
        if (ecLevel != null) {
            result.putMetadata(ResultMetadataType.ERROR_CORRECTION_LEVEL, ecLevel)
        }
        decoderResult.getReaderInit()?.let { result.putMetadata(ResultMetadataType.READER_INIT, it) }
        decoderResult.getErrorsCorrected()?.let { result.putMetadata(ResultMetadataType.ERRORS_CORRECTED, it) }
        result.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]d" + decoderResult.getSymbologyModifier())
        return result
    }

    override fun reset() {
        // do nothing
    }

    companion object {
        private val NO_POINTS = arrayOf<ResultPoint>()

        /**
         * This method detects a code in a "pure" image -- that is, pure monochrome image
         * which contains only an unrotated, unskewed, image of a code, with some white border
         * around it. This is a specialized method that works exceptionally fast in this special
         * case.
         */
        private fun extractPureBits(image: BitMatrix): BitMatrix {

            val leftTopBlack = image.getTopLeftOnBit()
            val rightBottomBlack = image.getBottomRightOnBit()
            if (leftTopBlack == null || rightBottomBlack == null) {
                throw NotFoundException.getNotFoundInstance()
            }

            val moduleSize = moduleSize(leftTopBlack, image)

            var top = leftTopBlack[1]
            val bottom = rightBottomBlack[1]
            var left = leftTopBlack[0]
            val right = rightBottomBlack[0]

            val matrixWidth = (right - left + 1) / moduleSize
            val matrixHeight = (bottom - top + 1) / moduleSize
            if (matrixWidth <= 0 || matrixHeight <= 0) {
                throw NotFoundException.getNotFoundInstance()
            }

            // Push in the "border" by half the module width so that we start
            // sampling in the middle of the module. Just in case the image is a
            // little off, this will help recover.
            val nudge = moduleSize / 2
            top += nudge
            left += nudge

            // Now just read off the bits
            val bits = BitMatrix(matrixWidth, matrixHeight)
            for (y in 0 until matrixHeight) {
                val iOffset = top + y * moduleSize
                for (x in 0 until matrixWidth) {
                    if (image.get(left + x * moduleSize, iOffset)) {
                        bits.set(x, y)
                    }
                }
            }
            return bits
        }

        private fun moduleSize(leftTopBlack: IntArray, image: BitMatrix): Int {
            val width = image.getWidth()
            var x = leftTopBlack[0]
            val y = leftTopBlack[1]
            while (x < width && image.get(x, y)) {
                x++
            }
            if (x == width) {
                throw NotFoundException.getNotFoundInstance()
            }

            val moduleSize = x - leftTopBlack[0]
            if (moduleSize == 0) {
                throw NotFoundException.getNotFoundInstance()
            }
            return moduleSize
        }
    }
}
