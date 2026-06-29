/*
 * Copyright 2006 Jeremias Maerki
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
// Ported to Kotlin for KiteQR from ZXing core/.../SymbolInfo.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.encoder

import io.github.yuroyami.kiteqr.Dimension

/**
 * Symbol info table for DataMatrix.
 *
 * @version $Id$
 */
open class SymbolInfo {

    private val rectangular: Boolean
    private val dataCapacity: Int
    private val errorCodewords: Int
    val matrixWidth: Int
    val matrixHeight: Int
    private val dataRegions: Int
    private val rsBlockData: Int
    private val rsBlockError: Int

    constructor(
        rectangular: Boolean, dataCapacity: Int, errorCodewords: Int,
        matrixWidth: Int, matrixHeight: Int, dataRegions: Int
    ) : this(
        rectangular, dataCapacity, errorCodewords, matrixWidth, matrixHeight, dataRegions,
        dataCapacity, errorCodewords
    )

    internal constructor(
        rectangular: Boolean, dataCapacity: Int, errorCodewords: Int,
        matrixWidth: Int, matrixHeight: Int, dataRegions: Int,
        rsBlockData: Int, rsBlockError: Int
    ) {
        this.rectangular = rectangular
        this.dataCapacity = dataCapacity
        this.errorCodewords = errorCodewords
        this.matrixWidth = matrixWidth
        this.matrixHeight = matrixHeight
        this.dataRegions = dataRegions
        this.rsBlockData = rsBlockData
        this.rsBlockError = rsBlockError
    }

    private fun getHorizontalDataRegions(): Int {
        return when (dataRegions) {
            1 -> 1
            2, 4 -> 2
            16 -> 4
            36 -> 6
            else -> throw IllegalStateException("Cannot handle this number of data regions")
        }
    }

    private fun getVerticalDataRegions(): Int {
        return when (dataRegions) {
            1, 2 -> 1
            4 -> 2
            16 -> 4
            36 -> 6
            else -> throw IllegalStateException("Cannot handle this number of data regions")
        }
    }

    fun getSymbolDataWidth(): Int {
        return getHorizontalDataRegions() * matrixWidth
    }

    fun getSymbolDataHeight(): Int {
        return getVerticalDataRegions() * matrixHeight
    }

    fun getSymbolWidth(): Int {
        return getSymbolDataWidth() + (getHorizontalDataRegions() * 2)
    }

    fun getSymbolHeight(): Int {
        return getSymbolDataHeight() + (getVerticalDataRegions() * 2)
    }

    open fun getCodewordCount(): Int {
        return dataCapacity + errorCodewords
    }

    open fun getInterleavedBlockCount(): Int {
        return dataCapacity / rsBlockData
    }

    fun getDataCapacity(): Int {
        return dataCapacity
    }

    fun getErrorCodewords(): Int {
        return errorCodewords
    }

    open fun getDataLengthForInterleavedBlock(index: Int): Int {
        return rsBlockData
    }

    fun getErrorLengthForInterleavedBlock(index: Int): Int {
        return rsBlockError
    }

    override fun toString(): String {
        return (if (rectangular) "Rectangular Symbol:" else "Square Symbol:") +
            " data region " + matrixWidth + 'x' + matrixHeight +
            ", symbol size " + getSymbolWidth() + 'x' + getSymbolHeight() +
            ", symbol data size " + getSymbolDataWidth() + 'x' + getSymbolDataHeight() +
            ", codewords " + dataCapacity + '+' + errorCodewords
    }

