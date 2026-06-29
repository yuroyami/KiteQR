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
// Ported to Kotlin for KiteQR from ZXing core/.../MultiFormatUPCEANReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Reader
import io.github.yuroyami.kiteqr.ReaderException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.common.BitArray

/**
 * <p>A reader that can read all available UPC/EAN formats. If a caller wants to try to
 * read all such formats, it is most efficient to use this implementation rather than invoke
 * individual readers.</p>
 *
 * @author Sean Owen
 */
class MultiFormatUPCEANReader(hints: Map<DecodeHintType, *>?) : OneDReader() {

    private val readers: Array<UPCEANReader>

    init {
        @Suppress("UNCHECKED_CAST")
        val possibleFormats = if (hints == null) null else
            hints[DecodeHintType.POSSIBLE_FORMATS] as Collection<BarcodeFormat>?
        val readers = ArrayList<UPCEANReader>()
        if (possibleFormats != null) {
            if (possibleFormats.contains(BarcodeFormat.EAN_13)) {
                readers.add(EAN13Reader())
            } else if (possibleFormats.contains(BarcodeFormat.UPC_A)) {
                readers.add(UPCAReader())
            }
            if (possibleFormats.contains(BarcodeFormat.EAN_8)) {
                readers.add(EAN8Reader())
            }
            if (possibleFormats.contains(BarcodeFormat.UPC_E)) {
                readers.add(UPCEReader())
            }
        }
        if (readers.isEmpty()) {
            readers.add(EAN13Reader())
            // UPC-A is covered by EAN-13
            readers.add(EAN8Reader())
            readers.add(UPCEReader())
        }
        this.readers = readers.toTypedArray()
    }

    override fun decodeRow(rowNumber: Int, row: BitArray, hints: Map<DecodeHintType, *>?): Result {
        // Compute this location once and reuse it on multiple implementations
        val startGuardPattern = UPCEANReader.findStartGuardPattern(row)
        for (reader in readers) {
            try {
                val result = reader.decodeRow(rowNumber, row, startGuardPattern, hints)
                // Special case: a 12-digit code encoded in UPC-A is identical to a "0"
                // followed by those 12 digits encoded as EAN-13. Each will recognize such a code,
                // UPC-A as a 12-digit string and EAN-13 as a 13-digit string starting with "0".
                // Individually these are correct and their readers will both read such a code
                // and correctly call it EAN-13, or UPC-A, respectively.
                //
                // In this case, if we've been looking for both types, we'd like to call it
                // a UPC-A code. But for efficiency we only run the EAN-13 decoder to also read
                // UPC-A. So we special case it here, and convert an EAN-13 result to a UPC-A
                // result if appropriate.
                //
                // But, don't return UPC-A if UPC-A was not a requested format!
                val ean13MayBeUPCA =
                    result.getBarcodeFormat() == BarcodeFormat.EAN_13 &&
                        result.getText()!![0] == '0'
                @Suppress("UNCHECKED_CAST")
                val possibleFormats =
                    if (hints == null) null else hints[DecodeHintType.POSSIBLE_FORMATS] as Collection<BarcodeFormat>?
                val canReturnUPCA = possibleFormats == null || possibleFormats.contains(BarcodeFormat.UPC_A)

                if (ean13MayBeUPCA && canReturnUPCA) {
                    // Transfer the metadata across
                    val resultUPCA = Result(
                        result.getText()!!.substring(1),
                        result.getRawBytes(),
                        result.getResultPoints(),
                        BarcodeFormat.UPC_A
                    )
                    resultUPCA.putAllMetadata(result.getResultMetadata())
                    return resultUPCA
                }
                return result
            } catch (ignored: ReaderException) {
                // continue
            }
        }

        throw NotFoundException.getNotFoundInstance()
    }

    override fun reset() {
        for (reader in readers) {
            (reader as Reader).reset()
        }
    }
}
