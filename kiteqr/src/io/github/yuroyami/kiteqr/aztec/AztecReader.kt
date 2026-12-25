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
// Ported to Kotlin for KiteQR from ZXing core/.../AztecReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.aztec

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.Reader
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.ResultPointCallback
import io.github.yuroyami.kiteqr.aztec.decoder.Decoder
import io.github.yuroyami.kiteqr.aztec.detector.Detector
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.withOwnStackTrace
import kotlin.time.Clock

/**
 * This implementation can detect and decode Aztec codes in an image.
 *
 */
class AztecReader : Reader {

    /**
     * Locates and decodes a Data Matrix code in an image.
     *
     * @return a String representing the content encoded by the Data Matrix code
     * @throws NotFoundException if a Data Matrix code cannot be found
     * @throws FormatException if a Data Matrix code cannot be decoded
     */
    override fun decode(image: BinaryBitmap): Result {
        return decode(image, null)
    }

    override fun decode(image: BinaryBitmap, hints: Map<DecodeHintType, *>?): Result = withOwnStackTrace {

        var notFoundException: NotFoundException? = null
        var formatException: FormatException? = null
        val detector = Detector(image.getBlackMatrix())
        var points: Array<ResultPoint>? = null
        var decoderResult: DecoderResult? = null
        var readerInit = false
        var errorsCorrected = 0
        try {
            val detectorResult = detector.detect(false)
            points = detectorResult.getPoints()
            readerInit = detectorResult.isReaderInit()
            errorsCorrected = detectorResult.getErrorsCorrected()
            decoderResult = Decoder().decode(detectorResult)
        } catch (e: NotFoundException) {
            notFoundException = e
        } catch (e: FormatException) {
            formatException = e
        }
        if (decoderResult == null) {
            try {
                val detectorResult = detector.detect(true)
                points = detectorResult.getPoints()
                readerInit = detectorResult.isReaderInit()
                errorsCorrected = detectorResult.getErrorsCorrected()
                decoderResult = Decoder().decode(detectorResult)
            } catch (e: NotFoundException) {
                if (notFoundException != null) {
                    throw notFoundException
                }
                if (formatException != null) {
                    throw formatException
                }
                throw e
            } catch (e: FormatException) {
                if (notFoundException != null) {
                    throw notFoundException
                }
                if (formatException != null) {
                    throw formatException
                }
                throw e
            }
        }

        if (hints != null) {
            val rpcb = hints[DecodeHintType.NEED_RESULT_POINT_CALLBACK] as ResultPointCallback?
            if (rpcb != null) {
                for (point in points!!) {
                    if (point != null) {
                        rpcb.foundPossibleResultPoint(point)
                    }
                }
            }
        }

        @Suppress("UNCHECKED_CAST")
        val result = Result(
            decoderResult.getText(),
            decoderResult.getRawBytes(),
            decoderResult.getNumBits(),
            points,
            BarcodeFormat.AZTEC,
            Clock.System.now().toEpochMilliseconds()
        )

        val byteSegments = decoderResult.getByteSegments()
        if (byteSegments != null) {
            result.putMetadata(ResultMetadataType.BYTE_SEGMENTS, byteSegments)
        }
        val ecLevel = decoderResult.getECLevel()
        if (ecLevel != null) {
            result.putMetadata(ResultMetadataType.ERROR_CORRECTION_LEVEL, ecLevel)
        }
        errorsCorrected += decoderResult.getErrorsCorrected() ?: 0
        result.putMetadata(ResultMetadataType.ERRORS_CORRECTED, errorsCorrected)
        result.putMetadata(ResultMetadataType.READER_INIT, readerInit)
        result.putMetadata(ResultMetadataType.SYMBOLOGY_IDENTIFIER, "]z" + decoderResult.getSymbologyModifier())

        return result
    }

    override fun reset() {
        // do nothing
    }
}
