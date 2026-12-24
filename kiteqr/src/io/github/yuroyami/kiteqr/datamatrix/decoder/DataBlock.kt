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
// Ported to Kotlin for KiteQR from ZXing core/.../DataBlock.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.decoder

/**
 * Encapsulates a block of data within a Data Matrix Code. Data Matrix Codes may split their data into
 * multiple blocks, each of which is a unit of data and error-correction codewords. Each
 * is represented by an instance of this class.
 *
 */
class DataBlock private constructor(
    private val numDataCodewords: Int,
    private val codewords: ByteArray
) {

    fun getNumDataCodewords(): Int {
        return numDataCodewords
    }

    fun getCodewords(): ByteArray {
        return codewords
    }

    companion object {
        /**
         * When Data Matrix Codes use multiple data blocks, they actually interleave the bytes of each of them.
         * That is, the first byte of data block 1 to n is written, then the second bytes, and so on. This
         * method will separate the data into original blocks.
         *
         * @param rawCodewords bytes as read directly from the Data Matrix Code
         * @param version version of the Data Matrix Code
         * @param rotateECBlocks for the 144x144 version only: if true, de-interleave the error correction
         *        codewords in the legacy rotated order (starting at block 9) used by some encoders; if false,
         *        use the ISO/IEC 16022:2024 order (starting at block 1)
         * @return DataBlocks containing original bytes, "de-interleaved" from representation in the
         *         Data Matrix Code
         */
        fun getDataBlocks(
            rawCodewords: ByteArray,
            version: Version,
            rotateECBlocks: Boolean = false,
        ): Array<DataBlock> {
            // Figure out the number and size of data blocks used by this version
            val ecBlocks = version.getECBlocks()

            // First count the total number of data blocks
            var totalBlocks = 0
            val ecBlockArray = ecBlocks.getECBlocks()
            for (ecBlock in ecBlockArray) {
                totalBlocks += ecBlock.getCount()
            }

            // Now establish DataBlocks of the appropriate size and number of data codewords
            val result = ArrayList<DataBlock>(totalBlocks)
            for (ecBlock in ecBlockArray) {
                for (i in 0 until ecBlock.getCount()) {
                    val numDataCodewords = ecBlock.getDataCodewords()
                    val numBlockCodewords = ecBlocks.getECCodewords() + numDataCodewords
                    result.add(DataBlock(numDataCodewords, ByteArray(numBlockCodewords)))
                }
            }
            val numResultBlocks = result.size

            // All blocks have the same amount of data, except that the last n
            // (where n may be 0) have 1 less byte. Figure out where these start.
            // TODO(bbrown): There is only one case where there is a difference for Data Matrix for size 144
            val longerBlocksTotalCodewords = result[0].codewords.size
            //int shorterBlocksTotalCodewords = longerBlocksTotalCodewords - 1;

            val longerBlocksNumDataCodewords = longerBlocksTotalCodewords - ecBlocks.getECCodewords()
            val shorterBlocksNumDataCodewords = longerBlocksNumDataCodewords - 1
            // The last elements of result may be 1 element shorter for 144 matrix
            // first fill out as many elements as all of them have minus 1
            var rawCodewordsOffset = 0
            for (i in 0 until shorterBlocksNumDataCodewords) {
                for (j in 0 until numResultBlocks) {
                    result[j].codewords[i] = rawCodewords[rawCodewordsOffset++]
                }
            }

            // Fill out the last data block in the longer ones
            val specialVersion = version.getVersionNumber() == 24
            val numLongerBlocks = if (specialVersion) 8 else numResultBlocks
            for (j in 0 until numLongerBlocks) {
                result[j].codewords[longerBlocksNumDataCodewords - 1] = rawCodewords[rawCodewordsOffset++]
            }

            // Now add in error correction blocks
            val max = result[0].codewords.size
            for (i in longerBlocksNumDataCodewords until max) {
                for (j in 0 until numResultBlocks) {
                    val jOffset = if (specialVersion && rotateECBlocks) (j + 8) % numResultBlocks else j
                    val iOffset = if (specialVersion && jOffset > 7) i - 1 else i
                    result[jOffset].codewords[iOffset] = rawCodewords[rawCodewordsOffset++]
                }
            }

            if (rawCodewordsOffset != rawCodewords.size) {
                throw IllegalArgumentException()
            }

            return result.toTypedArray()
        }
    }

}
