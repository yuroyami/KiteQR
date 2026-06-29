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

package io.github.yuroyami.kiteqr.qrcode.decoder

import io.github.yuroyami.kiteqr.ChecksumException
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.common.reedsolomon.GenericGF
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonDecoder
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonException

/**
 * <p>The main class which implements QR Code decoding -- as opposed to locating and extracting
 * the QR Code from an image.</p>
 *
 * @author Sean Owen
 */
class Decoder {

    private val rsDecoder: ReedSolomonDecoder = ReedSolomonDecoder(GenericGF.QR_CODE_FIELD_256)

    fun decode(image: Array<BooleanArray>): DecoderResult {
        return decode(image, null)
    }

    /**
     * <p>Convenience method that can decode a QR Code represented as a 2D array of booleans.
     * "true" is taken to mean a black module.</p>
     *
     * @param image booleans representing white/black QR Code modules
     * @param hints decoding hints that should be used to influence decoding
     * @return text and bytes encoded within the QR Code
     * @throws FormatException if the QR Code cannot be decoded
     * @throws ChecksumException if error correction fails
     */
    fun decode(image: Array<BooleanArray>, hints: Map<DecodeHintType, *>?): DecoderResult {
        return decode(BitMatrix.parse(image), hints)
    }

    fun decode(bits: BitMatrix): DecoderResult {
        return decode(bits, null)
    }

    /**
     * <p>Decodes a QR Code represented as a [BitMatrix]. A 1 or "true" is taken to mean a black module.</p>
     *
     * @param bits booleans representing white/black QR Code modules
     * @param hints decoding hints that should be used to influence decoding
     * @return text and bytes encoded within the QR Code
     * @throws FormatException if the QR Code cannot be decoded
     * @throws ChecksumException if error correction fails
     */
    fun decode(bits: BitMatrix, hints: Map<DecodeHintType, *>?): DecoderResult {

        // Construct a parser and read version, error-correction level
        val parser = BitMatrixParser(bits)
        var fe: FormatException? = null
        var ce: ChecksumException? = null
        try {
            return decode(parser, hints)
        } catch (e: FormatException) {
            fe = e
        } catch (e: ChecksumException) {
            ce = e
        }

        try {

            // Revert the bit matrix
            parser.remask()

            // Will be attempting a mirrored reading of the version and format info.
            parser.setMirror(true)

            // Preemptively read the version.
            parser.readVersion()

            // Preemptively read the format information.
            parser.readFormatInformation()

            /*
             * Since we're here, this means we have successfully detected some kind
             * of version and format information when mirrored. This is a good sign,
             * that the QR code may be mirrored, and we should try once more with a
             * mirrored content.
             */
            // Prepare for a mirrored reading.
            parser.mirror()

            val result = decode(parser, hints)

            // Success! Notify the caller that the code was mirrored.
            result.setOther(QRCodeDecoderMetaData(true))

            return result
        } catch (e: FormatException) {
            // Throw the exception from the original reading
            if (fe != null) {
                throw fe
            }
            throw ce!! // If fe is null, this can't be
        } catch (e: ChecksumException) {
            // Throw the exception from the original reading
            if (fe != null) {
                throw fe
            }
            throw ce!! // If fe is null, this can't be
        }
    }

    private fun decode(parser: BitMatrixParser, hints: Map<DecodeHintType, *>?): DecoderResult {
        val version = parser.readVersion()
        val ecLevel = parser.readFormatInformation().getErrorCorrectionLevel()

        // Read codewords
        val codewords = parser.readCodewords()
        // Separate into data blocks
        val dataBlocks = DataBlock.getDataBlocks(codewords, version, ecLevel)

        // Count total number of data bytes
        var totalBytes = 0
        for (dataBlock in dataBlocks) {
            totalBytes += dataBlock.getNumDataCodewords()
        }
        val resultBytes = ByteArray(totalBytes)
        var resultOffset = 0

        // Error-correct and copy data blocks together into a stream of bytes
        var errorsCorrected = 0
        for (dataBlock in dataBlocks) {
            val codewordBytes = dataBlock.getCodewords()
            val numDataCodewords = dataBlock.getNumDataCodewords()
            errorsCorrected += correctErrors(codewordBytes, numDataCodewords)
            for (i in 0 until numDataCodewords) {
                resultBytes[resultOffset++] = codewordBytes[i]
            }
        }

        // Decode the contents of that stream of bytes
        val result = DecodedBitStreamParser.decode(resultBytes, version, ecLevel, hints)
        result.setErrorsCorrected(errorsCorrected)
        return result
    }

    /**
     * <p>Given data and error-correction codewords received, possibly corrupted by errors, attempts to
     * correct the errors in-place using Reed-Solomon error correction.</p>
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
