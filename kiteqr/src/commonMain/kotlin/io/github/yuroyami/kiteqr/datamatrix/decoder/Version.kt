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
// Ported to Kotlin for KiteQR from ZXing core/.../Version.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.decoder

import io.github.yuroyami.kiteqr.FormatException

/**
 * The Version object encapsulates attributes about a particular
 * size Data Matrix Code.
 *
 * @author bbrown@google.com (Brian Brown)
 */
class Version private constructor(
    private val versionNumber: Int,
    private val symbolSizeRows: Int,
    private val symbolSizeColumns: Int,
    private val dataRegionSizeRows: Int,
    private val dataRegionSizeColumns: Int,
    private val ecBlocks: ECBlocks
) {

    private val totalCodewords: Int

    init {
        // Calculate the total number of codewords
        var total = 0
        val ecCodewords = ecBlocks.getECCodewords()
        val ecbArray = ecBlocks.getECBlocks()
        for (ecBlock in ecbArray) {
            total += ecBlock.getCount() * (ecBlock.getDataCodewords() + ecCodewords)
        }
        this.totalCodewords = total
    }

    fun getVersionNumber(): Int {
        return versionNumber
    }

    fun getSymbolSizeRows(): Int {
        return symbolSizeRows
    }

    fun getSymbolSizeColumns(): Int {
        return symbolSizeColumns
    }

    fun getDataRegionSizeRows(): Int {
        return dataRegionSizeRows
    }

    fun getDataRegionSizeColumns(): Int {
        return dataRegionSizeColumns
    }

    fun getTotalCodewords(): Int {
        return totalCodewords
    }

    fun getECBlocks(): ECBlocks {
        return ecBlocks
    }

    /**
     * Encapsulates a set of error-correction blocks in one symbol version. Most versions will
     * use blocks of differing sizes within one version, so, this encapsulates the parameters for
     * each set of blocks. It also holds the number of error-correction codewords per block since it
     * will be the same across all blocks within one version.
     */
    class ECBlocks {
        private val ecCodewords: Int
        private val ecBlocks: Array<ECB>

        constructor(ecCodewords: Int, ecBlocks: ECB) {
            this.ecCodewords = ecCodewords
            this.ecBlocks = arrayOf(ecBlocks)
        }

        constructor(ecCodewords: Int, ecBlocks1: ECB, ecBlocks2: ECB) {
            this.ecCodewords = ecCodewords
            this.ecBlocks = arrayOf(ecBlocks1, ecBlocks2)
        }

        fun getECCodewords(): Int {
            return ecCodewords
        }

        fun getECBlocks(): Array<ECB> {
            return ecBlocks
        }
    }

    /**
     * Encapsulates the parameters for one error-correction block in one symbol version.
     * This includes the number of data codewords, and the number of times a block with these
     * parameters is used consecutively in the Data Matrix code version's format.
     */
    class ECB(private val count: Int, private val dataCodewords: Int) {

        fun getCount(): Int {
            return count
        }

        fun getDataCodewords(): Int {
            return dataCodewords
        }
    }

    override fun toString(): String {
        return versionNumber.toString()
    }

    companion object {
        private val VERSIONS: Array<Version> = buildVersions()

        /**
         * Deduces version information from Data Matrix dimensions.
         *
         * @param numRows Number of rows in modules
         * @param numColumns Number of columns in modules
         * @return Version for a Data Matrix Code of those dimensions
         * @throws FormatException if dimensions do correspond to a valid Data Matrix size
         */
        fun getVersionForDimensions(numRows: Int, numColumns: Int): Version {
            if ((numRows and 0x01) != 0 || (numColumns and 0x01) != 0) {
                throw FormatException.getFormatInstance()
            }

            for (version in VERSIONS) {
                if (version.symbolSizeRows == numRows && version.symbolSizeColumns == numColumns) {
                    return version
                }
            }

            throw FormatException.getFormatInstance()
        }

        /**
         * See ISO 16022:2006 5.5.1 Table 7
         */
        private fun buildVersions(): Array<Version> {
            return arrayOf(
                Version(1, 10, 10, 8, 8,
                    ECBlocks(5, ECB(1, 3))),
                Version(2, 12, 12, 10, 10,
                    ECBlocks(7, ECB(1, 5))),
                Version(3, 14, 14, 12, 12,
                    ECBlocks(10, ECB(1, 8))),
                Version(4, 16, 16, 14, 14,
                    ECBlocks(12, ECB(1, 12))),
                Version(5, 18, 18, 16, 16,
                    ECBlocks(14, ECB(1, 18))),
                Version(6, 20, 20, 18, 18,
                    ECBlocks(18, ECB(1, 22))),
                Version(7, 22, 22, 20, 20,
                    ECBlocks(20, ECB(1, 30))),
                Version(8, 24, 24, 22, 22,
                    ECBlocks(24, ECB(1, 36))),
                Version(9, 26, 26, 24, 24,
                    ECBlocks(28, ECB(1, 44))),
                Version(10, 32, 32, 14, 14,
                    ECBlocks(36, ECB(1, 62))),
                Version(11, 36, 36, 16, 16,
                    ECBlocks(42, ECB(1, 86))),
                Version(12, 40, 40, 18, 18,
                    ECBlocks(48, ECB(1, 114))),
                Version(13, 44, 44, 20, 20,
                    ECBlocks(56, ECB(1, 144))),
                Version(14, 48, 48, 22, 22,
                    ECBlocks(68, ECB(1, 174))),
                Version(15, 52, 52, 24, 24,
                    ECBlocks(42, ECB(2, 102))),
                Version(16, 64, 64, 14, 14,
                    ECBlocks(56, ECB(2, 140))),
                Version(17, 72, 72, 16, 16,
                    ECBlocks(36, ECB(4, 92))),
                Version(18, 80, 80, 18, 18,
                    ECBlocks(48, ECB(4, 114))),
                Version(19, 88, 88, 20, 20,
                    ECBlocks(56, ECB(4, 144))),
                Version(20, 96, 96, 22, 22,
                    ECBlocks(68, ECB(4, 174))),
                Version(21, 104, 104, 24, 24,
                    ECBlocks(56, ECB(6, 136))),
                Version(22, 120, 120, 18, 18,
                    ECBlocks(68, ECB(6, 175))),
                Version(23, 132, 132, 20, 20,
                    ECBlocks(62, ECB(8, 163))),
                Version(24, 144, 144, 22, 22,
                    ECBlocks(62, ECB(8, 156), ECB(2, 155))),
                Version(25, 8, 18, 6, 16,
                    ECBlocks(7, ECB(1, 5))),
                Version(26, 8, 32, 6, 14,
                    ECBlocks(11, ECB(1, 10))),
                Version(27, 12, 26, 10, 24,
                    ECBlocks(14, ECB(1, 16))),
                Version(28, 12, 36, 10, 16,
                    ECBlocks(18, ECB(1, 22))),
                Version(29, 16, 36, 14, 16,
                    ECBlocks(24, ECB(1, 32))),
                Version(30, 16, 48, 14, 22,
                    ECBlocks(28, ECB(1, 49))),

                // extended forms as specified in
                // ISO 21471:2020 (DMRE) 5.5.1 Table 7
                Version(31, 8, 48, 6, 22,
                    ECBlocks(15, ECB(1, 18))),
                Version(32, 8, 64, 6, 14,
                    ECBlocks(18, ECB(1, 24))),
                Version(33, 8, 80, 6, 18,
                    ECBlocks(22, ECB(1, 32))),
                Version(34, 8, 96, 6, 22,
                    ECBlocks(28, ECB(1, 38))),
                Version(35, 8, 120, 6, 18,
                    ECBlocks(32, ECB(1, 49))),
                Version(36, 8, 144, 6, 22,
                    ECBlocks(36, ECB(1, 63))),
                Version(37, 12, 64, 10, 14,
                    ECBlocks(27, ECB(1, 43))),
                Version(38, 12, 88, 10, 20,
                    ECBlocks(36, ECB(1, 64))),
                Version(39, 16, 64, 14, 14,
                    ECBlocks(36, ECB(1, 62))),
                Version(40, 20, 36, 18, 16,
                    ECBlocks(28, ECB(1, 44))),
                Version(41, 20, 44, 18, 20,
                    ECBlocks(34, ECB(1, 56))),
                Version(42, 20, 64, 18, 14,
                    ECBlocks(42, ECB(1, 84))),
                Version(43, 22, 48, 20, 22,
                    ECBlocks(38, ECB(1, 72))),
                Version(44, 24, 48, 22, 22,
                    ECBlocks(41, ECB(1, 80))),
                Version(45, 24, 64, 22, 14,
                    ECBlocks(46, ECB(1, 108))),
                Version(46, 26, 40, 24, 18,
                    ECBlocks(38, ECB(1, 70))),
                Version(47, 26, 48, 24, 22,
                    ECBlocks(42, ECB(1, 90))),
                Version(48, 26, 64, 24, 14,
                    ECBlocks(50, ECB(1, 118)))
            )
        }
    }

}
