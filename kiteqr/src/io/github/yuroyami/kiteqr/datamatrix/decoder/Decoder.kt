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
// Ported to Kotlin for KiteQR from ZXing core/.../Decoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.decoder

import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.common.reedsolomon.GenericGF
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonDecoder
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonException
import io.github.yuroyami.kiteqr.ChecksumException

/**
 * The main class which implements Data Matrix Code decoding -- as opposed to locating and extracting
 * the Data Matrix Code from an image.
 *
 */
class Decoder {

    private val rsDecoder: ReedSolomonDecoder = ReedSolomonDecoder(GenericGF.DATA_MATRIX_FIELD_256)

    /**
     * Convenience method that can decode a Data Matrix Code represented as a 2D array of booleans.
     * "true" is taken to mean a black module.
     *
     * @param image booleans representing white/black Data Matrix Code modules
     * @return text and bytes encoded within the Data Matrix Code
     * @throws FormatException if the Data Matrix Code cannot be decoded
     * @throws ChecksumException if error correction fails
     */
    fun decode(image: Array<BooleanArray>): DecoderResult {
        return decode(BitMatrix.parse(image))
    }

    /**
     * Decodes a Data Matrix Code represented as a [BitMatrix]. A 1 or "true" is taken
     * to mean a black module.
     *
     * @param bits booleans representing white/black Data Matrix Code modules
     * @return text and bytes encoded within the Data Matrix Code
     * @throws FormatException if the Data Matrix Code cannot be decoded
     * @throws ChecksumException if error correction fails
     */
    fun decode(bits: BitMatrix): DecoderResult {

        // Construct a parser and read version, error-correction level
        val parser = BitMatrixParser(bits)
        val version = parser.getVersion()

        // Read codewords
        val codewords = parser.readCodewords()
        return try {
            // ISO/IEC 16022:2024 layout: error correction codewords start at block 1
            decodeCodewords(codewords, version, false)
        } catch (e: ChecksumException) {
            if (version.getVersionNumber() != 24) {
                throw e
            }
            // 144x144 symbols from some encoders use the legacy rotated layout, where
            // error correction codewords start at block 9; retry with that layout
            decodeCodewords(codewords, version, true)
        }
    }

    private fun decodeCodewords(codewords: ByteArray, version: Version, rotateECBlocks: Boolean): DecoderResult {
        // Separate into data blocks
        val dataBlocks = DataBlock.getDataBlocks(codewords, version, rotateECBlocks)

        // Count total number of data bytes
        var totalBytes = 0
        for (db in dataBlocks) {
            totalBytes += db.getNumDataCodewords()
        }
        val resultBytes = ByteArray(totalBytes)

        var errorsCorrected = 0
        val dataBlocksCount = dataBlocks.size
        // Error-correct and copy data blocks together into a stream of bytes
        for (j in 0 until dataBlocksCount) {
            val dataBlock = dataBlocks[j]
            val codewordBytes = dataBlock.getCodewords()
            val numDataCodewords = dataBlock.getNumDataCodewords()
            errorsCorrected += correctErrors(codewordBytes, numDataCodewords)
            for (i in 0 until numDataCodewords) {
                // De-interlace data blocks.
                resultBytes[i * dataBlocksCount + j] = codewordBytes[i]
            }
        }

        // Decode the contents of that stream of bytes
        val result = DecodedBitStreamParser.decode(resultBytes)
        result.setErrorsCorrected(errorsCorrected)
        return result
    }

    /**
     * Given data and error-correction codewords received, possibly corrupted by errors, attempts to
     * correct the errors in-place using Reed-Solomon error correction.
     *
     * @param codewordBytes data and error correction codewords
     * @param numDataCodewords number of codewords that are data bytes
     * @return the number of errors corrected
     * @throws ChecksumException if error correction fails
     */
    private fun correctErrors(codewordBytes: ByteArray, numDataCodewords: Int): Int {
        val numCodewords = codewordBytes.size
        // First read into an array of ints
        val codewordsInts = IntArray(numCodewords)
        for (i in 0 until numCodewords) {
            codewordsInts[i] = codewordBytes[i].toInt() and 0xFF
        }
        var errorsCorrected = 0
        try {
            errorsCorrected = rsDecoder.decodeWithECCount(codewordsInts, codewordBytes.size - numDataCodewords)
        } catch (ignored: ReedSolomonException) {
            throw ChecksumException.getChecksumInstance()
        }
        // Copy back into array of bytes -- only need to worry about the bytes that were data
        // We don't care about errors in the error-correction codewords
        for (i in 0 until numDataCodewords) {
            codewordBytes[i] = codewordsInts[i].toByte()
        }
        return errorsCorrected
    }

}
