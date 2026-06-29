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
// Ported to Kotlin for KiteQR from ZXing core/.../MultiFormatOneDReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Reader
import io.github.yuroyami.kiteqr.ReaderException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.oned.rss.RSS14Reader
import io.github.yuroyami.kiteqr.oned.rss.expanded.RSSExpandedReader

/**
 * @author dswitkin@google.com (Daniel Switkin)
 * @author Sean Owen
 */
class MultiFormatOneDReader(hints: Map<DecodeHintType, *>?) : OneDReader() {

    private val readers: Array<OneDReader>

    init {
        @Suppress("UNCHECKED_CAST")
        val possibleFormats = if (hints == null) null else
            hints[DecodeHintType.POSSIBLE_FORMATS] as Collection<BarcodeFormat>?
        val useCode39CheckDigit = hints != null &&
            hints[DecodeHintType.ASSUME_CODE_39_CHECK_DIGIT] != null
        val readers = ArrayList<OneDReader>()
        if (possibleFormats != null) {
            if (possibleFormats.contains(BarcodeFormat.EAN_13) ||
                possibleFormats.contains(BarcodeFormat.UPC_A) ||
                possibleFormats.contains(BarcodeFormat.EAN_8) ||
                possibleFormats.contains(BarcodeFormat.UPC_E)
            ) {
                readers.add(MultiFormatUPCEANReader(hints))
            }
            if (possibleFormats.contains(BarcodeFormat.CODE_39)) {
                readers.add(Code39Reader(useCode39CheckDigit))
            }
            if (possibleFormats.contains(BarcodeFormat.CODE_93)) {
                readers.add(Code93Reader())
            }
            if (possibleFormats.contains(BarcodeFormat.CODE_128)) {
                readers.add(Code128Reader())
            }
            if (possibleFormats.contains(BarcodeFormat.ITF)) {
                readers.add(ITFReader())
            }
            if (possibleFormats.contains(BarcodeFormat.CODABAR)) {
                readers.add(CodaBarReader())
            }
            if (possibleFormats.contains(BarcodeFormat.RSS_14)) {
                readers.add(RSS14Reader())
            }
            if (possibleFormats.contains(BarcodeFormat.RSS_EXPANDED)) {
                readers.add(RSSExpandedReader())
            }
        }
        if (readers.isEmpty()) {
            readers.add(MultiFormatUPCEANReader(hints))
            readers.add(Code39Reader())
            readers.add(CodaBarReader())
            readers.add(Code93Reader())
            readers.add(Code128Reader())
            readers.add(ITFReader())
            readers.add(RSS14Reader())
            readers.add(RSSExpandedReader())
        }
        this.readers = readers.toTypedArray()
    }

    override fun decodeRow(rowNumber: Int, row: BitArray, hints: Map<DecodeHintType, *>?): Result {
        for (reader in readers) {
            try {
                return reader.decodeRow(rowNumber, row, hints)
            } catch (re: ReaderException) {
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
