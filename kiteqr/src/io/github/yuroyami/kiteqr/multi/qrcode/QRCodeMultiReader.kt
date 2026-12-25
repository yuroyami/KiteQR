/*
 * Copyright 2009 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../multi/qrcode/QRCodeMultiReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.multi.qrcode

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ReaderException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.common.DetectorResult
import io.github.yuroyami.kiteqr.multi.MultipleBarcodeReader
import io.github.yuroyami.kiteqr.multi.qrcode.detector.MultiDetector
import io.github.yuroyami.kiteqr.qrcode.QRCodeReader
import io.github.yuroyami.kiteqr.qrcode.decoder.QRCodeDecoderMetaData
import io.github.yuroyami.kiteqr.qrcode.detector.FinderPattern
import io.github.yuroyami.kiteqr.withOwnStackTrace

/**
 * This implementation can detect and decode multiple QR Codes in an image.
 *
 */
class QRCodeMultiReader : QRCodeReader(), MultipleBarcodeReader {

    override fun decodeMultiple(image: BinaryBitmap): Array<Result> {
        return decodeMultiple(image, null)
    }

    override fun decodeMultiple(image: BinaryBitmap, hints: Map<DecodeHintType, *>?): Array<Result> = withOwnStackTrace {
        var results: MutableList<Result> = ArrayList()
        val detector = MultiDetector(image.getBlackMatrix())
        // Finder patterns that belong to a code that was read. The other candidates with them cannot be codes.
        val done = HashSet<FinderPattern>()
        for (candidate in detector.findCandidates(hints)) {
            val patterns = listOf(candidate.getTopLeft(), candidate.getTopRight(), candidate.getBottomLeft())
            if (patterns.any { it in done }) {
                continue
            }
            try {
                val detectorResult: DetectorResult = detector.detect(candidate)
                val decoderResult: DecoderResult = getDecoder().decode(detectorResult.getBits(), hints)
                val points: Array<ResultPoint> = detectorResult.getPoints()
                // If the code was mirrored: swap the bottom-left and the top-right points.
                if (decoderResult.getOther() is QRCodeDecoderMetaData) {
                    (decoderResult.getOther() as QRCodeDecoderMetaData).applyMirroredCorrection(points)
                }
                val result = Result(
                    decoderResult.getText(), decoderResult.getRawBytes(), points,
                    BarcodeFormat.QR_CODE
                )
                val byteSegments: List<ByteArray>? = decoderResult.getByteSegments()
                if (byteSegments != null) {
                    result.putMetadata(ResultMetadataType.BYTE_SEGMENTS, byteSegments)
                }
                val ecLevel: String? = decoderResult.getECLevel()
                if (ecLevel != null) {
                    result.putMetadata(ResultMetadataType.ERROR_CORRECTION_LEVEL, ecLevel)
                }
                if (decoderResult.hasStructuredAppend()) {
                    result.putMetadata(
                        ResultMetadataType.STRUCTURED_APPEND_SEQUENCE,
                        decoderResult.getStructuredAppendSequenceNumber()
                    )
                    result.putMetadata(
                        ResultMetadataType.STRUCTURED_APPEND_PARITY,
                        decoderResult.getStructuredAppendParity()
                    )
                }
                result.putMetadata(ResultMetadataType.ERRORS_CORRECTED, decoderResult.getErrorsCorrected()!!)
                // Fix SYMBOLOGY_IDENTIFIER loss in QRCodeMultiReader
                result.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]Q" + decoderResult.getSymbologyModifier())

                results.add(result)
                done.addAll(patterns)
            } catch (re: ReaderException) {
                // ignore and continue
            }
        }
        if (results.isEmpty()) {
            return EMPTY_RESULT_ARRAY
        } else {
            results = processStructuredAppend(results)
            return results.toTypedArray()
        }
    }

    companion object {
        private val EMPTY_RESULT_ARRAY = arrayOf<Result>()
        private val NO_POINTS = arrayOf<ResultPoint>()

        fun processStructuredAppend(results: MutableList<Result>): MutableList<Result> {
            val newResults: MutableList<Result> = ArrayList()
            // Symbols of one set have the same parity and the same total number of symbols
            val sets = LinkedHashMap<kotlin.Pair<Any?, Int>, MutableList<Result>>()
            for (result in results) {
                val metadata = result.getResultMetadata()
                if (metadata != null && metadata.containsKey(ResultMetadataType.STRUCTURED_APPEND_SEQUENCE)) {
                    val key = metadata[ResultMetadataType.STRUCTURED_APPEND_PARITY] to (sequenceNumber(result) and 0x0F)
                    sets.getOrPut(key) { ArrayList() }.add(result)
                } else {
                    newResults.add(result)
                }
            }
            if (sets.isEmpty()) {
                return results
            }
            for ((key, parts) in sets) {
                // The same symbol can be in the image twice
                val ordered = parts.sortedBy { position(it) }.distinctBy { position(it) }
                if (ordered.map { position(it) } == (0..key.second).toList()) {
                    newResults.add(join(ordered))
                } else {
                    newResults.addAll(parts) // incomplete: the caller can see that in the metadata
                }
            }
            return newResults
        }

        private fun sequenceNumber(result: Result): Int =
            result.getResultMetadata()!![ResultMetadataType.STRUCTURED_APPEND_SEQUENCE] as Int

        /** The position of the symbol in its set, from 0 */
        private fun position(result: Result): Int = sequenceNumber(result) ushr 4

        private fun join(parts: List<Result>): Result {
            val newText = StringBuilder()
            val newRawBytes = ByteArrayOutputStream()
            val newByteSegment = ByteArrayOutputStream()
            var errorsCorrected: Int? = 0
            for (part in parts) {
                newText.append(part.getText())
                val rawBytes: ByteArray = part.getRawBytes()!!
                newRawBytes.write(rawBytes, 0, rawBytes.size)
                val metadata = part.getResultMetadata()!!
                @Suppress("UNCHECKED_CAST")
                val byteSegments = metadata[ResultMetadataType.BYTE_SEGMENTS] as Iterable<ByteArray>?
                if (byteSegments != null) {
                    for (segment in byteSegments) {
                        newByteSegment.write(segment, 0, segment.size)
                    }
                }
                val partErrors = metadata[ResultMetadataType.ERRORS_CORRECTED] as? Int
                errorsCorrected = if (partErrors == null) null else errorsCorrected?.plus(partErrors)
            }

            val newResult = Result(newText.toString(), newRawBytes.toByteArray(), NO_POINTS, BarcodeFormat.QR_CODE)
            if (newByteSegment.size() > 0) {
                newResult.putMetadata(ResultMetadataType.BYTE_SEGMENTS, listOf(newByteSegment.toByteArray()))
            }
            val metadata = parts[0].getResultMetadata()!!
            for (type in listOf(ResultMetadataType.STRUCTURED_APPEND_PARITY, ResultMetadataType.SYMBOLOGY_IDENTIFIER)) {
                metadata[type]?.let { newResult.putMetadata(type, it) }
            }
            errorsCorrected?.let { newResult.putMetadata(ResultMetadataType.ERRORS_CORRECTED, it) }
            return newResult
        }
    }

    /**
     * Minimal pure-Kotlin replacement for java.io.ByteArrayOutputStream, supporting only the
     * write(byte[], off, len), size(), and toByteArray() operations used by this reader.
     */
    private class ByteArrayOutputStream {
        private var buf = ByteArray(32)
        private var count = 0

        fun write(b: ByteArray, off: Int, len: Int) {
            ensureCapacity(count + len)
            b.copyInto(buf, count, off, off + len)
            count += len
        }

        fun size(): Int = count

        fun toByteArray(): ByteArray = buf.copyOf(count)

        private fun ensureCapacity(minCapacity: Int) {
            if (minCapacity > buf.size) {
                var newCapacity = buf.size * 2
                if (newCapacity < minCapacity) {
                    newCapacity = minCapacity
                }
                buf = buf.copyOf(newCapacity)
            }
        }
    }
}