    companion object {
        internal val PROD_SYMBOLS = arrayOf(
            SymbolInfo(false, 3, 5, 8, 8, 1),
            SymbolInfo(false, 5, 7, 10, 10, 1),
            /*rect*/SymbolInfo(true, 5, 7, 16, 6, 1),
            SymbolInfo(false, 8, 10, 12, 12, 1),
            /*rect*/SymbolInfo(true, 10, 11, 14, 6, 2),
            SymbolInfo(false, 12, 12, 14, 14, 1),
            /*rect*/SymbolInfo(true, 16, 14, 24, 10, 1),

            SymbolInfo(false, 18, 14, 16, 16, 1),
            SymbolInfo(false, 22, 18, 18, 18, 1),
            /*rect*/SymbolInfo(true, 22, 18, 16, 10, 2),
            SymbolInfo(false, 30, 20, 20, 20, 1),
            /*rect*/SymbolInfo(true, 32, 24, 16, 14, 2),
            SymbolInfo(false, 36, 24, 22, 22, 1),
            SymbolInfo(false, 44, 28, 24, 24, 1),
            /*rect*/SymbolInfo(true, 49, 28, 22, 14, 2),

            SymbolInfo(false, 62, 36, 14, 14, 4),
            SymbolInfo(false, 86, 42, 16, 16, 4),
            SymbolInfo(false, 114, 48, 18, 18, 4),
            SymbolInfo(false, 144, 56, 20, 20, 4),
            SymbolInfo(false, 174, 68, 22, 22, 4),

            SymbolInfo(false, 204, 84, 24, 24, 4, 102, 42),
            SymbolInfo(false, 280, 112, 14, 14, 16, 140, 56),
            SymbolInfo(false, 368, 144, 16, 16, 16, 92, 36),
            SymbolInfo(false, 456, 192, 18, 18, 16, 114, 48),
            SymbolInfo(false, 576, 224, 20, 20, 16, 144, 56),
            SymbolInfo(false, 696, 272, 22, 22, 16, 174, 68),
            SymbolInfo(false, 816, 336, 24, 24, 16, 136, 56),
            SymbolInfo(false, 1050, 408, 18, 18, 36, 175, 68),
            SymbolInfo(false, 1304, 496, 20, 20, 36, 163, 62),
            DataMatrixSymbolInfo144(),
        )

        private var symbols: Array<SymbolInfo> = PROD_SYMBOLS

        /**
         * Overrides the symbol info set used by this class. Used for testing purposes.
         *
         * @param override the symbol info set to use
         */
        fun overrideSymbolSet(override: Array<SymbolInfo>) {
            symbols = override
        }

        fun lookup(dataCodewords: Int): SymbolInfo? {
            return lookup(dataCodewords, SymbolShapeHint.FORCE_NONE, true)
        }

        fun lookup(dataCodewords: Int, shape: SymbolShapeHint): SymbolInfo? {
            return lookup(dataCodewords, shape, true)
        }

        fun lookup(dataCodewords: Int, allowRectangular: Boolean, fail: Boolean): SymbolInfo? {
            val shape = if (allowRectangular) {
                SymbolShapeHint.FORCE_NONE
            } else {
                SymbolShapeHint.FORCE_SQUARE
            }
            return lookup(dataCodewords, shape, fail)
        }

        private fun lookup(dataCodewords: Int, shape: SymbolShapeHint, fail: Boolean): SymbolInfo? {
            return lookup(dataCodewords, shape, null, null, fail)
        }

        fun lookup(
            dataCodewords: Int,
            shape: SymbolShapeHint,
            minSize: Dimension?,
            maxSize: Dimension?,
            fail: Boolean
        ): SymbolInfo? {
            for (symbol in symbols) {
                if (shape == SymbolShapeHint.FORCE_SQUARE && symbol.rectangular) {
                    continue
                }
                if (shape == SymbolShapeHint.FORCE_RECTANGLE && !symbol.rectangular) {
                    continue
                }
                if (minSize != null &&
                    (symbol.getSymbolWidth() < minSize.getWidth() ||
                        symbol.getSymbolHeight() < minSize.getHeight())
                ) {
                    continue
                }
                if (maxSize != null &&
                    (symbol.getSymbolWidth() > maxSize.getWidth() ||
                        symbol.getSymbolHeight() > maxSize.getHeight())
                ) {
                    continue
                }
                if (dataCodewords <= symbol.dataCapacity) {
                    return symbol
                }
            }
            if (fail) {
                throw IllegalArgumentException(
                    "Can't find a symbol arrangement that matches the message. Data codewords: " +
                        dataCodewords
                )
            }
            return null
        }
    }
}
