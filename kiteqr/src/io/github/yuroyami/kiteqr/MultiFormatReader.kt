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
// Ported to Kotlin for KiteQR from ZXing core/.../MultiFormatReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.aztec.AztecReader
import io.github.yuroyami.kiteqr.datamatrix.DataMatrixReader
import io.github.yuroyami.kiteqr.maxicode.MaxiCodeReader
import io.github.yuroyami.kiteqr.oned.MultiFormatOneDReader
import io.github.yuroyami.kiteqr.pdf417.PDF417Reader
import io.github.yuroyami.kiteqr.qrcode.QRCodeReader

/**
 * MultiFormatReader is a convenience class and the main entry point into the library for most uses.
 * By default it attempts to decode all barcode formats that the library supports. Optionally, you
 * can provide a hints object to request different behavior, for example only decoding QR codes.
 *
 */
class MultiFormatReader : Reader {

    private var hints: Map<DecodeHintType, *>? = null
    private var readers: Array<Reader>? = null

    /**
     * This version of decode honors the intent of Reader.decode(BinaryBitmap) in that it
     * passes null as a hint to the decoders. However, that makes it inefficient to call repeatedly.
     * Use setHints() followed by decodeWithState() for continuous scan applications.
     *
     * @param image The pixel data to decode
     * @return The contents of the image
     * @throws NotFoundException Any errors which occurred
     */
    override fun decode(image: BinaryBitmap): Result {
        setHints(null)
        return decodeInternal(image)
    }

    /**
     * Decode an image using the hints provided. Does not honor existing state.
     *
     * @param image The pixel data to decode
     * @param hints The hints to use, clearing the previous state.
     * @return The contents of the image
     * @throws NotFoundException Any errors which occurred
     */
    override fun decode(image: BinaryBitmap, hints: Map<DecodeHintType, *>?): Result {
        setHints(hints)
        return decodeInternal(image)
    }

    /**
     * Decode an image using the state set up by calling setHints() previously. Continuous scan
     * clients will get a **large** speed increase by using this instead of decode().
     *
     * @param image The pixel data to decode
     * @return The contents of the image
     * @throws NotFoundException Any errors which occurred
     */
    @Throws(ReaderException::class, IllegalArgumentException::class)
    fun decodeWithState(image: BinaryBitmap): Result {
        // Make sure to set up the default state so we don't crash
        if (readers == null) {
            setHints(null)
        }
        return decodeInternal(image)
    }

    /**
     * This method adds state to the MultiFormatReader. By setting the hints once, subsequent calls
     * to decodeWithState(image) can reuse the same set of readers without reallocating memory. This
     * is important for performance in continuous scan clients.
     *
     * @param hints The set of hints to use for subsequent calls to decode(image)
     */
    fun setHints(hints: Map<DecodeHintType, *>?) {
        this.hints = hints

        val tryHarder = hints != null && hints.containsKey(DecodeHintType.TRY_HARDER)
        @Suppress("UNCHECKED_CAST")
        val formats =
            if (hints == null) null else hints[DecodeHintType.POSSIBLE_FORMATS] as Collection<BarcodeFormat>?
        val readers = ArrayList<Reader>()
        if (formats != null) {
            val addOneDReader =
                formats.contains(BarcodeFormat.UPC_A) ||
                    formats.contains(BarcodeFormat.UPC_E) ||
                    formats.contains(BarcodeFormat.EAN_13) ||
                    formats.contains(BarcodeFormat.EAN_8) ||
                    formats.contains(BarcodeFormat.CODABAR) ||
                    formats.contains(BarcodeFormat.CODE_39) ||
                    formats.contains(BarcodeFormat.CODE_93) ||
                    formats.contains(BarcodeFormat.CODE_128) ||
                    formats.contains(BarcodeFormat.ITF) ||
                    formats.contains(BarcodeFormat.RSS_14) ||
                    formats.contains(BarcodeFormat.RSS_EXPANDED)
            // Put 1D readers upfront in "normal" mode
            if (addOneDReader && !tryHarder) {
                readers.add(MultiFormatOneDReader(hints))
            }
            if (formats.contains(BarcodeFormat.QR_CODE)) {
                readers.add(QRCodeReader())
            }
            if (formats.contains(BarcodeFormat.DATA_MATRIX)) {
                readers.add(DataMatrixReader())
            }
            if (formats.contains(BarcodeFormat.AZTEC)) {
                readers.add(AztecReader())
            }
            if (formats.contains(BarcodeFormat.PDF_417)) {
                readers.add(PDF417Reader())
            }
            if (formats.contains(BarcodeFormat.MAXICODE)) {
                readers.add(MaxiCodeReader())
            }
            // At end in "try harder" mode
            if (addOneDReader && tryHarder) {
                readers.add(MultiFormatOneDReader(hints))
            }
        }
        if (readers.isEmpty()) {
            if (!tryHarder) {
                readers.add(MultiFormatOneDReader(hints))
            }

            readers.add(QRCodeReader())
            readers.add(DataMatrixReader())
            readers.add(AztecReader())
            readers.add(PDF417Reader())
            readers.add(MaxiCodeReader())

            if (tryHarder) {
                readers.add(MultiFormatOneDReader(hints))
            }
        }
        this.readers = readers.toTypedArray()
    }

    override fun reset() {
        val readers = this.readers
        if (readers != null) {
            for (reader in readers) {
                reader.reset()
            }
        }
    }

    private fun decodeInternal(image: BinaryBitmap): Result = withOwnStackTrace {
        val readers = this.readers
        if (readers != null) {
            for (reader in readers) {
                // Note: ZXing checks Thread.currentThread().isInterrupted() here as a cooperative
                // cancellation point. There is no portable thread-interruption API in common Kotlin,
                // so that check is omitted; decode correctness is unaffected.
                try {
                    return reader.decode(image, hints)
                } catch (re: ReaderException) {
                    // continue
                }
            }
            val hints = this.hints
            if (hints != null && hints.containsKey(DecodeHintType.ALSO_INVERTED)) {
                // Calling all readers again with inverted image. The linear readers do not use the black matrix,
                // so inverting that is not enough.
                val inverted = image.invert()
                for (reader in readers) {
                    // (see note above re: thread interruption)
                    try {
                        return reader.decode(inverted, hints)
                    } catch (re: ReaderException) {
                        // continue
                    }
                }
            }
        }
        throw NotFoundException.getNotFoundInstance()
    }
}
