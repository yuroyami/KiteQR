/*
 * Copyright 2010 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../AztecDetectorResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.aztec

import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DetectorResult

/**
 * Extends [DetectorResult] with more information specific to the Aztec format,
 * like the number of layers and whether it's compact.
 *
 * @author Sean Owen
 */
class AztecDetectorResult(
    bits: BitMatrix,
    points: Array<ResultPoint>,
    private val compact: Boolean,
    private val nbDatablocks: Int,
    private val nbLayers: Int,
    private val errorsCorrected: Int,
    private val readerInit: Boolean
) : DetectorResult(bits, points) {

    constructor(
        bits: BitMatrix,
        points: Array<ResultPoint>,
        compact: Boolean,
        nbDatablocks: Int,
        nbLayers: Int
    ) : this(bits, points, compact, nbDatablocks, nbLayers, 0, false)

    constructor(
        bits: BitMatrix,
        points: Array<ResultPoint>,
        compact: Boolean,
        nbDatablocks: Int,
        nbLayers: Int,
        errorsCorrected: Int
    ) : this(bits, points, compact, nbDatablocks, nbLayers, errorsCorrected, false)

    fun getNbLayers(): Int {
        return nbLayers
    }

    fun getNbDatablocks(): Int {
        return nbDatablocks
    }

    fun isCompact(): Boolean {
        return compact
    }

    fun isReaderInit(): Boolean {
        return readerInit
    }

    fun getErrorsCorrected(): Int {
        return errorsCorrected
    }
}
