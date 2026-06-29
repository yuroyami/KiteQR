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
// Ported to Kotlin for KiteQR from ZXing core/.../BitMatrixParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.decoder

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.common.BitMatrix

/**
 * @author bbrown@google.com (Brian Brown)
 */
internal class BitMatrixParser(bitMatrix: BitMatrix) {

    private val mappingBitMatrix: BitMatrix
    private val readMappingMatrix: BitMatrix
    private val version: Version

    /**
     * @param bitMatrix [BitMatrix] to parse
     * @throws FormatException if dimension is < 8 or > 144 or not 0 mod 2
     */
    init {
        val dimension = bitMatrix.getHeight()
        if (dimension < 8 || dimension > 144 || (dimension and 0x01) != 0) {
            throw FormatException.getFormatInstance()
        }

        version = readVersion(bitMatrix)
        this.mappingBitMatrix = extractDataRegion(bitMatrix)
        this.readMappingMatrix = BitMatrix(this.mappingBitMatrix.getWidth(), this.mappingBitMatrix.getHeight())
    }

    fun getVersion(): Version {
        return version
    }

    /**
     * Creates the version object based on the dimension of the original bit matrix from
     * the datamatrix code.
     *
     * See ISO 16022:2006 Table 7 - ECC 200 symbol attributes
     *
     * @param bitMatrix Original [BitMatrix] including alignment patterns
     * @return [Version] encapsulating the Data Matrix Code's "version"
     * @throws FormatException if the dimensions of the mapping matrix are not valid
     * Data Matrix dimensions.
     */
    private fun readVersion(bitMatrix: BitMatrix): Version {
        val numRows = bitMatrix.getHeight()
        val numColumns = bitMatrix.getWidth()
        return Version.getVersionForDimensions(numRows, numColumns)
    }

    /**
     * Reads the bits in the [BitMatrix] representing the mapping matrix (No alignment patterns)
     * in the correct order in order to reconstitute the codewords bytes contained within the
     * Data Matrix Code.
     *
     * @return bytes encoded within the Data Matrix Code
     * @throws FormatException if the exact number of bytes expected is not read
     */
    fun readCodewords(): ByteArray {

        val result = ByteArray(version.getTotalCodewords())
        var resultOffset = 0

        var row = 4
        var column = 0

        val numRows = mappingBitMatrix.getHeight()
        val numColumns = mappingBitMatrix.getWidth()

        var corner1Read = false
        var corner2Read = false
        var corner3Read = false
        var corner4Read = false

        // Read all of the codewords
        do {
            // Check the four corner cases
            if ((row == numRows) && (column == 0) && !corner1Read) {
                result[resultOffset++] = readCorner1(numRows, numColumns).toByte()
                row -= 2
                column += 2
                corner1Read = true
            } else if ((row == numRows - 2) && (column == 0) && ((numColumns and 0x03) != 0) && !corner2Read) {
                result[resultOffset++] = readCorner2(numRows, numColumns).toByte()
                row -= 2
                column += 2
                corner2Read = true
            } else if ((row == numRows + 4) && (column == 2) && ((numColumns and 0x07) == 0) && !corner3Read) {
                result[resultOffset++] = readCorner3(numRows, numColumns).toByte()
                row -= 2
                column += 2
                corner3Read = true
            } else if ((row == numRows - 2) && (column == 0) && ((numColumns and 0x07) == 4) && !corner4Read) {
                result[resultOffset++] = readCorner4(numRows, numColumns).toByte()
                row -= 2
                column += 2
                corner4Read = true
            } else {
                // Sweep upward diagonally to the right
                do {
                    if ((row < numRows) && (column >= 0) && !readMappingMatrix.get(column, row)) {
                        result[resultOffset++] = readUtah(row, column, numRows, numColumns).toByte()
                    }
                    row -= 2
                    column += 2
                } while ((row >= 0) && (column < numColumns))
                row += 1
                column += 3

                // Sweep downward diagonally to the left
                do {
                    if ((row >= 0) && (column < numColumns) && !readMappingMatrix.get(column, row)) {
                        result[resultOffset++] = readUtah(row, column, numRows, numColumns).toByte()
                    }
                    row += 2
                    column -= 2
                } while ((row < numRows) && (column >= 0))
                row += 3
                column += 1
            }
        } while ((row < numRows) || (column < numColumns))

        if (resultOffset != version.getTotalCodewords()) {
            throw FormatException.getFormatInstance()
        }
        return result
    }

    /**
     * Reads a bit of the mapping matrix accounting for boundary wrapping.
     *
     * @param row Row to read in the mapping matrix
     * @param column Column to read in the mapping matrix
     * @param numRows Number of rows in the mapping matrix
     * @param numColumns Number of columns in the mapping matrix
     * @return value of the given bit in the mapping matrix
     */
    private fun readModule(row: Int, column: Int, numRows: Int, numColumns: Int): Boolean {
        var r = row
        var c = column
        // Adjust the row and column indices based on boundary wrapping
        if (r < 0) {
            r += numRows
            c += 4 - ((numRows + 4) and 0x07)
        }
        if (c < 0) {
            c += numColumns
            r += 4 - ((numColumns + 4) and 0x07)
        }
        if (r >= numRows) {
            r -= numRows
        }
        readMappingMatrix.set(c, r)
        return mappingBitMatrix.get(c, r)
    }

