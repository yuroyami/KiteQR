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
// Ported to Kotlin for KiteQR from ZXing core/.../UPCAReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.common.BitArray

/**
 * <p>Implements decoding of the UPC-A format.</p>
 *
 * @author dswitkin@google.com (Daniel Switkin)
 * @author Sean Owen
 */
class UPCAReader : UPCEANReader() {

    private val ean13Reader: UPCEANReader = EAN13Reader()

    override fun decodeRow(
        rowNumber: Int,
        row: BitArray,
        startGuardRange: IntArray,
        hints: Map<DecodeHintType, *>?
    ): Result {
        return maybeReturnResult(ean13Reader.decodeRow(rowNumber, row, startGuardRange, hints))
    }

    override fun decodeRow(rowNumber: Int, row: BitArray, hints: Map<DecodeHintType, *>?): Result {
        return maybeReturnResult(ean13Reader.decodeRow(rowNumber, row, hints))
    }

    override fun decode(image: BinaryBitmap): Result {
        return maybeReturnResult(ean13Reader.decode(image))
    }

    override fun decode(image: BinaryBitmap, hints: Map<DecodeHintType, *>?): Result {
        return maybeReturnResult(ean13Reader.decode(image, hints))
    }

    override fun getBarcodeFormat(): BarcodeFormat {
        return BarcodeFormat.UPC_A
    }

    override fun decodeMiddle(row: BitArray, startRange: IntArray, resultString: StringBuilder): Int {
        return ean13Reader.decodeMiddle(row, startRange, resultString)
    }

    companion object {

        private fun maybeReturnResult(result: Result): Result {
            val text = result.getText()
            if (text!![0] == '0') {
                val upcaResult = Result(text.substring(1), null, result.getResultPoints(), BarcodeFormat.UPC_A)
                if (result.getResultMetadata() != null) {
                    upcaResult.putAllMetadata(result.getResultMetadata())
                }
                return upcaResult
            } else {
                throw FormatException.getFormatInstance()
            }
        }
    }
}
