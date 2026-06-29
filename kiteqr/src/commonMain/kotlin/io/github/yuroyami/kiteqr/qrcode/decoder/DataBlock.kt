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
// Ported to Kotlin for KiteQR from ZXing core/.../DataBlock.java (Apache-2.0).

package io.github.yuroyami.kiteqr.qrcode.decoder

/**
 * <p>Encapsulates a block of data within a QR Code. QR Codes may split their data into
 * multiple blocks, each of which is a unit of data and error-correction codewords. Each
 * is represented by an instance of this class.</p>
 *
 * @author Sean Owen
 */
internal class DataBlock private constructor(private val numDataCodewords: Int, private val codewords: ByteArray) {

    fun getNumDataCodewords(): Int {
        return numDataCodewords
    }

    fun getCodewords(): ByteArray {
        return codewords
    }

    companion object {
        /**
         * <p>When QR Codes use multiple data blocks, they are actually interleaved.
         * That is, the first byte of data block 1 to n is written, then the second bytes, and so on. This
         * method will separate the data into original blocks.</p>
         *
         * @param rawCodewords bytes as read directly from the QR Code
         * @param version version of the QR Code
         * @param ecLevel error-correction level of the QR Code
         * @return DataBlocks containing original bytes, "de-interleaved" from representation in the
         *         QR Code
         */
        fun getDataBlocks(
            rawCodewords: ByteArray,
            version: Version,
            ecLevel: ErrorCorrectionLevel
        ): Array<DataBlock> {

            if (rawCodewords.size != version.getTotalCodewords()) {
                throw IllegalArgumentException()
            }

            // Figure out the number and size of data blocks used by this version and
            // error correction level
            val ecBlocks = version.getECBlocksForLevel(ecLevel)

            // First count the total number of data blocks
            var totalBlocks = 0
            val ecBlockArray = ecBlocks.getECBlocks()
            for (ecBlock in ecBlockArray) {
                totalBlocks += ecBlock.getCount()
            }

            // Now establish DataBlocks of the appropriate size and number of data codewords
            val result = arrayOfNulls<DataBlock>(totalBlocks)
            var numResultBlocks = 0
            for (ecBlock in ecBlockArray) {
                for (i in 0 until ecBlock.getCount()) {
                    val numDataCodewords = ecBlock.getDataCodewords()
                    val numBlockCodewords = ecBlocks.getECCodewordsPerBlock() + numDataCodewords
                    result[numResultBlocks++] = DataBlock(numDataCodewords, ByteArray(numBlockCodewords))
                }
            }

            // All blocks have the same amount of data, except that the last n
            // (where n may be 0) have 1 more byte. Figure out where these start.
            val shorterBlocksTotalCodewords = result[0]!!.codewords.size
            var longerBlocksStartAt = result.size - 1
            while (longerBlocksStartAt >= 0) {
                val numCodewords = result[longerBlocksStartAt]!!.codewords.size
                if (numCodewords == shorterBlocksTotalCodewords) {
                    break
                }
                longerBlocksStartAt--
            }
            longerBlocksStartAt++

            val shorterBlocksNumDataCodewords = shorterBlocksTotalCodewords - ecBlocks.getECCodewordsPerBlock()
            // The last elements of result may be 1 element longer;
            // first fill out as many elements as all of them have
            var rawCodewordsOffset = 0
            for (i in 0 until shorterBlocksNumDataCodewords) {
                for (j in 0 until numResultBlocks) {
                    result[j]!!.codewords[i] = rawCodewords[rawCodewordsOffset++]
                }
            }
            // Fill out the last data block in the longer ones
            for (j in longerBlocksStartAt until numResultBlocks) {
                result[j]!!.codewords[shorterBlocksNumDataCodewords] = rawCodewords[rawCodewordsOffset++]
            }
            // Now add in error correction blocks
            val max = result[0]!!.codewords.size
            for (i in shorterBlocksNumDataCodewords until max) {
                for (j in 0 until numResultBlocks) {
                    val iOffset = if (j < longerBlocksStartAt) i else i + 1
                    result[j]!!.codewords[iOffset] = rawCodewords[rawCodewordsOffset++]
                }
            }
            @Suppress("UNCHECKED_CAST")
            return result as Array<DataBlock>
        }
    }
}
