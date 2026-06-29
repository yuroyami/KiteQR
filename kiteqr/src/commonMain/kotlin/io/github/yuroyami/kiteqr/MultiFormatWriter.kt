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
// Ported to Kotlin for KiteQR from ZXing core/.../MultiFormatWriter.java (Apache-2.0).

package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.aztec.AztecWriter
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.datamatrix.DataMatrixWriter
import io.github.yuroyami.kiteqr.oned.CodaBarWriter
import io.github.yuroyami.kiteqr.oned.Code128Writer
import io.github.yuroyami.kiteqr.oned.Code39Writer
import io.github.yuroyami.kiteqr.oned.Code93Writer
import io.github.yuroyami.kiteqr.oned.EAN13Writer
import io.github.yuroyami.kiteqr.oned.EAN8Writer
import io.github.yuroyami.kiteqr.oned.ITFWriter
import io.github.yuroyami.kiteqr.oned.UPCAWriter
import io.github.yuroyami.kiteqr.oned.UPCEWriter
import io.github.yuroyami.kiteqr.pdf417.PDF417Writer
import io.github.yuroyami.kiteqr.qrcode.QRCodeWriter

/**
 * This is a factory class which finds the appropriate Writer subclass for the BarcodeFormat
 * requested and encodes the barcode with the supplied contents.
 *
 * @author dswitkin@google.com (Daniel Switkin)
 */
class MultiFormatWriter : Writer {

    override fun encode(contents: String, format: BarcodeFormat, width: Int, height: Int): BitMatrix {
        return encode(contents, format, width, height, null)
    }

    override fun encode(
        contents: String,
        format: BarcodeFormat,
        width: Int,
        height: Int,
        hints: Map<EncodeHintType, *>?
    ): BitMatrix {

        val writer: Writer = when (format) {
            BarcodeFormat.EAN_8 -> EAN8Writer()
            BarcodeFormat.UPC_E -> UPCEWriter()
            BarcodeFormat.EAN_13 -> EAN13Writer()
            BarcodeFormat.UPC_A -> UPCAWriter()
            BarcodeFormat.QR_CODE -> QRCodeWriter()
            BarcodeFormat.CODE_39 -> Code39Writer()
            BarcodeFormat.CODE_93 -> Code93Writer()
            BarcodeFormat.CODE_128 -> Code128Writer()
            BarcodeFormat.ITF -> ITFWriter()
            BarcodeFormat.PDF_417 -> PDF417Writer()
            BarcodeFormat.CODABAR -> CodaBarWriter()
            BarcodeFormat.DATA_MATRIX -> DataMatrixWriter()
            BarcodeFormat.AZTEC -> AztecWriter()
            else -> throw IllegalArgumentException("No encoder available for format $format")
        }
        return writer.encode(contents, format, width, height, hints)
    }
}
