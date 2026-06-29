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
// Ported to Kotlin for KiteQR from ZXing core/.../QRCode.java (Apache-2.0).

package io.github.yuroyami.kiteqr.qrcode.encoder

import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel
import io.github.yuroyami.kiteqr.qrcode.decoder.Mode
import io.github.yuroyami.kiteqr.qrcode.decoder.Version

/**
 * @author satorux@google.com (Satoru Takabayashi) - creator
 * @author dswitkin@google.com (Daniel Switkin) - ported from C++
 */
class QRCode {

    private var mode: Mode? = null
    private var ecLevel: ErrorCorrectionLevel? = null
    private var version: Version? = null
    private var maskPattern: Int = -1
    private var matrix: ByteMatrix? = null

    /**
     * @return the mode. Not relevant if [io.github.yuroyami.kiteqr.EncodeHintType.QR_COMPACT] is selected.
     */
    fun getMode(): Mode? {
        return mode
    }

    fun getECLevel(): ErrorCorrectionLevel? {
        return ecLevel
    }

    fun getVersion(): Version? {
        return version
    }

    fun getMaskPattern(): Int {
        return maskPattern
    }

    fun getMatrix(): ByteMatrix? {
        return matrix
    }

    override fun toString(): String {
        val result = StringBuilder(200)
        result.append("<<\n")
        result.append(" mode: ")
        result.append(mode)
        result.append("\n ecLevel: ")
        result.append(ecLevel)
        result.append("\n version: ")
        result.append(version)
        result.append("\n maskPattern: ")
        result.append(maskPattern)
        if (matrix == null) {
            result.append("\n matrix: null\n")
        } else {
            result.append("\n matrix:\n")
            result.append(matrix)
        }
        result.append(">>\n")
        return result.toString()
    }

    fun setMode(value: Mode) {
        mode = value
    }

    fun setECLevel(value: ErrorCorrectionLevel) {
        ecLevel = value
    }

    fun setVersion(version: Version) {
        this.version = version
    }

    fun setMaskPattern(value: Int) {
        maskPattern = value
    }

    fun setMatrix(value: ByteMatrix) {
        matrix = value
    }

    companion object {

        const val NUM_MASK_PATTERNS: Int = 8

        // Check if "mask_pattern" is valid.
        fun isValidMaskPattern(maskPattern: Int): Boolean {
            return maskPattern in 0 until NUM_MASK_PATTERNS
        }
    }

}