    /**
     * Reads the 8 bits of the standard Utah-shaped pattern.
     *
     * See ISO 16022:2006, 5.8.1 Figure 6
     *
     * @param row Current row in the mapping matrix, anchored at the 8th bit (LSB) of the pattern
     * @param column Current column in the mapping matrix, anchored at the 8th bit (LSB) of the pattern
     * @param numRows Number of rows in the mapping matrix
     * @param numColumns Number of columns in the mapping matrix
     * @return byte from the utah shape
     */
    private fun readUtah(row: Int, column: Int, numRows: Int, numColumns: Int): Int {
        var currentByte = 0
        if (readModule(row - 2, column - 2, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(row - 2, column - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(row - 1, column - 2, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(row - 1, column - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(row - 1, column, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(row, column - 2, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(row, column - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(row, column, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        return currentByte
    }

    /**
     * Reads the 8 bits of the special corner condition 1.
     *
     * See ISO 16022:2006, Figure F.3
     *
     * @param numRows Number of rows in the mapping matrix
     * @param numColumns Number of columns in the mapping matrix
     * @return byte from the Corner condition 1
     */
    private fun readCorner1(numRows: Int, numColumns: Int): Int {
        var currentByte = 0
        if (readModule(numRows - 1, 0, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(numRows - 1, 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(numRows - 1, 2, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(0, numColumns - 2, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(0, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(1, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(2, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(3, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        return currentByte
    }

    /**
     * Reads the 8 bits of the special corner condition 2.
     *
     * See ISO 16022:2006, Figure F.4
     *
     * @param numRows Number of rows in the mapping matrix
     * @param numColumns Number of columns in the mapping matrix
     * @return byte from the Corner condition 2
     */
    private fun readCorner2(numRows: Int, numColumns: Int): Int {
        var currentByte = 0
        if (readModule(numRows - 3, 0, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(numRows - 2, 0, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(numRows - 1, 0, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(0, numColumns - 4, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(0, numColumns - 3, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(0, numColumns - 2, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(0, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(1, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        return currentByte
    }

    /**
     * Reads the 8 bits of the special corner condition 3.
     *
     * See ISO 16022:2006, Figure F.5
     *
     * @param numRows Number of rows in the mapping matrix
     * @param numColumns Number of columns in the mapping matrix
     * @return byte from the Corner condition 3
     */
    private fun readCorner3(numRows: Int, numColumns: Int): Int {
        var currentByte = 0
        if (readModule(numRows - 1, 0, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(numRows - 1, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(0, numColumns - 3, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(0, numColumns - 2, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(0, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(1, numColumns - 3, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(1, numColumns - 2, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(1, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        return currentByte
    }

    /**
     * Reads the 8 bits of the special corner condition 4.
     *
     * See ISO 16022:2006, Figure F.6
     *
     * @param numRows Number of rows in the mapping matrix
     * @param numColumns Number of columns in the mapping matrix
     * @return byte from the Corner condition 4
     */
    private fun readCorner4(numRows: Int, numColumns: Int): Int {
        var currentByte = 0
        if (readModule(numRows - 3, 0, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(numRows - 2, 0, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(numRows - 1, 0, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(0, numColumns - 2, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(0, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(1, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(2, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        currentByte = currentByte shl 1
        if (readModule(3, numColumns - 1, numRows, numColumns)) {
            currentByte = currentByte or 1
        }
        return currentByte
    }

    /**
     * Extracts the data region from a [BitMatrix] that contains
     * alignment patterns.
     *
     * @param bitMatrix Original [BitMatrix] with alignment patterns
     * @return BitMatrix that has the alignment patterns removed
     */
    private fun extractDataRegion(bitMatrix: BitMatrix): BitMatrix {
        val symbolSizeRows = version.getSymbolSizeRows()
        val symbolSizeColumns = version.getSymbolSizeColumns()

        if (bitMatrix.getHeight() != symbolSizeRows) {
            throw IllegalArgumentException("Dimension of bitMatrix must match the version size")
        }

        val dataRegionSizeRows = version.getDataRegionSizeRows()
        val dataRegionSizeColumns = version.getDataRegionSizeColumns()

        val numDataRegionsRow = symbolSizeRows / dataRegionSizeRows
        val numDataRegionsColumn = symbolSizeColumns / dataRegionSizeColumns

        val sizeDataRegionRow = numDataRegionsRow * dataRegionSizeRows
        val sizeDataRegionColumn = numDataRegionsColumn * dataRegionSizeColumns

        val bitMatrixWithoutAlignment = BitMatrix(sizeDataRegionColumn, sizeDataRegionRow)
        for (dataRegionRow in 0 until numDataRegionsRow) {
            val dataRegionRowOffset = dataRegionRow * dataRegionSizeRows
            for (dataRegionColumn in 0 until numDataRegionsColumn) {
                val dataRegionColumnOffset = dataRegionColumn * dataRegionSizeColumns
                for (i in 0 until dataRegionSizeRows) {
                    val readRowOffset = dataRegionRow * (dataRegionSizeRows + 2) + 1 + i
                    val writeRowOffset = dataRegionRowOffset + i
                    for (j in 0 until dataRegionSizeColumns) {
                        val readColumnOffset = dataRegionColumn * (dataRegionSizeColumns + 2) + 1 + j
                        if (bitMatrix.get(readColumnOffset, readRowOffset)) {
                            val writeColumnOffset = dataRegionColumnOffset + j
                            bitMatrixWithoutAlignment.set(writeColumnOffset, writeRowOffset)
                        }
                    }
                }
            }
        }
        return bitMatrixWithoutAlignment
    }

}
